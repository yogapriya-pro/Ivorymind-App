package com.example.parentmode.adapters

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.models.AppCategory
import com.example.parentmode.models.AppInfo
import com.example.parentmode.utils.AutoClassifier
import com.example.parentmode.utils.ManualStorage
import kotlin.text.category
import kotlin.text.get

class AppAdapter(
    private val context: Context,
    private val appList: List<AppInfo>,
    private var isAutoMode: Boolean,
    private val youtubeMap: Map<String, List<String>>
) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val appName: TextView = view.findViewById(R.id.appName)
        val category: TextView = view.findViewById(R.id.category)
        val btnChange: Button = view.findViewById(R.id.btnChange)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount() = appList.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = appList[position]
        holder.appName.text = app.appName

        val youtubeTitles = youtubeMap[app.packageName] ?: emptyList()

        // ✅ Correct usage: classifyApp returns AppCategory
        val appCategory: AppCategory = if (isAutoMode) {
            AutoClassifier.classifyApp(app.packageName, app.usageMinutes)
        } else {
            // ManualStorage returns a string, convert to AppCategory
            when (ManualStorage.get(context, app.packageName)) {
                "Productivity" -> AppCategory.PRODUCTIVE
                "Non-Productivity" -> AppCategory.UNPRODUCTIVE
                else -> AppCategory.NEUTRAL
            }
        }

        holder.category.text = when (appCategory) {
            AppCategory.PRODUCTIVE -> "Productive"
            AppCategory.NEUTRAL -> "Neutral"
            AppCategory.UNPRODUCTIVE -> "Unproductive"
        }

        holder.btnChange.setOnClickListener {
            val options = arrayOf("Productivity", "Non-Productivity", "Neutral")
            AlertDialog.Builder(context)
                .setTitle("Select Category")
                .setItems(options) { _, which ->
                    ManualStorage.save(context, app.packageName, options[which])
                    notifyItemChanged(position)
                }.show()
        }
    }

    fun updateMode(auto: Boolean) {
        isAutoMode = auto
        notifyDataSetChanged()
    }
}