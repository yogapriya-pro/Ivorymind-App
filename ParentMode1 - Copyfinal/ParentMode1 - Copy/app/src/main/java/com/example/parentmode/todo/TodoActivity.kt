package com.example.parentmode.todo

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.UseActivity
import com.example.parentmode.HomeActivity
import com.example.parentmode.InsightsActivity
import com.example.parentmode.ProfileActivity
import com.example.parentmode.ProductiveActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.*

class TodoActivity : AppCompatActivity() {

    private lateinit var viewModel: TodoViewModel
    private lateinit var pendingAdapter: TodoAdapter
    private lateinit var completedAdapter: TodoCompletedAdapter
    private var completedVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_todo)

        requestNotificationPermission()
        TodoNotificationHelper.createChannel(this)
        setupViewModel()
        setupAdapters()
        setupObservers()
        setupToggle()
        setupFooter()

        findViewById<FloatingActionButton>(R.id.fabAddTask).setOnClickListener {
            showAddTaskDialog()
        }
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
    // ─────────────────────────────────────────────────────────────────────────
    // Permission
    // ─────────────────────────────────────────────────────────────────────────
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101
                )
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ViewModel
    // ─────────────────────────────────────────────────────────────────────────
    private fun setupViewModel() {
        val dao    = TodoDatabase.getInstance(this).todoDao()
        val repo   = TodoRepository(dao)
        val appCtx = applicationContext

        viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                override fun <T : androidx.lifecycle.ViewModel> create(c: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return TodoViewModel(repo, appCtx) as T
                }
            }
        )[TodoViewModel::class.java]
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Adapters
    // ─────────────────────────────────────────────────────────────────────────
    private fun setupAdapters() {
        // Pending
        pendingAdapter = TodoAdapter(
            onComplete = { task -> viewModel.completeTask(task) },
            onDelete   = { task ->
                confirmDelete("Delete \"${task.title}\"?") {
                    viewModel.deleteTask(task)
                }
            }
        )
        findViewById<RecyclerView>(R.id.recyclerPending).apply {
            layoutManager = LinearLayoutManager(this@TodoActivity)
            adapter = pendingAdapter
        }

        // Completed
        completedAdapter = TodoCompletedAdapter(
            onDelete = { task ->
                confirmDelete("Remove \"${task.title}\" from history?") {
                    viewModel.deleteTask(task)
                }
            }
        )
        findViewById<RecyclerView>(R.id.recyclerCompleted).apply {
            layoutManager = LinearLayoutManager(this@TodoActivity)
            adapter = completedAdapter
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Observers
    // ─────────────────────────────────────────────────────────────────────────
    private fun setupObservers() {
        val tvStreakCount    = findViewById<TextView>(R.id.tvStreakCount)
        val tvNextMilestone = findViewById<TextView>(R.id.tvNextMilestone)
        val streakProgress  = findViewById<ProgressBar>(R.id.streakProgress)
        val tvPendingCount  = findViewById<TextView>(R.id.tvPendingCount)
        val tvCompletedHdr  = findViewById<TextView>(R.id.tvCompletedHeader)

        // Pending tasks
        viewModel.pendingTasks.observe(this) { tasks ->
            pendingAdapter.submitList(tasks)
            tvPendingCount.text = "${tasks.size} Pending"
        }

        // Completed tasks
        viewModel.completedTasks.observe(this) { tasks ->
            completedAdapter.submitList(tasks)
            tvCompletedHdr.text = "COMPLETED TASKS (${tasks.size})"
        }

        // Streak
        viewModel.currentStreak.observe(this) { streak ->
            if (streak == 0) {
                tvStreakCount.text    = "Start Today!"
                tvNextMilestone.text = "Complete a task to begin"
                streakProgress.progress = 0
            } else {
                tvStreakCount.text = if (streak == 1) "1 Day" else "$streak Days"
                val next = StreakManager.getNextMilestone(streak)
                tvNextMilestone.text    = "Next Milestone: $next"
                streakProgress.max      = next
                streakProgress.progress = streak
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Toggle completed section
    // ─────────────────────────────────────────────────────────────────────────
    private fun setupToggle() {
        val recyclerCompleted = findViewById<RecyclerView>(R.id.recyclerCompleted)
        val tvToggle          = findViewById<TextView>(R.id.tvToggleCompleted)

        findViewById<LinearLayout>(R.id.completedHeader).setOnClickListener {
            completedVisible = !completedVisible
            recyclerCompleted.visibility =
                if (completedVisible) View.VISIBLE else View.GONE
            tvToggle.text = if (completedVisible) "▲" else "▼"
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Add Task Bottom Sheet
    // ─────────────────────────────────────────────────────────────────────────
    private fun showAddTaskDialog() {
        val dialog = BottomSheetDialog(this)
        val view   = layoutInflater.inflate(R.layout.dialog_add_task, null)
        dialog.setContentView(view)

        // Views
        val inputTask       = view.findViewById<EditText>(R.id.dlgInputTask)
        val inputApp        = view.findViewById<EditText>(R.id.dlgInputApp)
        val spinnerPriority = view.findViewById<Spinner>(R.id.dlgSpinnerPriority)
        val startBtn        = view.findViewById<Button>(R.id.dlgStartTimeBtn)
        val endBtn          = view.findViewById<Button>(R.id.dlgEndTimeBtn)
        val addBtn          = view.findViewById<Button>(R.id.dlgAddButton)
        val cbDaily         = view.findViewById<CheckBox>(R.id.dlgCheckDaily)
        val tvDate          = view.findViewById<TextView>(R.id.dlgTvDate)
        val datePicker      = view.findViewById<View>(R.id.dlgDatePicker)

        // Priority spinner
        spinnerPriority.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("High", "Medium", "Low")
        )

        var startTime    = 0L
        var endTime      = 0L
        var selectedDate = Calendar.getInstance()   // defaults to today

        // ── Date picker ───────────────────────────────────────────────────────
        datePicker.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    selectedDate = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, day)
                    }
                    val today = Calendar.getInstance()
                    tvDate.text = if (
                        year  == today.get(Calendar.YEAR) &&
                        month == today.get(Calendar.MONTH) &&
                        day   == today.get(Calendar.DAY_OF_MONTH)
                    ) "Today"
                    else "%02d/%02d/%04d".format(day, month + 1, year)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // ── Start time ────────────────────────────────────────────────────────
        startBtn.setOnClickListener {
            val cal = Calendar.getInstance()
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    // Apply selected date + chosen time
                    val taskCal = (selectedDate.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    startTime = taskCal.timeInMillis
                    startBtn.text = "%02d:%02d %s".format(
                        if (hour % 12 == 0) 12 else hour % 12,
                        minute,
                        if (hour < 12) "AM" else "PM"
                    )
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
            ).show()
        }

        // ── End time ──────────────────────────────────────────────────────────
        endBtn.setOnClickListener {
            val cal = Calendar.getInstance()
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    val taskCal = (selectedDate.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    endTime = taskCal.timeInMillis
                    endBtn.text = "%02d:%02d %s".format(
                        if (hour % 12 == 0) 12 else hour % 12,
                        minute,
                        if (hour < 12) "AM" else "PM"
                    )
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
            ).show()
        }

        // ── Add button ────────────────────────────────────────────────────────
        addBtn.setOnClickListener {
            val title = inputTask.text.toString().trim()

            when {
                title.isEmpty() -> {
                    Toast.makeText(this, "Please enter a task name", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                startTime == 0L -> {
                    Toast.makeText(this, "Please select a start time", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                endTime == 0L -> {
                    Toast.makeText(this, "Please select an end time", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                endTime <= startTime -> {
                    Toast.makeText(this, "End time must be after start time", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            }

            viewModel.addTask(
                title    = title,
                app      = inputApp.text.toString().trim(),
                start    = startTime,
                end      = endTime,
                priority = spinnerPriority.selectedItem.toString(),
                isDaily  = cbDaily?.isChecked ?: false
            )

            Toast.makeText(this, "Task added! Reminders scheduled ✅", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }

        dialog.show()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Delete confirmation dialog
    // ─────────────────────────────────────────────────────────────────────────
    private fun confirmDelete(message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("Delete Task")
            .setMessage(message)
            .setPositiveButton("Delete") { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Bottom Navigation
    // ─────────────────────────────────────────────────────────────────────────
    private fun setupFooter() {
        findViewById<LinearLayout>(R.id.nav_home).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_todo).setOnClickListener {
            // already on this screen — do nothing
        }
        findViewById<LinearLayout>(R.id.nav_usage).setOnClickListener {
            startActivity(Intent(this, UseActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_productive).setOnClickListener {
            startActivity(Intent(this, ProductiveActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_insights).setOnClickListener {
            startActivity(Intent(this, InsightsActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_profile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }
}