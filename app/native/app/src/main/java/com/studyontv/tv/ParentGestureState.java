package com.studyontv.tv;

/** Native key state only. No Android APIs, credential matching, or visible feedback. */
final class ParentGestureState {
    static final int DOWN = 0, UP = 1;
    static final int OK = 0, U = 1, D = 2, L = 3, R = 4, OTHER = 5;
    static final long HOLD_MS = 2000, INPUT_MS = 12000;
    static final int CONSUMED = 1, SHORT_OK = 2, CUE = 4;
    static final class Result {
        final int flags;
        final String attempt;
        Result(int flags, String attempt) { this.flags = flags; this.attempt = attempt; }
        boolean consumed() { return (flags & CONSUMED) != 0; }
    }
    private final int length;
    private boolean holding, armed, released;
    private long heldAt, expiresAt;
    private final StringBuilder sequence = new StringBuilder();
    ParentGestureState(int length) {
        if (length < 8 || length > 16) throw new IllegalArgumentException("Gesture length");
        this.length = length;
    }
    void reset() {
        holding = armed = released = false;
        heldAt = expiresAt = 0;
        sequence.setLength(0);
    }
    boolean waitingForHold() { return holding && !armed; }
    boolean active() { return holding || armed; }
    Result longPress(long now) {
        if (!holding || armed || now - heldAt < HOLD_MS) return new Result(0, null);
        armed = true;
        expiresAt = now + INPUT_MS;
        return new Result(CONSUMED | CUE, null);
    }
    Result key(int action, int key, int repeat, long now) {
        if (armed) {
            if (now >= expiresAt) { reset(); return new Result(CONSUMED, null); }
            if (!released) {
                if (action == UP && key == OK) released = true;
                return new Result(CONSUMED, null);
            }
            if (action == UP || repeat != 0) return new Result(CONSUMED, null);
            if (key < U || key > R) { reset(); return new Result(CONSUMED, null); }
            sequence.append((char) ('0' + key));
            if (sequence.length() == length) {
                String attempt = sequence.toString();
                reset();
                return new Result(CONSUMED, attempt);
            }
            return new Result(CONSUMED, null);
        }
        if (key == OK) {
            if (action == DOWN) {
                if (repeat == 0 && !holding) { holding = true; heldAt = now; }
                return new Result(CONSUMED, null);
            }
            if (action == UP && holding && now - heldAt >= HOLD_MS) {
                Result result = longPress(now);
                released = true;
                return result;
            }
            if (action == UP && holding) {
                reset();
                return new Result(CONSUMED | SHORT_OK, null);
            }
            return new Result(CONSUMED, null);
        }
        if (holding) reset();
        return new Result(0, null);
    }
}
