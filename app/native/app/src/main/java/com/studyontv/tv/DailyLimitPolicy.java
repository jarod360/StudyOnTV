package com.studyontv.tv;

import java.util.Calendar;
import java.util.Collection;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/** Local calendar policy only. No network calendar, locale guess, counters, or unlock changes. */
final class DailyLimitPolicy {
    private DailyLimitPolicy() {}

    static String dayKey(Calendar localDay) {
        return String.format(Locale.US, "%04d-%02d-%02d", localDay.get(Calendar.YEAR),
            localDay.get(Calendar.MONTH) + 1, localDay.get(Calendar.DAY_OF_MONTH));
    }

    static boolean validDate(String value) {
        if (value == null || !value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return false;
        int year = Integer.parseInt(value.substring(0, 4));
        if (year < 2000 || year > 2100) return false;
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
        c.clear();
        c.setLenient(false);
        c.set(year, Integer.parseInt(value.substring(5, 7)) - 1,
            Integer.parseInt(value.substring(8, 10)), 12, 0, 0);
        try { c.getTimeInMillis(); return value.equals(dayKey(c)); }
        catch (IllegalArgumentException ignored) { return false; }
    }

    static boolean specialDay(Calendar localDay, Collection<String> holidays) {
        int weekDay = localDay.get(Calendar.DAY_OF_WEEK);
        return weekDay == Calendar.SATURDAY || weekDay == Calendar.SUNDAY ||
            (holidays != null && holidays.contains(dayKey(localDay)));
    }

    static int resolve(int baseMinutes, boolean enabled, int weekendMinutes,
                       Calendar localDay, Collection<String> holidays) {
        if (!enabled || !specialDay(localDay, holidays)) return baseMinutes;
        return Math.max(1, Math.min(480, weekendMinutes));
    }
}
