package com.teacherassistant;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Colors and fonts shared by the whole UI. */
final class Theme {
    private Theme() {}

    static final Color NAVY = new Color(0x13, 0x26, 0x47);
    static final Color NAVY_CARD = new Color(0x1D, 0x36, 0x5E);
    static final Color NAVY_ACTIVE = new Color(0x2C, 0x47, 0x72);
    static final Color NAVY_HOVER = new Color(0x1A, 0x31, 0x58);
    static final Color NAV_TEXT = new Color(0xB9, 0xC6, 0xDA);
    static final Color NAV_MUTED = new Color(0x7F, 0x92, 0xAF);

    static final Color INK = new Color(0x14, 0x28, 0x4B);
    static final Color MUTED = new Color(0x6B, 0x7A, 0x90);
    static final Color PRIMARY = new Color(0x16, 0x33, 0x5F);
    static final Color PRIMARY_HOVER = new Color(0x24, 0x48, 0x7F);
    static final Color PRIMARY_DISABLED = new Color(0x9A, 0xA8, 0xBF);

    static final Color BG = new Color(0xF4, 0xF6, 0xFA);
    static final Color CARD = Color.WHITE;
    static final Color BORDER = new Color(0xE1, 0xE6, 0xEE);
    static final Color BORDER_STRONG = new Color(0xCD, 0xD5, 0xE1);
    static final Color INFO_BG = new Color(0xE8, 0xEE, 0xF6);
    static final Color HOVER = new Color(0xF6, 0xF8, 0xFB);
    static final Color SELECTION = new Color(0xC9, 0xD8, 0xEE);

    static final Color BAR_DARK = new Color(0x1B, 0x3A, 0x6B);
    static final Color BAR_LIGHT = new Color(0xB8, 0xC7, 0xE0);

    static final Color GREEN_BG = new Color(0xDD, 0xF2, 0xE6);
    static final Color GREEN_FG = new Color(0x1F, 0x7A, 0x45);
    static final Color AMBER_BG = new Color(0xFD, 0xF1, 0xD8);
    static final Color AMBER_FG = new Color(0x9A, 0x62, 0x0A);
    static final Color BLUE_BG = new Color(0xE3, 0xEC, 0xF9);
    static final Color RED_FG = new Color(0xB4, 0x2B, 0x2B);

    static final String FAMILY = pickFamily();

    static Font font(int style, int size) {
        return new Font(FAMILY, style, size);
    }

    private static String pickFamily() {
        Set<String> have = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Inter", "Segoe UI", "SF Pro Text", "Helvetica Neue", "Roboto", "DejaVu Sans"}) {
            if (have.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }
}
