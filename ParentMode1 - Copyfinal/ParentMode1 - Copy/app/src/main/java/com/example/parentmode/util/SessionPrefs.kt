package com.example.parentmode.util

import android.content.Context

class SessionPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("parentmode_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_USER_ID    = "user_id"
        private const val KEY_ROLE       = "role"
        private const val KEY_STUDENT_ID = "student_id"
        private const val KEY_PARENT_ID  = "parent_id"
    }

    fun saveSession(userId: String, role: String) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_ROLE, role)
            .apply()
    }

    fun setUserId(id: String) = prefs.edit().putString(KEY_USER_ID, id).apply()
    fun getUserId(): String?  = prefs.getString(KEY_USER_ID, null)
    fun getRole(): String?    = prefs.getString(KEY_ROLE, null)
    fun isParent(): Boolean   = getRole() == "parent"
    fun isStudent(): Boolean  = getRole() == "student"

    fun saveParentId(parentId: String) = prefs.edit().putString(KEY_PARENT_ID, parentId).apply()

    fun setStudentId(id: String) = prefs.edit().putString(KEY_STUDENT_ID, id).apply()
    fun getStudentId(): String?  = prefs.getString(KEY_STUDENT_ID, null)

    fun setParentId(id: String) = prefs.edit().putString(KEY_PARENT_ID, id).apply()
    fun getParentId(): String?  = prefs.getString(KEY_PARENT_ID, null)

    // ✅ Both clear() and clearSession() point to same logic
    fun clear()        = prefs.edit().clear().apply()
    fun clearSession() = prefs.edit().clear().apply()
}