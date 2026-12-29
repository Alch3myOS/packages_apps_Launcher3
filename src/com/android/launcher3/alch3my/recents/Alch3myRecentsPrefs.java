/*
 * Copyright (C) 2026 Alch3myOS
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.alch3my.recents;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import androidx.annotation.StringRes;
import androidx.core.graphics.ColorUtils;
import com.android.launcher3.LauncherFiles;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.json.JSONException;
import org.json.JSONObject;

/** Shared preference keys and defaults for Alch3my's Recents customization. */
public final class Alch3myRecentsPrefs {
  public static final String ACTION_OPEN_RECENTS_OVERLAY =
      "com.android.launcher3.action.OPEN_RECENTS_OVERLAY";

  @StringRes public static final int KEY_SCREEN = R.string.alch3my_recents_key_screen;
  @StringRes public static final int KEY_PRESET = R.string.alch3my_recents_key_preset;
  @StringRes public static final int KEY_COLOR_SOURCE = R.string.alch3my_recents_key_color_source;
  @StringRes public static final int KEY_CUSTOM_ACCENT = R.string.alch3my_recents_key_custom_accent;
  @StringRes public static final int KEY_THEME_MODE = R.string.alch3my_recents_key_theme_mode;
  @StringRes public static final int KEY_SCRIM_COLOR = R.string.alch3my_recents_key_scrim_color;
  @StringRes public static final int KEY_SCRIM_OPACITY = R.string.alch3my_recents_key_scrim_opacity;
  @StringRes public static final int KEY_BLUR_RADIUS = R.string.alch3my_recents_key_blur_radius;
  @StringRes public static final int KEY_CORNER_RADIUS = R.string.alch3my_recents_key_corner_radius;
  @StringRes public static final int KEY_BORDER_WIDTH = R.string.alch3my_recents_key_border_width;
  @StringRes public static final int KEY_BORDER_GLOW = R.string.alch3my_recents_key_border_glow;

  @StringRes
  public static final int KEY_CARD_ELEVATION = R.string.alch3my_recents_key_card_elevation;

  @StringRes public static final int KEY_SURFACE_ALPHA = R.string.alch3my_recents_key_surface_alpha;

  @StringRes
  public static final int KEY_TASK_CORNER_RADIUS = R.string.alch3my_recents_key_task_corner_radius;

  @StringRes public static final int KEY_TASK_ICON = R.string.alch3my_recents_key_task_icon;
  @StringRes public static final int KEY_TASK_TITLE = R.string.alch3my_recents_key_task_title;

  @StringRes
  public static final int KEY_TASK_ANIMATIONS = R.string.alch3my_recents_key_task_animations;

  @StringRes public static final int KEY_ACTION_STYLE = R.string.alch3my_recents_key_action_style;
  @StringRes public static final int KEY_INFO_STYLE = R.string.alch3my_recents_key_info_style;

  @StringRes
  public static final int KEY_INFO_PLACEMENT = R.string.alch3my_recents_key_info_placement;

  @StringRes
  public static final int KEY_ACTION_SCREENSHOT = R.string.alch3my_recents_key_action_screenshot;

  @StringRes public static final int KEY_ACTION_SPLIT = R.string.alch3my_recents_key_action_split;
  @StringRes public static final int KEY_ACTION_LENS = R.string.alch3my_recents_key_action_lens;

  @StringRes
  public static final int KEY_ACTION_CLEAR_ALL = R.string.alch3my_recents_key_action_clear_all;

  @StringRes public static final int KEY_LAYOUT = R.string.alch3my_recents_key_layout;
  @StringRes public static final int KEY_ENTER_ANIM = R.string.alch3my_recents_key_enter_anim;
  @StringRes public static final int KEY_ANIM_SPEED = R.string.alch3my_recents_key_anim_speed;
  @StringRes public static final int KEY_BOUNCE = R.string.alch3my_recents_key_bounce;
  @StringRes public static final int KEY_DEPTH = R.string.alch3my_recents_key_depth;
  @StringRes public static final int KEY_STAGGER = R.string.alch3my_recents_key_stagger;
  @StringRes public static final int KEY_ZOOM_OPEN = R.string.alch3my_recents_key_zoom_open;
  @StringRes public static final int KEY_HAPTICS = R.string.alch3my_recents_key_haptics;
  @StringRes public static final int KEY_GLASS_TINT = R.string.alch3my_recents_key_glass_tint;
  @StringRes public static final int KEY_GLASS_OPACITY = R.string.alch3my_recents_key_glass_opacity;
  @StringRes public static final int KEY_SHEEN = R.string.alch3my_recents_key_sheen;
  @StringRes public static final int KEY_REFLECTION = R.string.alch3my_recents_key_reflection;
  @StringRes public static final int KEY_SHADOW_DEPTH = R.string.alch3my_recents_key_shadow_depth;
  @StringRes public static final int KEY_CARD_SCALE = R.string.alch3my_recents_key_card_scale;
  @StringRes public static final int KEY_DIM = R.string.alch3my_recents_key_dim;
  @StringRes public static final int KEY_AURORA = R.string.alch3my_recents_key_aurora;
  @StringRes public static final int KEY_NEWEST_RIGHT = R.string.alch3my_recents_key_newest_right;

  @StringRes
  public static final int KEY_FOCUS_PREVIOUS = R.string.alch3my_recents_key_focus_previous;

  @StringRes
  public static final int KEY_SHOW_CLEAR_ALL = R.string.alch3my_recents_key_show_clear_all;

  @StringRes
  public static final int KEY_SHOW_APP_PREVIEWS = R.string.alch3my_recents_key_show_app_previews;

