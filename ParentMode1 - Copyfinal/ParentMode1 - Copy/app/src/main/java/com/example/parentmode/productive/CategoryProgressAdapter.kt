package com.example.parentmode.productive

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.ProductiveActivity.CategoryProgress
import com.example.parentmode.databinding.ItemCategoryProgressBinding

class CategoryProgressAdapter : ListAdapter<CategoryProgress, CategoryProgressAdapter.VH>(DIFF) {
    // ✅ ADD THIS
    init {
        setHasStableIds(true)
    }

    // ✅ ADD THIS
    override fun getItemId(position: Int): Long {
        return getItem(position).categoryName.hashCode().toLong()
    }



    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCategoryProgressBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemCategoryProgressBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(cat: CategoryProgress) {
            b.tvCategoryEmoji.text = cat.iconEmoji
            b.tvCategoryName.text = cat.categoryName
            b.tvCategoryTime.text = formatMs(cat.timeSpentMs)

            val pct = ((cat.score / cat.maxScore) * 100).toInt().coerceIn(0, 100)
            b.progressCategory.progress = pct
            b.tvCategoryPercent.text = "$pct%"

            // Color the progress bar by productive status
            val tintColor = when {
                cat.categoryName.contains("Social") || cat.categoryName.contains("Gaming")
                        || cat.categoryName.contains("Entertainment") -> 0xFFFF4757.toInt()
                pct >= 80 -> 0xFF1DB954.toInt()
                pct >= 50 -> 0xFF1A6BFF.toInt()
                else -> 0xFFFFA502.toInt()
            }
            b.progressCategory.progressTintList =
                android.content.res.ColorStateList.valueOf(tintColor)
        }

        private fun formatMs(ms: Long): String {
            val totalMin = ms / 60_000
            val hrs = totalMin / 60
            val mins = totalMin % 60
            return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<CategoryProgress>() {
            override fun areItemsTheSame(a: CategoryProgress, b: CategoryProgress) =
                a.categoryName == b.categoryName
            override fun areContentsTheSame(a: CategoryProgress, b: CategoryProgress) =
                a == b
        }
    }
}