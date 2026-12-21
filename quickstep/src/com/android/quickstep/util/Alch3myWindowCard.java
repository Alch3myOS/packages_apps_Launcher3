/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.quickstep.util;

import android.graphics.Matrix;
import android.graphics.RectF;

import androidx.annotation.NonNull;

final class Alch3myWindowCard {
    private final RectF mBounds = new RectF();
    private final RectF mStockBounds = new RectF();
    private final RectF mCardCrop = new RectF();
    private final Matrix mWindowToPreview = new Matrix();
    private final Matrix mTarget = new Matrix();
    private final Matrix mPlace = new Matrix();
    private final float[] mFrom = new float[9];
    private final float[] mTo = new float[9];
    private int mPreviewWidth;
    private int mPreviewHeight;
    private float mPreviewRadius;
    private boolean mIsPreview;

    void setPreview(@NonNull RectF bounds, int width, int height, float radius) {
        mIsPreview = true;
        mBounds.set(bounds);
        mPreviewWidth = width;
        mPreviewHeight = height;
        mPreviewRadius = radius;
    }

    void setSplit(@NonNull RectF stock, @NonNull RectF card) {
        mIsPreview = false;
        mStockBounds.set(stock);
        mBounds.set(card);
    }

    boolean isPreview() {
        return mIsPreview;
    }

    int getPreviewWidth() {
        return mPreviewWidth;
    }

    int getPreviewHeight() {
        return mPreviewHeight;
    }

    void setWindowToPreview(@NonNull Matrix windowToPreview) {
        mWindowToPreview.set(windowToPreview);
        mCardCrop.set(0, 0, mPreviewWidth, mPreviewHeight);
        windowToPreview.invert(mPlace);
        mPlace.mapRect(mCardCrop);
    }

    void place(@NonNull Matrix window, float progress) {
        if (progress <= 0f) return;
        if (mIsPreview) {
            mTarget.set(mWindowToPreview);
            mTarget.postScale(mBounds.width() / mPreviewWidth, mBounds.height() / mPreviewHeight);
            mTarget.postTranslate(mBounds.left, mBounds.top);
        } else {
            mTarget.set(window);
            mPlace.setRectToRect(mStockBounds, mBounds, Matrix.ScaleToFit.FILL);
            mTarget.postConcat(mPlace);
        }
        if (progress >= 1f) {
            window.set(mTarget);
            return;
        }
        window.getValues(mFrom);
        mTarget.getValues(mTo);
        for (int i = 0; i < mFrom.length; i++) {
            mFrom[i] = lerp(mFrom[i], mTo[i], progress);
        }
        window.setValues(mFrom);
    }

    void crop(@NonNull RectF crop, float progress) {
        if (progress <= 0f || !mIsPreview) return;
        progress = Math.min(progress, 1f);
        crop.set(
                lerp(crop.left, mCardCrop.left, progress),
                lerp(crop.top, mCardCrop.top, progress),
                lerp(crop.right, mCardCrop.right, progress),
                lerp(crop.bottom, mCardCrop.bottom, progress));
    }

    float getCornerRadius(float radius, float progress) {
        if (progress <= 0f || !mIsPreview) return radius;
        float scale = mWindowToPreview.mapRadius(1f);
        return scale <= 0f ? radius : lerp(radius, mPreviewRadius / scale, Math.min(progress, 1f));
    }

    private static float lerp(float from, float to, float progress) {
        return from + (to - from) * progress;
    }
}
