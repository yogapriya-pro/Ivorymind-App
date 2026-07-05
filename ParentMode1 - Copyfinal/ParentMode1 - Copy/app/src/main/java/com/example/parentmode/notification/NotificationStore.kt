package com.example.parentmode.notification

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object NotificationStore {

    private const val PREF = "notif_history"
    private const val KEY = "list"

    private val gson = Gson()

    // ADD
    fun add(context: Context, item: NotificationModel) {
        val list = getAll(context).toMutableList()
        list.add(0, item)
        save(context, list)
    }

    // GET ALL
    fun getAll(context: Context): List<NotificationModel> {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY, null) ?: return emptyList()

        return try {
            val type = object : TypeToken<List<NotificationModel>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // FILTER
    fun getByType(context: Context, typeFilter: String): List<NotificationModel> {
        val list = getAll(context)

        return if (typeFilter == "ALL") list
        else list.filter { it.type == typeFilter }
    }

    // DELETE
    fun delete(context: Context, index: Int) {
        val list = getAll(context).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            save(context, list)
        }
    }

    // MARK READ
    fun markAllRead(context: Context) {
        val updated = getAll(context).map {
            it.copy(isUnread = false)
        }
        save(context, updated)
    }

    // REPLACE ALL
    fun replaceAll(context: Context, list: List<NotificationModel>) {
        save(context, list)
    }

    // SAVE
    private fun save(context: Context, list: List<NotificationModel>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, gson.toJson(list))
            .apply()
    }
}