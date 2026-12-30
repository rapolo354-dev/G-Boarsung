package dev.jason.gboardpatches.extension.settings;

import android.app.Application;
import android.content.res.Resources;
import android.graphics.Color;
import android.os.Build;

/** Translates the fixed blues and greys of the settings UI into the wallpaper palette. */
public final class GboardDynamicColor {
    private static final int[] TONES = {0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000};
    private static final float[] LIGHTNESS = {100, 99, 95, 90, 80, 70, 60, 50, 40, 30, 20, 10, 0};

    private GboardDynamicColor() {
    }

    /** Keeps alpha. Reds, greens and other meaningful colours are returned unchanged. */
    public static int map(int color) {
        if (Build.VERSION.SDK_INT < 31 || Color.alpha(color) == 0) {
            return color;
        }
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        float lightness = perceivedLightness(color);
        boolean blue = hsv[0] >= 190f && hsv[0] <= 260f;
        boolean grey = hsv[1] < 0.12f;
        // Pale blue containers have low saturation but still belong to the accent.
        boolean accent = blue && (hsv[1] > 0.55f || (lightness > 85f && hsv[1] > 0.08f));
        if (!blue && !grey) {
            return color;
        }
        int tone = 0;
        for (int index = 1; index < TONES.length; index++) {
            if (Math.abs(LIGHTNESS[index] - lightness) < Math.abs(LIGHTNESS[tone] - lightness)) {
                tone = index;
            }
        }
        String family = accent ? "accent1" : grey ? "neutral1" : "neutral2";
        try {
            Resources resources = resources();
            int id = resources.getIdentifier(
                    "system_" + family + "_" + TONES[tone], "color", "android");
            if (id == 0) {
                return color;
            }
            return (resources.getColor(id, null) & 0x00FFFFFF) | (color & 0xFF000000);
        } catch (Throwable unavailable) {
            return color;
        }
    }

    private static Resources resources() {
        try {
            Application app = (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
            if (app != null) {
                return app.getResources();
            }
        } catch (Throwable hidden) {
            // Fall back to the framework resources below.
        }
        return Resources.getSystem();
    }

    private static float perceivedLightness(int color) {
        double y = Color.luminance(color);
        return (float) (y > 0.008856 ? 116.0 * Math.cbrt(y) - 16.0 : 903.3 * y);
    }
}
