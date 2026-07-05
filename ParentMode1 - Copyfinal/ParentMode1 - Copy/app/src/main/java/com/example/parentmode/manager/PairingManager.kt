package com.example.parentmode.manager

import android.content.Context
import com.example.parentmode.data.AppDatabase
import com.example.parentmode.data.ParentChildEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class PairingManager(private val context: Context) {

    private val db  = FirebaseFirestore.getInstance()
    private val dao by lazy {
        AppDatabase.getInstance(context).parentChildDao()  // ✅ getInstance not getDatabase
    }

    // ── 1. Generate code (PARENT device) ─────────────────────────────
    suspend fun generatePairCode(parentId: String): String {
        val code = String.format("%06d", Random.nextInt(100000, 999999))

        db.collection("pairCodes").document(code).set(
            mapOf(
                "parentId"  to parentId,
                "code"      to code,
                "status"    to "pending",
                "createdAt" to Timestamp.now()
            )
        ).await()

        return code
    }

    // ── 2. Verify code (STUDENT device) ──────────────────────────────
    suspend fun verifyCode(code: String): ParentChildEntity? {
        return try {
            val doc = db.collection("pairCodes").document(code).get().await()

            if (!doc.exists()) return null
            if (doc.getString("status") == "linked") return null

            val parentId = doc.getString("parentId") ?: return null

            ParentChildEntity(
                parentId    = parentId,
                studentId   = "",        // ✅ fixed field name
                pairingCode = code,      // ✅ fixed field name
                isConnected = false      // ✅ fixed field name
            )
        } catch (e: Exception) {
            null
        }
    }

    // ── 3. Confirm pairing (STUDENT device) ──────────────────────────
    suspend fun confirmStudentPairing(
        parentId:  String,
        code:      String,
        studentId: String
    ) {
        // Mark code as linked
        db.collection("pairCodes").document(code).update(
            mapOf(
                "status"    to "linked",
                "studentId" to studentId,
                "linkedAt"  to Timestamp.now()
            )
        ).await()

        // Parent → Student
        db.collection("parentStudentLinks")
            .document(parentId)
            .collection("students")
            .document(studentId)
            .set(mapOf(
                "studentId"  to studentId,
                "linkedAt"   to Timestamp.now(),
                "deviceName" to android.os.Build.MODEL
            )).await()

        // Student → Parent
        db.collection("studentParentLinks")
            .document(studentId)
            .set(mapOf(
                "parentId" to parentId,
                "linkedAt" to Timestamp.now()
            )).await()

        // Save to Room
        dao.insert(                          // ✅ fixed method name
            ParentChildEntity(
                parentId    = parentId,
                studentId   = studentId,     // ✅ fixed field name
                pairingCode = code,          // ✅ fixed field name
                isConnected = true           // ✅ fixed field name
            )
        )
    }

    // ── 4. redeemPairCode = verifyCode + confirmStudentPairing ────────
    suspend fun redeemPairCode(code: String, studentId: String): Boolean {
        val pairing = verifyCode(code) ?: return false
        confirmStudentPairing(pairing.parentId, code, studentId)
        return true
    }

    // ── 5. Get children from Firestore (PARENT device) ────────────────
    suspend fun getChildrenFromFirestore(parentId: String): List<ParentChildEntity> {
        return try {
            val snapshot = db.collection("parentStudentLinks")
                .document(parentId)
                .collection("students")
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                val sId = doc.getString("studentId") ?: return@mapNotNull null
                ParentChildEntity(
                    parentId    = parentId,
                    studentId   = sId,       // ✅ fixed field name
                    pairingCode = "",        // ✅ fixed field name
                    isConnected = true       // ✅ fixed field name
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ── 6. Get children from Room DB (local fallback) ─────────────────
    suspend fun getChildren(parentId: String): List<ParentChildEntity> {
        return try {
            dao.getByParentId(parentId)      // ✅ fixed method name
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ── 7. Get linked students as raw maps (ParentDashboard spinner) ──
    suspend fun getLinkedStudents(parentId: String): List<Map<String, Any>> {
        return try {
            val snapshot = db.collection("parentStudentLinks")
                .document(parentId)
                .collection("students")
                .get()
                .await()
            snapshot.documents.mapNotNull { it.data }
        } catch (e: Exception) {
            emptyList()
        }
    }
}