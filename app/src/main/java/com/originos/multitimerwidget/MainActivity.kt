package com.originos.multitimerwidget

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var activeListContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestNotificationPermissionIfNeeded()

        val etLabel = findViewById<EditText>(R.id.et_label)
        val etDays = findViewById<EditText>(R.id.et_days)
        val etHours = findViewById<EditText>(R.id.et_hours)
        val etMinutes = findViewById<EditText>(R.id.et_minutes)
        val btnStart = findViewById<Button>(R.id.btn_start_timer)
        val btnOriginOsBattery = findViewById<Button>(R.id.btn_originos_battery)
        activeListContainer = findViewById(R.id.active_list_container)

        btnOriginOsBattery.setOnClickListener {
            openOriginOsPermissions()
        }

        btnStart.setOnClickListener {
            val label = etLabel.text.toString().trim()
            val days = etDays.text.toString().toIntOrNull() ?: 0
            val hours = etHours.text.toString().toIntOrNull() ?: 0
            val minutes = etMinutes.text.toString().toIntOrNull() ?: 0

            if (days == 0 && hours == 0 && minutes == 0) {
                Toast.makeText(this, "Enter at least 1 minute", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            TimerStorage.addTimer(this, label, days, hours, minutes)
            TimerWidgetProvider.refreshAllWidgets(this)

            etLabel.text.clear()
            etDays.text.clear()
            etHours.text.clear()
            etMinutes.text.clear()
            renderInAppList()
            Toast.makeText(this, "Timer added to OriginOS widget!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        TimerStorage.checkExpiredAndSchedule(this)
        renderInAppList()
    }

    @SuppressLint("BatteryLife")
    private fun openOriginOsPermissions() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            } else {
                Toast.makeText(this, "OriginOS battery & exact alarm permissions are already active!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderInAppList() {
        activeListContainer.removeAllViews()
        val timers = TimerStorage.getTimers(this)
        if (timers.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No active timers yet."
                setPadding(0, 16, 0, 16)
            }
            activeListContainer.addView(tv)
            return
        }

        for (timer in timers) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 16, 0, 16)
            }
            val info = TextView(this).apply {
                text = "${timer.label}  —  ${TimerStorage.formatRemaining(timer.endTimeMillis)}"
                textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val delBtn = Button(this).apply {
                text = "Delete"
                setOnClickListener {
                    TimerStorage.deleteTimer(this@MainActivity, timer.id)
                    TimerWidgetProvider.refreshAllWidgets(this@MainActivity)
                    renderInAppList()
                }
            }
            row.addView(info)
            row.addView(delBtn)
            activeListContainer.addView(row)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    2001
                )
            }
        }
    }
}
