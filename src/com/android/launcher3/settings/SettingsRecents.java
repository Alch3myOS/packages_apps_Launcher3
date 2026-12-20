/*
 * Copyright (C) 2015 The Android Open Source Project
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

package com.android.launcher3.settings;

import static androidx.preference.PreferenceFragmentCompat.ARG_PREFERENCE_ROOT;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceFragmentCompat.OnPreferenceStartFragmentCallback;
import androidx.preference.PreferenceFragmentCompat.OnPreferenceStartScreenCallback;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroup.PreferencePositionCallback;
import androidx.preference.PreferenceScreen;
import androidx.recyclerview.widget.RecyclerView;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherFiles;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.alch3my.recents.Alch3myRecentsPrefs;
import com.android.launcher3.display.DisplayController;
import com.android.launcher3.display.LauncherDisplayInfo;
import com.android.launcher3.util.VibratorWrapper;
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

/** Settings activity for Launcher. */
public class SettingsRecents extends CollapsingToolbarBaseActivity
    implements OnPreferenceStartFragmentCallback,
        OnPreferenceStartScreenCallback,
        SharedPreferences.OnSharedPreferenceChangeListener {

  public static final String EXTRA_FRAGMENT_ARGS = ":settings:fragment_args";

  // Intent extra to indicate the pref-key to highlighted when opening the settings activity
  public static final String EXTRA_FRAGMENT_HIGHLIGHT_KEY = ":settings:fragment_args_key";
  // Intent extra to indicate the pref-key of the root screen when opening the settings activity
  public static final String EXTRA_FRAGMENT_ROOT_KEY = ARG_PREFERENCE_ROOT;

  private static final int DELAY_HIGHLIGHT_DURATION_MILLIS = 600;
  public static final String SAVE_HIGHLIGHTED_KEY = "android:preference_highlighted";

  private static final String RECENTS_SCROLL_VIBRATE_PREF = "pref_recents_scroll_vibrate";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.settings_activity);

    Intent intent = getIntent();

    if (savedInstanceState == null) {
      Bundle args = intent.getBundleExtra(EXTRA_FRAGMENT_ARGS);
      if (args == null) {
        args = new Bundle();
      }
      if (Alch3myRecentsPrefs.ACTION_OPEN_RECENTS_OVERLAY.equals(intent.getAction())) {
        args.putString(EXTRA_FRAGMENT_ROOT_KEY, getString(Alch3myRecentsPrefs.KEY_SCREEN));
      }

      String highlight = intent.getStringExtra(EXTRA_FRAGMENT_HIGHLIGHT_KEY);
      if (!TextUtils.isEmpty(highlight)) {
        args.putString(EXTRA_FRAGMENT_HIGHLIGHT_KEY, highlight);
      }
      String root = intent.getStringExtra(EXTRA_FRAGMENT_ROOT_KEY);
      if (!TextUtils.isEmpty(root)) {
        args.putString(EXTRA_FRAGMENT_ROOT_KEY, root);
      }
      if (TextUtils.isEmpty(args.getString(EXTRA_FRAGMENT_ROOT_KEY))
          && TextUtils.isEmpty(args.getString(EXTRA_FRAGMENT_HIGHLIGHT_KEY))) {
        args.putString(EXTRA_FRAGMENT_ROOT_KEY, getString(Alch3myRecentsPrefs.KEY_SCREEN));
      }

      final FragmentManager fm = getSupportFragmentManager();
      final Fragment f =
          fm.getFragmentFactory()
              .instantiate(getClassLoader(), getString(R.string.recents_settings_fragment_name));
      f.setArguments(args);
      // Display the fragment as the main content.
      fm.beginTransaction()
          .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, f)
          .commit();
    }
    LauncherPrefs.getPrefs(this).registerOnSharedPreferenceChangeListener(this);
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    LauncherPrefs.getPrefs(this).unregisterOnSharedPreferenceChangeListener(this);
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
    if (LauncherPrefs.RECENTS_MEMINFO.getSharedPrefKey().equals(key)) {
      LauncherAppState.INSTANCE.executeIfCreated(app -> app.setNeedsRestart());
    }
  }

  private boolean startPreference(String fragment, Bundle args, String key) {
    if (getSupportFragmentManager().isStateSaved()) {
      // Sometimes onClick can come after onPause because of being posted on the handler.
      // Skip starting new preferences in that case.
      return false;
    }
    final FragmentManager fm = getSupportFragmentManager();
    final Fragment f = fm.getFragmentFactory().instantiate(getClassLoader(), fragment);
    if (f instanceof DialogFragment) {
      f.setArguments(args);
      ((DialogFragment) f).show(fm, key);
    } else {
      startActivity(new Intent(this, SettingsRecents.class).putExtra(EXTRA_FRAGMENT_ARGS, args));
    }
    return true;
  }

  @Override
  public boolean onPreferenceStartFragment(
      PreferenceFragmentCompat preferenceFragment, Preference pref) {
    return startPreference(pref.getFragment(), pref.getExtras(), pref.getKey());
  }

  @Override
  public boolean onPreferenceStartScreen(PreferenceFragmentCompat caller, PreferenceScreen pref) {
    Bundle args = new Bundle();
    args.putString(ARG_PREFERENCE_ROOT, pref.getKey());
    return startPreference(getString(R.string.recents_settings_fragment_name), args, pref.getKey());
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    if (item.getItemId() == android.R.id.home) {
      onBackPressed();
      return true;
    }
    return super.onOptionsItemSelected(item);
  }

  /** This fragment shows the launcher preferences. */
  public static class RecentsSettingsFragment extends SettingsBasePreferenceFragment {

    private boolean mRestartOnResume = false;

    private String mHighLightKey;

    private boolean mPreferenceHighlighted = false;
    private static final String STATE_RECENTS_TAB = "alch3my_recents_tab";
    private static final int[] TAB_TITLES = {
      R.string.alch3my_recents_tab_layout,
      R.string.alch3my_recents_tab_glass,
      R.string.alch3my_recents_tab_motion,
      R.string.alch3my_recents_tab_backdrop,
      R.string.alch3my_recents_tab_actions,
      R.string.alch3my_recents_tab_more
    };
    private static final String[][] TAB_CATEGORIES = {
      {"alch3my_category_layout"},
      {"alch3my_category_glass", "alch3my_category_surface"},
      {"alch3my_category_motion"},
      {"alch3my_category_theme", "alch3my_category_backdrop", "alch3my_category_behavior"},
      {"alch3my_category_actions", "alch3my_category_info"},
      {"alch3my_category_creations", "alch3my_category_manage"}
    };
    private int mRecentsTab;
    private TextView[] mRecentsTabs;
    private Alch3myRecentsPreviewPreference mPinnedPreview;
    private Alch3myRecentsLayoutPreference mLayoutPicker;
    private ScrollView mLayoutScroll;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);
    }

    @Override
    public RecyclerView onCreateRecyclerView(
        android.view.LayoutInflater inflater,
        android.view.ViewGroup parent,
        Bundle savedInstanceState) {
      RecyclerView list = super.onCreateRecyclerView(inflater, parent, savedInstanceState);
      LauncherMenuStyler.attach(list, getContext());
      return list;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
      final Bundle args = getArguments();
      mHighLightKey = args == null ? null : args.getString(EXTRA_FRAGMENT_HIGHLIGHT_KEY);

      if (savedInstanceState != null) {
        mPreferenceHighlighted = savedInstanceState.getBoolean(SAVE_HIGHLIGHTED_KEY);
        mRecentsTab = savedInstanceState.getInt(STATE_RECENTS_TAB, 0);
      }

      getPreferenceManager().setSharedPreferencesName(LauncherFiles.SHARED_PREFERENCES_KEY);
      setPreferencesFromResource(R.xml.launcher_recents_preferences, rootKey);

      PreferenceScreen screen = getPreferenceScreen();
      setupRecentsOverlayPreferences(screen);
      removeUnsupportedPreferences(screen);
      if (!TextUtils.isEmpty(mHighLightKey)) {
        Preference picker = screen.findPreference("alch3my_recents_layout_picker");
        if (picker != null) picker.setVisible(false);
      }

      // If the target preference is not in the current preference screen, find the parent
      // preference screen that contains the target preference and set it as the preference
      // screen.
      if (mHighLightKey != null && !isKeyInPreferenceGroup(mHighLightKey, screen)) {
        final PreferenceScreen parentPreferenceScreen = findParentPreference(screen, mHighLightKey);
        if (parentPreferenceScreen != null && getActivity() != null) {
          if (!TextUtils.isEmpty(parentPreferenceScreen.getTitle())) {
            getActivity().setTitle(parentPreferenceScreen.getTitle());
          }
          setPreferenceScreen(parentPreferenceScreen);
          return;
        }
      }

      if (getActivity() != null && !TextUtils.isEmpty(getPreferenceScreen().getTitle())) {
        getActivity().setTitle(getPreferenceScreen().getTitle());
      }
    }

    private void setupRecentsOverlayPreferences(PreferenceScreen screen) {
      Preference preset =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_PRESET));
      if (preset != null) {
        preset.setOnPreferenceChangeListener(
            (preference, value) -> {
              if (value instanceof String) {
                Alch3myRecentsPrefs.applyPresetDefaults(getContext(), (String) value);
              }
              return true;
            });
      }

      ListPreference colorSource =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_COLOR_SOURCE));
      Preference customAccent =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_CUSTOM_ACCENT));
      if (colorSource != null && customAccent != null) {
        customAccent.setEnabled(
            Alch3myRecentsPrefs.COLOR_SOURCE_CUSTOM.equals(colorSource.getValue()));
        colorSource.setOnPreferenceChangeListener(
            (preference, value) -> {
              customAccent.setEnabled(Alch3myRecentsPrefs.COLOR_SOURCE_CUSTOM.equals(value));
              return true;
            });
      }

      ListPreference infoStyle =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_INFO_STYLE));
      Preference infoPlacement =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_INFO_PLACEMENT));
      if (infoStyle != null && infoPlacement != null) {
        infoPlacement.setEnabled(!Alch3myRecentsPrefs.INFO_OFF.equals(infoStyle.getValue()));
        infoStyle.setOnPreferenceChangeListener(
            (preference, value) -> {
              infoPlacement.setEnabled(!Alch3myRecentsPrefs.INFO_OFF.equals(value));
              return true;
            });
      }

      Preference reset =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_RESET));
      if (reset != null) {
        reset.setOnPreferenceClickListener(
            preference -> {
              Alch3myRecentsPrefs.reset(getContext());
              setupRecentsOverlayPreferences(getPreferenceScreen());
              Toast.makeText(getContext(), R.string.alch3my_recents_reset_done, Toast.LENGTH_SHORT)
                  .show();
              return true;
            });
      }

      Preference export =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_EXPORT));
      if (export != null) {
        export.setOnPreferenceClickListener(
            preference -> {
              try {
                String json = Alch3myRecentsPrefs.exportJson(getContext());
                ClipboardManager clipboard = getContext().getSystemService(ClipboardManager.class);
                if (clipboard == null) {
                  Toast.makeText(
                          getContext(),
                          R.string.alch3my_recents_clipboard_error,
                          Toast.LENGTH_SHORT)
                      .show();
                } else {
                  clipboard.setPrimaryClip(
                      ClipData.newPlainText(
                          getString(R.string.alch3my_recents_settings_title), json));
                  Toast.makeText(
                          getContext(), R.string.alch3my_recents_exported, Toast.LENGTH_SHORT)
                      .show();
                }
              } catch (org.json.JSONException e) {
                Toast.makeText(
                        getContext(),
                        getString(R.string.alch3my_recents_export_failed, e.getMessage()),
                        Toast.LENGTH_LONG)
                    .show();
              }
              return true;
            });
      }

      Preference importPreset =
          screen.findPreference(
              Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_IMPORT));
      if (importPreset != null) {
        importPreset.setOnPreferenceClickListener(
            preference -> {
              showImportDialog();
              return true;
            });
      }

      Preference restart = screen.findPreference("alch3my_recents_restart_systemui");
      if (restart != null) {
        restart.setOnPreferenceClickListener(
            preference -> {
              new AlertDialog.Builder(requireContext())
                  .setTitle(R.string.alch3my_recents_restart_systemui)
                  .setMessage(R.string.alch3my_recents_restart_systemui_confirm)
                  .setNegativeButton(android.R.string.cancel, null)
                  .setPositiveButton(android.R.string.ok, (dialog, which) -> restartSystemUi())
                  .show();
              return true;
            });
      }
    }

    private void restartSystemUi() {
      try {
        if (Settings.Secure.getInt(
                requireContext().getContentResolver(), Settings.Secure.USER_SETUP_COMPLETE, 0)
            == 0) {
          Toast.makeText(
                  requireContext(), R.string.alch3my_recents_restart_setup, Toast.LENGTH_LONG)
              .show();
          return;
        }
        int current =
            Settings.System.getInt(requireContext().getContentResolver(), "system_ui_restart", 0);
        if (!Settings.System.putInt(
            requireContext().getContentResolver(), "system_ui_restart", current == 0 ? 1 : 0)) {
          Toast.makeText(
                  requireContext(), R.string.alch3my_recents_restart_failed, Toast.LENGTH_LONG)
              .show();
        }
      } catch (SecurityException e) {
        Log.e("SettingsRecents", "Unable to request System UI restart", e);
        Toast.makeText(requireContext(), R.string.alch3my_recents_restart_failed, Toast.LENGTH_LONG)
            .show();
      }
    }

    private void showImportDialog() {
      EditText input = new EditText(getContext());
      input.setHint(R.string.alch3my_recents_import_hint);
      input.setMinLines(4);
      input.setMaxLines(10);
      ClipboardManager clipboard = getContext().getSystemService(ClipboardManager.class);
      if (clipboard != null && clipboard.hasPrimaryClip()) {
        ClipData clip = clipboard.getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
          CharSequence text = clip.getItemAt(0).coerceToText(getContext());
          if (text != null) {
            input.setText(text);
            input.setSelection(input.length());
          }
        }
      }
      new AlertDialog.Builder(getContext())
          .setTitle(R.string.alch3my_recents_import_title)
          .setView(input)
          .setNegativeButton(android.R.string.cancel, null)
          .setPositiveButton(
              android.R.string.ok,
              (dialog, which) -> {
                try {
                  Alch3myRecentsPrefs.importJson(getContext(), input.getText().toString());
                  setupRecentsOverlayPreferences(getPreferenceScreen());
                  Toast.makeText(
                          getContext(), R.string.alch3my_recents_imported, Toast.LENGTH_SHORT)
                      .show();
                } catch (org.json.JSONException e) {
                  String message = e.getMessage() == null ? "" : e.getMessage();
                  Toast.makeText(
                          getContext(),
                          getString(R.string.alch3my_recents_import_failed, message),
                          Toast.LENGTH_LONG)
                      .show();
                }
              })
          .show();
    }

    private void removeUnsupportedPreferences(PreferenceGroup group) {
      for (int i = group.getPreferenceCount() - 1; i >= 0; i--) {
        Preference preference = group.getPreference(i);
        if (!initPreference(preference)) {
          group.removePreference(preference);
        } else if (preference instanceof PreferenceGroup) {
          removeUnsupportedPreferences((PreferenceGroup) preference);
        }
      }
    }

    private boolean isKeyInPreferenceGroup(String targetKey, PreferenceGroup parent) {
      for (int i = 0; i < parent.getPreferenceCount(); i++) {
        Preference pref = parent.getPreference(i);
        if (pref.getKey() != null && pref.getKey().equals(targetKey)) {
          return true;
        }
      }
      return false;
    }

    /**
     * Finds the parent preference screen for the given target key.
     *
     * @param parent the parent preference screen
     * @param targetKey the key of the preference to find
     * @return the parent preference screen that contains the target preference
     */
    @Nullable
    private PreferenceScreen findParentPreference(PreferenceScreen parent, String targetKey) {
      for (int i = 0; i < parent.getPreferenceCount(); i++) {
        Preference pref = parent.getPreference(i);
        if (pref instanceof PreferenceScreen) {
          PreferenceScreen foundKey = findParentPreference((PreferenceScreen) pref, targetKey);
          if (foundKey != null) {
            return foundKey;
          }
        } else if (pref.getKey() != null && pref.getKey().equals(targetKey)) {
          return parent;
        }
      }
      return null;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
      super.onViewCreated(view, savedInstanceState);
      View listView = getListView();
      final int bottomPadding = listView.getPaddingBottom();
      listView.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            v.setPadding(
                v.getPaddingLeft(),
                v.getPaddingTop(),
                v.getPaddingRight(),
                bottomPadding + insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
          });

      // Overriding Text Direction in the Androidx preference library to support RTL
      view.setTextDirection(View.TEXT_DIRECTION_LOCALE);
      if (TextUtils.isEmpty(mHighLightKey)
          && getString(Alch3myRecentsPrefs.KEY_SCREEN).equals(getPreferenceScreen().getKey())) {
        setupPinnedRecentsControls();
      }
    }

    private void setupPinnedRecentsControls() {
      Preference preview = findPreference("alch3my_recents_preview");
      Preference layout =
          findPreference(Alch3myRecentsPrefs.key(getContext(), Alch3myRecentsPrefs.KEY_LAYOUT));
      Preference picker = findPreference("alch3my_recents_layout_picker");
      RecyclerView list = getListView();
      if (!(preview instanceof Alch3myRecentsPreviewPreference)
          || !(picker instanceof Alch3myRecentsLayoutPreference)
          || layout == null
          || !(list.getParent() instanceof ViewGroup)) {
        return;
      }

      mPinnedPreview = (Alch3myRecentsPreviewPreference) preview;
      mLayoutPicker = (Alch3myRecentsLayoutPreference) picker;
      mPinnedPreview.setVisible(false);
      layout.setVisible(false);
      mLayoutPicker.setVisible(false);
      ViewGroup parent = (ViewGroup) list.getParent();
      int position = parent.indexOfChild(list);
      ViewGroup.LayoutParams oldParams = list.getLayoutParams();
      parent.removeView(list);

      LinearLayout column = new LinearLayout(requireContext());
      column.setOrientation(LinearLayout.VERTICAL);
      parent.addView(column, position, oldParams);
      View previewView =
          LayoutInflater.from(requireContext())
              .inflate(R.layout.alch3my_recents_preview_preference, column, false);
      mPinnedPreview.bindPreview(previewView);
      column.addView(previewView);

      HorizontalScrollView scroller = new HorizontalScrollView(requireContext());
      scroller.setHorizontalScrollBarEnabled(false);
      LinearLayout tabs = new LinearLayout(requireContext());
      tabs.setPadding(dp(16), 0, dp(16), dp(8));
      mRecentsTabs = new TextView[TAB_TITLES.length];
      for (int i = 0; i < TAB_TITLES.length; i++) {
        final int tab = i;
        TextView button = new TextView(requireContext());
        button.setText(TAB_TITLES[i]);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        button.setMinHeight(dp(48));
        button.setOnClickListener(v -> selectRecentsTab(tab));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginEnd(dp(6));
        tabs.addView(button, params);
        mRecentsTabs[i] = button;
      }
      scroller.addView(tabs);
      column.addView(scroller);
      FrameLayout content = new FrameLayout(requireContext());
      content.setClipChildren(true);
      content.setClipToPadding(true);
      list.setClipChildren(true);
      content.addView(list, new FrameLayout.LayoutParams(-1, -1));
      mLayoutScroll = new ScrollView(requireContext());
      mLayoutScroll.setFillViewport(true);
      mLayoutScroll.setClipToPadding(false);
      mLayoutScroll.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            v.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
            return insets;
          });
      View grid =
          LayoutInflater.from(requireContext())
              .inflate(R.layout.alch3my_recents_layout_picker, mLayoutScroll, false);
      mLayoutPicker.bindGrid(grid);
      mLayoutScroll.addView(grid);
      content.addView(mLayoutScroll, new FrameLayout.LayoutParams(-1, -1));
      column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
      selectRecentsTab(Math.max(0, Math.min(mRecentsTab, TAB_TITLES.length - 1)));
    }

    private void selectRecentsTab(int tab) {
      mRecentsTab = tab;
      mLayoutScroll.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
      getListView().setVisibility(tab == 0 ? View.GONE : View.VISIBLE);
      TypedValue value = new TypedValue();
      requireContext().getTheme().resolveAttribute(android.R.attr.colorAccent, value, true);
      int accent = value.resourceId == 0 ? value.data : requireContext().getColor(value.resourceId);
      for (int i = 0; i < TAB_CATEGORIES.length; i++) {
        for (String key : TAB_CATEGORIES[i]) {
          Preference category = findPreference(key);
          if (category != null) category.setVisible(i == tab);
        }
        TextView button = mRecentsTabs[i];
        button.setSelected(i == tab);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(24));
        background.setColor(i == tab ? (accent & 0x00ffffff) | 0x66000000 : 0x1affffff);
        background.setStroke(dp(1), i == tab ? accent : 0x33ffffff);
        button.setBackground(background);
      }
      getListView().scrollToPosition(0);
    }

    private int dp(int value) {
      return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
      if (mPinnedPreview != null) {
        mPinnedPreview.unbindPreview();
        mPinnedPreview = null;
      }
      if (mLayoutPicker != null) {
        mLayoutPicker.unbindGrid();
        mLayoutPicker = null;
      }
      mLayoutScroll = null;
      mRecentsTabs = null;
      super.onDestroyView();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
      super.onSaveInstanceState(outState);
      outState.putBoolean(SAVE_HIGHLIGHTED_KEY, mPreferenceHighlighted);
      outState.putInt(STATE_RECENTS_TAB, mRecentsTab);
    }

    /**
     * Initializes a preference. This is called for every preference. Returning false here will
     * remove that preference from the list.
     */
    protected boolean initPreference(Preference preference) {
      String key = preference.getKey();
      if (key == null) {
        return true;
      }

      LauncherDisplayInfo info = DisplayController.INSTANCE.get(getContext()).getInfo();
      if (key.equals(RECENTS_SCROLL_VIBRATE_PREF)) {
        return !info.isLargeScreen(info.realBounds)
            && VibratorWrapper.INSTANCE.get(getContext()).hasVibrator();
      }

      return true;
    }

    @Override
    public void onResume() {
      super.onResume();

      if (isAdded() && !mPreferenceHighlighted) {
        PreferenceHighlighter highlighter = createHighlighter();
        if (highlighter != null) {
          getView().postDelayed(highlighter, DELAY_HIGHLIGHT_DURATION_MILLIS);
          mPreferenceHighlighted = true;
        }
      }

      if (mRestartOnResume) {
        recreateActivityNow();
      }
    }

    /** Tries to recreate the preference */
    protected void tryRecreateActivity() {
      if (isResumed()) {
        recreateActivityNow();
      } else {
        mRestartOnResume = true;
      }
    }

    private void recreateActivityNow() {
      Activity activity = getActivity();
      if (activity != null) {
        activity.recreate();
      }
    }

    private PreferenceHighlighter createHighlighter() {
      if (TextUtils.isEmpty(mHighLightKey)) {
        return null;
      }

      PreferenceScreen screen = getPreferenceScreen();
      if (screen == null) {
        return null;
      }

      RecyclerView list = getListView();
      PreferencePositionCallback callback = (PreferencePositionCallback) list.getAdapter();
      int position = callback.getPreferenceAdapterPosition(mHighLightKey);
      return position >= 0
          ? new PreferenceHighlighter(list, position, screen.findPreference(mHighLightKey))
          : null;
    }
  }
}
