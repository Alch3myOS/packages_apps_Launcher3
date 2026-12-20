/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.quickstep.views

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock

internal data class SystemInfoSnapshot(
    val totalMemoryBytes: Long,
    val availableMemoryBytes: Long,
    val freeStorageBytes: Long,
    val batteryPercent: Int,
    val batteryTemperatureTenthsC: Int,
    val thermalStatus: Int,
    val uptimeMillis: Long,
    val activeTaskCount: Int,
)

/** Reads system telemetry through public Android framework APIs only. */
internal class SystemInfoProvider(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = appContext.getSystemService(PowerManager::class.java)
    private val batteryManager = appContext.getSystemService(BatteryManager::class.java)
    private val memoryInfo = ActivityManager.MemoryInfo()
    private val storage = StatFs(Environment.getDataDirectory().path)
    private val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    fun read(activeTaskCount: Int): SystemInfoSnapshot {
        activityManager.getMemoryInfo(memoryInfo)
        storage.restat(Environment.getDataDirectory().path)

        val batteryIntent =
            appContext.registerReceiver(null, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
        val reportedLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val reportedScale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercent =
            if (reportedLevel >= 0 && reportedScale > 0) {
                ((reportedLevel * 100f) / reportedScale).toInt().coerceIn(0, 100)
            } else {
                batteryManager
                    ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    ?.takeIf { it >= 0 }
                    ?.coerceIn(0, 100) ?: 0
            }

        return SystemInfoSnapshot(
            totalMemoryBytes = memoryInfo.totalMem,
            availableMemoryBytes = memoryInfo.availMem.coerceAtMost(memoryInfo.totalMem),
            freeStorageBytes = storage.availableBytes,
            batteryPercent = batteryPercent,
            batteryTemperatureTenthsC =
                batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1,
            thermalStatus = powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE,
            uptimeMillis = SystemClock.elapsedRealtime(),
            activeTaskCount = activeTaskCount,
        )
    }
}
