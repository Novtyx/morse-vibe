package io.github.novtyx.morsevibe;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Разбивает вставленный текст на строки по разделителям. */
public final class TextSplitter {

    private TextSplitter() {
    }

    /**
     * Перевод строки разделяет всегда. Дополнительно каждый символ из
     * delimiter считается разделителем. Пустые строки и пробелы по краям
     * отбрасываются.
     */
    public static List<String> split(String text, String delimiter) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        Set<Character> separators = new HashSet<>();
        separators.add('\n');
        separators.add('\r');
        if (delimiter != null) {
            for (int i = 0; i < delimiter.length(); i++) {
                char c = delimiter.charAt(i);
                // Пробельные разделители не имеют смысла: они есть в тексте всегда.
                if (!Character.isWhitespace(c)) {
                    separators.add(c);
                }
            }
        }

        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (separators.contains(c)) {
                flush(result, current);
            } else {
                current.append(c);
            }
        }
        flush(result, current);
        return result;
    }

    private static void flush(List<String> result, StringBuilder current) {
        String line = current.toString().trim();
        if (!line.isEmpty()) {
            result.add(line);
        }
        current.setLength(0);
    }
}
