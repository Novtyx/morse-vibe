package io.github.novtyx.morsevibe;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Состояние сессии: строки, текущая позиция, скорость и активность.
 * Живёт в памяти и дублируется в SharedPreferences, чтобы сессия пережила
 * выключение экрана и перезапуск процесса.
 */
public final class SessionState {

    public interface Listener {
        void onSessionChanged();
    }

    public static final String MODE_BUZZ = "buzz";
    public static final String MODE_TAP = "tap";
    public static final String MODE_TTS = "tts";

    private static final String PREFS = "vibration_time";
    private static final String KEY_LINES = "session_lines";
    private static final String KEY_INDEX = "session_index";
    private static final String KEY_ACTIVE = "session_active";
    private static final String KEY_UNIT = "unit_ms";
    private static final String KEY_LINE_DELAY = "line_delay_ms";
    private static final String KEY_DELIMITER = "delimiter";
    private static final String KEY_DRAFT = "draft_text";
    private static final String KEY_HAPTIC_MODE = "haptic_mode";
    private static final String KEY_SCREEN_OFF_FALLBACK = "screen_off_fallback";
    private static final String KEY_BLACKOUT_ENABLED = "blackout_enabled";
    private static final String KEY_KEEP_ALIVE = "keep_alive";
    private static final String KEY_EFFECT_DOT = "effect_index_dot";
    private static final String KEY_EFFECT_DASH = "effect_index_dash";
    private static final String KEY_EFFECT_BOUNDARY = "effect_index_boundary";
    private static final String KEY_EFFECT_STOP = "effect_index_stop";

    private static final String DEFAULT_DELIMITER = "$";
    private static final int DEFAULT_UNIT_MS = 80;
    private static final int MIN_UNIT_MS = 40;
    private static final int MAX_UNIT_MS = 200;
    private static final int MAX_LINE_DELAY_MS = 2_000;
    private static final String DEFAULT_HAPTIC_MODE = MODE_BUZZ;

    private static SessionState instance;

    private final SharedPreferences preferences;
    private final List<String> lines = new ArrayList<>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    private int index = 0;
    private boolean active = false;
    private int unitMs = DEFAULT_UNIT_MS;
    private int lineDelayMs = 0;
    private String delimiter = DEFAULT_DELIMITER;
    private String hapticMode = DEFAULT_HAPTIC_MODE;
    private boolean screenOffFallback = false;
    private boolean blackoutEnabled = true;
    private boolean keepAliveEnabled = false;
    private int dotEffectIndex = HapticEffects.DEFAULT_DOT;
    private int dashEffectIndex = HapticEffects.DEFAULT_DASH;
    private int boundaryEffectIndex = HapticEffects.DEFAULT_BOUNDARY;
    private int stopEffectIndex = HapticEffects.DEFAULT_STOP;
    private boolean loaded = false;

    public static synchronized SessionState get(Context context) {
        if (instance == null) {
            instance = new SessionState(context.getApplicationContext());
        }
        return instance;
    }

