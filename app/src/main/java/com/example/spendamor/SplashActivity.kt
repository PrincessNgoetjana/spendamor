package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity

/**
 * Entry point shown while the app initialises.
 *
 * Displays the branded splash screen for 2.5 seconds, then routes the user
 * based on their Firebase Auth session state:
 *   - Already signed in → MainActivity (skip the login screen entirely)
 *   - Not signed in     → LoginActivity
 *
 * Firebase Auth persists sessions across app restarts on the device, so
 * returning users will go straight to the dashboard without re-entering
 * credentials as long as they have not signed out or revoked their token.
 */
class SplashActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "SplashActivity"
        private const val SPLASH_DELAY_MS = 2500L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        supportActionBar?.hide()

        Log.d(TAG, "Splash started — checking auth state after ${SPLASH_DELAY_MS}ms")

        Handler(Looper.getMainLooper()).postDelayed({
            val isLoggedIn  = FirestoreRepository.isLoggedIn()
            val destination = if (isLoggedIn) MainActivity::class.java else LoginActivity::class.java
            Log.i(TAG, "Auth check: isLoggedIn=$isLoggedIn → navigating to ${destination.simpleName}")

            startActivity(Intent(this, destination))
            finish()   // remove splash from the back stack so the back button doesn't return to it
        }, SPLASH_DELAY_MS)
    }
}
