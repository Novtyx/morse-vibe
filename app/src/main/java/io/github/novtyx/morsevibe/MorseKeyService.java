package io.github.novtyx.morsevibe;

import android.accessibilityservice.AccessibilityService;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Служба специальных возможностей: перехватывает громкость и управляет
 * строками. Vol− срабатывает сразу, Vol+ — по отпусканию (короткое —
 * следующая строка, удержание — повтор текущей).
 * Vol+ и Vol− одновременно — остановка сессии.
 *
 * Здесь же создаётся 1px accessibility-overlay — он нужен, чтобы играть
 * полный набор HapticFeedbackConstants из фонового сервиса.
 */
public class MorseKeyService extends AccessibilityService {

    /** Обе кнопки должны быть нажаты почти одновременно, иначе это не стоп. */
    private static final long CHORD_WINDOW_MS = 150L;
    /** Защита от потерянного ACTION_UP у второй кнопки. */
    private static final long STALE_PRESS_MS = 3_000L;
    /** Удержание Vol+ для повтора текущей строки. */
    private static final long REPEAT_HOLD_MS = 700L;

    private WindowManager hapticWindowManager;
    private View hapticOverlay;
    private PowerManager powerManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean volumeUpPressed = false;
    private boolean volumeDownPressed = false;
    private long volumeUpDownTime = 0L;
    private long volumeDownDownTime = 0L;
    private boolean chordTriggered = false;
    private boolean volumeUpHandledByHold = false;

    private final Runnable volumeUpHold = new Runnable() {
        @Override
        public void run() {
            if (!volumeUpPressed || chordTriggered) {
                return;
            }
            volumeUpHandledByHold = true;
            SessionController.replay(MorseKeyService.this);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        SessionState state = SessionState.get(this);
        MorsePlayer.init(this);
        createHapticOverlay();
        VolumeKeyFallback.get(this).setEnabled(state.isScreenOffFallbackEnabled());
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // События интерфейса не используются.
    }

    @Override
    public void onInterrupt() {
        // Не используется.
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP
                && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false;
        }

        // Экспериментальный режим MIUI: при выключенном экране не мешаем
        // системе менять громкость — VolumeKeyFallback заметит это и сделает
        // переход, вернув громкость назад.
        if (powerManager != null && !powerManager.isInteractive()
                && SessionState.get(this).isScreenOffFallbackEnabled()) {
            return false;
        }

        boolean isVolumeUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP;
        boolean thisPressed = isVolumeUp ? volumeUpPressed : volumeDownPressed;
        boolean otherPressed = isVolumeUp ? volumeDownPressed : volumeUpPressed;

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) {
                // Автоповтор удержания.
                return thisPressed || chordTriggered;
            }
            if (thisPressed) {
                // Предыдущий ACTION_UP потерялся — начинаем нажатие заново.
                if (isVolumeUp) {
                    volumeUpPressed = false;
                    volumeUpHandledByHold = false;
                    handler.removeCallbacks(volumeUpHold);
                } else {
                    volumeDownPressed = false;
                }
                thisPressed = false;
            }

            long now = SystemClock.uptimeMillis();
            long otherDownTime = isVolumeUp ? volumeDownDownTime : volumeUpDownTime;
            if (otherPressed && now - otherDownTime > STALE_PRESS_MS) {
                // У другой кнопки потерялся UP — не считаем её зажатой.
                if (isVolumeUp) {
                    volumeDownPressed = false;
                } else {
                    volumeUpPressed = false;
                }
                otherPressed = false;
            }

            boolean active = SessionState.get(this).isActive();
            if (!active && !otherPressed) {
                // Сессия не запущена — громкость работает как обычно.
                return false;
            }

            if (isVolumeUp) {
                volumeUpPressed = true;
                volumeUpDownTime = now;
            } else {
                volumeDownPressed = true;
                volumeDownDownTime = now;
            }

            // Стоп — только если обе кнопки нажаты практически одновременно.
            boolean chord = otherPressed
                    && Math.abs(now - otherDownTime) <= CHORD_WINDOW_MS;
            if (chord) {
                chordTriggered = true;
                handler.removeCallbacks(volumeUpHold);
                volumeUpHandledByHold = true;
                SessionController.stop(this);
                return true;
            }
            if (!active) {
                return true;
            }

            if (isVolumeUp) {
                // Короткое нажатие — на отпускании, удержание — повтор.
                volumeUpHandledByHold = false;
                handler.removeCallbacks(volumeUpHold);
                handler.postDelayed(volumeUpHold, REPEAT_HOLD_MS);
            } else {
                // Если Vol+ зажат, его повтор больше не нужен.
                if (volumeUpPressed) {
                    handler.removeCallbacks(volumeUpHold);
                    volumeUpHandledByHold = true;
                }
                SessionController.prev(this);
            }
            return true;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (!thisPressed && !chordTriggered) {
                return false;
            }
            if (isVolumeUp) {
                volumeUpPressed = false;
                volumeUpDownTime = 0L;
                handler.removeCallbacks(volumeUpHold);
                boolean handled = volumeUpHandledByHold || chordTriggered;
                volumeUpHandledByHold = false;
                if (!handled && SessionState.get(this).isActive()) {
                    SessionController.next(this);
                }
            } else {
                volumeDownPressed = false;
                volumeDownDownTime = 0L;
            }
            if (!volumeUpPressed && !volumeDownPressed) {
                chordTriggered = false;
            }
            return true;
        }

        return false;
    }

    /**
     * Крошечное невидимое окно: через его View доступны CONFIRM, REJECT,
     * CLOCK_TICK и остальные HapticFeedbackConstants из фонового сервиса.
     */
    private void createHapticOverlay() {
        WindowManager windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (windowManager == null) {
            return;
        }
        View view = new View(this);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSPARENT);
        params.gravity = Gravity.TOP | Gravity.START;
        try {
            windowManager.addView(view, params);
            hapticWindowManager = windowManager;
            hapticOverlay = view;
            MorsePlayer.setHapticView(view);
        } catch (RuntimeException e) {
            hapticWindowManager = null;
            hapticOverlay = null;
            MorsePlayer.setHapticView(null);
        }
    }

    private void removeHapticOverlay() {
        if (hapticOverlay != null && hapticWindowManager != null) {
            try {
                hapticWindowManager.removeView(hapticOverlay);
            } catch (RuntimeException ignored) {
                // Окно уже могло быть удалено системой.
            }
        }
        hapticWindowManager = null;
        hapticOverlay = null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        VolumeKeyFallback.get(this).setEnabled(false);
        MorsePlayer.cancel();
        MorsePlayer.setHapticView(null);
        removeHapticOverlay();
        super.onDestroy();
    }
}
