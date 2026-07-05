package com.example.parentmode.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AppLimitDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setLimit(entity: AppLimitEntity)

    @Query("SELECT * FROM app_limits WHERE studentId = :studentId")
    suspend fun getLimitsForStudent(studentId: String): List<AppLimitEntity>

    @Query("SELECT * FROM app_limits WHERE studentId = :studentId AND packageName = :pkg LIMIT 1")
    suspend fun getLimitForApp(studentId: String, pkg: String): AppLimitEntity?

    @Query("DELETE FROM app_limits WHERE studentId = :studentId AND packageName = :pkg")
    suspend fun removeLimit(studentId: String, pkg: String)
}
