/*
 * Copyright (C) 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.quickstep.views;

import android.animation.ObjectAnimator;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.Log;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.IntDef;
import androidx.annotation.Nullable;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Insettable;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.Utilities;
import com.android.launcher3.alch3my.recents.Alch3myRecentsPrefs;
import com.android.launcher3.alch3my.recents.RecentsConditions;
import com.android.launcher3.alch3my.recents.RecentsThemePresets;
import com.android.launcher3.alch3my.recents.RecentsThemeSpec;
import com.android.launcher3.anim.AnimatedFloat;
import com.android.launcher3.display.DisplayController;
import com.android.launcher3.settings.SettingsRecents;
import com.android.launcher3.util.MultiValueAlpha;
import com.android.launcher3.util.NavigationMode;
import com.android.launcher3.util.VibratorWrapper;
import com.android.quickstep.TaskOverlayFactory.OverlayUICallbacks;
import com.android.quickstep.util.LayoutUtils;
import com.android.wm.shell.shared.TypefaceUtils;
import com.android.wm.shell.shared.TypefaceUtils.FontFamily;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * View for showing action buttons in Overview
 */
public class OverviewActionsView<T extends OverlayUICallbacks> extends FrameLayout
        implements OnClickListener, Insettable, SharedPreferences.OnSharedPreferenceChangeListener {
    public static final String TAG = "OverviewActionsView";
    private final Rect mInsets = new Rect();

    /**
     * We need to over-ride here due to liveTile mode, the [OverviewInputConsumer] is added, which
     * consumes all [InputEvent]'s and focus isn't moved correctly.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event);

        View currentFocus = findFocus();
        if (currentFocus == null) return super.dispatchKeyEvent(event);

        View nextFocus = null;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT -> nextFocus = focusSearch(currentFocus,
                    FOCUS_BACKWARD);
            case KeyEvent.KEYCODE_DPAD_RIGHT -> nextFocus = focusSearch(currentFocus,
                    FOCUS_FORWARD);
            case KeyEvent.KEYCODE_TAB -> nextFocus = focusSearch(currentFocus,
                    event.isShiftPressed() ? FOCUS_BACKWARD : FOCUS_FORWARD);
        }

        if (nextFocus != null) {
            return nextFocus.requestFocus();
        }

        return super.dispatchKeyEvent(event);
    }

    @IntDef(flag = true, value = {
            HIDDEN_NON_ZERO_ROTATION,
            HIDDEN_NO_TASKS,
            HIDDEN_NO_RECENTS,
            HIDDEN_SPLIT_SCREEN,
            HIDDEN_SPLIT_SELECT_ACTIVE,
            HIDDEN_ACTIONS_IN_MENU,
            HIDDEN_DESKTOP
    })
    @Retention(RetentionPolicy.SOURCE)
    public @interface ActionsHiddenFlags { }

    public static final int HIDDEN_NON_ZERO_ROTATION = 1 << 0;
    public static final int HIDDEN_NO_TASKS = 1 << 1;
    public static final int HIDDEN_NO_RECENTS = 1 << 2;
    public static final int HIDDEN_SPLIT_SCREEN = 1 << 3;
    public static final int HIDDEN_SPLIT_SELECT_ACTIVE = 1 << 4;
    public static final int HIDDEN_ACTIONS_IN_MENU = 1 << 5;
    public static final int HIDDEN_DESKTOP = 1 << 6;

    @IntDef(flag = true, value = {
            DISABLED_SCROLLING,
            DISABLED_ROTATED,
            DISABLED_NO_THUMBNAIL})
    @Retention(RetentionPolicy.SOURCE)
    public @interface ActionsDisabledFlags { }

    public static final int DISABLED_SCROLLING = 1 << 0;
    public static final int DISABLED_ROTATED = 1 << 1;
    public static final int DISABLED_NO_THUMBNAIL = 1 << 2;

    private static final int INDEX_CONTENT_ALPHA = 0;
    private static final int INDEX_VISIBILITY_ALPHA = 1;
    private static final int INDEX_FULLSCREEN_ALPHA = 2;
    private static final int INDEX_HIDDEN_FLAGS_ALPHA = 3;
    // The alpha on the actions view as a result of the share targets being present
    private static final int INDEX_SHARE_TARGET_ALPHA = 4;
    private static final int INDEX_SCROLL_ALPHA = 5;
    private static final int INDEX_GROUPED_ALPHA = 6;
    private static final int INDEX_3P_LAUNCHER = 7;
    private static final int INDEX_LOCK_PILL_ALPHA = 8;
    private static final int NUM_ALPHAS = 10;

    private static final long LOCK_PILL_ANIM_DURATION = 150;

    public @interface SplitButtonHiddenFlags { }
    public static final int FLAG_SMALL_SCREEN_HIDE_SPLIT = 1 << 0;

    /**
     * Holds an AnimatedFloat for each alpha property, used to set or animate alpha values in
     * {@link #mMultiValueAlphas}.
     */
    private final AnimatedFloat[] mAlphaProperties = new AnimatedFloat[NUM_ALPHAS];

    /** Holds MultiValueAlpha values for all actions bars */
    private final MultiValueAlpha[] mMultiValueAlphas = new MultiValueAlpha[2];
    /** Index used for single-task actions in the mMultiValueAlphas array */
    private static final int ACTIONS_ALPHAS = 0;
    /** Index used for grouped-task actions in the mMultiValueAlphas array */
    private static final int GROUP_ACTIONS_ALPHAS = 1;

    /** Container for the action buttons below a focused, non-split Overview tile. */
    protected LinearLayout mActionButtons;

    private View mScreenshotButton;
    private Button mSplitButton;
    private View mLensButton;
    private View mClearAllButton;
    /**
     * The "save app pair" button. Currently this is the only button that is not contained in
     * mActionButtons, since it is the sole button that appears for a grouped task.
     */
    private Button mSaveAppPairButton;

    @ActionsHiddenFlags
    private int mHiddenFlags;

    @ActionsDisabledFlags
    protected int mDisabledFlags;

    @SplitButtonHiddenFlags
    private int mSplitButtonHiddenFlags;

    @Nullable
    protected T mCallbacks;

    @Nullable
    protected DeviceProfile mDp;
    private final Rect mTaskSize = new Rect();
    private boolean mIsGroupedTask = false;
    private boolean mCanSaveAppPair = false;
    private boolean mAlch3myRecentsActive;
    private boolean mAlch3mySplitEnabled = true;
    private final SparseArray<Float> mActionLabelSizes = new SparseArray<>();
    private static final int INDEX_ALCH3MY_STYLE_ALPHA = 9;
    private Button mLayoutCycleButton;
    private ImageButton mSettingsButton;
    private final List<View> mStockActions = new ArrayList<>();
    @Nullable private Runnable mRestoreClearAllLook;
    private int mSplitIconRes;
    private boolean mRestylePosted;
    private final Runnable mRestyle = () -> {
        mRestylePosted = false;
        updateVisibilities();
    };

    private boolean mScreenshot;
    private boolean mClearAll;
    private boolean mLens;

    private SharedPreferences mPrefs;
    private boolean mPrefsRegistered;

    @Nullable
    private View mLockPillContainer;
    @Nullable
    private TextView mLockPillText;
    private boolean mLockPillShowing = false;
    @Nullable
    private ObjectAnimator mLockPillButtonsAnimator;

    public OverviewActionsView(Context context) {
        this(context, null);
    }

    public OverviewActionsView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OverviewActionsView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr, 0);
        mPrefs = LauncherPrefs.getPrefs(context);
        mScreenshot = LauncherPrefs.RECENTS_SCREENSHOT.get(context);
        mClearAll = LauncherPrefs.RECENTS_CLEAR_ALL.get(context);
        mLens = LauncherPrefs.RECENTS_LENS.get(context);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!mPrefsRegistered) {
            mPrefs.registerOnSharedPreferenceChangeListener(this);
            mPrefsRegistered = true;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        resetLockPill();
        setCallbacks(null);
        clearChildClickListeners();
        if (mPrefsRegistered) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
            mPrefsRegistered = false;
        }
        super.onDetachedFromWindow();
    }

    private void clearChildClickListeners() {
        if (mScreenshotButton != null) mScreenshotButton.setOnClickListener(null);
        if (mSplitButton != null) mSplitButton.setOnClickListener(null);
        View saveAppPair = mSaveAppPairButton;
        if (saveAppPair != null) saveAppPair.setOnClickListener(null);
        if (mClearAllButton != null) mClearAllButton.setOnClickListener(null);
        if (mLensButton != null) mLensButton.setOnClickListener(null);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        // Initialize 2 view containers: one for single tasks, one for grouped tasks.
        // These will take up the same space on the screen and alternate visibility as needed.
        // Currently, the only grouped task action is "save app pairs".
        mActionButtons = findViewById(R.id.action_buttons);
        mSaveAppPairButton = findViewById(R.id.action_save_app_pair);
        mScreenshotButton = findViewById(R.id.action_screenshot);
        mSplitButton = findViewById(R.id.action_split);
        mLensButton = findViewById(R.id.action_lens);
        mClearAllButton = findViewById(R.id.action_clear_all);
        TypefaceUtils.setTypeface(mSaveAppPairButton, FontFamily.GSF_LABEL_LARGE);
        // Initialize a list to hold alphas for mActionButtons and any group action buttons.
        mMultiValueAlphas[ACTIONS_ALPHAS] = new MultiValueAlpha(mActionButtons, NUM_ALPHAS);
        mMultiValueAlphas[GROUP_ACTIONS_ALPHAS] =
                new MultiValueAlpha(mSaveAppPairButton, NUM_ALPHAS);
        Arrays.stream(mMultiValueAlphas).forEach(a -> a.setUpdateVisibility(true));
        // To control alpha simultaneously on mActionButtons and any group action buttons, we set up
        // an AnimatedFloat for each alpha property.
        for (int i = 0; i < NUM_ALPHAS; i++) {
            final int index = i;
            mAlphaProperties[index] = new AnimatedFloat(() -> {
                for (MultiValueAlpha multiValueAlpha : mMultiValueAlphas) {
                    multiValueAlpha.get(index).setValue(mAlphaProperties[index].value);
                }
            }, 1f /* initialValue */);
        }
        mSaveAppPairButton.setOnClickListener(this);

        mLockPillContainer = findViewById(R.id.lock_pill_container);
        mLockPillText = findViewById(R.id.lock_pill_text);

        rememberStockActions();
        createRecallDockControls();

        updateVisibilities();
    }

    private void rememberStockActions() {
        for (int i = 0; i < mActionButtons.getChildCount(); i++) {
            mStockActions.add(mActionButtons.getChildAt(i));
        }
        if (!(mClearAllButton instanceof Button clearAll)) return;
        final Drawable background = clearAll.getBackground();
        final Drawable[] icons = clearAll.getCompoundDrawablesRelative();
        final ColorStateList textColors = clearAll.getTextColors();
        final int start = clearAll.getPaddingStart();
        final int top = clearAll.getPaddingTop();
        final int end = clearAll.getPaddingEnd();
        final int bottom = clearAll.getPaddingBottom();
        final int minHeight = clearAll.getMinHeight();
        mRestoreClearAllLook = () -> {
            clearAll.setBackground(background);
            clearAll.setCompoundDrawablesRelative(icons[0], icons[1], icons[2], icons[3]);
            clearAll.setTextColor(textColors);
            clearAll.setPaddingRelative(start, top, end, bottom);
            clearAll.setMinHeight(minHeight);
        };
    }

    private void createRecallDockControls() {
        float density = getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams labelParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        labelParams.setMarginEnd(Math.round(4 * density));
        mLayoutCycleButton = new Button(getContext());
        mLayoutCycleButton.setAllCaps(false);
        mLayoutCycleButton.setMinWidth(0);
        mLayoutCycleButton.setMinimumWidth(0);
        mLayoutCycleButton.setPadding(
                Math.round(18 * density), Math.round(8 * density),
                Math.round(18 * density), Math.round(8 * density));
        mLayoutCycleButton.setLayoutParams(labelParams);
        mLayoutCycleButton.setContentDescription(
                getContext().getText(R.string.alch3my_recents_cycle_layout));
        mLayoutCycleButton.setOnClickListener(
                v -> {
                    VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
                    Alch3myRecentsPrefs.getPreferences(getContext())
                            .edit()
                            .putString(
                                    Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT),
                                    Alch3myRecentsPrefs.nextLayout(getContext()))
                            .apply();
                });
        mLayoutCycleButton.setOnLongClickListener(
                v -> {
                    showLayoutPickerPopup(v);
                    return true;
                });

        LinearLayout.LayoutParams settingsParams =
                new LinearLayout.LayoutParams(Math.round(40 * density), Math.round(40 * density));
        settingsParams.setMarginStart(Math.round(4 * density));
        mSettingsButton = new ImageButton(getContext());
        mSettingsButton.setPadding(0, 0, 0, 0);
        mSettingsButton.setLayoutParams(settingsParams);
        mSettingsButton.setScaleType(ImageView.ScaleType.CENTER);
        mSettingsButton.setImageResource(R.drawable.ic_alch3my_recents_settings);
        mSettingsButton.setContentDescription(
                getContext().getText(R.string.alch3my_recents_open_settings));
        mSettingsButton.setOnClickListener(
                v -> {
                    VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
                    getContext()
                            .startActivity(
                                    new Intent(getContext(), SettingsRecents.class)
                                            .setAction(Alch3myRecentsPrefs.ACTION_OPEN_RECENTS_OVERLAY)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                });
    }

    private void showLayoutPickerPopup(View anchor) {
        VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
        String[] entries = getResources().getStringArray(R.array.alch3my_recents_layout_entries);
        String[] values = getResources().getStringArray(R.array.alch3my_recents_layout_values);
        String current =
                Alch3myRecentsPrefs.getString(
                        getContext(), Alch3myRecentsPrefs.KEY_LAYOUT, Alch3myRecentsPrefs.LAYOUT_COVERFLOW);
        PopupMenu popup = new PopupMenu(getContext(), anchor);
        int count = Math.min(entries.length, values.length);
        for (int i = 0; i < count; i++) {
            String label = values[i].equals(current) ? "\u2713 " + entries[i] : entries[i];
            popup.getMenu().add(0, i, i, label);
        }
        popup.setOnMenuItemClickListener(
                item -> {
                    int index = item.getItemId();
                    if (index >= 0 && index < count) {
                        VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
                        Alch3myRecentsPrefs.getPreferences(getContext())
                                .edit()
                                .putString(
                                        Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT),
                                        values[index])
                                .apply();
                        return true;
                    }
                    return false;
                });
        popup.show();
    }

    public void showLockPill(boolean isCurrentlyLocked) {
        if (mLockPillContainer == null || mLockPillShowing) return;
        mLockPillShowing = true;
        if (mLockPillText != null) {
            mLockPillText.setText(isCurrentlyLocked ? R.string.unlock_app : R.string.lock_app);
        }
        mLockPillContainer.animate().cancel();
        mLockPillContainer.setAlpha(0f);
        mLockPillContainer.setVisibility(VISIBLE);
        mLockPillContainer.animate().alpha(1f).setDuration(LOCK_PILL_ANIM_DURATION).start();
        animateLockPillButtonsAlpha(0f);
    }

    public void hideLockPill() {
        if (mLockPillContainer == null || !mLockPillShowing) return;
        mLockPillShowing = false;
        View pill = mLockPillContainer;
        pill.animate().cancel();
        // withEndAction is not run when cancelled, so a quick re-show can't be hidden by it.
        pill.animate().alpha(0f).setDuration(LOCK_PILL_ANIM_DURATION)
                .withEndAction(() -> pill.setVisibility(GONE)).start();
        animateLockPillButtonsAlpha(1f);
    }

    private void resetLockPill() {
        mLockPillShowing = false;
        if (mLockPillButtonsAnimator != null) {
            mLockPillButtonsAnimator.cancel();
            mLockPillButtonsAnimator = null;
        }
        mAlphaProperties[INDEX_LOCK_PILL_ALPHA].updateValue(1f);
        if (mLockPillContainer != null) {
            mLockPillContainer.animate().cancel();
            mLockPillContainer.setVisibility(GONE);
        }
    }

    private void animateLockPillButtonsAlpha(float target) {
        if (mLockPillButtonsAnimator != null) {
            mLockPillButtonsAnimator.cancel();
        }
        mLockPillButtonsAnimator = ObjectAnimator.ofFloat(
                mAlphaProperties[INDEX_LOCK_PILL_ALPHA], AnimatedFloat.VALUE, target);
        mLockPillButtonsAnimator.setDuration(LOCK_PILL_ANIM_DURATION);
        mLockPillButtonsAnimator.start();
    }

    private void updateVisibilities() {
        // The screenshot button is implemented as a Button in launcher3 and NexusLauncher, but is
        // an ImageButton in go launcher (does not share a common class with Button). Take care when
        // casting this.
        for (View button : mStockActions) {
            button.setOnClickListener(this);
        }
        boolean showScreenshot = mScreenshot;
        boolean showClearAll = mClearAll;
        boolean showLens = mLens;
        if (mAlch3myRecentsActive) {
            Context context = getContext();
            showScreenshot = Alch3myRecentsPrefs.getBoolean(
                    context, Alch3myRecentsPrefs.KEY_ACTION_SCREENSHOT, false);
            showClearAll = Alch3myRecentsPrefs.getBoolean(
                    context, Alch3myRecentsPrefs.KEY_ACTION_CLEAR_ALL, true)
                    && Alch3myRecentsPrefs.getBoolean(
                            context, Alch3myRecentsPrefs.KEY_SHOW_CLEAR_ALL, true);
            showLens = Alch3myRecentsPrefs.getBoolean(
                    context, Alch3myRecentsPrefs.KEY_ACTION_LENS, false);
            mAlch3mySplitEnabled = Alch3myRecentsPrefs.getBoolean(
                    context, Alch3myRecentsPrefs.KEY_ACTION_SPLIT, false);
        }
        boolean iconsOnly = mAlch3myRecentsActive && isIconOnlyStyle();
        if (mScreenshotButton != null) {
            mScreenshotButton.setVisibility(showScreenshot ? VISIBLE : GONE);
            updateActionLabel(mScreenshotButton, iconsOnly, false);
        }
        if (mSplitButton != null) {
            updateSplitButtonHiddenFlags(0, false);
            updateActionLabel(mSplitButton, iconsOnly, true);
        }
        if (mClearAllButton != null) {
            mClearAllButton.setVisibility(showClearAll ? VISIBLE : GONE);
            updateActionLabel(mClearAllButton, iconsOnly, false);
        }
        if (mLensButton != null) {
            mLensButton.setVisibility(
                    showLens && Utilities.isGSAEnabled(getContext()) ? VISIBLE : GONE);
            updateActionLabel(mLensButton, iconsOnly, false);
        }
        updateActionOrder();
        applyAlch3myStyle();
    }

    private void updateActionOrder() {
        List<View> actions = mAlch3myRecentsActive ? getDockActions() : mStockActions;
        boolean same = mActionButtons.getChildCount() == actions.size();
        for (int i = 0; same && i < actions.size(); i++) {
            same = mActionButtons.getChildAt(i) == actions.get(i);
        }
        if (same) return;
        mActionButtons.removeAllViews();
        actions.forEach(mActionButtons::addView);
    }

    private List<View> getDockActions() {
        List<View> actions = new ArrayList<>();
        String style = Alch3myRecentsPrefs.getString(getContext(),
                Alch3myRecentsPrefs.KEY_ACTION_STYLE, Alch3myRecentsPrefs.ACTION_FROSTED);
        if (!Alch3myRecentsPrefs.ACTION_HIDDEN.equals(style) && Alch3myRecentsPrefs.getBoolean(
                getContext(), Alch3myRecentsPrefs.KEY_QUICK_LAYOUT_SWITCHER, true)
                && !RecentsConditions.isScreenReaderOn(getContext())) {
            updateLayoutCycleLabel();
            actions.add(mLayoutCycleButton);
        }
        String order = Alch3myRecentsPrefs.getString(getContext(),
                Alch3myRecentsPrefs.KEY_ACTION_ORDER, "clear_all,screenshot,split,lens");
        for (String action : (order + ",screenshot,split,lens,clear_all").split(",")) {
            View button = switch (action.trim()) {
                case "clear_all" -> mClearAllButton;
                case "screenshot" -> mScreenshotButton;
                case "split" -> mSplitButton;
                case "lens" -> mLensButton;
                default -> null;
            };
            if (button != null && !actions.contains(button)) actions.add(button);
        }
        if (Alch3myRecentsPrefs.ACTION_FROSTED.equals(style)) {
            actions.add(mSettingsButton);
        }
        return actions;
    }

    private void updateLayoutCycleLabel() {
        if (mLayoutCycleButton == null) return;
        mLayoutCycleButton.setText(
                layoutLabel(
                        Alch3myRecentsPrefs.getString(
                                getContext(),
                                Alch3myRecentsPrefs.KEY_LAYOUT,
                                Alch3myRecentsPrefs.LAYOUT_COVERFLOW)));
    }

    private String layoutLabel(String layout) {
        return Alch3myRecentsPrefs.layoutLabel(getContext(), layout);
    }

    public void setAlch3myRecentsActive(boolean active) {
        if (mAlch3myRecentsActive == active) return;
        mAlch3myRecentsActive = active;
        updateHiddenFlags(
                HIDDEN_ACTIONS_IN_MENU,
                !active && mDp != null && mDp.getDeviceProperties().isLargeScreen());
        updateVisibilities();
    }

    private boolean isIconOnlyStyle() {
        return Alch3myRecentsPrefs.ACTION_ICON_PILL.equals(
                Alch3myRecentsPrefs.getString(
                        getContext(),
                        Alch3myRecentsPrefs.KEY_ACTION_STYLE,
                        Alch3myRecentsPrefs.ACTION_FROSTED));
    }

    private void updateActionLabel(View view, boolean hideLabel, boolean splitButton) {
        if (!(view instanceof TextView)) return;
        TextView button = (TextView) view;
        if (mActionLabelSizes.indexOfKey(view.getId()) < 0) {
            mActionLabelSizes.put(view.getId(), button.getTextSize());
            if (button.getContentDescription() == null) {
                button.setContentDescription(button.getText());
            }
        }
        if (hideLabel) {
            button.setTextSize(TypedValue.COMPLEX_UNIT_PX, 0);
            if (splitButton) {
                android.graphics.drawable.Drawable icon =
                        getContext().getDrawable(R.drawable.ic_alch3my_recents_split);
                icon.setTint(RecentsThemePresets.resolve(getContext()).accentColor);
                button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
            }
        } else {
            button.setTextSize(TypedValue.COMPLEX_UNIT_PX, mActionLabelSizes.get(view.getId()));
            if (splitButton && mSplitIconRes != 0) {
                button.setCompoundDrawablesRelativeWithIntrinsicBounds(mSplitIconRes, 0, 0, 0);
            }
        }
    }

    private void applyAlch3myStyle() {
        if (mActionButtons == null) return;
        String style =
                Alch3myRecentsPrefs.getString(
                        getContext(), Alch3myRecentsPrefs.KEY_ACTION_STYLE, Alch3myRecentsPrefs.ACTION_FROSTED);
        boolean active = mAlch3myRecentsActive;
        boolean hidden = active && Alch3myRecentsPrefs.ACTION_HIDDEN.equals(style);
        mMultiValueAlphas[ACTIONS_ALPHAS].get(INDEX_ALCH3MY_STYLE_ALPHA).setValue(hidden ? 0f : 1f);
        mMultiValueAlphas[GROUP_ACTIONS_ALPHAS]
                .get(INDEX_ALCH3MY_STYLE_ALPHA)
                .setValue(hidden ? 0f : 1f);
        float density = getResources().getDisplayMetrics().density;
        if (!active || Alch3myRecentsPrefs.ACTION_CLASSIC.equals(style)) {
            mActionButtons.setBackground(null);
            mActionButtons.setElevation(0f);
            mActionButtons.setPadding(0, 0, 0, 0);
            if (mRestoreClearAllLook != null) mRestoreClearAllLook.run();
            if (active && mLayoutCycleButton != null) {
                GradientDrawable layoutPill = new GradientDrawable();
                layoutPill.setColor(android.graphics.Color.argb(148, 18, 22, 30));
                layoutPill.setStroke(Math.max(1, Math.round(density)), android.graphics.Color.argb(90, 255, 255, 255));
                layoutPill.setCornerRadius(128 * density);
                mLayoutCycleButton.setBackground(layoutPill);
                mLayoutCycleButton.setTextColor(android.graphics.Color.WHITE);
                mLayoutCycleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                mLayoutCycleButton.setMinHeight(Math.round(38 * density));
            }
            return;
        }

        RecentsThemeSpec theme = RecentsThemePresets.resolve(getContext());
        int radiusDp = Alch3myRecentsPrefs.ACTION_ICON_PILL.equals(style) ? 128 : theme.cornerRadius;
        GradientDrawable dock =
                new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[] {
                            android.graphics.Color.argb(
                                    Math.round(0.18f * theme.glassOpacity * 255f), 255, 255, 255),
                            android.graphics.Color.argb(148, 11, 14, 20)
                        });
        dock.setCornerRadius(radiusDp * density);
        if (theme.borderWidth > 0) {
            dock.setStroke(
                    Math.max(1, Math.round(theme.borderWidth * density)),
                    android.graphics.Color.argb(114, 255, 255, 255));
        }
        mActionButtons.setBackground(dock);
        mActionButtons.setElevation(0f);
        mActionButtons.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int dockPadding = Math.round(6 * density);
        mActionButtons.setPadding(dockPadding, dockPadding, dockPadding, dockPadding);
        if (mLayoutCycleButton != null) {
            GradientDrawable layoutPill = new GradientDrawable();
            layoutPill.setColor(android.graphics.Color.argb(36, 255, 255, 255));
            layoutPill.setCornerRadius(128 * density);
            mLayoutCycleButton.setBackground(layoutPill);
            mLayoutCycleButton.setTextColor(android.graphics.Color.WHITE);
            mLayoutCycleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            mLayoutCycleButton.setMinHeight(Math.round(38 * density));
        }
        if (mSettingsButton != null) {
            GradientDrawable settingsPill = new GradientDrawable();
            settingsPill.setColor(android.graphics.Color.argb(20, 255, 255, 255));
            settingsPill.setCornerRadius(128 * density);
            mSettingsButton.setBackground(settingsPill);
            mSettingsButton.setImageTintList(
                    ColorStateList.valueOf(android.graphics.Color.WHITE));
        }
        View clearAll = mClearAllButton;
        if (clearAll != null && Alch3myRecentsPrefs.ACTION_SPLIT_PILL.equals(style)) {
            GradientDrawable clearAllPill = new GradientDrawable();
            clearAllPill.setColor(theme.accentColor);
            clearAllPill.setCornerRadius(128 * density);
            clearAll.setBackground(clearAllPill);
        } else if (clearAll != null && clearAll instanceof TextView) {
            GradientDrawable clearAllPill = new GradientDrawable();
            clearAllPill.setColor(android.graphics.Color.argb(31, 255, 255, 255));
            clearAllPill.setCornerRadius(128 * density);
            clearAll.setBackground(clearAllPill);
            clearAll.setPadding(Math.round(16 * density), 0, Math.round(16 * density), 0);
            TextView clearAllButton = (TextView) clearAll;
            clearAllButton.setTextColor(android.graphics.Color.WHITE);
            clearAllButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            clearAllButton.setCompoundDrawablesRelative(null, null, null, null);
            clearAllButton.setMinHeight(Math.round(38 * density));
        }
    }

    /**
     * Set listener for callbacks on action button taps.
     *
     * @param callbacks for callbacks, or {@code null} to clear the listener.
     */
    public void setCallbacks(@Nullable T callbacks) {
        mCallbacks = callbacks;
    }

    @Override
    public void onClick(View view) {
        if (mCallbacks == null) {
            return;
        }
        final int id = view.getId();
        if (id == R.id.action_screenshot) {
            VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
            mCallbacks.onScreenshot();
        } else if (id == R.id.action_split) {
            VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
            mCallbacks.onSplit();
        } else if (id == R.id.action_save_app_pair) {
            VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
            mCallbacks.onSaveAppPair();
        } else if (id == R.id.action_clear_all) {
            VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
            mCallbacks.onClearAllTasksRequested();
        } else if (id == R.id.action_lens) {
            VibratorWrapper.INSTANCE.get(getContext()).vibrate(VibratorWrapper.EFFECT_CLICK);
            mCallbacks.onLens();
        }
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateVerticalMargin(DisplayController.getNavigationMode(getContext()));
    }

    @Override
    public void setInsets(Rect insets) {
        mInsets.set(insets);
        updateVerticalMargin(DisplayController.getNavigationMode(getContext()));
        updatePadding();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (LauncherPrefs.RECENTS_SCREENSHOT.getSharedPrefKey().equals(key)) {
            mScreenshot = prefs.getBoolean(key, true);
        } else if (LauncherPrefs.RECENTS_CLEAR_ALL.getSharedPrefKey().equals(key)) {
            mClearAll = prefs.getBoolean(key, true);
        } else if (LauncherPrefs.RECENTS_LENS.getSharedPrefKey().equals(key)) {
            mLens = prefs.getBoolean(key, false);
        } else if (!mAlch3myRecentsActive || !Alch3myRecentsPrefs.isRecentsKey(key)) {
            return;
        }
        requestAlch3myRestyle();
    }

    public void requestAlch3myRestyle() {
        if (mRestylePosted) return;
        mRestylePosted = true;
        post(mRestyle);
    }

    public void updateHiddenFlags(@ActionsHiddenFlags int visibilityFlags, boolean enable) {
        if (enable) {
            mHiddenFlags |= visibilityFlags;
        } else {
            mHiddenFlags &= ~visibilityFlags;
        }
        boolean isHidden = mHiddenFlags != 0;
        mAlphaProperties[INDEX_HIDDEN_FLAGS_ALPHA].updateValue(isHidden ? 0 : 1);
    }

    /**
     * Updates the proper disabled flag to indicate whether OverviewActionsView should be enabled.
     * Ignores DISABLED_ROTATED flag for determining enabled. Flag is used to enable/disable
     * buttons individually, currently done for select button in subclass.
     *
     * @param disabledFlags The flag to update.
     * @param enable        Whether to enable the disable flag: True will cause view to be disabled.
     */
    public void updateDisabledFlags(@ActionsDisabledFlags int disabledFlags, boolean enable) {
        if (enable) {
            mDisabledFlags |= disabledFlags;
        } else {
            mDisabledFlags &= ~disabledFlags;
        }
        boolean isEnabled = (mDisabledFlags & ~DISABLED_ROTATED) == 0;
        LayoutUtils.setViewEnabled(this, isEnabled);
    }

    /**
     * Updates a batch of flags to hide and show actions buttons when a grouped task (split screen)
     * is focused.
     * @param isGroupedTask True if the focused task is a grouped task.
     * @param canSaveAppPair True if the focused task is a grouped task and can be saved as an app
     *                      pair.
     */
    public void updateForGroupedTask(boolean isGroupedTask, boolean canSaveAppPair) {
        Log.d(TAG, "updateForGroupedTask() called with: isGroupedTask = [" + isGroupedTask
                + "], canSaveAppPair = [" + canSaveAppPair + "]");
        mIsGroupedTask = isGroupedTask;
        mCanSaveAppPair = canSaveAppPair;
        updateActionButtonsVisibility();
    }

    /**
     * Updates a batch of flags to hide and show actions buttons for tablet/non tablet case.
     */
    private void updateForIsTablet() {
        assert mDp != null;
        // Update flags to see if split button should be hidden.
        updateSplitButtonHiddenFlags(FLAG_SMALL_SCREEN_HIDE_SPLIT,
                !mDp.getDeviceProperties().isLargeScreen() ||
                getContext().getSystemService(ActivityManager.class).isLowRamDevice());
        updateActionButtonsVisibility();
    }

    private void updateActionButtonsVisibility() {
        if (mDp == null) {
            return;
        }
        boolean showSingleTaskActions = !mIsGroupedTask;
        boolean showGroupActions = mIsGroupedTask && mDp.getDeviceProperties().isLargeScreen()
                && mCanSaveAppPair
                && !getContext().getSystemService(ActivityManager.class).isLowRamDevice();
        Log.d(TAG, "updateActionButtonsVisibility() called: showSingleTaskActions = ["
                + showSingleTaskActions + "], showGroupActions = [" + showGroupActions + "]");
        getActionsAlphas().get(INDEX_GROUPED_ALPHA).setValue(showSingleTaskActions ? 1 : 0);
        getGroupActionsAlphas().get(INDEX_GROUPED_ALPHA).setValue(showGroupActions ? 1 : 0);
    }

    /**
     * Updates flags to hide and show actions buttons for 1p/3p launchers.
     */
    public void updateFor3pLauncher(boolean is3pLauncher) {
        getGroupActionsAlphas().get(INDEX_3P_LAUNCHER).setValue(is3pLauncher ? 0 : 1);
    }

    private MultiValueAlpha getActionsAlphas() {
        return mMultiValueAlphas[ACTIONS_ALPHAS];
    }

    private MultiValueAlpha getGroupActionsAlphas() {
        return mMultiValueAlphas[GROUP_ACTIONS_ALPHAS];
    }

    /**
     * Updates the proper flags to indicate whether the "Split screen" button should be hidden.
     *
     * @param flag   The flag to update.
     * @param enable Whether to enable the hidden flag: True will cause view to be hidden.
     */
    void updateSplitButtonHiddenFlags(@SplitButtonHiddenFlags int flag,
            boolean enable) {
        if (mSplitButton == null) return;
        if (enable) {
            mSplitButtonHiddenFlags |= flag;
        } else {
            mSplitButtonHiddenFlags &= ~flag;
        }
        boolean visible = mAlch3myRecentsActive
                ? mAlch3mySplitEnabled && !getContext().getSystemService(
                        ActivityManager.class).isLowRamDevice()
                : mSplitButtonHiddenFlags == 0;
        int desiredVisibility = visible ? VISIBLE : GONE;
        if (mSplitButton.getVisibility() != desiredVisibility) {
            mSplitButton.setVisibility(desiredVisibility);
            mActionButtons.requestLayout();
        }
    }

    public AnimatedFloat getContentAlpha() {
        return mAlphaProperties[INDEX_CONTENT_ALPHA];
    }

    public AnimatedFloat getVisibilityAlpha() {
        return mAlphaProperties[INDEX_VISIBILITY_ALPHA];
    }

    public AnimatedFloat getFullscreenAlpha() {
        return mAlphaProperties[INDEX_FULLSCREEN_ALPHA];
    }

    public AnimatedFloat getShareTargetAlpha() {
        return mAlphaProperties[INDEX_SHARE_TARGET_ALPHA];
    }

    public AnimatedFloat getIndexScrollAlpha() {
        return mAlphaProperties[INDEX_SCROLL_ALPHA];
    }

    /**
     * Returns the visibility of the overview actions buttons.
     */
    public boolean areActionsButtonsVisible() {
        return mActionButtons.getVisibility() == View.VISIBLE
                || mSaveAppPairButton.getVisibility() == View.VISIBLE;
    }

    /**
     * Offsets OverviewActionsView horizontal position based on 3 button nav container in taskbar.
     */
    private void updatePadding() {
        // If taskbar is in overview, overview action has dedicated space above nav buttons
        setPadding(mInsets.left, 0, mInsets.right, 0);
    }

    /** Updates vertical margins for different navigation mode or configuration changes. */
    public void updateVerticalMargin(NavigationMode mode) {
        updateActionBarPosition(mActionButtons);
        updateActionBarPosition(mSaveAppPairButton);
        if (mLockPillContainer != null) {
            updateActionBarPosition(mLockPillContainer);
        }
    }

    /** Positions actions buttons according to device settings and insets. */
    private void updateActionBarPosition(View actionBar) {
        if (mDp == null) {
            return;
        }

        LayoutParams actionParams = (LayoutParams) actionBar.getLayoutParams();
        actionParams.setMargins(
                actionParams.leftMargin, mDp.getOverviewProfile().getActionsTopMarginPx(),
                actionParams.rightMargin, getBottomMargin());
    }

    private int getBottomMargin() {
        if (mDp == null) {
            return 0;
        }

        if (mDp.getDeviceProperties().isLargeScreen()) {
            int modalTaskbarHeight = mDp.getTaskbarProfile().isTransientTaskbar()
                    ? mDp.getTaskbarProfile().getStashedTaskbarHeight()
                    : mDp.getTaskbarProfile().getHeight();
            return modalTaskbarHeight + mDp.getOverviewProfile().getActionsTopMarginPx();
        }

        // Align to bottom of task Rect.
        return mDp.getDeviceProperties().getHeightPx()
                - mTaskSize.bottom
                - mDp.getOverviewProfile().getActionsTopMarginPx()
                - mDp.getOverviewProfile().getActionsHeight();
    }

    /**
     * Updates device profile and task size for this view to draw with.
     */
    public void updateDimension(DeviceProfile dp, Rect taskSize) {
        mDp = dp;
        mTaskSize.set(taskSize);
        updateVerticalMargin(DisplayController.getNavigationMode(getContext()));
        updateForIsTablet();

        requestLayout();

        int splitIconRes = dp.getSysuiProfile().isLeftRightSplit()
                ? R.drawable.ic_split_horizontal
                : R.drawable.ic_split_vertical;
        mSplitIconRes = splitIconRes;
        if (mSplitButton != null) {
            mSplitButton.setCompoundDrawablesRelativeWithIntrinsicBounds(splitIconRes, 0, 0, 0);
        }

        int appPairIconRes = dp.getSysuiProfile().isLeftRightSplit()
                ? R.drawable.ic_save_app_pair_left_right
                : R.drawable.ic_save_app_pair_up_down;
        if (mSaveAppPairButton != null) {
            mSaveAppPairButton.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    appPairIconRes, 0, 0, 0);
        }
    }
}
