package com.studyontv.tv;

/** Ordinary confirmation only. One answer per physical press, independent of repeat metadata. */
final class ConfirmPressState {
    private boolean down;
    boolean consume(int action, int repeatCount) {
        if (action == 1) { down = false; return true; }
        if (action != 0) return true;
        boolean repeated = down || repeatCount > 0;
        down = true;
        return repeated;
    }
    void reset() { down = false; }
}
