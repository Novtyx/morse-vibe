package io.github.novtyx.morsevibe;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TextSplitterTest {

    @Test
    public void splitsByDollar() {
        List<String> lines = TextSplitter.split("гав$мяв", "$");
        assertEquals(2, lines.size());
        assertEquals("гав", lines.get(0));
        assertEquals("мяв", lines.get(1));
    }

    @Test
    public void splitsByNewLines() {
        List<String> lines = TextSplitter.split("раз\nдва\r\nтри", "$");
        assertEquals(3, lines.size());
        assertEquals("три", lines.get(2));
    }

    @Test
    public void trimsAndSkipsEmptyParts() {
        List<String> lines = TextSplitter.split("  a $ \n $ b  ", "$");
        assertEquals(2, lines.size());
        assertEquals("a", lines.get(0));
        assertEquals("b", lines.get(1));
    }

    @Test
    public void supportsSeveralDelimiterCharacters() {
        List<String> lines = TextSplitter.split("a$b;c", "$;");
        assertEquals(3, lines.size());
    }

    @Test
    public void emptyDelimiterStillSplitsByNewLine() {
        List<String> lines = TextSplitter.split("a$b\nc", "");
        assertEquals(2, lines.size());
        assertEquals("a$b", lines.get(0));
    }

    @Test
    public void emptyTextGivesNoLines() {
        assertTrue(TextSplitter.split("", "$").isEmpty());
        assertTrue(TextSplitter.split(null, "$").isEmpty());
    }
}
