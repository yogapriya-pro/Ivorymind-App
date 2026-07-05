package com.example.parentmode.data

import androidx.room.*

@Dao
interface ParentChildDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPair(entity: ParentChildEntity)     // ✅ called by repository

    @Query("SELECT * FROM parent_child WHERE pairingCode = :code LIMIT 1")
    suspend fun getPairByCode(code: String): ParentChildEntity?  // ✅ called by repository

    @Query("SELECT * FROM parent_child WHERE parentId = :parentId")
    suspend fun getChildren(parentId: String): List<ParentChildEntity>  // ✅ called by repository

    @Query("SELECT * FROM parent_child WHERE studentId = :studentId LIMIT 1")
    suspend fun getByStudentId(studentId: String): ParentChildEntity?

    // ✅ alias used by PairingManager
    suspend fun insert(entity: ParentChildEntity) = insertPair(entity)

    @Query("SELECT * FROM parent_child WHERE parentId = :parentId")
    suspend fun getByParentId(parentId: String): List<ParentChildEntity>
}