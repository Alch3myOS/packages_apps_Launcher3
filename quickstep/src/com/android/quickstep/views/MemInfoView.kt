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

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.text.format.Formatter
import android.util.AttributeSet
import android.util.FloatProperty
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import com.android.launcher3.DeviceProfile
import com.android.launcher3.Insettable
import com.android.launcher3.R
import com.android.launcher3.alch3my.recents.Alch3myRecentsPrefs
import com.android.launcher3.alch3my.recents.RecentsThemePresets
import com.android.launcher3.display.DisplayController
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.util.MultiValueAlpha
import com.android.launcher3.util.NavigationMode
import java.lang.ref.WeakReference

class MemInfoView(context: Context, attrs: AttributeSet?) :
    TextView(context, attrs), Insettable, SharedPreferences.OnSharedPreferenceChangeListener {

  private val insetsRect = Rect()

  private val infoProvider = SystemInfoProvider(context)

  private val multiValueAlpha = MultiValueAlpha(this, 2).apply { setUpdateVisibility(true) }

  private var dp: DeviceProfile? = null
  private var activeTaskCount = 0
  private var progressTarget = 0f
  private var progressValue = 0f
  private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val progressBounds = RectF()
  private var progressColor = 0
  private var mPrefsRegistered = false
  private var mRecentsActive = false

  @Volatile private var monitorHandler: Handler? = null

  private val worker = MemoryWorker(this)

  init {
    setListener(context)
    setWillNotDraw(false)
  }

  override fun setVisibility(visibility: Int) {
    val vis =
        if (visibility == VISIBLE && (!isInfoEnabled() || !mRecentsActive)) GONE else visibility

    super.setVisibility(vis)

    if (vis == VISIBLE) {
      startMemoryMonitoring()
    } else {
      stopMemoryMonitoring()
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    updateVerticalMargin(DisplayController.getNavigationMode(context))
    updateCardStyle()
  }

  override fun setInsets(insets: Rect) {
    insetsRect.set(insets)
    updateVerticalMargin(DisplayController.getNavigationMode(context))
    updatePadding()
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    if (!mPrefsRegistered) {
      Alch3myRecentsPrefs.getPreferences(context).registerOnSharedPreferenceChangeListener(this)
      mPrefsRegistered = true
    }
    updateCardStyle()
  }

  override fun onDetachedFromWindow() {
    stopMemoryMonitoring()
    if (mPrefsRegistered) {
      Alch3myRecentsPrefs.getPreferences(context).unregisterOnSharedPreferenceChangeListener(this)
      mPrefsRegistered = false
    }
    super.onDetachedFromWindow()
  }

  override fun onSharedPreferenceChanged(preferences: SharedPreferences?, key: String?) {
    updateCardStyle()
    if (!isInfoEnabled() || !mRecentsActive) {
      super.setVisibility(GONE)
      stopMemoryMonitoring()
    } else {
      super.setVisibility(VISIBLE)
      startMemoryMonitoring()
    }
  }

  fun setRecentsActive(active: Boolean) {
    if (mRecentsActive == active) return
    mRecentsActive = active
    if (!active) {
      super.setVisibility(GONE)
      stopMemoryMonitoring()
    } else if (isInfoEnabled()) {
      super.setVisibility(VISIBLE)
      startMemoryMonitoring()
    }
  }

  private fun updatePadding() {
    val style =
        Alch3myRecentsPrefs.getString(
            context,
            Alch3myRecentsPrefs.KEY_INFO_STYLE,
            Alch3myRecentsPrefs.INFO_OFF,
        )
    if (style == Alch3myRecentsPrefs.INFO_MINIMAL) {
      setPadding(insetsRect.left, 0, insetsRect.right, dpToPx(5))
    } else {
      setPadding(
          dpToPx(12) + insetsRect.left,
          dpToPx(8),
          dpToPx(12) + insetsRect.right,
          dpToPx(12),
      )
    }
  }

  fun setDp(dp: DeviceProfile) {
    this.dp = dp
  }

  fun setAlpha(alphaType: Int, alpha: Float) {
    multiValueAlpha.get(alphaType).value = alpha
  }

  fun getAlpha(alphaType: Int): Float = multiValueAlpha.get(alphaType).value

  fun updateVerticalMargin(mode: NavigationMode) {
    val dp = dp ?: return
    val lp = layoutParams as? FrameLayout.LayoutParams ?: return
    when (
        Alch3myRecentsPrefs.getString(
            context,
            Alch3myRecentsPrefs.KEY_INFO_PLACEMENT,
            Alch3myRecentsPrefs.PLACEMENT_TOP,
        )
    ) {
      Alch3myRecentsPrefs.PLACEMENT_BOTTOM -> {
        lp.setMargins(
            lp.leftMargin,
            lp.topMargin,
            lp.rightMargin,
            dp.overviewActionsClaimedSpaceBelow,
        )
        lp.gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
      }
      Alch3myRecentsPrefs.PLACEMENT_CORNER -> {
        lp.setMargins(
            lp.leftMargin,
            lp.topMargin,
            lp.rightMargin,
            dp.overviewActionsClaimedSpaceBelow,
        )
        lp.gravity = Gravity.END or Gravity.BOTTOM
      }
      else -> {
        lp.setMargins(
            lp.leftMargin,
            insetsRect.top + dpToPx(16),
            lp.rightMargin,
            lp.bottomMargin,
        )
        lp.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
      }
    }
    layoutParams = lp
  }

  fun setActiveTaskCount(count: Int) {
    activeTaskCount = count.coerceAtLeast(0)
  }

  private fun isInfoEnabled(): Boolean {
    return Alch3myRecentsPrefs.getString(
        context,
        Alch3myRecentsPrefs.KEY_INFO_STYLE,
        Alch3myRecentsPrefs.INFO_OFF,
    ) != Alch3myRecentsPrefs.INFO_OFF
  }

  private fun updateCardStyle() {
    val theme = RecentsThemePresets.resolve(context)
    val style =
        Alch3myRecentsPrefs.getString(
            context,
            Alch3myRecentsPrefs.KEY_INFO_STYLE,
            Alch3myRecentsPrefs.INFO_OFF,
        )
    progressColor = theme.accentColor
    progressPaint.color = progressColor
    setTextColor(theme.textColor)
    setTextSize(12f)
    if (style == Alch3myRecentsPrefs.INFO_MINIMAL) {
      background = null
      elevation = 0f
    } else {
      val radius = dpToPx(theme.cornerRadius)
      background =
          GradientDrawable().apply {
            setColor(theme.surfaceColor)
            cornerRadius = radius.toFloat()
            if (theme.borderWidth > 0) {
              setStroke(dpToPx(theme.borderWidth), theme.accentColor)
            }
          }
      elevation =
          dpToPx(
                  Alch3myRecentsPrefs.getInt(
                      context,
                      Alch3myRecentsPrefs.KEY_CARD_ELEVATION,
                      8,
                  )
              )
              .toFloat()
    }
    updatePadding()
    updateVerticalMargin(DisplayController.getNavigationMode(context))
    invalidate()
  }

  fun setListener(context: Context) {
    setOnClickListener {
      val intent =
          Intent(Intent.ACTION_MAIN).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            setClassName(
                "com.android.settings",
                "com.android.settings.Settings\$DevRunningServicesActivity",
            )
          }
      context.startActivity(intent)
    }
  }

  private fun startMemoryMonitoring() {
    if (monitorHandler == null) {
      monitorHandler = MODEL_EXECUTOR.handler
      monitorHandler?.post(worker)
    }
  }

  private fun stopMemoryMonitoring() {
    monitorHandler?.removeCallbacks(worker)
    monitorHandler = null
    progressAnimator?.let { removeCallbacks(it) }
  }

  private class MemoryWorker(view: MemInfoView) : Runnable {
    private val viewRef = WeakReference(view)

    override fun run() {
      val view = viewRef.get() ?: return
      // Bail out if monitoring was stopped while this callback was queued.
      if (view.monitorHandler == null) return

      val snapshot = view.infoProvider.read(view.activeTaskCount)
      MAIN_EXECUTOR.handler.post { view.updateSnapshot(snapshot) }

      // Reschedule only if still monitoring.
      view.monitorHandler?.let {
        it.removeCallbacks(this)
        it.postDelayed(this, REFRESH_INTERVAL_MS)
      }
    }
  }

  private fun updateSnapshot(snapshot: SystemInfoSnapshot) {
    if (monitorHandler == null || !isInfoEnabled()) return
    val usedBytes = (snapshot.totalMemoryBytes - snapshot.availableMemoryBytes).coerceAtLeast(0L)
    val ratio =
        if (snapshot.totalMemoryBytes > 0L) {
          usedBytes.toFloat() / snapshot.totalMemoryBytes
        } else {
          0f
        }
    progressTarget = ratio.coerceIn(0f, 1f)
    animateProgress()

    val used = Formatter.formatShortFileSize(context, usedBytes)
    val total = Formatter.formatShortFileSize(context, snapshot.totalMemoryBytes)
    val battery = context.getString(R.string.alch3my_recents_info_battery, snapshot.batteryPercent)
    val storage =
        context.getString(
            R.string.alch3my_recents_info_storage,
            Formatter.formatShortFileSize(context, snapshot.freeStorageBytes),
        )
    val uptime = formatUptime(snapshot.uptimeMillis)
    val temperature =
        if (snapshot.batteryTemperatureTenthsC >= 0) {
          context.getString(
              R.string.alch3my_recents_info_temperature,
              snapshot.batteryTemperatureTenthsC / 10f,
          )
        } else {
          context.getString(
              R.string.alch3my_recents_info_thermal,
              thermalStatusLabel(snapshot.thermalStatus),
          )
        }
    val memory = context.getString(R.string.alch3my_recents_info_memory, used, total)
    val spec = RecentsThemePresets.resolve(context)
    val ramEnabled = spec.showRam
    text =
        when (
            Alch3myRecentsPrefs.getString(
                context,
                Alch3myRecentsPrefs.KEY_INFO_STYLE,
                Alch3myRecentsPrefs.INFO_OFF,
            )
        ) {
          Alch3myRecentsPrefs.INFO_MINIMAL -> if (ramEnabled) memory else battery
          Alch3myRecentsPrefs.INFO_TELEMETRY ->
              if (ramEnabled) {
                context.getString(
                    R.string.alch3my_recents_info_telemetry_format,
                    memory,
                    battery,
                    storage,
                )
              } else {
                context.getString(
                    R.string.alch3my_recents_info_telemetry_no_ram_format,
                    storage,
                    battery,
                    uptime,
                )
              }
          Alch3myRecentsPrefs.INFO_BENTO ->
              if (ramEnabled) {
                context.getString(
                    R.string.alch3my_recents_info_bento_format,
                    memory,
                    storage,
                    battery,
                    snapshot.activeTaskCount,
                )
              } else {
                context.getString(
                    R.string.alch3my_recents_info_bento_no_ram_format,
                    storage,
                    battery,
                    uptime,
                    snapshot.activeTaskCount,
                )
              }
          Alch3myRecentsPrefs.INFO_OFF -> ""
          else ->
              if (ramEnabled) {
                context.getString(
                    R.string.alch3my_recents_info_arcane_format,
                    memory,
                    battery,
                    storage,
                    temperature,
                    uptime,
                )
              } else {
                context.getString(
                    R.string.alch3my_recents_info_arcane_no_ram_format,
                    battery,
                    storage,
                    temperature,
                    uptime,
                )
              }
        }
  }

  private fun animateProgress() {
    val start = progressValue
    val difference = progressTarget - start
    val startedAt = SystemClock.uptimeMillis()
    val duration = 450L
    val frame =
        object : Runnable {
          override fun run() {
            val fraction =
                ((SystemClock.uptimeMillis() - startedAt).toFloat() / duration).coerceIn(
                    0f,
                    1f,
                )
            progressValue = start + difference * fraction
            invalidate()
            if (fraction < 1f && visibility == VISIBLE) {
              postOnAnimation(this)
            }
          }
        }
    progressAnimator?.let { removeCallbacks(it) }
    progressAnimator = frame
    postOnAnimation(frame)
  }

  private var progressAnimator: Runnable? = null

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    if (visibility != VISIBLE || progressTarget <= 0f) return
    val left = paddingLeft.toFloat()
    val right = (width - paddingRight).toFloat()
    val bottom = (height - dpToPx(3)).toFloat()
    val height = dpToPx(2).toFloat()
    progressBounds.set(left, bottom - height, right, bottom)
    progressPaint.alpha = 48
    canvas.drawRoundRect(progressBounds, height, height, progressPaint)
    progressBounds.right = left + (right - left) * progressValue
    progressPaint.alpha = 255
    canvas.drawRoundRect(progressBounds, height, height, progressPaint)
  }

  private fun formatUptime(uptimeMillis: Long): String {
    val totalMinutes = uptimeMillis / 60000L
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes / 60L) % 24L
    val minutes = totalMinutes % 60L
    return if (days > 0) {
      context.getString(R.string.alch3my_recents_info_uptime_days, days, hours)
    } else {
      context.getString(R.string.alch3my_recents_info_uptime_hours, hours, minutes)
    }
  }

  private fun thermalStatusLabel(status: Int): String {
    val resource =
        when (status) {
          PowerManager.THERMAL_STATUS_LIGHT -> R.string.alch3my_recents_thermal_light
          PowerManager.THERMAL_STATUS_MODERATE -> R.string.alch3my_recents_thermal_moderate
          PowerManager.THERMAL_STATUS_SEVERE -> R.string.alch3my_recents_thermal_severe
          PowerManager.THERMAL_STATUS_CRITICAL -> R.string.alch3my_recents_thermal_critical
          PowerManager.THERMAL_STATUS_EMERGENCY,
          PowerManager.THERMAL_STATUS_SHUTDOWN -> R.string.alch3my_recents_thermal_extreme
          else -> R.string.alch3my_recents_thermal_normal
        }
    return context.getString(resource)
  }

  private fun dpToPx(value: Int): Int {
    return (value * resources.displayMetrics.density + 0.5f).toInt()
  }

  companion object {
    private const val REFRESH_INTERVAL_MS = 1500L

    private const val ALPHA_STATE_CTRL = 0
    const val ALPHA_FS_PROGRESS = 1

    @JvmField
    val STATE_CTRL_ALPHA: FloatProperty<MemInfoView> =
        object : FloatProperty<MemInfoView>("state control alpha") {
          override fun get(view: MemInfoView): Float = view.getAlpha(ALPHA_STATE_CTRL)

          override fun setValue(view: MemInfoView, value: Float) {
            view.setAlpha(ALPHA_STATE_CTRL, value)
          }
        }
  }
}
