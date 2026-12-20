/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import com.android.app.animation.Interpolators;
import com.android.launcher3.R;
import com.android.quickstep.task.thumbnail.TaskContentView;
import com.android.quickstep.views.RecentsView;
import com.android.quickstep.views.TaskView;
import com.android.systemui.shared.recents.model.Task;
import java.util.IdentityHashMap;
import java.util.Map;

/** Applies Recall-inspired layouts and glass styling to existing Quickstep TaskViews. */
public final class Alch3myRecentsLayoutEngine
    implements SharedPreferences.OnSharedPreferenceChangeListener {
  private static final String TAG = "Alch3myRecentsLayout";

  private final RecentsView<?, ?> mRecentsView;
  private final Context mContext;
  private final SharedPreferences mPreferences;
  private final RecentsLayoutTransform mLayoutTransform = new RecentsLayoutTransform();
  private final Alch3myTaskReflectionRenderer mReflectionRenderer;
  private final ViewOutlineProvider mOutlineProvider =
      new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, android.graphics.Outline outline) {
          float radius = mResolvedSpec == null ? dpToPx(24) : dpToPx(mResolvedSpec.cornerRadius);
          outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
        }
      };

  private boolean mActive;
  private boolean mExiting;
  private boolean mPreferencesRegistered;
  private boolean mFocusAdjusted;
  private RecentsThemeSpec mResolvedSpec;
  private BackdropDrawable mBackdropDrawable;
  private ValueAnimator mEnterAnimator;
  private ValueAnimator mTaskLaunchAnimator;
  private final Map<TaskView, RecallCardOverlayDrawable> mTaskOverlays = new IdentityHashMap<>();
  private final Map<View, Drawable> mHeaderBackgrounds = new IdentityHashMap<>();
  private float mEnterProgress = 1f;
  private float mTaskLaunchProgress;
  private TaskView mOpeningTaskView;
  private Runnable mPendingTaskLaunch;
  private int mLastPage = -1;

  public Alch3myRecentsLayoutEngine(RecentsView<?, ?> recentsView) {
    mRecentsView = recentsView;
    mContext = recentsView.getContext();
    mReflectionRenderer =
        new Alch3myTaskReflectionRenderer(mContext.getResources().getDisplayMetrics().density);
    mPreferences = Alch3myRecentsPrefs.getPreferences(mContext);
    Alch3myRecentsPrefs.ensureRuntimeDefaults(mContext);
  }

  public void setActive(boolean active) {
    if (mActive == active) {
      if (active) {
        if (mExiting) {
          mExiting = false;
          if (!mPreferencesRegistered) {
            mPreferences.registerOnSharedPreferenceChangeListener(this);
            mPreferencesRegistered = true;
          }
          applyWindowBlur();
          startEnterAnimation();
        }
        applyVisualStyle();
        update();
      }
      return;
    }
    mActive = active;
    if (active) {
      mExiting = false;
      mFocusAdjusted = false;
      mLastPage = mRecentsView.getCurrentPage();
      if (!mPreferencesRegistered) {
        mPreferences.registerOnSharedPreferenceChangeListener(this);
        mPreferencesRegistered = true;
      }
      applyVisualStyle();
      applyBackdrop();
      mRecentsView.setAlch3myRecentsBlurOverride(true);
      applyWindowBlur();
      startEnterAnimation();
      update();
    } else {
      cancelEnterAnimation();
      cancelTaskLaunch(false);
      if (mPreferencesRegistered) {
        mPreferences.unregisterOnSharedPreferenceChangeListener(this);
        mPreferencesRegistered = false;
      }
      resetTaskViews();
      mTaskOverlays.clear();
      mHeaderBackgrounds.clear();
      mRecentsView.setBackground(null);
      clearWindowBlur();
      mRecentsView.setAlch3myRecentsBlurOverride(false);
      mRecentsView.invalidate();
    }
  }

  public void prepareExit() {
    if (!mActive || mExiting) {
      return;
    }
    if (isTaskLaunchInProgress()) {
      clearWindowBlur();
      return;
    }
    mExiting = true;
    if (mPreferencesRegistered) {
      mPreferences.unregisterOnSharedPreferenceChangeListener(this);
      mPreferencesRegistered = false;
    }
    clearWindowBlur();
    startExitAnimation();
  }

  public boolean startTaskLaunch(TaskView taskView, Runnable launchAction) {
    if (!mActive || taskView == null || launchAction == null) {
      return false;
    }
    if (mOpeningTaskView != null) {
      return true;
    }

    mOpeningTaskView = taskView;
    mPendingTaskLaunch = launchAction;
    if (mResolvedSpec == null
        || !mResolvedSpec.zoomOpen
        || Alch3myRecentsPrefs.LAYOUT_GRID.equals(mResolvedSpec.layout)) {
      mTaskLaunchProgress = 1f;
      mPendingTaskLaunch = null;
      clearWindowBlur();
      launchAction.run();
      return true;
    }

    cancelEnterAnimation();
    cancelTaskLaunchAnimation();
    mTaskLaunchProgress = 0f;
    long duration =
        Math.max(55, Math.min(150, (long) (115f / Math.max(mResolvedSpec.animSpeed, 0.4f))));
    mTaskLaunchAnimator = ValueAnimator.ofFloat(0f, 1f);
    mTaskLaunchAnimator.setDuration(duration);
    mTaskLaunchAnimator.setInterpolator(Interpolators.FAST_OUT_LINEAR_IN);
    mTaskLaunchAnimator.addUpdateListener(
        animation -> {
          mTaskLaunchProgress = (float) animation.getAnimatedValue();
          update();
        });
    mTaskLaunchAnimator.addListener(
        new AnimatorListenerAdapter() {
          @Override
          public void onAnimationEnd(Animator animation) {
            Runnable pending = mPendingTaskLaunch;
            mPendingTaskLaunch = null;
            mTaskLaunchAnimator = null;
            if (pending != null && mActive && mOpeningTaskView == taskView) {
              clearWindowBlur();
              pending.run();
            }
          }
        });
    mTaskLaunchAnimator.start();
    return true;
  }

  public void cancelTaskLaunch() {
    cancelTaskLaunch(true);
  }

  public boolean isTaskLaunchInProgress() {
    return mOpeningTaskView != null;
  }

  public void refreshStyle() {
    if (!mActive) return;
    applyVisualStyle();
    applyBackdrop();
    applyWindowBlur();
    update();
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
    if (!mActive) return;
    mExiting = false;
    cancelEnterAnimation();
    applyVisualStyle();
    applyBackdrop();
    applyWindowBlur();
    update();
  }

  public void update() {
    if (!mActive) {
      return;
    }
    if (mBackdropDrawable != null) {
      mBackdropDrawable.setBounds(0, 0, mRecentsView.getWidth(), mRecentsView.getHeight());
      mBackdropDrawable.setProgress(mEnterProgress);
    }
    if (mResolvedSpec == null) {
      applyVisualStyle();
    }
    applyMissingTaskStyles();
    adjustInitialFocusIfNeeded();
    if (mRecentsView.getWidth() <= 0 || mRecentsView.getHeight() <= 0) {
      return;
    }
    if (mRecentsView.showAsGrid() || Alch3myRecentsPrefs.LAYOUT_GRID.equals(mResolvedSpec.layout)) {
      for (TaskView taskView : mRecentsView.getTaskViews()) {
        taskView.setAlch3myReflectionEnabled(false);
      }
      resetTaskTransforms();
      return;
    }

    int primaryScroll = mRecentsView.getPagedOrientationHandler().getPrimaryScroll(mRecentsView);
    boolean primaryHorizontal =
        Math.abs(mRecentsView.getPagedOrientationHandler().getDegreesRotated()) % 180f == 0f;
    float depth = mResolvedSpec.depth;
    boolean vertical = isVerticalLayout(mResolvedSpec.layout);
    float cardScale = clamp(mResolvedSpec.cardScale, 0.75f, 1.2f);
    float cardWidthFraction = getWidthFraction(mResolvedSpec.layout);
    float viewportRatio =
        clamp(mRecentsView.getWidth() / Math.max(1f, mRecentsView.getHeight()), 0.3f, 2.5f);
    float cardWidth = mRecentsView.getWidth() * cardWidthFraction * cardScale;
    float thumbHeight = cardWidth / viewportRatio;
    float maxCardHeight = mRecentsView.getHeight() * (vertical ? 0.60f : 0.66f);
    float chrome = dpToPx(47);
    if (thumbHeight + chrome > maxCardHeight) {
      thumbHeight = Math.max(1f, maxCardHeight - chrome);
      cardWidth = thumbHeight * viewportRatio;
    }
    float cardHeight = thumbHeight + chrome;
    int currentPage = mRecentsView.getCurrentPage();
    if (mResolvedSpec.haptics && mLastPage >= 0 && currentPage != mLastPage) {
      mRecentsView.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE);
    }
    mLastPage = currentPage;

    for (TaskView taskView : mRecentsView.getTaskViews()) {
      taskView.setAlch3myReflectionEnabled(reflectionEnabled());
      int index = mRecentsView.indexOfChild(taskView);
      if (index < 0) continue;
      int pageScroll = mRecentsView.getScrollForPage(index);
      float w = taskView.getWidth() > 0 ? taskView.getWidth() : mRecentsView.getWidth();
      float h = taskView.getHeight() > 0 ? taskView.getHeight() : mRecentsView.getHeight();
      float unit = getPageUnit(index, vertical ? h : w);
      float offset = (pageScroll - primaryScroll) / unit;
      if (mRecentsView.isRtl() && !vertical) {
        offset = -offset;
      }
      if (mResolvedSpec.newestRight && !vertical) {
        offset = -offset;
      }
      int distance = Math.round(Math.abs(offset));
      float rawPrimaryStart = primaryHorizontal ? taskView.getLeft() : taskView.getTop();
      float rawSecondaryStart = primaryHorizontal ? taskView.getTop() : taskView.getLeft();
      float rawPrimarySize = mRecentsView.getPagedOrientationHandler().getPrimarySize(taskView);
      float rawSecondarySize =
          mRecentsView.getPagedOrientationHandler().getSecondaryDimension(taskView);
      float primaryCenter =
          mRecentsView.getPagedOrientationHandler().getPrimarySize(mRecentsView) * 0.5f;
      float secondaryCenter =
          mRecentsView.getPagedOrientationHandler().getSecondaryDimension(mRecentsView) * 0.5f;
      float compensationPrimary =
          primaryCenter - (rawPrimaryStart - primaryScroll + rawPrimarySize * 0.5f);
      float compensationSecondary = secondaryCenter - (rawSecondaryStart + rawSecondarySize * 0.5f);
      if (!mResolvedSpec.showAppPreviews) {
        RecallCardOverlayDrawable overlay = mTaskOverlays.get(taskView);
        Task task = taskView.getFirstTask();
        if (overlay != null && task != null) {
          overlay.setFallback(
              task.icon,
              task.colorBackground == 0 ? mResolvedSpec.accentColor : task.colorBackground);
        }
      }
      applyLayoutTransform(
          taskView,
          mResolvedSpec.layout,
          offset,
          cardWidth,
          cardHeight,
          depth,
          cardWidth / Math.max(w, 1f),
          cardHeight / Math.max(h, 1f),
          distance,
          compensationPrimary,
          compensationSecondary,
          primaryHorizontal);
    }
  }

  public void drawReflections(Canvas canvas) {
    if (mActive && mResolvedSpec != null && reflectionEnabled()) {
      mReflectionRenderer.draw(canvas, mRecentsView, mResolvedSpec.cornerRadius);
    }
  }

  private boolean reflectionEnabled() {
    return RecentsReflectionPolicy.isEnabled(
        mResolvedSpec.layout,
        mResolvedSpec.reflection,
        mResolvedSpec.showAppPreviews,
        mRecentsView.showAsGrid());
  }

  private float getPageUnit(int index, float fallback) {
    float current = mRecentsView.getScrollForPage(index);
    if (index + 1 < mRecentsView.getChildCount()) {
      float next = Math.abs(mRecentsView.getScrollForPage(index + 1) - current);
      if (next >= 1f) return next;
    }
    if (index > 0) {
      float previous = Math.abs(current - mRecentsView.getScrollForPage(index - 1));
      if (previous >= 1f) return previous;
    }
    return Math.max(fallback, 1f);
  }

  private void applyVisualStyle() {
    mResolvedSpec = RecentsThemePresets.resolve(mContext);
    boolean showAsGrid = Alch3myRecentsPrefs.LAYOUT_GRID.equals(mResolvedSpec.layout);
    mRecentsView.setOverviewGridEnabled(showAsGrid);
    RecentsView.RECENTS_GRID_PROGRESS.setValue(mRecentsView, showAsGrid ? 1f : 0f);
    mTaskOverlays.clear();
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      styleTaskView(taskView);
    }
  }

  private void applyMissingTaskStyles() {
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      if (!mTaskOverlays.containsKey(taskView)) {
        styleTaskView(taskView);
      }
    }
  }

  private void styleTaskView(TaskView taskView) {
    taskView.setBackground(createCardDrawable(mResolvedSpec));
    taskView.setClipToOutline(true);
    taskView.setOutlineProvider(mOutlineProvider);
    taskView.invalidateOutline();

    Task task = taskView.getFirstTask();
    RecallCardOverlayDrawable overlay =
        new RecallCardOverlayDrawable(
            mResolvedSpec,
            mResolvedSpec.borderWidth > 0
                ? dpToPx(mResolvedSpec.borderWidth)
                : mResolvedSpec.borderGlow ? dpToPx(1) : 0,
            dpToPx(mResolvedSpec.cornerRadius),
            mContext.getResources().getDisplayMetrics().density,
            !mResolvedSpec.showAppPreviews,
            task == null ? null : task.icon,
            task == null || task.colorBackground == 0
                ? mResolvedSpec.accentColor
                : task.colorBackground);
    mTaskOverlays.put(taskView, overlay);
    taskView.setForeground(overlay);

    int innerRadius = dpToPx(Math.max(4, mResolvedSpec.cornerRadius - 7));
    for (TaskContentView contentView : taskView.getTaskContentViews()) {
      contentView.setCornerRadius(innerRadius);
    }
    taskView.setAlch3myCornerRadius((float) innerRadius);
    for (View snapshotView : taskView.getSnapshotViews()) {
      snapshotView.setVisibility(mResolvedSpec.showAppPreviews ? View.VISIBLE : View.GONE);
    }

    View icon = taskView.findViewById(R.id.icon);
    if (icon != null) {
      icon.setVisibility(View.GONE);
    }
    View iconTitle = taskView.findViewById(R.id.icon_title);
    if (iconTitle != null) {
      iconTitle.setVisibility(View.GONE);
    }
    View headerIcon = taskView.findViewById(R.id.header_app_icon);
    if (headerIcon != null) {
      headerIcon.setVisibility(mResolvedSpec.taskIcon ? View.VISIBLE : View.GONE);
    }
    View headerTitle = taskView.findViewById(R.id.header_app_title);
    if (headerTitle != null) {
      headerTitle.setVisibility(mResolvedSpec.taskTitle ? View.VISIBLE : View.GONE);
      if (headerTitle instanceof android.widget.TextView) {
        ((android.widget.TextView) headerTitle).setTextColor(getCardLabelColor());
      }
    }
    View closeButton = taskView.findViewById(R.id.header_close_button);
    if (closeButton != null) {
      closeButton.setVisibility(View.GONE);
    }
    View header = taskView.findViewById(R.id.task_header_view);
    if (header != null) {
      if (!mHeaderBackgrounds.containsKey(header)) {
        mHeaderBackgrounds.put(header, header.getBackground());
      }
      header.setBackground(null);
    }
  }

  private int getCardLabelColor() {
    return Alch3myRecentsPrefs.GLASS_FROST.equals(mResolvedSpec.glassTint)
            && mResolvedSpec.glassOpacity > 0.85f
        ? 0xff15181d
        : Color.WHITE;
  }

  private void applyBackdrop() {
    if (mResolvedSpec == null) {
      mResolvedSpec = RecentsThemePresets.resolve(mContext);
    }
    mBackdropDrawable = new BackdropDrawable(mResolvedSpec);
    mBackdropDrawable.setBounds(0, 0, mRecentsView.getWidth(), mRecentsView.getHeight());
    mRecentsView.setBackground(mBackdropDrawable);
  }

  private Drawable createCardDrawable(RecentsThemeSpec spec) {
    return new RecallGlassDrawable(
        RecentsGlassColors.color(spec, true),
        RecentsGlassColors.color(spec, false),
        dpToPx(spec.cornerRadius));
  }

  private void applyLayoutTransform(
      TaskView taskView,
      String layout,
      float o,
      float w,
      float h,
      float depth,
      float baseScaleX,
      float baseScaleY,
      int distance,
      float compensationPrimary,
      float compensationSecondary,
      boolean primaryHorizontal) {
    RecentsLayoutTransform.calculate(mLayoutTransform, layout, o, w, h, depth);
    float tx = mLayoutTransform.tx;
    float ty = mLayoutTransform.ty;
    float scale = mLayoutTransform.scale;
    float rx = mLayoutTransform.rx;
    float ry = mLayoutTransform.ry;
    float rz = mLayoutTransform.rz;
    float alpha = mLayoutTransform.alpha;
    float originX = mLayoutTransform.originX;
    float originY = mLayoutTransform.originY;
    float z = mLayoutTransform.z;
    float depthShade = mLayoutTransform.depthShade;
    float elevation = mLayoutTransform.elevation;

    float scaleX = scale * baseScaleX;
    float scaleY = scale * baseScaleY;
    applyEnterAnimation(
        taskView,
        rx,
        ry,
        rz,
        scaleX,
        scaleY,
        alpha,
        tx,
        ty,
        z,
        originX,
        originY,
        depthShade,
        elevation,
        h,
        w,
        o,
        distance,
        compensationPrimary,
        compensationSecondary,
        primaryHorizontal);
  }

  private void applyEnterAnimation(
      TaskView taskView,
      float rx,
      float ry,
      float rz,
      float scaleX,
      float scaleY,
      float alpha,
      float tx,
      float ty,
      float z,
      float originX,
      float originY,
      float depthShade,
      float elevation,
      float h,
      float w,
      float sheenPhase,
      int distance,
      float compensationPrimary,
      float compensationSecondary,
      boolean primaryHorizontal) {
    float progress = mEnterProgress;
    if (progress < 1f && mResolvedSpec.stagger) {
      progress = clamp(progress * (1f + 0.09f * 5f) - 0.09f * clamp(distance, 0, 5), 0f, 1f);
    }
    float q = 1f - progress;
    String enterAnim = mResolvedSpec.enterAnim;
    if (Alch3myRecentsPrefs.ENTER_ANIM_FADE.equals(enterAnim)) {
      alpha *= progress;
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_ZOOM.equals(enterAnim)) {
      float zoom = 0.55f + 0.45f * progress;
      scaleX *= zoom;
      scaleY *= zoom;
      alpha *= progress;
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_RISE.equals(enterAnim)) {
      ty += q * h * 0.7f;
      alpha *= progress;
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_FLIP_IN.equals(enterAnim)) {
      ry += q * -100f;
      alpha *= Math.min(1f, progress * 2f);
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_SPIN.equals(enterAnim)) {
      rz += q * -30f;
      float zoom = 0.6f + 0.4f * progress;
      scaleX *= zoom;
      scaleY *= zoom;
      alpha *= progress;
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_DROP.equals(enterAnim)) {
      ty -= q * h * 0.9f;
      rx += q * 45f;
      alpha *= progress;
    }

    float finalX = (primaryHorizontal ? compensationPrimary : compensationSecondary) + tx;
    float finalY = (primaryHorizontal ? compensationSecondary : compensationPrimary) + ty;
    float cardAlpha = clamp(alpha, 0f, 1f);

    if (mOpeningTaskView != null) {
      if (taskView == mOpeningTaskView) {
        float inset = dpToPx(7);
        float full = mRecentsView.getWidth() / Math.max(1f, w - inset * 2f);
        finalX = lerp(finalX, 0f, mTaskLaunchProgress);
        finalY = lerp(finalY, -dpToPx(40) * full * 0.5f, mTaskLaunchProgress);
        scaleX = lerp(scaleX, scaleX * full, mTaskLaunchProgress);
        scaleY = lerp(scaleY, scaleY * full, mTaskLaunchProgress);
        rx = lerp(rx, 0f, mTaskLaunchProgress);
        ry = lerp(ry, 0f, mTaskLaunchProgress);
        rz = lerp(rz, 0f, mTaskLaunchProgress);
        cardAlpha = lerp(cardAlpha, 1f, mTaskLaunchProgress);
        depthShade = lerp(depthShade, 0f, mTaskLaunchProgress);
        elevation = lerp(elevation, 1f, mTaskLaunchProgress);
        z = lerp(z, 100f, mTaskLaunchProgress);
      } else {
        cardAlpha *= 1f - mTaskLaunchProgress;
      }
    }

    RecallCardOverlayDrawable overlay = mTaskOverlays.get(taskView);
    if (overlay != null) {
      overlay.update(depthShade, rx, ry, sheenPhase, cardAlpha);
    }
    // View camera distance is in depth pixels, unlike Compose's layer camera distance.
    taskView.setAlch3myTransform(
        finalX,
        finalY,
        scaleX,
        scaleY,
        rx,
        ry,
        rz,
        cardAlpha,
        z * dpToPx(6),
        Math.max(dpToPx(1280), 2f * Math.max(taskView.getWidth(), taskView.getHeight())),
        originX,
        originY,
        dpToPx(26) * elevation * mResolvedSpec.shadowDepth);
  }

  private void resetTaskTransforms() {
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      taskView.resetAlch3myTransform();
    }
  }

  private void resetTaskViews() {
    resetTaskTransforms();
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      taskView.setAlch3myReflectionEnabled(false);
      taskView.setAlch3myCornerRadius(null);
      taskView.setForeground(null);
      taskView.setClipToOutline(false);
      taskView.setOutlineProvider(null);
      taskView.setBackground(null);
      View icon = taskView.findViewById(R.id.icon);
      if (icon != null) icon.setVisibility(View.VISIBLE);
      View headerIcon = taskView.findViewById(R.id.header_app_icon);
      if (headerIcon != null) headerIcon.setVisibility(View.VISIBLE);
      View headerTitle = taskView.findViewById(R.id.header_app_title);
      if (headerTitle != null) headerTitle.setVisibility(View.VISIBLE);
      View closeButton = taskView.findViewById(R.id.header_close_button);
      if (closeButton != null) closeButton.setVisibility(View.VISIBLE);
      View header = taskView.findViewById(R.id.task_header_view);
      if (header != null && mHeaderBackgrounds.containsKey(header)) {
        header.setBackground(mHeaderBackgrounds.remove(header));
      }
      View iconTitle = taskView.findViewById(R.id.icon_title);
      if (iconTitle != null) iconTitle.setVisibility(View.VISIBLE);
      for (View snapshotView : taskView.getSnapshotViews()) {
        snapshotView.setVisibility(View.VISIBLE);
      }
    }
  }

  private void startEnterAnimation() {
    cancelEnterAnimation();
    mExiting = false;
    if (mResolvedSpec == null) {
      mResolvedSpec = RecentsThemePresets.resolve(mContext);
    }
    if (!mResolvedSpec.taskAnimations
        || Alch3myRecentsPrefs.ENTER_ANIM_NONE.equals(mResolvedSpec.enterAnim)) {
      mEnterProgress = 1f;
      return;
    }
    mEnterProgress = 0f;
    long duration = (long) (520f / Math.max(mResolvedSpec.animSpeed, 0.4f));
    mEnterAnimator = ValueAnimator.ofFloat(0f, 1f);
    mEnterAnimator.setDuration(duration);
    mEnterAnimator.setInterpolator(Interpolators.FAST_OUT_SLOW_IN);
    mEnterAnimator.addUpdateListener(
        animation -> {
          mEnterProgress = (float) animation.getAnimatedValue();
          update();
        });
    mEnterAnimator.start();
  }

  private void startExitAnimation() {
    cancelEnterAnimation();
    mExiting = true;
    if (!mResolvedSpec.taskAnimations
        || Alch3myRecentsPrefs.ENTER_ANIM_NONE.equals(mResolvedSpec.enterAnim)) {
      mEnterProgress = 0f;
      update();
      return;
    }
    long duration =
        Math.max(45, Math.min(130, (long) (95f / Math.max(mResolvedSpec.animSpeed, 0.4f))));
    mEnterAnimator = ValueAnimator.ofFloat(1f, 0f);
    mEnterAnimator.setDuration(duration);
    mEnterAnimator.setInterpolator(Interpolators.FAST_OUT_LINEAR_IN);
    mEnterAnimator.addUpdateListener(
        animation -> {
          mEnterProgress = (float) animation.getAnimatedValue();
          update();
        });
    mEnterAnimator.start();
  }

  private void cancelEnterAnimation() {
    if (mEnterAnimator != null) {
      mEnterAnimator.cancel();
      mEnterAnimator.removeAllUpdateListeners();
      mEnterAnimator = null;
    }
    mEnterProgress = 1f;
  }

  private void cancelTaskLaunch(boolean restoreOverlay) {
    TaskView openingTask = mOpeningTaskView;
    mOpeningTaskView = null;
    mPendingTaskLaunch = null;
    mTaskLaunchProgress = 0f;
    cancelTaskLaunchAnimation();
    if (restoreOverlay && mActive && openingTask != null) {
      applyWindowBlur();
      update();
    }
  }

  private void cancelTaskLaunchAnimation() {
    if (mTaskLaunchAnimator != null) {
      mTaskLaunchAnimator.removeAllListeners();
      mTaskLaunchAnimator.cancel();
      mTaskLaunchAnimator.removeAllUpdateListeners();
      mTaskLaunchAnimator = null;
    }
  }

  private void applyWindowBlur() {
    if (!(mContext instanceof Activity) || mResolvedSpec == null) return;
    Window window = ((Activity) mContext).getWindow();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      int radius = mResolvedSpec.blurRadius;
      try {
        if (radius > 0) {
          window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
          window.setBackgroundBlurRadius(radius);
        } else {
          window.setBackgroundBlurRadius(0);
        }
      } catch (RuntimeException e) {
        Log.w(TAG, "Window blur unavailable; using the themed scrim fallback", e);
      }
    }
  }

  private void clearWindowBlur() {
    if (!(mContext instanceof Activity)) return;
    Window window = ((Activity) mContext).getWindow();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      try {
        window.setBackgroundBlurRadius(0);
        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
      } catch (RuntimeException e) {
        Log.w(TAG, "Could not clear window blur", e);
      }
    }
  }

  private boolean isVerticalLayout(String layout) {
    return RecentsReflectionPolicy.isVertical(layout);
  }

  private float getWidthFraction(String layout) {
    if (Alch3myRecentsPrefs.LAYOUT_SWIPE.equals(layout)) return 0.68f;
    if (Alch3myRecentsPrefs.LAYOUT_COVERFLOW.equals(layout)) return 0.60f;
    if (Alch3myRecentsPrefs.LAYOUT_CUBE.equals(layout)) return 0.74f;
    if (Alch3myRecentsPrefs.LAYOUT_STACK.equals(layout)) return 0.80f;
    if (Alch3myRecentsPrefs.LAYOUT_DECK.equals(layout)) return 0.70f;
    if (Alch3myRecentsPrefs.LAYOUT_WHEEL.equals(layout)) return 0.58f;
    if (Alch3myRecentsPrefs.LAYOUT_FAN.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_HELIX.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_ORBIT.equals(layout)) {
      return 0.56f;
    }
    if (Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE.equals(layout)) return 0.78f;
    if (Alch3myRecentsPrefs.LAYOUT_ROLODEX.equals(layout)) return 0.74f;
    if (Alch3myRecentsPrefs.LAYOUT_BOOK.equals(layout)) return 0.68f;
    if (Alch3myRecentsPrefs.LAYOUT_CASCADE.equals(layout)) return 0.62f;
    if (Alch3myRecentsPrefs.LAYOUT_HOLO_DECK.equals(layout)) return 0.58f;
    if (Alch3myRecentsPrefs.LAYOUT_PRISM.equals(layout)) return 0.66f;
    if (Alch3myRecentsPrefs.LAYOUT_VORTEX.equals(layout)) return 0.54f;
    if (Alch3myRecentsPrefs.LAYOUT_HYPERWARP.equals(layout)) return 0.74f;
    if (Alch3myRecentsPrefs.LAYOUT_CYBER_WAVE.equals(layout)) return 0.56f;
    if (Alch3myRecentsPrefs.LAYOUT_ZERO_G.equals(layout)) return 0.68f;
    if (Alch3myRecentsPrefs.LAYOUT_GRID.equals(layout)) return 0.46f;
    return 0.60f;
  }

  private void adjustInitialFocusIfNeeded() {
    if (mFocusAdjusted || mRecentsView.showAsGrid()) {
      return;
    }
    if (!mResolvedSpec.focusPrevious) {
      mFocusAdjusted = true;
      return;
    }
    TaskView first = null;
    TaskView second = null;
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      if (first == null) {
        first = taskView;
      } else {
        second = taskView;
        break;
      }
    }
    if (second == null) {
      return;
    }
    mFocusAdjusted = true;
    if (mRecentsView.getCurrentPage() == mRecentsView.indexOfChild(first)) {
      mRecentsView.snapToPageImmediately(mRecentsView.indexOfChild(second));
    }
  }

  private int dpToPx(int value) {
    return Math.round(value * mContext.getResources().getDisplayMetrics().density);
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }

  private static float lerp(float from, float to, float fraction) {
    return from + (to - from) * fraction;
  }

  private static final class RecallGlassDrawable extends Drawable {
    private final Paint mBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int mTop;
    private final int mBottom;
    private final float mCornerRadius;

    RecallGlassDrawable(int top, int bottom, float cornerRadius) {
      mTop = top;
      mBottom = bottom;
      mCornerRadius = cornerRadius;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
      super.onBoundsChange(bounds);
      if (bounds.isEmpty()) return;
      mBasePaint.setShader(
          new LinearGradient(
              0, bounds.top, 0, bounds.bottom, mTop, mBottom, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
      Rect bounds = getBounds();
      canvas.drawRoundRect(
          bounds.left,
          bounds.top,
          bounds.right,
          bounds.bottom,
          mCornerRadius,
          mCornerRadius,
          mBasePaint);
    }

    @Override
    public void setAlpha(int alpha) {
      mBasePaint.setAlpha(alpha);
      invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
      mBasePaint.setColorFilter(colorFilter);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  private static final class RecallCardOverlayDrawable extends Drawable {
    private final Paint mDepthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDirectionalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mSheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFallbackBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFallbackHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFallbackChipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFallbackChipBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFallbackContentBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix mSheenMatrix = new Matrix();
    private final Rect mFallbackIconBounds = new Rect();
    private final RectF mFallbackContentBounds = new RectF();
    private final RectF mFallbackChipBounds = new RectF();
    private final RecentsThemeSpec mSpec;
    private final float mBorderWidth;
    private final float mCornerRadius;
    private final float mDensity;
    private final boolean mShowFallback;
    private Drawable mFallbackSource;
    private Drawable mFallbackIcon;
    private int mFallbackColor;
    private Shader mSheenShader;
    private Shader mHorizontalLeftShader;
    private Shader mHorizontalRightShader;
    private Shader mVerticalTopShader;
    private Shader mVerticalBottomShader;
    private float mDepthShade;
    private float mRotationX;
    private float mRotationY;
    private float mSheenPhase;

    RecallCardOverlayDrawable(
        RecentsThemeSpec spec,
        float borderWidth,
        float cornerRadius,
        float density,
        boolean showFallback,
        Drawable fallbackSource,
        int fallbackColor) {
      mSpec = spec;
      mBorderWidth = borderWidth;
      mCornerRadius = cornerRadius;
      mDensity = density;
      mShowFallback = showFallback;
      mBorderPaint.setStyle(Paint.Style.STROKE);
      mBorderPaint.setStrokeWidth(Math.max(borderWidth, 0f));
      mFallbackChipBorderPaint.setStyle(Paint.Style.STROKE);
      mFallbackChipBorderPaint.setStrokeWidth(0.9f * density);
      mFallbackChipBorderPaint.setColor(Color.argb(71, 255, 255, 255));
      mFallbackContentBorderPaint.setStyle(Paint.Style.STROKE);
      mFallbackContentBorderPaint.setStrokeWidth(0.6f * density);
      mFallbackContentBorderPaint.setColor(Color.argb(36, 255, 255, 255));
      mFallbackChipPaint.setColor(Color.argb(36, 255, 255, 255));
      setFallback(fallbackSource, fallbackColor);
    }

    void update(float depthShade, float rotationX, float rotationY, float sheenPhase, float alpha) {
      mDepthShade = clamp(depthShade, 0f, 1f);
      mRotationX = rotationX;
      mRotationY = rotationY;
      mSheenPhase = sheenPhase;
      setAlpha(Math.round(clamp(alpha, 0f, 1f) * 255f));
    }

    void setFallback(Drawable source, int color) {
      boolean changed = false;
      if (mFallbackSource != source) {
        changed = true;
        mFallbackSource = source;
        if (source == null) {
          mFallbackIcon = null;
        } else {
          Drawable.ConstantState state = source.getConstantState();
          mFallbackIcon = state == null ? source.mutate() : state.newDrawable().mutate();
          mFallbackIcon.setBounds(mFallbackIconBounds);
        }
      }
      if (mFallbackColor != color) {
        changed = true;
        mFallbackColor = color;
        updateFallbackShaders();
      }
      if (changed) {
        invalidateSelf();
      }
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
      super.onBoundsChange(bounds);
      if (bounds.isEmpty()) return;
      int dark = Color.rgb(3, 6, 14);
      int horizontalMid = Color.argb(71, Color.red(dark), Color.green(dark), Color.blue(dark));
      int horizontalEdge = Color.argb(128, Color.red(dark), Color.green(dark), Color.blue(dark));
      mHorizontalLeftShader =
          new LinearGradient(
              bounds.left,
              0,
              bounds.right,
              0,
              new int[] {horizontalEdge, horizontalMid, Color.TRANSPARENT},
              new float[] {0f, 0.28f, 1f},
              Shader.TileMode.CLAMP);
      mHorizontalRightShader =
          new LinearGradient(
              bounds.left,
              0,
              bounds.right,
              0,
              new int[] {Color.TRANSPARENT, horizontalMid, horizontalEdge},
              new float[] {0f, 0.72f, 1f},
              Shader.TileMode.CLAMP);
      mVerticalTopShader =
          new LinearGradient(
              0,
              bounds.top,
              0,
              bounds.bottom,
              new int[] {horizontalEdge, horizontalMid, Color.TRANSPARENT},
              new float[] {0f, 0.25f, 1f},
              Shader.TileMode.CLAMP);
      mVerticalBottomShader =
          new LinearGradient(
              0,
              bounds.top,
              0,
              bounds.bottom,
              new int[] {Color.TRANSPARENT, horizontalMid, horizontalEdge},
              new float[] {0f, 0.75f, 1f},
              Shader.TileMode.CLAMP);
      mSheenShader =
          new LinearGradient(
              bounds.left,
              bounds.top,
              bounds.right,
              bounds.bottom,
              new int[] {
                Color.TRANSPARENT,
                Color.argb(41, 255, 255, 255),
                Color.argb(13, 255, 255, 255),
                Color.TRANSPARENT
              },
              new float[] {0f, 0.45f, 0.52f, 1f},
              Shader.TileMode.CLAMP);
      mBorderPaint.setShader(
          mSpec.borderGlow
              ? new LinearGradient(
                  bounds.left,
                  bounds.top,
                  bounds.right,
                  bounds.bottom,
                  new int[] {
                    Color.argb(204, 255, 255, 255),
                    Color.argb(26, 255, 255, 255),
                    Color.argb(114, 255, 255, 255)
                  },
                  null,
                  Shader.TileMode.CLAMP)
              : new LinearGradient(
                  bounds.left,
                  bounds.top,
                  bounds.right,
                  bounds.bottom,
                  new int[] {Color.argb(61, 255, 255, 255), Color.argb(36, 255, 255, 255)},
                  null,
                  Shader.TileMode.CLAMP));
      updateFallbackBounds();
      updateFallbackShaders();
    }

    private void updateFallbackBounds() {
      Rect bounds = getBounds();
      if (bounds.isEmpty()) return;
      float pad = 7f * mDensity;
      mFallbackContentBounds.set(
          bounds.left + pad, bounds.top + 40f * mDensity, bounds.right - pad, bounds.bottom - pad);

      float chipSize = 76f * mDensity;
      float chipLeft = mFallbackContentBounds.centerX() - chipSize * 0.5f;
      float chipTop = mFallbackContentBounds.centerY() - chipSize * 0.5f;
      mFallbackChipBounds.set(chipLeft, chipTop, chipLeft + chipSize, chipTop + chipSize);
      float iconSize = 48f * mDensity;
      float iconLeft = mFallbackChipBounds.centerX() - iconSize * 0.5f;
      float iconTop = mFallbackChipBounds.centerY() - iconSize * 0.5f;
      mFallbackIconBounds.set(
          Math.round(iconLeft),
          Math.round(iconTop),
          Math.round(iconLeft + iconSize),
          Math.round(iconTop + iconSize));
      if (mFallbackIcon != null) {
        mFallbackIcon.setBounds(mFallbackIconBounds);
      }
    }

    private void updateFallbackShaders() {
      Rect bounds = getBounds();
      if (bounds.isEmpty()) return;
      int tint = mFallbackColor == 0 ? mSpec.accentColor : mFallbackColor;
      mFallbackBackgroundPaint.setShader(
          new LinearGradient(
              0,
              mFallbackContentBounds.top,
              0,
              mFallbackContentBounds.bottom,
              Color.argb(
                  Math.round(0.36f * 255f), Color.red(tint), Color.green(tint), Color.blue(tint)),
              Color.argb(158, 12, 15, 20),
              Shader.TileMode.CLAMP));
      mFallbackHaloPaint.setShader(
          new RadialGradient(
              mFallbackContentBounds.centerX(),
              mFallbackContentBounds.centerY(),
              Math.max(1f, mFallbackContentBounds.width() * 0.58f),
              new int[] {
                Color.argb(
                    Math.round(0.34f * 255f), Color.red(tint), Color.green(tint), Color.blue(tint)),
                Color.TRANSPARENT
              },
              null,
              Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
      Rect bounds = getBounds();
      float baseAlpha = clamp(mDepthShade * 0.50f * mSpec.shadowDepth, 0f, 0.64f);
      if (baseAlpha > 0f) {
        mDepthPaint.setColor(Color.argb(Math.round(baseAlpha * 255f), 3, 6, 14));
        canvas.drawRect(bounds, mDepthPaint);
      }

      float yTilt = clamp(Math.abs(mRotationY) / 70f, 0f, 1f) * 0.34f * mSpec.shadowDepth;
      if (yTilt > 0.01f) {
        mDirectionalPaint.setShader(
            mRotationY > 0f ? mHorizontalLeftShader : mHorizontalRightShader);
        mDirectionalPaint.setAlpha(Math.round(clamp(yTilt, 0f, 0.50f) * 255f));
        canvas.drawRect(bounds, mDirectionalPaint);
      }

      float xTilt = clamp(Math.abs(mRotationX) / 55f, 0f, 1f) * 0.28f * mSpec.shadowDepth;
      if (xTilt > 0.01f) {
        mDirectionalPaint.setShader(mRotationX > 0f ? mVerticalBottomShader : mVerticalTopShader);
        mDirectionalPaint.setAlpha(Math.round(clamp(xTilt, 0f, 0.45f) * 255f));
        canvas.drawRect(bounds, mDirectionalPaint);
      }

      if (mShowFallback && !mFallbackContentBounds.isEmpty()) {
        float contentRadius = Math.max(4f * mDensity, mCornerRadius - 7f * mDensity);
        canvas.drawRoundRect(
            mFallbackContentBounds, contentRadius, contentRadius, mFallbackBackgroundPaint);
        canvas.drawRoundRect(
            mFallbackContentBounds, contentRadius, contentRadius, mFallbackHaloPaint);
        canvas.drawRoundRect(
            mFallbackContentBounds.left + 0.3f * mDensity,
            mFallbackContentBounds.top + 0.3f * mDensity,
            mFallbackContentBounds.right - 0.3f * mDensity,
            mFallbackContentBounds.bottom - 0.3f * mDensity,
            contentRadius,
            contentRadius,
            mFallbackContentBorderPaint);
        canvas.drawRoundRect(
            mFallbackChipBounds, 24f * mDensity, 24f * mDensity, mFallbackChipPaint);
        canvas.drawRoundRect(
            mFallbackChipBounds, 24f * mDensity, 24f * mDensity, mFallbackChipBorderPaint);
        if (mFallbackIcon != null) {
          mFallbackIcon.draw(canvas);
        }
      }

      if (mSpec.sheen && mSheenShader != null) {
        float c = (0.5f - mSheenPhase * 0.45f) * bounds.width();
        mSheenMatrix.setTranslate(c - bounds.width() * 0.5f, 0f);
        mSheenShader.setLocalMatrix(mSheenMatrix);
        mSheenPaint.setShader(mSheenShader);
        canvas.drawRoundRect(
            bounds.left,
            bounds.top,
            bounds.right,
            bounds.bottom,
            Math.max(1f, mCornerRadius),
            Math.max(1f, mCornerRadius),
            mSheenPaint);
      }

      if (mBorderWidth > 0f) {
        float inset = mBorderWidth * 0.5f;
        canvas.drawRoundRect(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset,
            Math.max(1f, mCornerRadius),
            Math.max(1f, mCornerRadius),
            mBorderPaint);
      }
    }

    @Override
    public void setAlpha(int alpha) {
      invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
      mDepthPaint.setColorFilter(colorFilter);
      mDirectionalPaint.setColorFilter(colorFilter);
      mSheenPaint.setColorFilter(colorFilter);
      mBorderPaint.setColorFilter(colorFilter);
      mFallbackBackgroundPaint.setColorFilter(colorFilter);
      mFallbackHaloPaint.setColorFilter(colorFilter);
      mFallbackChipPaint.setColorFilter(colorFilter);
      mFallbackChipBorderPaint.setColorFilter(colorFilter);
      mFallbackContentBorderPaint.setColorFilter(colorFilter);
      if (mFallbackIcon != null) {
        mFallbackIcon.setColorFilter(colorFilter);
      }
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  private static final class BackdropDrawable extends Drawable {
    private final Paint mBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mSecondPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mBounds = new Rect();
    private final RecentsThemeSpec mSpec;
    private float mProgress = 1f;
    private int mAlpha = 255;

    BackdropDrawable(RecentsThemeSpec spec) {
      mSpec = spec;
      mBasePaint.setStyle(Paint.Style.FILL);
      mAccentPaint.setStyle(Paint.Style.FILL);
      mSecondPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
      super.onBoundsChange(bounds);
      mBounds.set(bounds);
      if (mBounds.isEmpty()) return;
      // The state-owned Overview scrim supplies dim/color. This drawable only adds Recall aurora.
      mBasePaint.setColor(Color.TRANSPARENT);
      if (mSpec.aurora) {
        float w = mBounds.width();
        float h = mBounds.height();
        mAccentPaint.setShader(
            new RadialGradient(
                w * 0.15f,
                h * 0.22f,
                w * 0.90f,
                new int[] {
                  Color.argb(
                      77,
                      Color.red(mSpec.accentColor),
                      Color.green(mSpec.accentColor),
                      Color.blue(mSpec.accentColor)),
                  Color.TRANSPARENT
                },
                null,
                Shader.TileMode.CLAMP));
        mSecondPaint.setShader(
            new RadialGradient(
                w * 0.90f,
                h * 0.82f,
                w * 0.85f,
                new int[] {Color.argb(61, 214, 190, 228), Color.TRANSPARENT},
                null,
                Shader.TileMode.CLAMP));
      } else {
        mAccentPaint.setShader(null);
        mSecondPaint.setShader(null);
      }
    }

    @Override
    public void draw(Canvas canvas) {
      canvas.drawRect(mBounds, mBasePaint);
      if (mSpec.aurora && !mBounds.isEmpty()) {
        canvas.drawRect(mBounds, mAccentPaint);
        canvas.drawRect(mBounds, mSecondPaint);
      }
    }

    void setProgress(float progress) {
      mProgress = clamp(progress, 0f, 1f);
      int alpha = Math.round(mProgress * mAlpha);
      mAccentPaint.setAlpha(alpha);
      mSecondPaint.setAlpha(alpha);
      invalidateSelf();
    }

    @Override
    public void setAlpha(int alpha) {
      mAlpha = alpha;
      setProgress(mProgress);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
      mBasePaint.setColorFilter(colorFilter);
      mAccentPaint.setColorFilter(colorFilter);
      mSecondPaint.setColorFilter(colorFilter);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
