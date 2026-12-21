/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher3.R;
import com.android.launcher3.alch3my.recents.Alch3myRecentsPrefs;
import com.android.launcher3.alch3my.recents.RecentsGlassColors;
import com.android.launcher3.alch3my.recents.RecentsLayoutTransform;
import com.android.launcher3.alch3my.recents.RecentsReflectionPolicy;
import com.android.launcher3.alch3my.recents.RecentsThemePresets;
import com.android.launcher3.alch3my.recents.RecentsThemeSpec;

/** Settings preference showing the interactive Recents preview. */
public final class Alch3myRecentsPreviewPreference extends Preference
    implements SharedPreferences.OnSharedPreferenceChangeListener {
  private static final int[] SAMPLE_NAMES = {
    R.string.alch3my_recents_preview_pulse, R.string.alch3my_recents_preview_gallery,
    R.string.alch3my_recents_preview_chats, R.string.alch3my_recents_preview_atlas,
    R.string.alch3my_recents_preview_calendar, R.string.alch3my_recents_preview_notes
  };
  private static final int[] SAMPLE_COLORS = {
    0xff7c4dff, 0xffff6e7f, 0xff26d0a8, 0xff4da3ff, 0xff38bdf8, 0xffffb74d
  };
  private static final int[] SAMPLE_SECONDARY = {
    0xff28184f, 0xff3e1929, 0xff10342f, 0xff142847, 0xff112b3c, 0xff3d2912
  };
  private static final String[] SAMPLE_BADGES = {"P", "G", "C", "A", "K", "N"};
  private final View[] mCards = new View[SAMPLE_NAMES.length];
  private final View[] mReflections = new View[SAMPLE_NAMES.length];
  private final RecentsLayoutTransform mTransform = new RecentsLayoutTransform();
  private final Matrix mInverseMatrix = new Matrix();
  private final float[] mTouchPoint = new float[2];
  private FrameLayout mSurface;
  private View mWallpaper;
  private View mBackdrop;
  private TextView mDock;
  private View mDockContainer;
  private TextView mClearAll;
  private TextView mStats;
  private TextView mInfoText;
  private View mHud;
  private View mReplay;
  private RecentsThemeSpec mSpec;
  private SpringAnimation mPositionAnimator;
  private ValueAnimator mEnterAnimator;
  private VelocityTracker mVelocity;
  private float mPosition;
  private float mEnter = 1f;
  private float mLastX;
  private float mLastY;
  private float mDownX;
  private float mDownY;
  private boolean mDragging;
  private int mStartIndex;
  private boolean mRefreshScheduled;
  private boolean mResetPending;
  private boolean mReplayPending;
  private int mWallpaperBlur = -1;

  public Alch3myRecentsPreviewPreference(Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    setLayoutResource(R.layout.alch3my_recents_preview_preference);
    setSelectable(false);
  }

  @Override
  public void onDetached() {
    unbindPreview();
    super.onDetached();
  }

  @Override
  public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
    super.onBindViewHolder(holder);
    bindPreview(holder.itemView);
  }

  void bindPreview(View root) {
    unbindPreview();
    mSurface = root.findViewById(R.id.recents_preview_surface);
    mDock = root.findViewById(R.id.recents_preview_dock);
    mDockContainer = root.findViewById(R.id.recents_preview_dock_container);
    mClearAll = root.findViewById(R.id.recents_preview_clear_all);
    mStats = root.findViewById(R.id.recents_preview_stats);
    mHud = root.findViewById(R.id.recents_preview_hud);
    mInfoText = root.findViewById(R.id.recents_preview_info);
    mReplay = root.findViewById(R.id.recents_preview_replay);
    ViewGroup.LayoutParams surfaceParams = mSurface.getLayoutParams();
    surfaceParams.height =
        Math.round(
            clamp(
                getContext().getResources().getDisplayMetrics().heightPixels * .3f,
                dp(176),
                dp(260)));
    mSurface.setLayoutParams(surfaceParams);
    mSurface.removeView(root.findViewById(R.id.recents_preview_card_left));
    mSurface.removeView(root.findViewById(R.id.recents_preview_card_center));
    mSurface.removeView(root.findViewById(R.id.recents_preview_card_right));
    mWallpaper = new View(getContext());
    mWallpaper.setBackground(
        new PreviewWallpaperDrawable(
            getContext().getResources().getDisplayMetrics().density,
            getContext().getString(R.string.alch3my_recents_preview_clock)));
    mSurface.addView(mWallpaper, 0, new FrameLayout.LayoutParams(-1, -1));
    mBackdrop = new View(getContext());
    mSurface.addView(mBackdrop, 1, new FrameLayout.LayoutParams(-1, -1));
    for (int i = 0; i < mCards.length; i++) {
      FrameLayout card = new FrameLayout(getContext());
      card.setClipChildren(false);
      card.setClipToPadding(false);
      View reflection = new View(getContext());
      reflection.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      reflection.setScaleY(-1f);
      reflection.setAlpha(.36f);
      card.addView(reflection, new FrameLayout.LayoutParams(-1, 1));
      mCards[i] = card;
      mReflections[i] = reflection;
      mCards[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      mSurface.addView(mCards[i], i + 2, new FrameLayout.LayoutParams(1, 1, Gravity.CENTER));
    }
    mCards[0].addOnLayoutChangeListener(mCardLayoutListener);
    mSurface.addOnLayoutChangeListener(mLayoutListener);
    mSurface.setOnTouchListener(this::onTouch);
    mSurface.setFocusable(true);
    mSurface.setAccessibilityDelegate(
        new View.AccessibilityDelegate() {
          @Override
          public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setScrollable(true);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
          }

          @Override
          public boolean performAccessibilityAction(View host, int action, Bundle args) {
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
              settle(Math.min(maxPosition(), mPosition + 1), 0);
              return true;
            }
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
              settle(Math.max(0, mPosition - 1), 0);
              return true;
            }
            return super.performAccessibilityAction(host, action, args);
          }
        });
    mDock.setOnClickListener(v -> cycleLayout());
    mReplay.setOnClickListener(v -> replayPreview());
    Alch3myRecentsPrefs.getPreferences(getContext()).registerOnSharedPreferenceChangeListener(this);
    mSpec = RecentsThemePresets.resolve(getContext());
    resetPosition();
    refreshPreview();
    replayPreview();
  }

  void unbindPreview() {
    Alch3myRecentsPrefs.getPreferences(getContext())
        .unregisterOnSharedPreferenceChangeListener(this);
    cancelAnimations();
    recycleVelocity();
    if (mSurface != null) {
      mSurface.removeCallbacks(mRefreshRunnable);
      mSurface.removeCallbacks(mUpdateRunnable);
      mSurface.setOnTouchListener(null);
      mSurface.setAccessibilityDelegate(null);
      mSurface.removeOnLayoutChangeListener(mLayoutListener);
      mCards[0].removeOnLayoutChangeListener(mCardLayoutListener);
      for (View card : mCards) {
        if (card != null) mSurface.removeView(card);
      }
      mSurface.removeView(mWallpaper);
      mSurface.removeView(mBackdrop);
    }
    for (int i = 0; i < mCards.length; i++) {
      mCards[i] = null;
      mReflections[i] = null;
    }
    mSurface = null;
    mWallpaper = null;
    mBackdrop = null;
    mDock = null;
    mDockContainer = null;
    mClearAll = null;
    mStats = null;
    mHud = null;
    mInfoText = null;
    mReplay = null;
    mSpec = null;
    mRefreshScheduled = false;
    mResetPending = false;
    mReplayPending = false;
    mWallpaperBlur = -1;
  }

  private final View.OnLayoutChangeListener mLayoutListener =
      (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
          sizeCards();
          updateCards();
        }
      };
  private final View.OnLayoutChangeListener mCardLayoutListener =
      (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
          updateCards();
        }
      };
  private final Runnable mUpdateRunnable = this::updateCards;
  private final Runnable mRefreshRunnable =
      () -> {
        if (mSurface == null) return;
        mRefreshScheduled = false;
        cancelAnimations();
        mSpec = RecentsThemePresets.resolve(getContext());
        if (mResetPending) resetPosition();
        mResetPending = false;
        mEnter = 1f;
        refreshPreview();
        if (mReplayPending) replayPreview();
        mReplayPending = false;
      };

  private void resetPosition() {
    mStartIndex = !grid() && mSpec.focusPrevious ? 1 : 0;
    mPosition = mStartIndex;
  }

  private void cycleLayout() {
    ListPreference layout =
        getPreferenceManager()
            .findPreference(Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT));
    if (layout == null) return;
    String current =
        Alch3myRecentsPrefs.getString(
            getContext(), Alch3myRecentsPrefs.KEY_LAYOUT, Alch3myRecentsPrefs.LAYOUT_COVERFLOW);
    if (!current.equals(layout.getValue())) layout.setValue(current);
    String next = Alch3myRecentsPrefs.nextLayout(getContext());
    if (layout.callChangeListener(next)) layout.setValue(next);
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
    if (mSurface == null || !Alch3myRecentsPrefs.isRecentsKey(key)) return;
    boolean layoutChanged =
        Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT).equals(key);
    boolean focusChanged =
        Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_FOCUS_PREVIOUS).equals(key);
    mResetPending |= layoutChanged || focusChanged;
    mReplayPending |=
        layoutChanged
            || Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_ENTER_ANIM).equals(key)
            || Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_STAGGER).equals(key);
    if (!mRefreshScheduled) {
      mRefreshScheduled = true;
      mSurface.postOnAnimation(mRefreshRunnable);
    }
  }

  private boolean vertical() {
    return RecentsReflectionPolicy.isVertical(mSpec.layout);
  }

  private boolean grid() {
    return Alch3myRecentsPrefs.LAYOUT_GRID.equals(mSpec.layout);
  }

  private float dragUnit() {
    if (grid()) return Math.max(1, mCards[0].getHeight() + dp(12));
    float unit = vertical() ? mCards[0].getHeight() : mCards[0].getWidth();
    String layout = mSpec.layout;
    float multiplier = .62f;
    if (Alch3myRecentsPrefs.LAYOUT_SWIPE.equals(layout)) multiplier = 1.06f;
    else if (Alch3myRecentsPrefs.LAYOUT_CUBE.equals(layout)) multiplier = 1f;
    else if (Alch3myRecentsPrefs.LAYOUT_STACK.equals(layout)) multiplier = .42f;
    else if (Alch3myRecentsPrefs.LAYOUT_TIME_MACHINE.equals(layout)) multiplier = .44f;
    else if (Alch3myRecentsPrefs.LAYOUT_ROLODEX.equals(layout)) multiplier = .72f;
    else if (Alch3myRecentsPrefs.LAYOUT_FAN.equals(layout)) multiplier = .55f;
    else if (Alch3myRecentsPrefs.LAYOUT_BOOK.equals(layout)) multiplier = .78f;
    else if (Alch3myRecentsPrefs.LAYOUT_WHEEL.equals(layout)
        || Alch3myRecentsPrefs.LAYOUT_ORBIT.equals(layout)) multiplier = .6f;
    else if (Alch3myRecentsPrefs.LAYOUT_CASCADE.equals(layout)) multiplier = .58f;
    return Math.max(1, unit * multiplier);
  }

  private boolean onTouch(View view, MotionEvent event) {
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        if (mPositionAnimator != null) mPositionAnimator.cancel();
        mSurface.getParent().requestDisallowInterceptTouchEvent(true);
        recycleVelocity();
        mVelocity = VelocityTracker.obtain();
        mVelocity.addMovement(event);
        mDownX = mLastX = event.getX();
        mDownY = mLastY = event.getY();
        mDragging = false;
        return true;
      case MotionEvent.ACTION_MOVE:
        mVelocity.addMovement(event);
        float x = event.getX();
        float y = event.getY();
        boolean vertical = vertical() || grid();
        float distance = vertical ? y - mDownY : x - mDownX;
        if (!mDragging
            && Math.abs(distance) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
          mDragging = true;
          mSurface.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (mDragging) {
          float delta = vertical ? y - mLastY : x - mLastX;
          float sign = grid() ? -1f : (vertical ? 1f : (mSpec.newestRight ? 1f : -1f));
          mPosition = clamp(mPosition + delta / dragUnit() * sign, -.35f, maxPosition() + .35f);
          updateCards();
        }
        mLastX = x;
        mLastY = y;
        return true;
      case MotionEvent.ACTION_UP:
        mVelocity.addMovement(event);
        if (mDragging) {
          mVelocity.computeCurrentVelocity(1000);
          float velocity =
              (vertical() || grid()) ? mVelocity.getYVelocity() : mVelocity.getXVelocity();
          float sign = grid() ? -1f : (vertical() ? 1f : (mSpec.newestRight ? 1f : -1f));
          float velocityUnits = velocity / dragUnit() * sign;
          float target = mPosition + velocityUnits * .22f;
          settle(grid() ? clamp(target, 0, maxPosition()) : Math.round(target), velocityUnits);
        } else if (!grid()) {
          int selected = hitCard(event.getX(), event.getY());
          if (selected >= 0) {
            if (mSpec.haptics) mSurface.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            settle(selected, 0f);
          }
        }
        mSurface.getParent().requestDisallowInterceptTouchEvent(false);
        recycleVelocity();
        return true;
      case MotionEvent.ACTION_CANCEL:
        if (mDragging) {
          settle(grid() ? clamp(mPosition, 0, maxPosition()) : Math.round(mPosition), 0f);
        }
        mSurface.getParent().requestDisallowInterceptTouchEvent(false);
        recycleVelocity();
        return true;
      default:
        return true;
    }
  }

  private int hitCard(float x, float y) {
    int hit = -1;
    float highest = -Float.MAX_VALUE;
    for (int i = 0; i < mCards.length; i++) {
      View card = mCards[i];
      if (card.getAlpha() < .05f
          || card.getTranslationZ() < highest
          || !card.getMatrix().invert(mInverseMatrix)) continue;
      mTouchPoint[0] = x - card.getLeft();
      mTouchPoint[1] = y - card.getTop();
      mInverseMatrix.mapPoints(mTouchPoint);
      if (mTouchPoint[0] >= 0
          && mTouchPoint[0] < card.getWidth()
          && mTouchPoint[1] >= 0
          && mTouchPoint[1] < card.getHeight()) {
        highest = card.getTranslationZ();
        hit = i;
      }
    }
    return hit;
  }

  private float maxPosition() {
    if (!grid()) return mCards.length - 1;
    float contentHeight = 3 * mCards[0].getHeight() + 2 * dp(12);
    float visibleHeight = Math.max(1, mSurface.getHeight() - dp(98));
    return Math.max(0, (contentHeight - visibleHeight) / dragUnit());
  }

  private void settle(float target, float velocity) {
    target = clamp(target, 0, maxPosition());
    if (mPositionAnimator != null) mPositionAnimator.cancel();
    SpringForce spring =
        new SpringForce(target)
            .setDampingRatio(1f - .58f * clamp(mSpec.bounce, 0f, 1f))
            .setStiffness(360f * clamp(mSpec.animSpeed, .4f, 2.5f));
    mPositionAnimator = new SpringAnimation(new FloatValueHolder(mPosition)).setSpring(spring);
    mPositionAnimator.setMinimumVisibleChange(.001f);
    mPositionAnimator.setStartVelocity(velocity);
    mPositionAnimator.addUpdateListener(
        (animation, value, currentVelocity) -> {
          mPosition = clamp(value, -.35f, maxPosition() + .35f);
          updateCards();
        });
    mPositionAnimator.start();
  }

  private void replayPreview() {
    if (mSurface == null) return;
    if (mEnterAnimator != null) mEnterAnimator.cancel();
    if (Alch3myRecentsPrefs.ENTER_ANIM_NONE.equals(mSpec.enterAnim)) {
      mEnter = 1f;
      updateCards();
      return;
    }
    mEnter = 0f;
    updateCards();
    mEnterAnimator = ValueAnimator.ofFloat(0f, 1f);
    mEnterAnimator.setDuration(Math.max(120, (long) (520f / Math.max(.4f, mSpec.animSpeed))));
    mEnterAnimator.setInterpolator(new PathInterpolator(.4f, 0f, .2f, 1f));
    mEnterAnimator.addUpdateListener(
        a -> {
          mEnter = (float) a.getAnimatedValue();
          updateCards();
        });
    mEnterAnimator.start();
  }

  private void cancelAnimations() {
    if (mPositionAnimator != null) {
      mPositionAnimator.cancel();
      mPositionAnimator = null;
    }
    if (mEnterAnimator != null) {
      mEnterAnimator.cancel();
      mEnterAnimator.removeAllUpdateListeners();
      mEnterAnimator = null;
    }
  }

  private void recycleVelocity() {
    if (mVelocity != null) {
      mVelocity.recycle();
      mVelocity = null;
    }
  }

  private void sizeCards() {
    if (mSurface == null || mSpec == null || mSurface.getWidth() == 0) return;
    float height =
        grid()
            ? dp(112) * clamp(mSpec.cardScale, .85f, 1.08f)
            : clamp(
                mSurface.getHeight() * (vertical() ? .56f : .58f) * mSpec.cardScale,
                dp(64),
                Math.max(dp(64), mSurface.getHeight() * .70f));
    float width =
        grid()
            ? Math.max(dp(48), (mSurface.getWidth() - dp(64)) / 2f)
            : clamp(height * .56f, dp(48), Math.max(dp(48), mSurface.getWidth() * .42f));
    for (int j = 0; j < mCards.length; j++) {
      View card = mCards[j];
      FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) card.getLayoutParams();
      int w = Math.round(width), h = Math.round(height);
      if (lp.width != w || lp.height != h) {
        lp.width = w;
        lp.height = h;
        card.setLayoutParams(lp);
      }
      FrameLayout.LayoutParams reflectionParams =
          (FrameLayout.LayoutParams) mReflections[j].getLayoutParams();
      int reflectionInset = dp(4);
      int reflectionTop = h + dp(2);
      int reflectionWidth = Math.max(1, w - 2 * reflectionInset);
      int reflectionHeight = Math.max(1, h - 2 * reflectionInset);
      if (reflectionParams.width != reflectionWidth
          || reflectionParams.height != reflectionHeight
          || reflectionParams.leftMargin != reflectionInset
          || reflectionParams.topMargin != reflectionTop) {
        reflectionParams.width = reflectionWidth;
        reflectionParams.height = reflectionHeight;
        reflectionParams.leftMargin = reflectionInset;
        reflectionParams.topMargin = reflectionTop;
        mReflections[j].setLayoutParams(reflectionParams);
      }
      card.setCameraDistance(
          RecentsLayoutTransform.cameraDistance(
              w, h, getContext().getResources().getDisplayMetrics().densityDpi));
    }
  }

  private void updateCards() {
    if (mSurface == null || mSpec == null) return;
    float density = getContext().getResources().getDisplayMetrics().density;
    float w = mCards[0].getWidth(), h = mCards[0].getHeight();
    if (w == 0 || h == 0) return;
    boolean isGrid = grid();
    boolean mirrored = !vertical() && mSpec.newestRight && !isGrid;
    for (int i = 0; i < mCards.length; i++) {
      View card = mCards[i];
      float offset = i - mPosition;
      if (mirrored) offset = -offset;
      RecentsLayoutTransform.calculate(mTransform, mSpec.layout, offset, w, h, mSpec.depth);
      if (isGrid) {
        mTransform.tx = ((i % 2) - .5f) * (w + dp(12));
        mTransform.ty =
            -mSurface.getHeight() / 2f + dp(46) + h / 2f + (i / 2 - mPosition) * (h + dp(12));
        mTransform.z = 0;
      }
      float progress =
          mSpec.stagger
              ? clamp(mEnter * 1.45f - .09f * Math.min(5, Math.abs(i - mStartIndex)), 0, 1)
              : mEnter;
      float q = 1 - progress;
      float alpha = mTransform.alpha;
      String enter = mSpec.enterAnim;
      if (Alch3myRecentsPrefs.ENTER_ANIM_FADE.equals(enter)) alpha *= progress;
      else if (Alch3myRecentsPrefs.ENTER_ANIM_ZOOM.equals(enter)) {
        mTransform.scale *= .55f + .45f * progress;
        alpha *= progress;
      } else if (Alch3myRecentsPrefs.ENTER_ANIM_RISE.equals(enter)) {
        mTransform.ty += q * h * .7f;
        alpha *= progress;
      } else if (Alch3myRecentsPrefs.ENTER_ANIM_FLIP_IN.equals(enter)) {
        mTransform.ry -= q * 100f;
        alpha *= Math.min(1, progress * 2f);
      } else if (Alch3myRecentsPrefs.ENTER_ANIM_SPIN.equals(enter)) {
        mTransform.rz -= q * 30f;
        mTransform.scale *= .6f + .4f * progress;
        alpha *= progress;
      } else if (Alch3myRecentsPrefs.ENTER_ANIM_DROP.equals(enter)) {
        mTransform.ty -= q * h * .9f;
        mTransform.rx += q * 45f;
        alpha *= progress;
      }
      card.setPivotX(w * mTransform.originX);
      card.setPivotY(h * mTransform.originY);
      card.setTranslationX(mTransform.tx);
      card.setTranslationY(mTransform.ty);
      card.setTranslationZ((mTransform.z + 6f) * density);
      card.setScaleX(mTransform.scale);
      card.setScaleY(mTransform.scale);
      card.setRotationX(mTransform.rx);
      card.setRotationY(mTransform.ry);
      card.setRotation(mTransform.rz);
      card.setAlpha(clamp(alpha, 0, 1));
      Drawable background = card.getBackground();
      if (background instanceof RecallPreviewCardDrawable) {
        ((RecallPreviewCardDrawable) background).setDepth(mTransform.depthShade, offset);
      }
    }
  }

  private void refreshPreview() {
    if (mSurface == null) return;
    float density = getContext().getResources().getDisplayMetrics().density;
    GradientDrawable surface =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {0xff0f172a, mSpec.aurora ? 0xff252052 : 0xff0f2937});
    surface.setCornerRadius(dp(26));
    surface.setStroke(dp(1), mSpec.accentColor);
    mSurface.setBackground(surface);
    GradientDrawable border = new GradientDrawable();
    border.setColor(Color.TRANSPARENT);
    border.setCornerRadius(dp(26));
    border.setStroke(dp(1), mSpec.accentColor);
    mSurface.setForeground(border);
    mSurface.setClipToOutline(true);
    if (mWallpaperBlur != mSpec.blurRadius) {
      mWallpaperBlur = mSpec.blurRadius;
      float blur = mWallpaperBlur * density / 7f;
      mWallpaper.setRenderEffect(
          blur > 0 ? RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP) : null);
    }
    mBackdrop.setBackground(new PreviewBackdropDrawable(mSpec));
    for (int i = 0; i < mCards.length; i++) {
      mCards[i].setBackground(
          new RecallPreviewCardDrawable(
              getContext().getString(SAMPLE_NAMES[i]),
              SAMPLE_COLORS[i],
              SAMPLE_SECONDARY[i],
              i,
              mSpec,
              density,
              false));
      mReflections[i].setBackground(
          new RecallPreviewCardDrawable(
              getContext().getString(SAMPLE_NAMES[i]),
              SAMPLE_COLORS[i],
              SAMPLE_SECONDARY[i],
              i,
              mSpec,
              density,
              true));
      mReflections[i].setVisibility(
          RecentsReflectionPolicy.isEnabled(
                  mSpec.layout, mSpec.reflection, mSpec.showAppPreviews, false)
              ? View.VISIBLE
              : View.GONE);
    }
    GradientDrawable dock =
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {
              Color.argb(Math.round(0.18f * mSpec.glassOpacity * 255f), 255, 255, 255),
              Color.argb(148, 11, 14, 20)
            });
    dock.setCornerRadius(dp(18));
    dock.setStroke(Math.max(1, Math.round(density * mSpec.borderWidth)), mSpec.accentColor);
    mDockContainer.setBackground(dock);
    mDock.setText(Alch3myRecentsPrefs.layoutLabel(getContext(), mSpec.layout));
    mDock.setTextColor(Color.WHITE);
    mDock.setContentDescription(
        getContext()
            .getString(
                R.string.alch3my_recents_preview_cycle,
                Alch3myRecentsPrefs.layoutLabel(getContext(), mSpec.layout)));
    mHud.setElevation(dp(40));
    mDockContainer.setElevation(dp(40));
    mReplay.setElevation(dp(41));
    mStats.setElevation(dp(40));
    mClearAll.setVisibility(mSpec.showClearAll ? View.VISIBLE : View.GONE);
    mClearAll.setTextColor(Color.WHITE);
    mStats.setVisibility(mSpec.showRam || mSpec.showCpu ? View.VISIBLE : View.GONE);
    mStats.setText(
        mSpec.showRam && mSpec.showCpu
            ? R.string.alch3my_recents_preview_stats_both
            : mSpec.showRam
                ? R.string.alch3my_recents_preview_stats_ram
                : R.string.alch3my_recents_preview_stats_cpu);
    mStats.setTextColor(Color.WHITE);
    mInfoText.setText(
        grid()
            ? R.string.alch3my_recents_preview_grid
            : vertical()
                ? R.string.alch3my_recents_preview_drag_vertical
                : R.string.alch3my_recents_preview_drag);
    mInfoText.setTextColor(Color.WHITE);
    GradientDrawable hud = new GradientDrawable();
    hud.setColor(0x900b0e16);
    hud.setCornerRadius(dp(20));
    hud.setStroke(dp(1), 0x33ffffff);
    mHud.setBackground(hud);
    mSurface.setContentDescription(
        getContext()
            .getString(
                R.string.alch3my_recents_preview_accessibility,
                Alch3myRecentsPrefs.layoutLabel(getContext(), mSpec.layout)));
    sizeCards();
    mSurface.postOnAnimation(mUpdateRunnable);
  }

  private int dp(float value) {
    return Math.round(value * getContext().getResources().getDisplayMetrics().density);
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }

  private static final class PreviewWallpaperDrawable extends Drawable {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader[] mLights = new Shader[3];
    private final float mDensity;
    private final String mClock;
    private Shader mBase;

    PreviewWallpaperDrawable(float density, String clock) {
      mDensity = density;
      mClock = clock;
      mText.setColor(0x42ffffff);
      mText.setTextSize(36f * density);
      mText.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
      float w = Math.max(1, bounds.width());
      float h = Math.max(1, bounds.height());
      mBase =
          new LinearGradient(
              0,
              0,
              w,
              h,
              new int[] {0xff0f172a, 0xff1e1b4b, 0xff0f2937},
              null,
              Shader.TileMode.CLAMP);
      mLights[0] =
          new RadialGradient(
              w * .2f, h * .25f, w * .6f, 0xa66366f1, Color.TRANSPARENT, Shader.TileMode.CLAMP);
      mLights[1] =
          new RadialGradient(
              w * .85f, h * .3f, w * .55f, 0x73ec4899, Color.TRANSPARENT, Shader.TileMode.CLAMP);
      mLights[2] =
          new RadialGradient(
              w * .55f, h * .9f, w * .65f, 0x7306b6d4, Color.TRANSPARENT, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
      android.graphics.Rect b = getBounds();
      mPaint.setShader(mBase);
      canvas.drawRect(b, mPaint);
      for (Shader light : mLights) {
        mPaint.setShader(light);
        canvas.drawRect(b, mPaint);
      }
      mPaint.setShader(null);
      mPaint.setColor(0x336366f1);
      canvas.drawRoundRect(
          b.width() * .08f,
          b.height() * .16f,
          b.width() * .36f,
          b.height() * .34f,
          14 * mDensity,
          14 * mDensity,
          mPaint);
      mPaint.setColor(0x2e06b6d4);
      canvas.drawRoundRect(
          b.width() * .64f,
          b.height() * .58f,
          b.width() * .9f,
          b.height() * .78f,
          14 * mDensity,
          14 * mDensity,
          mPaint);
      canvas.drawText(mClock, b.exactCenterX(), 64 * mDensity, mText);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(android.graphics.ColorFilter filter) {}

    @Override
    public int getOpacity() {
      return PixelFormat.OPAQUE;
    }
  }

  private static final class PreviewBackdropDrawable extends Drawable {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RecentsThemeSpec mSpec;
    private Shader mFirst;
    private Shader mSecond;

    PreviewBackdropDrawable(RecentsThemeSpec spec) {
      mSpec = spec;
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
      if (!mSpec.aurora) return;
      float w = Math.max(1, bounds.width());
      float h = Math.max(1, bounds.height());
      mFirst =
          new RadialGradient(
              w * .15f,
              h * .22f,
              w * .85f,
              (mSpec.accentColor & 0x00ffffff) | 0x57000000,
              Color.TRANSPARENT,
              Shader.TileMode.CLAMP);
      mSecond =
          new RadialGradient(
              w * .88f, h * .82f, w * .8f, 0x47d6bee4, Color.TRANSPARENT, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
      int dim = Math.round(clamp(Math.max(mSpec.dim, mSpec.scrimOpacity / 100f), 0, 1) * 255);
      mPaint.setShader(null);
      mPaint.setColor(
          Color.argb(
              dim,
              Color.red(mSpec.scrimColor),
              Color.green(mSpec.scrimColor),
              Color.blue(mSpec.scrimColor)));
      canvas.drawRect(getBounds(), mPaint);
      if (mSpec.aurora && mFirst != null) {
        mPaint.setColor(Color.WHITE);
        mPaint.setShader(mFirst);
        canvas.drawRect(getBounds(), mPaint);
        mPaint.setShader(mSecond);
        canvas.drawRect(getBounds(), mPaint);
      }
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(android.graphics.ColorFilter filter) {}

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  private static final class RecallPreviewCardDrawable extends Drawable {
    private final Paint mBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mContentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mShadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mSheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mMaskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix mSheenMatrix = new Matrix();
    private final RectF mBounds = new RectF();
    private final RectF mContentBounds = new RectF();
    private final Path mClip = new Path();
    private final Path mGlyph = new Path();
    private final String mTitle;
    private final String mBadge;
    private final int mAccent;
    private final int mSecondary;
    private final int mStyle;
    private final RecentsThemeSpec mSpec;
    private final float mDensity;
    private final boolean mReflection;
    private Shader mContentShader;
    private Shader mSheenShader;
    private Shader mFeatureShader;
    private Shader mGalleryBlueShader;
    private Shader mGalleryOrangeShader;
    private Shader mIconHaloShader;
    private float mDepth;

    RecallPreviewCardDrawable(
        String title,
        int accent,
        int secondary,
        int style,
        RecentsThemeSpec spec,
        float density,
        boolean reflection) {
      mTitle = title;
      mBadge = SAMPLE_BADGES[style];
      mAccent = accent;
      mSecondary = secondary;
      mStyle = style;
      mSpec = spec;
      mDensity = density;
      mReflection = reflection;
      mMaskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
      mBadgePaint.setColor(Color.WHITE);
      mBadgePaint.setTextSize(7f * density);
      mBadgePaint.setTextAlign(Paint.Align.CENTER);
      mBadgePaint.setTypeface(Typeface.DEFAULT_BOLD);
      mBorderPaint.setStyle(Paint.Style.STROKE);
      mBorderPaint.setStrokeWidth(Math.max(1f, density));
      mTextPaint.setColor(
          Alch3myRecentsPrefs.GLASS_FROST.equals(spec.glassTint) && spec.glassOpacity > 0.85f
              ? 0xff15181d
              : Color.WHITE);
      mTextPaint.setTextSize(8.5f * density);
      mTextPaint.setTypeface(Typeface.create("google-sans-flex", Typeface.BOLD));
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
      super.onBoundsChange(bounds);
      mBounds.set(bounds);
      if (bounds.isEmpty()) return;
      float inset = 4f * mDensity;
      mContentBounds.set(
          bounds.left + (mReflection ? 0 : inset),
          bounds.top + (mReflection ? 0 : 22f * mDensity),
          bounds.right - (mReflection ? 0 : inset),
          bounds.bottom - (mReflection ? 0 : inset));
      if (mContentBounds.width() <= 0 || mContentBounds.height() <= 0) return;
      mBasePaint.setShader(
          new LinearGradient(
              0,
              bounds.top,
              0,
              bounds.bottom,
              RecentsGlassColors.color(mSpec, true),
              RecentsGlassColors.color(mSpec, false),
              Shader.TileMode.CLAMP));
      mContentShader =
          new LinearGradient(
              0,
              mContentBounds.top,
              0,
              mContentBounds.bottom,
              mSpec.showAppPreviews
                  ? mSecondary
                  : Color.argb(87, Color.red(mAccent), Color.green(mAccent), Color.blue(mAccent)),
              mSpec.showAppPreviews ? 0xff0c1018 : 0xb80c0f14,
              Shader.TileMode.CLAMP);
      float left = mContentBounds.left, top = mContentBounds.top;
      float right = mContentBounds.right, bottom = mContentBounds.bottom;
      int featureStart = mStyle == 1 ? 0xffff8a65 : mStyle == 3 ? 0xcc4da3ff : mAccent;
      int featureEnd = mStyle == 1 ? 0xffec407a : mStyle == 3 ? 0xff1e3a8a : 0xffec4899;
      mFeatureShader =
          new LinearGradient(
              left, top, right, bottom, featureStart, featureEnd, Shader.TileMode.CLAMP);
      mGalleryBlueShader =
          new LinearGradient(0, top, 0, bottom, 0xff4fc3f7, 0xff3949ab, Shader.TileMode.CLAMP);
      mGalleryOrangeShader =
          new LinearGradient(0, top, 0, bottom, 0xffffd54f, 0xffff7043, Shader.TileMode.CLAMP);
      mIconHaloShader =
          new RadialGradient(
              mContentBounds.centerX(),
              mContentBounds.centerY(),
              Math.max(1f, mContentBounds.width() * .5f),
              (mAccent & 0x00ffffff) | 0x5c000000,
              Color.TRANSPARENT,
              Shader.TileMode.CLAMP);
      float innerRadius =
          Math.max(
              3f * mDensity,
              Math.min(22f * mDensity, mSpec.taskCornerRadius * mDensity * .52f) - 4f * mDensity);
      mClip.reset();
      mClip.addRoundRect(mContentBounds, innerRadius, innerRadius, Path.Direction.CW);
      mMaskPaint.setShader(
          new LinearGradient(
              0,
              bounds.top,
              0,
              bounds.bottom,
              new int[] {Color.TRANSPARENT, Color.TRANSPARENT, Color.BLACK},
              new float[] {0f, .58f, 1f},
              Shader.TileMode.CLAMP));
      mSheenShader =
          new LinearGradient(
              bounds.left,
              bounds.top,
              bounds.right,
              bounds.bottom,
              new int[] {Color.TRANSPARENT, 0x2effffff, 0x0dffffff, Color.TRANSPARENT},
              new float[] {0f, .44f, .52f, 1f},
              Shader.TileMode.CLAMP);
      mSheenPaint.setShader(mSheenShader);
    }

    void setDepth(float depth, float phase) {
      mDepth = depth;
      if (mSheenShader != null) {
        mSheenMatrix.setTranslate(-phase * getBounds().width() * .45f, 0);
        mSheenShader.setLocalMatrix(mSheenMatrix);
      }
      invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
      if (mContentBounds.isEmpty()) return;
      if (mReflection) {
        int layer = canvas.saveLayer(mBounds, null);
        drawThumbnail(canvas);
        canvas.drawRect(mBounds, mMaskPaint);
        canvas.restoreToCount(layer);
        return;
      }
      float radius = clamp(mSpec.cornerRadius * mDensity * .52f, 4f * mDensity, 22f * mDensity);
      canvas.drawRoundRect(mBounds, radius, radius, mBasePaint);
      mBorderPaint.setColor(mSpec.borderGlow ? mSpec.accentColor : Color.argb(72, 255, 255, 255));
      canvas.drawRoundRect(
          mBounds.left + 0.5f * mDensity,
          mBounds.top + 0.5f * mDensity,
          mBounds.right - 0.5f * mDensity,
          mBounds.bottom - 0.5f * mDensity,
          radius,
          radius,
          mBorderPaint);

      float iconRadius = 6f * mDensity;
      float iconX = mBounds.left + 10f * mDensity;
      float iconY = mBounds.top + 13f * mDensity;
      mContentPaint.setShader(null);
      mContentPaint.setColor(mAccent);
      canvas.drawCircle(iconX, iconY, iconRadius, mContentPaint);
      canvas.drawText(
          mBadge, iconX, iconY - (mBadgePaint.ascent() + mBadgePaint.descent()) * .5f, mBadgePaint);
      float textX = iconX + 10f * mDensity;
      float textY = iconY - (mTextPaint.ascent() + mTextPaint.descent()) * 0.5f;
      canvas.save();
      canvas.clipRect(
          textX,
          mBounds.top,
          mBounds.right - (mStyle == 0 ? 13 : 4) * mDensity,
          mContentBounds.top);
      canvas.drawText(mTitle, textX, textY, mTextPaint);
      canvas.restore();
      if (mStyle == 0) {
        float x = mBounds.right - 9 * mDensity, y = iconY;
        mContentPaint.setColor(mTextPaint.getColor());
        mContentPaint.setStyle(Paint.Style.STROKE);
        mContentPaint.setStrokeWidth(mDensity);
        canvas.drawArc(
            x - 2 * mDensity,
            y - 4 * mDensity,
            x + 2 * mDensity,
            y,
            180,
            180,
            false,
            mContentPaint);
        mContentPaint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(
            x - 3 * mDensity,
            y - mDensity,
            x + 3 * mDensity,
            y + 3 * mDensity,
            mDensity,
            mDensity,
            mContentPaint);
      }

      drawThumbnail(canvas);
      mShadePaint.setColor(
          Color.argb(Math.round(clamp(mDepth * mSpec.shadowDepth, 0f, .8f) * 255), 0, 0, 0));
      canvas.drawRoundRect(mBounds, radius, radius, mShadePaint);
      if (mSpec.sheen) canvas.drawRoundRect(mBounds, radius, radius, mSheenPaint);
    }

    private void drawThumbnail(Canvas canvas) {
      canvas.save();
      canvas.clipPath(mClip);
      mContentPaint.setShader(mContentShader);
      mContentPaint.setColor(Color.WHITE);
      mContentPaint.setStyle(Paint.Style.FILL);
      canvas.drawRect(mContentBounds, mContentPaint);
      drawSampleContent(canvas);
      canvas.restore();
    }

    private void drawSampleContent(Canvas canvas) {
      float d = mDensity;
      float padding = (mStyle == 1 || mStyle == 3 || mStyle == 4 ? 6f : 7f) * d;
      float x = mContentBounds.left + padding;
      float y = mContentBounds.top + padding;
      float width = Math.max(0, mContentBounds.width() - padding * 2f);
      float bottom = mContentBounds.bottom - padding;
      mContentPaint.setShader(null);
      mContentPaint.setStyle(Paint.Style.FILL);
      if (!mSpec.showAppPreviews) {
        mContentPaint.setShader(mIconHaloShader);
        mContentPaint.setColor(Color.WHITE);
        canvas.drawRect(mContentBounds, mContentPaint);
        mContentPaint.setShader(null);
        float chipSize = 34f * d;
        float left = mContentBounds.centerX() - chipSize * 0.5f;
        float top = mContentBounds.centerY() - chipSize * 0.5f;
        float radius = 11f * d;
        mContentPaint.setColor(Color.argb(38, 255, 255, 255));
        canvas.drawRoundRect(
            left, top, left + chipSize, top + chipSize, radius, radius, mContentPaint);
        mContentPaint.setStyle(Paint.Style.STROKE);
        mContentPaint.setStrokeWidth(0.7f * mDensity);
        mContentPaint.setColor(Color.argb(77, 255, 255, 255));
        canvas.drawRoundRect(
            left, top, left + chipSize, top + chipSize, radius, radius, mContentPaint);
        mContentPaint.setStyle(Paint.Style.FILL);
        mContentPaint.setColor(mAccent);
        canvas.drawCircle(
            mContentBounds.centerX(), mContentBounds.centerY(), 11f * mDensity, mContentPaint);
        mBadgePaint.setTextSize(11f * d);
        canvas.drawText(
            mBadge,
            mContentBounds.centerX(),
            mContentBounds.centerY() - (mBadgePaint.ascent() + mBadgePaint.descent()) * .5f,
            mBadgePaint);
        mBadgePaint.setTextSize(7f * d);
        return;
      }
      if (mStyle == 0) {
        float artBottom = Math.max(y, bottom - 17 * d);
        mContentPaint.setShader(mFeatureShader);
        mContentPaint.setColor(Color.WHITE);
        canvas.drawRoundRect(x, y, x + width, artBottom, 6 * d, 6 * d, mContentPaint);
        mContentPaint.setShader(null);
        mContentPaint.setColor(0xe6ffffff);
        float cx = x + width / 2, cy = (y + artBottom) / 2;
        mGlyph.reset();
        mGlyph.moveTo(cx - 3 * d, cy - 5 * d);
        mGlyph.lineTo(cx + 5 * d, cy);
        mGlyph.lineTo(cx - 3 * d, cy + 5 * d);
        mGlyph.close();
        canvas.drawPath(mGlyph, mContentPaint);
        mContentPaint.setColor(0xb3ffffff);
        canvas.drawRoundRect(
            x + width * .125f,
            bottom - 11 * d,
            x + width * .875f,
            bottom - 7 * d,
            2 * d,
            2 * d,
            mContentPaint);
        mContentPaint.setColor(0x2effffff);
        canvas.drawRoundRect(
            x, bottom - 3 * d, x + width, bottom, 1.5f * d, 1.5f * d, mContentPaint);
        mContentPaint.setColor(mAccent);
        canvas.drawRoundRect(
            x, bottom - 3 * d, x + width * .62f, bottom, 1.5f * d, 1.5f * d, mContentPaint);
      } else if (mStyle == 1) {
        float middle = y + Math.max(0, bottom - y - 4 * d) * (1.2f / 2.2f);
        mContentPaint.setColor(Color.WHITE);
        mContentPaint.setShader(mFeatureShader);
        canvas.drawRoundRect(x, y, x + width, middle, 5 * d, 5 * d, mContentPaint);
        mContentPaint.setShader(mGalleryBlueShader);
        canvas.drawRoundRect(
            x, middle + 4 * d, x + (width - 4 * d) / 2, bottom, 5 * d, 5 * d, mContentPaint);
        mContentPaint.setShader(mGalleryOrangeShader);
        canvas.drawRoundRect(
            x + (width + 4 * d) / 2,
            middle + 4 * d,
            x + width,
            bottom,
            5 * d,
            5 * d,
            mContentPaint);
        mContentPaint.setShader(null);
      } else if (mStyle == 2) {
        mContentPaint.setColor(0x24ffffff);
        canvas.drawRoundRect(x, y, x + width * .72f, y + 12 * d, 6 * d, 6 * d, mContentPaint);
        mContentPaint.setColor((mAccent & 0x00ffffff) | 0xcc000000);
        canvas.drawRoundRect(
            x + width * .34f, y + 17 * d, x + width, y + 31 * d, 6 * d, 6 * d, mContentPaint);
        mContentPaint.setColor(0x24ffffff);
        canvas.drawRoundRect(
            x, y + 36 * d, x + width * .80f, y + 48 * d, 6 * d, 6 * d, mContentPaint);
        mContentPaint.setColor(0x1fffffff);
        canvas.drawRoundRect(x, bottom - 10 * d, x + width, bottom, 5 * d, 5 * d, mContentPaint);
      } else if (mStyle == 3) {
        mContentPaint.setColor(0x29ffffff);
        canvas.drawRoundRect(x, y, x + width, y + 9 * d, 4.5f * d, 4.5f * d, mContentPaint);
        mContentPaint.setColor(Color.WHITE);
        mContentPaint.setShader(mFeatureShader);
        canvas.drawRoundRect(
            x,
            y + 14 * d,
            x + width,
            Math.max(y + 14 * d, bottom - 18 * d),
            5 * d,
            5 * d,
            mContentPaint);
        mContentPaint.setShader(null);
        mContentPaint.setColor(0x8cffffff);
        canvas.drawRoundRect(
            x, bottom - 13 * d, x + width * .85f, bottom - 9 * d, 2 * d, 2 * d, mContentPaint);
        mContentPaint.setColor(0x4dffffff);
        canvas.drawRoundRect(
            x, bottom - 4 * d, x + width * .6f, bottom, 2 * d, 2 * d, mContentPaint);
      } else if (mStyle == 4) {
        for (int i = 0; i < 3; i++) {
          float top = y + (i == 0 ? 0 : i == 1 ? 21 : 40) * d;
          mContentPaint.setColor(
              i == 0 ? (mAccent & 0x00ffffff) | 0xd9000000 : i == 1 ? 0x8c818cf8 : 0x7334d399);
          canvas.drawRoundRect(
              x, top, x + width, top + (i == 0 ? 16 : 14) * d, 5 * d, 5 * d, mContentPaint);
        }
      } else {
        for (int i = 0; i < 4; i++) {
          float rowY = y + i * 12 * d;
          mContentPaint.setColor(i < 2 ? mAccent : 0x40ffffff);
          canvas.drawCircle(x + 3 * d, rowY + 3 * d, 3 * d, mContentPaint);
          mContentPaint.setColor(0x73ffffff);
          canvas.drawRoundRect(
              x + 10 * d,
              rowY + d,
              x + 10 * d + Math.max(0, width - 10 * d) * (i % 2 == 0 ? .78f : .55f),
              rowY + 5 * d,
              2 * d,
              2 * d,
              mContentPaint);
        }
      }
    }

    @Override
    public void setAlpha(int alpha) {
      mBasePaint.setAlpha(alpha);
      mBorderPaint.setAlpha(alpha);
      mContentPaint.setAlpha(alpha);
      mTextPaint.setAlpha(alpha);
      invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
      mBasePaint.setColorFilter(colorFilter);
      mBorderPaint.setColorFilter(colorFilter);
      mContentPaint.setColorFilter(colorFilter);
      mTextPaint.setColorFilter(colorFilter);
      invalidateSelf();
    }

    @Override
    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
