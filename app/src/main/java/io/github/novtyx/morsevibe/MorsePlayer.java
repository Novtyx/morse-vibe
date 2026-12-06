package io.github.novtyx.morsevibe;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Проигрывает морзе.
 *
 * BUZZ: точки/тире — длинные импульсы waveform.
 * TAP: каждый символ — системный predefined-эффект, выбранный в настройках.
 */
public final class MorsePlayer {

    private static final long MAX_CHUNK_MS = 10_000L;
    private static final long START_DELAY_MS = 120L;
    /** Небольшой запас, чтобы новая вибрация не пришлась на хвост предыдущей. */
    private static final long CHUNK_SAFETY_MS = 50L;

    /** Три тика: дальше списка некуда (режим дребезжания). */
    private static final long[] BOUNDARY_PATTERN = {0, 25, 60, 25, 60, 25};
    /** Один длинный тик: сессия остановлена (режим дребезжания). */
    private static final long[] STOP_PATTERN = {0, 250};

    private static final Object LOCK = new Object();
    private static HandlerThread thread;
    private static Handler handler;
    private static Vibrator vibrator;
    private static PowerManager.WakeLock wakeLock;
    /** 1px accessibility-overlay: нужен для View.performHapticFeedback. */
    @SuppressLint("StaticFieldLeak") // очищается в onDestroy службы
    private static volatile View hapticView;
    private static volatile int generation = 0;

    private MorsePlayer() {
    }

