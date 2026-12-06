package io.github.novtyx.morsevibe;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MorseCodecTest {

    @Test
    public void russianLetters() {
        assertEquals(".-", MorseCodec.encodeChar('А'));
        assertEquals("-...", MorseCodec.encodeChar('Б'));
        assertEquals(".-.-", MorseCodec.encodeChar('Я'));
        assertEquals("-.--", MorseCodec.encodeChar('Ы'));
        assertEquals("--.--", MorseCodec.encodeChar('Ъ'));
        assertEquals("..-..", MorseCodec.encodeChar('Э'));
    }

    @Test
    public void yoAndCaseAreNormalized() {
        assertEquals(".", MorseCodec.encodeChar('Ё'));
        assertEquals(".", MorseCodec.encodeChar('е'));
        assertEquals(".", MorseCodec.encodeChar('E'));
    }

    @Test
    public void latinAndDigits() {
        assertEquals(".-", MorseCodec.encodeChar('A'));
        assertEquals("-.-.", MorseCodec.encodeChar('C'));
        assertEquals(".----", MorseCodec.encodeChar('1'));
        assertEquals("-----", MorseCodec.encodeChar('0'));
    }

    @Test
    public void displayText() {
        assertEquals("... --- ...", MorseCodec.toMorse("СОС"));
        assertEquals(".- / -...", MorseCodec.toMorse("а б"));
        assertEquals("", MorseCodec.toMorse("  "));
    }

    @Test
    public void unknownCharactersAreSkipped() {
        assertEquals(".-", MorseCodec.toMorse("а😀"));
    }

    @Test
    public void singleLetterTimeline() {
        assertArrayEquals(new long[]{0, 100}, MorseCodec.buildTimeline("Е", 100));
    }

    @Test
    public void letterGapIsThreeUnits() {
        assertArrayEquals(new long[]{0, 100, 300, 100},
                MorseCodec.buildTimeline("ЕЕ", 100));
    }

    @Test
    public void wordGapIsSevenUnits() {
        assertArrayEquals(new long[]{0, 100, 700, 100},
                MorseCodec.buildTimeline("Е Е", 100));
    }

    @Test
    public void dashIsThreeUnits() {
        assertArrayEquals(new long[]{0, 300}, MorseCodec.buildTimeline("Т", 100));
    }

    @Test
    public void tapPulsesAreShorterButRhythmIsKept() {
        // Е = точка (15 мс), пауза между буквами 3 юнита (300 мс), Т = тире (45 мс)
        assertArrayEquals(new long[]{0, 15, 300, 45},
                MorseCodec.buildTimeline("ЕТ", 100, 15, 45));
    }

    @Test
    public void tapChunksPreserveTotalDuration() {
        String text = "привет мир";
        long expected = MorseCodec.duration(MorseCodec.buildTimeline(text, 80, 20, 60));
        long actual = 0;
        for (long[] chunk : MorseCodec.buildChunks(text, 80, 1_000, 20, 60)) {
            actual += MorseCodec.duration(chunk);
        }
        assertEquals(expected, actual);
    }

    @Test
    public void ukrainianLettersAndTypography() {
        assertEquals("..", MorseCodec.encodeChar('І'));
        assertEquals(".---", MorseCodec.encodeChar('Ї'));
        assertEquals("..-..", MorseCodec.encodeChar('Є'));
        assertEquals("-....-", MorseCodec.encodeChar('—'));
        assertEquals(".-..-.", MorseCodec.encodeChar('«'));
        assertEquals(".-.-.-", MorseCodec.encodeChar('…'));
    }

    @Test
    public void hapticTokensFollowRhythm() {
        List<MorseCodec.HapticToken> tokens = MorseCodec.buildTokens("ЕТ", 100);
        assertEquals(2, tokens.size());
        assertFalse(tokens.get(0).dash);
        assertEquals(300, tokens.get(0).pauseAfterMs);
        assertTrue(tokens.get(1).dash);
        assertEquals(700, tokens.get(1).pauseAfterMs);
    }

    @Test
    public void hapticTokensUseWordGap() {
        List<MorseCodec.HapticToken> tokens = MorseCodec.buildTokens("Е Е", 100);
        assertEquals(2, tokens.size());
        assertEquals(700, tokens.get(0).pauseAfterMs);
    }

    @Test
    public void hapticTokensSkipUnknownCharacters() {
        assertTrue(MorseCodec.buildTokens("😀", 100).isEmpty());
        assertEquals(1, MorseCodec.buildTokens("😀Е", 100).size());
    }

    @Test
    public void chunksPreserveTotalDuration() {
        String text = "привет мир это довольно длинная строка для проверки";
        long expected = MorseCodec.duration(MorseCodec.buildTimeline(text, 80));
        List<long[]> chunks = MorseCodec.buildChunks(text, 80, 1_000);
        long actual = 0;
        for (long[] chunk : chunks) {
            actual += MorseCodec.duration(chunk);
        }
        assertEquals(expected, actual);
        assertTrue(chunks.size() > 1);
    }

    @Test
    public void emptyTextHasNoChunks() {
        assertTrue(MorseCodec.buildChunks("", 80, 1_000).isEmpty());
    }
}
