package dev.danielstephenson.arbor.heraldry;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** At most {@code max} maps per player in any {@code windowMillis}. In memory; the caller passes the time. Pure code. */
final class IssueLimiter {
    private final int max;
    private final long windowMillis;
    private final Map<UUID, ArrayDeque<Long>> issued = new HashMap<>();

    IssueLimiter(int max, long windowMillis) {
        this.max = Math.max(1, max);
        this.windowMillis = Math.max(1, windowMillis);
    }

    /** Records one issue and returns 0, or returns how many milliseconds until another is allowed (nothing is recorded). */
    long tryIssue(UUID who, long nowMillis) {
        ArrayDeque<Long> q = issued.computeIfAbsent(who, k -> new ArrayDeque<>());
        while (!q.isEmpty() && nowMillis - q.peekFirst() >= windowMillis) {
            q.pollFirst();
        }
        if (q.size() >= max) {
            return windowMillis - (nowMillis - q.peekFirst());
        }
        q.addLast(nowMillis);
        return 0;
    }
}
