/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

final class RecentsGrid {
  private static final int MIN_COLUMNS = 2;
  private static final float MARGIN_DP = 14f;
  private static final float ROW_GAP_DP = 16f;

  private static final float CARD_HEIGHT = 0.5f;

  private static final float PULL = 0.42f;

  private static final float MAX_PULL_DP = 120f;
  private static final float OVER_FLING_DP = 28f;

  private final OverScroller mScroller;
  private final Runnable mOnScroll;
  private final int mTouchSlop;
  private final int mMinVelocity;
  private final int mMaxVelocity;
  private final float mMargin;
  private final float mRowGap;
  private final float mMaxPull;
  private final int mOverFling;

  private int mColumns = MIN_COLUMNS;
  private float mTop;
  private float mCardWidth;
  private float mCardHeight;
  private float mMaxScroll;
  private float mScroll;

  private VelocityTracker mVelocity;
  private long mDownTime = -1;
  private int mPointer;
  private float mDownX;
  private float mDownY;
  private float mLastY;
  private boolean mDragging;

  RecentsGrid(Context context, float density, Runnable onScroll) {
    mScroller = new OverScroller(context);
    mOnScroll = onScroll;
    ViewConfiguration configuration = ViewConfiguration.get(context);
    mTouchSlop = configuration.getScaledTouchSlop();
    mMinVelocity = configuration.getScaledMinimumFlingVelocity();
    mMaxVelocity = configuration.getScaledMaximumFlingVelocity();
    mMargin = MARGIN_DP * density;
    mRowGap = ROW_GAP_DP * density;
    mMaxPull = MAX_PULL_DP * density;
    mOverFling = Math.round(OVER_FLING_DP * density);
  }

  void measure(int width, int height, float top, float bottom, float cardRatio, int cards) {
    mColumns = Math.max(MIN_COLUMNS, Math.round(width * cardRatio / (CARD_HEIGHT * height)));
    mTop = top;
    mCardWidth = (width - mMargin * (mColumns + 1)) / mColumns;
    mCardHeight = mCardWidth * cardRatio;
    int rows = (cards + mColumns - 1) / mColumns;
    float content = rows * (mCardHeight + mRowGap) - mRowGap;
    mMaxScroll = Math.max(0f, content - (height - top - bottom));
    if (!mDragging && mScroller.isFinished() && mScroll > mMaxScroll) springBack();
  }

  float getCardWidth() {
    return mCardWidth;
  }

  float getCardHeight() {
    return mCardHeight;
  }

  int getColumns() {
    return mColumns;
  }

  float centerX(float slot) {
    int from = (int) Math.floor(slot);
    return lerp(columnCenter(from), columnCenter(from + 1), slot - from);
  }

  float centerY(float slot) {
    int from = (int) Math.floor(slot);
    return lerp(rowCenter(from), rowCenter(from + 1), slot - from) - mScroll;
  }

  boolean isShown(float centerY, int height) {
    float half = mCardHeight * 0.5f + mRowGap;
    return centerY + half > 0f && centerY - half < height;
  }

  private float columnCenter(int slot) {
    int column = Math.floorMod(slot, mColumns);
    return mMargin + mCardWidth * 0.5f + column * (mCardWidth + mMargin);
  }

  private float rowCenter(int slot) {
    int row = Math.floorDiv(slot, mColumns);
    return mTop + mCardHeight * 0.5f + row * (mCardHeight + mRowGap);
  }

  void reveal(int slot, int height) {
    stop();
    mScroll = 0f;
    mScroll = clamp(rowCenter(slot) - height * 0.5f, 0f, mMaxScroll);
  }

  private void stop() {
    mScroller.abortAnimation();
    mDragging = false;
    recycleVelocity();
  }

  boolean isDragging() {
    return mDragging;
  }

  boolean tick() {
    if (mDragging || !mScroller.computeScrollOffset()) return false;
    mScroll = mScroller.getCurrY();
    return !mScroller.isFinished();
  }

  boolean onTouch(MotionEvent event) {
    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
      if (event.getDownTime() == mDownTime) return mDragging;
      mDownTime = event.getDownTime();
      recycleVelocity();
      mVelocity = VelocityTracker.obtain();
      mPointer = event.getPointerId(0);
      mDownX = event.getX();
      mDownY = mLastY = event.getY();
      mDragging =
          !mScroller.isFinished()
              && Math.abs(mScroller.getFinalY() - mScroller.getCurrY()) > mTouchSlop;
      mScroller.abortAnimation();
      mVelocity.addMovement(event);
      return mDragging;
    }
    if (mVelocity == null) return false;
    mVelocity.addMovement(event);
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_MOVE:
        int index = event.findPointerIndex(mPointer);
        if (index < 0) return mDragging;
        float y = event.getY(index);
        if (!mDragging) {
          float moved = y - mDownY;
          if (Math.abs(moved) <= mTouchSlop
              || Math.abs(moved) <= Math.abs(event.getX(index) - mDownX)) {
            return false;
          }
          mDragging = true;
          mLastY = mDownY + Math.copySign(mTouchSlop, moved);
        }
        scrollBy(mLastY - y);
        mLastY = y;
        return true;
      case MotionEvent.ACTION_POINTER_UP:
        if (event.getPointerId(event.getActionIndex()) == mPointer) {
          int next = event.getActionIndex() == 0 ? 1 : 0;
          mPointer = event.getPointerId(next);
          mLastY = event.getY(next);
          mDownX = event.getX(next);
          mDownY = mLastY;
        }
        return mDragging;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        boolean dragged = mDragging;
        if (dragged) release(event.getActionMasked() == MotionEvent.ACTION_UP);
        mDragging = false;
        recycleVelocity();
        return dragged;
      default:
        return mDragging;
    }
  }

  private void scrollBy(float delta) {
    if (delta == 0f) return;
    float past = pastTheEnd();
    if (past != 0f && Math.signum(delta) == Math.signum(past)) {
      delta *= PULL * (1f - Math.min(1f, Math.abs(past) / mMaxPull));
    }
    mScroll += delta;
    mOnScroll.run();
  }

  private float pastTheEnd() {
    return mScroll < 0f ? mScroll : Math.max(0f, mScroll - mMaxScroll);
  }

  private void release(boolean fling) {
    mVelocity.computeCurrentVelocity(1000, mMaxVelocity);
    int velocity = Math.round(-mVelocity.getYVelocity(mPointer));
    if (pastTheEnd() != 0f || !fling || Math.abs(velocity) < mMinVelocity) {
      springBack();
      return;
    }
    mScroller.fling(
        0, Math.round(mScroll), 0, velocity, 0, 0, 0, Math.round(mMaxScroll), 0, mOverFling);
    mOnScroll.run();
  }

  private void springBack() {
    if (mScroller.springBack(0, Math.round(mScroll), 0, 0, 0, Math.round(mMaxScroll))) {
      mOnScroll.run();
    }
  }

  private void recycleVelocity() {
    if (mVelocity != null) {
      mVelocity.recycle();
      mVelocity = null;
    }
  }

  private static float lerp(float from, float to, float fraction) {
    return fraction == 0f ? from : from + (to - from) * fraction;
  }

  private static float clamp(float value, float min, float max) {
    return Math.max(min, Math.min(max, value));
  }
}
