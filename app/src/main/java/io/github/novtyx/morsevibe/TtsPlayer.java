package io.github.novtyx.morsevibe;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import java.util.Locale;

/** Озвучивание строк через TextToSpeech. */
public final class TtsPlayer {

    private static TextToSpeech tts;
    private static boolean ready = false;
    private static boolean failed = false;
    private static String pendingText;
    private static Context appContext;

    private TtsPlayer() {
    }

    public static void init(Context context) {
        if (tts != null || failed) {
            return;
        }
        appContext = context.getApplicationContext();
        tts = new TextToSpeech(appContext, status -> {
            if (status != TextToSpeech.SUCCESS) {
                failed = true;
                showUnavailable();
                return;
            }
            int result = tts.setLanguage(Locale.forLanguageTag("ru-RU"));
            if (result == TextToSpeech.LANG_MISSING_DATA
                    || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                result = tts.setLanguage(Locale.getDefault());
            }
            if (result == TextToSpeech.LANG_MISSING_DATA
                    || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                failed = true;
                showUnavailable();
                return;
            }
            tts.setSpeechRate(1.0f);
            ready = true;
            if (pendingText != null) {
                String text = pendingText;
                pendingText = null;
                speakNow(text);
            }
        });
    }

    /** Озвучить текст, оборвав предыдущую фразу. */
    public static void speak(Context context, String text) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        init(context);
        if (!ready) {
            pendingText = text;
            return;
        }
        speakNow(text);
    }

    public static void stop() {
        pendingText = null;
        if (tts != null) {
            tts.stop();
        }
    }

    private static void speakNow(String text) {
        if (tts == null) {
            return;
        }
        tts.stop();
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vibration-time-line");
    }

    private static void showUnavailable() {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (appContext != null) {
                Toast.makeText(appContext, R.string.tts_unavailable,
                        Toast.LENGTH_LONG).show();
            }
        });
    }
}
