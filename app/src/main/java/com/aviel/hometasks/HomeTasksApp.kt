package com.aviel.hometasks

import android.app.Application
import android.util.Log
import com.aviel.hometasks.notify.Notifier
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth

class HomeTasksApp : Application() {

    override fun onCreate() {
        super.onCreate()

        try {
            Notifier.createChannels(this)
        } catch (e: Throwable) {
            Log.e(TAG, "channels failed", e)
        }

        try {
            check(FirebaseConfig.isFilled) {
                "לא מילאת את הערכים בקובץ FirebaseConfig.kt"
            }

            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setProjectId(FirebaseConfig.PROJECT_ID)
                    .setApplicationId(FirebaseConfig.APPLICATION_ID)
                    .setApiKey(FirebaseConfig.API_KEY)
                    .setGcmSenderId(FirebaseConfig.SENDER_ID)
                    .build()
                FirebaseApp.initializeApp(this, options)
            }

            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser == null) {
                auth.signInAnonymously().addOnFailureListener { e ->
                    Log.e(TAG, "anonymous sign-in failed", e)
                    authError = e.message
                }
            }
            firebaseReady = true
        } catch (e: Throwable) {
            Log.e(TAG, "firebase init failed", e)
            initError = "${e.javaClass.simpleName}: ${e.message}"
        }
    }

    companion object {
        private const val TAG = "HomeTasks"

        var firebaseReady = false
            private set
        var initError: String? = null
            private set
        var authError: String? = null
            private set
    }
}
