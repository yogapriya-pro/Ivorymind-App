package com.example.parentmode

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.notification.NotificationModel
import com.example.parentmode.notification.NotificationStore
import com.example.parentmode.notification.NotificationAdapter
import com.example.parentmode.notification.InsightAlert
import com.example.parentmode.notification.NotificationDatabase
class NotificationActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: NotificationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notification)

        recyclerView = findViewById(R.id.recyclerNotifications)
        emptyView = findViewById(R.id.tvEmpty)

        adapter = NotificationAdapter(emptyList()) { notification ->

            AlertDialog.Builder(this)
                .setTitle(notification.title)
                .setMessage(notification.message)
                .setPositiveButton("OK", null)
                .show()
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        loadNotifications()
    }

    // 🔥 IMPORTANT: always reload when screen opens
    override fun onResume() {
        super.onResume()
        loadNotifications()
    }

    private fun loadNotifications() {

        val list = NotificationStore.getAll(this) // 🔥 safest option

        adapter.update(list)

        emptyView.visibility =
            if (list.isEmpty()) View.VISIBLE else View.GONE
    }
}