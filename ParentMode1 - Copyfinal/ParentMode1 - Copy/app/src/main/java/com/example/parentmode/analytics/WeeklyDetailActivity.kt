package com.example.parentmode.analytics

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.parentmode.R

class WeeklyDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_week_detail)

        val container = findViewById<LinearLayout>(R.id.container)

        val index = intent.getIntExtra("index", 0)

        val engine = UsageAnalyticsEngine(this)
        val week = engine.getWeek()

        val day = week[index]

        for (app in day.apps) {

            val view = layoutInflater.inflate(R.layout.item_use_new, null)

            view.findViewById<TextView>(R.id.appName).text = app.packageName
            view.findViewById<TextView>(R.id.appTime).text =
                "${app.minutes / 60}h ${app.minutes % 60}m"

            container.addView(view)
        }
    }
}