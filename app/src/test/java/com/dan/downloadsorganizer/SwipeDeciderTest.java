package com.dan.downloadsorganizer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SwipeDeciderTest {

    @Test
    public void horizontalThresholdsDecideCollision() {
        assertEquals(SwipeDecider.Action.KEEP, SwipeDecider.decide(280f, 0f, 1000f, 1000f));
        assertEquals(SwipeDecider.Action.DELETE, SwipeDecider.decide(-280f, 0f, 1000f, 1000f));
        assertNull(SwipeDecider.decide(279f, 0f, 1000f, 1000f));
        assertNull(SwipeDecider.decide(-279f, 0f, 1000f, 1000f));
    }

    @Test
    public void upwardSwipeProtectsOnlyWhenMoreVertical() {
        assertEquals(SwipeDecider.Action.PROTECT, SwipeDecider.decide(0f, -250f, 1000f, 1000f));
        assertEquals(SwipeDecider.Action.PROTECT, SwipeDecider.decide(100f, -300f, 1000f, 1000f));
        assertNull(SwipeDecider.decide(0f, 300f, 1000f, 1000f));
        assertNull(SwipeDecider.decide(0f, -249f, 1000f, 1000f));
    }

    @Test
    public void horizontalWinsWhenBothPassThreshold() {
        assertEquals(SwipeDecider.Action.KEEP, SwipeDecider.decide(300f, -250f, 1000f, 1000f));
        assertEquals(SwipeDecider.Action.DELETE, SwipeDecider.decide(-300f, -250f, 1000f, 1000f));
    }

    @Test
    public void invalidSizeReturnsNull() {
        assertNull(SwipeDecider.decide(500f, 0f, 0f, 1000f));
        assertNull(SwipeDecider.decide(500f, 0f, 1000f, 0f));
    }
}
