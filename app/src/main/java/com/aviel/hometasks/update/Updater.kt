package com.aviel.hometasks.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * עדכון עצמאי בלי חנות.
 *
 * ה-workflow ב-GitHub מפרסם בכל שחרור שני קבצים: ה-APK ו-update.json.
 * הכתובת ".../releases/latest/download/update.json" תמיד מצביעה על השחרור
 * האחרון, כך שאין צורך ב-API, בטוקן או בעדכון ידני של קובץ כלשהו.
 */
object Updater {

    /** החליפו ל-owner/repo שלכם */
    const val REPO = "aviel/HomeTasks"

    private val MANIFEST_URL
        get() = "https://github.com/$REPO/releases/latest/download/update.json"

    private const val TAG = "HomeTasks"
    private const val PREFS = "hometasks"
    private const val KEY_LAST_CHECK = "updateLastCheck"
    private const val CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L

    fun currentVersionCode(context: Context): Long = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    } catch (e: Throwable) {
        0L
    }

    fun currentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (e: Throwable) {
        "?"
    }

    /** נקרא ברקע. מחזיר null אם אין עדכון או שהבדיקה נכשלה. */
    fun check(context: Context, force: Boolean = false): UpdateInfo? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - sp.getLong(KEY_LAST_CHECK, 0L) < CHECK_INTERVAL_MS) return null

        return try {
            val conn = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            sp.edit().putLong(KEY_LAST_CHECK, now).apply()

            val json = JSONObject(body)
            val info = UpdateInfo(
                versionCode = json.optLong("versionCode"),
                versionName = json.optString("versionName"),
                apkUrl = json.optString("apkUrl"),
                notes = json.optString("notes")
            )
            if (info.versionCode > currentVersionCode(context) && info.apkUrl.isNotEmpty()) info
            else null
        } catch (e: Throwable) {
            Log.w(TAG, "update check failed: ${e.message}")
            null
        }
    }

    fun canInstall(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            context.packageManager.canRequestPackageInstalls()
        else true

    /** פותח את המסך שבו המשתמש מאשר התקנה ממקור לא ידוע */
    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** מוריד דרך מנהל ההורדות של המערכת — מציג התקדמות בלוח ההתראות */
    fun download(context: Context, info: UpdateInfo): Long? = try {
        val fileName = "hometasks-${info.versionCode}.apk"
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName).delete()

        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("הבית שלנו ${info.versionName}")
            .setDescription("מוריד עדכון")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                context, Environment.DIRECTORY_DOWNLOADS, fileName
            )
            .setMimeType("application/vnd.android.package-archive")

        context.getSystemService(DownloadManager::class.java).enqueue(request)
    } catch (e: Throwable) {
        Log.e(TAG, "download failed", e)
        null
    }

    fun installedFile(context: Context, info: UpdateInfo): File =
        File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            "hometasks-${info.versionCode}.apk"
        )

    fun install(context: Context, file: File) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.e(TAG, "install failed", e)
        }
    }
}
