/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewParent;
import com.android.quickstep.task.thumbnail.TaskThumbnailView;
import com.android.quickstep.views.RecentsView;
import com.android.quickstep.views.TaskContainer;
import com.android.quickstep.views.TaskView;
import java.util.List;

/** Draws existing, privacy-filtered task snapshots behind their transformed cards. */
final class Alch3myTaskReflectionRenderer {
  private final Paint mLayerPaint = new Paint();
  private final Paint mMaskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final LinearGradient mMask =
      new LinearGradient(
          0,
          0,
          0,
          1,
          new int[] {Color.TRANSPARENT, Color.TRANSPARENT, Color.BLACK},
          new float[] {0f, .62f, 1f},
          Shader.TileMode.CLAMP);
  private final RectF mBounds = new RectF();
  private final RectF mLayerBounds = new RectF();
  private final Rect mThumbnailBounds = new Rect();
  private final Path mClip = new Path();
  private final float mDensity;

  Alch3myTaskReflectionRenderer(float density) {
    mDensity = density;
    mMaskPaint.setShader(mMask);
    mMaskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
  }

  void draw(
      Canvas canvas,
      RecentsView<?, ?> recents,
      int thumbnailRadius,
      TaskView appearing,
      float appeared) {
    // Task snapshots may be hardware bitmaps, which cannot be drawn into a software canvas.
    if (!canvas.isHardwareAccelerated()) return;
    for (int i = 0; i < recents.getChildCount(); i++) {
      View child = recents.getChildAt(i);
      if (!(child instanceof TaskView)) continue;
      TaskView task = (TaskView) child;
      float strength = task == appearing ? appeared : 1f;
      if (strength <= 0f
          || !task.isAlch3myReflectionEnabled()
          || task.isBeingDismissed()
          || task.isBeingDraggedForDismissal()
          || task.getGroupTask() == null
          || task.getVisibility() != View.VISIBLE
          || task.getAlpha() < 0.02f
          || Math.abs(task.getRotationY()) > 75f
          || Math.abs(task.getRotationX()) > 75f
          || task.getWidth() <= 0
          || task.getHeight() <= 0) continue;

      List<TaskContainer> containers = task.getTaskContainers();
      boolean hasSnapshot = false;
      for (int j = 0; j < containers.size(); j++) {
        TaskThumbnailView thumbnail = containers.get(j).getSnapshotView();
        if (thumbnail.isAlch3myReflectionAvailable()
            && thumbnail.getWidth() > 0
            && thumbnail.getHeight() > 0
            && descendantAlpha(thumbnail, task) > 0f) {
          hasSnapshot = true;
          break;
        }
      }
      if (!hasSnapshot) continue;

      float inset = 7f * mDensity;
      float width = task.getWidth() - 2f * inset;
      float height = task.getHeight() - 2f * inset;
      if (width <= 0 || height <= 0) continue;
      int cardSave = canvas.save();
      canvas.translate(task.getLeft(), task.getTop());
      canvas.concat(task.getMatrix());
      canvas.translate(inset, task.getHeight() - inset + 10f * mDensity);
      canvas.scale(1f, -1f);
      canvas.translate(0, -height);
      mLayerBounds.set(0, height * .62f, width, height);
      if (canvas.quickReject(mLayerBounds)) {
        canvas.restoreToCount(cardSave);
        continue;
      }

      mBounds.set(0, 0, width, height);
      mLayerPaint.setAlpha(Math.round(255f * .42f * strength * task.getAlpha()));
      int layer = canvas.saveLayer(mLayerBounds, mLayerPaint);
      canvas.clipRect(mLayerBounds);
      float radius = thumbnailRadius * mDensity;
      mClip.rewind();
      mClip.addRoundRect(mBounds, radius, radius, Path.Direction.CW);
      canvas.clipPath(mClip);
      for (int j = 0; j < containers.size(); j++) {
        TaskThumbnailView thumbnail = containers.get(j).getSnapshotView();
        float alpha = descendantAlpha(thumbnail, task);
        if (!thumbnail.isAlch3myReflectionAvailable()
            || thumbnail.getWidth() <= 0
            || thumbnail.getHeight() <= 0
            || alpha <= 0f) continue;

        float left = 0f, top = 0f, right = width, bottom = height;
        if (containers.size() > 1) {
          mThumbnailBounds.set(0, 0, thumbnail.getWidth(), thumbnail.getHeight());
          task.offsetDescendantRectToMyCoords(thumbnail, mThumbnailBounds);
          left = width * mThumbnailBounds.left / task.getWidth();
          top = height * mThumbnailBounds.top / task.getHeight();
          right = width * mThumbnailBounds.right / task.getWidth();
          bottom = height * mThumbnailBounds.bottom / task.getHeight();
        }
        int save = canvas.save();
        canvas.translate(left, top);
        canvas.scale((right - left) / thumbnail.getWidth(), (bottom - top) / thumbnail.getHeight());
        canvas.clipRect(0, 0, thumbnail.getWidth(), thumbnail.getHeight());
        if (alpha < .999f) {
          int alphaLayer =
              canvas.saveLayerAlpha(
                  0, 0, thumbnail.getWidth(), thumbnail.getHeight(), Math.round(255f * alpha));
          thumbnail.draw(canvas);
          canvas.restoreToCount(alphaLayer);
        } else {
          thumbnail.draw(canvas);
        }
        canvas.restoreToCount(save);
      }
      int maskSave = canvas.save();
      canvas.scale(1f, height);
      canvas.drawRect(0, 0, width, 1, mMaskPaint);
      canvas.restoreToCount(maskSave);
      canvas.restoreToCount(layer);
      canvas.restoreToCount(cardSave);
    }
  }

  private static float descendantAlpha(View view, TaskView task) {
    float alpha = 1f;
    View current = view;
    while (current != task) {
      if (current.getVisibility() != View.VISIBLE) return 0f;
      alpha *= current.getAlpha();
      ViewParent parent = current.getParent();
      if (!(parent instanceof View)) return 0f;
      current = (View) parent;
    }
    return alpha;
  }
}
