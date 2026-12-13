package com.teacherassistant;

import java.time.LocalTime;

/** Times are stored as 24-hour "HH:mm" (sorts correctly) and shown to the user in 12-hour AM/PM. */
final class TimeUtil {
    private TimeUtil() {}

    /** "13:05" -> "1:05 PM", "00:30" -> "12:30 AM"; empty stays empty. */
    static String to12(String hhmm) {
        if (hhmm == null || hhmm.isBlank()) return "";
        try {
            LocalTime t = LocalTime.parse(hhmm.trim());
            int h = t.getHour();
            return (h % 12 == 0 ? 12 : h % 12) + ":" + String.format("%02d", t.getMinute()) + (h >= 12 ? " PM" : " AM");
        } catch (Exception e) {
            return hhmm;
        }
    }

    /** 12 AM = 00, 12 PM = 12. */
    static String to24(int hour12, int minute, boolean pm) {
        return String.format("%02d:%02d", (hour12 % 12) + (pm ? 12 : 0), minute);
    }

    static String range(String start, String end) {
        if (start == null || start.isEmpty()) return "All day";
        return end == null || end.isEmpty() ? to12(start) : to12(start) + " \u2013 " + to12(end);
    }
}
