package com.studyontv.tv;

/** Persist these two values in private preferences after every complete comparison. */
final class ParentGestureThrottle {
    static final int MAX_FAILURES = 5;
    static final long COOLDOWN_MS = 5 * 60 * 1000L;
    final int failures;
    final long blockedUntil;
    ParentGestureThrottle(int failures, long blockedUntil) {
        this.failures = Math.max(0, Math.min(MAX_FAILURES - 1, failures));
        this.blockedUntil = Math.max(0, blockedUntil);
    }
    boolean allowed(long now) { return now >= blockedUntil; }
    ParentGestureThrottle failed(long now) {
        if (!allowed(now)) return this;
        return failures + 1 >= MAX_FAILURES
            ? new ParentGestureThrottle(0, now + COOLDOWN_MS)
            : new ParentGestureThrottle(failures + 1, 0);
    }
}
