/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.graphics.Color;

/** Resolves the endpoints of a Recents card's glass gradient. */
public final class RecentsGlassColors {
  private RecentsGlassColors() {}

  public static int color(RecentsThemeSpec spec, boolean top) {
    int color;
    float factor;
    float offset;
    switch (spec.glassTint) {
      case Alch3myRecentsPrefs.GLASS_CLEAR:
        color = Color.WHITE;
        factor = top ? 0.10f : 0.04f;
        offset = top ? 0.02f : 0.01f;
        break;
      case Alch3myRecentsPrefs.GLASS_SMOKE:
        color = 0xff0e1116;
        factor = top ? 0.55f : 0.70f;
        offset = 0.15f;
        break;
      case Alch3myRecentsPrefs.GLASS_ACCENT:
        color = spec.accentColor;
        factor = top ? 0.38f : 0.18f;
        offset = top ? 0.06f : 0.04f;
        break;
      case Alch3myRecentsPrefs.GLASS_HOLO:
        color = top ? 0xff00e5ff : 0xff072235;
        factor = top ? 0.34f : 0.56f;
        offset = top ? 0.06f : 0.10f;
        break;
      case Alch3myRecentsPrefs.GLASS_PLASMA:
        color = top ? 0xffa855f7 : 0xff1a0a33;
        factor = top ? 0.36f : 0.58f;
        offset = top ? 0.06f : 0.10f;
        break;
      case Alch3myRecentsPrefs.GLASS_MATRIX:
        color = top ? 0xff10b981 : 0xff062319;
        factor = top ? 0.34f : 0.56f;
        offset = top ? 0.06f : 0.10f;
        break;
      case Alch3myRecentsPrefs.GLASS_LASER:
        color = top ? 0xffff2e63 : 0xff280814;
        factor = top ? 0.34f : 0.58f;
        offset = top ? 0.06f : 0.10f;
        break;
      default:
        color = Color.WHITE;
        factor = top ? 0.32f : 0.14f;
        offset = top ? 0.06f : 0.03f;
        break;
    }
    return Color.argb(
        Math.round((factor * spec.glassOpacity + offset) * 255f),
        Color.red(color),
        Color.green(color),
        Color.blue(color));
  }
}
