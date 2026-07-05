package com.example.parentmode.accessibility

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.example.parentmode.R

class FLockScreenActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock)

        val blockedApp = intent.getStringExtra("blocked_app") ?: "App"

        val message = findViewById<TextView>(R.id.lockMessage)
        val closeBtn = findViewById<Button>(R.id.closeBtn)

        message.text = "This app is blocked:\n$blockedApp"

        closeBtn.setOnClickListener {
            finish()
        }

        // ✅ Disable back button properly
        onBackPressedDispatcher.addCallback(this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // do nothing → prevents closing
                }
            }
        )
    }
}