    private SessionState(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public List<String> getLines() {
        ensureLoaded();
        return Collections.unmodifiableList(lines);
    }

    public int getIndex() {
        ensureLoaded();
        return index;
    }

    public boolean isActive() {
        ensureLoaded();
        return active && !lines.isEmpty();
    }

    public String getCurrentLine() {
        ensureLoaded();
        if (lines.isEmpty()) {
            return "";
        }
        int safeIndex = Math.max(0, Math.min(index, lines.size() - 1));
        return lines.get(safeIndex);
    }

    public int getUnitMs() {
        ensureLoaded();
        return unitMs;
    }

    public void setUnitMs(int value) {
        ensureLoaded();
        unitMs = clampUnit(value);
        preferences.edit().putInt(KEY_UNIT, unitMs).apply();
    }

    public int getLineDelayMs() {
        ensureLoaded();
        return lineDelayMs;
    }

    public void setLineDelayMs(int value) {
        ensureLoaded();
        lineDelayMs = Math.max(0, Math.min(MAX_LINE_DELAY_MS, value));
        preferences.edit().putInt(KEY_LINE_DELAY, lineDelayMs).apply();
    }

    public String getDelimiter() {
        ensureLoaded();
        return delimiter;
    }

    public void setDelimiter(String value) {
        ensureLoaded();
        delimiter = value == null ? "" : value;
        preferences.edit().putString(KEY_DELIMITER, delimiter).apply();
    }

    public String getHapticMode() {
        ensureLoaded();
        return hapticMode;
    }

    public void setHapticMode(String mode) {
        ensureLoaded();
        hapticMode = normalizeMode(mode);
        preferences.edit().putString(KEY_HAPTIC_MODE, hapticMode).apply();
    }

    public boolean isScreenOffFallbackEnabled() {
        ensureLoaded();
        return screenOffFallback;
    }

    public void setScreenOffFallbackEnabled(boolean enabled) {
        ensureLoaded();
        screenOffFallback = enabled;
        preferences.edit().putBoolean(KEY_SCREEN_OFF_FALLBACK, enabled).apply();
    }

    public boolean isBlackoutEnabled() {
        ensureLoaded();
        return blackoutEnabled;
    }

    public void setBlackoutEnabled(boolean enabled) {
        ensureLoaded();
        blackoutEnabled = enabled;
        preferences.edit().putBoolean(KEY_BLACKOUT_ENABLED, enabled).apply();
    }

    public boolean isKeepAliveEnabled() {
        ensureLoaded();
        return keepAliveEnabled;
    }

    public void setKeepAliveEnabled(boolean enabled) {
        ensureLoaded();
        keepAliveEnabled = enabled;
        preferences.edit().putBoolean(KEY_KEEP_ALIVE, enabled).apply();
    }

    public int getDotEffectIndex() {
        ensureLoaded();
        return dotEffectIndex;
    }

    public void setDotEffectIndex(int index) {
        ensureLoaded();
        dotEffectIndex = HapticEffects.isValid(index)
                ? index : HapticEffects.DEFAULT_DOT;
        preferences.edit().putInt(KEY_EFFECT_DOT, dotEffectIndex).apply();
    }

    public int getDashEffectIndex() {
        ensureLoaded();
        return dashEffectIndex;
    }

    public void setDashEffectIndex(int index) {
        ensureLoaded();
        dashEffectIndex = HapticEffects.isValid(index)
                ? index : HapticEffects.DEFAULT_DASH;
        preferences.edit().putInt(KEY_EFFECT_DASH, dashEffectIndex).apply();
    }

    public int getBoundaryEffectIndex() {
        ensureLoaded();
        return boundaryEffectIndex;
    }

    public void setBoundaryEffectIndex(int index) {
        ensureLoaded();
        boundaryEffectIndex = HapticEffects.isValid(index)
                ? index : HapticEffects.DEFAULT_BOUNDARY;
        preferences.edit().putInt(KEY_EFFECT_BOUNDARY, boundaryEffectIndex).apply();
    }

    public int getStopEffectIndex() {
        ensureLoaded();
        return stopEffectIndex;
    }

    public void setStopEffectIndex(int index) {
        ensureLoaded();
        stopEffectIndex = HapticEffects.isValid(index)
                ? index : HapticEffects.DEFAULT_STOP;
        preferences.edit().putInt(KEY_EFFECT_STOP, stopEffectIndex).apply();
    }

    public String getDraftText() {
        ensureLoaded();
        return preferences.getString(KEY_DRAFT, "");
    }

    public void setDraftText(String text) {
        ensureLoaded();
        preferences.edit().putString(KEY_DRAFT, text == null ? "" : text).apply();
    }

    public void startSession(List<String> newLines, int newUnitMs) {
        ensureLoaded();
        lines.clear();
        if (newLines != null) {
            for (String line : newLines) {
                if (line != null && !line.trim().isEmpty()) {
                    lines.add(line.trim());
                }
            }
        }
        index = 0;
        unitMs = clampUnit(newUnitMs);
        active = !lines.isEmpty();
        persistSession();
        notifyListeners();
    }

    public void stopSession() {
        ensureLoaded();
        if (!active) {
            return;
        }
        active = false;
        persistSession();
        notifyListeners();
    }

    /** Возвращает true, если удалось перейти дальше. */
    public boolean moveNext() {
        ensureLoaded();
        if (!isActive() || index >= lines.size() - 1) {
            return false;
        }
        index++;
        persistSession();
        notifyListeners();
        return true;
    }

    /** Возвращает true, если удалось перейти назад. */
    public boolean movePrev() {
        ensureLoaded();
        if (!isActive() || index <= 0) {
            return false;
        }
        index--;
        persistSession();
        notifyListeners();
        return true;
    }

    private void persistSession() {
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                joined.append('\n');
            }
            joined.append(lines.get(i));
        }
        preferences.edit()
                .putString(KEY_LINES, joined.toString())
                .putInt(KEY_INDEX, index)
                .putBoolean(KEY_ACTIVE, active)
                .putInt(KEY_UNIT, unitMs)
                .apply();
    }

    private void notifyListeners() {
        for (Listener listener : listeners) {
            listener.onSessionChanged();
        }
    }

    private synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        String joined = preferences.getString(KEY_LINES, "");
        if (!joined.isEmpty()) {
            for (String line : joined.split("\n", -1)) {
                if (!line.isEmpty()) {
                    lines.add(line);
                }
            }
        }
        unitMs = clampUnit(preferences.getInt(KEY_UNIT, DEFAULT_UNIT_MS));
        lineDelayMs = Math.max(0, Math.min(MAX_LINE_DELAY_MS,
                preferences.getInt(KEY_LINE_DELAY, 0)));
        String storedDelimiter = preferences.getString(KEY_DELIMITER, DEFAULT_DELIMITER);
        delimiter = storedDelimiter == null ? DEFAULT_DELIMITER : storedDelimiter;
        String storedMode = preferences.getString(KEY_HAPTIC_MODE, DEFAULT_HAPTIC_MODE);
        hapticMode = normalizeMode(storedMode);
        screenOffFallback = preferences.getBoolean(KEY_SCREEN_OFF_FALLBACK, false);
        blackoutEnabled = preferences.getBoolean(KEY_BLACKOUT_ENABLED, true);
        keepAliveEnabled = preferences.getBoolean(KEY_KEEP_ALIVE, false);
        dotEffectIndex = readEffectIndex(KEY_EFFECT_DOT, HapticEffects.DEFAULT_DOT);
        dashEffectIndex = readEffectIndex(KEY_EFFECT_DASH, HapticEffects.DEFAULT_DASH);
        boundaryEffectIndex = readEffectIndex(
                KEY_EFFECT_BOUNDARY, HapticEffects.DEFAULT_BOUNDARY);
        stopEffectIndex = readEffectIndex(KEY_EFFECT_STOP, HapticEffects.DEFAULT_STOP);

        if (lines.isEmpty()) {
            index = 0;
            active = false;
        } else {
            index = preferences.getInt(KEY_INDEX, 0);
            index = Math.max(0, Math.min(index, lines.size() - 1));
            active = preferences.getBoolean(KEY_ACTIVE, false);
        }
        loaded = true;
    }

    private static int clampUnit(int value) {
        return Math.max(MIN_UNIT_MS, Math.min(MAX_UNIT_MS, value));
    }

    private static String normalizeMode(String mode) {
        if (MODE_TAP.equals(mode)) {
            return MODE_TAP;
        }
        if (MODE_TTS.equals(mode)) {
            return MODE_TTS;
        }
        return MODE_BUZZ;
    }

    private int readEffectIndex(String key, int fallback) {
        int stored = preferences.getInt(key, fallback);
        return HapticEffects.isValid(stored) ? stored : fallback;
    }
}
