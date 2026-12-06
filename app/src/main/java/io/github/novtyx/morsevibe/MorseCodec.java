package io.github.novtyx.morsevibe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Русская азбука Морзе (с дублирующей латиницей, цифрами и знаками)
 * и преобразование текста в тайминги вибрации.
 */
public final class MorseCodec {

    /** Длительность одной "точки" в мс задаётся снаружи, здесь — только коды. */
    private static final Map<Character, String> CODES = new HashMap<>();

    private static void put(String characters, String code) {
        for (int i = 0; i < characters.length(); i++) {
            CODES.put(characters.charAt(i), code);
        }
    }

    static {
        // Русские буквы и совпадающие с ними латинские
        put("АA", ".-");
        put("БB", "-...");
        put("ВW", ".--");
        put("ГG", "--.");
        put("ДD", "-..");
        put("ЕEЁ", ".");
        put("ЖV", "...-");
        put("ЗZ", "--..");
        put("ИI", "..");
        put("ЙJ", ".---");
        put("КK", "-.-");
        put("ЛL", ".-..");
        put("МM", "--");
        put("НN", "-.");
        put("ОO", "---");
        put("ПP", ".--.");
        put("РR", ".-.");
        put("СS", "...");
        put("ТT", "-");
        put("УU", "..-");
        put("ФF", "..-.");
        put("ХH", "....");
        put("ЦC", "-.-.");
        put("Ч", "---.");
        put("Ш", "----");
        put("ЩQ", "--.-");
        put("Ъ", "--.--");
        put("ЫY", "-.--");
        put("ЬX", "-..-");
        put("Э", "..-..");
        put("Ю", "..--");
        put("Я", ".-.-");

        // Украинские буквы (используют те же коды, что и ближайшие русские)
        put("І", "..");
        put("Ї", ".---");
        put("Є", "..-..");
        put("Ґ", "--.");

        // Цифры
        put("0", "-----");
        put("1", ".----");
        put("2", "..---");
        put("3", "...--");
        put("4", "....-");
        put("5", ".....");
        put("6", "-....");
        put("7", "--...");
        put("8", "---..");
        put("9", "----.");

        // Знаки (русская таблица: "!" и "," исторически совпадают)
        put(".", ".-.-.-");
        put(",", "--..--");
        put("?", "..--..");
        put("!", "--..--");
        put(":", "---...");
        put(";", "-.-.-.");
        put("-", "-....-");
        put("/", "-..-.");
        put("(", "-.--.");
        put(")", "-.--.-");
        put("\"", ".-..-.");
        put("'", ".----.");
        put("@", ".--.-.");
        put("+", ".-.-.");
        put("=", "-...-");
        put("_", "..--.-");
        put("$", "...-..-");
    }

    private MorseCodec() {
    }

    /** Код одного символа или null, если символ неподдерживаемый. */
    public static String encodeChar(char raw) {
        char c = Character.toUpperCase(raw);
        switch (c) {
            case 'Ё':
                c = 'Е';
                break;
            case '—':
            case '–':
            case '−':
                c = '-';
                break;
            case '«':
            case '»':
            case '“':
            case '”':
                c = '"';
                break;
            case '…':
                c = '.';
                break;
            case '№':
                return "-.---";
            default:
                break;
        }
        return CODES.get(c);
    }

    /** Человекочитаемый код: буквы через пробел, слова через " / ". */
    public static String toMorse(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        boolean firstWord = true;
        for (String word : text.trim().split("\\s+")) {
            StringBuilder wordCode = new StringBuilder();
            for (int i = 0; i < word.length(); i++) {
                String code = encodeChar(word.charAt(i));
                if (code == null) {
                    continue;
                }
                if (wordCode.length() > 0) {
                    wordCode.append(' ');
                }
                wordCode.append(code);
            }
            if (wordCode.length() == 0) {
                continue;
            }
            if (!firstWord) {
                out.append(" / ");
            }
            out.append(wordCode);
            firstWord = false;
        }
        return out.toString();
    }

    /**
     * Тайминги вибрации в формате VibrationEffect.createWaveform:
     * [задержка, вкл, выкл, вкл, выкл, ...].
     * Точка = 1 юнит, тире = 3, пауза внутри буквы = 1,
     * между буквами = 3, между словами = 7.
     */
    public static long[] buildTimeline(String text, int unitMs) {
        long unit = Math.max(1, unitMs);
        return buildTimeline(text, unit, unit, 3L * unit);
    }

