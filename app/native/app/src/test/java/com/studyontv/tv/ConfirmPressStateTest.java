package com.studyontv.tv;

import org.junit.Test;
import static org.junit.Assert.*;

public class ConfirmPressStateTest {
    @Test public void onePhysicalHoldCannotSelectFollowingQuestions() {
        ConfirmPressState s = new ConfirmPressState();
        assertFalse(s.consume(0, 0));
        for (int i=0;i<100;i++) assertTrue(s.consume(0, i));
        assertTrue(s.consume(1, 0));
        assertFalse(s.consume(0, 0));
        assertTrue(s.consume(1, 0));
    }
    @Test public void separatePressesEachSelectOnce() {
        ConfirmPressState s = new ConfirmPressState();
        for (int i=0;i<10;i++) { assertFalse(s.consume(0,0)); assertTrue(s.consume(1,0)); }
    }
    @Test public void continuingRepeatAfterFocusResetDoesNotSelect() {
        ConfirmPressState s = new ConfirmPressState();
        s.consume(0,0);s.reset();assertTrue(s.consume(0,4));assertTrue(s.consume(1,0));
        assertFalse(s.consume(0,0));
    }
    @Test public void resetAfterUnfinishedPressAllowsNewPress() {
        ConfirmPressState s = new ConfirmPressState();
        s.consume(0,0);s.reset();assertFalse(s.consume(0,0));
    }
}
