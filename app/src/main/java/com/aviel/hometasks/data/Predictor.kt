package com.aviel.hometasks.data

import kotlin.math.pow

/**
 * חיזוי מי מבני הזוג יבצע משימה נתונה, על סמך ההיסטוריה.
 *
 * זה לא מודל למידה — זה אומדן הסתברות בייסיאני פשוט:
 *  1. כל ביצוע קודם מקבל משקל שדועך עם הזמן (חצי משקל כל 30 יום),
 *     כך שהרגלים חדשים גוברים על ישנים.
 *  2. מתחילים מ"מי בדרך כלל עושה משימות מהסוג הזה" (prior),
 *     ומעדכנים לפי "מי עשה בדיוק את המשימה הזאת" (evidence).
 *  3. החלקה קלה מונעת 100% אחרי דוגמה בודדת.
 */
object Predictor {

    private const val HALF_LIFE_DAYS = 30.0
    private const val PRIOR_STRENGTH = 1.5
    private const val DAY_MS = 86_400_000.0

    data class Result(
        /** מזהה → הסתברות, ממוין מהגבוה לנמוך */
        val ranking: List<Pair<String, Double>>,
        /** כמה פעמים בוצעה בדיוק המשימה הזאת */
        val exactSamples: Int,
        /** כמה פעמים בוצעה משימה מאותו סוג */
        val categorySamples: Int
    ) {
        val top: Pair<String, Double>? get() = ranking.firstOrNull()

        /** האם יש מספיק נתונים כדי להציג את זה ברצינות */
        val reliable: Boolean get() = exactSamples >= 3 || categorySamples >= 12

        val confidenceLabel: String
            get() = when {
                exactSamples >= 5 -> "ביטחון גבוה"
                exactSamples >= 2 -> "ביטחון בינוני"
                categorySamples >= 12 -> "לפי דפוס כללי"
                else -> "מעט נתונים"
            }
    }

    private fun weight(now: Long, at: Long): Double {
        val ageDays = (now - at).coerceAtLeast(0L) / DAY_MS
        return 0.5.pow(ageDays / HALF_LIFE_DAYS)
    }

    /**
     * @param title כותרת המשימה, או null לחיזוי כללי
     * @param type "משימה" / "קנייה" / "משימה חוזרת", או null לכל הסוגים
     */
    fun predict(
        title: String?,
        type: String?,
        history: List<HistoryEntry>,
        memberIds: List<String>,
        now: Long = System.currentTimeMillis()
    ): Result? {
        if (memberIds.isEmpty() || history.isEmpty()) return null

        val key = title?.trim()?.lowercase()
        val exact = if (key.isNullOrEmpty()) emptyList()
        else history.filter { it.what.trim().lowercase() == key }
        val category = if (type == null) history else history.filter { it.type == type }

        val exactW = mutableMapOf<String, Double>()
        exact.forEach { exactW[it.who] = (exactW[it.who] ?: 0.0) + weight(now, it.at) }

        val catW = mutableMapOf<String, Double>()
        category.forEach { catW[it.who] = (catW[it.who] ?: 0.0) + weight(now, it.at) }
        val catTotal = catW.values.sum()

        val scores = memberIds.associateWith { id ->
            val prior =
                if (catTotal > 0.0) (catW[id] ?: 0.0) / catTotal
                else 1.0 / memberIds.size
            (exactW[id] ?: 0.0) + PRIOR_STRENGTH * prior + 0.01
        }
        val total = scores.values.sum()
        if (total <= 0.0) return null

        return Result(
            ranking = scores.map { it.key to it.value / total }.sortedByDescending { it.second },
            exactSamples = exact.size,
            categorySamples = category.size
        )
    }
}