    /**
     * То же самое, но длительности точки и тире задаются отдельно.
     * Паузы всегда считаются от unitMs — так "постукивание" сохраняет ритм,
     * но импульсы остаются короткими и цепкими.
     */
    public static long[] buildTimeline(String text, long unitMs,
                                       long dotMs, long dashMs) {
        List<Long> timeline = new ArrayList<>();
        timeline.add(0L);
        if (text == null || text.trim().isEmpty()) {
            return toArray(timeline);
        }
        long unit = Math.max(1, unitMs);
        long dot = Math.max(1, dotMs);
        long dash = Math.max(1, dashMs);
        boolean firstWord = true;
        for (String word : text.trim().split("\\s+")) {
            List<String> codes = new ArrayList<>();
            for (int i = 0; i < word.length(); i++) {
                String code = encodeChar(word.charAt(i));
                if (code != null) {
                    codes.add(code);
                }
            }
            if (codes.isEmpty()) {
                continue;
            }
            if (!firstWord) {
                timeline.add(7L * unit);
            }
            for (int c = 0; c < codes.size(); c++) {
                if (c > 0) {
                    timeline.add(3L * unit);
                }
                String code = codes.get(c);
                for (int s = 0; s < code.length(); s++) {
                    if (s > 0) {
                        timeline.add(unit);
                    }
                    timeline.add(code.charAt(s) == '-' ? dash : dot);
                }
            }
            firstWord = false;
        }
        return toArray(timeline);
    }

    /**
     * Режет длинную строку на куски не длиннее maxChunkMs, разделяя их
     * только на паузах между буквами/словами, чтобы драйвер вибратора
     * не получал слишком длинный паттерн.
     */
    public static List<long[]> buildChunks(String text, int unitMs, long maxChunkMs) {
        long unit = Math.max(1, unitMs);
        return buildChunks(text, unit, maxChunkMs, unit, 3L * unit);
    }

    public static List<long[]> buildChunks(String text, long unitMs, long maxChunkMs,
                                           long dotMs, long dashMs) {
        List<long[]> chunks = new ArrayList<>();
        long[] timeline = buildTimeline(text, unitMs, dotMs, dashMs);
        if (timeline.length < 2) {
            return chunks;
        }
        long unit = Math.max(1, unitMs);
        List<Long> current = new ArrayList<>();
        current.add(0L);
        long currentDuration = 0;
        long previousOff = 0;
        for (int i = 1; i < timeline.length; i += 2) {
            long on = timeline[i];
            long off = (i + 1 < timeline.length) ? timeline[i + 1] : 0;
            long pairDuration = on + off;
            boolean canSplit = previousOff >= 3L * unit;
            if (currentDuration > 0 && currentDuration + pairDuration > maxChunkMs && canSplit) {
                chunks.add(toArray(current));
                current = new ArrayList<>();
                current.add(0L);
                currentDuration = 0;
            }
            current.add(on);
            if (off > 0) {
                current.add(off);
            }
            currentDuration += pairDuration;
            previousOff = off;
        }
        if (current.size() > 1) {
            chunks.add(toArray(current));
        }
        return chunks;
    }

    /** Один символ морзе и пауза после него для режима системных haptic-эффектов. */
    public static final class HapticToken {
        public final boolean dash;
        public final long pauseAfterMs;

        HapticToken(boolean dash, long pauseAfterMs) {
            this.dash = dash;
            this.pauseAfterMs = pauseAfterMs;
        }
    }

    /**
     * Последовательность символов для режима "постукивание": длительность
     * импульса задаёт сам системный эффект, здесь считается только пауза
     * после символа. 1 юнит — внутри буквы, 3 — между буквами, 7 — между словами.
     */
    public static List<HapticToken> buildTokens(String text, int unitMs) {
        List<HapticToken> tokens = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return tokens;
        }
        long unit = Math.max(1, unitMs);
        for (String word : text.trim().split("\\s+")) {
            List<String> codes = new ArrayList<>();
            for (int i = 0; i < word.length(); i++) {
                String code = encodeChar(word.charAt(i));
                if (code != null) {
                    codes.add(code);
                }
            }
            for (int c = 0; c < codes.size(); c++) {
                String code = codes.get(c);
                for (int s = 0; s < code.length(); s++) {
                    long pause;
                    if (s < code.length() - 1) {
                        pause = unit;
                    } else if (c < codes.size() - 1) {
                        pause = 3L * unit;
                    } else {
                        pause = 7L * unit;
                    }
                    tokens.add(new HapticToken(code.charAt(s) == '-', pause));
                }
            }
        }
        return tokens;
    }

    public static long duration(long[] pattern) {
        long total = 0;
        for (long value : pattern) {
            total += value;
        }
        return total;
    }

    private static long[] toArray(List<Long> values) {
        long[] result = new long[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }
}
