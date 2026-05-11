package com.batya.oncampus

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.batya.oncampus.ui.OnCampusApp
import com.batya.oncampus.ui.theme.OnCampusTheme
import com.google.firebase.FirebaseApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Crash safety net: log any uncaught exception with a clear tag so it's
        // easy to find with `adb logcat | grep OnCampusCrash`.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Log.e("OnCampusCrash", "Uncaught on thread ${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }

        // Firebase auto-initializes via the google-services plugin, but calling
        // this explicitly is harmless and protects us if the plugin ever fails.
        try {
            FirebaseApp.initializeApp(this)
        } catch (e: Exception) {
            Log.e("OnCampusCrash", "FirebaseApp.initializeApp failed", e)
        }

        enableEdgeToEdge()
        setContent {
            OnCampusTheme {
                OnCampusApp()
            }
        }
    }
}
