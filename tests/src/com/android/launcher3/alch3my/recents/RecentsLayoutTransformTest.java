/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RecentsLayoutTransformTest {
  @Test
  public void reflectionRequiresEnabledSnapshotsAndSupportedNonGridLayout() {
    String[] supported = {
      Alch3myRecentsPrefs.LAYOUT_SWIPE,
      Alch3myRecentsPrefs.LAYOUT_COVERFLOW,
      Alch3myRecentsPrefs.LAYOUT_CUBE,
      Alch3myRecentsPrefs.LAYOUT_DECK,
      Alch3myRecentsPrefs.LAYOUT_WHEEL,
      Alch3myRecentsPrefs.LAYOUT_HOLO_DECK,
      Alch3myRecentsPrefs.LAYOUT_PRISM,
      Alch3myRecentsPrefs.LAYOUT_VORTEX,
      Alch3myRecentsPrefs.LAYOUT_CYBER_WAVE
    };
    for (String layout : supported) {
      assertTrue(layout, RecentsReflectionPolicy.isEnabled(layout, true, true, false));
    }
    assertFalse(
        RecentsReflectionPolicy.isEnabled(
            Alch3myRecentsPrefs.LAYOUT_COVERFLOW, false, true, false));
    assertFalse(
        RecentsReflectionPolicy.isEnabled(
            Alch3myRecentsPrefs.LAYOUT_COVERFLOW, true, false, false));
    assertFalse(
        RecentsReflectionPolicy.isEnabled(Alch3myRecentsPrefs.LAYOUT_COVERFLOW, true, true, true));

    String[] unsupported = {
      Alch3myRecentsPrefs.LAYOUT_STACK,
      Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE,
      Alch3myRecentsPrefs.LAYOUT_ROLODEX,
      Alch3myRecentsPrefs.LAYOUT_HYPERWARP,
      Alch3myRecentsPrefs.LAYOUT_ZERO_G,
      Alch3myRecentsPrefs.LAYOUT_GRID,
      Alch3myRecentsPrefs.LAYOUT_FAN,
      Alch3myRecentsPrefs.LAYOUT_HELIX,
      Alch3myRecentsPrefs.LAYOUT_BOOK,
      Alch3myRecentsPrefs.LAYOUT_ORBIT,
      Alch3myRecentsPrefs.LAYOUT_CASCADE
    };
    for (String layout : unsupported) {
      assertFalse(layout, RecentsReflectionPolicy.isEnabled(layout, true, true, false));
    }
  }

  @Test
  public void coverflowInterpolatesBetweenCards() {
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    RecentsLayoutTransform.calculate(
        result, Alch3myRecentsPrefs.LAYOUT_COVERFLOW, .5f, 100f, 200f, 1f);
    assertEquals(32f, result.tx, .001f);
    assertEquals(-29f, result.ry, .001f);
    assertEquals(.965f, result.scale, .001f);
    assertEquals(.125f, result.depthShade, .001f);
  }

  @Test
  public void reusedResultDoesNotKeepPriorLayoutValues() {
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    RecentsLayoutTransform.calculate(result, Alch3myRecentsPrefs.LAYOUT_CUBE, 2f, 100f, 200f, 1f);
    assertEquals(0f, result.alpha, .001f);
    RecentsLayoutTransform.calculate(result, Alch3myRecentsPrefs.LAYOUT_GRID, 0f, 100f, 200f, 1f);
    assertEquals(1f, result.alpha, .001f);
    assertEquals(0f, result.tx, .001f);
    assertEquals(.5f, result.originX, .001f);
    assertEquals(1f, result.scale, .001f);
  }

  @Test
  public void layoutGeometryRemainsFiniteForDragRange() {
    String[] layouts = {
      Alch3myRecentsPrefs.LAYOUT_SWIPE, Alch3myRecentsPrefs.LAYOUT_COVERFLOW,
      Alch3myRecentsPrefs.LAYOUT_CUBE, Alch3myRecentsPrefs.LAYOUT_STACK,
      Alch3myRecentsPrefs.LAYOUT_DECK, Alch3myRecentsPrefs.LAYOUT_WHEEL,
      Alch3myRecentsPrefs.LAYOUT_FAN, Alch3myRecentsPrefs.LAYOUT_HELIX,
      Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE, Alch3myRecentsPrefs.LAYOUT_ROLODEX,
      Alch3myRecentsPrefs.LAYOUT_BOOK, Alch3myRecentsPrefs.LAYOUT_ORBIT,
      Alch3myRecentsPrefs.LAYOUT_CASCADE, Alch3myRecentsPrefs.LAYOUT_HOLO_DECK,
      Alch3myRecentsPrefs.LAYOUT_PRISM, Alch3myRecentsPrefs.LAYOUT_VORTEX,
      Alch3myRecentsPrefs.LAYOUT_HYPERWARP, Alch3myRecentsPrefs.LAYOUT_CYBER_WAVE,
      Alch3myRecentsPrefs.LAYOUT_ZERO_G, Alch3myRecentsPrefs.LAYOUT_GRID
    };
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    for (String layout : layouts) {
      for (float offset = -5f; offset <= 5f; offset += .25f) {
        RecentsLayoutTransform.calculate(result, layout, offset, 100f, 200f, 1f);
        assertTrue(layout, Float.isFinite(result.tx));
        assertTrue(layout, Float.isFinite(result.ty));
        assertTrue(layout, Float.isFinite(result.scale));
        assertTrue(layout, Float.isFinite(result.alpha));
      }
    }
  }
}
