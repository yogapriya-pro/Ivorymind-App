/*package com.example.parentmode.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.databinding.ItemAppUsageBinding
import com.example.parentmode.models.AppUsage

class AppUsageAdapter(private val list: List<AppUsage>) :
    RecyclerView.Adapter<AppUsageAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemAppUsageBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAppUsageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]

        holder.binding.appName.text = item.name
        holder.binding.appTime.text = formatTime(item.time)
    }

    override fun getItemCount(): Int = list.size

    private fun formatTime(time: Long): String {
        val minutes = time / 1000 / 60
        return "$minutes min"
    }
}*/