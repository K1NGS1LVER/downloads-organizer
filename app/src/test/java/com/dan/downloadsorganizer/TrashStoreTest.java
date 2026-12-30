package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class TrashStoreTest {

    @Test
    public void roundTripsRecordsWithSpecialCharacters() {
        List<TrashEntry> entries = List.of(
                new TrashEntry("/sdcard/Download/Things/Useful/a\tb.txt",
                        "/sdcard/Download/.OrganizerTrash/100__a.txt", 100L),
                new TrashEntry("/orig/ē.pdf", "/trash/200__ē.pdf", 200L));
        List<TrashEntry> parsed = TrashStore.parse(TrashStore.serialize(entries));
        assertEquals(2, parsed.size());
        assertEquals(entries.get(0).originalPath, parsed.get(0).originalPath);
        assertEquals(entries.get(0).trashPath, parsed.get(0).trashPath);
        assertEquals(100L, parsed.get(0).deletedAt);
        assertEquals(entries.get(1).originalPath, parsed.get(1).originalPath);
    }

    @Test
    public void emptyAndMalformedDataReturnEmptyList() {
        assertTrue(TrashStore.parse("").isEmpty());
        assertTrue(TrashStore.parse(null).isEmpty());
        assertTrue(TrashStore.parse("bad\tline").isEmpty());
        assertTrue(TrashStore.parse("a\tb\tnotanumber").isEmpty());
        assertEquals("", TrashStore.serialize(List.of()));
    }
}
