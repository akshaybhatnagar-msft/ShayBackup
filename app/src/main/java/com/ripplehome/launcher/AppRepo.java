package com.ripplehome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherUserInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Reads installed apps, draws their icons, and remembers favourites and hidden apps. */
class AppRepo {
    static final int ICONS_MONO = 0, ICONS_COLOR = 1, ICONS_NONE = 2;

    /** First match in each group becomes a starting favourite. */
    private static final String[][] STARTERS = {
        {"com.sec.android.app.camera", "com.google.android.GoogleCamera"},
        {"com.google.android.gm"},
        {"com.samsung.android.dialer", "com.google.android.dialer"},
        {"com.google.android.apps.photos"},
        {"com.sec.android.gallery3d"},
        {"com.android.chrome", "com.sec.android.app.sbrowser"},
    };

    private final Context context;
    private final SharedPreferences prefs;
    /** App key to the time it was last opened from here. Never leaves the phone. */
    private final SharedPreferences used;
    private final int iconPx;
    /** Set by load(): the phone has a work profile, even if its apps can't be read right now. */
    volatile boolean hasWork;

    AppRepo(Context context, float density) {
        this.context = context;
        this.prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE);
        this.used = context.getSharedPreferences("used", Context.MODE_PRIVATE);
        this.iconPx = Math.round(30 * density);
    }

    SharedPreferences prefs() { return prefs; }

    /** Slow: call off the main thread. Includes work profile and Dual Messenger copies. */
    List<AppEntry> load() {
        LauncherApps launcher = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        UserManager users = (UserManager) context.getSystemService(Context.USER_SERVICE);
        List<AppEntry> out = new ArrayList<AppEntry>();
        boolean foundWork = false;
        for (UserHandle user : launcher.getProfiles()) {
            boolean own = user.equals(Process.myUserHandle());
            boolean work = !own && isWork(launcher, user);
            foundWork |= work;
            String tag = own ? null : work ? "Work" : "Second copy";
            List<LauncherActivityInfo> found;
            try {
                found = launcher.getActivityList(null, user);
            } catch (RuntimeException e) {
                continue; // Profile is locked or unavailable.
            }
            long serial = users.getSerialNumberForUser(user);
            for (LauncherActivityInfo info : found) {
                ComponentName name = info.getComponentName();
                if (name.getPackageName().equals(context.getPackageName())) continue;
                // Plain name on purpose: the badged one is "Work Outlook", which files it under W.
                String label = String.valueOf(info.getLabel()).trim();
                if (label.length() == 0) label = name.getPackageName();
                out.add(new AppEntry(name.flattenToString() + "#" + serial, label, info, work, tag));
            }
        }
        hasWork = foundWork;
        final Collator collator = Collator.getInstance();
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                int c = collator.compare(a.label, b.label);
                if (c == 0 && a.work != b.work) return a.work ? 1 : -1;
                return c != 0 ? c : a.key.compareTo(b.key);
            }
        });
        return out;
    }

    /** Every extra profile counts as work unless Android says it is a clone or private space. */
    private static boolean isWork(LauncherApps launcher, UserHandle user) {
        if (Build.VERSION.SDK_INT < 35) return true;
        try {
            LauncherUserInfo info = launcher.getLauncherUserInfo(user);
            return info == null || !isPersonalCopy(info.getUserType());
        } catch (RuntimeException e) {
            return true;
        }
    }

    static boolean isPersonalCopy(String type) {
        String t = String.valueOf(type).toUpperCase(Locale.ROOT);
        return t.contains("CLONE") || t.contains("DUAL") || t.contains("PRIVATE");
    }

    // ---- Favourites and hidden apps ----

    private List<String> readList(String name) {
        List<String> out = new ArrayList<String>();
        for (String s : prefs.getString(name, "").split("\n")) if (s.length() > 0) out.add(s);
        return out;
    }

    private void writeList(String name, List<String> keys) {
        StringBuilder b = new StringBuilder();
        for (String k : keys) b.append(k).append('\n');
        prefs.edit().putString(name, b.toString()).apply();
    }

    void ensureStarters(List<AppEntry> all) {
        if (prefs.contains("favorites") || all.isEmpty()) return;
        List<String> keys = new ArrayList<String>();
        for (String[] group : STARTERS) {
            String hit = null;
            for (String pkg : group) {
                for (AppEntry a : all) {
                    if (hit == null && a.tag == null && a.key.startsWith(pkg + "/")) hit = a.key;
                }
            }
            if (hit != null) keys.add(hit);
        }
        writeList("favorites", keys);
    }

    List<AppEntry> favorites(List<AppEntry> all) {
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (String key : readList("favorites")) {
            for (AppEntry a : all) if (a.key.equals(key)) out.add(a);
        }
        return out;
    }

    List<AppEntry> visible(List<AppEntry> all) {
        Set<String> hidden = new HashSet<String>(readList("hidden"));
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (AppEntry a : all) if (!hidden.contains(a.key)) out.add(a);
        return out;
    }

    // ---- Last used ----

    boolean sortByRecent() { return prefs.getBoolean("sortRecent", true); }

    void markUsed(AppEntry a) { used.edit().putLong(a.key, System.currentTimeMillis()).apply(); }

    /** Visible apps in the order the letter lists should show them. */
    List<AppEntry> ordered(List<AppEntry> all) {
        List<AppEntry> out = visible(all);
        if (sortByRecent()) {
            Map<String, Long> times = new HashMap<String, Long>();
            for (AppEntry a : out) times.put(a.key, used.getLong(a.key, 0));
            newestFirst(out, times);
        }
        return out;
    }

    /** Stable sort, so apps never opened from here stay alphabetical below the rest. */
    static void newestFirst(List<AppEntry> apps, final Map<String, Long> times) {
        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                return times.get(b.key).compareTo(times.get(a.key));
            }
        });
    }

    List<AppEntry> hidden(List<AppEntry> all) {
        List<AppEntry> out = new ArrayList<AppEntry>(all);
        out.removeAll(visible(all));
        return out;
    }

    boolean isFavorite(AppEntry a) { return readList("favorites").contains(a.key); }

    void setFavorite(AppEntry a, boolean on) { setIn("favorites", a, on); }

    void setHidden(AppEntry a, boolean on) {
        setIn("hidden", a, on);
        if (on) setFavorite(a, false);
    }

    private void setIn(String name, AppEntry a, boolean on) {
        List<String> keys = readList(name);
        keys.remove(a.key);
        if (on) keys.add(a.key);
        writeList(name, keys);
    }

    /** Swaps with the neighbouring favourite that is currently on screen. */
    void moveFavorite(List<AppEntry> all, AppEntry a, int by) {
        List<AppEntry> favs = favorites(all);
        int from = favs.indexOf(a), to = from + by;
        if (from < 0 || to < 0 || to >= favs.size()) return;
        List<String> keys = readList("favorites");
        Collections.swap(keys, keys.indexOf(a.key), keys.indexOf(favs.get(to).key));
        writeList("favorites", keys);
    }

    // ---- Icons ----

    Bitmap drawIcon(AppEntry app, int style, int densityDpi) {
        Drawable d;
        try {
            d = ((LauncherActivityInfo) app.handle).getIcon(densityDpi);
        } catch (RuntimeException e) {
            return null;
        }
        app.flat = false;
        if (d == null) return null;
        Bitmap out = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if (style == ICONS_MONO && Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable) {
            Drawable mono = ((AdaptiveIconDrawable) d).getMonochrome();
            if (mono != null) {
                // The artwork sits in the middle 66 of 108 units, so overscan to fill the slot.
                int over = Math.round(iconPx * 0.38f);
                mono = mono.mutate();
                mono.setTint(0xFFFFFFFF);
                mono.setBounds(-over, -over, iconPx + over, iconPx + over);
                mono.draw(c);
                app.flat = true;
                return out;
            }
        }
        d.setBounds(0, 0, iconPx, iconPx);
        if (style != ICONS_MONO) {
            d.draw(c);
            return out;
        }
        // No one-colour artwork from the developer: use a round greyscale version.
        Bitmap full = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
        d.draw(new Canvas(full));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix grey = new ColorMatrix();
        grey.setSaturation(0);
        p.setColorFilter(new ColorMatrixColorFilter(grey));
        p.setShader(new BitmapShader(full, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.drawCircle(iconPx / 2f, iconPx / 2f, iconPx / 2f, p);
        return out;
    }
}
