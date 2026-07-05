package com.example.parentmode.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parentmode.data.AppLimitEntity
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.data.ParentChildEntity
import com.example.parentmode.manager.LimitManager
import com.example.parentmode.manager.PairingManager
import com.example.parentmode.manager.UsageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ParentViewModel(application: Application) : AndroidViewModel(application) {

    private val pairingManager = PairingManager(application)
    private val usageManager   = UsageManager(application)
    private val limitManager   = LimitManager(application)

    private val _children        = MutableStateFlow<List<ParentChildEntity>>(emptyList())
    val children: StateFlow<List<ParentChildEntity>> = _children

    private val _usageList       = MutableStateFlow<List<AppUsageEntity>>(emptyList())
    val usageList: StateFlow<List<AppUsageEntity>> = _usageList

    private val _limits          = MutableStateFlow<List<AppLimitEntity>>(emptyList())
    val limits: StateFlow<List<AppLimitEntity>> = _limits

    private val _totalScreenTime = MutableStateFlow(0L)
    val totalScreenTime: StateFlow<Long> = _totalScreenTime

    private val _generatedCode   = MutableStateFlow<String?>(null)
    val generatedCode: StateFlow<String?> = _generatedCode

    private val _error           = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // ── Pairing ──────────────────────────────────────────────

    fun generateCode(parentId: String) {
        viewModelScope.launch {
            try {
                val code = pairingManager.generatePairCode(parentId)
                _generatedCode.value = code
            } catch (e: Exception) {
                _error.value = "Failed to generate code: ${e.message}"
            }
        }
    }

    fun loadChildren(parentId: String) {
        viewModelScope.launch {
            try {
                val remote = pairingManager.getChildrenFromFirestore(parentId)
                Log.d("PAIRING", "Children from Firestore: ${remote.size}")
                if (remote.isNotEmpty()) {
                    _children.value = remote
                } else {
                    val local = pairingManager.getChildren(parentId)
                    Log.d("PAIRING", "Children from Room: ${local.size}")
                    _children.value = local
                }
            } catch (e: Exception) {
                Log.e("PAIRING", "loadChildren failed: ${e.message}")
                _error.value = e.message
                _children.value = pairingManager.getChildren(parentId)
            }
        }
    }

    fun verifyCode(code: String, onResult: (ParentChildEntity?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                pairingManager.verifyCode(code)
            } catch (e: Exception) {
                _error.value = "Failed to verify code: ${e.message}"
                null
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun confirmStudentPairing(
        parentId: String,
        code: String,
        studentId: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                pairingManager.confirmStudentPairing(parentId, code, studentId)
            } catch (e: Exception) {
                _error.value = "Failed to confirm pairing: ${e.message}"
            }
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    // ── Usage ────────────────────────────────────────────────

    fun loadTodayUsage(studentId: String) {
        viewModelScope.launch {
            try {
                usageManager.collectAndSaveUsage(studentId)
                _usageList.value = usageManager.getUsageForToday(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun loadTotalScreenTime(studentId: String) {
        viewModelScope.launch {
            try {
                _totalScreenTime.value = usageManager.getTotalScreenTimeToday(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    // ── Limits ───────────────────────────────────────────────

    fun setAppLimit(studentId: String, packageName: String, minutes: Int) {
        viewModelScope.launch {
            try {
                limitManager.setAppLimit(studentId, packageName, minutes)
                loadLimits(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun blockApp(studentId: String, packageName: String) {
        viewModelScope.launch {
            try {
                limitManager.blockApp(studentId, packageName)
                loadLimits(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun removeLimit(studentId: String, packageName: String) {
        viewModelScope.launch {
            try {
                limitManager.removeLimit(studentId, packageName)
                loadLimits(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun loadLimits(studentId: String)
    {
        viewModelScope.launch {
            try {
                _limits.value = limitManager.getAllLimits(studentId)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    // ── Util ─────────────────────────────────────────────────

    fun clearError() {
        _error.value = null
    }
}