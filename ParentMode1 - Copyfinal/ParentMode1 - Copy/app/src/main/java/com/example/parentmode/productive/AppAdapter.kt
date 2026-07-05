package com.example.parentmode.productive

import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppAdapter(private val list: List<Pair<String, Long>>) :
    RecyclerView.Adapter<AppAdapter.VH>() {

    class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val tv = TextView(parent.context)
        tv.textSize = 16f
        tv.setPadding(20, 20, 20, 20)
        return VH(tv)
    }

    override fun getItemCount() = list.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = list[position]
        val min = item.second / (1000 * 60)
        holder.tv.text = "${item.first} → ${min} min"
    }
}