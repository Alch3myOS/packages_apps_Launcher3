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
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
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
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.OverScroller;
import android.widget.TextView;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.android.app.animation.Interpolators;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.quickstep.RemoteTargetGluer.RemoteTargetHandle;
import com.android.quickstep.orientation.RecentsPagedOrientationHandler;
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
  private static final float MAX_VELOCITY_TILT_DEG = 11f;
  private static final float MAX_REFLECTION_OFFSET = 1.6f;
  private static final float SETTLE_SPRING_RANGE = 0.35f;

  private static final int MAX_ENTER_TURNS = 5;
  private static final float SCROLL_VELOCITY_MAX_AGE_SEC = 0.1f;

  private static final long WINDOW_FRAME_DURATION = 150;

  private static final long WINDOW_RELEASE_DURATION = 220;

  private static final int GRID_TOP_DP = 16;

  private static final int GRID_BOTTOM_DP = 96;

  private final RecentsView<?, ?> mRecentsView;
  private final Context mContext;
  private final float mDensity;
  private final int mDensityDpi;
  private final SharedPreferences mPreferences;
  private final RecentsLayoutTransform mLayoutTransform = new RecentsLayoutTransform();
  private final Alch3myTaskReflectionRenderer mReflectionRenderer;
  private final ViewOutlineProvider mOutlineProvider =
      new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, android.graphics.Outline outline) {
          float radius = mResolvedSpec == null ? dpToPx(24) : dpToPx(mResolvedSpec.cornerRadius);
          outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
          outline.setAlpha(0.99f);
        }
      };

  private boolean mActive;
  private boolean mPrepared;
  private boolean mStyleDirty = true;
  private boolean mExiting;
  private boolean mPreferencesRegistered;
  private boolean mFocusAdjusted;
  private RecentsThemeSpec mResolvedSpec;
  private boolean mIsVerticalLayout;
  private boolean mIsGridLayout;
  private final RecentsGrid mGrid;
  private View mInfoView;

  private int mGridFirst = -1;

  private int mGridLast = -1;
  private float mCardWidthFraction = 0.60f;
  private float mCardWidth;
  private float mCardHeight;
  private BackdropDrawable mBackdropDrawable;
  private ValueAnimator mEnterAnimator;
  private ValueAnimator mTaskLaunchAnimator;
  private final Map<TaskView, RecallCardOverlayDrawable> mTaskOverlays = new IdentityHashMap<>();
  private final Map<TaskView, StockChrome> mStockChrome = new IdentityHashMap<>();
  private float mEnterProgress = 1f;
  private TaskView mEnterAnchor;
  private TaskView mWindowCard;
  private final RectF mWindowBounds = new RectF();
  private float mWindowCardX;
  private float mWindowCardY;
  private float mWindowCardScaleX;
  private float mWindowCardScaleY;
  private float mWindowCardHomeX;
  private float mWindowCardHomeY;
  private final RecentsLayoutTransform mWindowCardRest = new RecentsLayoutTransform();
  private float mWindowFrame;
  private float mExitFrom = 1f;
  private ValueAnimator mWindowFrameAnimator;
  private float mWindowHold;
  private ValueAnimator mWindowHoldAnimator;
  private boolean mWindowMoved;
  private TaskView mReflectionCard;
  private float mReflectionStrength;
  private ValueAnimator mReflectionAnimator;
  private boolean mOpenedFromApp;
  private float mClearedProgress;
  private ValueAnimator mClearedAnimator;
  private boolean mUpdateRequested;
  private boolean mRestyleRequested;
  private SpringAnimation mSettleSpring;
  private float mSettleScroll;
  private float mSettleTarget;
  private float mReleaseBias;
  private boolean mReleasing;
  private boolean mSettling;
  private float mScrollVelocity;
  private float mTaskLaunchProgress;
  private TaskView mOpeningTaskView;
  private Runnable mPendingTaskLaunch;
  private int mLastPage = -1;

  private int mGridReveal = -1;
  private int mLastPrimaryScroll;
  private long mLastScrollTimeNs;
  private boolean mHasScrollSample;
  private float mVelocityTilt;
  private boolean mTiltDecayScheduled;
  private float mPullClearProgress;
  private int mAppliedBlurRadius = -1;
  private final Runnable mTiltDecayRunnable =
      new Runnable() {
        @Override
        public void run() {
          mTiltDecayScheduled = false;
          if (!mActive || mExiting || mResolvedSpec == null || !mResolvedSpec.velocityTilt) {
            mVelocityTilt = 0f;
            return;
          }
          mVelocityTilt *= 0.80f;
          if (Math.abs(mVelocityTilt) < 0.08f) {
            mVelocityTilt = 0f;
          }
          requestUpdate();
          if (mVelocityTilt != 0f) {
            mTiltDecayScheduled = true;
            mRecentsView.postOnAnimation(this);
          }
        }
      };

  public Alch3myRecentsLayoutEngine(RecentsView<?, ?> recentsView) {
    mRecentsView = recentsView;
    mContext = recentsView.getContext();
    mDensity = mContext.getResources().getDisplayMetrics().density;
    mDensityDpi = mContext.getResources().getDisplayMetrics().densityDpi;
    mReflectionRenderer = new Alch3myTaskReflectionRenderer(mDensity);
    mGrid = new RecentsGrid(mContext, mDensity, this::requestUpdate);
    mPreferences = Alch3myRecentsPrefs.getPreferences(mContext);
    Alch3myRecentsPrefs.ensureRuntimeDefaults(mContext);
    Alch3myRecentsPrefs.ensureSyncObserver(mContext);
  }

  public void preparePresentation() {
    if (mActive) {
      return;
    }
    if (mPrepared) {
      update();
      return;
    }
    mPrepared = true;
    mExiting = false;
    mGridReveal = 0;
    TaskView runningTaskView = mRecentsView.getRunningTaskView();
    mOpenedFromApp = isApp(runningTaskView);
    if (mStyleDirty || mResolvedSpec == null) {
      applyVisualStyle();
    } else {
      applyMissingTaskStyles();
    }
    applyBackdrop();
    mRecentsView.setAlch3myRecentsBlurOverride(true);
    applyWindowBlur();
    startEnterAnimation(runningTaskView);
    update();
  }

  private boolean isApp(TaskView taskView) {
    return taskView != null && taskView != mRecentsView.getHomeTaskView();
  }

  public void setActive(boolean active) {
    if (mActive == active) {
      if (active) {
        mPrepared = false;
        if (mExiting) {
          mExiting = false;
          if (!mPreferencesRegistered) {
            mPreferences.registerOnSharedPreferenceChangeListener(this);
            mPreferencesRegistered = true;
          }
          applyWindowBlur();
          startEnterAnimation(null);
        }
        if (mStyleDirty || mResolvedSpec == null) {
          applyVisualStyle();
        } else {
          applyMissingTaskStyles();
        }
        update();
      } else if (mPrepared) {
        mPrepared = false;
        cancelEnterAnimation();
        forgetWindow();
        resetMotion();
        resetTaskViews();
        mRecentsView.setBackground(null);
        clearWindowBlur();
        mRecentsView.setAlch3myRecentsBlurOverride(false);
        mRecentsView.invalidate();
      }
      return;
    }
    boolean wasPrepared = mPrepared;
    mActive = active;
    mPrepared = false;
    if (active) {
      mExiting = false;
      mFocusAdjusted = false;
      mLastPage = mRecentsView.getCurrentPage();
      if (!wasPrepared) {
        mOpenedFromApp = isApp(mRecentsView.getRunningTaskView());
        mGridReveal = 0;
      }
      resetMotion();
      if (!mPreferencesRegistered) {
        mPreferences.registerOnSharedPreferenceChangeListener(this);
        mPreferencesRegistered = true;
      }
      if (!wasPrepared || mStyleDirty || mResolvedSpec == null) {
        applyVisualStyle();
      } else {
        useCarousel();
        applyMissingTaskStyles();
      }
      if (!wasPrepared || mBackdropDrawable == null) {
        applyBackdrop();
      }
      mRecentsView.setAlch3myRecentsBlurOverride(true);
      applyWindowBlur();
      if (!wasPrepared) {
        startEnterAnimation(mRecentsView.getRunningTaskView());
      }
      update();
    } else {
      mGridFirst = mGridLast = -1;
      cancelEnterAnimation();
      forgetWindow();
      cancelTaskLaunch(false);
      resetMotion();
      if (mPreferencesRegistered) {
        mPreferences.unregisterOnSharedPreferenceChangeListener(this);
        mPreferencesRegistered = false;
      }
      resetTaskViews();
      mStyleDirty = true;
      mRecentsView.setBackground(null);
      clearWindowBlur();
      mRecentsView.setAlch3myRecentsBlurOverride(false);
      mRecentsView.invalidate();
    }
  }

  public void prepareExit() {
    if (!(mActive || mPrepared) || mExiting) {
      return;
    }
    resetVelocityTilt();
    setPullDownClearProgress(0f);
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

  public boolean isSwipeInverted() {
    if (mResolvedSpec != null) {
      return mResolvedSpec.invertSwipe;
    }
    return Alch3myRecentsPrefs.getBoolean(mContext, Alch3myRecentsPrefs.KEY_INVERT_SWIPE, true);
  }

  public boolean isPullDownClearAllEnabled() {
    return mActive
        && !mExiting
        && !mIsGridLayout
        && !mIsVerticalLayout
        && !mRecentsView.showAsGrid()
        && mResolvedSpec != null
        && mResolvedSpec.pullDownClearAll;
  }

  public void setPullDownClearProgress(float progress) {
    float clamped = clamp(progress, 0f, 1f);
    if (Math.abs(mPullClearProgress - clamped) < 0.004f
        && !(clamped == 0f && mPullClearProgress != 0f)
        && !(clamped == 1f && mPullClearProgress != 1f)) {
      return;
    }
    mPullClearProgress = clamped;
    if (mBackdropDrawable != null) {
      mBackdropDrawable.setPullClearProgress(clamped);
    }
  }

  private void resetMotion() {
    resetVelocityTilt();
    cancelSettleSpring();
    setPullDownClearProgress(0f);
    if (mClearedAnimator != null) {
      mClearedAnimator.cancel();
      mClearedAnimator = null;
    }
    mClearedProgress = 0f;
  }

  public void setCardsCleared(boolean cleared) {
    if (mClearedAnimator != null) mClearedAnimator.cancel();
    mClearedAnimator = ValueAnimator.ofFloat(mClearedProgress, cleared ? 1f : 0f);
    mClearedAnimator.setDuration(260);
    mClearedAnimator.setInterpolator(Interpolators.FAST_OUT_SLOW_IN);
    mClearedAnimator.addUpdateListener(
        animation -> {
          mClearedProgress = (float) animation.getAnimatedValue();
          requestUpdate();
        });
    mClearedAnimator.start();
  }

  private void resetVelocityTilt() {
    mVelocityTilt = 0f;
    mHasScrollSample = false;
    if (mTiltDecayScheduled) {
      mRecentsView.removeCallbacks(mTiltDecayRunnable);
      mTiltDecayScheduled = false;
    }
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
        || !mResolvedSpec.zoomOpen) {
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
          requestUpdate();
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
    mStyleDirty = true;
    if (!mActive) return;
    applyVisualStyle();
    applyBackdrop();
    applyWindowBlur();
    update();
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
    if (Alch3myRecentsPrefs.isRecentsKey(key)) requestRestyle();
  }

  public void requestRestyle() {
    mStyleDirty = true;
    if (!mActive || mRestyleRequested) return;
    mRestyleRequested = true;
    mRecentsView.postOnAnimation(
        () -> {
          mRestyleRequested = false;
          if (!mActive || mExiting) return;
          cancelEnterAnimation();
          cancelSettleSpring();
          refreshStyle();
        });
  }

  public void requestUpdate() {
    if (!mActive && !mPrepared) return;
    mUpdateRequested = true;
    mRecentsView.invalidate();
  }

  public void flushUpdate() {
    if (mUpdateRequested) {
      update();
    } else if (mWindowMoved && mWindowCard != null && mWindowHold >= 1f) {
      placeAroundWindow();
    }
    mWindowMoved = false;
  }

  public void update() {
    mUpdateRequested = false;
    if (!mActive && !mPrepared) {
      return;
    }
    int viewWidth = mRecentsView.getWidth();
    int viewHeight = mRecentsView.getHeight();
    if (mBackdropDrawable != null) {
      mBackdropDrawable.setBounds(0, 0, viewWidth, viewHeight);
      mBackdropDrawable.setProgress(mEnterProgress);
    }
    if (mResolvedSpec == null || mStyleDirty) {
      applyVisualStyle();
    }
    applyMissingTaskStyles();
    adoptNewWindowCard();
    if (mActive) {
      adjustInitialFocusIfNeeded();
    }
    if (viewWidth <= 0 || viewHeight <= 0) {
      return;
    }
    if (mIsGridLayout) {
      updateGrid(viewWidth, viewHeight);
      return;
    }
    if (mRecentsView.showAsGrid()) {
      resetVelocityTilt();
      for (TaskView taskView : mRecentsView.getTaskViews()) {
        if (taskView.isAlch3myReflectionEnabled()) {
          taskView.setAlch3myReflectionEnabled(false);
        }
      }
      resetTaskTransforms();
      return;
    }

    RecentsPagedOrientationHandler orientationHandler = mRecentsView.getPagedOrientationHandler();
    int primaryScroll = orientationHandler.getPrimaryScroll(mRecentsView);
    boolean primaryHorizontal = Math.abs(orientationHandler.getDegreesRotated()) % 180f == 0f;
    float depth = mResolvedSpec.depth;
    boolean vertical = mIsVerticalLayout;
    boolean isRtl = mRecentsView.isRtl();
    boolean newestRight = mResolvedSpec.newestRight;

    sampleScroll(primaryScroll, viewWidth, isRtl, newestRight && !vertical);
    float scroll = updateSettleSpring(primaryScroll);

    measureCard(viewWidth, viewHeight);
    float cardWidth = mCardWidth;
    float cardHeight = mCardHeight;
    float cameraDist = RecentsLayoutTransform.cameraDistance(cardWidth, cardHeight, mDensityDpi);
    int currentPage = mRecentsView.getCurrentPage();
    if (mActive
        && mResolvedSpec.haptics
        && mLastPage >= 0
        && currentPage != mLastPage
        && !LauncherPrefs.RECENTS_SCROLL_VIBRATE.get(mContext)) {
      mRecentsView.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE);
    }
    mLastPage = currentPage;

    boolean reflectionOn = reflectionEnabled();
    int childCount = mRecentsView.getChildCount();
    for (int index = 0; index < childCount; index++) {
      View child = mRecentsView.getChildAt(index);
      if (!(child instanceof TaskView)) continue;
      TaskView taskView = (TaskView) child;
      int pageScroll = mRecentsView.getScrollForPage(index);
      float w = taskView.getWidth() > 0 ? taskView.getWidth() : viewWidth;
      float h = taskView.getHeight() > 0 ? taskView.getHeight() : viewHeight;
      float unit = getPageUnit(index, vertical ? h : w);
      float shift = primaryHorizontal ? taskView.getAlch3myReflow() : 0f;
      float offset = (pageScroll + shift - scroll) / unit;
      if (isRtl) {
        offset = -offset;
      }
      if (newestRight && !vertical) {
        offset = -offset;
      }
      boolean shown = taskView == mOpeningTaskView || taskView == mWindowCard;
      taskView.setAlch3myReflectionEnabled(
          reflectionOn && Math.abs(offset) < MAX_REFLECTION_OFFSET);
      if (Math.abs(offset) > RecentsLayoutTransform.MAX_VISIBLE_OFFSET && !shown) {
        taskView.hideAlch3myCard();
        continue;
      }
      int distance = Math.round(Math.abs(offset));
      float compensationX = getCompensationX(taskView);
      float compensationY = getCompensationY(taskView);
      updateAppColor(taskView);
      RecentsLayoutTransform.calculate(
          mLayoutTransform, mResolvedSpec.layout, offset, cardWidth, cardHeight, depth);
      if (mLayoutTransform.alpha <= 0f && !shown) {
        taskView.hideAlch3myCard();
        continue;
      }
      if (mVelocityTilt != 0f) {
        if (vertical) {
          mLayoutTransform.rx -= mVelocityTilt * 0.85f;
        } else {
          mLayoutTransform.ry += mVelocityTilt;
        }
      }
      applyTransform(
          taskView,
          cardWidth,
          cardHeight,
          cameraDist,
          offset,
          distance,
          compensationX,
          compensationY,
          vertical && primaryHorizontal ? 1f : 0f,
          primaryHorizontal);
    }
  }

  private void measureCard(int viewWidth, int viewHeight) {
    float cardScale = clamp(mResolvedSpec.cardScale, 0.75f, 1.2f);
    float viewportRatio = clamp(viewWidth / Math.max(1f, viewHeight), 0.3f, 2.5f);
    float cardWidth = viewWidth * mCardWidthFraction * cardScale;
    float thumbHeight = cardWidth / viewportRatio;
    float maxCardHeight = viewHeight * (mIsVerticalLayout ? 0.60f : 0.66f);
    float chrome = dpToPx(47);
    if (thumbHeight + chrome > maxCardHeight) {
      thumbHeight = Math.max(1f, maxCardHeight - chrome);
      cardWidth = thumbHeight * viewportRatio;
    }
    mCardWidth = cardWidth;
    mCardHeight = thumbHeight + chrome;
  }

  public boolean aimAtCard(TaskView taskView, RemoteTargetHandle[] windows) {
    RectF bounds = new RectF();
    if (!getPreviewBounds(taskView, bounds)) return false;
    if (windows.length > 1) {
      for (RemoteTargetHandle window : windows) {
        window.getTaskViewSimulator().setAlch3mySplitCard(bounds);
      }
      return true;
    }
    windows[0]
        .getTaskViewSimulator()
        .setAlch3myPreview(
            bounds,
            taskView.getWidth() - 2 * chromeToPx(TaskView.ALCH3MY_FRAME_DP),
            taskView.getHeight()
                - 2 * chromeToPx(TaskView.ALCH3MY_FRAME_DP)
                - chromeToPx(TaskView.ALCH3MY_HEADER_DP),
            dpToPx(getThumbnailRadius()));
    return true;
  }

  public boolean followWindow(TaskView taskView) {
    if (mExiting || mResolvedSpec == null || mRecentsView.showAsGrid()) return false;
    setWindowCard(taskView);
    if (mResolvedSpec.taskAnimations
        && !Alch3myRecentsPrefs.ENTER_ANIM_NONE.equals(mResolvedSpec.enterAnim)) {
      mWindowFrame = 0f;
      mWindowFrameAnimator = ValueAnimator.ofFloat(0f, 1f);
      mWindowFrameAnimator.setDuration(WINDOW_FRAME_DURATION);
      mWindowFrameAnimator.setInterpolator(Interpolators.LINEAR);
      mWindowFrameAnimator.addUpdateListener(
          animation -> {
            mWindowFrame = (float) animation.getAnimatedValue();
            onWindowMoved();
          });
      mWindowFrameAnimator.start();
    }
    requestUpdate();
    return true;
  }

  private void setWindowCard(TaskView taskView) {
    forgetWindow();
    mWindowCard = taskView;
    mWindowHold = 1f;
    if (mIsGridLayout) {
      mWindowCardRest.setPlain();
    } else {
      RecentsLayoutTransform.calculate(
          mWindowCardRest, mResolvedSpec.layout, 0f, mCardWidth, mCardHeight, mResolvedSpec.depth);
    }
    if (mEnterAnimator != null) mEnterAnchor = taskView;
    if (reflectionEnabled()) {
      mReflectionCard = taskView;
      mReflectionStrength = 0f;
    }
  }

  private void adoptNewWindowCard() {
    if (!mRecentsView.isAlch3myCardAroundWindow()) return;
    TaskView running = mRecentsView.getRunningTaskView();
    if (running != null && running != mWindowCard) setWindowCard(running);
  }

  public void onWindowMoved() {
    mWindowMoved = true;
    mRecentsView.invalidate();
  }

  public void releaseWindow() {
    if (mWindowCard == null) return;
    endWindowFrame();
    mWindowHoldAnimator = ValueAnimator.ofFloat(1f, 0f);
    mWindowHoldAnimator.setDuration(WINDOW_RELEASE_DURATION);
    mWindowHoldAnimator.setInterpolator(Interpolators.FAST_OUT_SLOW_IN);
    mWindowHoldAnimator.addUpdateListener(
        animation -> {
          mWindowHold = (float) animation.getAnimatedValue();
          if (mWindowHold <= 0f) endWindowHold();
          requestUpdate();
        });
    mWindowHoldAnimator.start();
    if (mReflectionCard != null) {
      mReflectionAnimator = ValueAnimator.ofFloat(0f, 1f);
      mReflectionAnimator.setDuration(WINDOW_RELEASE_DURATION);
      mReflectionAnimator.setInterpolator(Interpolators.LINEAR);
      mReflectionAnimator.addUpdateListener(
          animation -> {
            mReflectionStrength = (float) animation.getAnimatedValue();
            if (mReflectionStrength >= 1f) endReflectionFade();
            mRecentsView.invalidate();
          });
      mReflectionAnimator.start();
    }
  }

  private void forgetWindow() {
    endWindowFrame();
    endWindowHold();
    endReflectionFade();
  }

  private void endWindowFrame() {
    stop(mWindowFrameAnimator);
    mWindowFrameAnimator = null;
    mWindowFrame = 1f;
  }

  private void endWindowHold() {
    stop(mWindowHoldAnimator);
    mWindowHoldAnimator = null;
    mWindowHold = 0f;
    mWindowCard = null;
  }

  private void endReflectionFade() {
    stop(mReflectionAnimator);
    mReflectionAnimator = null;
    mReflectionCard = null;
  }

  private static void stop(ValueAnimator animator) {
    if (animator == null) return;
    animator.removeAllUpdateListeners();
    animator.cancel();
  }

  private boolean measureAroundWindow() {
    if (!mRecentsView.getAlch3myWindowBounds(mWindowBounds)) return false;
    float viewWidth = mWindowCard.getWidth();
    float viewHeight = mWindowCard.getHeight();
    float frame = chromeToPx(TaskView.ALCH3MY_FRAME_DP);
    float header = chromeToPx(TaskView.ALCH3MY_HEADER_DP);
    float width = viewWidth - 2f * frame;
    float height = viewHeight - 2f * frame - header;
    if (width <= 0f || height <= 0f || mWindowBounds.isEmpty()) return false;
    mWindowCardScaleX = mWindowBounds.width() / width;
    mWindowCardScaleY = mWindowBounds.height() / height;
    mWindowCardX = mWindowBounds.left + (viewWidth * 0.5f - frame) * mWindowCardScaleX;
    mWindowCardY = mWindowBounds.top + (viewHeight * 0.5f - frame - header) * mWindowCardScaleY;
    return true;
  }

  private float getWindowCardZ() {
    double away = Math.hypot(mWindowCardX - mWindowCardHomeX, mWindowCardY - mWindowCardHomeY);
    float near = Math.max(1f, mRecentsView.getWidth() * 0.25f);
    return mWindowCardRest.z + 1.5f * clamp((float) away / near, 0f, 1f);
  }

  private boolean placeAroundWindow() {
    if (!measureAroundWindow()) return false;
    TaskView taskView = mWindowCard;
    float alpha = mWindowFrame * (mExiting ? mEnterProgress / mExitFrom : 1f);
    RecallCardOverlayDrawable overlay = mTaskOverlays.get(taskView);
    if (overlay != null) {
      overlay.update(mWindowCardRest.depthShade, 0f, 0f, 0f, alpha);
    }
    taskView.setAlch3myTransform(
        getCompensationX(taskView) + mWindowCardX - mRecentsView.getWidth() * 0.5f,
        getCompensationY(taskView) + mWindowCardY - mRecentsView.getHeight() * 0.5f,
        mWindowCardScaleX,
        mWindowCardScaleY,
        0f,
        0f,
        0f,
        alpha,
        getWindowCardZ() * dpToPx(6),
        RecentsLayoutTransform.cameraDistance(
            taskView.getWidth() * mWindowCardScaleX,
            taskView.getHeight() * mWindowCardScaleY,
            mDensityDpi),
        0.5f,
        0.5f,
        getShadow(mWindowCardRest.elevation),
        0f,
        true);
    mRecentsView.setAlch3myWindowCorners(alpha);
    return true;
  }

  private float getShadow(float elevation) {
    return dpToPx(26) * elevation * mResolvedSpec.shadowDepth * mResolvedSpec.cardElevation / 8f;
  }

  private boolean getPreviewBounds(TaskView taskView, RectF out) {
    int viewWidth = mRecentsView.getWidth();
    int viewHeight = mRecentsView.getHeight();
    if (mResolvedSpec == null
        || viewWidth <= 0
        || viewHeight <= 0
        || taskView.getWidth() <= 0
        || taskView.getHeight() <= 0
        || mRecentsView.showAsGrid()) {
      return false;
    }
    float middleX = viewWidth * 0.5f;
    float middleY = viewHeight * 0.5f;
    if (mIsGridLayout) {
      mCardWidth = mGrid.getCardWidth();
      mCardHeight = mGrid.getCardHeight();
      int order = getOrder(taskView);
      if (mCardWidth <= 0f || order < 0) return false;
      middleX = mGrid.centerX(order);
      middleY = mGrid.centerY(order);
    } else {
      measureCard(viewWidth, viewHeight);
    }
    mWindowCardHomeX = middleX;
    mWindowCardHomeY = middleY;
    float left = middleX - mCardWidth * 0.5f;
    float top = middleY - mCardHeight * 0.5f;
    out.set(left, top, left + mCardWidth, top + mCardHeight);
    if (taskView.containsMultipleTasks()) return true;
    float frame = chromeToPx(TaskView.ALCH3MY_FRAME_DP);
    float header = chromeToPx(TaskView.ALCH3MY_HEADER_DP);
    float scaleX = mCardWidth / taskView.getWidth();
    float scaleY = mCardHeight / taskView.getHeight();
    out.inset(frame * scaleX, frame * scaleY);
    out.top += header * scaleY;
    return true;
  }

  private float getCompensationX(TaskView taskView) {
    return mRecentsView.getWidth() * 0.5f
        - (taskView.getLeft() - mRecentsView.getScrollX() + taskView.getWidth() * 0.5f);
  }

  private float getCompensationY(TaskView taskView) {
    return mRecentsView.getHeight() * 0.5f
        - (taskView.getTop() - mRecentsView.getScrollY() + taskView.getHeight() * 0.5f);
  }

  private void updateAppColor(TaskView taskView) {
    if (mResolvedSpec.showAppPreviews && !mResolvedSpec.appAccentGlow) return;
    RecallCardOverlayDrawable overlay = mTaskOverlays.get(taskView);
    Task task = taskView.getFirstTask();
    if (overlay != null && task != null) {
      overlay.setFallback(
          mResolvedSpec.showAppPreviews ? null : task.icon,
          task.colorBackground == 0 ? mResolvedSpec.accentColor : task.colorBackground);
    }
  }

  private void updateGrid(int viewWidth, int viewHeight) {
    resetVelocityTilt();
    int cards = 0;
    float cardRatio = 0f;
    int childCount = mRecentsView.getChildCount();
    for (int i = 0; i < childCount; i++) {
      View child = mRecentsView.getChildAt(i);
      if (!(child instanceof TaskView)) continue;
      if (cards++ == 0 && child.getWidth() > 0) {
        cardRatio = child.getHeight() / (float) child.getWidth();
      }
    }
    if (cardRatio <= 0f) cardRatio = viewHeight / (float) viewWidth;
    WindowInsets windowInsets = mRecentsView.getRootWindowInsets();
    Insets insets =
        windowInsets == null
            ? Insets.NONE
            : windowInsets.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
    float top = insets.top + dpToPx(GRID_TOP_DP);
    if (mInfoView != null
        && mInfoView.getVisibility() == View.VISIBLE
        && Alch3myRecentsPrefs.PLACEMENT_TOP.equals(mResolvedSpec.infoPlacement)) {
      top += mInfoView.getHeight() + dpToPx(10);
    }
    mGrid.measure(
        viewWidth, viewHeight, top, insets.bottom + dpToPx(GRID_BOTTOM_DP), cardRatio, cards);
    if (mGridReveal >= 0 && cards > 0) {
      mGrid.reveal(mGridReveal, viewHeight);
      mGridReveal = -1;
    }
    if (mGrid.tick()) requestUpdate();

    boolean primaryHorizontal =
        Math.abs(mRecentsView.getPagedOrientationHandler().getDegreesRotated()) % 180f == 0f;
    float cardWidth = mGrid.getCardWidth();
    float cardHeight = mGrid.getCardHeight();
    float cameraDist = RecentsLayoutTransform.cameraDistance(cardWidth, cardHeight, mDensityDpi);
    int order = 0;
    int first = -1;
    int last = -1;
    for (int i = 0; i < childCount; i++) {
      View child = mRecentsView.getChildAt(i);
      if (!(child instanceof TaskView)) continue;
      TaskView taskView = (TaskView) child;
      int index = order++;
      taskView.setAlch3myReflectionEnabled(false);
      float slot = index;
      float reflow = primaryHorizontal ? taskView.getAlch3myReflow() : 0f;
      if (reflow != 0f) {
        float unit = getPageUnit(i, viewWidth);
        slot += (mRecentsView.isRtl() ? -reflow : reflow) / unit;
      }
      float y = mGrid.centerY(slot);
      if (!mGrid.isShown(y, viewHeight)
          && taskView != mOpeningTaskView
          && taskView != mWindowCard) {
        taskView.hideAlch3myCard();
        continue;
      }
      if (first < 0) first = index;
      last = index;
      updateAppColor(taskView);
      float x = mGrid.centerX(slot);
      mLayoutTransform.setPlain();
      mLayoutTransform.tx = x - viewWidth * 0.5f;
      mLayoutTransform.ty = y - viewHeight * 0.5f;
      applyTransform(
          taskView,
          cardWidth,
          cardHeight,
          cameraDist,
          0f,
          Math.min(MAX_ENTER_TURNS, index - first),
          getCompensationX(taskView),
          getCompensationY(taskView),
          primaryHorizontal ? (x < viewWidth * 0.5f ? -1f : 1f) : 0f,
          primaryHorizontal);
    }
    if (first != mGridFirst || last != mGridLast) {
      mGridFirst = first;
      mGridLast = last;
      mRecentsView.loadVisibleTaskData();
    }
  }

  public boolean isGrid() {
    return mActive && mIsGridLayout && !mRecentsView.showAsGrid();
  }

  public boolean isSwipeVertical() {
    return mActive
        && (mIsVerticalLayout || mIsGridLayout)
        && !mRecentsView.showAsGrid()
        && Math.abs(mRecentsView.getPagedOrientationHandler().getDegreesRotated()) % 180f == 0f;
  }

  public boolean onGridTouch(MotionEvent event) {
    return mGrid.onTouch(event);
  }

  public boolean isGridDragging() {
    return isGrid() && mGrid.isDragging();
  }

  public boolean isGridCardNear(TaskView taskView, int rows) {
    if (mGridFirst < 0) return getOrder(taskView) < 3 * mGrid.getColumns();
    int order = getOrder(taskView);
    int extra = rows * mGrid.getColumns();
    return order >= mGridFirst - extra && order <= mGridLast + extra;
  }

  public void setInfoView(View infoView) {
    mInfoView = infoView;
  }

  private void sampleScroll(int primaryScroll, int viewWidth, boolean rtl, boolean mirrored) {
    long nowNs = System.nanoTime();
    float dtSec = mHasScrollSample ? (nowNs - mLastScrollTimeNs) * 1e-9f : 0f;
    int scrollDelta = mHasScrollSample ? primaryScroll - mLastPrimaryScroll : 0;
    if (mHasScrollSample && scrollDelta == 0) {
      if (dtSec > SCROLL_VELOCITY_MAX_AGE_SEC) mScrollVelocity = 0f;
      return;
    }
    if (mHasScrollSample && dtSec <= 0.001f) return;
    mLastPrimaryScroll = primaryScroll;
    mLastScrollTimeNs = nowNs;
    if (!mHasScrollSample) {
      mHasScrollSample = true;
      return;
    }
    if (dtSec >= 0.25f) {
      mScrollVelocity = 0f;
      return;
    }
    mScrollVelocity = scrollDelta / dtSec;
    if (!mActive || !mResolvedSpec.velocityTilt || mExiting || mOpeningTaskView != null) {
      return;
    }
    float screensPerSec = mScrollVelocity / Math.max(1f, viewWidth);
    float targetTilt = clamp(screensPerSec * 2.6f, -MAX_VELOCITY_TILT_DEG, MAX_VELOCITY_TILT_DEG);
    if (rtl) targetTilt = -targetTilt;
    if (mirrored) targetTilt = -targetTilt;
    mVelocityTilt = lerp(mVelocityTilt, targetTilt, 0.35f);
    if (!mTiltDecayScheduled) {
      mTiltDecayScheduled = true;
      mRecentsView.postOnAnimation(mTiltDecayRunnable);
    }
  }

  private float updateSettleSpring(int primaryScroll) {
    if (!mActive || mExiting || mOpeningTaskView != null || mResolvedSpec.bounce <= 0f) {
      if (mSettling || mReleasing) cancelSettleSpring();
      return primaryScroll;
    }
    OverScroller scroller = mRecentsView.getScroller();
    boolean scrolling = !scroller.isFinished();
    boolean touching = mRecentsView.isHandlingTouch();
    if (mSettling) {
      boolean interrupted =
          touching
              || (scrolling && Math.abs(scroller.getFinalX() - mSettleTarget) > 1f)
              || (!scrolling && Math.abs(primaryScroll - mSettleTarget) > 1f);
      if (!interrupted) {
        if (mSettleSpring == null && !scrolling) mSettling = false;
        return mSettleScroll;
      }
      float bias = mSettleScroll - primaryScroll;
      cancelSettleSpring();
      mReleasing = true;
      mReleaseBias = bias;
      startSpring(bias, 0f, 0f, SpringForce.DAMPING_RATIO_NO_BOUNCY, 1500f);
      return primaryScroll + mReleaseBias;
    }
    float base = primaryScroll + (mReleasing ? mReleaseBias : 0f);
    if (touching || !scrolling) return base;
    float target = scroller.getFinalX();
    float remaining = Math.abs(target - primaryScroll);
    float unit = getPageUnit(mRecentsView.getNextPage(), mRecentsView.getWidth());
    if (remaining < 1f || remaining > SETTLE_SPRING_RANGE * unit) return base;
    cancelSettleSpring();
    mSettling = true;
    mSettleTarget = target;
    mSettleScroll = base;
    float maxVelocity = unit * 12f;
    startSpring(
        base,
        target,
        clamp(mScrollVelocity, -maxVelocity, maxVelocity),
        1f - 0.58f * clamp(mResolvedSpec.bounce, 0f, 1f),
        360f * clamp(mResolvedSpec.animSpeed, 0.4f, 2.5f));
    return base;
  }

  private void startSpring(
      float from, float to, float velocity, float dampingRatio, float stiffness) {
    SpringAnimation spring =
        new SpringAnimation(new FloatValueHolder(from))
            .setSpring(
                new SpringForce(to).setDampingRatio(dampingRatio).setStiffness(stiffness));
    spring.setStartVelocity(velocity);
    spring.setMinimumVisibleChange(0.5f);
    spring.addUpdateListener(
        (animation, value, currentVelocity) -> {
          if (mReleasing) {
            mReleaseBias = value;
          } else {
            mSettleScroll = value;
          }
          requestUpdate();
        });
    spring.addEndListener(
        (animation, canceled, value, currentVelocity) -> {
          if (canceled || mSettleSpring != animation) return;
          mSettleSpring = null;
          mReleasing = false;
          mReleaseBias = 0f;
          mSettleScroll = mSettleTarget;
          requestUpdate();
        });
    mSettleSpring = spring;
    spring.start();
  }

  private void cancelSettleSpring() {
    SpringAnimation spring = mSettleSpring;
    mSettleSpring = null;
    mSettling = false;
    mReleasing = false;
    mReleaseBias = 0f;
    if (spring != null) spring.cancel();
  }

  public void drawReflections(Canvas canvas) {
    if ((mActive || mPrepared)
        && mEnterProgress > 0.01f
        && mResolvedSpec != null
        && reflectionEnabled()) {
      mReflectionRenderer.draw(
          canvas, mRecentsView, getThumbnailRadius(), mReflectionCard, mReflectionStrength);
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
    mResolvedSpec = RecentsThemePresets.resolveForRecents(mContext);
    mStyleDirty = false;
    boolean wasGrid = mIsGridLayout;
    mIsVerticalLayout = isVerticalLayout(mResolvedSpec.layout);
    mIsGridLayout = Alch3myRecentsPrefs.LAYOUT_GRID.equals(mResolvedSpec.layout);
    mCardWidthFraction = getWidthFraction(mResolvedSpec.layout);
    if (mActive || !mRecentsView.isGestureActive()) {
      useCarousel();
    }
    if (mIsGridLayout != wasGrid) onGridChanged();
    mTaskOverlays.clear();
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      styleTaskView(taskView);
    }
  }

  private void useCarousel() {
    mRecentsView.setOverviewGridEnabled(false);
    RecentsView.RECENTS_GRID_PROGRESS.setValue(mRecentsView, 0f);
  }

  private void onGridChanged() {
    TaskView page = null;
    if (mIsGridLayout) {
      TaskView current = mRecentsView.getCurrentPageTaskView();
      mGridReveal = current == null || !mActive ? 0 : getOrder(current);
    } else if (mActive && mGridFirst > 0) {
      page = getTaskViewAt(mGridFirst);
    }
    mGridFirst = mGridLast = -1;
    if (page == null) page = getTaskViewAt(0);
    if (page == null || !mActive) return;
    TaskView target = page;
    mRecentsView.post(
        () -> {
          int index = mRecentsView.indexOfChild(target);
          if (mActive && index >= 0 && index != mRecentsView.getNextPage()) {
            mRecentsView.setCurrentPage(index);
          }
        });
  }

  private int getOrder(TaskView taskView) {
    int order = 0;
    for (TaskView other : mRecentsView.getTaskViews()) {
      if (other == taskView) return order;
      order++;
    }
    return -1;
  }

  private TaskView getTaskViewAt(int order) {
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      if (order-- == 0) return taskView;
    }
    return null;
  }

  private void applyMissingTaskStyles() {
    int count = mRecentsView.getChildCount();
    for (int i = 0; i < count; i++) {
      View child = mRecentsView.getChildAt(i);
      if (child instanceof TaskView && !mTaskOverlays.containsKey(child)) {
        styleTaskView((TaskView) child);
      }
    }
  }

  private void styleTaskView(TaskView taskView) {
    taskView.setBackground(createCardDrawable(mResolvedSpec));
    taskView.setClipToOutline(true);
    taskView.setOutlineProvider(mOutlineProvider);
    taskView.invalidateOutline();

    Task task = taskView.getFirstTask();
    float borderPx =
        mResolvedSpec.borderWidth > 0
            ? dpToPx(mResolvedSpec.borderWidth)
            : (mResolvedSpec.borderGlow || mResolvedSpec.appAccentGlow)
                ? Math.max(1f, 1.5f * mDensity)
                : 0f;
    RecallCardOverlayDrawable overlay =
        new RecallCardOverlayDrawable(
            mResolvedSpec,
            borderPx,
            dpToPx(mResolvedSpec.cornerRadius),
            mDensity,
            !mResolvedSpec.showAppPreviews,
            task == null ? null : task.icon,
            task == null || task.colorBackground == 0
                ? mResolvedSpec.accentColor
                : task.colorBackground);
    mTaskOverlays.put(taskView, overlay);
    taskView.setForeground(overlay);

    StockChrome stock = mStockChrome.computeIfAbsent(taskView, v -> new StockChrome());
    int innerRadius = dpToPx(getThumbnailRadius());
    for (TaskContentView contentView : taskView.getTaskContentViews()) {
      contentView.setCornerRadius(innerRadius);
    }
    taskView.setAlch3myCornerRadius((float) innerRadius);
    for (View snapshotView : taskView.getSnapshotViews()) {
      stock.setVisible(snapshotView, mResolvedSpec.showAppPreviews);
    }

    taskView.setAlch3myHeader(
        mResolvedSpec.taskIcon, mResolvedSpec.taskTitle, getCardLabelColor());
    stock.setVisible(taskView.findViewById(R.id.header_close_button), false);
    stock.setVisible(taskView.findViewById(R.id.header_app_icon), mResolvedSpec.taskIcon);
    View headerTitle = taskView.findViewById(R.id.header_app_title);
    stock.setVisible(headerTitle, mResolvedSpec.taskTitle);
    if (headerTitle instanceof TextView) {
      stock.setTextColor((TextView) headerTitle, getCardLabelColor());
    }
    stock.clearBackground(taskView.findViewById(R.id.task_header_view));
  }

  private int getThumbnailRadius() {
    int radius = mResolvedSpec.taskCornerRadius;
    return radius == 0 ? 0 : Math.max(4, radius - 7);
  }

  private int getCardLabelColor() {
    return Alch3myRecentsPrefs.GLASS_FROST.equals(mResolvedSpec.glassTint)
            && mResolvedSpec.glassOpacity > 0.85f
        ? 0xff15181d
        : Color.WHITE;
  }

  private void applyBackdrop() {
    if (mResolvedSpec == null) {
      mResolvedSpec = RecentsThemePresets.resolveForRecents(mContext);
    }
    mBackdropDrawable =
        new BackdropDrawable(
            mResolvedSpec,
            mDensity,
            mContext.getString(R.string.alch3my_recents_pull_clear_hint),
            mContext.getString(R.string.alch3my_recents_pull_clear_release));
    mBackdropDrawable.setBounds(0, 0, mRecentsView.getWidth(), mRecentsView.getHeight());
    mBackdropDrawable.setPullClearProgress(mPullClearProgress);
    mRecentsView.setBackground(mBackdropDrawable);
  }

  private Drawable createCardDrawable(RecentsThemeSpec spec) {
    return new RecallGlassDrawable(
        RecentsGlassColors.color(spec, true),
        RecentsGlassColors.color(spec, false),
        dpToPx(spec.cornerRadius));
  }

  private void applyTransform(
      TaskView taskView,
      float w,
      float h,
      float cameraDist,
      float sheenPhase,
      int distance,
      float compensationX,
      float compensationY,
      float sideways,
      boolean reflows) {
    float viewWidth = Math.max(taskView.getWidth(), 1f);
    float viewHeight = Math.max(taskView.getHeight(), 1f);
    float fit = w / viewWidth;
    if (taskView == mWindowCard && mWindowHold >= 1f && placeAroundWindow()) {
      taskView.setAlch3myHeaderScale(fit);
      return;
    }
    float originX = mLayoutTransform.originX;
    float originY = mLayoutTransform.originY;
    float tx =
        mLayoutTransform.tx + RecentsLayoutTransform.pivotShift(originX, viewWidth, w);
    float ty =
        mLayoutTransform.ty + RecentsLayoutTransform.pivotShift(originY, viewHeight, h);
    float scaleX = mLayoutTransform.scale * fit;
    float scaleY = mLayoutTransform.scale * h / viewHeight;
    float rx = mLayoutTransform.rx;
    float ry = mLayoutTransform.ry;
    float rz = mLayoutTransform.rz;
    float alpha = mLayoutTransform.alpha;
    float z = mLayoutTransform.z;
    float depthShade = mLayoutTransform.depthShade;
    float elevation = mLayoutTransform.elevation;

    float progress =
        taskView == mEnterAnchor || taskView == mWindowCard ? 1f : mEnterProgress;
    if (progress < 1f && mResolvedSpec.stagger) {
      progress = clamp(progress * (1f + 0.09f * 5f) - 0.09f * clamp(distance, 0, 5), 0f, 1f);
    }
    float q = 1f - progress;
    String enterAnim = mResolvedSpec.enterAnim;
    if (q == 0f) {
    } else if (Alch3myRecentsPrefs.ENTER_ANIM_FADE.equals(enterAnim)) {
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

    float finalX = compensationX + tx;
    float finalY = compensationY + ty;
    float cardAlpha = clamp(alpha, 0f, 1f);

    if (taskView == mWindowCard) {
      float middleX = finalX + (originX - 0.5f) * viewWidth * (1f - scaleX);
      float middleY = finalY + (originY - 0.5f) * viewHeight * (1f - scaleY);
      float windowX = compensationX + mWindowCardX - mRecentsView.getWidth() * 0.5f;
      float windowY = compensationY + mWindowCardY - mRecentsView.getHeight() * 0.5f;
      if (Math.abs(sheenPhase) < 0.01f
          && Math.abs(middleX - windowX) < 1f
          && Math.abs(middleY - windowY) < 1f
          && Math.abs(scaleX - mWindowCardScaleX) * viewWidth < 2f
          && Math.abs(scaleY - mWindowCardScaleY) * viewHeight < 2f) {
        endWindowHold();
        if (!mFocusAdjusted) requestUpdate();
      } else if (Math.hypot(middleX - windowX, middleY - windowY)
          > mRecentsView.getWidth() * 0.5f) {
        cardAlpha *= Math.abs(2f * mWindowHold - 1f);
        if (mWindowHold > 0.5f) {
          scaleX = mWindowCardScaleX;
          scaleY = mWindowCardScaleY;
          finalX = windowX - (originX - 0.5f) * viewWidth * (1f - scaleX);
          finalY = windowY - (originY - 0.5f) * viewHeight * (1f - scaleY);
          rx = ry = rz = 0f;
          depthShade = mWindowCardRest.depthShade;
          elevation = mWindowCardRest.elevation;
          z = getWindowCardZ();
        }
      } else {
        middleX = lerp(middleX, windowX, mWindowHold);
        middleY = lerp(middleY, windowY, mWindowHold);
        scaleX = lerp(scaleX, mWindowCardScaleX, mWindowHold);
        scaleY = lerp(scaleY, mWindowCardScaleY, mWindowHold);
        finalX = middleX - (originX - 0.5f) * viewWidth * (1f - scaleX);
        finalY = middleY - (originY - 0.5f) * viewHeight * (1f - scaleY);
        rx = lerp(rx, 0f, mWindowHold);
        ry = lerp(ry, 0f, mWindowHold);
        rz = lerp(rz, 0f, mWindowHold);
        cardAlpha = lerp(cardAlpha, 1f, mWindowHold);
        depthShade = lerp(depthShade, mWindowCardRest.depthShade, mWindowHold);
        elevation = lerp(elevation, mWindowCardRest.elevation, mWindowHold);
        z = lerp(z, getWindowCardZ(), mWindowHold);
      }
    }

    if (mOpeningTaskView != null) {
      if (taskView == mOpeningTaskView) {
        float full = mRecentsView.getWidth() / Math.max(1f, w - dpToPx(7) * fit * 2f);
        float middleX = finalX + (originX - 0.5f) * viewWidth * (1f - scaleX);
        float middleY = finalY + (originY - 0.5f) * viewHeight * (1f - scaleY);
        middleX = lerp(middleX, compensationX, mTaskLaunchProgress);
        middleY =
            lerp(middleY, compensationY - dpToPx(33) * fit * full * 0.5f, mTaskLaunchProgress);
        scaleX = lerp(scaleX, fit * full, mTaskLaunchProgress);
        scaleY = lerp(scaleY, h / viewHeight * full, mTaskLaunchProgress);
        finalX = middleX - (originX - 0.5f) * viewWidth * (1f - scaleX);
        finalY = middleY - (originY - 0.5f) * viewHeight * (1f - scaleY);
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

    if (mClearedProgress > 0f && !taskView.isLocked()) {
      finalY += h * 0.45f * mClearedProgress;
      scaleX *= 1f - 0.12f * mClearedProgress;
      scaleY *= 1f - 0.12f * mClearedProgress;
      cardAlpha *= 1f - mClearedProgress;
    }

    RecallCardOverlayDrawable overlay = mTaskOverlays.get(taskView);
    if (overlay != null) {
      overlay.update(depthShade, rx, ry, sheenPhase, cardAlpha);
    }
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
        cameraDist,
        originX,
        originY,
        getShadow(elevation),
        sideways,
        reflows);
    taskView.setAlch3myHeaderScale(fit);
  }

  private void resetTaskTransforms() {
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      taskView.resetAlch3myTransform();
    }
  }

  private void resetTaskViews() {
    for (TaskView taskView : mRecentsView.getTaskViews()) {
      restoreStockCard(taskView);
    }
    mTaskOverlays.clear();
    mStockChrome.clear();
  }

  private void restoreStockCard(TaskView taskView) {
    taskView.resetAlch3myTransform();
    taskView.setAlch3myReflectionEnabled(false);
    if (mTaskOverlays.remove(taskView) == null) return;
    taskView.setAlch3myCornerRadius(null);
    taskView.resetAlch3myHeader();
    taskView.setForeground(null);
    taskView.setClipToOutline(false);
    taskView.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
    taskView.setBackground(null);
    StockChrome stock = mStockChrome.remove(taskView);
    if (stock != null) stock.restore();
  }

  public void releaseTaskView(TaskView taskView) {
    if (taskView == mOpeningTaskView) cancelTaskLaunch(false);
    if (taskView == mEnterAnchor) mEnterAnchor = null;
    if (taskView == mWindowCard || taskView == mReflectionCard) forgetWindow();
    restoreStockCard(taskView);
  }

  public void onTaskDismissed() {
    if (!mActive && !mPrepared) return;
    cancelSettleSpring();
    resetVelocityTilt();
    mLastPage = mRecentsView.getCurrentPage();
    update();
    mRecentsView.invalidate();
  }

  private void startEnterAnimation(TaskView anchor) {
    cancelEnterAnimation();
    mExiting = false;
    if (mResolvedSpec == null) {
      mResolvedSpec = RecentsThemePresets.resolveForRecents(mContext);
    }
    if (!mResolvedSpec.taskAnimations
        || Alch3myRecentsPrefs.ENTER_ANIM_NONE.equals(mResolvedSpec.enterAnim)) {
      mEnterProgress = 1f;
      return;
    }
    mEnterProgress = 0f;
    mEnterAnchor = anchor;
    long duration = (long) (520f / Math.max(mResolvedSpec.animSpeed, 0.4f));
    mEnterAnimator = ValueAnimator.ofFloat(0f, 1f);
    mEnterAnimator.setDuration(duration);
    mEnterAnimator.setInterpolator(Interpolators.FAST_OUT_SLOW_IN);
    mEnterAnimator.addUpdateListener(
        animation -> {
          mEnterProgress = (float) animation.getAnimatedValue();
          requestUpdate();
        });
    mEnterAnimator.start();
  }

  private void startExitAnimation() {
    float from = mEnterProgress;
    mExitFrom = Math.max(from, 0.01f);
    stop(mWindowFrameAnimator);
    mWindowFrameAnimator = null;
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
    mEnterAnimator = ValueAnimator.ofFloat(from, 0f);
    mEnterAnimator.setDuration(duration);
    mEnterAnimator.setInterpolator(Interpolators.FAST_OUT_LINEAR_IN);
    mEnterAnimator.addUpdateListener(
        animation -> {
          mEnterProgress = (float) animation.getAnimatedValue();
          requestUpdate();
        });
    mEnterAnimator.start();
  }

  private void cancelEnterAnimation() {
    if (mEnterAnimator != null) {
      mEnterAnimator.cancel();
      mEnterAnimator.removeAllUpdateListeners();
      mEnterAnimator = null;
    }
    mEnterAnchor = null;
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
    int radius = mResolvedSpec.blurRadius;
    if (mAppliedBlurRadius == radius) return;
    Window window = ((Activity) mContext).getWindow();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      try {
        if (radius > 0) {
          window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
          window.setBackgroundBlurRadius(radius);
        } else {
          window.setBackgroundBlurRadius(0);
          window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        }
        mAppliedBlurRadius = radius;
      } catch (RuntimeException e) {
        Log.w(TAG, "Window blur unavailable; using the themed scrim fallback", e);
      }
    }
  }

  private void clearWindowBlur() {
    if (!(mContext instanceof Activity)) return;
    if (mAppliedBlurRadius == 0) return;
    Window window = ((Activity) mContext).getWindow();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      try {
        window.setBackgroundBlurRadius(0);
        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        mAppliedBlurRadius = 0;
      } catch (RuntimeException e) {
        Log.w(TAG, "Could not clear window blur", e);
      }
    }
  }

  private boolean isVerticalLayout(String layout) {
    return RecentsReflectionPolicy.isVertical(layout);
  }

  private float getWidthFraction(String layout) {
    if (layout == null) return 0.60f;
    switch (layout) {
      case Alch3myRecentsPrefs.LAYOUT_SWIPE:
      case Alch3myRecentsPrefs.LAYOUT_BOOK:
      case Alch3myRecentsPrefs.LAYOUT_ZERO_G:
        return 0.68f;
      case Alch3myRecentsPrefs.LAYOUT_COVERFLOW:
        return 0.60f;
      case Alch3myRecentsPrefs.LAYOUT_CUBE:
      case Alch3myRecentsPrefs.LAYOUT_ROLODEX:
      case Alch3myRecentsPrefs.LAYOUT_HYPERWARP:
        return 0.74f;
      case Alch3myRecentsPrefs.LAYOUT_STACK:
        return 0.80f;
      case Alch3myRecentsPrefs.LAYOUT_DECK:
        return 0.70f;
      case Alch3myRecentsPrefs.LAYOUT_WHEEL:
      case Alch3myRecentsPrefs.LAYOUT_HOLO_DECK:
        return 0.58f;
      case Alch3myRecentsPrefs.LAYOUT_FAN:
      case Alch3myRecentsPrefs.LAYOUT_HELIX:
      case Alch3myRecentsPrefs.LAYOUT_ORBIT:
      case Alch3myRecentsPrefs.LAYOUT_CYBER_WAVE:
        return 0.56f;
      case Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE:
        return 0.78f;
      case Alch3myRecentsPrefs.LAYOUT_CASCADE:
        return 0.62f;
      case Alch3myRecentsPrefs.LAYOUT_PRISM:
        return 0.66f;
      case Alch3myRecentsPrefs.LAYOUT_VORTEX:
        return 0.54f;
      default:
        return 0.60f;
    }
  }

  private void adjustInitialFocusIfNeeded() {
    if (mFocusAdjusted
        || mWindowCard != null
        || mIsGridLayout
        || mRecentsView.showAsGrid()) {
      return;
    }
    if (!mResolvedSpec.focusPrevious || !mOpenedFromApp) {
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
      TaskView previous = second;
      mRecentsView.post(
          () -> {
            int page = mRecentsView.indexOfChild(previous);
            if (mActive && page >= 0 && !mRecentsView.isHandlingTouch()) {
              mRecentsView.snapToPage(page);
            }
          });
    }
  }

  private int chromeToPx(int value) {
    return (int) (value * mDensity);
  }

  private int dpToPx(int value) {
    return Math.round(value * mDensity);
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }

  private static float lerp(float from, float to, float fraction) {
    return from + (to - from) * fraction;
  }

  private static final class StockChrome {
    private final Map<View, Integer> mVisibility = new IdentityHashMap<>();
    private final Map<TextView, ColorStateList> mTextColors = new IdentityHashMap<>();
    private final Map<View, Drawable> mBackgrounds = new IdentityHashMap<>();

    void setVisible(View view, boolean visible) {
      if (view == null) return;
      mVisibility.putIfAbsent(view, view.getVisibility());
      view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    void setTextColor(TextView view, int color) {
      mTextColors.putIfAbsent(view, view.getTextColors());
      view.setTextColor(color);
    }

    void clearBackground(View view) {
      if (view == null || mBackgrounds.containsKey(view)) return;
      mBackgrounds.put(view, view.getBackground());
      view.setBackground(null);
    }

    void restore() {
      mVisibility.forEach(View::setVisibility);
      mTextColors.forEach(TextView::setTextColor);
      mBackgrounds.forEach(View::setBackground);
    }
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
    private final Paint mGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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
    private final float[] mHsvTemp = new float[3];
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
      mGlowPaint.setStyle(Paint.Style.STROKE);
      mGlowPaint.setStrokeWidth(Math.max(borderWidth, 0f) + 4f * density);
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

    private int mLastAlpha = -1;

    void update(float depthShade, float rotationX, float rotationY, float sheenPhase, float alpha) {
      float clampedDepth = clamp(depthShade, 0f, 1f);
      int alphaInt = Math.round(clamp(alpha, 0f, 1f) * 255f);
      if (alphaInt == 0 && mLastAlpha == 0) {
        return;
      }
      if (mLastAlpha == alphaInt
          && Math.abs(mDepthShade - clampedDepth) < 0.002f
          && Math.abs(mRotationX - rotationX) < 0.05f
          && Math.abs(mRotationY - rotationY) < 0.05f
          && Math.abs(mSheenPhase - sheenPhase) < 0.002f) {
        return;
      }
      mDepthShade = clampedDepth;
      mRotationX = rotationX;
      mRotationY = rotationY;
      mSheenPhase = sheenPhase;
      mLastAlpha = alphaInt;
      setAlpha(alphaInt);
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
        updateBorderShaders();
        updateFallbackShaders();
      }
      if (changed) {
        invalidateSelf();
      }
    }

    private int resolveAppGlowColor() {
      int base = mFallbackColor == 0 ? mSpec.accentColor : mFallbackColor;
      Color.colorToHSV(base, mHsvTemp);
      if (mHsvTemp[1] < 0.14f) {
        Color.colorToHSV(mSpec.accentColor, mHsvTemp);
      }
      mHsvTemp[1] = Math.max(mHsvTemp[1], 0.65f);
      mHsvTemp[2] = Math.max(mHsvTemp[2], 0.92f);
      return Color.HSVToColor(mHsvTemp);
    }

    private void updateBorderShaders() {
      Rect bounds = getBounds();
      if (bounds.isEmpty()) return;
      if (mSpec.appAccentGlow) {
        int glow = resolveAppGlowColor();
        int r = Color.red(glow);
        int g = Color.green(glow);
        int b = Color.blue(glow);
        int highlightR = Math.min(255, (r + 255) / 2);
        int highlightG = Math.min(255, (g + 255) / 2);
        int highlightB = Math.min(255, (b + 255) / 2);
        mGlowPaint.setColor(Color.argb(82, r, g, b));
        mBorderPaint.setShader(
            new LinearGradient(
                bounds.left,
                bounds.top,
                bounds.right,
                bounds.bottom,
                new int[] {
                  Color.argb(235, highlightR, highlightG, highlightB),
                  Color.argb(120, r, g, b),
                  Color.argb(210, r, g, b)
                },
                null,
                Shader.TileMode.CLAMP));
        return;
      }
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
      updateBorderShaders();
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

    private void fill(Canvas canvas, Rect bounds, Paint paint) {
      canvas.drawRoundRect(
          bounds.left,
          bounds.top,
          bounds.right,
          bounds.bottom,
          mCornerRadius,
          mCornerRadius,
          paint);
    }

    @Override
    public void draw(Canvas canvas) {
      Rect bounds = getBounds();
      float baseAlpha = clamp(mDepthShade * 0.50f * mSpec.shadowDepth, 0f, 0.64f);
      if (baseAlpha > 0f) {
        mDepthPaint.setColor(Color.argb(Math.round(baseAlpha * 255f), 3, 6, 14));
        fill(canvas, bounds, mDepthPaint);
      }

      float yTilt = clamp(Math.abs(mRotationY) / 70f, 0f, 1f) * 0.34f * mSpec.shadowDepth;
      if (yTilt > 0.01f) {
        mDirectionalPaint.setShader(
            mRotationY > 0f ? mHorizontalLeftShader : mHorizontalRightShader);
        mDirectionalPaint.setAlpha(Math.round(clamp(yTilt, 0f, 0.50f) * 255f));
        fill(canvas, bounds, mDirectionalPaint);
      }

      float xTilt = clamp(Math.abs(mRotationX) / 55f, 0f, 1f) * 0.28f * mSpec.shadowDepth;
      if (xTilt > 0.01f) {
        mDirectionalPaint.setShader(mRotationX > 0f ? mVerticalBottomShader : mVerticalTopShader);
        mDirectionalPaint.setAlpha(Math.round(clamp(xTilt, 0f, 0.45f) * 255f));
        fill(canvas, bounds, mDirectionalPaint);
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
        float corner = Math.max(1f, mCornerRadius);
        if (mSpec.appAccentGlow) {
          float glowInset = mGlowPaint.getStrokeWidth() * 0.5f;
          canvas.drawRoundRect(
              bounds.left + glowInset,
              bounds.top + glowInset,
              bounds.right - glowInset,
              bounds.bottom - glowInset,
              corner,
              corner,
              mGlowPaint);
        }
        float inset = mBorderWidth * 0.5f;
        canvas.drawRoundRect(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset,
            corner,
            corner,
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
      mGlowPaint.setColorFilter(colorFilter);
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
    private final Paint mPullPillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPullPillBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPullTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPullArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPullTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mBounds = new Rect();
    private final RectF mPullPillRect = new RectF();
    private final RectF mPullArcRect = new RectF();
    private final RecentsThemeSpec mSpec;
    private final float mDensity;
    private final String mPullHint;
    private final String mReleaseHint;
    private float mProgress = 1f;
    private float mPullClearProgress;
    private int mAlpha = 255;

    BackdropDrawable(RecentsThemeSpec spec, float density, String pullHint, String releaseHint) {
      mSpec = spec;
      mDensity = density;
      mPullHint = pullHint;
      mReleaseHint = releaseHint;
      mBasePaint.setStyle(Paint.Style.FILL);
      mAccentPaint.setStyle(Paint.Style.FILL);
      mSecondPaint.setStyle(Paint.Style.FILL);
      mPullPillPaint.setStyle(Paint.Style.FILL);
      mPullPillBorderPaint.setStyle(Paint.Style.STROKE);
      mPullPillBorderPaint.setStrokeWidth(1.2f * density);
      mPullTrackPaint.setStyle(Paint.Style.STROKE);
      mPullTrackPaint.setStrokeWidth(2.6f * density);
      mPullArcPaint.setStyle(Paint.Style.STROKE);
      mPullArcPaint.setStrokeWidth(2.8f * density);
      mPullArcPaint.setStrokeCap(Paint.Cap.ROUND);
      mPullTextPaint.setColor(Color.WHITE);
      mPullTextPaint.setTextSize(13.5f * density);
      mPullTextPaint.setFakeBoldText(true);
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
      if (mBasePaint.getAlpha() > 0 && !mBounds.isEmpty()) {
        canvas.drawRect(mBounds, mBasePaint);
      }
      if (mSpec.aurora && !mBounds.isEmpty()) {
        canvas.drawRect(mBounds, mAccentPaint);
        canvas.drawRect(mBounds, mSecondPaint);
      }
      if (mPullClearProgress > 0.01f && !mBounds.isEmpty()) {
        drawPullClearIndicator(canvas);
      }
    }

    private void drawPullClearIndicator(Canvas canvas) {
      boolean ready = mPullClearProgress >= 0.99f;
      String label = ready ? mReleaseHint : mPullHint;
      float alphaScale = clamp(mPullClearProgress * 2.4f, 0f, 1f);
      float ringRadius = 10.5f * mDensity;
      float padH = 16f * mDensity;
      float gap = 10f * mDensity;
      float textWidth = mPullTextPaint.measureText(label);
      float pillHeight = 40f * mDensity;
      float pillWidth = padH * 2f + ringRadius * 2f + gap + textWidth;
      float centerX = mBounds.centerX();
      float centerY =
          Math.max(72f * mDensity, mBounds.height() * 0.085f) + mPullClearProgress * 22f * mDensity;
      mPullPillRect.set(
          centerX - pillWidth * 0.5f,
          centerY - pillHeight * 0.5f,
          centerX + pillWidth * 0.5f,
          centerY + pillHeight * 0.5f);

      int accent = mSpec.accentColor;
      int accentR = Color.red(accent);
      int accentG = Color.green(accent);
      int accentB = Color.blue(accent);
      mPullPillPaint.setColor(
          ready
              ? Color.argb(Math.round(210 * alphaScale), accentR / 2, accentG / 2, accentB / 2)
              : Color.argb(Math.round(186 * alphaScale), 14, 18, 26));
      mPullPillBorderPaint.setColor(
          ready
              ? Color.argb(Math.round(240 * alphaScale), accentR, accentG, accentB)
              : Color.argb(Math.round(115 * alphaScale), 255, 255, 255));
      float corner = pillHeight * 0.5f;
      canvas.drawRoundRect(mPullPillRect, corner, corner, mPullPillPaint);
      canvas.drawRoundRect(mPullPillRect, corner, corner, mPullPillBorderPaint);

      float ringCenterX = mPullPillRect.left + padH + ringRadius;
      mPullArcRect.set(
          ringCenterX - ringRadius,
          centerY - ringRadius,
          ringCenterX + ringRadius,
          centerY + ringRadius);
      mPullTrackPaint.setColor(Color.argb(Math.round(64 * alphaScale), 255, 255, 255));
      canvas.drawOval(mPullArcRect, mPullTrackPaint);

      mPullArcPaint.setColor(
          ready
              ? Color.argb(Math.round(255 * alphaScale), 255, 255, 255)
              : Color.argb(Math.round(245 * alphaScale), accentR, accentG, accentB));
      canvas.drawArc(mPullArcRect, -90f, 360f * mPullClearProgress, false, mPullArcPaint);

      mPullTextPaint.setAlpha(Math.round(255 * alphaScale));
      Paint.FontMetrics fm = mPullTextPaint.getFontMetrics();
      float textBaseline = centerY - (fm.ascent + fm.descent) * 0.5f;
      canvas.drawText(label, ringCenterX + ringRadius + gap, textBaseline, mPullTextPaint);
    }

    void setPullClearProgress(float progress) {
      float clamped = clamp(progress, 0f, 1f);
      if (Math.abs(mPullClearProgress - clamped) < 0.004f
          && !(clamped == 0f && mPullClearProgress != 0f)
          && !(clamped == 1f && mPullClearProgress != 1f)) {
        return;
      }
      mPullClearProgress = clamped;
      invalidateSelf();
    }

    private int mLastAppliedAlpha = -1;

    void setProgress(float progress) {
      float clamped = clamp(progress, 0f, 1f);
      int alpha = Math.round(clamped * mAlpha);
      if (alpha == mLastAppliedAlpha && Math.abs(clamped - mProgress) < 0.001f) {
        return;
      }
      mProgress = clamped;
      mLastAppliedAlpha = alpha;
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
      mPullPillPaint.setColorFilter(colorFilter);
      mPullPillBorderPaint.setColorFilter(colorFilter);
      mPullTrackPaint.setColorFilter(colorFilter);
      mPullArcPaint.setColorFilter(colorFilter);
      mPullTextPaint.setColorFilter(colorFilter);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
