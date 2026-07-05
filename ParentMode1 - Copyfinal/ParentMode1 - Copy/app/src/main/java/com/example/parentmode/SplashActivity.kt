package com.example.parentmode

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this) // 🔥 IMPORTANT FIX

        supportActionBar?.hide()
        setContentView(R.layout.activity_splash)

        val outerCircle = findViewById<View>(R.id.outerCircle)
        val innerCircle = findViewById<View>(R.id.innerCircle)
        val thunderIcon = findViewById<ImageView>(R.id.thunderIcon)
        val appName = findViewById<TextView>(R.id.appName)

        val anim = AnimationUtils.loadAnimation(this, R.anim.splash_anim)

        // Smooth sequence
        outerCircle.startAnimation(anim)

        innerCircle.postDelayed({
            innerCircle.startAnimation(anim)
        }, 150)

        thunderIcon.postDelayed({
            thunderIcon.startAnimation(anim)
        }, 300)

        appName.postDelayed({
            appName.startAnimation(anim)
        }, 450)

        // Navigate to next screen
        Handler(Looper.getMainLooper()).postDelayed({

            startActivity(Intent(this, StudentDashboardActivity::class.java))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()

        }, 2500)
    }
}