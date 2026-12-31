package com.ripplehome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.TreeSet;

/** The whole screen: clock, favourites, app lists and the waving alphabet. */
class HomeView extends View {

    interface Host {
        void onAppClick(AppEntry app);
        void onAppLongClick(AppEntry app, boolean onHome);
        void onBackgroundLongClick();
        void onClockClick();
        void onFirstSlide();
        void onThemeChosen(String id);
        /** The person has settled on a theme, rather than just swiping past it. */
        void onBrowseEnd();
        void onClockChosen(int style);
        void onBarsLight(boolean light);
    }

    static final String STAR = "\u2605";
    /** The section listing every work profile app. */
    static final String WORK = "Work";
    private static final long LONG_PRESS_MS = 450;

    private final Host host;
    private final float dp;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private List<AppEntry> apps = new ArrayList<AppEntry>();
    private List<AppEntry> favorites = new ArrayList<AppEntry>();
    private List<String> sections = new ArrayList<String>();
    private List<AppEntry> shown = new ArrayList<AppEntry>();

    private boolean use24h, showIcons = true, showHint;
    private String theme = Scenes.DARK;
    /** One of the Scenes clock styles, or -1 to use the one the theme comes with. */
    private int clock = -1;
    /** Colours of the scene on screen. */
    private String look = Scenes.DARK;
    private int ink = 0xFFFFFFFF;
    private final Typeface tall, black, script;
    /** Show UTC and New Delhi under the local time. */
    private boolean worldClocks;
    /** Keeps a line free for weather, so the list doesn't jump when a reading arrives. */
    private boolean weatherOn, fahrenheit;
    private Weather here, delhi;
    /** The current scene, painted once and then just copied to the screen. */
    private Bitmap scene;
    private String painted = "";
    /** Swiping through themes instead of using the home page. */
    private boolean browsing;
    private int insetTop, insetBottom;

    /** STAR means the home page. */
    private String current = STAR;
    private String beforeSlide = STAR;

    // Animation state, each eased toward its target every frame.
    private float wave, letters, content = 1f, waveY;
    private long lastFrame;

