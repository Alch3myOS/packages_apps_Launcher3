/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import static com.android.launcher3.util.Executors.MAIN_EXECUTOR;
import static com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR;
import static com.android.launcher3.util.SimpleBroadcastReceiver.actionsFilter;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import com.android.launcher3.util.SimpleBroadcastReceiver;

public final class RecentsConditions {
  private static final long LIGHT_PHONE_MAX_BYTES = 4608L << 20;

  private static final String KEY_CALM = "alch3my_calm_mode";

  private static final String KEY_CALM_LEVEL = "alch3my_calm_level";
  private static final int CALM_NEVER = 0;
  private static final int CALM_BATTERY_SAVER = 1;
  private static final int CALM_LOW_BATTERY = 2;
  private static final int CALM_ALWAYS = 3;
  private static final int DEFAULT_CALM_LEVEL = 20;

  private final Context mContext;
  private final Runnable mOnChanged;
  private final AccessibilityManager.TouchExplorationStateChangeListener mScreenReaderListener =
      enabled -> onChanged();
  private final ContentObserver mCalmObserver =
      new ContentObserver(MAIN_EXECUTOR.getHandler()) {
        @Override
        public void onChange(boolean selfChange) {
          onChanged();
        }
      };
  private SimpleBroadcastReceiver mBatterySaverReceiver;

  public RecentsConditions(Context context, Runnable onChanged) {
    mContext = context;
    mOnChanged = onChanged;
  }

  public void start() {
    if (mBatterySaverReceiver != null) return;
    mBatterySaverReceiver =
        new SimpleBroadcastReceiver(
            mContext, UI_HELPER_EXECUTOR, MAIN_EXECUTOR, intent -> onChanged());
    mBatterySaverReceiver.register(actionsFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
    ContentResolver resolver = mContext.getContentResolver();
    resolver.registerContentObserver(
        Settings.System.getUriFor(KEY_CALM), /* notifyForDescendants= */ false, mCalmObserver);
    resolver.registerContentObserver(
        Settings.System.getUriFor(KEY_CALM_LEVEL),
        /* notifyForDescendants= */ false,
        mCalmObserver);
    mContext
        .getSystemService(AccessibilityManager.class)
        .addTouchExplorationStateChangeListener(mScreenReaderListener);
  }

  public void stop() {
    if (mBatterySaverReceiver == null) return;
    mBatterySaverReceiver.close();
    mBatterySaverReceiver = null;
    mContext.getContentResolver().unregisterContentObserver(mCalmObserver);
    mContext
        .getSystemService(AccessibilityManager.class)
        .removeTouchExplorationStateChangeListener(mScreenReaderListener);
  }

  private void onChanged() {
    if (mBatterySaverReceiver != null) mOnChanged.run();
  }

  public static boolean isBatterySaverOn(Context context) {
    return context.getSystemService(PowerManager.class).isPowerSaveMode();
  }

  public static boolean areEffectsCalm(Context context) {
    int mode = getInt(context, KEY_CALM, CALM_BATTERY_SAVER);
    if (mode == CALM_NEVER) return false;
    if (mode == CALM_ALWAYS || isBatterySaverOn(context)) return true;
    if (mode != CALM_LOW_BATTERY) return false;
    BatteryManager battery = context.getSystemService(BatteryManager.class);
    return !battery.isCharging()
        && battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            <= getInt(context, KEY_CALM_LEVEL, DEFAULT_CALM_LEVEL);
  }

  private static int getInt(Context context, String key, int def) {
    try {
      return Settings.System.getInt(context.getContentResolver(), key, def);
    } catch (SecurityException e) {
      return def;
    }
  }

  public static boolean isScreenReaderOn(Context context) {
    AccessibilityManager manager = context.getSystemService(AccessibilityManager.class);
    return manager.isEnabled() && manager.isTouchExplorationEnabled();
  }

  static boolean isLightPhone(Context context) {
    ActivityManager manager = context.getSystemService(ActivityManager.class);
    if (manager.isLowRamDevice()) return true;
    ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
    manager.getMemoryInfo(memory);
    return memory.totalMem < LIGHT_PHONE_MAX_BYTES;
  }
}