    @SuppressWarnings("deprecation") // VIBRATOR_SERVICE нужен только до Android 12
    public static void init(Context context) {
        synchronized (LOCK) {
            if (handler != null) {
                return;
            }
            Context app = context.getApplicationContext();
            thread = new HandlerThread("MorsePlayer");
            thread.start();
            handler = new Handler(thread.getLooper());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager =
                        (VibratorManager) app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = manager != null ? manager.getDefaultVibrator() : null;
            } else {
                vibrator = (Vibrator) app.getSystemService(Context.VIBRATOR_SERVICE);
            }

            PowerManager powerManager =
                    (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (powerManager != null) {
                wakeLock = powerManager.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK, "MorseVibe:playback");
                wakeLock.setReferenceCounted(false);
            }
        }
    }

    public static boolean hasVibrator(Context context) {
        init(context);
        synchronized (LOCK) {
            return vibrator != null && vibrator.hasVibrator();
        }
    }

    /** Вызывается службой: даёт View для HapticFeedbackConstants. */
    public static void setHapticView(View view) {
        hapticView = view;
    }

    /** Живая проверка скорости: проигрывает "СОС". */
    public static void playCheck(Context context, int unitMs, boolean tapMode) {
        SessionState state = SessionState.get(context);
        if (tapMode) {
            playTapSequence(context, "СОС", unitMs,
                    state.getDotEffectIndex(), state.getDashEffectIndex(),
                    state.getLineDelayMs());
        } else {
            playPattern(context, buildVibratePattern("СОС", unitMs),
                    state.getLineDelayMs());
        }
    }

    /** "Дальше нельзя". */
    public static void playBoundary(Context context, boolean tapMode) {
        if (tapMode) {
            playSingleEffect(context,
                    SessionState.get(context).getBoundaryEffectIndex());
        } else {
            playPattern(context, new ArrayList<>(List.of(BOUNDARY_PATTERN)), 0L);
        }
    }

    /** Остановка сессии. */
    public static void playStopCue(Context context, boolean tapMode) {
        if (tapMode) {
            playSingleEffect(context, SessionState.get(context).getStopEffectIndex());
        } else {
            playPattern(context, new ArrayList<>(List.of(STOP_PATTERN)), 0L);
        }
    }

    /** Одиночный эффект для предпросмотра в настройках. */
    public static void playEffect(Context context, int effectIndex) {
        playSingleEffect(context, effectIndex);
    }

    /**
     * Проигрывает строку.
     */
    public static void playText(Context context, String text, int unitMs,
                                boolean tapMode) {
        SessionState state = SessionState.get(context);
        if (tapMode) {
            playTapSequence(context, text, unitMs,
                    state.getDotEffectIndex(), state.getDashEffectIndex(),
                    state.getLineDelayMs());
        } else {
            playPattern(context, buildVibratePattern(text, unitMs),
                    state.getLineDelayMs());
        }
    }

    private static List<long[]> buildVibratePattern(String text, int unitMs) {
        return MorseCodec.buildChunks(text, unitMs, MAX_CHUNK_MS);
    }

    private static void playPattern(Context context, List<long[]> chunks,
                                    long extraDelayMs) {
        init(context);
        if (chunks.isEmpty()) {
            return;
        }
        cancel();
        synchronized (LOCK) {
            if (handler == null || vibrator == null) {
                return;
            }
            long total = 0;
            for (long[] chunk : chunks) {
                total += MorseCodec.duration(chunk);
            }
            if (wakeLock != null) {
                wakeLock.acquire(total + extraDelayMs + 3_000L);
            }

            final int myGeneration = ++generation;
            final long startAt = SystemClock.uptimeMillis()
                    + START_DELAY_MS + extraDelayMs;
            final Runnable player = new Runnable() {
                private int index = 0;
                private long at = startAt;

                @Override
                public void run() {
                    if (myGeneration != generation) {
                        return;
                    }
                    if (index >= chunks.size()) {
                        synchronized (LOCK) {
                            if (myGeneration == generation) {
                                releaseWakeLockLocked();
                            }
                        }
                        return;
                    }
                    long[] chunk = chunks.get(index++);
                    vibrateWaveform(chunk);
                    at += MorseCodec.duration(chunk) + CHUNK_SAFETY_MS;
                    if (handler != null) {
                        handler.postAtTime(this, at);
                    }
                }
            };
            handler.postAtTime(player, startAt);
        }
    }

    private static void playTapSequence(Context context, String text, int unitMs,
                                        int dotEffectIndex, int dashEffectIndex,
                                        long extraDelayMs) {
        init(context);
        final List<MorseCodec.HapticToken> tokens = MorseCodec.buildTokens(text, unitMs);
        if (tokens.isEmpty()) {
            return;
        }
        final HapticEffects.Entry dotEffect = HapticEffects.get(dotEffectIndex);
        final HapticEffects.Entry dashEffect = HapticEffects.get(dashEffectIndex);
        cancel();
        synchronized (LOCK) {
            if (handler == null || vibrator == null) {
                return;
            }
            long total = 0;
            for (MorseCodec.HapticToken token : tokens) {
                total += token.pauseAfterMs;
            }
            if (wakeLock != null) {
                wakeLock.acquire(total + extraDelayMs + 3_000L);
            }

            final int myGeneration = ++generation;
            final long startAt = SystemClock.uptimeMillis()
                    + START_DELAY_MS + extraDelayMs;
            final Runnable player = new Runnable() {
                private int index = 0;
                private long at = startAt;

                @Override
                public void run() {
                    if (myGeneration != generation) {
                        return;
                    }
                    if (index >= tokens.size()) {
                        synchronized (LOCK) {
                            if (myGeneration == generation) {
                                releaseWakeLockLocked();
                            }
                        }
                        return;
                    }
                    MorseCodec.HapticToken token = tokens.get(index++);
                    playEffectEntry(token.dash ? dashEffect : dotEffect);
                    at += token.pauseAfterMs;
                    if (handler != null) {
                        handler.postAtTime(this, at);
                    }
                }
            };
            handler.postAtTime(player, startAt);
        }
    }

    /** Одиночный эффект: граница списка, остановка, предпросмотр. */
    private static void playSingleEffect(Context context, int effectIndex) {
        init(context);
        final HapticEffects.Entry entry = HapticEffects.get(effectIndex);
        synchronized (LOCK) {
            generation++;
            if (handler != null) {
                handler.removeCallbacksAndMessages(null);
            }
            releaseWakeLockLocked();
            playEffectEntry(entry);
        }
    }

    private static void playEffectEntry(HapticEffects.Entry entry) {
        if (entry.type == HapticEffects.TYPE_PREDEFINED) {
            vibratePredefined(entry.id);
        } else {
            vibrateFeedback(entry.id, entry.fallbackEffect);
        }
    }

    /**
     * HapticFeedbackConstants играются только через attached View.
     * Вызов уходит на main thread; при отказе — predefined-фолбэк.
     */
    private static void vibrateFeedback(final int feedbackConstant,
                                        final int fallbackEffect) {
        final View view = hapticView;
        if (view != null) {
            boolean posted = view.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!view.performHapticFeedback(feedbackConstant)) {
                            vibratePredefined(fallbackEffect);
                        }
                    } catch (RuntimeException e) {
                        vibratePredefined(fallbackEffect);
                    }
                }
            });
            if (posted) {
                return;
            }
        }
        vibratePredefined(fallbackEffect);
    }

    /** Прерывает текущее проигрывание. */
    public static void cancel() {
        synchronized (LOCK) {
            generation++;
            if (handler != null) {
                handler.removeCallbacksAndMessages(null);
            }
            if (vibrator != null) {
                vibrator.cancel();
            }
            releaseWakeLockLocked();
        }
    }

    private static void releaseWakeLockLocked() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    private static void vibrateWaveform(long[] pattern) {
        Vibrator v = vibrator;
        if (v == null) {
            return;
        }
        vibrate(v, VibrationEffect.createWaveform(pattern, -1));
    }

    private static void vibratePredefined(int effectId) {
        Vibrator v = vibrator;
        if (v == null) {
            return;
        }
        vibrate(v, VibrationEffect.createPredefined(effectId));
    }

    @SuppressWarnings("deprecation") // AudioAttributes-вариант нужен только до Android 13
    private static void vibrate(Vibrator v, VibrationEffect effect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            VibrationAttributes attributes = new VibrationAttributes.Builder()
                    // USAGE_ALARM вибрирует даже в беззвучном режиме.
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build();
            v.vibrate(effect, attributes);
        } else {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            v.vibrate(effect, attributes);
        }
    }
}
