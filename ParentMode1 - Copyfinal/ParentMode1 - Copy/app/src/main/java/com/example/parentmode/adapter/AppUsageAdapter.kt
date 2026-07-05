package com.example.parentmode.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.datas.AppUsageData
import com.example.parentmode.databinding.ItemAppUsageNewBinding

class AppUsageAdapter(
    private val onAppClick: (AppUsageData) -> Unit = {}
) : ListAdapter<AppUsageData, AppUsageAdapter.ViewHolder>(DiffCallback()) {

    // ── Convenience wrapper so existing callers using updateList() still work ──
    fun updateList(items: List<AppUsageData>) = submitList(items)

    // ─────────────────────────────────────────────────────────────────────────
    inner class ViewHolder(private val binding: ItemAppUsageNewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AppUsageData) {

            // Icon — guard against null drawable
            if (item.icon != null) {
                binding.ivAppIcon.setImageDrawable(item.icon)
            } else {
                binding.ivAppIcon.setImageResource(android.R.drawable.sym_def_app_icon)
            }

            // Name
            binding.tvAppName.text = item.appName.ifBlank { item.packageName }

            // Formatted time
            binding.tvAppTime.text = item.getFormattedTime()

            // Progress bar — percentage relative to the heaviest-used app
            val maxTime = currentList.maxOfOrNull { it.usageTimeMillis } ?: 1L
            val percentage = if (maxTime > 0)
                ((item.usageTimeMillis * 100L) / maxTime).toInt().coerceIn(0, 100)
            else 0
            binding.pbUsage.progress = percentage

            // Clicks
            binding.root.setOnClickListener { onAppClick(item) }
            binding.ivTimer.setOnClickListener { onAppClick(item) }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAppUsageNewBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    // ─────────────────────────────────────────────────────────────────────────
    class DiffCallback : DiffUtil.ItemCallback<AppUsageData>() {
        override fun areItemsTheSame(old: AppUsageData, new: AppUsageData) =
            old.packageName == new.packageName

        override fun areContentsTheSame(old: AppUsageData, new: AppUsageData) =
            old == new
    }
}