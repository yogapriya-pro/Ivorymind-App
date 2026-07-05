package com.example.parentmode.notification

object NotificationDatabase {

    private val list = mutableListOf<NotificationModel>()

    fun save(model: NotificationModel) {
        list.add(0, model)
    }

    fun getAll() = list

    fun getByCategory(type: String) =
        list.filter { it.category == type }

    fun clear() {
        list.clear()
    }
}