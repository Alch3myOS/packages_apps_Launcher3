/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.graphics.Color;

/** Resolved colors and surface attributes used to render a Recents theme. */
public final class RecentsThemeSpec {
  public final int accentColor;
  public final int surfaceColor;
  public final int textColor;
  public final int scrimColor;
  public final int scrimOpacity;
  public final int blurRadius;
  public final int cornerRadius;
  public final int borderWidth;
  public final int surfaceAlpha;
  public final boolean borderGlow;
  public final int cardElevation;
  public final int taskCornerRadius;
  public final boolean taskIcon;
  public final boolean taskTitle;
  public final boolean taskAnimations;
  public final String layout;
  public final String enterAnim;
  public final float animSpeed;
  public final float bounce;
  public final float depth;
  public final boolean stagger;
  public final boolean zoomOpen;
  public final boolean haptics;
  public final String glassTint;
  public final float glassOpacity;
  public final boolean sheen;
  public final boolean reflection;
  public final float shadowDepth;
  public final float cardScale;
  public final float dim;
  public final boolean aurora;
  public final boolean newestRight;
  public final boolean focusPrevious;
  public final boolean showClearAll;
  public final boolean showAppPreviews;
  public final boolean lowRes;
  public final boolean showRam;
  public final boolean showCpu;
  public final String actionStyle;
  public final String infoStyle;
  public final String infoPlacement;
  public final String actionOrder;
  public final boolean invertSwipe;
  public final boolean appAccentGlow;
  public final boolean velocityTilt;
  public final boolean pullDownClearAll;
  public final boolean quickLayoutSwitcher;

  RecentsThemeSpec(
      int accentColor,
      int surfaceColor,
      int textColor,
      int scrimColor,
      int scrimOpacity,
      int blurRadius,
      int cornerRadius,
      int borderWidth,
      int surfaceAlpha,
      boolean borderGlow,
      int cardElevation,
      int taskCornerRadius,
      boolean taskIcon,
      boolean taskTitle,
      boolean taskAnimations,
      String layout,
      String enterAnim,
      float animSpeed,
      float bounce,
      float depth,
      boolean stagger,
      boolean zoomOpen,
      boolean haptics,
      String glassTint,
      float glassOpacity,
      boolean sheen,
      boolean reflection,
      float shadowDepth,
      float cardScale,
      float dim,
      boolean aurora,
      boolean newestRight,
      boolean focusPrevious,
      boolean showClearAll,
      boolean showAppPreviews,
      boolean lowRes,
      boolean showRam,
      boolean showCpu,
      String actionStyle,
      String infoStyle,
      String infoPlacement,
      String actionOrder,
      boolean invertSwipe,
      boolean appAccentGlow,
      boolean velocityTilt,
      boolean pullDownClearAll,
      boolean quickLayoutSwitcher) {
    this.accentColor = accentColor;
    this.surfaceColor =
        Color.argb(
            surfaceAlpha * 255 / 100,
            Color.red(surfaceColor),
            Color.green(surfaceColor),
            Color.blue(surfaceColor));
    this.textColor = textColor;
    this.scrimColor = scrimColor;
    this.scrimOpacity = scrimOpacity;
    this.blurRadius = blurRadius;
    this.cornerRadius = cornerRadius;
    this.borderWidth = borderWidth;
    this.surfaceAlpha = surfaceAlpha;
    this.borderGlow = borderGlow;
    this.cardElevation = cardElevation;
    this.taskCornerRadius = taskCornerRadius;
    this.taskIcon = taskIcon;
    this.taskTitle = taskTitle;
    this.taskAnimations = taskAnimations;
    this.layout = layout;
    this.enterAnim = enterAnim;
    this.animSpeed = animSpeed;
    this.bounce = bounce;
    this.depth = depth;
    this.stagger = stagger;
    this.zoomOpen = zoomOpen;
    this.haptics = haptics;
    this.glassTint = glassTint;
    this.glassOpacity = glassOpacity;
    this.sheen = sheen;
    this.reflection = reflection;
    this.shadowDepth = shadowDepth;
    this.cardScale = cardScale;
    this.dim = dim;
    this.aurora = aurora;
    this.newestRight = newestRight;
    this.focusPrevious = focusPrevious;
    this.showClearAll = showClearAll;
    this.showAppPreviews = showAppPreviews;
    this.lowRes = lowRes;
    this.showRam = showRam;
    this.showCpu = showCpu;
    this.actionStyle = actionStyle;
    this.infoStyle = infoStyle;
    this.infoPlacement = infoPlacement;
    this.actionOrder = actionOrder;
    this.invertSwipe = invertSwipe;
    this.appAccentGlow = appAccentGlow;
    this.velocityTilt = velocityTilt;
    this.pullDownClearAll = pullDownClearAll;
    this.quickLayoutSwitcher = quickLayoutSwitcher;
  }
}
