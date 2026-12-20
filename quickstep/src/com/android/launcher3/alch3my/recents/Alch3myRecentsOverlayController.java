/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.graphics.Canvas;
import com.android.quickstep.views.MemInfoView;
import com.android.quickstep.views.OverviewActionsView;
import com.android.quickstep.views.RecentsView;
import com.android.quickstep.views.TaskView;

/** Applies Alch3my Recents presentation only while the overview state is active. */
public final class Alch3myRecentsOverlayController {
  private final OverviewActionsView<?> mActionsView;
  private final MemInfoView mMemInfoView;
  private final Alch3myRecentsLayoutEngine mLayoutEngine;
  private boolean mActive;

  public Alch3myRecentsOverlayController(
      OverviewActionsView<?> actionsView, MemInfoView memInfoView, RecentsView<?, ?> recentsView) {
    mActionsView = actionsView;
    mMemInfoView = memInfoView;
    mLayoutEngine = new Alch3myRecentsLayoutEngine(recentsView);
  }

  public void setActive(boolean active) {
    if (mActive == active) {
      if (active && mMemInfoView != null) {
        mMemInfoView.setRecentsActive(true);
      }
      mLayoutEngine.setActive(active);
      return;
    }
    mActive = active;
    mActionsView.setAlch3myRecentsActive(active);
    if (mMemInfoView != null) {
      mMemInfoView.setRecentsActive(active);
    }
    mLayoutEngine.setActive(active);
  }

  public void prepareExit() {
    if (!mActive) return;
    if (mMemInfoView != null) {
      mMemInfoView.setRecentsActive(false);
    }
    mLayoutEngine.prepareExit();
  }

  public boolean isActive() {
    return mActive;
  }

  public void updateLayout() {
    mLayoutEngine.update();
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
}
