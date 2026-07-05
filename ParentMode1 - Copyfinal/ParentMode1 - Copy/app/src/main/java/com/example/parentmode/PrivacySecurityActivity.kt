package com.example.parentmode

import android.os.Bundle
import android.widget.ImageView
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class PrivacySecurityActivity : AppCompatActivity() {

    private lateinit var backBtn: ImageView
    private lateinit var dataSharingSwitch: Switch
    private lateinit var securityAlertsSwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_privacy_security)

        // Bind views
        backBtn = findViewById(R.id.backBtn)
        dataSharingSwitch = findViewById(R.id.dataSharingSwitch)
        securityAlertsSwitch = findViewById(R.id.securityAlertsSwitch)

        // Back button
        backBtn.setOnClickListener {
            finish()
        }

        // Switch listeners
        dataSharingSwitch.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                this,
                if (isChecked) "Data sharing enabled" else "Data sharing disabled",
                Toast.LENGTH_SHORT
            ).show()
        }

        securityAlertsSwitch.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                this,
                if (isChecked) "Security alerts ON" else "Security alerts OFF",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}