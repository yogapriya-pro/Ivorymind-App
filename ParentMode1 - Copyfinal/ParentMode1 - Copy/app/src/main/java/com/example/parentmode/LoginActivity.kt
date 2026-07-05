package com.example.parentmode

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.parentmode.firebase.FirebaseAuthManager
import com.example.parentmode.firebase.FirestoreManager
import com.example.parentmode.util.SessionPrefs
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LoginActivity : AppCompatActivity() {

    private lateinit var prefs: SessionPrefs
    private lateinit var authManager: FirebaseAuthManager
    private lateinit var firestore: FirestoreManager

    // Role selection
    private lateinit var layoutRoleSelect: LinearLayout
    private lateinit var btnRoleParent: Button
    private lateinit var btnRoleStudent: Button

    // Login form
    private lateinit var layoutLogin: LinearLayout
    private lateinit var tvLoginTitle: TextView
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var btnBackToRole: Button
    private lateinit var progressBar: ProgressBar

    private var selectedRole: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        prefs        = SessionPrefs(this)
        authManager  = FirebaseAuthManager()
        firestore    = FirestoreManager()

        // Check existing session
        val existingRole = prefs.getRole()
        if (existingRole == "parent") {
            navigateTo(ParentDashboardActivity::class.java)
            return
        } else if (existingRole == "student") {
            navigateTo(StudentDashboardActivity::class.java)
            return
        }

        bindViews()
        setupListeners()
    }

    private fun bindViews() {
        layoutRoleSelect = findViewById(R.id.layoutRoleSelect)
        layoutLogin      = findViewById(R.id.layoutLogin)
        tvLoginTitle     = findViewById(R.id.tvLoginTitle)
        etEmail          = findViewById(R.id.etEmail)
        etPassword       = findViewById(R.id.etPassword)
        btnLogin         = findViewById(R.id.btnLogin)
        btnRegister      = findViewById(R.id.btnRegister)
        btnBackToRole    = findViewById(R.id.btnBackToRole)
        btnRoleParent    = findViewById(R.id.btnRoleParent)
        btnRoleStudent   = findViewById(R.id.btnRoleStudent)
        progressBar      = findViewById(R.id.progressBar)
    }

    private fun setupListeners() {

        btnRoleParent.setOnClickListener {
            selectedRole = "parent"
            tvLoginTitle.text = "Parent Login"
            showLoginForm()
        }

        btnRoleStudent.setOnClickListener {
            selectedRole = "student"
            tvLoginTitle.text = "Student Login"
            showLoginForm()
        }

        btnBackToRole.setOnClickListener {
            showRoleSelect()
        }

        btnLogin.setOnClickListener {
            val email    = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty()) {
                etEmail.error = "Enter your email"
                return@setOnClickListener
            }
            if (password.length < 6) {
                etPassword.error = "Password must be at least 6 characters"
                return@setOnClickListener
            }
            loginUser(email, password)
        }

        btnRegister.setOnClickListener {
            val email    = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty()) {
                etEmail.error = "Enter your email"
                return@setOnClickListener
            }
            if (password.length < 6) {
                etPassword.error = "Password must be at least 6 characters"
                return@setOnClickListener
            }
            registerUser(email, password)
        }
    }

    private fun loginUser(email: String, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val result = FirebaseAuth.getInstance()
                    .signInWithEmailAndPassword(email, password)
                    .await()

                val userId = result.user?.uid ?: throw Exception("Login failed")
                saveSessionAndNavigate(userId)

            } catch (e: Exception) {
                setLoading(false)
                Toast.makeText(
                    this@LoginActivity,
                    "Login failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun registerUser(email: String, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val result = FirebaseAuth.getInstance()
                    .createUserWithEmailAndPassword(email, password)
                    .await()

                val userId = result.user?.uid ?: throw Exception("Registration failed")
                saveSessionAndNavigate(userId)

            } catch (e: Exception) {
                setLoading(false)
                Toast.makeText(
                    this@LoginActivity,
                    "Registration failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private suspend fun saveSessionAndNavigate(userId: String) {
        // Save session
        prefs.saveSession(userId, selectedRole)
        prefs.setUserId(userId)

        if (selectedRole == "parent") {
            prefs.setParentId(userId)
        } else {
            prefs.setStudentId(userId)
        }

        // Save FCM token
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            firestore.saveFcmToken(userId, token, selectedRole)
        } catch (e: Exception) {
            android.util.Log.e("LOGIN", "FCM token save failed: ${e.message}")
        }

        setLoading(false)

        if (selectedRole == "parent") {
            navigateTo(ParentDashboardActivity::class.java)
        } else {
            navigateTo(StudentDashboardActivity::class.java)
        }
    }

    private fun showLoginForm() {
        layoutRoleSelect.visibility = View.GONE
        layoutLogin.visibility      = View.VISIBLE
    }

    private fun showRoleSelect() {
        layoutLogin.visibility      = View.GONE
        layoutRoleSelect.visibility = View.VISIBLE
        etEmail.text.clear()
        etPassword.text.clear()
    }

    private fun setLoading(loading: Boolean) {
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        btnLogin.isEnabled     = !loading
        btnRegister.isEnabled  = !loading
        btnLogin.text          = if (loading) "Please wait..." else "Login"
    }

    private fun navigateTo(cls: Class<*>) {
        startActivity(Intent(this, cls))
        finish()
    }
}