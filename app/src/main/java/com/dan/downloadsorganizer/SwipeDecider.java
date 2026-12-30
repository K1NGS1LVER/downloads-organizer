package com.dan.downloadsorganizer;

/** Pure gesture threshold logic for the swipe reviewer. */
public final class SwipeDecider {

    public enum Action {
        KEEP, DELETE, PROTECT
    }

    private SwipeDecider() {
    }

    public static Action decide(float dx, float dy, float width, float height) {
        if (width <= 0f || height <= 0f) {
            return null;
        }
        float absX = Math.abs(dx);
        float absY = Math.abs(dy);
        float horizontalThreshold = width * 0.28f;
        float verticalThreshold = height * 0.25f;
        if (absX >= horizontalThreshold && absX >= absY) {
            return dx > 0f ? Action.KEEP : Action.DELETE;
        }
        if (dy < 0f && absY >= verticalThreshold && absY > absX) {
            return Action.PROTECT;
        }
        return null;
    }
}
