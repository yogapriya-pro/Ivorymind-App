package com.example.parentmode.todo

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import java.text.SimpleDateFormat
import java.util.*

class TodoAdapter(
    private val onComplete: (TodoEntity) -> Unit,
    private val onDelete: (TodoEntity) -> Unit          // ← NEW
) : RecyclerView.Adapter<TodoAdapter.ViewHolder>() {

    private var list = listOf<TodoEntity>()

    fun submitList(newList: List<TodoEntity>) {
        list = newList
        notifyDataSetChanged()
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cbComplete  : CheckBox    = itemView.findViewById(R.id.cbComplete)
        val tvTitle     : TextView    = itemView.findViewById(R.id.tvTitle)
        val tvPriority  : TextView    = itemView.findViewById(R.id.tvPriority)
        val tvTime      : TextView    = itemView.findViewById(R.id.tvTime)
        val tvUrgent    : TextView    = itemView.findViewById(R.id.tvUrgent)
        val btnDelete   : ImageButton = itemView.findViewById(R.id.btnDelete)   // ← NEW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_todo, parent, false))

    override fun getItemCount() = list.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]

        holder.tvTitle.text    = item.title
        holder.tvPriority.text = item.priority

        val badgeColor = when (item.priority) {
            "High"   -> Color.parseColor("#CC3333")
            "Medium" -> Color.parseColor("#B07800")
            else     -> Color.parseColor("#2A5080")
        }
        holder.tvPriority.setBackgroundColor(badgeColor)

        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val now = System.currentTimeMillis()
        val dateLabel = if (isToday(item.startTime)) "Today" else "Tomorrow"
        holder.tvTime.text = "$dateLabel, ${sdf.format(Date(item.startTime))}"

        val hoursUntil = (item.startTime - now) / (1000 * 60 * 60)
        holder.tvUrgent.text = if (hoursUntil in 0..2) "Urgent" else "Scheduled"
        holder.tvUrgent.setTextColor(
            if (hoursUntil in 0..2) Color.parseColor("#FF6B6B")
            else Color.parseColor("#7A9CC0")
        )

        holder.cbComplete.isChecked = false
        holder.cbComplete.setOnClickListener { onComplete(item) }

        // ✅ Delete button
        holder.btnDelete.setOnClickListener { onDelete(item) }
    }

    private fun isToday(time: Long): Boolean {
        val cal1 = Calendar.getInstance().apply { timeInMillis = time }
        val cal2 = Calendar.getInstance()
        return cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR) &&
                cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
    }
}