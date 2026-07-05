package com.example.parentmode.todo

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R

class TodoCompletedAdapter(
    private val onDelete: (TodoEntity) -> Unit          // ← NEW
) : RecyclerView.Adapter<TodoCompletedAdapter.ViewHolder>() {

    private var list = listOf<TodoEntity>()

    fun submitList(newList: List<TodoEntity>) {
        list = newList
        notifyDataSetChanged()
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTitle    : TextView    = itemView.findViewById(R.id.tvTitle)
        val tvPriority : TextView    = itemView.findViewById(R.id.tvPriority)
        val tvDoneTime : TextView    = itemView.findViewById(R.id.tvDoneTime)
        val btnDelete  : ImageButton = itemView.findViewById(R.id.btnDelete)    // ← NEW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(
            LayoutInflater.from(parent.context)
                .inflate(R.layout.item_todo_completed, parent, false)
        )

    override fun getItemCount() = list.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]

        holder.tvTitle.text = item.title
        holder.tvTitle.paintFlags =
            holder.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        holder.tvPriority.text = item.priority

        val doneAgo = item.completedAt?.let {
            val mins = (System.currentTimeMillis() - it) / (1000 * 60)
            when {
                mins < 1  -> "Done just now"
                mins < 60 -> "Done ${mins}m ago"
                else      -> "Done ${mins / 60}h ago"
            }
        } ?: "Done"

        holder.tvDoneTime.text = doneAgo

        // ✅ Delete button
        holder.btnDelete.setOnClickListener { onDelete(item) }
    }
}