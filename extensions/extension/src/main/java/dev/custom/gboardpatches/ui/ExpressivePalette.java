package dev.custom.gboardpatches.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;

import java.io.InputStream;

/** Builds a colourful Material 3 Expressive style palette from the wallpaper or an image. */
final class ExpressivePalette {
    static final String KEY_FOLLOW = "expressive_follow_wallpaper";
    private static final String KEY_STAMP = "expressive_stamp";

    int[] seeds;
    int accent, keyBg, keyText, modBg, modText, enterBg, enterText, pressed, border;

    static boolean night(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Returns null below Android 12, where the system exposes no wallpaper colours. */
    static ExpressivePalette fromWallpaper(Context context) {
        if (Build.VERSION.SDK_INT < 31) {
            return null;
        }
        return build(systemSeeds(context), night(context));
    }

    static int[] systemSeeds(Context context) {
        return new int[] {
                context.getColor(android.R.color.system_accent1_500),
                context.getColor(android.R.color.system_accent2_500),
                context.getColor(android.R.color.system_accent3_500)
        };
    }

    static ExpressivePalette fromImage(Context context, Uri uri) throws Exception {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, options);
        }
        options.inSampleSize = Math.max(1, Math.max(options.outWidth, options.outHeight) / 128);
        options.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) {
            return null;
        }
        float[] weight = new float[36];
        int[] sample = new int[36];
        float[] best = new float[36];
        float[] hsv = new float[3];
        for (int y = 0; y < bitmap.getHeight(); y += 2) {
            for (int x = 0; x < bitmap.getWidth(); x += 2) {
                int color = bitmap.getPixel(x, y);
                Color.colorToHSV(color, hsv);
                float strength = Color.alpha(color) < 128 ? 0f : hsv[1] * hsv[2];
                if (strength < 0.08f) {
                    continue;
                }
                int bin = ((int) (hsv[0] / 10f)) % 36;
                weight[bin] += strength;
                if (strength > best[bin]) {
                    best[bin] = strength;
                    sample[bin] = color;
                }
            }
        }
        bitmap.recycle();
        int first = strongest(weight, -1, -1);
        if (first < 0) {
            return build(new int[] {0xFF6750A4, 0xFF625B71, 0xFF7D5260}, night(context));
        }
        int second = strongest(weight, first, -1);
        int third = strongest(weight, first, second);
        return build(new int[] {
                sample[first],
                second < 0 ? shift(sample[first], 40f) : sample[second],
                third < 0 ? shift(sample[first], 160f) : sample[third]
        }, night(context));
    }

    private static int strongest(float[] weight, int first, int second) {
        int result = -1;
        for (int bin = 0; bin < weight.length; bin++) {
            if (weight[bin] <= 0f || near(bin, first) || near(bin, second)) {
                continue;
            }
            if (result < 0 || weight[bin] > weight[result]) {
                result = bin;
            }
        }
        return result;
    }

    private static boolean near(int bin, int other) {
        if (other < 0) {
            return false;
        }
        int distance = Math.abs(bin - other);
        return Math.min(distance, 36 - distance) < 4;
    }

    private static int shift(int color, float degrees) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + degrees) % 360f;
        return Color.HSVToColor(hsv);
    }

    private static ExpressivePalette build(int[] seeds, boolean night) {
        float a = hue(seeds[0]);
        float b = hue(seeds[1]);
        float c = hue(seeds[2]);
        ExpressivePalette p = new ExpressivePalette();
        if (night) {
            p.keyBg = hsl(0xE0, a, .28f, .23f);
            p.keyText = hsl(0xFF, a, .60f, .93f);
            p.modBg = hsl(0xEA, b, .45f, .32f);
            p.modText = hsl(0xFF, b, .70f, .92f);
            p.enterBg = hsl(0xFF, c, .75f, .75f);
            p.enterText = hsl(0xFF, c, .50f, .14f);
            p.pressed = hsl(0xFF, c, .45f, .40f);
            p.border = hsl(0x99, a, .35f, .40f);
        } else {
            // Translucent on purpose: live blur stays visible behind the keys.
            p.keyBg = hsl(0xE0, a, .65f, .96f);
            p.keyText = hsl(0xFF, a, .40f, .14f);
            p.modBg = hsl(0xEA, b, .65f, .80f);
            p.modText = hsl(0xFF, b, .45f, .15f);
            p.enterBg = hsl(0xFF, c, .55f, .45f);
            p.enterText = Color.WHITE;
            p.pressed = hsl(0xFF, c, .80f, .82f);
            p.border = hsl(0x99, a, .55f, .80f);
        }
        p.accent = p.enterBg;
        p.seeds = seeds;
        return p;
    }

    private static float hue(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        return hsv[0];
    }

    private static int hsl(int alpha, float h, float s, float l) {
        float value = l + s * Math.min(l, 1f - l);
        float saturation = value == 0f ? 0f : 2f * (1f - l / value);
        return Color.HSVToColor(alpha, new float[] {h, saturation, value});
    }

    /** Rewrites the saved colours when the wallpaper or dark mode changed. Cheap otherwise. */
    static void followWallpaper(Context context, SharedPreferences prefs) {
        if (Build.VERSION.SDK_INT < 31 || !prefs.getBoolean(KEY_FOLLOW, false)) {
            return;
        }
        String stamp = context.getColor(android.R.color.system_accent1_500) + ":"
                + context.getColor(android.R.color.system_accent3_500) + ":" + night(context) + ":2";
        if (stamp.equals(prefs.getString(KEY_STAMP, null))) {
            return;
        }
        ExpressivePalette p = fromWallpaper(context);
        prefs.edit()
                .putInt(KeyboardThemeRuntime.KEY_ACCENT, p.accent)
                // Gboard paints the panel and the strip under it, so both always match.
                .remove(KeyboardThemeRuntime.KEY_BOARD_BG)
                .putInt(KeyboardThemeRuntime.KEY_KEY_BG, p.keyBg)
                .putInt(KeyboardThemeRuntime.KEY_KEY_TEXT, p.keyText)
                .putInt(KeyboardThemeRuntime.KEY_MOD_BG, p.modBg)
                .putInt(KeyboardThemeRuntime.KEY_MOD_TEXT, p.modText)
                .putInt(KeyboardThemeRuntime.KEY_ENTER_BG, p.enterBg)
                .putInt(KeyboardThemeRuntime.KEY_ENTER_TEXT, p.enterText)
                .putInt(KeyboardThemeRuntime.KEY_PRESSED_BG, p.pressed)
                .putInt(KeyboardThemeRuntime.KEY_BORDER_COLOR, p.border)
                .putString(KEY_STAMP, stamp)
                .apply();
    }
}
