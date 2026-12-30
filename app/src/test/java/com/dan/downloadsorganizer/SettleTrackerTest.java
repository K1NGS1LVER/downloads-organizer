package com.dan.downloadsorganizer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Map;

public class SettleTrackerTest {

    @Test
    public void firesOnceAfterQuietPeriod() {
        SettleTracker tracker = new SettleTracker(5_000L);
        Map<String, String> snapshot = Map.of("a.apk", "10:1");
        assertFalse(tracker.observe(snapshot, 1_000L));
        assertTrue(tracker.isPending());
        assertFalse(tracker.observe(snapshot, 5_000L));
        assertTrue(tracker.observe(snapshot, 6_000L));
        assertFalse(tracker.observe(snapshot, 8_000L));
        assertFalse(tracker.isPending());
    }

    @Test
    public void changingOrEmptySnapshotResetsQuietTimer() {
        SettleTracker tracker = new SettleTracker(5_000L);
        assertFalse(tracker.observe(Map.of("a.apk", "10:1"), 1_000L));
        assertFalse(tracker.observe(Map.of("a.apk", "11:2"), 3_000L));
        assertFalse(tracker.observe(Map.of(), 4_000L));
        assertFalse(tracker.isPending());
        assertFalse(tracker.observe(Map.of("b.zip", "5:4"), 5_000L));
        assertFalse(tracker.observe(Map.of("b.zip", "5:4"), 9_000L));
        assertTrue(tracker.observe(Map.of("b.zip", "5:4"), 10_000L));
    }

    @Test
    public void firesAgainForNextBatch() {
        SettleTracker tracker = new SettleTracker(1_000L);
        Map<String, String> snapshot = Map.of("a.pdf", "1:1");
        tracker.observe(snapshot, 0L);
        tracker.observe(snapshot, 500L);
        assertTrue(tracker.observe(snapshot, 1_000L));

        assertFalse(tracker.observe(Map.of(), 1_200L));
        Map<String, String> next = Map.of("b.pdf", "2:2");
        assertFalse(tracker.observe(next, 2_000L));
        assertFalse(tracker.observe(next, 2_500L));
        assertTrue(tracker.observe(next, 3_000L));
    }
}
