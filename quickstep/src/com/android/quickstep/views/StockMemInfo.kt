/*
 * Copyright (C) 2022 Project Kaleidoscope
 *               2024-2026 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.quickstep.views

import android.app.ActivityManager
import android.content.Context
import android.text.format.Formatter
import android.util.Log
import com.android.internal.util.MemInfoReader
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import java.io.BufferedReader
import java.io.FileReader
import java.io.IOException
import java.util.Locale

internal class StockMemInfo(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val memInfo = ActivityManager.MemoryInfo()
    private val memInfoReader = MemInfoReader()
    private val totalResult: String = formatTotalMemory()

    fun read(): String {
        memInfoReader.readMemInfo()
        val freeMemory =
            memInfoReader.freeSize + memInfoReader.cachedSize + getTotalBackgroundMemory()
        val zramSize = getZramSize()
        val total =
            if (zramSize > 0) {
                "$totalResult + ${Formatter.formatShortFileSize(context, zramSize)}"
            } else {
                totalResult
            }
        return String.format(
            Locale.getDefault(),
            context.getString(R.string.meminfo_text),
            Formatter.formatShortFileSize(context, freeMemory),
            total,
        )
    }

    private fun formatTotalMemory(): String {
        activityManager.getMemoryInfo(memInfo)
        val totalMemoryGB = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val roundedMemoryGB = roundToNearestKnownRamSize(totalMemoryGB)
        return "$roundedMemoryGB GB"
    }

    private fun roundToNearestKnownRamSize(memoryGB: Double): Int {
        val knownSizes = intArrayOf(1, 2, 3, 4, 6, 8, 10, 12, 16, 32, 48, 64)
        if (memoryGB <= 0) return 1
        for (size in knownSizes) {
            if (memoryGB <= size) return size
        }
        return knownSizes.last()
    }

    private fun getZramSize(): Long {
        if (!LauncherPrefs.RECENTS_MEMINFO_ZRAM.get(context)) return 0

        var zramSize = 0L

        try {
            BufferedReader(FileReader("/sys/block/zram0/disksize")).use { reader ->
                reader.readLine()?.trim()?.let { zramSize = it.toLong() }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Primary ZRAM location failed, trying fallback", e)
        } catch (e: NumberFormatException) {
            Log.w(TAG, "Primary ZRAM location failed, trying fallback", e)
        }

        if (zramSize == 0L) {
            try {
                BufferedReader(FileReader("/proc/swaps")).use { reader ->
                    reader.forEachLine { rawLine ->
                        if (rawLine.contains("zram0")) {
                            val parts = rawLine.trim().split(Regex("\\s+"))
                            if (parts.size > 2) {
                                zramSize = parts[2].toLong() * 1024
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Fallback ZRAM location not available", e)
            } catch (e: NumberFormatException) {
                Log.w(TAG, "Fallback ZRAM location not available", e)
            }
        }

        return zramSize
    }

    private fun getTotalBackgroundMemory(): Long {
        var totalBackgroundMemory = 0L
        val runningProcesses = activityManager.runningAppProcesses ?: return 0L

        val pids = IntArray(runningProcesses.size) { runningProcesses[it].pid }
        val memoryInfos = activityManager.getProcessMemoryInfo(pids) ?: return 0L

        val count = minOf(memoryInfos.size, runningProcesses.size)
        for (i in 0 until count) {
            val info = runningProcesses[i]
            if (info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND) {
                totalBackgroundMemory += memoryInfos[i].totalPss.toLong() * 1024L
            }
        }
        return totalBackgroundMemory
    }

    private companion object {
        const val TAG = "StockMemInfo"
    }
}