    private boolean touching, sliding, dragging, longPressed;
    private float downX, downY, lastY, scroll, velocity;
    private long lastMove;
    private int pressedRow = -1;

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            longPressed = true;
            performHapticFeedback(0 /* LONG_PRESS */);
            int row = pressedRow;
            pressedRow = -1;
            invalidate();
            if (row >= 0 && row < shown.size()) host.onAppLongClick(shown.get(row), isHome());
            else host.onBackgroundLongClick();
        }
    };

    HomeView(Context context, Host host, float density) {
        super(context);
        this.host = host;
        this.dp = density;
        tall = asset(context, "fonts/anton.ttf");
        black = asset(context, "fonts/archivoblack.ttf");
        script = asset(context, "fonts/caveat.ttf");
    }

    private Typeface asset(Context context, String path) {
        try {
            return Typeface.createFromAsset(context.getAssets(), path);
        } catch (RuntimeException e) {
            return medium;
        }
    }

    // ---- Data ----

    void setApps(List<AppEntry> all, List<AppEntry> favs, boolean hasWork) {
        apps = all;
        favorites = favs;
        TreeSet<String> found = new TreeSet<String>();
        boolean other = false;
        for (AppEntry a : all) {
            if (a.section.equals(AppEntry.OTHER)) other = true;
            else found.add(a.section);
        }
        sections = new ArrayList<String>();
        sections.add(STAR);
        if (hasWork) sections.add(WORK);
        sections.addAll(found);
        if (other) sections.add(AppEntry.OTHER);
        if (!sections.contains(current)) current = STAR;
        if (!sections.contains(beforeSlide)) beforeSlide = STAR;
        shown = appsIn(current);
        if (pressedRow >= shown.size()) cancelPress();
        scroll = clampScroll(scroll);
        invalidate();
    }

    void setOptions(boolean use24h, boolean showIcons, String theme, int clock, boolean showHint) {
        this.use24h = use24h;
        this.showIcons = showIcons;
        this.theme = theme;
        this.clock = clock;
        updateLook();
        host.onBarsLight(Scenes.light(look));
        this.showHint = showHint;
        invalidate();
    }

    /** Either reading may be null when it isn't known. */
    void setWeather(boolean on, Weather here, Weather delhi, boolean fahrenheit) {
        weatherOn = on;
        this.here = here;
        this.delhi = delhi;
        this.fahrenheit = fahrenheit;
        invalidate();
    }

    void setWorldClocks(boolean on) {
        worldClocks = on;
        invalidate();
    }

    boolean isHome() { return current.equals(STAR); }

    void browseThemes() {
        goHome();
        browsing = true;
    }

    boolean isBrowsing() { return browsing; }

    private void endBrowse() {
        if (!browsing) return;
        browsing = false;
        host.onBrowseEnd();
    }

    void goHome() {
        endBrowse();
        cancelPress();
        sliding = false;
        select(STAR);
    }

    private List<AppEntry> appsIn(String section) {
        if (section.equals(STAR)) return favorites;
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (AppEntry a : apps) if (section.equals(WORK) ? a.work : a.section.equals(section)) out.add(a);
        return out;
    }

    private void select(String section) {
        if (!section.equals(current)) {
            current = section;
            shown = appsIn(section);
            content = 0f;
        }
        scroll = 0;
        velocity = 0;
        invalidate();
    }

    // ---- Geometry ----

    private float rowH() { return 60 * dp; }
    private float headH() { return isHome() ? (worldClocks && weatherOn ? 170 : 148) * dp : 52 * dp; }
    private float areaTop() { return insetTop + 24 * dp; }
    private float areaBottom() { return getHeight() - insetBottom - 24 * dp; }

    /** Top of the heading. Long lists start higher up so more of them fits. */
    private float headTop() {
        float wanted = getHeight() * (isHome() ? 0.24f : 0.36f);
        float fits = areaBottom() - headH() - shown.size() * rowH();
        return Math.max(areaTop(), Math.min(wanted, fits));
    }

    private float listTop() { return headTop() + headH(); }

    private float clampScroll(float s) {
        float max = shown.size() * rowH() - (areaBottom() - listTop());
        return Math.max(0, Math.min(s, Math.max(0, max)));
    }

    private float stripGap() {
        float room = getHeight() * 0.93f - insetBottom - getHeight() * 0.36f;
        return Math.min(24 * dp, room / Math.max(1, sections.size() - 1));
    }

    private float stripTop() {
        float a = getHeight() * 0.36f, b = getHeight() * 0.93f - insetBottom;
        return (a + b - stripGap() * (sections.size() - 1)) / 2;
    }

    private boolean inStrip(float x, float y) {
        float top = stripTop(), bottom = top + stripGap() * (sections.size() - 1);
        return sections.size() > 1 && x > getWidth() - 56 * dp
                && y > top - 24 * dp && y < bottom + 24 * dp;
    }

    private int rowAt(float x, float y) {
        if (x > getWidth() - 56 * dp || y < listTop() || y > areaBottom()) return -1;
        int row = (int) ((y - listTop() + scroll) / rowH());
        return row >= 0 && row < shown.size() ? row : -1;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        painted = "";
        scroll = clampScroll(scroll);
        updateGestureZone();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
        insetTop = bars.top;
        insetBottom = bars.bottom;
        updateGestureZone();
        invalidate();
        return insets;
    }

    /** Asks Android not to treat the thumb zone as "back". The system caps this at 200dp. */
    private void updateGestureZone() {
        if (getHeight() == 0) return;
        int mid = (int) (getHeight() * 0.64f), half = (int) (100 * dp);
        setSystemGestureExclusionRects(Collections.singletonList(
                new Rect((int) (getWidth() - 56 * dp), mid - half, getWidth(), mid + half)));
    }

    // ---- Touch ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        int action = e.getActionMasked();
        touching = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        if (browsing) return browseTouch(action, x, y);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = lastY = y;
                lastMove = now();
                dragging = longPressed = false;
                boolean wasFlinging = Math.abs(velocity) > 40 * dp;
                velocity = 0;
                if (inStrip(x, y)) {
                    sliding = true;
                    beforeSlide = current;
                    if (wave < 0.05f) waveY = y;
                    slideTo(y);
                } else {
                    pressedRow = wasFlinging ? -1 : rowAt(x, y);
                    if (wasFlinging) dragging = true;
                    else postDelayed(longPress, LONG_PRESS_MS);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (sliding) {
                    slideTo(y);
                } else if (!longPressed) {
                    if (!dragging && Math.hypot(x - downX, y - downY) > 10 * dp) {
                        dragging = true;
                        cancelPress();
                        lastY = y;
                    }
                    if (dragging) {
                        long t = now();
                        float dt = Math.max(1, t - lastMove) / 1000f;
                        velocity = 0.6f * velocity + 0.4f * (lastY - y) / dt;
                        scroll = clampScroll(scroll + lastY - y);
                        lastY = y;
                        lastMove = t;
                    }
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (sliding) {
                    sliding = false;
                    if (showHint && !isHome()) {
                        showHint = false;
                        host.onFirstSlide();
                    }
                } else if (dragging) {
                    if (now() - lastMove > 80) velocity = 0;
                } else if (!longPressed) {
                    int row = pressedRow;
                    cancelPress();
                    if (row >= 0) host.onAppClick(shown.get(row));
                    else if (!isHome()) goHome();
                    else if (y > headTop() && y < listTop() - 16 * dp && x < getWidth() * 0.7f) host.onClockClick();
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                // For example, Android took the touch over for its Back gesture.
                if (sliding) {
                    sliding = false;
                    select(beforeSlide);
                }
                cancelPress();
                velocity = 0;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    /** Swipe sideways for the next theme or up and down for the next clock, tap to keep the one on screen. */
    private boolean browseTouch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
        } else if (action == MotionEvent.ACTION_UP) {
            float dx = x - downX, dy = y - downY;
            if (Math.abs(dy) > 40 * dp && Math.abs(dy) > Math.abs(dx)) {
                int n = Scenes.CLOCKS.length + 1;
                clock = (clock + 1 + (dy < 0 ? 1 : n - 1)) % n - 1;
                performHapticFeedback(4 /* CLOCK_TICK */);
                host.onClockChosen(clock);
            } else if (Math.abs(dx) > 40 * dp) {
                theme = Scenes.step(theme, dx < 0 ? 1 : -1);
                updateLook();
                host.onBarsLight(Scenes.light(look));
                performHapticFeedback(4 /* CLOCK_TICK */);
                host.onThemeChosen(theme);
            } else if (Math.hypot(dx, dy) < 12 * dp) {
                endBrowse();
            }
        }
        invalidate();
        return true;
    }

    private void cancelPress() {
        removeCallbacks(longPress);
        pressedRow = -1;
    }

    private void slideTo(float y) {
        int i = Math.round((y - stripTop()) / stripGap());
        i = Math.max(0, Math.min(sections.size() - 1, i));
        String s = sections.get(i);
        if (!s.equals(current)) {
            performHapticFeedback(4 /* CLOCK_TICK */);
            select(s);
        }
        lastY = y;
    }

    // ---- Drawing ----

    long now() { return System.nanoTime() / 1000000L; }
    Date date() { return new Date(); }

    private static float ease(float from, float to, float rate, float dt) {
        float v = to + (from - to) * (float) Math.exp(-rate * dt);
        return Math.abs(v - to) < 0.004f ? to : v;
    }

    @Override protected void onDraw(Canvas c) {
        long t = now();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.04f, (t - lastFrame) / 1000f);
        float lettersTarget = sliding || browsing || !isHome() ? 1f : 0f;
        wave = ease(wave, sliding ? 1f : 0f, 16, dt);
        letters = ease(letters, lettersTarget, 14, dt);
        content = ease(content, 1f, 18, dt);
        if (sliding) waveY = ease(waveY, lastY, 30, dt);
        if (!touching && velocity != 0) {
            float next = clampScroll(scroll + velocity * dt);
            velocity = next == scroll ? 0 : velocity * (float) Math.exp(-3.2f * dt);
            if (Math.abs(velocity) < 8 * dp) velocity = 0;
            scroll = next;
        }

        updateLook();
        drawBackground(c);

        drawHeading(c);
        drawRows(c);
        if (letters > 0) drawStrip(c);
        if (browsing) drawBrowseBar(c);

        boolean moving = wave != (sliding ? 1f : 0f) || letters != lettersTarget || content != 1f
                || !touching && velocity != 0 || sliding && waveY != lastY;
        lastFrame = moving ? t : 0;
        if (moving) postInvalidateOnAnimation();
    }

    private void drawBackground(Canvas c) {
        if (theme.equals(Scenes.WALLPAPER)) {
            scene = null;
            painted = "";
            c.drawColor(0x8C000000);
            return;
        }
        String id = look;
        if (!id.equals(painted)) {
            scene = Bitmap.createBitmap(Math.max(1, getWidth()), Math.max(1, getHeight()), Bitmap.Config.ARGB_8888);
            Scenes.paint(new Canvas(scene), id, scene.getWidth(), scene.getHeight());
            painted = id;
        }
        c.drawBitmap(scene, 0, 0, null);
    }

    private void updateLook() {
        look = sceneNow();
        ink = Scenes.ink(look);
    }

    private String sceneNow() {
        return Scenes.resolve(theme, Integer.parseInt(new SimpleDateFormat("H", Locale.ROOT).format(date())));
    }

    private void drawBrowseBar(Canvas c) {
        float bottom = areaBottom() + 8 * dp, mid = getWidth() / 2f;
        rect.set(mid - 140 * dp, bottom - 84 * dp, mid + 140 * dp, bottom);
        fill.setColor(0xD9101014);
        c.drawRoundRect(rect, 22 * dp, 22 * dp, fill);
        style(medium, 17, 255, Paint.Align.CENTER);
        text.setColor(0xFFFFFFFF);
        c.drawText(Scenes.name(theme), mid, bottom - 57 * dp, text);
        text.setTextSize(13 * dp);
        text.setAlpha(215);
        c.drawText("Clock: " + (clock < 0 ? "match theme" : Scenes.CLOCKS[clock]) + "   \u2022   "
                + (Scenes.index(theme) + 1) + " of " + Scenes.IDS.length, mid, bottom - 36 * dp, text);
        text.setAlpha(165);
        text.setTextSize(12 * dp);
        c.drawText("\u2194 theme   \u2195 clock   \u2022   Tap to keep", mid, bottom - 15 * dp, text);
    }

    private void style(Typeface face, float size, int alpha, Paint.Align align) {
        text.setTypeface(face);
        text.setTextSize(size * dp);
        text.setColor(ink);
        text.setAlpha(alpha);
        text.setTextAlign(align);
    }

    private void drawHeading(Canvas c) {
        float x = 40 * dp, y = headTop();
        int a = (int) (255 * content);
        if (!isHome()) {
            style(medium, 22, a, Paint.Align.LEFT);
            c.drawText(current, x, y + 26 * dp, text);
            if (shown.isEmpty()) {
                style(medium, 15, (int) (a * 0.6f), Paint.Align.LEFT);
                c.drawText("No work apps available.", x, listTop() + 24 * dp, text);
                c.drawText("Is your work profile paused?", x, listTop() + 46 * dp, text);
            }
            return;
        }
        Date d = date();
        Locale l = Locale.getDefault();
        int kind = clock < 0 ? Scenes.clock(look) : clock;
        drawClock(c, kind, d, l, x, y, a);
        if (weatherOn) {
            drawWeatherRows(c, kind, d, l, x, y, a);
        } else if (worldClocks) {
            style(medium, 14.5f, (int) (a * (Scenes.light(look) ? 0.9f : 0.78f)), Paint.Align.LEFT);
            String line = elsewhere("UTC", "UTC", d, l) + "     " + elsewhere("New Delhi", "Asia/Kolkata", d, l);
            float width = text.measureText(line), most = getWidth() - 64 * dp - x;
            if (width > most) text.setTextSize(14.5f * dp * most / width);
            // Split day has no line of its own under the big letters, so this one moves up.
            c.drawText(line, x, y + (kind == Scenes.SPLIT ? 108 : 118) * dp, text);
        }
        if (showHint && !sliding && !browsing) {
            style(medium, 14, (int) (a * 0.6f), Paint.Align.RIGHT);
            c.drawText("Slide your thumb here \u2192", getWidth() - 24 * dp, getHeight() * 0.86f, text);
        }
        if (shown.isEmpty()) {
            style(medium, 15, (int) (a * 0.6f), Paint.Align.LEFT);
            c.drawText("Hold any app to pin it here", x, listTop() + 30 * dp, text);
        }
    }

    /** With weather on, each place gets a line of its own. */
    private void drawWeatherRows(Canvas c, int kind, Date d, Locale l, float x, float y, int a) {
        float line = y + 118 * dp;
        if (kind == Scenes.SPLIT) {
            line = y + 108 * dp;
            if (here != null) {
                drawWeather(c, here, x, line, 15, a);
                line += 21 * dp;
            }
        }
        if (!worldClocks) return;
        small(a);
        c.drawText(elsewhere("UTC", "UTC", d, l), x, line, text);
        line += 21 * dp;
        String there = elsewhere("New Delhi", "Asia/Kolkata", d, l);
        c.drawText(there, x, line, text);
        if (delhi != null) drawWeather(c, delhi, x + text.measureText(there) + 14 * dp, line, 14.5f, a);
    }

    private void small(int a) {
        style(medium, 14.5f, (int) (a * (Scenes.light(look) ? 0.9f : 0.78f)), Paint.Align.LEFT);
    }

    /** Icon and temperature, starting at x on the given baseline. */
    private void drawWeather(Canvas c, Weather w, float x, float base, float size, int a) {
        float icon = size * 1.3f * dp;
        w.draw(c, fill, x + icon / 2, base - size * 0.36f * dp, icon, ink, Scenes.light(look), a);
        style(medium, size, a, Paint.Align.LEFT);
        c.drawText(w.degrees(fahrenheit), x + icon + 5 * dp, base, text);
    }

    /** "UTC 5:16 PM", with the weekday added when it isn't the same day there. */
    private String elsewhere(String name, String zone, Date d, Locale l) {
        SimpleDateFormat time = new SimpleDateFormat(use24h ? "HH:mm" : "h:mm a", l);
        SimpleDateFormat day = new SimpleDateFormat("EEE", l);
        String here = day.format(d);
        time.setTimeZone(TimeZone.getTimeZone(zone));
        day.setTimeZone(TimeZone.getTimeZone(zone));
        String there = day.format(d);
        return name + " " + (there.equals(here) ? "" : there + " ") + time.format(d);
    }

    private void drawClock(Canvas c, int kind, Date d, Locale l, float x, float y, int a) {
        String time = new SimpleDateFormat(use24h ? "HH:mm" : "h:mm a", l).format(d);
        String day = new SimpleDateFormat("EEE", l).format(d);
        String date = new SimpleDateFormat("d MMMM", l).format(d);
        int accent = Scenes.accent(look);
        String under = time + "   " + date;
        if (kind == Scenes.SPLIT) {
            // The weekday with a band cut out of its middle, holding the time and date.
            String big = day.toUpperCase(l);
            style(light, 88, a, Paint.Align.LEFT);
            text.setColor(accent);
            text.setAlpha(a);
            text.setLetterSpacing(0.1f);
            float width = text.measureText(big), most = getWidth() - 100 * dp;
            if (width > most) text.setTextSize(88 * dp * most / width);
            float base = y + 82 * dp, mid = base - 31.5f * dp;
            c.save();
            c.clipRect(0, 0, getWidth(), mid - 9.5f * dp);
            c.drawText(big, x - 5 * dp, base, text);
            c.restore();
            c.save();
            c.clipRect(0, mid + 9.5f * dp, getWidth(), getHeight());
            c.drawText(big, x - 5 * dp, base, text);
            c.restore();
            style(medium, 13.5f, a, Paint.Align.LEFT);
            text.setLetterSpacing(0.12f);
            c.drawText(time + "    " + new SimpleDateFormat("d MMM", l).format(d).toUpperCase(l), x, mid + 4.8f * dp, text);
            text.setLetterSpacing(0f);
            return;
        }
        if (kind == Scenes.DIGITS) {
            // Overlapping digits in two tones.
            String digits = new SimpleDateFormat(use24h ? "HHmm" : "hmm", l).format(d);
            style(tall, 74, a, Paint.Align.LEFT);
            float at = x;
            for (int i = 0; i < digits.length(); i++) {
                String one = digits.substring(i, i + 1);
                boolean front = (digits.length() - i) % 2 == 1;
                text.setColor(front ? ink : accent);
                // Themes without a strong colour dim the back digit so the pair stays readable.
                text.setAlpha(front || Scenes.icons(look) != Scenes.PLAIN ? a : a / 2);
                if (digits.length() - i == 2) at += 17 * dp;
                c.drawText(one, at, y + 68 * dp, text);
                at += text.measureText(one) - (front ? 0 : 3.5f * dp);
            }
            under = new SimpleDateFormat("EEE, d MMMM", l).format(d);
            if (!use24h) under += "   " + new SimpleDateFormat("a", l).format(d);
        } else if (kind == Scenes.BOLD) {
            style(black, 60, a, Paint.Align.LEFT);
            text.setColor(accent);
            text.setAlpha(a);
            c.drawText(day.endsWith(".") ? day : day + ".", x - 3 * dp, y + 60 * dp, text);
        } else if (kind == Scenes.SCRIPT) {
            style(script, 72, a, Paint.Align.LEFT);
            String full = new SimpleDateFormat("EEEE", l).format(d);
            float width = text.measureText(full), most = getWidth() - 100 * dp;
            if (width > most) text.setTextSize(72 * dp * most / width);
            c.drawText(full, x - 2 * dp, y + 60 * dp, text);
        } else {
            style(light, 64, a, Paint.Align.LEFT);
            text.setLetterSpacing(0.06f);
            c.drawText(day.toUpperCase(l), x - 3 * dp, y + 60 * dp, text);
            text.setLetterSpacing(0f);
        }
        style(medium, 17, (int) (a * (Scenes.light(look) ? 0.9f : 0.78f)), Paint.Align.LEFT);
        c.drawText(under, x, y + 94 * dp, text);
        if (weatherOn && here != null) drawWeather(c, here, x + text.measureText(under) + 16 * dp, y + 94 * dp, 17, a);
    }

    /** Recoloured to suit the theme. Full-colour icons are left as they are. */
    private void drawIcon(Canvas c, AppEntry app, Bitmap b, float x, float mid, float size, int a) {
        int kind = Scenes.icons(look), accent = Scenes.accent(look);
        rect.set(x, mid - size / 2, x + size, mid + size / 2);
        image.setColorFilter(null);
        if (app.flat) {
            int color = kind == Scenes.PLAIN ? ink : accent;
            if (kind == Scenes.TILES) {
                float grow = 3 * dp;
                rect.set(x - grow, mid - size / 2 - grow, x + size + grow, mid + size / 2 + grow);
                fill.setColor(accent);
                fill.setAlpha(a);
                c.drawRoundRect(rect, 11 * dp, 11 * dp, fill);
                rect.set(x + grow, mid - size / 2 + grow, x + size - grow, mid + size / 2 - grow);
                color = Scenes.onAccent(look);
            }
            image.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        }
        image.setAlpha(a);
        c.drawBitmap(b, null, rect, image);
    }

    private void drawRows(Canvas c) {
        float top = listTop(), x = 40 * dp + (1 - content) * 10 * dp, icon = 30 * dp;
        int a = (int) (255 * content);
        c.save();
        c.clipRect(0, top, getWidth(), getHeight());
        for (int i = 0; i < shown.size(); i++) {
            float y = top + i * rowH() - scroll;
            if (y + rowH() < top || y > getHeight()) continue;
            AppEntry app = shown.get(i);
            if (i == pressedRow) {
                fill.setColor(0x22000000 | ink & 0xFFFFFF);
                rect.set(20 * dp, y + 3 * dp, getWidth() - 72 * dp, y + rowH() - 3 * dp);
                c.drawRoundRect(rect, 18 * dp, 18 * dp, fill);
            }
            float tx = x;
            if (showIcons) {
                Bitmap b = app.icon;
                if (b != null) {
                    drawIcon(c, app, b, x, y + rowH() / 2, icon, a);
                }
                tx += icon + 22 * dp;
            }
            style(medium, 18, a, Paint.Align.LEFT);
            c.drawText(fit(app.label, getWidth() - 132 * dp - tx), tx,
                    y + rowH() / 2 + (app.tag == null ? 6.5f : -0.5f) * dp, text);
            if (app.tag != null) {
                style(medium, 12.5f, (int) (a * 0.6f), Paint.Align.LEFT);
                c.drawText(app.tag, tx, y + rowH() / 2 + 17 * dp, text);
            }
        }
        c.restore();
    }

    private String fit(String s, float width) {
        if (text.measureText(s) <= width) return s;
        int n = s.length();
        while (n > 1 && text.measureText(s.substring(0, n).trim() + "\u2026") > width) n--;
        return s.substring(0, n).trim() + "\u2026";
    }

    private void drawStrip(Canvas c) {
        float top = stripTop(), gap = stripGap(), sigma = 78 * dp, apexX = 0, apexY = 0;
        float size = Math.min(14f, gap / dp * 0.8f);
        for (int i = 0; i < sections.size(); i++) {
            String s = sections.get(i);
            float y = top + i * gap;
            float d = y - waveY;
            float bump = wave * (float) Math.exp(-d * d / (2 * sigma * sigma));
            float x = getWidth() - 24 * dp - 66 * dp * bump + (1 - letters) * 20 * dp;
            boolean on = s.equals(current);
            float glow = on ? 1f : (Scenes.light(look) ? 0.75f : 0.55f) + 0.25f * bump;
            style(medium, size * (1 + 0.25f * bump), (int) (255 * letters * glow), Paint.Align.CENTER);
            if (s.equals(WORK)) briefcase(c, x, y, size * (1 + 0.25f * bump) / 14f, ink, (int) (255 * letters * glow));
            else c.drawText(s, x, y + size * 0.36f * dp, text);
            if (on) {
                apexX = x;
                apexY = y;
            }
        }
        if (wave > 0.02f) {
            float r = 23 * dp * wave;
            fill.setColor(Scenes.accent(look));
            fill.setAlpha((int) (255 * wave));
            c.drawCircle(apexX - 42 * dp, apexY, r, fill);
            style(medium, 21 * wave, 255, Paint.Align.CENTER);
            text.setColor(Scenes.onAccent(look));
            if (current.equals(WORK)) briefcase(c, apexX - 42 * dp, apexY, 1.5f * wave, Scenes.onAccent(look), 255);
            else c.drawText(current, apexX - 42 * dp, apexY + 7.5f * dp * wave, text);
        }
    }

    /** Small filled briefcase, about 13dp wide at scale 1. */
    private void briefcase(Canvas c, float x, float y, float scale, int color, int alpha) {
        float u = scale * dp;
        fill.setColor(color);
        fill.setAlpha(alpha);
        rect.set(x - 6.5f * u, y - 2.8f * u, x + 6.5f * u, y + 5.5f * u);
        c.drawRoundRect(rect, 1.8f * u, 1.8f * u, fill);
        // Handle: top bar and two posts.
        c.drawRect(x - 3 * u, y - 5.6f * u, x + 3 * u, y - 4.2f * u, fill);
        c.drawRect(x - 3 * u, y - 4.2f * u, x - 1.6f * u, y - 2.8f * u, fill);
        c.drawRect(x + 1.6f * u, y - 4.2f * u, x + 3 * u, y - 2.8f * u, fill);
    }
}
