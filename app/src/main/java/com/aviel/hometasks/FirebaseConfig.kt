package com.aviel.hometasks

/**
 * במקום הפלאגין google-services + google-services.json,
 * מזינים כאן ידנית 4 ערכים מקונסולת Firebase:
 *
 *   Project settings (גלגל השיניים) → General → Your apps → אפליקציית האנדרואיד
 *
 *   PROJECT_ID     = Project ID            (למשל: hometasks-a1b2c)
 *   APPLICATION_ID = App ID                (למשל: 1:123456789012:android:abc123def456)
 *   API_KEY        = Web API key           (מתחיל ב-AIza...)
 *   SENDER_ID      = Project number        (המספר שבתוך ה-App ID, למשל 123456789012)
 *
 * אם כבר הורדת google-services.json, הערכים נמצאים בו:
 *   project_info.project_id              → PROJECT_ID
 *   client[0].client_info.mobilesdk_app_id → APPLICATION_ID
 *   client[0].api_key[0].current_key     → API_KEY
 *   project_info.project_number          → SENDER_ID
 */
object FirebaseConfig {

    const val PROJECT_ID = "aviel-4fdea"
    const val APPLICATION_ID = "1:130400191504:android:3e7031318bcf32cf613695"
    const val API_KEY = "AIzaSyBdJ3c-m0BKaSvLku_ltygl0Sx4wqYxUhE"
    const val SENDER_ID = "130400191504"

    val isFilled: Boolean
        get() = !PROJECT_ID.startsWith("REPLACE") &&
            !APPLICATION_ID.startsWith("REPLACE") &&
            !API_KEY.startsWith("REPLACE") &&
            !SENDER_ID.startsWith("REPLACE")
}
