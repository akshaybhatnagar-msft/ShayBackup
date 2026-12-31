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
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.text.format.DateFormat;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class MainActivity extends Activity implements HomeView.Host {

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private AppRepo repo;
    private HomeView view;
    private LauncherApps launcher;
    private List<AppEntry> all = new ArrayList<AppEntry>();
    private volatile int generation;
    private boolean destroyed;
    /** Separate from the icon worker, so a slow connection never delays app icons. */
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private long weatherTried;
    private volatile int weatherTurn;
    /** Last scene sent to the lock screen in this session, so a refusal isn't retried every minute. */
    private String lockTried = "";

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            view.invalidate();
            syncLock(false);
            showWeather();
            refreshWeather(false);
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
        net.shutdownNow();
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
        showWeather();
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
                refreshWeather(true);
            }
        });
        names.add("Weather: " + weatherLabel());
        actions.add(new Runnable() {
            @Override public void run() { weatherMenu(); }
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

    // ---- Weather ----

    private static final int AUTO = 0, CITY = 1, OFF = 2;

    private int weatherMode() { return prefs().getInt("weatherMode", AUTO); }

    private boolean fahrenheit() {
        String country = Locale.getDefault().getCountry();
        return prefs().getBoolean("fahrenheit", country.equals("US") || country.equals("LR"));
    }

    private boolean mayLocate() {
        return checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION") == PackageManager.PERMISSION_GRANTED;
    }

    private String weatherLabel() {
        if (weatherMode() == OFF) return "off";
        if (weatherMode() == CITY) return prefs().getString("cityName", "");
        return mayLocate() ? "my location" : "New Delhi only";
    }

    private void showWeather() {
        long now = System.currentTimeMillis();
        Weather here = Weather.load(prefs().getString("weatherHere", ""));
        Weather delhi = Weather.load(prefs().getString("weatherDelhi", ""));
        if (here != null && !here.youngerThan(Weather.STALE_MS, now)) here = null;
        if (delhi != null && !delhi.youngerThan(Weather.STALE_MS, now)) delhi = null;
        view.setWeather(weatherMode() != OFF, here, delhi, fahrenheit());
    }

    /** Runs only while the home screen is showing: every half hour, or every 5 minutes after a failure. */
    private void refreshWeather(boolean force) {
        if (destroyed || weatherMode() == OFF) return;
        if (weatherMode() == AUTO && !mayLocate() && !prefs().getBoolean("askedLocation", false)) {
            prefs().edit().putBoolean("askedLocation", true).apply();
            requestPermissions(new String[] {"android.permission.ACCESS_COARSE_LOCATION"}, 1);
        }
        long now = System.currentTimeMillis();
        if (!force && Math.abs(now - weatherTried) < 5 * 60000L) return;
        final int turn = ++weatherTurn;
        weatherTried = now;
        Weather delhi = Weather.load(prefs().getString("weatherDelhi", ""));
        Weather here = Weather.load(prefs().getString("weatherHere", ""));
        if (prefs().getBoolean("worldClocks", true) && (delhi == null || !delhi.youngerThan(Weather.FRESH_MS, now))) {
            fetchWeather("weatherDelhi", 28.6, 77.2, turn);
        }
        if (here != null && here.youngerThan(Weather.FRESH_MS, now)) return;
        if (weatherMode() == CITY) {
            fetchWeather("weatherHere", Double.parseDouble(prefs().getString("cityLat", "0")),
                    Double.parseDouble(prefs().getString("cityLon", "0")), turn);
        } else if (mayLocate()) {
            locate(turn);
        }
    }

    private void locate(final int turn) {
        LocationManager finder = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        try {
            for (String provider : finder.getProviders(true)) {
                if (provider.equals(LocationManager.GPS_PROVIDER)) continue; // Needs precise access.
                Location l = finder.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null && System.currentTimeMillis() - best.getTime() < 3600000L) {
                fetchWeather("weatherHere", best.getLatitude(), best.getLongitude(), turn);
                return;
            }
            final Location old = best;
            String ask = Build.VERSION.SDK_INT >= 31 && finder.isProviderEnabled("fused")
                    ? "fused" : LocationManager.NETWORK_PROVIDER;
            finder.getCurrentLocation(ask, null, getMainExecutor(), new Consumer<Location>() {
                @Override public void accept(Location l) {
                    Location use = l != null ? l : old;
                    if (use != null) fetchWeather("weatherHere", use.getLatitude(), use.getLongitude(), turn);
                }
            });
        } catch (RuntimeException e) {
            // Location is switched off or unavailable: use the last place if there was one.
            if (best != null) fetchWeather("weatherHere", best.getLatitude(), best.getLongitude(), turn);
        }
    }

    private void fetchWeather(final String slot, final double lat, final double lon, final int turn) {
        if (destroyed) return;
        net.execute(new Runnable() {
            @Override public void run() {
                final Weather w;
                try {
                    w = Weather.fetch(lat, lon);
                } catch (Exception e) {
                    return; // Offline or a bad reply. The old reading stays until it is too old.
                }
                main.post(new Runnable() {
                    @Override public void run() {
                        // A newer request means the place or setting changed meanwhile.
                        if (destroyed || turn != weatherTurn) return;
                        prefs().edit().putString(slot, w.save()).apply();
                        showWeather();
                    }
                });
            }
        });
    }

    @Override public void onRequestPermissionsResult(int code, String[] wanted, int[] results) {
        super.onRequestPermissionsResult(code, wanted, results);
        if (mayLocate()) refreshWeather(true);
        else if (results.length > 0) toast("To set a city instead, hold an empty spot and tap Weather");
    }

    private void setWeatherMode(int mode) {
        // The old reading may be for a different place.
        prefs().edit().putInt("weatherMode", mode).remove("weatherHere").apply();
        showWeather();
        refreshWeather(true);
    }

    private void weatherMenu() {
        List<String> names = new ArrayList<String>();
        List<Runnable> actions = new ArrayList<Runnable>();
        names.add("Use my location");
        actions.add(new Runnable() {
            @Override public void run() {
                setWeatherMode(AUTO);
                if (mayLocate()) return;
                if (shouldShowRequestPermissionRationale("android.permission.ACCESS_COARSE_LOCATION")) {
                    requestPermissions(new String[] {"android.permission.ACCESS_COARSE_LOCATION"}, 1);
                } else {
                    toast("Allow Location under Permissions");
                    open(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",
                            Uri.fromParts("package", getPackageName(), null)));
                }
            }
        });
        names.add("Type a city");
        actions.add(new Runnable() {
            @Override public void run() { askCity(); }
        });
        final boolean f = fahrenheit();
        names.add("Units: " + (f ? "\u00B0F" : "\u00B0C"));
        actions.add(new Runnable() {
            @Override public void run() {
                prefs().edit().putBoolean("fahrenheit", !f).apply();
                showWeather();
            }
        });
        names.add("Turn weather off");
        actions.add(new Runnable() {
            @Override public void run() { setWeatherMode(OFF); }
        });
        names.add("Weather data by Open-Meteo.com");
        actions.add(new Runnable() {
            @Override public void run() { open(new Intent("android.intent.action.VIEW", Uri.parse("https://open-meteo.com/"))); }
        });
        menu("Weather", names, actions);
    }

    private void askCity() {
        final EditText box = new EditText(this);
        box.setSingleLine(true);
        box.setHint("City, or City, State");
        new AlertDialog.Builder(this)
                .setTitle("Local weather for")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Set", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { findCity(box.getText().toString()); }
                })
                .show();
    }

    private void findCity(final String typed) {
        net.execute(new Runnable() {
            @Override public void run() {
                String[] hit = null;
                boolean online = true;
                try {
                    hit = Weather.findCity(typed);
                } catch (Exception e) {
                    online = false;
                }
                final String[] city = hit;
                final String problem = online ? "Couldn't find that city" : "Couldn't reach the weather service";
                main.post(new Runnable() {
                    @Override public void run() {
                        if (destroyed) return;
                        if (city == null) {
                            toast(problem);
                            return;
                        }
                        prefs().edit().putString("cityLat", city[0]).putString("cityLon", city[1])
                                .putString("cityName", city[2]).apply();
                        setWeatherMode(CITY);
                        toast("Weather set to " + city[2]);
                    }
                });
            }
        });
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
