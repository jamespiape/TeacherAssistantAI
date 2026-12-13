package com.teacherassistant;

import javax.swing.*;
import java.awt.*;

/** Hour (1-12), minute, and AM/PM drop-downs. The value is exchanged as 24-hour "HH:mm". */
final class TimePicker extends JPanel {
    private final UI.Combo hour, minute, ampm;
    private final boolean optional;

    /** optional = true adds a "--" hour choice that means "no time". */
    TimePicker(boolean optional) {
        super(new GridLayout(1, 3, 6, 0));
        this.optional = optional;
        setOpaque(false);
        String[] hours = new String[optional ? 13 : 12];
        int k = 0;
        if (optional) hours[k++] = "--";
        for (int h = 1; h <= 12; h++) hours[k++] = String.valueOf(h);
        String[] mins = new String[60];
        for (int m = 0; m < 60; m++) mins[m] = String.format("%02d", m);
        hour = new UI.Combo(hours);
        minute = new UI.Combo(mins);
        ampm = new UI.Combo("AM", "PM");
        hour.setMaximumRowCount(8);
        minute.setMaximumRowCount(8);
        add(hour); add(minute); add(ampm);
        if (optional) {
            hour.addActionListener(e -> syncEnabled());
            syncEnabled();
        }
    }

    private void syncEnabled() {
        boolean on = isEnabled() && !"--".equals(hour.getSelectedItem());
        minute.setEnabled(on);
        ampm.setEnabled(on);
    }

    /** "HH:mm", or "" when optional and set to "--". */
    String getValue() {
        if (optional && "--".equals(hour.getSelectedItem())) return "";
        int h = Integer.parseInt(hour.getSelectedItem().toString());
        return TimeUtil.to24(h, Integer.parseInt(minute.getSelectedItem().toString()), "PM".equals(ampm.getSelectedItem()));
    }

    /** Accepts "HH:mm" (or "" for none when optional). */
    void setValue(String hhmm) {
        if (hhmm == null || hhmm.isBlank()) {
            if (optional) hour.setSelectedItem("--");
            return;
        }
        try {
            java.time.LocalTime t = java.time.LocalTime.parse(hhmm.trim());
            hour.setSelectedItem(String.valueOf(t.getHour() % 12 == 0 ? 12 : t.getHour() % 12));
            minute.setSelectedItem(String.format("%02d", t.getMinute()));
            ampm.setSelectedItem(t.getHour() >= 12 ? "PM" : "AM");
        } catch (Exception ignored) { }
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        hour.setEnabled(enabled);
        if (optional) syncEnabled(); else { minute.setEnabled(enabled); ampm.setEnabled(enabled); }
    }
}