  @StringRes public static final int KEY_LOW_RES = R.string.alch3my_recents_key_low_res;
  @StringRes public static final int KEY_SHOW_RAM = R.string.alch3my_recents_key_show_ram;
  @StringRes public static final int KEY_SHOW_CPU = R.string.alch3my_recents_key_show_cpu;
  @StringRes public static final int KEY_ACTION_ORDER = R.string.alch3my_recents_key_action_order;

  @StringRes public static final int KEY_INVERT_SWIPE = R.string.alch3my_recents_key_invert_swipe;

  @StringRes
  public static final int KEY_APP_ACCENT_GLOW = R.string.alch3my_recents_key_app_accent_glow;

  @StringRes
  public static final int KEY_VELOCITY_TILT = R.string.alch3my_recents_key_velocity_tilt;

  @StringRes
  public static final int KEY_PULL_DOWN_CLEAR_ALL =
      R.string.alch3my_recents_key_pull_down_clear_all;

  @StringRes
  public static final int KEY_QUICK_LAYOUT_SWITCHER =
      R.string.alch3my_recents_key_quick_layout_switcher;

  @StringRes
  public static final int KEY_LAYOUT_FAVORITES = R.string.alch3my_recents_key_layout_favorites;

  @StringRes public static final int KEY_RANDOMIZE = R.string.alch3my_recents_key_randomize;

  @StringRes
  public static final int KEY_RANDOMIZE_UNDO = R.string.alch3my_recents_key_randomize_undo;

  @StringRes public static final int KEY_RESET = R.string.alch3my_recents_key_reset;
  @StringRes public static final int KEY_EXPORT = R.string.alch3my_recents_key_export;
  @StringRes public static final int KEY_IMPORT = R.string.alch3my_recents_key_import;

  public static final String PRESET_ARCANE = "arcane";
  public static final String PRESET_FROSTED = "frosted";
  public static final String PRESET_CYBER = "cyber";
  public static final String PRESET_MINIMAL = "minimal";
  public static final String PRESET_STOCK = "stock";
  public static final String PRESET_LIGHT = "light";

  public static final String COLOR_SOURCE_MONET = "monet";
  public static final String COLOR_SOURCE_CUSTOM = "custom";
  public static final String THEME_SYSTEM = "system";
  public static final String THEME_DARK = "dark";
  public static final String THEME_LIGHT = "light";
  public static final String THEME_AMOLED = "amoled";

  public static final String ACTION_CLASSIC = "classic";
  public static final String ACTION_FROSTED = "frosted";
  public static final String ACTION_ICON_PILL = "icon_pill";
  public static final String ACTION_SPLIT_PILL = "split_pill";
  public static final String ACTION_HIDDEN = "hidden";

  public static final String INFO_MINIMAL = "minimal";
  public static final String INFO_TELEMETRY = "telemetry";
  public static final String INFO_ARCANE = "arcane";
  public static final String INFO_BENTO = "bento";
  public static final String INFO_OFF = "off";

  public static final String PLACEMENT_TOP = "top";
  public static final String PLACEMENT_BOTTOM = "bottom";
  public static final String PLACEMENT_CORNER = "corner";

  public static final String LAYOUT_SWIPE = "swipe";
  public static final String LAYOUT_COVERFLOW = "coverflow";
  public static final String LAYOUT_CUBE = "cube";
  public static final String LAYOUT_STACK = "stack";
  public static final String LAYOUT_DECK = "deck";
  public static final String LAYOUT_WHEEL = "wheel";
  public static final String LAYOUT_FAN = "fan";
  public static final String LAYOUT_HELIX = "helix";
  public static final String LAYOUT_TIME_MACHINE = "time_machine";
  public static final String LAYOUT_ROLODEX = "rolodex";
  public static final String LAYOUT_BOOK = "book";
  public static final String LAYOUT_ORBIT = "orbit";
  public static final String LAYOUT_CASCADE = "cascade";
  public static final String LAYOUT_HOLO_DECK = "holo_deck";
  public static final String LAYOUT_PRISM = "prism";
  public static final String LAYOUT_VORTEX = "vortex";
  public static final String LAYOUT_HYPERWARP = "hyperwarp";
  public static final String LAYOUT_CYBER_WAVE = "cyber_wave";
  public static final String LAYOUT_ZERO_G = "zero_g";
  public static final String LAYOUT_GRID = "grid";

  public static final String ENTER_ANIM_NONE = "none";
  public static final String ENTER_ANIM_FADE = "fade";
  public static final String ENTER_ANIM_ZOOM = "zoom";
  public static final String ENTER_ANIM_RISE = "rise";
  public static final String ENTER_ANIM_FLIP_IN = "flip_in";
  public static final String ENTER_ANIM_SPIN = "spin";
  public static final String ENTER_ANIM_DROP = "drop";

  public static final String GLASS_CLEAR = "clear";
  public static final String GLASS_FROST = "frost";
  public static final String GLASS_SMOKE = "smoke";
  public static final String GLASS_ACCENT = "accent";
  public static final String GLASS_HOLO = "holo";
  public static final String GLASS_PLASMA = "plasma";
  public static final String GLASS_MATRIX = "matrix";
  public static final String GLASS_LASER = "laser";

  private static final String TAG = "Alch3myRecentsPrefs";
  public static final String SETTINGS_SYNC_KEY = "alch3my_recents_preset_sync";
  private static final String KEY_PREFIX = "pref_alch3my_recents_";

  private static final int JSON_VERSION = 1;
  private static final int MAX_IMPORT_LENGTH = 64 * 1024;
  private static final String RUNTIME_DEFAULTS_VERSION_KEY =
      "pref_alch3my_recents_runtime_defaults_version";
  private static final int RUNTIME_DEFAULTS_VERSION = 4;

  private static volatile boolean sSyncObserverRegistered;
  private static volatile String sLastSyncedJson;

  private Alch3myRecentsPrefs() {}

  public static String key(Context context, @StringRes int keyRes) {
    return context.getString(keyRes);
  }

