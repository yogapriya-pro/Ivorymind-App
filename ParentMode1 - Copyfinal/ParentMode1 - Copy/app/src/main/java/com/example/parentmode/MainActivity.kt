package com.example.parentmode

import android.app.AppOpsManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.parentmode.firebase.FirestoreManager
import com.example.parentmode.service.UsageMonitorService
import com.example.parentmode.util.SessionPrefs
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SessionPrefs
    private lateinit var firestore: FirestoreManager

    private lateinit var layoutPairing: LinearLayout
    private lateinit var btnSubmitCode: Button
    private lateinit var etPairCode: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs     = SessionPrefs(this)
        firestore = FirestoreManager()

        // ✅ SESSION VALIDATION
        val role = prefs.getRole()
        val userId = prefs.getUserId()

        if (role == null || userId == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // ✅ VIEW BINDING
        layoutPairing = findViewById(R.id.layoutPairing)
        btnSubmitCode = findViewById(R.id.btnSubmitCode)
        etPairCode    = findViewById(R.id.etPairCode)

        checkUsagePermission()

        // ✅ FLOW CONTROL
        when (role) {
            "parent" -> {
                navigateToParentDashboard()
            }

            "student" -> {
                showPairingInput()
                setupStudentActions()
            }
        }
    }

    // ===============================
    // STUDENT PAIRING LOGIC
    // ===============================
    private fun setupStudentActions() {
        btnSubmitCode.setOnClickListener {
            val code = etPairCode.text.toString().trim()

            if (code.length != 6) {
                Toast.makeText(this, "Enter a valid 6-digit code", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            verifyAndPair(code)
        }
    }

    private fun verifyAndPair(code: String) {
        btnSubmitCode.isEnabled = false
        btnSubmitCode.text = "Verifying..."

        lifecycleScope.launch {
            try {
                val myUid = prefs.getUserId()

                android.util.Log.d("PAIRING", "=== START ===")
                android.util.Log.d("PAIRING", "UID: $myUid")
                android.util.Log.d("PAIRING", "Code: $code")

                if (myUid == null) {
                    throw Exception("User not logged in")
                }

                val data = firestore.getPairingByCode(code)
                android.util.Log.d("PAIRING", "Firestore: $data")

                if (data == null) {
                    showToast("Invalid code. Ask your parent again.")
                    return@launch
                }

                val parentId = data["parentId"] as? String ?: ""

                if (parentId.isEmpty()) {
                    showToast("Invalid pairing data. Generate new code.")
                    return@launch
                }

                // ✅ SAVE SESSION
                prefs.saveSession(myUid, "student")
                prefs.setStudentId(myUid)
                prefs.setParentId(parentId)

                // ✅ FIRESTORE UPDATES
                firestore.confirmPairing(code, myUid)
                firestore.updateParentWithStudent(parentId, myUid)

                // ✅ SAVE FCM TOKEN
                val token = FirebaseMessaging.getInstance().token.await()
                firestore.saveFcmToken(myUid, token, "student")

                // ✅ START MONITOR SERVICE
                startMonitorService()

                android.util.Log.d("PAIRING", "=== SUCCESS ===")

                showToast("Connected to parent successfully!")
                navigateToStudentDashboard()

            } catch (e: Exception) {
                android.util.Log.e("PAIRING", "ERROR: ${e.message}", e)
                showToast("Error: ${e.message}")
            } finally {
                btnSubmitCode.isEnabled = true
                btnSubmitCode.text = "Submit Code"
            }
        }
    }

    // ===============================
    // UI HELPERS
    // ===============================
    private fun showPairingInput() {
        layoutPairing.visibility = View.VISIBLE
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    // ===============================
    // PERMISSION
    // ===============================
    private fun checkUsagePermission() {
        if (!hasUsagePermission()) {
            Toast.makeText(
                this,
                "Please grant Usage Access permission",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    private fun hasUsagePermission(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager

        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        }

        return mode == AppOpsManager.MODE_ALLOWED
    }

    // ===============================
    // NAVIGATION
    // ===============================
    private fun navigateToParentDashboard() {
        startActivity(Intent(this, ParentDashboardActivity::class.java))
        finish()
    }

    private fun navigateToStudentDashboard() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    private fun startMonitorService() {
        val intent = Intent(this, UsageMonitorService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}