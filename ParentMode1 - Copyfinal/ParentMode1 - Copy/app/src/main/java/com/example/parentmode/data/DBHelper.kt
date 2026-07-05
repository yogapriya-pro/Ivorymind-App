package com.example.parentmode.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) :
    SQLiteOpenHelper(context, "UserDB", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "name TEXT," +
                    "email TEXT UNIQUE," +
                    "age TEXT," +
                    "password TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }

    // Insert user
    fun insertUser(name: String, email: String, age: String, password: String): Boolean {
        val db = this.writableDatabase
        val values = ContentValues()

        values.put("name", name)
        values.put("email", email)
        values.put("age", age)
        values.put("password", password)

        val result = db.insert("users", null, values)
        return result != -1L
    }

    // Check login
    fun checkUser(email: String, password: String): Boolean {
        val db = this.readableDatabase
        val cursor = db.rawQuery(
            "SELECT * FROM users WHERE email=? AND password=?",
            arrayOf(email, password)
        )

        val exists = cursor.count > 0
        cursor.close()
        return exists
    }
    fun deleteAllUsers(): Boolean {
        val db = this.writableDatabase
        val result = db.delete("users", null, null)
        db.close()
        return result > 0
    }
}