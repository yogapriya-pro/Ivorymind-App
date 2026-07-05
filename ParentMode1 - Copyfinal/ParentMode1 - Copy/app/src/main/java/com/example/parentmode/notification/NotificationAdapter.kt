package com.example.parentmode.notification

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R

class NotificationAdapter(
    private var list: List<NotificationModel>,
    private val onClick: (NotificationModel) -> Unit   // ✅ ADD THIS (IMPORTANT)
) : RecyclerView.Adapter<NotificationAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivNotifIcon)
        val viewUnreadDot: View = view.findViewById(R.id.viewUnreadDot)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvMsg: TextView = view.findViewById(R.id.tvMsg)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvTagUrgent: TextView = view.findViewById(R.id.tvTagUrgent)
        val tvTagDetails: TextView = view.findViewById(R.id.tvTagDetails)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {

        val item = list[position]

        holder.tvTitle.text = item.title
        holder.tvMsg.text = item.message
        holder.tvTime.text = formatTimeAgo(item.time)

        // ✅ Click → Popup preview
        holder.itemView.setOnClickListener {
            onClick(item)
        }

        // Unread indicator
        holder.viewUnreadDot.visibility =
            if (item.isUnread) View.VISIBLE else View.GONE

        // Icon style
        when (item.iconType) {
            "PERSON" -> {
                holder.ivIcon.setBackgroundResource(R.drawable.bg_circle_blue)
                holder.ivIcon.setImageResource(android.R.drawable.ic_menu_myplaces)
            }

            "CHART" -> {
                holder.ivIcon.setBackgroundResource(R.drawable.bg_circle_gray)
                holder.ivIcon.setImageResource(android.R.drawable.ic_menu_recent_history)
            }

            "ALERT" -> {
                holder.ivIcon.setBackgroundResource(R.drawable.bg_circle_pink)
                holder.ivIcon.setImageResource(android.R.drawable.ic_dialog_alert)
            }

            "BOT" -> {
                holder.ivIcon.setBackgroundResource(R.drawable.bg_circle_pink)
                holder.ivIcon.setImageResource(android.R.drawable.ic_menu_info_details)
            }

            else -> {
                holder.ivIcon.setBackgroundResource(R.drawable.bg_circle_gray)
                holder.ivIcon.setImageResource(android.R.drawable.ic_menu_info_details)
            }
        }

        // Badge system
        when (item.tag) {
            "URGENT" -> {
                holder.tvTagUrgent.visibility = View.VISIBLE
                holder.tvTagDetails.visibility = View.GONE
            }

            "DETAILS" -> {
                holder.tvTagUrgent.visibility = View.GONE
                holder.tvTagDetails.visibility = View.VISIBLE
            }

            else -> {
                holder.tvTagUrgent.visibility = View.GONE
                holder.tvTagDetails.visibility = View.GONE
            }
        }
    }

    override fun getItemCount() = list.size

    fun update(newList: List<NotificationModel>) {
        list = newList
        notifyDataSetChanged()
    }

    // ─────────────────────────────────────────────
    // TIME FORMAT
    // ─────────────────────────────────────────────
    private fun formatTimeAgo(timeMs: Long): String {

        val diff = System.currentTimeMillis() - timeMs

        val mins = diff / 60_000
        val hours = diff / 3_600_000
        val days = diff / 86_400_000

        return when {
            mins < 60 -> "${mins}m ago"
            hours < 24 -> "${hours}h ago"
            else -> "${days}d ago"
        }
    }
}