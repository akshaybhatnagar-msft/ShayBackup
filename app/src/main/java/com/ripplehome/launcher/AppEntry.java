package com.ripplehome.launcher;

import android.graphics.Bitmap;
import java.text.Normalizer;
import java.util.Locale;

/** One launchable app. */
class AppEntry {
    final String key;
    final String label;
    final String section;
    /** True for apps in the work profile. */
    final boolean work;
    /** Small second line such as "Work", or null for ordinary apps. */
    final String tag;
    /** Filled in from a background thread, null until ready. */
    volatile Bitmap icon;
    /** True when the icon is one flat shape that can be recoloured. Set before the icon. */
    volatile boolean flat;
    /** Platform handle (LauncherActivityInfo). */
    final Object handle;

    AppEntry(String key, String label, Object handle) { this(key, label, handle, false, null); }

    AppEntry(String key, String label, Object handle, boolean work, String tag) {
        this.key = key;
        this.label = label;
        this.section = sectionFor(label);
        this.handle = handle;
        this.work = work;
        this.tag = tag;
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
