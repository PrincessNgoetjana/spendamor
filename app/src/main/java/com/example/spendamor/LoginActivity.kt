package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Handles both sign-in and account creation in a single screen.
 *
 * Rather than maintaining two separate screens, a toggle link switches between
 * "Login mode" and "Register mode", swapping which button is visible.  This keeps
 * the navigation stack simple — the user always lands here from SplashActivity and
 * always leaves by finishing this activity.
 */
class LoginActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "LoginActivity"
    }

    private lateinit var usernameInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var tvToggle: TextView

    // Tracks which form the user is currently viewing so applyMode() knows what to show.
    private var isLoginMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        Log.d(TAG, "onCreate")

        usernameInput = findViewById(R.id.usernameInput)
        passwordInput = findViewById(R.id.passwordInput)
        btnLogin      = findViewById(R.id.btnLogin)
        btnRegister   = findViewById(R.id.btnRegister)
        tvToggle      = findViewById(R.id.tvToggleMode)

        applyMode()

        tvToggle.setOnClickListener {
            isLoginMode = !isLoginMode
            Log.d(TAG, "Mode toggled — now in ${if (isLoginMode) "login" else "register"} mode")
            // Clear inputs so the user starts fresh in the new mode.
            usernameInput.text.clear()
            passwordInput.text.clear()
            applyMode()
        }

        btnLogin.setOnClickListener {
            val username = usernameInput.text.toString().trim()
            val password = passwordInput.text.toString()

            if (username.isEmpty() || password.isEmpty()) {
                Log.w(TAG, "Login attempted with blank fields")
                toast("Please enter your username and password")
                return@setOnClickListener
            }

            Log.i(TAG, "Login button tapped for username='$username'")
            setLoading(true)
            lifecycleScope.launch {
                val error = FirestoreRepository.loginUser(username, password)
                setLoading(false)
                if (error == null) {
                    Log.i(TAG, "Login successful — navigating to MainActivity")
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()   // prevent back-navigation to the login screen
                } else {
                    Log.w(TAG, "Login failed: $error")
                    toast(error)
                }
            }
        }

        btnRegister.setOnClickListener {
            val username = usernameInput.text.toString().trim()
            val password = passwordInput.text.toString()

            // Validate locally before making a network call.
            when {
                username.isEmpty() || password.isEmpty() -> {
                    Log.w(TAG, "Registration attempted with blank fields")
                    toast("Please choose a username and password")
                }
                username.length < 3 -> {
                    Log.w(TAG, "Registration rejected — username too short (${username.length} chars)")
                    toast("Username must be at least 3 characters")
                }
                username.contains('@') -> {
                    // The @ symbol is reserved: it would break the synthesised email format
                    // used by FirestoreRepository (username@spendamor.app).
                    Log.w(TAG, "Registration rejected — username contains '@'")
                    toast("Username cannot contain the @ symbol")
                }
                password.length < 6 -> {
                    // Firebase Auth enforces a minimum of 6 characters server-side;
                    // catching it here gives a clear message instead of a generic error.
                    Log.w(TAG, "Registration rejected — password too short (${password.length} chars)")
                    toast("Password must be at least 6 characters")
                }
                else -> {
                    Log.i(TAG, "Register button tapped for username='$username'")
                    setLoading(true)
                    lifecycleScope.launch {
                        val error = FirestoreRepository.registerUser(username, password)
                        setLoading(false)
                        if (error == null) {
                            Log.i(TAG, "Registration successful for username='$username' — switching to login mode")
                            toast("Account created! You can now sign in.")
                            // Switch back to login so the user can immediately sign in.
                            isLoginMode = true
                            usernameInput.text.clear()
                            passwordInput.text.clear()
                            applyMode()
                        } else {
                            Log.w(TAG, "Registration failed: $error")
                            toast(error)
                        }
                    }
                }
            }
        }
    }

    /** Shows/hides the correct button and updates the toggle label to match the current mode. */
    private fun applyMode() {
        if (isLoginMode) {
            btnLogin.visibility    = View.VISIBLE
            btnRegister.visibility = View.GONE
            tvToggle.text = "New here? Create an account"
        } else {
            btnLogin.visibility    = View.GONE
            btnRegister.visibility = View.VISIBLE
            tvToggle.text = "Already have an account? Sign in"
        }
        Log.d(TAG, "UI updated for ${if (isLoginMode) "login" else "register"} mode")
    }

    /**
     * Disables all interactive views while the network call is in flight to prevent
     * double-taps from sending duplicate requests.
     */
    private fun setLoading(loading: Boolean) {
        btnLogin.isEnabled      = !loading
        btnRegister.isEnabled   = !loading
        usernameInput.isEnabled = !loading
        passwordInput.isEnabled = !loading
        Log.d(TAG, "Loading state: $loading")
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