  public static SharedPreferences getPreferences(Context context) {
    return context.getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE);
  }

  public static boolean isRecentsKey(String key) {
    return key == null || key.startsWith(KEY_PREFIX);
  }

  public static boolean isEnabled(Context context) {
    return LauncherPrefs.ALCH3MY_RECENTS.get(context);
  }

  public static int getScrimColor(Context context) {
    int opacity =
        Math.max(getInt(context, KEY_DIM, 40), getInt(context, KEY_SCRIM_OPACITY, 40));
    return ColorUtils.setAlphaComponent(
        getInt(context, KEY_SCRIM_COLOR, Color.BLACK), opacity * 255 / 100);
  }

  public static Set<String> getFavoriteLayouts(Context context) {
    Set<String> saved =
        new LinkedHashSet<>(
            Arrays.asList(getString(context, KEY_LAYOUT_FAVORITES, "").split(",")));
    Set<String> favorites = new LinkedHashSet<>();
    for (String layout : LAYOUTS) {
      if (saved.contains(layout)) favorites.add(layout);
    }
    return favorites;
  }

  public static void setFavoriteLayouts(Context context, Set<String> layouts) {
    getPreferences(context)
        .edit()
        .putString(key(context, KEY_LAYOUT_FAVORITES), TextUtils.join(",", layouts))
        .apply();
    pushToSettings(context);
  }

  public static String getString(Context context, @StringRes int key, String defaultValue) {
    return getPreferences(context).getString(key(context, key), defaultValue);
  }

  public static int getInt(Context context, @StringRes int key, int defaultValue) {
    return getPreferences(context).getInt(key(context, key), defaultValue);
  }

  public static boolean getBoolean(Context context, @StringRes int key, boolean defaultValue) {
    return getPreferences(context).getBoolean(key(context, key), defaultValue);
  }

  public static void ensureRuntimeDefaults(Context context) {
    SharedPreferences preferences = getPreferences(context);
    int version = preferences.getInt(RUNTIME_DEFAULTS_VERSION_KEY, 0);
    if (version >= RUNTIME_DEFAULTS_VERSION) {
      return;
    }

    boolean light = RecentsConditions.isLightPhone(context);
    String preset = preferences.getString(key(context, KEY_PRESET), PRESET_ARCANE);
    boolean legacyArcaneDefaults =
        PRESET_ARCANE.equals(preset)
            && preferences.getInt(key(context, KEY_BLUR_RADIUS), 24) == 24
            && preferences.getInt(key(context, KEY_CORNER_RADIUS), 24) == 24
            && preferences.getInt(key(context, KEY_GLASS_OPACITY), 88) == 88
            && GLASS_SMOKE.equals(preferences.getString(key(context, KEY_GLASS_TINT), GLASS_SMOKE));
    boolean firstRun =
        !preferences.contains(key(context, KEY_LAYOUT))
            && !preferences.contains(key(context, KEY_GLASS_TINT));
    if ((version < 2 && (legacyArcaneDefaults || firstRun))
        || (light && isUntouched(context, preferences))) {
      applyStartingPreset(context, light);
    }
    SharedPreferences.Editor editor = preferences.edit();
    if (version < 4 && !preferences.contains(key(context, KEY_INVERT_SWIPE))) {
      editor.putBoolean(key(context, KEY_INVERT_SWIPE), true);
    }
    editor.putInt(RUNTIME_DEFAULTS_VERSION_KEY, RUNTIME_DEFAULTS_VERSION).apply();
  }

  public static void ensureSyncObserver(Context context) {
    if (context == null) return;
    Context app = context.getApplicationContext();
    if (app == null) app = context;
    if (!sSyncObserverRegistered) {
      synchronized (Alch3myRecentsPrefs.class) {
        if (!sSyncObserverRegistered) {
          sSyncObserverRegistered = true;
          final Context observerContext = app;
          try {
            Uri uri = Settings.Secure.getUriFor(SETTINGS_SYNC_KEY);
            observerContext
                .getContentResolver()
                .registerContentObserver(
                    uri,
                    false,
                    new ContentObserver(new Handler(Looper.getMainLooper())) {
                      @Override
                      public void onChange(boolean selfChange) {
                        pullFromSettingsIfChanged(observerContext);
                      }
                    });
          } catch (RuntimeException e) {
            sSyncObserverRegistered = false;
            Log.w(TAG, "Failed to register recents preset sync observer", e);
          }
        }
      }
    }
    try {
      String existing = Settings.Secure.getString(app.getContentResolver(), SETTINGS_SYNC_KEY);
      if (TextUtils.isEmpty(existing)) {
        pushToSettings(app);
      } else {
        pullFromSettingsIfChanged(app);
      }
    } catch (RuntimeException e) {
      Log.w(TAG, "Failed initial recents preset sync", e);
    }
  }

  public static String exportSyncJson(Context context) throws JSONException {
    SharedPreferences preferences = getPreferences(context);
    JSONObject values = new JSONObject();
    Map<String, ?> all = preferences.getAll();
    for (KeySpec spec : keySpecs(context)) {
      Object value = all.get(spec.key);
      values.put(spec.key, value == null ? spec.defaultValue : value);
    }
    JSONObject export = new JSONObject();
    export.put("version", JSON_VERSION);
    export.put("enabled", isEnabled(context));
    export.put("preferences", values);
    return export.toString();
  }

  public static void pushToSettings(Context context) {
    if (context == null) return;
    try {
      String json = exportSyncJson(context);
      if (json.equals(sLastSyncedJson)) return;
      sLastSyncedJson = json;
      Settings.Secure.putString(context.getContentResolver(), SETTINGS_SYNC_KEY, json);
    } catch (JSONException | RuntimeException e) {
      Log.w(TAG, "Failed to mirror recents preset to Settings.Secure", e);
    }
  }

  public static boolean pullFromSettingsIfChanged(Context context) {
    if (context == null) return false;
    try {
      String json = Settings.Secure.getString(context.getContentResolver(), SETTINGS_SYNC_KEY);
      if (TextUtils.isEmpty(json) || json.equals(sLastSyncedJson)) return false;
      sLastSyncedJson = json;
      return importJsonInternal(context, json, false);
    } catch (JSONException | RuntimeException e) {
      Log.w(TAG, "Failed to apply synced recents preset", e);
      return false;
    }
  }

  private static void applyStartingPreset(Context context, boolean light) {
    String preset = light ? PRESET_LIGHT : PRESET_ARCANE;
    applyPresetDefaults(context, preset);
    getPreferences(context).edit().putString(key(context, KEY_PRESET), preset).apply();
  }

  private static boolean isUntouched(Context context, SharedPreferences preferences) {
    Map<String, ?> all = preferences.getAll();
    for (KeySpec spec : keySpecs(context)) {
      Object value = all.get(spec.key);
      if (value != null && !value.equals(spec.defaultValue)) return false;
    }
    return true;
  }

  public static void reset(Context context) {
    SharedPreferences.Editor editor = getPreferences(context).edit();
    for (KeySpec spec : keySpecs(context)) {
      if (spec.defaultValue instanceof String) {
        editor.putString(spec.key, (String) spec.defaultValue);
      } else if (spec.defaultValue instanceof Boolean) {
        editor.putBoolean(spec.key, (Boolean) spec.defaultValue);
      } else {
        editor.putInt(spec.key, (Integer) spec.defaultValue);
      }
    }
    editor.apply();
    if (RecentsConditions.isLightPhone(context)) applyStartingPreset(context, true);
    pushToSettings(context);
  }

  public static String exportJson(Context context) throws JSONException {
    SharedPreferences preferences = getPreferences(context);
    JSONObject values = new JSONObject();
    for (KeySpec spec : keySpecs(context)) {
      Object value = preferences.getAll().get(spec.key);
      values.put(spec.key, value == null ? spec.defaultValue : value);
    }
    JSONObject export = new JSONObject();
    export.put("version", JSON_VERSION);
    export.put("preferences", values);
    return export.toString(2);
  }

  /** Validates the complete payload before applying any imported preference values. */
  public static void importJson(Context context, String json) throws JSONException {
    importJsonInternal(context, json, true);
  }

  private static boolean importJsonInternal(Context context, String json, boolean pushSync)
      throws JSONException {
    if (json == null || json.length() > MAX_IMPORT_LENGTH) {
      throw new JSONException("Recents preset is missing or too large");
    }
    JSONObject export = new JSONObject(json);
    if (export.optInt("version", -1) != JSON_VERSION
        || !export.has("preferences")
        || !(export.get("preferences") instanceof JSONObject)) {
      throw new JSONException("Unsupported or malformed Recents preset");
    }

    JSONObject values = export.getJSONObject("preferences");
    List<KeySpec> specs = keySpecs(context);
    for (String key : toNames(values)) {
      KeySpec spec = findSpec(specs, key);
      if (spec == null) {
        throw new JSONException("Unknown Recents preference: " + key);
      }
      Object value = values.get(key);
      if (!spec.isValid(value)) {
        throw new JSONException("Invalid value for Recents preference: " + key);
      }
    }

    SharedPreferences.Editor editor = getPreferences(context).edit();
    if (export.has("enabled") && export.get("enabled") instanceof Boolean) {
      editor.putBoolean(
          LauncherPrefs.ALCH3MY_RECENTS.getSharedPrefKey(), export.getBoolean("enabled"));
    }
    for (KeySpec spec : specs) {
      if (values.has(spec.key)) {
        Object value = values.get(spec.key);
        if (value instanceof String) {
          editor.putString(spec.key, (String) value);
        } else if (value instanceof Boolean) {
          editor.putBoolean(spec.key, (Boolean) value);
        } else {
          editor.putInt(spec.key, ((Number) value).intValue());
        }
      }
    }
    editor.apply();
    if (pushSync) {
      pushToSettings(context);
    }
    return true;
  }

  private static List<String> toNames(JSONObject object) {
    List<String> names = new ArrayList<>();
    java.util.Iterator<String> iterator = object.keys();
    while (iterator.hasNext()) {
      names.add(iterator.next());
    }
    return names;
  }

  private static KeySpec findSpec(List<KeySpec> specs, String key) {
    for (KeySpec spec : specs) {
      if (spec.key.equals(key)) {
        return spec;
      }
    }
    return null;
  }

  private static List<KeySpec> keySpecs(Context context) {
    return Arrays.asList(
        new KeySpec(key(context, KEY_PRESET), PRESET_ARCANE, PRESETS),
        new KeySpec(key(context, KEY_COLOR_SOURCE), COLOR_SOURCE_MONET, COLOR_SOURCES),
        new KeySpec(
            key(context, KEY_CUSTOM_ACCENT),
            Color.rgb(163, 120, 255),
            Integer.MIN_VALUE,
            Integer.MAX_VALUE),
        new KeySpec(key(context, KEY_THEME_MODE), THEME_SYSTEM, THEME_MODES),
        new KeySpec(
            key(context, KEY_SCRIM_COLOR), Color.BLACK, Integer.MIN_VALUE, Integer.MAX_VALUE),
        new KeySpec(key(context, KEY_SCRIM_OPACITY), 40, 0, 100),
        new KeySpec(key(context, KEY_BLUR_RADIUS), 80, 0, 80),
        new KeySpec(key(context, KEY_CORNER_RADIUS), 30, 0, 48),
        new KeySpec(key(context, KEY_BORDER_WIDTH), 1, 0, 6),
        new KeySpec(key(context, KEY_BORDER_GLOW), true),
        new KeySpec(key(context, KEY_CARD_ELEVATION), 8, 0, 24),
        new KeySpec(key(context, KEY_SURFACE_ALPHA), 60, 0, 100),
        new KeySpec(key(context, KEY_TASK_CORNER_RADIUS), 30, 0, 48),
        new KeySpec(key(context, KEY_TASK_ICON), true),
        new KeySpec(key(context, KEY_TASK_TITLE), true),
        new KeySpec(key(context, KEY_TASK_ANIMATIONS), true),
        new KeySpec(key(context, KEY_ACTION_STYLE), ACTION_FROSTED, ACTION_STYLES),
        new KeySpec(key(context, KEY_INFO_STYLE), INFO_OFF, INFO_STYLES),
        new KeySpec(key(context, KEY_INFO_PLACEMENT), PLACEMENT_TOP, PLACEMENTS),
        new KeySpec(key(context, KEY_ACTION_SCREENSHOT), false),
        new KeySpec(key(context, KEY_ACTION_SPLIT), false),
        new KeySpec(key(context, KEY_ACTION_LENS), false),
        new KeySpec(key(context, KEY_ACTION_CLEAR_ALL), true),
        new KeySpec(key(context, KEY_LAYOUT), LAYOUT_COVERFLOW, LAYOUTS),
        new KeySpec(key(context, KEY_ENTER_ANIM), ENTER_ANIM_FLIP_IN, ENTER_ANIMS),
        new KeySpec(key(context, KEY_ANIM_SPEED), 100, 40, 250),
        new KeySpec(key(context, KEY_BOUNCE), 35, 0, 100),
        new KeySpec(key(context, KEY_DEPTH), 100, 0, 150),
        new KeySpec(key(context, KEY_STAGGER), true),
        new KeySpec(key(context, KEY_ZOOM_OPEN), true),
        new KeySpec(key(context, KEY_HAPTICS), true),
        new KeySpec(key(context, KEY_GLASS_TINT), GLASS_FROST, GLASS_TINTS),
        new KeySpec(key(context, KEY_GLASS_OPACITY), 60, 0, 100),
        new KeySpec(key(context, KEY_SHEEN), true),
        new KeySpec(key(context, KEY_REFLECTION), true),
        new KeySpec(key(context, KEY_SHADOW_DEPTH), 85, 0, 150),
        new KeySpec(key(context, KEY_CARD_SCALE), 100, 75, 120),
        new KeySpec(key(context, KEY_DIM), 40, 0, 100),
        new KeySpec(key(context, KEY_AURORA), true),
        new KeySpec(key(context, KEY_NEWEST_RIGHT), false),
        new KeySpec(key(context, KEY_FOCUS_PREVIOUS), true),
        new KeySpec(key(context, KEY_SHOW_CLEAR_ALL), true),
        new KeySpec(key(context, KEY_SHOW_APP_PREVIEWS), true),
        new KeySpec(key(context, KEY_LOW_RES), false),
        new KeySpec(key(context, KEY_SHOW_RAM), false),
        new KeySpec(key(context, KEY_SHOW_CPU), false),
        new KeySpec(
            key(context, KEY_ACTION_ORDER), "clear_all,screenshot,split,lens", ACTION_ORDERS),
        new KeySpec(key(context, KEY_INVERT_SWIPE), true),
        new KeySpec(key(context, KEY_APP_ACCENT_GLOW), false),
        new KeySpec(key(context, KEY_VELOCITY_TILT), true),
        new KeySpec(key(context, KEY_PULL_DOWN_CLEAR_ALL), false),
        new KeySpec(key(context, KEY_QUICK_LAYOUT_SWITCHER), true),
        new KeySpec(key(context, KEY_LAYOUT_FAVORITES), ""));
  }

  public static void applyPresetDefaults(Context context, String preset) {
    SharedPreferences.Editor editor = getPreferences(context).edit();
    int accent;
    int scrimOpacity;
    int glassOpacity;
    int blur;
    int radius;
    int border;
    int elevation;
    int alpha;
    int animSpeed;
    int bounce;
    int depth;
    int shadowDepth;
    int cardScale;
    int dim;
    String info;
    String actions;
    String layout;
    String enterAnim;
    String glassTint;
    boolean glow;
    boolean appAccentGlow;
    boolean velocityTilt;
    boolean stagger;
    boolean zoomOpen;
    boolean haptics;
    boolean sheen;
    boolean reflection;
    boolean aurora;
    boolean newestRight;
    boolean focusPrevious;
    boolean showClearAll;
    boolean showAppPreviews;
    boolean showRam;
    if (PRESET_FROSTED.equals(preset)) {
      accent = 0xff8ab4f8;
      scrimOpacity = 30;
      glassOpacity = 76;
      blur = 40;
      radius = 28;
      border = 1;
      elevation = 12;
      alpha = 76;
      info = INFO_TELEMETRY;
      actions = ACTION_FROSTED;
      glow = false;
      appAccentGlow = false;
      velocityTilt = true;
      layout = LAYOUT_COVERFLOW;
      enterAnim = ENTER_ANIM_FADE;
      glassTint = GLASS_FROST;
      animSpeed = 90;
      bounce = 25;
      depth = 70;
      shadowDepth = 95;
      cardScale = 100;
      dim = 30;
      stagger = true;
      zoomOpen = true;
      haptics = true;
      sheen = true;
      reflection = true;
      aurora = true;
      newestRight = false;
      focusPrevious = true;
      showClearAll = true;
      showAppPreviews = true;
      showRam = true;
    } else if (PRESET_CYBER.equals(preset)) {
      accent = 0xff00e5ff;
      scrimOpacity = 40;
      glassOpacity = 92;
      blur = 8;
      radius = 6;
      border = 2;
      elevation = 3;
      alpha = 92;
      info = INFO_TELEMETRY;
      actions = ACTION_CLASSIC;
      glow = true;
      appAccentGlow = true;
      velocityTilt = true;
      layout = LAYOUT_WHEEL;
      enterAnim = ENTER_ANIM_SPIN;
      glassTint = GLASS_SMOKE;
      animSpeed = 120;
      bounce = 55;
      depth = 140;
      shadowDepth = 70;
      cardScale = 100;
      dim = 40;
      stagger = true;
      zoomOpen = true;
      haptics = true;
      sheen = true;
      reflection = false;
      aurora = true;
      newestRight = false;
      focusPrevious = true;
      showClearAll = true;
      showAppPreviews = true;
      showRam = true;
    } else if (PRESET_MINIMAL.equals(preset)) {
      accent = 0xff9aa0a6;
      scrimOpacity = 20;
      glassOpacity = 96;
      blur = 0;
      radius = 16;
      border = 0;
      elevation = 0;
      alpha = 96;
      info = INFO_MINIMAL;
      actions = ACTION_ICON_PILL;
      glow = false;
      appAccentGlow = false;
      velocityTilt = false;
      layout = LAYOUT_SWIPE;
      enterAnim = ENTER_ANIM_FADE;
      glassTint = GLASS_CLEAR;
      animSpeed = 100;
      bounce = 15;
      depth = 30;
      shadowDepth = 30;
      cardScale = 92;
      dim = 20;
      stagger = false;
      zoomOpen = false;
      haptics = false;
      sheen = false;
      reflection = false;
      aurora = false;
      newestRight = false;
      focusPrevious = true;
      showClearAll = true;
      showAppPreviews = false;
      showRam = true;
    } else if (PRESET_STOCK.equals(preset)) {
      accent = 0xff6750a4;
      scrimOpacity = 40;
      glassOpacity = 100;
      blur = 0;
      radius = 24;
      border = 0;
      elevation = 4;
      alpha = 100;
      info = INFO_OFF;
      actions = ACTION_CLASSIC;
      glow = false;
      appAccentGlow = false;
      velocityTilt = false;
      layout = LAYOUT_GRID;
      enterAnim = ENTER_ANIM_NONE;
      glassTint = GLASS_CLEAR;
      animSpeed = 100;
      bounce = 0;
      depth = 0;
      shadowDepth = 40;
      cardScale = 100;
      dim = 40;
      stagger = false;
      zoomOpen = false;
      haptics = false;
      sheen = false;
      reflection = false;
      aurora = false;
      newestRight = false;
      focusPrevious = false;
      showClearAll = true;
      showAppPreviews = true;
      showRam = false;
    } else if (PRESET_LIGHT.equals(preset)) {
      accent = 0xffa378ff;
      scrimOpacity = 55;
      glassOpacity = 78;
      blur = 0;
      radius = 24;
      border = 1;
      elevation = 4;
      alpha = 78;
      info = INFO_OFF;
      actions = ACTION_FROSTED;
      glow = false;
      appAccentGlow = false;
      velocityTilt = false;
      layout = LAYOUT_SWIPE;
      enterAnim = ENTER_ANIM_FADE;
      glassTint = GLASS_FROST;
      animSpeed = 120;
      bounce = 15;
      depth = 30;
      shadowDepth = 50;
      cardScale = 100;
      dim = 55;
      stagger = false;
      zoomOpen = true;
      haptics = true;
      sheen = false;
      reflection = false;
      aurora = false;
      newestRight = false;
      focusPrevious = true;
      showClearAll = true;
      showAppPreviews = true;
      showRam = false;
    } else {
      accent = 0xffa378ff;
      scrimOpacity = 40;
      glassOpacity = 60;
      blur = 80;
      radius = 30;
      border = 1;
      elevation = 8;
      alpha = 60;
      info = INFO_OFF;
      actions = ACTION_FROSTED;
      glow = true;
      appAccentGlow = false;
      velocityTilt = true;
      layout = LAYOUT_COVERFLOW;
      enterAnim = ENTER_ANIM_FLIP_IN;
      glassTint = GLASS_FROST;
      animSpeed = 100;
      bounce = 35;
      depth = 100;
      shadowDepth = 85;
      cardScale = 100;
      dim = 40;
      stagger = true;
      zoomOpen = true;
      haptics = true;
      sheen = true;
      reflection = true;
      aurora = true;
      newestRight = false;
      focusPrevious = true;
      showClearAll = true;
      showAppPreviews = true;
      showRam = false;
    }

    editor
        .putInt(key(context, KEY_CUSTOM_ACCENT), accent)
        .putInt(key(context, KEY_SCRIM_OPACITY), scrimOpacity)
        .putInt(key(context, KEY_BLUR_RADIUS), blur)
        .putInt(key(context, KEY_CORNER_RADIUS), radius)
        .putInt(key(context, KEY_BORDER_WIDTH), border)
        .putBoolean(key(context, KEY_BORDER_GLOW), glow)
        .putBoolean(key(context, KEY_APP_ACCENT_GLOW), appAccentGlow)
        .putBoolean(key(context, KEY_VELOCITY_TILT), velocityTilt)
        .putInt(key(context, KEY_CARD_ELEVATION), elevation)
        .putInt(key(context, KEY_SURFACE_ALPHA), alpha)
        .putInt(key(context, KEY_GLASS_OPACITY), glassOpacity)
        .putInt(key(context, KEY_TASK_CORNER_RADIUS), radius)
        .putString(key(context, KEY_INFO_STYLE), info)
        .putString(key(context, KEY_ACTION_STYLE), actions)
        .putBoolean(key(context, KEY_ACTION_SCREENSHOT), false)
        .putBoolean(key(context, KEY_ACTION_SPLIT), false)
        .putBoolean(key(context, KEY_ACTION_LENS), false)
        .putBoolean(key(context, KEY_ACTION_CLEAR_ALL), true)
        .putString(key(context, KEY_LAYOUT), layout)
        .putString(key(context, KEY_ENTER_ANIM), enterAnim)
        .putString(key(context, KEY_GLASS_TINT), glassTint)
        .putInt(key(context, KEY_ANIM_SPEED), animSpeed)
        .putInt(key(context, KEY_BOUNCE), bounce)
        .putInt(key(context, KEY_DEPTH), depth)
        .putInt(key(context, KEY_SHADOW_DEPTH), shadowDepth)
        .putInt(key(context, KEY_CARD_SCALE), cardScale)
        .putInt(key(context, KEY_DIM), dim)
        .putBoolean(key(context, KEY_STAGGER), stagger)
        .putBoolean(key(context, KEY_ZOOM_OPEN), zoomOpen)
        .putBoolean(key(context, KEY_HAPTICS), haptics)
        .putBoolean(key(context, KEY_SHEEN), sheen)
        .putBoolean(key(context, KEY_REFLECTION), reflection)
        .putBoolean(key(context, KEY_AURORA), aurora)
        .putBoolean(key(context, KEY_NEWEST_RIGHT), newestRight)
        .putBoolean(key(context, KEY_FOCUS_PREVIOUS), focusPrevious)
        .putBoolean(key(context, KEY_SHOW_CLEAR_ALL), showClearAll)
        .putBoolean(key(context, KEY_SHOW_APP_PREVIEWS), showAppPreviews)
        .putBoolean(key(context, KEY_LOW_RES), false)
        .putBoolean(key(context, KEY_SHOW_RAM), showRam)
        .putBoolean(key(context, KEY_SHOW_CPU), false);
    editor.apply();
    pushToSettings(context);
  }

  public static String randomize(Context context) {
    ThreadLocalRandom rng = ThreadLocalRandom.current();
    String currentLayout = getString(context, KEY_LAYOUT, LAYOUT_COVERFLOW);
    int dynamicCount = Math.max(1, LAYOUTS.length - 1);
    String layout = LAYOUTS[rng.nextInt(dynamicCount)];
    if (layout.equals(currentLayout) && dynamicCount > 1) {
      layout = LAYOUTS[(rng.nextInt(dynamicCount - 1) + 1) % dynamicCount];
      if (layout.equals(currentLayout)) {
        layout = LAYOUTS[0].equals(currentLayout) ? LAYOUTS[1] : LAYOUTS[0];
      }
    }

    String enterAnim = ENTER_ANIMS[1 + rng.nextInt(ENTER_ANIMS.length - 1)];
    String glassTint = GLASS_TINTS[rng.nextInt(GLASS_TINTS.length)];
    int glassOpacity = 48 + rng.nextInt(9) * 5;
    int cornerRadius = 14 + rng.nextInt(13) * 2;
    int borderWidth = 1 + rng.nextInt(3);
    boolean borderGlow = rng.nextInt(100) < 80;
    boolean appAccentGlow = borderGlow && rng.nextBoolean();
    boolean sheen = rng.nextInt(100) < 75;
    boolean reflection = rng.nextInt(100) < 65;
    boolean aurora = rng.nextInt(100) < 75;
    boolean velocityTilt = rng.nextInt(100) < 85;
    int blurRadius = (2 + rng.nextInt(7)) * 10;
    int dim = 25 + rng.nextInt(7) * 5;
    int depth = 70 + rng.nextInt(14) * 5;
    int cardScale = 94 + rng.nextInt(7) * 2;
    int shadowDepth = 55 + rng.nextInt(11) * 5;
    boolean useCustomAccent = rng.nextInt(100) < 60;
    int customAccent = RANDOM_ACCENTS[rng.nextInt(RANDOM_ACCENTS.length)];

    getPreferences(context)
        .edit()
        .putString(key(context, KEY_LAYOUT), layout)
        .putString(key(context, KEY_ENTER_ANIM), enterAnim)
        .putString(key(context, KEY_GLASS_TINT), glassTint)
        .putInt(key(context, KEY_GLASS_OPACITY), glassOpacity)
        .putInt(key(context, KEY_SURFACE_ALPHA), glassOpacity)
        .putInt(key(context, KEY_CORNER_RADIUS), cornerRadius)
        .putInt(key(context, KEY_TASK_CORNER_RADIUS), cornerRadius)
        .putInt(key(context, KEY_BORDER_WIDTH), borderWidth)
        .putBoolean(key(context, KEY_BORDER_GLOW), borderGlow)
        .putBoolean(key(context, KEY_APP_ACCENT_GLOW), appAccentGlow)
        .putBoolean(key(context, KEY_SHEEN), sheen)
        .putBoolean(key(context, KEY_REFLECTION), reflection)
        .putBoolean(key(context, KEY_AURORA), aurora)
        .putBoolean(key(context, KEY_VELOCITY_TILT), velocityTilt)
        .putInt(key(context, KEY_BLUR_RADIUS), blurRadius)
        .putInt(key(context, KEY_DIM), dim)
        .putInt(key(context, KEY_SCRIM_OPACITY), dim)
        .putInt(key(context, KEY_DEPTH), depth)
        .putInt(key(context, KEY_CARD_SCALE), cardScale)
        .putInt(key(context, KEY_SHADOW_DEPTH), shadowDepth)
        .putString(
            key(context, KEY_COLOR_SOURCE),
            useCustomAccent ? COLOR_SOURCE_CUSTOM : COLOR_SOURCE_MONET)
        .putInt(key(context, KEY_CUSTOM_ACCENT), customAccent)
        .apply();
    pushToSettings(context);

    return layoutLabel(context, layout) + " \u00b7 " + glassTintLabel(context, glassTint);
  }

  public static String nextLayout(Context context) {
    String current = getString(context, KEY_LAYOUT, LAYOUT_COVERFLOW);
    int start = Arrays.asList(LAYOUTS).indexOf(current);
    Set<String> favorites = getFavoriteLayouts(context);
    for (int i = 1; i < LAYOUTS.length; i++) {
      String next = LAYOUTS[(start + i + LAYOUTS.length) % LAYOUTS.length];
      if (favorites.isEmpty() || favorites.contains(next)) return next;
    }
    return current;
  }

  public static String layoutLabel(Context context, String layout) {
    String[] values = context.getResources().getStringArray(R.array.alch3my_recents_layout_values);
    String[] labels = context.getResources().getStringArray(R.array.alch3my_recents_layout_entries);
    for (int i = 0; i < values.length && i < labels.length; i++) {
      if (values[i].equals(layout)) {
        return labels[i];
      }
    }
    return context.getString(R.string.alch3my_recents_layout_coverflow);
  }

  public static String glassTintLabel(Context context, String glassTint) {
    String[] values =
        context.getResources().getStringArray(R.array.alch3my_recents_glass_tint_values);
    String[] labels =
        context.getResources().getStringArray(R.array.alch3my_recents_glass_tint_entries);
    for (int i = 0; i < values.length && i < labels.length; i++) {
      if (values[i].equals(glassTint)) {
        return labels[i];
      }
    }
    return glassTint;
  }

  private static final int[] RANDOM_ACCENTS = {
    0xffa378ff,
    0xff00e5ff,
    0xffff5c8a,
    0xff4ee6a8,
    0xffffb74d,
    0xff6ea8fe,
    0xffe066ff,
    0xffff6e40,
    0xff26c6da,
    0xffb2ff59
  };

  private static final String[] PRESETS = {
    PRESET_ARCANE, PRESET_FROSTED, PRESET_CYBER, PRESET_MINIMAL, PRESET_STOCK, PRESET_LIGHT
  };
  private static final String[] COLOR_SOURCES = {COLOR_SOURCE_MONET, COLOR_SOURCE_CUSTOM};
  private static final String[] THEME_MODES = {THEME_SYSTEM, THEME_DARK, THEME_LIGHT, THEME_AMOLED};
  private static final String[] ACTION_STYLES = {
    ACTION_CLASSIC, ACTION_FROSTED, ACTION_ICON_PILL, ACTION_SPLIT_PILL, ACTION_HIDDEN
  };
  private static final String[] INFO_STYLES = {
    INFO_MINIMAL, INFO_TELEMETRY, INFO_ARCANE, INFO_BENTO, INFO_OFF
  };
  private static final String[] PLACEMENTS = {PLACEMENT_TOP, PLACEMENT_BOTTOM, PLACEMENT_CORNER};
  private static final String[] LAYOUTS = {
    LAYOUT_SWIPE,
    LAYOUT_COVERFLOW,
    LAYOUT_CUBE,
    LAYOUT_STACK,
    LAYOUT_DECK,
    LAYOUT_WHEEL,
    LAYOUT_FAN,
    LAYOUT_HELIX,
    LAYOUT_TIME_MACHINE,
    LAYOUT_ROLODEX,
    LAYOUT_BOOK,
    LAYOUT_ORBIT,
    LAYOUT_CASCADE,
    LAYOUT_HOLO_DECK,
    LAYOUT_PRISM,
    LAYOUT_VORTEX,
    LAYOUT_HYPERWARP,
    LAYOUT_CYBER_WAVE,
    LAYOUT_ZERO_G,
    LAYOUT_GRID
  };
  private static final String[] ENTER_ANIMS = {
    ENTER_ANIM_NONE,
    ENTER_ANIM_FADE,
    ENTER_ANIM_ZOOM,
    ENTER_ANIM_RISE,
    ENTER_ANIM_FLIP_IN,
    ENTER_ANIM_SPIN,
    ENTER_ANIM_DROP
  };
  private static final String[] GLASS_TINTS = {
    GLASS_CLEAR, GLASS_FROST, GLASS_SMOKE, GLASS_ACCENT,
    GLASS_HOLO, GLASS_PLASMA, GLASS_MATRIX, GLASS_LASER
  };
  private static final String[] ACTION_ORDERS = {
    "clear_all,screenshot,split,lens",
    "screenshot,split,lens,clear_all",
    "screenshot,lens,split,clear_all",
    "lens,screenshot,split,clear_all"
  };

  private static final class KeySpec {
    final String key;
    final Object defaultValue;
    final int min;
    final int max;
    final String[] allowedValues;

    KeySpec(String key, Object defaultValue) {
      this(key, defaultValue, Integer.MIN_VALUE, Integer.MAX_VALUE, null);
    }

    KeySpec(String key, String defaultValue, String[] allowedValues) {
      this(key, defaultValue, Integer.MIN_VALUE, Integer.MAX_VALUE, allowedValues);
    }

    KeySpec(String key, Object defaultValue, int min, int max) {
      this(key, defaultValue, min, max, null);
    }

    private KeySpec(String key, Object defaultValue, int min, int max, String[] allowedValues) {
      this.key = key;
      this.defaultValue = defaultValue;
      this.min = min;
      this.max = max;
      this.allowedValues = allowedValues;
    }

    boolean isValid(Object value) {
      if (defaultValue instanceof Boolean) {
        return value instanceof Boolean;
      }
      if (defaultValue instanceof String) {
        if (!(value instanceof String)) {
          return false;
        }
        if (allowedValues == null) {
          return true;
        }
        for (String allowed : allowedValues) {
          if (allowed.equals(value)) {
            return true;
          }
        }
        return false;
      }
      if (!(value instanceof Number)) {
        return false;
      }
      double number = ((Number) value).doubleValue();
      return number == Math.rint(number) && number >= min && number <= max;
    }
  }
}
