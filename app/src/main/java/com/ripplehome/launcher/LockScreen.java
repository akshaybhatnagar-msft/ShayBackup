package com.ripplehome.launcher;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.io.IOException;

/** Puts the launcher's theme on the lock screen. Never touches the home wallpaper. */
final class LockScreen {
    private LockScreen() {}

    static boolean allowed(Context context) {
        WallpaperManager w = WallpaperManager.getInstance(context);
        return w.isWallpaperSupported() && w.isSetWallpaperAllowed();
    }

    /** Slow: call off the main thread. Returns false if Android refused. */
    static boolean apply(Context context, String scene, int width, int height) {
        try {
            WallpaperManager w = WallpaperManager.getInstance(context);
            if (scene.equals(Scenes.WALLPAPER)) {
                // Without its own picture, the lock screen shows the phone's home wallpaper.
                w.clear(WallpaperManager.FLAG_LOCK);
                return true;
            }
            Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Scenes.paint(new Canvas(picture), scene, width, height);
            return w.setBitmap(picture, null, true, WallpaperManager.FLAG_LOCK) != 0;
        } catch (IOException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
