package com.ripplehome.launcher;

import android.graphics.Bitmap;
import java.text.Normalizer;
import java.util.Locale;

/** One launchable app. */
class AppEntry {
    final String key;
    final String label;
    final String section;
    /** Filled in from a background thread, null until ready. */
    volatile Bitmap icon;
    /** Platform handle (LauncherActivityInfo). */
    final Object handle;

    AppEntry(String key, String label, Object handle) {
        this.key = key;
        this.label = label;
        this.section = sectionFor(label);
        this.handle = handle;
    }

    static final String OTHER = "\u2022";

    /** A-Z for Latin names (accents removed), a dot for everything else. */
    static String sectionFor(String label) {
        String s = Normalizer.normalize(label.trim(), Normalizer.Form.NFD);
        if (s.length() == 0) return OTHER;
        char c = s.substring(0, 1).toUpperCase(Locale.ROOT).charAt(0);
        return c >= 'A' && c <= 'Z' ? String.valueOf(c) : OTHER;
    }
}
