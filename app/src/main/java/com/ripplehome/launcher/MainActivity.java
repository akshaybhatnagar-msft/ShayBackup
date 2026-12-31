package com.ripplehome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.text.format.DateFormat;
import android.view.WindowInsetsController;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements HomeView.Host {

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private AppRepo repo;
    private HomeView view;
    private LauncherApps launcher;
    private List<AppEntry> all = new ArrayList<AppEntry>();
    private volatile int generation;
    private boolean destroyed;
    /** Last scene sent to the lock screen in this session, so a refusal isn't retried every minute. */
    private String lockTried = "";

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            view.invalidate();
            syncLock(false);
            main.postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 20);
        }
    };

    private final Runnable reload = new Runnable() {
        @Override public void run() { load(); }
    };

    private final LauncherApps.Callback appChanges = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reloadSoon(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reloadSoon(); }
        @Override public void onPackageChanged(String p, UserHandle u) { reloadSoon(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reloadSoon(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reloadSoon(); }
    };

    /** Work profile added, removed, paused or resumed. Only Android itself can send these. */
    private final BroadcastReceiver profileChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reloadSoon(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        float density = getResources().getDisplayMetrics().density;
        getWindow().setNavigationBarContrastEnforced(false);
        getWindow().setDecorFitsSystemWindows(false);
        repo = new AppRepo(this, density);
        view = new HomeView(this, this, density);
        setContentView(view);
        applyOptions();
        launcher = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        launcher.registerCallback(appChanges, main);
        IntentFilter profiles = new IntentFilter();
        profiles.addAction("android.intent.action.MANAGED_PROFILE_ADDED");
        profiles.addAction("android.intent.action.MANAGED_PROFILE_REMOVED");
        profiles.addAction("android.intent.action.MANAGED_PROFILE_AVAILABLE");
        profiles.addAction("android.intent.action.MANAGED_PROFILE_UNAVAILABLE");
        profiles.addAction("android.intent.action.MANAGED_PROFILE_UNLOCKED");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(profileChanges, profiles, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(profileChanges, profiles);
        }
        load();
    }

    @Override protected void onResume() {
        super.onResume();
        applyOptions();
        main.removeCallbacks(clockTick);
        clockTick.run();
    }

    @Override protected void onPause() {
        super.onPause();
        main.removeCallbacks(clockTick);
    }

    @Override protected void onStop() {
        super.onStop();
        // Come back to a clean, freshly sorted home page after using an app.
        refresh();
        view.goHome();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        destroyed = true;
        generation++;
        launcher.unregisterCallback(appChanges);
        unregisterReceiver(profileChanges);
        main.removeCallbacksAndMessages(null);
        worker.shutdownNow();
    }

    /** The Home button or gesture, pressed while already here. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        view.goHome();
    }

    @Override public void onBackPressed() {
        view.goHome();
    }

    // ---- Loading ----

    private void reloadSoon() {
        main.removeCallbacks(reload);
        main.postDelayed(reload, 400);
    }

    private void load() {
        final int mine = ++generation;
        final int style = prefs().getInt("icons", AppRepo.ICONS_MONO);
        final int dpi = getResources().getDisplayMetrics().densityDpi;
        worker.execute(new Runnable() {
            @Override public void run() {
                final List<AppEntry> found = repo.load();
                main.post(new Runnable() {
                    @Override public void run() {
                        if (destroyed || mine != generation) return;
                        // Keep old icons on screen until the fresh ones are drawn.
                        for (AppEntry n : found) {
                            for (AppEntry o : all) {
                                if (n.icon == null && o.key.equals(n.key)) {
                                    n.flat = o.flat;
                                    n.icon = o.icon;
                                }
                            }
                        }
                        all = found;
                        repo.ensureStarters(all);
                        refresh();
                    }
                });
                if (style == AppRepo.ICONS_NONE) return;
                int done = 0;
                for (AppEntry a : found) {
                    if (mine != generation) return;
                    a.icon = repo.drawIcon(a, style, dpi);
                    if (++done % 12 == 0) view.postInvalidate();
                }
                view.postInvalidate();
            }
        });
    }

    private void refresh() {
        view.setApps(repo.ordered(all), repo.favorites(all), repo.hasWork);
    }

    private SharedPreferences prefs() { return repo.prefs(); }

    private void applyOptions() {
        view.setOptions(DateFormat.is24HourFormat(this),
                prefs().getInt("icons", AppRepo.ICONS_MONO) != AppRepo.ICONS_NONE,
                theme(), prefs().getInt("clock", -1),
                !prefs().getBoolean("hintSeen", false));
        view.setWorldClocks(prefs().getBoolean("worldClocks", true));
    }

    // ---- Actions from the view ----

    @Override public void onAppClick(AppEntry app) {
        LauncherActivityInfo info = (LauncherActivityInfo) app.handle;
        try {
            launcher.startMainActivity(info.getComponentName(), info.getUser(), null, null);
            repo.markUsed(app);
        } catch (RuntimeException e) {
            toast("Couldn't open " + app.label);
            reloadSoon();
        }
    }

    @Override public void onAppLongClick(final AppEntry app, boolean onHome) {
        final boolean fav = repo.isFavorite(app);
        final List<String> names = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();
        names.add(fav ? "Remove from home" : "Add to home");
        actions.add(new Runnable() {
            @Override public void run() { repo.setFavorite(app, !fav); refresh(); }
        });
        if (onHome) {
            names.add("Move up");
            actions.add(new Runnable() {
                @Override public void run() { repo.moveFavorite(all, app, -1); refresh(); }
            });
            names.add("Move down");
            actions.add(new Runnable() {
                @Override public void run() { repo.moveFavorite(all, app, 1); refresh(); }
            });
        }
        names.add("Hide");
        actions.add(new Runnable() {
            @Override public void run() {
                repo.setHidden(app, true);
                refresh();
                toast("Hidden. Hold an empty spot to bring it back.");
            }
        });
        final LauncherActivityInfo info = (LauncherActivityInfo) app.handle;
        names.add("App info");
        actions.add(new Runnable() {
            @Override public void run() {
                try {
                    launcher.startAppDetailsActivity(info.getComponentName(), info.getUser(), null, null);
                } catch (RuntimeException e) {
                    toast("Couldn't open app info");
                }
            }
        });
        names.add("Uninstall");
        actions.add(new Runnable() {
            @Override public void run() {
                Intent i = new Intent(Intent.ACTION_DELETE,
                        Uri.fromParts("package", info.getComponentName().getPackageName(), null));
                i.putExtra(Intent.EXTRA_USER, info.getUser());
                open(i);
            }
        });
        menu(app.tag == null ? app.label : app.label + " (" + app.tag + ")", names, actions);
    }

    @Override public void onBackgroundLongClick() {
        List<String> names = new ArrayList<String>();
        List<Runnable> actions = new ArrayList<Runnable>();
        names.add("Choose home screen apps");
        actions.add(new Runnable() {
            @Override public void run() { chooseHomeApps(); }
        });
        final boolean recent = repo.sortByRecent();
        names.add("Sort apps by: " + (recent ? "last used" : "A to Z"));
        actions.add(new Runnable() {
            @Override public void run() {
                prefs().edit().putBoolean("sortRecent", !recent).apply();
                refresh();
            }
        });
        names.add("Set as default home app");
        actions.add(new Runnable() {
            @Override public void run() { open(new Intent("android.settings.HOME_SETTINGS")); }
        });
        final int style = prefs().getInt("icons", AppRepo.ICONS_MONO);
        names.add("Icons: " + new String[] {"match theme", "full colour", "off"}[style]);
        actions.add(new Runnable() {
            @Override public void run() {
                prefs().edit().putInt("icons", (style + 1) % 3).apply();
                applyOptions();
                load();
            }
        });
        names.add("Theme and clock: " + Scenes.name(theme()));
        actions.add(new Runnable() {
            @Override public void run() {
                view.browseThemes();
            }
        });
        final boolean world = prefs().getBoolean("worldClocks", true);
        names.add("UTC and New Delhi time: " + (world ? "on" : "off"));
        actions.add(new Runnable() {
            @Override public void run() {
                prefs().edit().putBoolean("worldClocks", !world).apply();
                applyOptions();
            }
        });
        final boolean lockMatch = prefs().getBoolean("lockMatch", false);
        names.add("Lock screen: " + (lockMatch ? "matches theme" : "my own picture"));
        actions.add(new Runnable() {
            @Override public void run() {
                if (lockMatch) stopLockMatch(); else askLockMatch();
            }
        });
        if (!repo.hidden(all).isEmpty()) {
            names.add("Hidden apps");
            actions.add(new Runnable() {
                @Override public void run() { showHidden(); }
            });
        }
        names.add("Phone settings");
        actions.add(new Runnable() {
            @Override public void run() { open(new Intent("android.settings.SETTINGS")); }
        });
        menu("Ripple Home", names, actions);
    }

    /** Tick list of every app, with the ones already on the home screen first. */
    private void chooseHomeApps() {
        final List<AppEntry> list = repo.favorites(repo.visible(all));
        final int ticked = list.size();
        for (AppEntry a : repo.visible(all)) if (!list.contains(a)) list.add(a);
        String[] names = new String[list.size()];
        boolean[] on = new boolean[list.size()];
        for (int i = 0; i < names.length; i++) {
            AppEntry a = list.get(i);
            names[i] = a.tag == null ? a.label : a.label + " (" + a.tag + ")";
            on[i] = i < ticked;
        }
        new AlertDialog.Builder(this)
                .setTitle("Home screen apps")
                .setMultiChoiceItems(names, on, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int which, boolean checked) {
                        repo.setFavorite(list.get(which), checked);
                        refresh();
                    }
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void showHidden() {
        List<String> names = new ArrayList<String>();
        List<Runnable> actions = new ArrayList<Runnable>();
        for (final AppEntry a : repo.hidden(all)) {
            names.add(a.tag == null ? a.label : a.label + " (" + a.tag + ")");
            actions.add(new Runnable() {
                @Override public void run() { repo.setHidden(a, false); refresh(); }
            });
        }
        menu("Tap to show again", names, actions);
    }

    @Override public void onClockClick() {
        open(new Intent("android.intent.action.SHOW_ALARMS"));
    }

    /** Falls back to the older on/off wallpaper setting. */
    private String theme() {
        return prefs().getString("theme", prefs().getBoolean("wallpaper", false) ? Scenes.WALLPAPER : Scenes.DARK);
    }

    @Override public void onClockChosen(int style) {
        prefs().edit().putInt("clock", style).apply();
    }

    /** Dark status bar icons on light themes, and the reverse. */
    @Override public void onBarsLight(boolean light) {
        WindowInsetsController bars = getWindow().getInsetsController();
        int both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (bars != null) bars.setSystemBarsAppearance(light ? both : 0, both);
    }

    @Override public void onBrowseEnd() { syncLock(false); }

    /** Updates the lock screen if it should match the theme and doesn't yet. */
    private void syncLock(final boolean announce) {
        if (destroyed || !prefs().getBoolean("lockMatch", false) || view.isBrowsing()) return;
        final String scene = Scenes.resolve(theme(), Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        if (scene.equals(prefs().getString("lockScene", "")) || scene.equals(lockTried)) return;
        lockTried = scene;
        final Rect screen = getWindowManager().getMaximumWindowMetrics().getBounds();
        worker.execute(new Runnable() {
            @Override public void run() {
                final boolean ok = LockScreen.apply(MainActivity.this, scene, screen.width(), screen.height());
                if (ok) prefs().edit().putString("lockScene", scene).apply();
                main.post(new Runnable() {
                    @Override public void run() {
                        if (destroyed) return;
                        if (!ok) toast("Android didn't allow the lock screen change");
                        else if (announce) toast("Lock screen now matches your theme");
                    }
                });
            }
        });
    }

    private void askLockMatch() {
        if (!LockScreen.allowed(this)) {
            toast("This phone doesn't allow apps to change the lock screen");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Match the lock screen to your theme?")
                .setMessage("This replaces your current lock screen picture. Android doesn't let Ripple Home "
                        + "save a copy, so make sure you still have it in Gallery if you want it back.")
                .setNegativeButton("Keep my picture", null)
                .setPositiveButton("Match theme", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        prefs().edit().putBoolean("lockMatch", true).remove("lockScene").apply();
                        lockTried = "";
                        syncLock(true);
                    }
                })
                .show();
    }

    private void stopLockMatch() {
        prefs().edit().putBoolean("lockMatch", false).remove("lockScene").apply();
        new AlertDialog.Builder(this)
                .setTitle("Lock screen no longer follows your theme")
                .setMessage("The last theme picture stays until you choose another one.")
                .setNegativeButton("Leave it", null)
                .setPositiveButton("Choose a picture", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        open(new Intent("android.intent.action.SET_WALLPAPER"));
                    }
                })
                .show();
    }

    @Override public void onThemeChosen(String id) {
        prefs().edit().putString("theme", id).apply();
    }

    @Override public void onFirstSlide() {
        prefs().edit().putBoolean("hintSeen", true).apply();
    }

    private void menu(String title, List<String> names, final List<Runnable> actions) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { actions.get(which).run(); }
                })
                .show();
    }

    private void open(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("Not available on this phone");
        } catch (SecurityException e) {
            toast("Android didn't allow that");
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
