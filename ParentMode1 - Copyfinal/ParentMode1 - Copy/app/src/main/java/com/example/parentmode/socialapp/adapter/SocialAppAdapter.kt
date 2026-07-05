package com.example.parentmode.socialapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R

class SocialAppAdapter(
    private val list: List<SocialAppModel>
) : RecyclerView.Adapter<SocialAppAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.app_icon)
        val name: TextView = view.findViewById(R.id.app_name)
        val usage: TextView = view.findViewById(R.id.app_usage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_social_app, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount() = list.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = list[position]

        holder.icon.setImageDrawable(app.icon)
        holder.name.text = app.appName

        val used = app.usageMinutes
        val limit = app.limitMinutes

        holder.usage.text =
            if (used >= limit) "Limit Reached"
            else "${used}m / ${limit}m"
    }
}