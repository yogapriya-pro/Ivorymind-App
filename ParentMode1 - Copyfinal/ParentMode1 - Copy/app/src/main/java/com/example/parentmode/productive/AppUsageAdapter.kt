package com.example.parentmode.productive

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.ProductiveActivity.AppUsageInfo
import com.example.parentmode.databinding.ListItemAppRowBinding   // renamed layout
import com.example.parentmode.ProductiveActivity.ProductivityType
import com.example.parentmode.ProductiveActivity
class AppUsageAdapter : ListAdapter<AppUsageInfo, AppUsageAdapter.VH>(APP_DIFF) {
    // ✅ ADD THIS
    init {
        setHasStableIds(true)
    }

    // ✅ ADD THIS
    override fun getItemId(position: Int): Long {
        return getItem(position).packageName.hashCode().toLong()
    }


    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ListItemAppRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), position)
    }

    inner class VH(private val b: ListItemAppRowBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(app: AppUsageInfo, pos: Int) {
            b.tvAppName.text     = app.appName
            b.tvAppCategory.text = "${app.category.emoji}  ${app.category.label}"
            b.tvAppTime.text     = formatMs(app.totalTimeMs)
            b.tvAppLaunches.text = "${app.launchCount} opens"
            b.tvAppRank.text     = "${pos + 1}"

            // App icon (real icon or system fallback — no custom drawable needed)
            if (app.icon != null) b.ivAppIcon.setImageDrawable(app.icon)
            else b.ivAppIcon.setImageResource(android.R.drawable.sym_def_app_icon)

            // Usage progress bar — relative to list maximum, tinted by category
            val maxMs    = currentList.maxOfOrNull { it.totalTimeMs } ?: 1L
            val pct      = ((app.totalTimeMs.toFloat() / maxMs) * 100).toInt()
            val barColor = if (app.category.productivityType == ProductivityType.PRODUCTIVE)
                Color.parseColor("#1A6BFF")
            else                           Color.parseColor("#FF4757")
            b.progressAppUsage.progress         = pct
            b.progressAppUsage.progressTintList = ColorStateList.valueOf(barColor)

            // Productive dot — DrawableUtils replaces ic_dot_green.xml / ic_dot_red.xml
            b.ivProductiveIndicator.setImageDrawable(
                DrawableUtils.dotForCategory(
                    app.category.productivityType == ProductiveActivity.ProductivityType.PRODUCTIVE
                )
            )
        }

        private fun formatMs(ms: Long): String {
            val totalMin = ms / 60_000
            val hrs      = totalMin / 60
            val mins     = totalMin % 60
            return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
        }
    }

    companion object {
        val APP_DIFF = object : DiffUtil.ItemCallback<AppUsageInfo>() {
            override fun areItemsTheSame(a: AppUsageInfo, b: AppUsageInfo) =
                a.packageName == b.packageName
            override fun areContentsTheSame(a: AppUsageInfo, b: AppUsageInfo) = a == b
        }
    }
}