/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.android.launcher3.R;
import com.android.launcher3.alch3my.recents.Alch3myRecentsPrefs;

/** Two-column selector backed by the existing layout preference. */
public final class Alch3myRecentsLayoutPreference extends Preference
    implements SharedPreferences.OnSharedPreferenceChangeListener {
  @Nullable private LinearLayout mGrid;
  @Nullable private LinearLayout[] mCards;
  @Nullable private ImageView[] mChecks;
  @Nullable private GradientDrawable[] mBackgrounds;
  private String[] mValues;
  private int mAccentColor;

  public Alch3myRecentsLayoutPreference(Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    setLayoutResource(R.layout.alch3my_recents_layout_picker);
    setSelectable(false);
  }

  @Override
  public void onDetached() {
    unbindGrid();
    super.onDetached();
  }

  @Override
  public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
    super.onBindViewHolder(holder);
    bindGrid(holder.itemView);
  }

  void bindGrid(View root) {
    unbindGrid();
    mGrid = root.findViewById(R.id.alch3my_recents_layout_grid);
    Alch3myRecentsPrefs.getPreferences(getContext()).registerOnSharedPreferenceChangeListener(this);
    updateGrid();
  }

  void unbindGrid() {
    Alch3myRecentsPrefs.getPreferences(getContext())
        .unregisterOnSharedPreferenceChangeListener(this);
    mGrid = null;
    mCards = null;
    mChecks = null;
    mBackgrounds = null;
    mValues = null;
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
    if (Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT).equals(key)) {
      updateGrid();
    }
  }

  private void updateGrid() {
    if (mGrid == null) return;
    Context context = getContext();
    if (mCards != null) {
      updateSelection();
      return;
    }
    String[] labels = context.getResources().getStringArray(R.array.alch3my_recents_layout_entries);
    String[] values = context.getResources().getStringArray(R.array.alch3my_recents_layout_values);
    String[] descriptions =
        context.getResources().getStringArray(R.array.alch3my_recents_layout_descriptions);
    TypedValue accent = new TypedValue();
    context.getTheme().resolveAttribute(android.R.attr.colorAccent, accent, true);
    mAccentColor = accent.resourceId == 0 ? accent.data : context.getColor(accent.resourceId);
    mValues = values;
    mCards = new LinearLayout[values.length];
    mChecks = new ImageView[values.length];
    mBackgrounds = new GradientDrawable[values.length];
    mGrid.removeAllViews();
    for (int i = 0; i < values.length && i < labels.length; i += 2) {
      LinearLayout row = new LinearLayout(context);
      row.setOrientation(LinearLayout.HORIZONTAL);
      for (int j = i; j < Math.min(i + 2, values.length) && j < labels.length; j++) {
        String value = values[j];
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setMinimumHeight(dp(128));
        card.setFocusable(true);
        card.setContentDescription(labels[j] + ". " + descriptions[j]);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(20));
        card.setBackground(background);
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(
            new LayoutGlyph(context, j, mAccentColor),
            new LinearLayout.LayoutParams(dp(48), dp(28)));
        header.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        ImageView check = new ImageView(context);
        check.setImageResource(android.R.drawable.checkbox_on_background);
        check.setColorFilter(mAccentColor);
        header.addView(check, new LinearLayout.LayoutParams(dp(20), dp(20)));
        card.addView(header);
        TextView title = new TextView(context);
        title.setText(labels[j]);
        title.setTextAppearance(android.R.style.TextAppearance_Material_Body1);
        title.setMaxLines(1);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(8);
        card.addView(title, titleParams);
        TextView description = new TextView(context);
        description.setText(descriptions[j]);
        description.setTextAppearance(android.R.style.TextAppearance_Material_Caption);
        description.setMaxLines(2);
        description.setMinLines(2);
        card.addView(description);
        card.setOnClickListener(v -> selectLayout(value));
        mCards[j] = card;
        mChecks[j] = check;
        mBackgrounds[j] = background;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1f);
        params.setMarginEnd(dp(6));
        params.bottomMargin = dp(8);
        row.addView(card, params);
      }
      if (row.getChildCount() == 1) {
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
      }
      mGrid.addView(row);
    }
    updateSelection();
  }

  private void updateSelection() {
    String selected =
        Alch3myRecentsPrefs.getString(
            getContext(), Alch3myRecentsPrefs.KEY_LAYOUT, Alch3myRecentsPrefs.LAYOUT_COVERFLOW);
    for (int i = 0; i < mCards.length; i++) {
      if (mCards[i] == null) continue;
      boolean active = mValues[i].equals(selected);
      mCards[i].setSelected(active);
      mCards[i].setStateDescription(
          getContext()
              .getString(
                  active
                      ? R.string.alch3my_recents_selected
                      : R.string.alch3my_recents_not_selected));
      mChecks[i].setVisibility(active ? View.VISIBLE : View.INVISIBLE);
      mBackgrounds[i].setColor(active ? (mAccentColor & 0x00ffffff) | 0x66000000 : 0x1a888888);
      mBackgrounds[i].setStroke(dp(1), active ? mAccentColor : 0x66888888);
    }
  }

  private void selectLayout(String value) {
    ListPreference preference =
        getPreferenceManager()
            .findPreference(Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT));
    if (preference != null && preference.callChangeListener(value)) {
      String current =
          Alch3myRecentsPrefs.getString(
              getContext(), Alch3myRecentsPrefs.KEY_LAYOUT, Alch3myRecentsPrefs.LAYOUT_COVERFLOW);
      if (!current.equals(preference.getValue())) preference.setValue(current);
      preference.setValue(value);
    }
  }

  private int dp(int value) {
    return Math.round(value * getContext().getResources().getDisplayMetrics().density);
  }

  private static final class LayoutGlyph extends View {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int mStyle;
    private final int mColor;

    LayoutGlyph(Context context, int style, int color) {
      super(context);
      mStyle = style;
      mColor = color;
    }

    @Override
    protected void onDraw(Canvas canvas) {
      super.onDraw(canvas);
      float density = getResources().getDisplayMetrics().density;
      float w = 48 * density;
      float h = getHeight();
      float left = Math.max(0, (getWidth() - w) / 2);
      canvas.save();
      canvas.translate(left, 0);
      if (mStyle == 19) {
        for (int i = 0; i < 4; i++) {
          rect(
              canvas,
              w * (0.12f + (i % 2) * 0.4f),
              h * (0.08f + (i / 2) * 0.46f),
              w * 0.32f,
              h * 0.38f,
              i == 0 ? 190 : 75);
        }
      } else {
        boolean vertical =
            mStyle == 3 || mStyle == 8 || mStyle == 9 || mStyle == 16 || mStyle == 18;
        for (int i = -1; i <= 1; i++) {
          float x = w * (vertical ? 0.29f + Math.abs(i) * 0.04f : 0.35f + i * 0.24f);
          float y = h * (vertical ? 0.12f + i * 0.22f : 0.1f + Math.abs(i) * 0.12f);
          float width = w * (vertical ? 0.42f : 0.30f);
          float height = h * (vertical ? 0.68f : 0.8f - Math.abs(i) * 0.18f);
          canvas.save();
          canvas.rotate(
              (mStyle == 6 || mStyle == 7 || mStyle == 15) ? i * 14 : 0,
              x + width / 2,
              y + height / 2);
          rect(canvas, x, y, width, height, i == 0 ? 190 : 70);
          canvas.restore();
        }
      }
      canvas.restore();
    }

    private void rect(Canvas canvas, float x, float y, float w, float h, int alpha) {
      mPaint.setColor(
          Color.argb(alpha, Color.red(mColor), Color.green(mColor), Color.blue(mColor)));
      mPaint.setStyle(Paint.Style.FILL);
      canvas.drawRoundRect(x, y, x + w, y + h, 3, 3, mPaint);
      mPaint.setStyle(Paint.Style.STROKE);
      mPaint.setStrokeWidth(getResources().getDisplayMetrics().density);
      mPaint.setAlpha(220);
      canvas.drawRoundRect(x, y, x + w, y + h, 3, 3, mPaint);
    }
  }
}
