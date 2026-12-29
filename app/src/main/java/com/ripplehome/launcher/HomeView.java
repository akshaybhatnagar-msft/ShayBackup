package com.ripplehome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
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

    void setOptions(boolean use24h, boolean showIcons, String theme, boolean showHint) {
        this.use24h = use24h;
        this.showIcons = showIcons;
        this.theme = theme;
        this.showHint = showHint;
        invalidate();
    }

    boolean isHome() { return current.equals(STAR); }

    void browseThemes() {
        goHome();
        browsing = true;
    }

    void goHome() {
        browsing = false;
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
    private float headH() { return isHome() ? 148 * dp : 52 * dp; }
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

    /** Swipe sideways for the next theme, tap to keep the one on screen. */
    private boolean browseTouch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
        } else if (action == MotionEvent.ACTION_UP) {
            float dx = x - downX;
            if (Math.abs(dx) > 40 * dp) {
                theme = Scenes.step(theme, dx < 0 ? 1 : -1);
                performHapticFeedback(4 /* CLOCK_TICK */);
                host.onThemeChosen(theme);
            } else if (Math.hypot(dx, y - downY) < 12 * dp) {
                browsing = false;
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
        String id = sceneNow();
        if (!id.equals(painted)) {
            scene = Bitmap.createBitmap(Math.max(1, getWidth()), Math.max(1, getHeight()), Bitmap.Config.ARGB_8888);
            Scenes.paint(new Canvas(scene), id, scene.getWidth(), scene.getHeight());
            painted = id;
        }
        c.drawBitmap(scene, 0, 0, null);
    }

    private String sceneNow() {
        return Scenes.resolve(theme, Integer.parseInt(new SimpleDateFormat("H", Locale.ROOT).format(date())));
    }

    private void drawBrowseBar(Canvas c) {
        float bottom = areaBottom() + 8 * dp, mid = getWidth() / 2f;
        rect.set(mid - 130 * dp, bottom - 62 * dp, mid + 130 * dp, bottom);
        fill.setColor(0xD9101014);
        c.drawRoundRect(rect, 22 * dp, 22 * dp, fill);
        style(medium, 17, 255, Paint.Align.CENTER);
        c.drawText(Scenes.name(theme), mid, bottom - 35 * dp, text);
        style(medium, 12.5f, 180, Paint.Align.CENTER);
        c.drawText("Swipe for more \u2022 Tap to keep", mid, bottom - 15 * dp, text);
    }

    private void style(Typeface face, float size, int alpha, Paint.Align align) {
        text.setTypeface(face);
        text.setTextSize(size * dp);
        text.setColor(0xFFFFFFFF);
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
        style(light, 64, a, Paint.Align.LEFT);
        text.setLetterSpacing(0.06f);
        c.drawText(new SimpleDateFormat("EEE", l).format(d).toUpperCase(l), x - 3 * dp, y + 60 * dp, text);
        text.setLetterSpacing(0f);
        style(medium, 17, (int) (a * 0.78f), Paint.Align.LEFT);
        String time = new SimpleDateFormat(use24h ? "HH:mm" : "h:mm a", l).format(d);
        c.drawText(time + "   " + new SimpleDateFormat("d MMMM", l).format(d), x, y + 94 * dp, text);
        if (showHint && !sliding && !browsing) {
            style(medium, 14, (int) (a * 0.6f), Paint.Align.RIGHT);
            c.drawText("Slide your thumb here \u2192", getWidth() - 24 * dp, getHeight() * 0.86f, text);
        }
        if (shown.isEmpty()) {
            style(medium, 15, (int) (a * 0.6f), Paint.Align.LEFT);
            c.drawText("Hold any app to pin it here", x, listTop() + 30 * dp, text);
        }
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
                fill.setColor(0x22FFFFFF);
                rect.set(20 * dp, y + 3 * dp, getWidth() - 72 * dp, y + rowH() - 3 * dp);
                c.drawRoundRect(rect, 18 * dp, 18 * dp, fill);
            }
            float tx = x;
            if (showIcons) {
                Bitmap b = app.icon;
                if (b != null) {
                    rect.set(x, y + (rowH() - icon) / 2, x + icon, y + (rowH() + icon) / 2);
                    image.setAlpha(a);
                    c.drawBitmap(b, null, rect, image);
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
            float glow = on ? 1f : 0.55f + 0.35f * bump;
            style(medium, size * (1 + 0.25f * bump), (int) (255 * letters * glow), Paint.Align.CENTER);
            if (s.equals(WORK)) briefcase(c, x, y, size * (1 + 0.25f * bump) / 14f, 0xFFFFFFFF, (int) (255 * letters * glow));
            else c.drawText(s, x, y + size * 0.36f * dp, text);
            if (on) {
                apexX = x;
                apexY = y;
            }
        }
        if (wave > 0.02f) {
            float r = 23 * dp * wave;
            fill.setColor(Scenes.accent(sceneNow()));
            fill.setAlpha((int) (255 * wave));
            c.drawCircle(apexX - 42 * dp, apexY, r, fill);
            style(medium, 21 * wave, 255, Paint.Align.CENTER);
            text.setColor(0xFF1B1B1F);
            if (current.equals(WORK)) briefcase(c, apexX - 42 * dp, apexY, 1.5f * wave, 0xFF1B1B1F, 255);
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
