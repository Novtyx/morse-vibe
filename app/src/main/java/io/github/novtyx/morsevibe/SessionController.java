package io.github.novtyx.morsevibe;

import android.content.Context;

import java.util.List;

/** Единая точка навигации: используется и UI, и сервисом кнопок. */
public final class SessionController {

    private SessionController() {
    }

    public static void start(Context context, String text, String delimiter, int unitMs) {
        SessionState state = SessionState.get(context);
        List<String> lines = TextSplitter.split(text, delimiter);
        if (lines.isEmpty()) {
            return;
        }
        state.startSession(lines, unitMs);
        playCurrent(context);
    }

    public static void playCurrent(Context context) {
        SessionState state = SessionState.get(context);
        if (!state.isActive()) {
            return;
        }
        if (SessionState.MODE_TTS.equals(state.getHapticMode())) {
            TtsPlayer.speak(context, state.getCurrentLine());
            return;
        }
        boolean tapMode = SessionState.MODE_TAP.equals(state.getHapticMode());
        MorsePlayer.playText(context, state.getCurrentLine(), state.getUnitMs(), tapMode);
    }

    public static void next(Context context) {
        SessionState state = SessionState.get(context);
        if (!state.isActive()) {
            return;
        }
        if (state.moveNext()) {
            playCurrent(context);
            return;
        }
        if (SessionState.MODE_TTS.equals(state.getHapticMode())) {
            TtsPlayer.speak(context, context.getString(R.string.tts_boundary_end));
        } else {
            MorsePlayer.playBoundary(context,
                    SessionState.MODE_TAP.equals(state.getHapticMode()));
        }
    }

    public static void prev(Context context) {
        SessionState state = SessionState.get(context);
        if (!state.isActive()) {
            return;
        }
        if (state.movePrev()) {
            playCurrent(context);
            return;
        }
        if (SessionState.MODE_TTS.equals(state.getHapticMode())) {
            TtsPlayer.speak(context, context.getString(R.string.tts_boundary_start));
        } else {
            MorsePlayer.playBoundary(context,
                    SessionState.MODE_TAP.equals(state.getHapticMode()));
        }
    }

    public static void replay(Context context) {
        playCurrent(context);
    }

    public static void stop(Context context) {
        SessionState state = SessionState.get(context);
        boolean ttsMode = SessionState.MODE_TTS.equals(state.getHapticMode());
        boolean tapMode = SessionState.MODE_TAP.equals(state.getHapticMode());
        state.stopSession();
        SessionKeepAliveService.stop(context);
        TtsPlayer.stop();
        if (!ttsMode) {
            MorsePlayer.playStopCue(context, tapMode);
        }
    }
}
