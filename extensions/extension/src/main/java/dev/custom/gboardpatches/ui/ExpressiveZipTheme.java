package dev.custom.gboardpatches.ui;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import dev.jason.gboardpatches.extension.customtheme.GboardCustomThemeInstaller;


/** Writes a full Gboard theme ZIP from three seed colours and activates it. */
final class ExpressiveZipTheme {
    private static final String FOLDER = "Rapolo10dev-Gthemes";
    private static final String KEY_FOLLOW = "zip_follow_wallpaper";
    private static final String KEY_STAMP = "zip_stamp";
    private static final String KEY_FILE = "zip_file";
    private static volatile boolean busy;
    private static final String KEY_COLORS = "zip_colors";

    private static final String TEMPLATE = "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";

    /**
     * Saves the theme in Downloads and activates it. {@code follow} rebuilds it after wallpaper
     * changes. Returns the saved file name. Slow: call off the main thread.
     */
    static synchronized String apply(Context context, int[] seeds, boolean follow) throws Exception {
        if (Build.VERSION.SDK_INT < 29) {
            throw new UnsupportedOperationException("Necesita Android 10 o superior");
        }
        boolean night = ExpressivePalette.night(context);
        // A new id and name every time, so Gboard cannot reuse a theme it already loaded.
        long unique = System.currentTimeMillis();
        String label = new SimpleDateFormat("dd-MM HH.mm.ss", Locale.ROOT).format(new Date(unique));
        String css;
        File source = new File(context.getCacheDir(), "expressive_theme.zip");
        try (ZipInputStream template = new ZipInputStream(
                     new ByteArrayInputStream(Base64.decode(TEMPLATE, Base64.DEFAULT)));
             ZipOutputStream output = new ZipOutputStream(new FileOutputStream(source))) {
            byte[] buffer = new byte[8192];
            ZipEntry entry;
            while ((entry = template.getNextEntry()) != null) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                int read;
                while ((read = template.read(buffer)) > 0) {
                    bytes.write(buffer, 0, read);
                }
                byte[] content = bytes.toByteArray();
                if (entry.getName().equals("metadata.json")) {
                    String json = new String(content, StandardCharsets.UTF_8)
                            .replace("Espeon Expressive 2", "Expressive " + label)
                            .replace("patcher_1765665000009", "expressive_" + unique);
                    if (night) {
                        json = json.replace("\"is_light_theme\": true", "\"is_light_theme\": false");
                    }
                    content = json.getBytes(StandardCharsets.UTF_8);
                }
                write(output, entry.getName(), content);
            }
            css = variables(seeds, night);
            write(output, "variables.css", css.getBytes(StandardCharsets.UTF_8));
        }
        String name = "Expressive_" + unique + ".zip";
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
        ContentResolver resolver = context.getContentResolver();
        Uri target = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (target == null) {
            throw new java.io.IOException("No se pudo crear el archivo en Descargas");
        }
        try (InputStream input = new FileInputStream(source);
             OutputStream output = resolver.openOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
        }
        // The installer consumes the cached copy; the one in Downloads stays.
        File installed = GboardCustomThemeInstaller.install(context, source, true);
        SharedPreferences prefs = editorPreferences(context);
        String previous = prefs.getString(KEY_FILE, null);
        if (previous != null && !previous.equals(installed.getName())) {
            new File(context.getFilesDir(), previous).delete();
        }
        prefs.edit()
                .putString(KEY_FILE, installed.getName())
                .putString(KEY_COLORS, css)
                .putBoolean(KEY_FOLLOW, follow && Build.VERSION.SDK_INT >= 31)
                .putString(KEY_STAMP, Build.VERSION.SDK_INT >= 31 ? stamp(context) : null)
                .apply();
        return name;
    }

    /**
     * Board, label, accent, key, special and space colours of the generated theme, or null when
     * another theme is active.
     */
    static int[] activeColors(Context context) {
        SharedPreferences prefs = editorPreferences(context);
        String css = prefs.getString(KEY_COLORS, null);
        String active = context.createDeviceProtectedStorageContext()
                .getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_PRIVATE)
                .getString("additional_keyboard_theme", "");
        if (css == null || !("files:" + prefs.getString(KEY_FILE, "")).equals(active)) {
            return null;
        }
        String[] names = {"bg", "label", "accent", "key_bg", "secondary_key_bg", "space"};
        int[] colors = new int[names.length];
        for (int i = 0; i < names.length; i++) {
            int at = css.indexOf("web_color_" + names[i] + " #");
            if (at < 0) {
                return null;
            }
            colors[i] = Color.parseColor("#" + css.substring(css.indexOf('#', at) + 1,
                    css.indexOf(';', at)));
        }
        return colors;
    }

    private static SharedPreferences editorPreferences(Context context) {
        return context.getSharedPreferences(KeyboardThemeRuntime.PREFS, Context.MODE_PRIVATE);
    }

    private static String stamp(Context context) {
        return context.getColor(android.R.color.system_accent1_500) + ":"
                + context.getColor(android.R.color.system_accent3_500) + ":"
                + ExpressivePalette.night(context);
    }

    /** Rebuilds the theme after a wallpaper change, only while it is still the one in use. */
    static void followWallpaper(final Context context, final SharedPreferences prefs) {
        if (Build.VERSION.SDK_INT < 31 || busy || !prefs.getBoolean(KEY_FOLLOW, false)) {
            return;
        }
        if (stamp(context).equals(prefs.getString(KEY_STAMP, null))) {
            return;
        }
        String active = context.createDeviceProtectedStorageContext()
                .getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_PRIVATE)
                .getString("additional_keyboard_theme", "");
        if (!("files:" + prefs.getString(KEY_FILE, "")).equals(active)) {
            return;
        }
        busy = true;
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    apply(app, ExpressivePalette.systemSeeds(app), true);
                } catch (Throwable failure) {
                    Log.w("GboardPatches", "Expressive theme refresh failed", failure);
                    prefs.edit().putBoolean(KEY_FOLLOW, false).apply();
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    private static void write(ZipOutputStream output, String name, byte[] content)
            throws java.io.IOException {
        output.putNextEntry(new ZipEntry(name));
        output.write(content);
        output.closeEntry();
    }

    private static String variables(int[] seeds, boolean night) {
        float a = hue(seeds[0]);
        float b = hue(seeds[1]);
        float c = hue(seeds[2]);
        StringBuilder css = new StringBuilder();
        define(css, "bg", night ? hsl(a, .40f, .14f) : hsl(a, .65f, .83f));
        define(css, "label", night ? hsl(a, .55f, .93f) : hsl(a, .40f, .15f));
        define(css, "accent", hsl(c, .55f, .42f));
        define(css, "accent_pressed", hsl(c, .55f, .32f));
        define(css, "key_bg", night ? hsl(a, .28f, .25f) : hsl(a, .85f, .97f));
        define(css, "key_bg_pressed", night ? hsl(a, .30f, .35f) : hsl(a, .70f, .91f));
        define(css, "secondary_key_bg", night ? hsl(b, .42f, .30f) : hsl(b, .55f, .70f));
        define(css, "secondary_key_bg_pressed", night ? hsl(b, .42f, .40f) : hsl(b, .55f, .60f));
        define(css, "popup", night ? hsl(b, .50f, .36f) : hsl(b, .90f, .74f));
        define(css, "space", night ? hsl(c, .35f, .30f) : hsl(c, .80f, .86f));
        define(css, "candidate", night ? hsl(c, .40f, .26f) : hsl(c, .75f, .87f));
        return css.toString();
    }

    private static void define(StringBuilder css, String name, int color) {
        css.append("@def web_color_").append(name).append(' ')
                .append(String.format("#%06x", color & 0xFFFFFF)).append(";\n");
    }

    private static float hue(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        return hsv[0];
    }

    private static int hsl(float h, float s, float l) {
        float value = l + s * Math.min(l, 1f - l);
        float saturation = value == 0f ? 0f : 2f * (1f - l / value);
        return Color.HSVToColor(new float[] {h, saturation, value});
    }
}
