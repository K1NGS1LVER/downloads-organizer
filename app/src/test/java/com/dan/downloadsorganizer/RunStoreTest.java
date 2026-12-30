package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RunStoreTest {

    @Test
    public void roundTripsMovesWithSpecialCharacters() {
        List<OrganizerEngine.Move> moves = Arrays.asList(
                new OrganizerEngine.Move("a b.opus", "/sdcard/Download/a b.opus",
                        "/sdcard/Download/Things/Audio staging /a b.opus", "Audio staging"),
                new OrganizerEngine.Move("résumé (1).pdf", "/x/one\ttwo\nthree",
                        "/y/one\ttwo\nthree", "Certificates"));
        String encoded = RunStore.serialize(moves);
        List<OrganizerEngine.Move> decoded = RunStore.parse(encoded);
        assertEquals(2, decoded.size());
        for (int i = 0; i < moves.size(); i++) {
            assertEquals(moves.get(i).filename, decoded.get(i).filename);
            assertEquals(moves.get(i).sourcePath, decoded.get(i).sourcePath);
            assertEquals(moves.get(i).destPath, decoded.get(i).destPath);
            assertEquals(moves.get(i).category, decoded.get(i).category);
        }
    }

    @Test
    public void emptyNullAndMalformedDataReturnsEmpty() {
        assertTrue(RunStore.parse(null).isEmpty());
        assertTrue(RunStore.parse("").isEmpty());
        assertTrue(RunStore.parse("broken-line-without-tabs").isEmpty());
        assertEquals("", RunStore.serialize(new ArrayList<>()));
    }
}
