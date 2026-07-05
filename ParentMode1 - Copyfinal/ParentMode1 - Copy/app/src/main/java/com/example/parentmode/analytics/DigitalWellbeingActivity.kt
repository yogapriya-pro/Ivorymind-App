package com.example.parentmode.analytics

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.parentmode.R
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.components.XAxis

class DigitalWellbeingActivity : AppCompatActivity() {

    private lateinit var todayText: TextView
    private lateinit var barChart: BarChart
    private lateinit var pieChart: PieChart

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_digital_wellbeing)

        todayText = findViewById(R.id.todayText)
        barChart = findViewById(R.id.weeklyChart)
        pieChart = findViewById(R.id.pieChart)

        load()
    }

    private fun load() {

        val engine = UsageAnalyticsEngine(this)

        // TODAY
        val today = engine.getToday()
        todayText.text = "Today: ${today.totalMinutes / 60}h ${today.totalMinutes % 60}m"

        // WEEK BAR
        val week = engine.getWeek()

        val entries = ArrayList<BarEntry>()
        val labels = ArrayList<String>()

        week.forEachIndexed { i, d ->
            entries.add(BarEntry(i.toFloat(), d.totalMinutes.toFloat()))
            labels.add(d.day)
        }

        val barSet = BarDataSet(entries, "Weekly Usage").apply {
            color = Color.parseColor("#3B82F6")
        }

        barChart.data = BarData(barSet)
        barChart.xAxis.valueFormatter =
            com.github.mikephil.charting.formatter.IndexAxisValueFormatter(labels)
        barChart.xAxis.position = XAxis.XAxisPosition.BOTTOM

        barChart.setOnChartValueSelectedListener(object :
            com.github.mikephil.charting.listener.OnChartValueSelectedListener {

            override fun onValueSelected(e: Entry?, h: com.github.mikephil.charting.highlight.Highlight?) {

                val index = e?.x?.toInt() ?: return

                val intent = Intent(this@DigitalWellbeingActivity, WeeklyDetailActivity::class.java)
                intent.putExtra("index", index)
                startActivity(intent)
            }

            override fun onNothingSelected() {}
        })

        barChart.invalidate()

        // PIE CHART
        val prod = today.apps.count()
        val neu = today.apps.count() / 2
        val unprod = today.apps.count() / 3

        val pieEntries = listOf(
            PieEntry(prod.toFloat(), "Productive"),
            PieEntry(neu.toFloat(), "Neutral"),
            PieEntry(unprod.toFloat(), "Unproductive")
        )

        val pieSet = PieDataSet(pieEntries, "").apply {
            colors = listOf(Color.GREEN, Color.YELLOW, Color.RED)
        }

        pieChart.data = PieData(pieSet)
        pieChart.invalidate()
    }
}