package com.example.parentmode.productive

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

class ProductivityViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProductivityRepository(application)

    private val _data = MutableLiveData<ProductivityData>()
    val data: LiveData<ProductivityData> = _data

    private val _report = MutableLiveData<String>()
    val report: LiveData<String> = _report

    fun load() {
        val result = repo.getProductivityData()
        _data.postValue(result)
        generateReport(result)
    }

    private fun generateReport(data: ProductivityData) {

        val hours = data.focusTime / (1000 * 60 * 60)

        val text = when {
            hours > 6 -> "🔥 Highly productive day!"
            hours > 3 -> "👍 Balanced productivity"
            else -> "⚠️ Low focus — reduce distractions"
        }

        _report.postValue(text)
    }

    fun topApps(): List<Pair<String, Long>> {
        return _data.value?.appUsage
            ?.toList()
            ?.sortedByDescending { it.second }
            ?.take(5)
            ?: emptyList()
    }
}