package com.example.parentmode.firebase

import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.data.DailyReportEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import java.util.*

class FirestoreManager {

    private val db = FirebaseFirestore.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // ── Pairing ──────────────────────────────────────────────

    // After student connects, notify parent's Firestore doc
// After student connects, notify parent's Firestore doc
    suspend fun updateParentWithStudent(parentId: String, studentId: String) {
        // Update the pairing collection
        db.collection("users")
            .document(parentId)
            .set(
                mapOf(
                    "studentId" to studentId,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .await()
    }
    // Parent generates code and saves to Firestore
    suspend fun savePairingCode(
        parentId: String,
        studentId: String,
        code: String
    ) {
        val data = mapOf(
            "parentId"    to parentId,
            "studentId"   to studentId,
            "pairingCode" to code,
            "createdAt"   to System.currentTimeMillis()
        )
        db.collection("pairings")
            .document(code)
            .set(data)
            .await()
    }

    // Student enters code — fetch pairing from Firestore
    suspend fun getPairingByCode(code: String): Map<String, Any>? {
        val doc = db.collection("pairings")
            .document(code)
            .get()
            .await()
        return if (doc.exists()) doc.data else null
    }

    // ── Usage Sync ───────────────────────────────────────────

    // Student device uploads usage to Firestore
    suspend fun uploadUsageData(
        studentId: String,
        usageList: List<AppUsageEntity>
    ) {
        val today = dateFormat.format(Date())
        val batch = db.batch()

        usageList.forEach { usage ->
            val docRef = db.collection("usage")
                .document(studentId)
                .collection("daily")
                .document("${today}_${usage.packageName}")

            val data = mapOf(
                "studentId"       to studentId,
                "packageName"     to usage.packageName,
                "appName"         to usage.appName,
                "usageTimeMillis" to usage.usageTimeMillis,
                "date"            to today,
                "updatedAt"       to System.currentTimeMillis()
            )
            batch.set(docRef, data, SetOptions.merge())
        }

        batch.commit().await()
    }

    // Parent device downloads student usage from Firestore
    suspend fun getStudentUsageForDate(
        studentId: String,
        date: String
    ): List<Map<String, Any>> {
        val snapshot = db.collection("usage")
            .document(studentId)
            .collection("daily")
            .whereEqualTo("date", date)
            .get()
            .await()

        return snapshot.documents.mapNotNull { it.data }
    }

    // ── Daily Reports ────────────────────────────────────────

    // Student sends daily report to Firestore
    suspend fun uploadDailyReport(report: DailyReportEntity) {
        val data = mapOf(
            "studentId"            to report.studentId,
            "parentId"             to report.parentId,
            "date"                 to report.date,
            "totalScreenTimeMillis" to report.totalScreenTimeMillis,
            "topApps"              to report.topApps,
            "exceededLimits"       to report.exceededLimits,
            "reportSentAt"         to report.reportSentAt
        )

        db.collection("reports")
            .document(report.parentId)
            .collection("daily")
            .document(report.date)
            .set(data, SetOptions.merge())
            .await()
    }

    // Parent fetches all reports for their children
    suspend fun getReportsForParent(parentId: String): List<Map<String, Any>> {
        val snapshot = db.collection("reports")
            .document(parentId)
            .collection("daily")
            .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .await()

        return snapshot.documents.mapNotNull { it.data }
    }

    // ── Limits Sync ──────────────────────────────────────────

    // Parent sets limit — synced to Firestore so student device reads it
    suspend fun setAppLimit(
        studentId: String,
        packageName: String,
        dailyLimitMinutes: Int,
        isBlocked: Boolean
    ) {
        val data = mapOf(
            "packageName"       to packageName,
            "dailyLimitMinutes" to dailyLimitMinutes,
            "isBlocked"         to isBlocked,
            "updatedAt"         to System.currentTimeMillis()
        )

        db.collection("limits")
            .document(studentId)
            .collection("apps")
            .document(packageName)
            .set(data, SetOptions.merge())
            .await()
    }

    // Student device reads limits set by parent
    suspend fun getLimitsForStudent(studentId: String): List<Map<String, Any>> {
        val snapshot = db.collection("limits")
            .document(studentId)
            .collection("apps")
            .get()
            .await()

        return snapshot.documents.mapNotNull { it.data }
    }

    // ── FCM Token ────────────────────────────────────────────

    // Save FCM token so parent receives push notifications
    suspend fun saveFcmToken(userId: String, token: String, role: String) {
        val data = mapOf(
            "fcmToken"  to token,
            "role"      to role,
            "updatedAt" to System.currentTimeMillis()
        )
        db.collection("users")
            .document(userId)
            .set(data, SetOptions.merge())
            .await()
    }
    suspend fun confirmPairing(
        parentId: String,
        code: String,
        studentId: String
    ) {
        db.collection("pairings").document(code)
            .update(
                mapOf(
                    "studentId"   to studentId,
                    "confirmedAt" to System.currentTimeMillis(),
                    "status"      to "confirmed"
                )
            )
            .await()
    }
    suspend fun signInAnonymously(): String {
        val result = FirebaseAuth.getInstance()
            .signInAnonymously()
            .await()
        return result.user!!.uid
    }


    fun isSignedIn(): Boolean {
        return FirebaseAuth.getInstance().currentUser != null
    }

    val currentUserId: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    suspend fun getParentFcmToken(parentId: String): String? {
        val doc = db.collection("users")
            .document(parentId)
            .get()
            .await()
        return doc.getString("fcmToken")
    }

    fun confirmPairing(parentId: String, code2: String) {}
}