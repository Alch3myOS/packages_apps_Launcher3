/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.graphics.Canvas;
import android.view.MotionEvent;
import com.android.quickstep.RemoteTargetGluer.RemoteTargetHandle;
import com.android.quickstep.views.MemInfoView;
import com.android.quickstep.views.OverviewActionsView;
import com.android.quickstep.views.RecentsView;
import com.android.quickstep.views.TaskView;

/** Applies Alch3my Recents presentation only while the overview state is active. */
public final class Alch3myRecentsOverlayController {
  private final OverviewActionsView<?> mActionsView;
  private final MemInfoView mMemInfoView;
  private final Alch3myRecentsLayoutEngine mLayoutEngine;
  private final RecentsConditions mConditions;
  private boolean mActive;
  private boolean mPrepared;

  public Alch3myRecentsOverlayController(
      OverviewActionsView<?> actionsView, MemInfoView memInfoView, RecentsView<?, ?> recentsView) {
    mActionsView = actionsView;
    mMemInfoView = memInfoView;
    mLayoutEngine = new Alch3myRecentsLayoutEngine(recentsView);
    if (memInfoView != null) {
      mLayoutEngine.setInfoView(memInfoView);
      memInfoView.addOnLayoutChangeListener(
          (view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top != oldBottom - oldTop && isInUse()) updateLayout();
          });
    }
    mConditions =
        new RecentsConditions(
            recentsView.getContext(),
            () -> {
              mActionsView.requestAlch3myRestyle();
              mLayoutEngine.requestRestyle();
            });
  }

  public void preparePresentation() {
    if (mActive) {
      return;
    }
    if (mPrepared) {
      mLayoutEngine.preparePresentation();
      return;
    }
    mPrepared = true;
    mActionsView.setAlch3myRecentsActive(true);
    if (mMemInfoView != null) {
      mMemInfoView.setRecentsActive(true);
    }
    mLayoutEngine.preparePresentation();
  }

  public void setActive(boolean active) {
    if (mActive == active) {
      if (active) {
        mPrepared = false;
        if (mMemInfoView != null) {
          mMemInfoView.setRecentsActive(true);
        }
        mLayoutEngine.setActive(true);
      } else if (mPrepared) {
        mPrepared = false;
        mActionsView.setAlch3myRecentsActive(false);
        if (mMemInfoView != null) {
          mMemInfoView.setRecentsActive(false);
        }
        mLayoutEngine.setActive(false);
      }
      return;
    }
    mActive = active;
    mPrepared = false;
    if (active) {
      mConditions.start();
    } else {
      mConditions.stop();
    }
    mActionsView.setAlch3myRecentsActive(active);
    if (mMemInfoView != null) {
      mMemInfoView.setRecentsActive(active);
    }
    mLayoutEngine.setActive(active);
  }

  public void prepareExit() {
    if (!isInUse()) return;
    if (mMemInfoView != null) {
      mMemInfoView.setRecentsActive(false);
    }
    mLayoutEngine.prepareExit();
  }

  public boolean isActive() {
    return mActive;
  }

  public boolean isInUse() {
    return mActive || mPrepared;
  }

  public void updateLayout() {
    mLayoutEngine.requestUpdate();
  }

  public void updateLayoutNow() {
    mLayoutEngine.update();
  }

  public void flushLayout() {
    mLayoutEngine.flushUpdate();
  }

  public void onTaskViewRemoved(TaskView taskView) {
    mLayoutEngine.releaseTaskView(taskView);
  }

  public void onTaskDismissed() {
    mLayoutEngine.onTaskDismissed();
  }

  public boolean aimAtCard(TaskView taskView, RemoteTargetHandle[] windows) {
    return isInUse() && mLayoutEngine.aimAtCard(taskView, windows);
  }

  public boolean followWindow(TaskView taskView) {
    return isInUse() && mLayoutEngine.followWindow(taskView);
  }

  public void onWindowMoved() {
    mLayoutEngine.onWindowMoved();
  }

  public void releaseWindow() {
    mLayoutEngine.releaseWindow();
  }

  public void setCardsCleared(boolean cleared) {
    mLayoutEngine.setCardsCleared(cleared);
  }

  public void drawReflections(Canvas canvas) {
    mLayoutEngine.drawReflections(canvas);
  }

  public void refreshStyle() {
    mLayoutEngine.refreshStyle();
  }

  public boolean startTaskLaunch(TaskView taskView, Runnable launchAction) {
    return mLayoutEngine.startTaskLaunch(taskView, launchAction);
  }

  public void cancelTaskLaunch() {
    mLayoutEngine.cancelTaskLaunch();
  }

  public boolean isTaskLaunchInProgress() {
    return mLayoutEngine.isTaskLaunchInProgress();
  }

  public boolean isSwipeInverted() {
    return mActive && mLayoutEngine.isSwipeInverted();
  }

  public boolean isSwipeVertical() {
    return mActive && mLayoutEngine.isSwipeVertical();
  }

  public boolean isGrid() {
    return mActive && mLayoutEngine.isGrid();
  }

  public boolean onGridTouch(MotionEvent event) {
    return mLayoutEngine.onGridTouch(event);
  }

  public boolean isGridDragging() {
    return mActive && mLayoutEngine.isGridDragging();
  }

  public boolean isGridCardNear(TaskView taskView, int rows) {
    return mLayoutEngine.isGridCardNear(taskView, rows);
  }

  public boolean isPullDownClearAllEnabled() {
    return mActive && mLayoutEngine.isPullDownClearAllEnabled();
  }

  public void setPullDownClearProgress(float progress) {
    mLayoutEngine.setPullDownClearProgress(progress);
  }
}
