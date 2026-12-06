package io.github.novtyx.morsevibe;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.VibrationEffect;
import android.view.HapticFeedbackConstants;

/**
 * Каталог эффектов для режима «Постукивание».
 *
 * VE  — VibrationEffect.createPredefined (работает без службы).
 * HF  — HapticFeedbackConstants через 1px accessibility-overlay
 *       (полный список системного haptic feedback).
 *
 * В настройках хранятся индексы в ENTRIES.
 */
public final class HapticEffects {

    public static final int TYPE_PREDEFINED = 0;
    public static final int TYPE_FEEDBACK = 1;

    public static final class Entry {
        public final int type;
        public final int id;
        public final int labelRes;
        /** На что откатиться, если системный HF-эффект недоступен. */
        public final int fallbackEffect;

        Entry(int type, int id, int labelRes, int fallbackEffect) {
            this.type = type;
            this.id = id;
            this.labelRes = labelRes;
            this.fallbackEffect = fallbackEffect;
        }
    }

    @SuppressLint("InlinedApi") // значения встроены; на старых API просто уйдёт в фолбэк
    public static final Entry[] ENTRIES = {
            new Entry(TYPE_PREDEFINED, VibrationEffect.EFFECT_CLICK,
                    R.string.effect_click, VibrationEffect.EFFECT_CLICK),
            new Entry(TYPE_PREDEFINED, VibrationEffect.EFFECT_TICK,
                    R.string.effect_tick, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_PREDEFINED, VibrationEffect.EFFECT_HEAVY_CLICK,
                    R.string.effect_heavy_click, VibrationEffect.EFFECT_HEAVY_CLICK),
            new Entry(TYPE_PREDEFINED, VibrationEffect.EFFECT_DOUBLE_CLICK,
                    R.string.effect_double_click, VibrationEffect.EFFECT_DOUBLE_CLICK),

            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.LONG_PRESS,
                    R.string.effect_long_press, VibrationEffect.EFFECT_HEAVY_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.VIRTUAL_KEY,
                    R.string.effect_virtual_key, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.KEYBOARD_TAP,
                    R.string.effect_keyboard_tap, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.CLOCK_TICK,
                    R.string.effect_clock_tick, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.CONTEXT_CLICK,
                    R.string.effect_context_click, VibrationEffect.EFFECT_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.KEYBOARD_RELEASE,
                    R.string.effect_keyboard_release, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.VIRTUAL_KEY_RELEASE,
                    R.string.effect_virtual_key_release, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                    R.string.effect_text_handle_move, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.GESTURE_START,
                    R.string.effect_gesture_start, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.GESTURE_END,
                    R.string.effect_gesture_end, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.CONFIRM,
                    R.string.effect_confirm, VibrationEffect.EFFECT_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.REJECT,
                    R.string.effect_reject, VibrationEffect.EFFECT_DOUBLE_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.TOGGLE_ON,
                    R.string.effect_toggle_on, VibrationEffect.EFFECT_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.TOGGLE_OFF,
                    R.string.effect_toggle_off, VibrationEffect.EFFECT_CLICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE,
                    R.string.effect_gesture_threshold_activate, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE,
                    R.string.effect_gesture_threshold_deactivate, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.DRAG_START,
                    R.string.effect_drag_start, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.SEGMENT_TICK,
                    R.string.effect_segment_tick, VibrationEffect.EFFECT_TICK),
            new Entry(TYPE_FEEDBACK, HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
                    R.string.effect_segment_frequent_tick, VibrationEffect.EFFECT_TICK)
    };

    public static final int DEFAULT_DOT = indexOfPredefined(VibrationEffect.EFFECT_TICK);
    public static final int DEFAULT_DASH = indexOfPredefined(VibrationEffect.EFFECT_CLICK);
    public static final int DEFAULT_BOUNDARY = indexOfFeedback(HapticFeedbackConstants.REJECT);
    public static final int DEFAULT_STOP = indexOfFeedback(HapticFeedbackConstants.CONFIRM);

    private HapticEffects() {
    }

    public static boolean isValid(int index) {
        return index >= 0 && index < ENTRIES.length;
    }

    public static Entry get(int index) {
        return ENTRIES[isValid(index) ? index : 0];
    }

    public static String[] labels(Context context) {
        String[] labels = new String[ENTRIES.length];
        for (int i = 0; i < ENTRIES.length; i++) {
            labels[i] = context.getString(ENTRIES[i].labelRes);
        }
        return labels;
    }

    public static int indexOfPredefined(int effectId) {
        for (int i = 0; i < ENTRIES.length; i++) {
            Entry entry = ENTRIES[i];
            if (entry.type == TYPE_PREDEFINED && entry.id == effectId) {
                return i;
            }
        }
        return 0;
    }

    public static int indexOfFeedback(int constant) {
        for (int i = 0; i < ENTRIES.length; i++) {
            Entry entry = ENTRIES[i];
            if (entry.type == TYPE_FEEDBACK && entry.id == constant) {
                return i;
            }
        }
        return 0;
    }
}
