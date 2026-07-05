package com.example.parentmode.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R

class HomeUsageAdapter(
    private val context: Context,
    private val data: List<Pair<String, Int>>
) : RecyclerView.Adapter<HomeUsageAdapter.ViewHolder>() {

    private val pm = context.packageManager

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.app_icon)
        val name: TextView = view.findViewById(R.id.app_name)
        val time: TextView = view.findViewById(R.id.app_time)
        val bar: View = view.findViewById(R.id.usage_bar)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.item_app_usages, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount() = data.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {

        val (pkg, mins) = data[position]

        try {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            holder.name.text = pm.getApplicationLabel(appInfo)
            holder.icon.setImageDrawable(pm.getApplicationIcon(pkg))
        } catch (e: Exception) {
            holder.name.text = pkg
        }

        holder.time.text = "${mins / 60}h ${mins % 60}m"

        // ✅ GREEN BAR
        val max = data.maxOf { it.second }.toFloat()
        val percent = mins / max

        val params = holder.bar.layoutParams
        params.width = (percent * holder.itemView.width).toInt()
        holder.bar.layoutParams = params
    }
}