package com.example.parentmode.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "parent_child")
data class ParentChildEntity(
    @PrimaryKey(autoGenerate = true)
    val id:           Int     = 0,
    val parentId:     String  = "",
    val studentId:    String  = "",   // ✅ was childId
    val pairingCode:  String  = "",   // ✅ was pairCode
    val isConnected:  Boolean = false // ✅ was isPaired
)