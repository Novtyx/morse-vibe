package io.github.novtyx.morsevibe;

import android.content.Context;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * ЭКСПЕРИМЕНТ для MIUI/HyperOS.
 *
 * Когда дисплей выключен, прошивка не отдаёт кнопки громкости
 * accessibility-службе — зато системная громкость всё равно меняется.
 * Здесь мы наблюдаем за настройками системной громкости, определяем
 * направление, делаем переход и возвращаем громкость на место.
 *
 * Ограничения: при крайних значениях громкости событие не придёт;
 * возможны звук/панель громкости; остановить сессию можно только
 * после включения экрана. Поэтому по умолчанию выключено.
 */
public final class VolumeKeyFallback {

    private static final int[] STREAMS = {
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_ALARM,
            AudioManager.STREAM_SYSTEM
    };

    private static VolumeKeyFallback instance;

    private final Context appContext;
    private final AudioManager audioManager;
    private final PowerManager powerManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ContentObserver observer;

    private boolean registered = false;
    private int[] lastVolumes;

    public static synchronized VolumeKeyFallback get(Context context) {
        if (instance == null) {
            instance = new VolumeKeyFallback(context.getApplicationContext());
        }
        return instance;
    }

    private VolumeKeyFallback(Context context) {
        appContext = context;
        audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        powerManager = (PowerManager) appContext.getSystemService(Context.POWER_SERVICE);
        lastVolumes = readVolumes();
        observer = new ContentObserver(handler) {
            @Override
            public void onChange(boolean selfChange) {
                handleVolumeSettingsChanged();
            }

            @Override
            public void onChange(boolean selfChange, Uri uri) {
                handleVolumeSettingsChanged();
            }
        };
    }

    public void setEnabled(boolean enabled) {
        if (enabled) {
            register();
        } else {
            unregister();
        }
    }

    private void register() {
        if (registered) {
            lastVolumes = readVolumes();
            return;
        }
        try {
            appContext.getContentResolver().registerContentObserver(
                    Settings.System.CONTENT_URI, true, observer);
            registered = true;
            lastVolumes = readVolumes();
        } catch (RuntimeException ignored) {
            registered = false;
        }
    }

    private void unregister() {
        if (!registered) {
            return;
        }
        try {
            appContext.getContentResolver().unregisterContentObserver(observer);
        } catch (RuntimeException ignored) {
            // Уже отписан.
        }
        registered = false;
    }

    private void handleVolumeSettingsChanged() {
        if (audioManager == null || powerManager == null) {
            return;
        }
        int[] current = readVolumes();

        SessionState state = SessionState.get(appContext);
        if (powerManager.isInteractive()
                || !state.isActive()
                || !state.isScreenOffFallbackEnabled()) {
            lastVolumes = current;
            return;
        }

        int changed = -1;
        boolean increased = false;
        for (int i = 0; i < STREAMS.length; i++) {
            if (current[i] != lastVolumes[i]) {
                changed = i;
                increased = current[i] > lastVolumes[i];
                break;
            }
        }
        if (changed < 0) {
            return;
        }

        int oldVolume = lastVolumes[changed];
        if (increased) {
            SessionController.next(appContext);
        } else {
            SessionController.prev(appContext);
        }

        // Возвращаем громкость назад. Событие от собственного restore
        // не вызовет перехода: lastVolumes уже равен целевому значению.
        lastVolumes[changed] = oldVolume;
        try {
            audioManager.setStreamVolume(STREAMS[changed], oldVolume, 0);
        } catch (RuntimeException ignored) {
            // Например, DND запретил менять громкость.
        }
    }

    private int[] readVolumes() {
        int[] volumes = new int[STREAMS.length];
        if (audioManager == null) {
            return volumes;
        }
        for (int i = 0; i < STREAMS.length; i++) {
            volumes[i] = audioManager.getStreamVolume(STREAMS[i]);
        }
        return volumes;
    }
}
