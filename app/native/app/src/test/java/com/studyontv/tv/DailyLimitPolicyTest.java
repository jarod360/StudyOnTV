package com.studyontv.tv;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

public class DailyLimitPolicyTest {
    private Calendar day(String zone, int y, int m, int d, int h, int minute) {
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone(zone), Locale.US);
        c.clear(); c.set(y, m-1, d, h, minute, 0); return c;
    }
    private int limit(boolean enabled, Calendar c, String... holidays) {
        return DailyLimitPolicy.resolve(40, enabled, 90, c, Arrays.asList(holidays));
    }
    @Test public void oldConfigurationDisabledHasDailyParity() {
        for (int d=21; d<=27; d++) assertEquals(40, limit(false,day("Asia/Shanghai",2026,12,d,12,0),"2026-12-25"));
    }
    @Test public void weekdaysUseBase() {
        assertEquals(40,limit(true,day("Asia/Shanghai",2026,12,22,12,0)));
    }
    @Test public void saturdayUsesSharedOverride() {
        assertEquals(90,limit(true,day("Asia/Shanghai",2026,12,26,12,0)));
    }
    @Test public void sundayUsesSharedOverride() {
        assertEquals(90,limit(true,day("Asia/Shanghai",2026,12,27,12,0)));
    }
    @Test public void weekdayManualHolidayUsesSharedOverride() {
        assertEquals(90,limit(true,day("Asia/Shanghai",2026,12,25,12,0),"2026-12-25"));
    }
    @Test public void adjacentUnlistedDateDoesNotUseHolidayOverride() {
        assertEquals(40,limit(true,day("Asia/Shanghai",2026,12,24,12,0),"2026-12-25"));
    }
    @Test public void fridayMidnightToSaturdayChangesCap() {
        Calendar c=day("Asia/Shanghai",2026,12,25,23,59);
        assertEquals(40,limit(true,c)); c.add(Calendar.MINUTE,1); assertEquals(90,limit(true,c));
    }
    @Test public void holidayMidnightToOrdinaryDayChangesCap() {
        Calendar c=day("Asia/Shanghai",2026,12,24,23,59);
        assertEquals(90,limit(true,c,"2026-12-24")); c.add(Calendar.MINUTE,1);
        assertEquals(40,limit(true,c,"2026-12-24"));
    }
    @Test public void sameInstantUsesSuppliedLocalDateNotUtc() {
        Calendar shanghai=day("Asia/Shanghai",2026,12,26,0,30);
        Calendar utc=day("UTC",2000,1,1,0,0); utc.setTimeInMillis(shanghai.getTimeInMillis());
        assertEquals("2026-12-26",DailyLimitPolicy.dayKey(shanghai));
        assertEquals("2026-12-25",DailyLimitPolicy.dayKey(utc));
        assertEquals(90,limit(true,shanghai)); assertEquals(40,limit(true,utc));
    }
    @Test public void daylightSavingTransitionRemainsSameLocalDay() {
        Calendar c=day("America/New_York",2026,3,8,1,59);
        assertEquals(90,limit(true,c)); c.add(Calendar.MINUTE,2);
        assertEquals("2026-03-08",DailyLimitPolicy.dayKey(c)); assertEquals(90,limit(true,c));
    }
    @Test public void validatesRealIsoDatesAndLeapYears() {
        assertTrue(DailyLimitPolicy.validDate("2028-02-29"));
        assertTrue(DailyLimitPolicy.validDate("2000-02-29"));
        for(String s:Arrays.asList("2026-02-29","2100-02-29","2026-04-31","2026-13-01","2026-01-00","1999-01-01","2101-01-01","2026-1-01","<script>"))
            assertFalse(s,DailyLimitPolicy.validDate(s));
    }
    @Test public void sharedOverrideBoundariesDoNotAlterBase() {
        Calendar sat=day("UTC",2026,12,26,0,0);
        assertEquals(1,DailyLimitPolicy.resolve(40,true,1,sat,Collections.emptyList()));
        assertEquals(480,DailyLimitPolicy.resolve(40,true,480,sat,Collections.emptyList()));
        assertEquals(40,DailyLimitPolicy.resolve(40,false,480,sat,Collections.emptyList()));
    }
}
