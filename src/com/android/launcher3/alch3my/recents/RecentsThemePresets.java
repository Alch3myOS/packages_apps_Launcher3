/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.util.TypedValue;

/** Built-in Recents visual presets, with user preference overrides applied at resolution time. */
public final class RecentsThemePresets {
  private RecentsThemePresets() {}

  public static RecentsThemeSpec resolve(Context context) {
    return resolve(context, false, false);
  }

  public static RecentsThemeSpec resolveForRecents(Context context) {
    return resolve(
        context,
        RecentsConditions.areEffectsCalm(context),
        RecentsConditions.isScreenReaderOn(context));
  }

  private static RecentsThemeSpec resolve(
      Context context, boolean calm, boolean screenReader) {
    Alch3myRecentsPrefs.ensureRuntimeDefaults(context);
    String preset =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_PRESET, Alch3myRecentsPrefs.PRESET_ARCANE);
    String colorSource =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_COLOR_SOURCE, Alch3myRecentsPrefs.COLOR_SOURCE_MONET);
    String themeMode =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_THEME_MODE, Alch3myRecentsPrefs.THEME_SYSTEM);

    boolean dark =
        themeMode.equals(Alch3myRecentsPrefs.THEME_DARK)
            || themeMode.equals(Alch3myRecentsPrefs.THEME_AMOLED)
            || (themeMode.equals(Alch3myRecentsPrefs.THEME_SYSTEM)
                && (context.getResources().getConfiguration().uiMode
                        & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES);
    boolean amoled = themeMode.equals(Alch3myRecentsPrefs.THEME_AMOLED);

    int fallbackAccent = accentForPreset(preset);
    int accent =
        colorSource.equals(Alch3myRecentsPrefs.COLOR_SOURCE_CUSTOM)
            ? Alch3myRecentsPrefs.getInt(
                context, Alch3myRecentsPrefs.KEY_CUSTOM_ACCENT, fallbackAccent)
            : monetAccent(context, fallbackAccent);
    int surface = amoled ? Color.BLACK : dark ? 0xff17171d : 0xfff5f3fa;
    int text = dark ? Color.WHITE : 0xff1d1b20;
    int defaultBlur = defaultBlurRadius(preset);
    int defaultRadius = defaultCornerRadius(preset);
    int defaultScrim = defaultScrimOpacity(preset);
    int defaultBorder =
        preset.equals(Alch3myRecentsPrefs.PRESET_CYBER)
            ? 2
            : preset.equals(Alch3myRecentsPrefs.PRESET_ARCANE) ? 1 : 0;
    int defaultAlpha =
        preset.equals(Alch3myRecentsPrefs.PRESET_FROSTED)
            ? 76
            : preset.equals(Alch3myRecentsPrefs.PRESET_MINIMAL)
                ? 96
                : preset.equals(Alch3myRecentsPrefs.PRESET_STOCK)
                    ? 100
                    : Alch3myRecentsPrefs.PRESET_ARCANE.equals(preset) ? 60 : 88;
    int scrimColor =
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_SCRIM_COLOR, Color.BLACK);
    int surfaceAlpha =
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_SURFACE_ALPHA, defaultAlpha);
    int cardElevation =
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_CARD_ELEVATION, 8);
    int taskCornerRadius =
        Alch3myRecentsPrefs.getInt(
            context, Alch3myRecentsPrefs.KEY_TASK_CORNER_RADIUS, defaultRadius);
    String layout =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_LAYOUT, Alch3myRecentsPrefs.LAYOUT_COVERFLOW);
    String enterAnim =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_ENTER_ANIM, Alch3myRecentsPrefs.ENTER_ANIM_FLIP_IN);
    if (screenReader) {
      if (!layout.equals(Alch3myRecentsPrefs.LAYOUT_GRID)) {
        layout = Alch3myRecentsPrefs.LAYOUT_SWIPE;
      }
      if (!enterAnim.equals(Alch3myRecentsPrefs.ENTER_ANIM_NONE)) {
        enterAnim = Alch3myRecentsPrefs.ENTER_ANIM_FADE;
      }
    }
    String glassTint =
        Alch3myRecentsPrefs.getString(
            context,
            Alch3myRecentsPrefs.KEY_GLASS_TINT,
            preset.equals(Alch3myRecentsPrefs.PRESET_FROSTED)
                    || preset.equals(Alch3myRecentsPrefs.PRESET_ARCANE)
                ? Alch3myRecentsPrefs.GLASS_FROST
                : preset.equals(Alch3myRecentsPrefs.PRESET_MINIMAL)
                    ? Alch3myRecentsPrefs.GLASS_CLEAR
                    : preset.equals(Alch3myRecentsPrefs.PRESET_STOCK)
                        ? Alch3myRecentsPrefs.GLASS_CLEAR
                        : Alch3myRecentsPrefs.GLASS_SMOKE);
    String actionStyle =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_ACTION_STYLE, Alch3myRecentsPrefs.ACTION_FROSTED);
    String infoStyle =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_INFO_STYLE, Alch3myRecentsPrefs.INFO_OFF);
    String infoPlacement =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_INFO_PLACEMENT, Alch3myRecentsPrefs.PLACEMENT_TOP);
    String actionOrder =
        Alch3myRecentsPrefs.getString(
            context, Alch3myRecentsPrefs.KEY_ACTION_ORDER, "clear_all,screenshot,split,lens");
    return new RecentsThemeSpec(
        accent,
        surface,
        text,
        scrimColor,
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_SCRIM_OPACITY, defaultScrim),
        calm
            ? 0
            : Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_BLUR_RADIUS, defaultBlur),
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_CORNER_RADIUS, defaultRadius),
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_BORDER_WIDTH, defaultBorder),
        surfaceAlpha,
        Alch3myRecentsPrefs.getBoolean(
            context,
            Alch3myRecentsPrefs.KEY_BORDER_GLOW,
            preset.equals(Alch3myRecentsPrefs.PRESET_ARCANE)),
        cardElevation,
        taskCornerRadius,
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_TASK_ICON, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_TASK_TITLE, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_TASK_ANIMATIONS, true),
        layout,
        enterAnim,
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_ANIM_SPEED, 100) / 100f,
        screenReader
            ? 0f
            : Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_BOUNCE, 35) / 100f,
        screenReader
            ? 0f
            : Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_DEPTH, 100) / 100f,
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_STAGGER, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_ZOOM_OPEN, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_HAPTICS, true),
        glassTint,
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_GLASS_OPACITY, 60) / 100f,
        !calm
            && Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_SHEEN, true),
        !calm
            && Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_REFLECTION, true),
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_SHADOW_DEPTH, 85) / 100f,
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_CARD_SCALE, 100) / 100f,
        Alch3myRecentsPrefs.getInt(context, Alch3myRecentsPrefs.KEY_DIM, 40) / 100f,
        !calm
            && Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_AURORA, true),
        !screenReader
            && Alch3myRecentsPrefs.getBoolean(
                context, Alch3myRecentsPrefs.KEY_NEWEST_RIGHT, false),
        !screenReader
            && Alch3myRecentsPrefs.getBoolean(
                context, Alch3myRecentsPrefs.KEY_FOCUS_PREVIOUS, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_SHOW_CLEAR_ALL, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_SHOW_APP_PREVIEWS, true),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_LOW_RES, false),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_SHOW_RAM, false),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_SHOW_CPU, false),
        actionStyle,
        infoStyle,
        infoPlacement,
        actionOrder,
        !screenReader
            && Alch3myRecentsPrefs.getBoolean(
                context, Alch3myRecentsPrefs.KEY_INVERT_SWIPE, false),
        Alch3myRecentsPrefs.getBoolean(context, Alch3myRecentsPrefs.KEY_APP_ACCENT_GLOW, false),
        !screenReader
            && Alch3myRecentsPrefs.getBoolean(
                context, Alch3myRecentsPrefs.KEY_VELOCITY_TILT, true),
        !screenReader
            && Alch3myRecentsPrefs.getBoolean(
                context, Alch3myRecentsPrefs.KEY_PULL_DOWN_CLEAR_ALL, false),
        Alch3myRecentsPrefs.getBoolean(
            context, Alch3myRecentsPrefs.KEY_QUICK_LAYOUT_SWITCHER, true));
  }

  private static int monetAccent(Context context, int fallback) {
    TypedValue value = new TypedValue();
    return context.getTheme().resolveAttribute(android.R.attr.colorAccent, value, true)
        ? value.data
        : fallback;
  }

  private static int accentForPreset(String preset) {
    switch (preset) {
      case Alch3myRecentsPrefs.PRESET_FROSTED:
        return 0xff8ab4f8;
      case Alch3myRecentsPrefs.PRESET_CYBER:
        return 0xff00e5ff;
      case Alch3myRecentsPrefs.PRESET_MINIMAL:
        return 0xff9aa0a6;
      case Alch3myRecentsPrefs.PRESET_STOCK:
        return 0xff6750a4;
      default:
        return 0xffa378ff;
    }
  }

  private static int defaultScrimOpacity(String preset) {
    switch (preset) {
      case Alch3myRecentsPrefs.PRESET_FROSTED:
        return 30;
      case Alch3myRecentsPrefs.PRESET_CYBER:
        return 40;
      case Alch3myRecentsPrefs.PRESET_MINIMAL:
        return 20;
      case Alch3myRecentsPrefs.PRESET_STOCK:
        return 40;
      default:
        return 40;
    }
  }

  private static int defaultBlurRadius(String preset) {
    switch (preset) {
      case Alch3myRecentsPrefs.PRESET_FROSTED:
        return 40;
      case Alch3myRecentsPrefs.PRESET_CYBER:
        return 8;
      case Alch3myRecentsPrefs.PRESET_MINIMAL:
      case Alch3myRecentsPrefs.PRESET_STOCK:
        return 0;
      default:
        return 80;
    }
  }

  private static int defaultCornerRadius(String preset) {
    switch (preset) {
      case Alch3myRecentsPrefs.PRESET_FROSTED:
        return 28;
      case Alch3myRecentsPrefs.PRESET_CYBER:
        return 6;
      case Alch3myRecentsPrefs.PRESET_MINIMAL:
        return 16;
      default:
        return 30;
    }
  }
}
