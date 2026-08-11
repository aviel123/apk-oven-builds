package com.aviel.hometasks.data

import kotlin.math.abs

/**
 * "רשימה קבועה" שנבנית מההרגלים שלכם ולא מרשימה שמישהו הקליד.
 *
 * לכל מוצר שנקנה בעבר מחושב מרווח הקנייה הממוצע, ואז נבדק
 * כמה זמן עבר מאז הקנייה האחרונה. מוצר שהמרווח שלו נגמר —
 * כנראה נגמר גם בבית.
 */
object Habits {

    private const val DAY_MS = 86_400_000.0

    data class Suggestion(
        val title: String,
        val timesBought: Int,
        val lastAt: Long,
        val avgIntervalDays: Double,
        val daysSince: Double,
        /** מעל 1.0 = הגיע הזמן */
        val overdueRatio: Double
    ) {
        val reason: String
            get() = when {
                timesBought < 2 -> "נקנה פעם אחת, לפני ${daysSince.toInt()} ימים"
                else -> "בדרך כלל כל ${avgIntervalDays.toInt()} ימים · עברו ${daysSince.toInt()}"
            }

        val regular: Boolean get() = timesBought >= 3
    }

    /**
     * @param exclude שמות שכבר נמצאים ברשימה הפעילה
     */
    fun suggestions(
        history: List<HistoryEntry>,
        exclude: Set<String>,
        now: Long = System.currentTimeMillis()
    ): List<Suggestion> {
        val purchases = history.filter { it.type == "קנייה" && it.what.isNotBlank() }
        if (purchases.isEmpty()) return emptyList()

        val excluded = exclude.map { it.trim().lowercase() }.toSet()

        return purchases
            .groupBy { it.what.trim().lowercase() }
            .filterKeys { it !in excluded }
            .mapNotNull { (_, entries) ->
                val times = entries.map { it.at }.sorted()
                val displayName = entries.maxByOrNull { it.at }!!.what.trim()
                val last = times.last()
                val daysSince = (now - last) / DAY_MS

                val avg = if (times.size >= 2) {
                    val gaps = times.zipWithNext { a, b -> (b - a) / DAY_MS }
                        .filter { it > 0.2 }          // מסנן כפילויות באותו יום
                    if (gaps.isEmpty()) return@mapNotNull null
                    gaps.average()
                } else {
                    0.0
                }

                val ratio = when {
                    times.size < 2 -> if (daysSince >= 10) 1.0 else 0.0
                    avg <= 0 -> 0.0
                    else -> daysSince / avg
                }

                // מסנן רעש: קנייה חד-פעמית שלא חזרה חודשיים
                if (times.size < 2 && daysSince > 60) return@mapNotNull null
                if (ratio < 0.7) return@mapNotNull null

                Suggestion(
                    title = displayName,
                    timesBought = times.size,
                    lastAt = last,
                    avgIntervalDays = if (avg > 0) avg else daysSince,
                    daysSince = daysSince,
                    overdueRatio = ratio
                )
            }
            .sortedWith(
                compareByDescending<Suggestion> { it.regular }
                    .thenByDescending { it.overdueRatio }
            )
            .take(40)
    }

    /** המוצרים הקבועים ביותר, בלי קשר לתזמון — לתצוגת "מה תמיד קונים" */
    fun staples(history: List<HistoryEntry>, limit: Int = 20): List<Pair<String, Int>> =
        history.filter { it.type == "קנייה" }
            .groupBy { it.what.trim() }
            .map { it.key to it.value.size }
            .filter { it.second >= 2 && it.first.isNotBlank() }
            .sortedByDescending { it.second }
            .take(limit)
}
