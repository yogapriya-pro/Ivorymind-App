package com.example.parentmode.notification

object BlockedAppsStore {

    private val blockedApps = mutableSetOf<String>()

    fun block(pkg: String) {
        blockedApps.add(pkg)
    }

    fun unblock(pkg: String) {
        blockedApps.remove(pkg)
    }

    fun isBlocked(pkg: String): Boolean {
        return blockedApps.contains(pkg)
    }

    fun getAll() = blockedApps
}