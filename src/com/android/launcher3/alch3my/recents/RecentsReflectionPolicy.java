/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

/** Layout and preference rules shared by the live and settings reflections. */
public final class RecentsReflectionPolicy {
  private RecentsReflectionPolicy() {}

  public static boolean isVertical(String layout) {
    return Alch3myRecentsPrefs.LAYOUT_STACK.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_ROLODEX.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_HYPERWARP.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_ZERO_G.equals(layout);
  }

  public static boolean isEnabled(
      String layout, boolean reflection, boolean showPreviews, boolean overviewGrid) {
    return reflection
        && showPreviews
        && !overviewGrid
        && !isVertical(layout)
        && !Alch3myRecentsPrefs.LAYOUT_GRID.equals(layout)
        && !Alch3myRecentsPrefs.LAYOUT_FAN.equals(layout)
        && !Alch3myRecentsPrefs.LAYOUT_HELIX.equals(layout)
        && !Alch3myRecentsPrefs.LAYOUT_BOOK.equals(layout)
        && !Alch3myRecentsPrefs.LAYOUT_ORBIT.equals(layout)
        && !Alch3myRecentsPrefs.LAYOUT_CASCADE.equals(layout);
  }
}
