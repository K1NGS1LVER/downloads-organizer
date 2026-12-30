package com.dan.downloadsorganizer;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Debounces a changing directory snapshot until it stays stable for the settle time. */
public final class SettleTracker {

    private final long settleMs;
    private Map<String, String> last = Collections.emptyMap();
    private long quietSince = -1L;
    private boolean pending = false;
    private boolean fired = false;

    public SettleTracker(long settleMs) {
        this.settleMs = settleMs;
    }

    /**
     * Feeds a snapshot of loose files and their size/mtime stamps.
     * Returns true once when the snapshot becomes non-empty and unchanged for settleMs.
     */
    public boolean observe(Map<String, String> current, long now) {
        Map<String, String> snapshot = current == null ? Collections.emptyMap() : new HashMap<>(current);
        if (snapshot.isEmpty()) {
            last = snapshot;
            quietSince = now;
            pending = false;
            fired = false;
            return false;
        }
        if (!snapshot.equals(last)) {
            last = snapshot;
            quietSince = now;
            pending = true;
            fired = false;
            return false;
        }
        if (!pending) {
            pending = true;
            quietSince = now;
            return false;
        }
        if (!fired && now - quietSince >= settleMs) {
            fired = true;
            return true;
        }
        return false;
    }

    /** True while a non-empty batch is waiting for its settle timer. */
    public boolean isPending() {
        return pending && !fired;
    }
}
