package com.example.parentmode.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.helpers.DateTimeHelper
import com.example.parentmode.models.AppDetails

class LastTimeOpenAdapter(
    private val mList: List<AppDetails>
) : RecyclerView.Adapter<LastTimeOpenAdapter.ViewHolder>() {

    init {
        setHasStableIds(true)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.last_time_opened_list, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = mList.size

    override fun getItemId(position: Int): Long = mList[position].id

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = mList[position]

        holder.appNameTv.text = app.appName
        holder.iconImg.setImageDrawable(app.icon)

        // ✅ FIX: Convert Long → String using DateTimeHelper or simple formatting
        holder.usageDurationTv.text =
            if (app.lastUsed.isNotEmpty()) {
                app.lastUsed
            } else {
                // Fallback: convert usageTime Long to string like "45 min"
                DateTimeHelper.getRunningDurationBreakdown(app.usageTime, 24)
            }
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val appNameTv: TextView = itemView.findViewById(R.id.app_name_tv)
        val usageDurationTv: TextView = itemView.findViewById(R.id.usage_duration_tv)
        val iconImg: ImageView = itemView.findViewById(R.id.icon_img)
    }
}