/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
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
  public void cardsPastTheVisibleRangeAreNeverOnScreen() throws Exception {
    float screenWidth = 1080f;
    float screenHeight = 2400f;
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    for (Field field : Alch3myRecentsPrefs.class.getFields()) {
      if (!field.getName().startsWith("LAYOUT_")) continue;
      String layout = (String) field.get(null);
      if (Alch3myRecentsPrefs.LAYOUT_GRID.equals(layout)) continue;
      for (float depth = 0f; depth <= 1.5f; depth += .1f) {
        for (float offset = RecentsLayoutTransform.MAX_VISIBLE_OFFSET; offset < 30f; offset += .1f) {
          for (float side : new float[] {-1f, 1f}) {
            float width = screenWidth * .54f * .75f;
            float height = width * screenHeight / screenWidth + 120f;
            RecentsLayoutTransform.calculate(
                result, layout, side * offset, width, height, depth);
            double reach = Math.hypot(width, height) * result.scale / 2;
            boolean onScreen =
                Math.abs(result.tx) - reach < screenWidth / 2
                    && Math.abs(result.ty) - reach < screenHeight / 2;
            assertTrue(layout + " at " + offset, result.alpha <= 0f || !onScreen);
          }
        }
      }
    }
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

  @Test
  public void everyLayoutHasTheMiddleCardFlatInTheMiddle() throws Exception {
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    for (Field field : Alch3myRecentsPrefs.class.getFields()) {
      if (!field.getName().startsWith("LAYOUT_") || field.getType() != String.class) continue;
      String layout = (String) field.get(null);
      RecentsLayoutTransform.calculate(result, layout, 0f, 100f, 200f, 1f);
      assertEquals(layout, 0f, Math.abs(result.tx) + Math.abs(result.ty), .001f);
      assertEquals(
          layout, 0f, Math.abs(result.rx) + Math.abs(result.ry) + Math.abs(result.rz), .001f);
      assertEquals(layout, 1f, result.scale, .001f);
      assertEquals(layout, 1f, result.alpha, .001f);
    }
  }

  @Test
  public void cubeSidesShareTheirEdge() {
    RecentsLayoutTransform left = new RecentsLayoutTransform();
    RecentsLayoutTransform right = new RecentsLayoutTransform();
    for (float offset = -.95f; offset < 0f; offset += .05f) {
      RecentsLayoutTransform.calculate(
          left, Alch3myRecentsPrefs.LAYOUT_CUBE, offset, 100f, 200f, 1f);
      RecentsLayoutTransform.calculate(
          right, Alch3myRecentsPrefs.LAYOUT_CUBE, offset + 1f, 100f, 200f, 1f);
      assertEquals(1f, left.originX, 0f);
      assertEquals(0f, right.originX, 0f);
      assertEquals(left.tx + 50f, right.tx - 50f, .01f);
      assertEquals(90f, right.ry - left.ry, .01f);
    }
  }

  @Test
  public void rolodexCardsMeetWithoutLyingOnEachOther() {
    RecentsLayoutTransform result = new RecentsLayoutTransform();
    for (float depth = 0f; depth <= 1.5f; depth += .25f) {
      RecentsLayoutTransform.calculate(
          result, Alch3myRecentsPrefs.LAYOUT_ROLODEX, 1f, 100f, 200f, depth);
      double half = 100f * result.scale * Math.cos(Math.toRadians(result.rx));
      double overlap = result.ty + half + 100f;
      assertTrue("depth " + depth + ": " + overlap, overlap < 200f * .2f);
    }
  }

  @Test
  public void pivotShiftPutsAScaledViewWhereTheCardIs() {
    assertEquals(0f, RecentsLayoutTransform.pivotShift(.5f, 300f, 100f), 0f);
    assertEquals(100f, RecentsLayoutTransform.pivotShift(0f, 300f, 100f), 0f);
    assertEquals(-100f, RecentsLayoutTransform.pivotShift(1f, 300f, 100f), 0f);
  }
}
