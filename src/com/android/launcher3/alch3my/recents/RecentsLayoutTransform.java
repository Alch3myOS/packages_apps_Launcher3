/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

/** Reusable geometry for the live Recents cards and the settings preview. */
public final class RecentsLayoutTransform {
  public static final float MAX_VISIBLE_OFFSET = 10.5f;

  private static final float EYE_DISTANCE = 1.55f;

  private static final float POINTS_PER_INCH = 72f;

  public float tx;
  public float ty;
  public float scale;
  public float rx;
  public float ry;
  public float rz;
  public float alpha;
  public float originX;
  public float originY;
  public float z;
  public float depthShade;
  public float elevation;

  public static void calculate(
      RecentsLayoutTransform result, String layout, float o, float w, float h, float depth) {
    float tx = 0f;
    float ty = 0f;
    float scale = 1f;
    float rx = 0f;
    float ry = 0f;
    float rz = 0f;
    float alpha = 1f;
    float originX = 0.5f;
    float originY = 0.5f;
    float z = 0f;
    float depthShade = 0f;
    float elevation = 1f;
    float a = Math.abs(o);

    if (Alch3myRecentsPrefs.LAYOUT_SWIPE.equals(layout)) {
      tx = o * w * 1.06f;
      scale = 1f - 0.12f * Math.min(a, 1f) * Math.max(depth, 0.3f);
      ry = -clamp(o, -1f, 1f) * 12f * depth;
      z = -a;
      depthShade = clamp(Math.min(a, 1.5f) * 0.24f, 0f, 0.5f);
      elevation = clamp(1f - 0.32f * Math.min(a, 1f), 0.55f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_COVERFLOW.equals(layout)) {
      float c = clamp(o, -1f, 1f);
      tx = o * w * 0.40f + c * w * 0.24f;
      ry = -c * 58f * depth;
      scale = 1f - Math.min(a, 4f) * 0.07f;
      alpha = clamp(4.5f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 3.5f) * 0.25f, 0f, 0.85f);
      elevation = clamp(1f - Math.min(a, 3f) * 0.22f, 0.25f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_CUBE.equals(layout)) {
      tx = o * w;
      originX = a < 0.001f ? 0.5f : (o < 0f ? 1f : 0f);
      ry = 90f * clamp(o, -1f, 1f) * Math.min(depth, 1f);
      alpha = a >= 1f ? 0f : 1f;
      z = -a;
      depthShade = clamp(a * 0.58f, 0f, 0.78f);
      elevation = clamp(1f - a * 0.45f, 0.3f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_STACK.equals(layout)) {
      if (o >= 0f) {
        ty = -o * h * 0.13f;
        scale = 1f - 0.07f * Math.min(o, 5f);
        rx = 10f * Math.min(o, 1f) * depth;
        alpha = clamp(5f - o, 0f, 1f);
        z = -o;
        depthShade = clamp(Math.min(o, 4.5f) * 0.22f, 0f, 0.86f);
        elevation = clamp(1f - Math.min(o, 4f) * 0.19f, 0.2f, 1f);
      } else {
        ty = -o * h * 1.05f;
        rx = clamp(o, -1f, 0f) * -14f * depth;
        z = -o;
        elevation = 1.15f;
      }
    } else if (Alch3myRecentsPrefs.LAYOUT_DECK.equals(layout)) {
      if (o >= 0f) {
        tx = o * w * 0.09f;
        scale = 1f - 0.06f * Math.min(o, 5f);
        ry = -14f * Math.min(o, 1f) * depth;
        alpha = clamp(5f - o, 0f, 1f);
        z = -o;
        depthShade = clamp(Math.min(o, 4.5f) * 0.22f, 0f, 0.86f);
        elevation = clamp(1f - Math.min(o, 4f) * 0.19f, 0.2f, 1f);
      } else {
        tx = o * w * 1.12f;
        ry = clamp(o, -1f, 0f) * -22f * depth;
        rz = clamp(o, -1f, 0f) * 6f * depth;
        z = -o;
        elevation = 1.18f;
      }
    } else if (Alch3myRecentsPrefs.LAYOUT_WHEEL.equals(layout)) {
      float angle = o * 34f * Math.max(depth, 0.25f);
      double rad = Math.toRadians(angle);
      float r = w * 1.15f;
      float cz = (float) Math.cos(rad);
      float sz = (float) Math.sin(rad);
      tx = sz * r;
      scale = 0.62f + 0.38f * cz;
      ry = -angle;
      alpha = Math.abs(angle) >= 88f ? 0f : clamp(cz * 1.4f, 0f, 1f);
      z = cz;
      depthShade = clamp((1f - cz) * 0.95f, 0f, 0.86f);
      elevation = clamp(0.24f + 0.76f * cz, 0.2f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_FAN.equals(layout)) {
      originY = 2.4f;
      rz = o * 13f * Math.max(depth, 0.3f);
      scale = 1f - 0.03f * Math.min(a, 4f);
      alpha = clamp(4.5f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 4f) * 0.19f, 0f, 0.78f);
      elevation = clamp(1f - Math.min(a, 4f) * 0.18f, 0.25f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_HELIX.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float angle = o * 42f * d;
      double rad = Math.toRadians(angle);
      float cz = (float) Math.cos(rad);
      float sz = (float) Math.sin(rad);
      tx = o * w * 0.66f;
      ty = sz * h * 0.20f * d;
      scale = clamp(0.72f + 0.28f * cz, 0.55f, 1f);
      ry = -clamp(angle, -70f, 70f);
      rz = sz * 13f * d;
      alpha = clamp(4.2f - a, 0f, 1f);
      z = -a + cz * 0.2f;
      depthShade = clamp((1f - cz) * 0.55f + Math.min(a, 3.5f) * 0.16f, 0f, 0.86f);
      elevation = clamp(0.28f + 0.72f * cz * (1f - Math.min(a, 3f) * 0.14f), 0.22f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE.equals(layout)) {
      if (o >= 0f) {
        float step = Math.min(o, 5f);
        ty = -step * h * 0.135f - step * step * h * 0.012f;
        scale = clamp(1f / (1f + step * 0.20f), 0.42f, 1f);
        rx = 16f * Math.min(o, 1.5f) * depth;
        alpha = clamp(4.6f - o, 0f, 1f);
        z = -o;
        depthShade = clamp(Math.min(o, 4.5f) * 0.23f, 0f, 0.88f);
        elevation = clamp(1f - Math.min(o, 4f) * 0.20f, 0.18f, 1f);
      } else {
        ty = -o * h * 0.52f;
        scale = 1f + (-o) * 0.42f;
        rx = clamp(o, -1f, 0f) * -12f * depth;
        alpha = clamp(1f + o * 1.45f, 0f, 1f);
        z = -o;
        elevation = 1.25f;
      }
    } else if (Alch3myRecentsPrefs.LAYOUT_ROLODEX.equals(layout)) {
      float angle = o * (47f + 10f * depth);
      double rad = Math.toRadians(angle);
      float r = h * 0.86f;
      float cz = (float) Math.cos(rad);
      float sz = (float) Math.sin(rad);
      ty = -sz * r;
      scale = 0.64f + 0.36f * cz;
      rx = angle;
      alpha = Math.abs(angle) >= 88f ? 0f : clamp(cz * 1.4f, 0f, 1f);
      z = cz;
      depthShade = clamp((1f - cz) * 0.95f, 0f, 0.86f);
      elevation = clamp(0.24f + 0.76f * cz, 0.2f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_BOOK.equals(layout)) {
      originX = 0f;
      if (o >= 0f) {
        tx = o * w * 0.055f;
        scale = 1f - 0.045f * Math.min(o, 4f);
        ry = -6f * Math.min(o, 1.5f) * depth;
        alpha = clamp(4.2f - o, 0f, 1f);
        z = -o;
        depthShade = clamp(Math.min(o, 4f) * 0.22f, 0f, 0.84f);
        elevation = clamp(1f - Math.min(o, 4f) * 0.20f, 0.2f, 1f);
      } else {
        float t = clamp(-o, 0f, 1f);
        ry = t * 112f * Math.max(depth, 0.5f);
        tx = o * w * 0.22f;
        alpha = t >= 0.92f ? 0f : clamp(1f - t * 0.85f, 0f, 1f);
        z = -o;
        depthShade = clamp(t * 0.48f, 0f, 0.65f);
        elevation = clamp(1.15f - t * 0.3f, 0.5f, 1.2f);
      }
    } else if (Alch3myRecentsPrefs.LAYOUT_ORBIT.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float angle = o * 36f * d;
      double rad = Math.toRadians(angle);
      float cz = (float) Math.cos(rad);
      float sz = (float) Math.sin(rad);
      tx = sz * w * 1.18f;
      ty = (1f - cz) * -h * 0.22f + sz * h * 0.07f;
      scale = 0.58f + 0.42f * cz;
      ry = -angle * 0.85f;
      rz = sz * 10f * d;
      alpha = Math.abs(angle) >= 95f ? 0f : clamp(0.15f + cz * 1.15f, 0f, 1f);
      z = cz;
      depthShade = clamp((1f - cz) * 0.92f, 0f, 0.86f);
      elevation = clamp(0.22f + 0.78f * cz, 0.2f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_CASCADE.equals(layout)) {
      float d = Math.max(depth, 0.25f);
      float clamped = clamp(o, -1.5f, 4.5f);
      tx = clamped * w * 0.32f;
      ty = clamped * h * 0.13f;
      scale = clamp(1f - 0.085f * Math.min(a, 4.5f), 0.55f, 1f);
      ry = -26f * d * (o >= 0f ? 1f : 0.7f) * Math.min(a, 1f);
      rx = 8f * d * Math.min(a, 1f);
      alpha = clamp(4.4f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 4f) * 0.21f, 0f, 0.84f);
      elevation = clamp(1f - Math.min(a, 4f) * 0.19f, 0.22f, 1f);
    } else if (Alch3myRecentsPrefs.LAYOUT_HOLO_DECK.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      double angle = Math.toRadians(clamp(o * 22f, -70f, 70f));
      float curvature = 1f - (float) Math.cos(angle);
      tx = (float) Math.sin(angle) * w * 1.05f + o * w * 0.24f;
      ty = -curvature * h * 0.2f * d;
      scale =
          clamp(
              1f - Math.min(a, 1f) * 0.12f - Math.max(0f, Math.min(a, 4f) - 1f) * 0.06f, 0.6f, 1f);
      ry = -clamp(o * 26f * d, -64f, 64f);
      rx = -Math.min(a, 1.5f) * 9f * d;
      rz = clamp(o, -2f, 2f) * -3.5f * d;
      alpha = clamp(4.2f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 3.5f) * 0.2f, 0f, 0.78f);
      elevation = clamp(1.12f - Math.min(a, 3f) * 0.24f, 0.28f, 1.12f);
    } else if (Alch3myRecentsPrefs.LAYOUT_PRISM.equals(layout)) {
      float d = Math.max(depth, 0.35f);
      float angle = o * 48f * d;
      double radians = Math.toRadians(angle);
      float cosine = (float) Math.cos(radians);
      tx = (float) Math.sin(radians) * w * 0.98f;
      ty = (1f - cosine) * h * 0.05f;
      scale = clamp(0.7f + cosine * 0.3f, 0.56f, 1f);
      ry = angle;
      rx = (1f - cosine) * 8f * d;
      alpha = Math.abs(angle) < 84f ? clamp(cosine * 1.7f, 0f, 1f) : 0f;
      z = cosine;
      depthShade = clamp(1f - cosine, 0f, 0.86f);
      elevation = clamp(0.26f + cosine * 0.8f, 0.22f, 1.06f);
    } else if (Alch3myRecentsPrefs.LAYOUT_VORTEX.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float angle = o * 1.08f;
      float sine = (float) Math.sin(angle);
      float cosine = (float) Math.cos(angle);
      float radius = 1f / (1f + a * 0.18f);
      tx = sine * w * 0.92f * radius + clamp(o, -1f, 1f) * w * 0.22f;
      ty = (-o * 0.14f + (cosine - 1f) * 0.1f) * h * radius;
      scale = clamp(1f / (1f + a * 0.22f), 0.42f, 1f);
      ry = -sine * 32f * d;
      rx = (1f - cosine) * 12f * d;
      rz = -clamp(o, -3f, 3f) * 18f * d;
      alpha = clamp(4.2f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 4f) * 0.22f, 0f, 0.86f);
      elevation = clamp(1.05f - Math.min(a, 4f) * 0.21f, 0.2f, 1.05f);
    } else if (Alch3myRecentsPrefs.LAYOUT_HYPERWARP.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float sine = (float) Math.sin(o * 1.45f);
      tx = sine * w * 0.26f * d;
      ry = -sine * 28f * d;
      rz = sine * 12f * d;
      if (o < 0f) {
        ty = -o * h * 0.65f;
        scale = 1f - o * 0.55f;
        rx = clamp(o, -1f, 0f) * -12f * d;
        alpha = clamp(1f + 1.6f * o, 0f, 1f);
        elevation = 1.25f;
      } else {
        float step = Math.min(o, 4.5f);
        ty = -step * h * 0.165f - step * step * h * 0.008f;
        scale = clamp(1f / (1f + o * 0.22f), 0.42f, 1f);
        rx = Math.min(o, 1.5f) * 20f * d;
        alpha = clamp(4.5f - o, 0f, 1f);
        depthShade = clamp(Math.min(o, 4f) * 0.23f, 0f, 0.88f);
        elevation = clamp(1.05f - Math.min(o, 4f) * 0.21f, 0.18f, 1.05f);
      }
      z = -o;
    } else if (Alch3myRecentsPrefs.LAYOUT_CYBER_WAVE.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float angle = o * 1.15f;
      float sine = (float) Math.sin(angle);
      float cosine = (float) Math.cos(angle);
      tx = o * w * 0.62f;
      ty = -sine * h * 0.16f * d;
      scale =
          clamp(
              0.78f + (float) Math.cos(angle * 0.5f) * 0.22f - Math.min(a, 3f) * 0.04f, 0.56f, 1f);
      ry = -sine * 32f * d;
      rx = (1f - cosine) * 12f * d;
      rz = -cosine * 9f * d * Math.min(a, 1f);
      alpha = clamp(4.3f - a, 0f, 1f);
      z = -a + 0.15f * sine;
      depthShade = clamp(Math.min(a, 3.8f) * 0.21f, 0f, 0.82f);
      elevation = clamp(1f - Math.min(a, 3.5f) * 0.18f + 0.08f * sine, 0.22f, 1.08f);
    } else if (Alch3myRecentsPrefs.LAYOUT_ZERO_G.equals(layout)) {
      float d = Math.max(depth, 0.3f);
      float angle = o * 1.05f;
      float sine = (float) Math.sin(angle);
      tx = sine * w * 0.3f * d;
      ty = -o * h * 0.46f;
      scale = clamp(1f - Math.min(a, 4f) * 0.11f, 0.54f, 1f);
      rx = clamp(o, -2.2f, 2.2f) * 14f * d;
      ry = -sine * 28f * d;
      rz = (float) Math.sin(angle * 0.85f) * 8f * d;
      alpha = clamp(3.8f - a, 0f, 1f);
      z = -a;
      depthShade = clamp(Math.min(a, 3.5f) * 0.23f, 0f, 0.84f);
      elevation = clamp(1.08f - Math.min(a, 3.5f) * 0.22f, 0.24f, 1.08f);
    }

    result.tx = tx;
    result.ty = ty;
    result.scale = scale;
    result.rx = rx;
    result.ry = ry;
    result.rz = rz;
    result.alpha = alpha;
    result.originX = originX;
    result.originY = originY;
    result.z = z;
    result.depthShade = depthShade;
    result.elevation = elevation;
  }

  void setPlain() {
    tx = ty = rx = ry = rz = z = depthShade = 0f;
    scale = alpha = elevation = 1f;
    originX = originY = 0.5f;
  }

  public static float cameraDistance(float cardWidth, float cardHeight, int densityDpi) {
    return EYE_DISTANCE * Math.max(cardWidth, cardHeight) * densityDpi / POINTS_PER_INCH;
  }

  public static float pivotShift(float origin, float viewSize, float cardSize) {
    return (origin - 0.5f) * (cardSize - viewSize);
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }
}
