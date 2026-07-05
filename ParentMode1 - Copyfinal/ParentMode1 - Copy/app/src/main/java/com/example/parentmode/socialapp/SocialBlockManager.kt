package com.example.parentmode.socialapp

import android.content.Context

object SocialBlockManager {

    private const val PREF = "social_block"
    private const val BLOCK_TIME = 10 * 60 * 1000L // 10 min

    fun block(context: Context, pkg: String) {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs.edit().putLong(pkg, System.currentTimeMillis()).apply()
    }

    fun isBlocked(context: Context, pkg: String): Boolean {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        val start = prefs.getLong(pkg, 0L)
        if (start == 0L) return false

        return System.currentTimeMillis() - start < BLOCK_TIME
    }
}