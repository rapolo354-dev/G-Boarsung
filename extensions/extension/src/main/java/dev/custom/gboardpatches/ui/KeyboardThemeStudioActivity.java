package dev.custom.gboardpatches.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSwitchDrawables;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Theme Builder: edits the keyboard colours, corner radius and key font applied by the runtime. */
public class KeyboardThemeStudioActivity extends Activity {

    private static final int REQUEST_FONT = 41;
    private static final int REQUEST_PACK = 42;
    private static final int REQUEST_THEMES = 43;
    private static final int REQUEST_TREE = 44;
    private static final int REQUEST_EXPORT = 45;
    private static final int REQUEST_IMAGE = 46;
    private static final int REQUEST_ZIP_IMAGE = 47;
    /** Only themes written by this screen carry it, so imported scenes never sort as saved. */
    private static final String SAVED_MARKER = "\"studioSaved\": true";

    private SharedPreferences prefs;

    private Switch enabledSwitch;
    private Switch followSwitch;
    private EditText accentField;
    private EditText backgroundField;
    private EditText textField;
    private SeekBar radiusSlider;
    private TextView radiusLabel;
    private EditText boardField;
    private EditText modifierBgField;
    private EditText modifierTextField;
    private EditText enterBgField;
    private EditText enterTextField;
    private EditText pressedField;
    private EditText borderColorField;
    private EditText borderWidthField;
    private TextView fontLabel;
    private TextView packLabel;

    private String fontPath;
    private Typeface previewTypeface;

    private LinearLayout themeContainer;
    /** Painted-face JSON of the loaded scene, applied together with the flat colours. */
    private String pendingKeySkin;
    /** Name of the theme currently loaded or last saved, used for export file names. */
    private String currentThemeName;
    /** Remembers that name across launches, so export is still named after the theme. */
    private static final String KEY_THEME_NAME = "theme_name";
    private final List<String> themeNames = new ArrayList<String>();
    private final List<File> themeFiles = new ArrayList<File>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(KeyboardThemeRuntime.PREFS, MODE_PRIVATE);
        setContentView(buildScreen());
        loadValues();
        renderPreview();
    }

    private boolean night;
    private int surface, card, onSurface, muted, divider, circle, primary, onPrimary;
    private KeyboardPreviewView preview;
    private final List<View> swatches = new ArrayList<View>();
    private final List<EditText> swatchFields = new ArrayList<EditText>();

    private int tone(int resource, int fallback) {
        return android.os.Build.VERSION.SDK_INT >= 31 ? getColor(resource) : fallback;
    }

    private void loadTones() {
        night = ExpressivePalette.night(this);
        surface = night ? tone(android.R.color.system_neutral1_900, 0xFF1B1B1F)
                : tone(android.R.color.system_accent1_50, 0xFFF7ECF4);
        card = night ? tone(android.R.color.system_neutral1_800, 0xFF303034)
                : tone(android.R.color.system_neutral1_10, 0xFFFFFBFF);
        onSurface = night ? 0xFFEDE6EC : 0xFF2B252A;
        muted = night ? 0xFFC9C0C8 : 0xFF625B62;
        divider = night ? 0x33FFFFFF : 0x1F000000;
        circle = night ? tone(android.R.color.system_accent1_700, 0xFF5B3F63)
                : tone(android.R.color.system_accent1_200, 0xFFC5A8CB);
        primary = night ? tone(android.R.color.system_accent1_200, 0xFFD9BCE0)
                : tone(android.R.color.system_accent1_600, 0xFF75527B);
        onPrimary = night ? 0xFF2B1B30 : 0xFFFFFFFF;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private TextView text(String value, float size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    /** A rounded settings card with an optional section name above it. */
    private LinearLayout section(LinearLayout root, String name) {
        if (name != null) {
            TextView header = text(name, 14f, primary);
            header.setTypeface(Typeface.DEFAULT_BOLD);
            header.setPadding(dp(16), dp(20), 0, dp(8));
            root.addView(header);
        }
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        sections.add(group);
        root.addView(group);
        return group;
    }

    /** Adds one row (leading circle, then content) and returns the content column. */
    private LinearLayout row(LinearLayout group, String icon) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(16), dp(12), dp(16), dp(12));
        line.setMinimumHeight(dp(72));
        TextView leading = text(icon, 18f, onSurface);
        leading.setGravity(Gravity.CENTER);
        leading.setBackground(round(circle, 20));
        line.addView(leading, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), 0, 0, 0);
        line.addView(content, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lineParams.topMargin = group.getChildCount() > 0 ? dp(3) : 0;
        group.addView(line, lineParams);
        return content;
    }

    private void action(LinearLayout group, String icon, String title, String summary,
            final Runnable run) {
        LinearLayout content = row(group, icon);
        content.addView(text(title, 17f, onSurface));
        if (summary != null) {
            content.addView(text(summary, 14f, muted));
        }
        LinearLayout line = (LinearLayout) content.getParent();
        line.addView(text("›", 24f, muted));
        line.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                run.run();
            }
        });
    }

    private Switch toggle(LinearLayout group, String icon, String title, String summary) {
        LinearLayout content = row(group, icon);
        content.addView(text(title, 17f, onSurface));
        content.addView(text(summary, 14f, muted));
        Switch control = new Switch(this);
        float density = getResources().getDisplayMetrics().density;
        GboardPatchesSwitchDrawables.Colors colors = new GboardPatchesSwitchDrawables.Colors(
                primary, night ? 0xFF36343B : 0xFFE6E0E9, night ? 0xFF938F99 : 0xFF79747E,
                onPrimary, night ? 0xFF938F99 : 0xFF79747E, primary);
        control.setShowText(false);
        control.setSwitchMinWidth(dp(GboardPatchesSwitchDrawables.TRACK_WIDTH_DP));
        control.setThumbDrawable(new GboardPatchesSwitchDrawables.ThumbDrawable(density, colors));
        control.setTrackDrawable(new GboardPatchesSwitchDrawables.TrackDrawable(density, colors));
        control.setBackground(null);
        ((LinearLayout) content.getParent()).addView(control);
        return control;
    }

    private Button pill(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(16f);
        button.setTextColor(foreground);
        button.setBackground(round(background, 28));
        button.setStateListAnimator(null);
        return button;
    }

    private void pickImage(int request) {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*"), request);
    }

    private boolean needsAndroid12() {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            return false;
        }
        Toast.makeText(this, "Necesita Android 12 o superior", Toast.LENGTH_SHORT).show();
        return true;
    }

    private final List<LinearLayout> sections = new ArrayList<LinearLayout>();

    /** Large outer corners, small inner ones: the grouped list of Material 3 Expressive. */
    private void styleSegments() {
        for (LinearLayout group : sections) {
            int count = group.getChildCount();
            for (int index = 0; index < count; index++) {
                float top = dp(index == 0 ? 24 : 6);
                float bottom = dp(index == count - 1 ? 24 : 6);
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(card);
                shape.setCornerRadii(new float[] {
                        top, top, top, top, bottom, bottom, bottom, bottom});
                group.getChildAt(index).setBackground(new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(divider), shape, null));
            }
        }
    }

    /** Thin rounded track with a narrow pill handle. */
    private void styleSlider(SeekBar slider) {
        GradientDrawable rest = round(night ? 0xFF4A4458 : circle, 2);
        rest.setSize(0, dp(4));
        GradientDrawable filled = round(primary, 2);
        filled.setSize(0, dp(4));
        android.graphics.drawable.LayerDrawable track = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] {rest,
                        new android.graphics.drawable.ClipDrawable(filled, Gravity.START,
                                android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        for (int layer = 0; layer < 2; layer++) {
            track.setLayerHeight(layer, dp(4));
            track.setLayerGravity(layer, Gravity.CENTER_VERTICAL);
        }
        GradientDrawable handle = round(primary, 2);
        handle.setSize(dp(4), dp(28));
        slider.setProgressDrawable(track);
        slider.setThumb(handle);
        slider.setSplitTrack(false);
        slider.setBackground(null);
        slider.setMinimumHeight(dp(44));
        slider.setPadding(dp(4), dp(8), dp(4), dp(8));
    }

    private View buildScreen() {
        sections.clear();
        loadTones();
        swatches.clear();
        swatchFields.clear();

        final LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(surface);
        // Android 15 and later draw edge to edge, so keep clear of the system bars.
        screen.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            @SuppressWarnings("deprecation")
            public android.view.WindowInsets onApplyWindowInsets(View v,
                    android.view.WindowInsets insets) {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        getWindow().setStatusBarColor(surface);
        getWindow().setNavigationBarColor(surface);
        if (!night) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        TextView title = text("Editor de temas", 30f, onSurface);
        title.setPadding(dp(24), dp(16), dp(24), dp(12));
        screen.addView(title);

        // Pinned above the scrolling list so every change is visible while editing.
        preview = new KeyboardPreviewView(this);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.setMargins(dp(16), 0, dp(16), dp(4));
        if (getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
            screen.addView(preview, previewParams);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), 0, dp(16), dp(24));
        if (preview.getParent() == null) {
            root.addView(preview, previewParams);
        }

        LinearLayout full = section(root, "Tema completo");
        action(full, "✦", "Expressive: colores del fondo",
                "Todo el teclado, cambia con tu fondo de pantalla", new Runnable() {
            @Override
            public void run() {
                if (!needsAndroid12()) {
                    applyFullTheme(ExpressivePalette.systemSeeds(KeyboardThemeStudioActivity.this), true);
                }
            }
        });
        action(full, "▣", "Expressive: desde una imagen", "Todo el teclado, colores fijos",
                new Runnable() {
            @Override
            public void run() {
                pickImage(REQUEST_ZIP_IMAGE);
            }
        });

        LinearLayout faces = section(root, "Fondo de teclas");
        enabledSwitch = toggle(faces, "◉", "Personalizar teclas", "Pinta las teclas sobre el tema");
        enabledSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                renderPreview();
            }
        });
        action(faces, "✦", "Expressive fondo de teclas: fondo", "Colores de tu fondo de pantalla",
                new Runnable() {
            @Override
            public void run() {
                if (!needsAndroid12()) {
                    fillPalette(ExpressivePalette.fromWallpaper(KeyboardThemeStudioActivity.this));
                    followSwitch.setChecked(true);
                }
            }
        });
        action(faces, "▣", "Expressive fondo de teclas: imagen", "Colores de una foto",
                new Runnable() {
            @Override
            public void run() {
                pickImage(REQUEST_IMAGE);
            }
        });
        followSwitch = toggle(faces, "↻", "Seguir el fondo de pantalla",
                "Actualiza solo los colores de las teclas");

        LinearLayout colors = section(root, "Teclas normales");
        accentField = addColorField(colors, "Acento", "#4285F4");
        backgroundField = addColorField(colors, "Fondo de tecla", "#202124");
        textField = addColorField(colors, "Letras", "#FFFFFF");
        LinearLayout special = section(root, "Teclas especiales");
        modifierBgField = addOptionalColorField(special, "Teclas especiales", "#FF2A2C2E");
        modifierTextField = addOptionalColorField(special, "Letras especiales", "#FFDDDDDD");
        enterBgField = addOptionalColorField(special, "Tecla Enter", "#FF178A8C");
        enterTextField = addOptionalColorField(special, "Icono de Enter", "#FFFFFFFF");
        LinearLayout panel = section(root, "Pulsación, borde y fondo");
        pressedField = addOptionalColorField(panel, "Tecla presionada", "#FF3C4043");
        borderColorField = addOptionalColorField(panel, "Borde", "#FF178A8C");
        boardField = addOptionalColorField(panel, "Fondo del teclado", "Vacío: el del tema");

        LinearLayout shape = section(root, "Forma");
        LinearLayout corners = row(shape, "▢");
        radiusLabel = text("", 17f, onSurface);
        corners.addView(radiusLabel);
        radiusSlider = new SeekBar(this);
        radiusSlider.setMax(32);
        radiusSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                renderPreview();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        styleSlider(radiusSlider);
        corners.addView(radiusSlider);
        LinearLayout width = row(shape, "◻");
        width.addView(text("Grosor del borde (dp)", 17f, onSurface));
        borderWidthField = field("", "2");
        borderWidthField.setInputType(InputType.TYPE_CLASS_NUMBER);
        width.addView(borderWidthField);

        LinearLayout extras = section(root, "Fuente");
        action(extras, "Aa", "Elegir fuente", ".ttf u .otf", new Runnable() {
            @Override
            public void run() {
                pickFontFile();
            }
        });
        action(extras, "↺", "Usar la fuente de Gboard", null, new Runnable() {
            @Override
            public void run() {
                fontPath = null;
                previewTypeface = null;
                updateFontLabel();
                renderPreview();
            }
        });
        fontLabel = text("", 14f, muted);
        row(extras, "ⓘ").addView(fontLabel);
        LinearLayout icons = section(root, "Iconos");
        action(icons, "★", "Importar iconos", ".wmicons.zip", new Runnable() {
            @Override
            public void run() {
                pickIconPack();
            }
        });
        action(icons, "✕", "Quitar iconos", null, new Runnable() {
            @Override
            public void run() {
                clearIconPack();
            }
        });
        packLabel = text("", 14f, muted);
        row(icons, "ⓘ").addView(packLabel);

        LinearLayout mine = section(root, "Mis temas");
        action(mine, "＋", "Guardar este tema", null, new Runnable() {
            @Override
            public void run() {
                promptForThemeName();
            }
        });
        action(mine, "↑", "Exportar", null, new Runnable() {
            @Override
            public void run() {
                exportTheme();
            }
        });
        action(mine, "↓", "Importar temas", ".zip o .json", new Runnable() {
            @Override
            public void run() {
                pickThemeFiles();
            }
        });
        action(mine, "▤", "Importar una carpeta", null, new Runnable() {
            @Override
            public void run() {
                pickThemeFolder();
            }
        });
        // A plain container, not a ListView: a list nested in this ScrollView cannot be dragged.
        themeContainer = new LinearLayout(this);
        themeContainer.setOrientation(LinearLayout.VERTICAL);
        themeContainer.setPadding(dp(16), dp(8), dp(16), 0);
        root.addView(themeContainer);
        styleSegments();

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(0, dp(24), 0, 0);
        Button reset = pill("Restablecer", card, onSurface);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetValues();
            }
        });
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, dp(56), 1f);
        left.setMargins(0, 0, dp(8), 0);
        actions.addView(reset, left);
        Button save = pill("Guardar y aplicar", primary, onPrimary);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveValues();
            }
        });
        actions.addView(save, new LinearLayout.LayoutParams(0, dp(56), 1.4f));
        root.addView(actions);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        screen.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return screen;
    }

    private EditText field(String value, String hint) {
        EditText field = new EditText(this);
        field.setText(value);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setTextSize(14f);
        field.setTextColor(muted);
        field.setHintTextColor((muted & 0x00FFFFFF) | 0x80000000);
        field.setBackground(null);
        field.setPadding(0, dp(2), 0, dp(2));
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderPreview();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        return field;
    }

    /** A colour row: the leading circle shows the colour, the text below it is editable. */
    private EditText addColorField(LinearLayout group, String label, String initial) {
        LinearLayout content = row(group, "");
        content.addView(text(label, 17f, onSurface));
        EditText field = field(initial, "#AARRGGBB");
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        content.addView(field);
        swatches.add(((LinearLayout) content.getParent()).getChildAt(0));
        swatchFields.add(field);
        return field;
    }

    private void applyFullTheme(final int[] seeds, final boolean follow) {
        // Saved key colours paint over themes; switch them off so the whole new theme shows.
        prefs.edit()
            .putBoolean(KeyboardThemeRuntime.KEY_ENABLED, false)
            .putBoolean(ExpressivePalette.KEY_FOLLOW, false)
            .apply();
        final android.content.Context app = getApplicationContext();
        Toast.makeText(this, "Creando tema...", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String message;
                try {
                    ExpressiveZipTheme.apply(app, seeds, follow);
                    message = "Tema aplicado y guardado en Descargas/Rapolo10dev-Gthemes";
                } catch (Throwable failure) {
                    android.util.Log.w("GboardPatches", "Expressive theme failed", failure);
                    message = "No se pudo crear: " + failure.getMessage();
                }
                final String result = message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(app, result, Toast.LENGTH_LONG).show();
                        loadValues();
                        renderPreview();
                    }
                });
            }
        }).start();
    }

    /** Fills the editable fields; nothing is stored until the theme is applied. */
    private void fillPalette(ExpressivePalette palette) {
        accentField.setText(toHex(palette.accent));
        boardField.setText("");
        backgroundField.setText(toHex(palette.keyBg));
        textField.setText(toHex(palette.keyText));
        modifierBgField.setText(toHex(palette.modBg));
        modifierTextField.setText(toHex(palette.modText));
        enterBgField.setText(toHex(palette.enterBg));
        enterTextField.setText(toHex(palette.enterText));
        pressedField.setText(toHex(palette.pressed));
        borderColorField.setText(toHex(palette.border));
        borderWidthField.setText("1");
        radiusSlider.setProgress(14);
        pendingKeySkin = null;
        enabledSwitch.setChecked(true);
        renderPreview();
        Toast.makeText(this, "Colores listos: aplica el tema para guardarlos",
            Toast.LENGTH_LONG).show();
    }

    private void loadValues() {
        followSwitch.setChecked(prefs.getBoolean(ExpressivePalette.KEY_FOLLOW, false));
        enabledSwitch.setChecked(prefs.getBoolean(KeyboardThemeRuntime.KEY_ENABLED, false));
        accentField.setText(toHex(prefs.getInt(
            KeyboardThemeRuntime.KEY_ACCENT, KeyboardThemeRuntime.DEFAULT_ACCENT)));
        backgroundField.setText(toHex(prefs.getInt(
            KeyboardThemeRuntime.KEY_KEY_BG, KeyboardThemeRuntime.DEFAULT_KEY_BG)));
        textField.setText(toHex(prefs.getInt(
            KeyboardThemeRuntime.KEY_KEY_TEXT, KeyboardThemeRuntime.DEFAULT_KEY_TEXT)));
        radiusSlider.setProgress(prefs.getInt(
            KeyboardThemeRuntime.KEY_RADIUS, KeyboardThemeRuntime.DEFAULT_RADIUS));
        boardField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_BOARD_BG));
        modifierBgField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_MOD_BG));
        modifierTextField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_MOD_TEXT));
        enterBgField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_ENTER_BG));
        enterTextField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_ENTER_TEXT));
        pressedField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_PRESSED_BG));
        borderColorField.setText(loadOptional(prefs, KeyboardThemeRuntime.KEY_BORDER_COLOR));
        borderWidthField.setText(prefs.contains(KeyboardThemeRuntime.KEY_BORDER_WIDTH)
            ? String.valueOf(prefs.getInt(KeyboardThemeRuntime.KEY_BORDER_WIDTH, 2)) : "");
        fontPath = prefs.getString(KeyboardThemeRuntime.KEY_FONT, null);
        pendingKeySkin = prefs.getString(KeyboardThemeRuntime.KEY_KEY_SKIN, null);
        currentThemeName = prefs.getString(KEY_THEME_NAME, null);
        previewTypeface = loadTypeface(fontPath);
        updateFontLabel();
        updatePackLabel();
        refreshThemeList();
    }

    private void saveValues() {
        Integer accent = parseColor(accentField);
        Integer background = parseColor(backgroundField);
        Integer text = parseColor(textField);
        if (accent == null || background == null || text == null) {
            Toast.makeText(this, "Usa un color con formato #FF4285F4", Toast.LENGTH_SHORT).show();
            return;
        }
        SharedPreferences.Editor editor = prefs.edit()
            .putBoolean(KeyboardThemeRuntime.KEY_ENABLED, enabledSwitch.isChecked())
            .putInt(KeyboardThemeRuntime.KEY_ACCENT, accent)
            .putInt(KeyboardThemeRuntime.KEY_KEY_BG, background)
            .putInt(KeyboardThemeRuntime.KEY_KEY_TEXT, text)
            .putInt(KeyboardThemeRuntime.KEY_RADIUS, radiusSlider.getProgress());
        if (fontPath == null) {
            editor.remove(KeyboardThemeRuntime.KEY_FONT);
        } else {
            editor.putString(KeyboardThemeRuntime.KEY_FONT, fontPath);
        }
        putOptional(editor, KeyboardThemeRuntime.KEY_BOARD_BG, boardField);
        putOptional(editor, KeyboardThemeRuntime.KEY_MOD_BG, modifierBgField);
        putOptional(editor, KeyboardThemeRuntime.KEY_MOD_TEXT, modifierTextField);
        putOptional(editor, KeyboardThemeRuntime.KEY_ENTER_BG, enterBgField);
        putOptional(editor, KeyboardThemeRuntime.KEY_ENTER_TEXT, enterTextField);
        putOptional(editor, KeyboardThemeRuntime.KEY_PRESSED_BG, pressedField);
        putOptional(editor, KeyboardThemeRuntime.KEY_BORDER_COLOR, borderColorField);
        String widthValue = borderWidthField.getText().toString().trim();
        if (widthValue.length() == 0) {
            editor.remove(KeyboardThemeRuntime.KEY_BORDER_WIDTH);
        } else {
            try {
                editor.putInt(KeyboardThemeRuntime.KEY_BORDER_WIDTH,
                    Math.max(0, Integer.parseInt(widthValue)));
            } catch (NumberFormatException invalid) {
                editor.remove(KeyboardThemeRuntime.KEY_BORDER_WIDTH);
            }
        }
        if (pendingKeySkin == null) {
            editor.remove(KeyboardThemeRuntime.KEY_KEY_SKIN);
        } else {
            editor.putString(KeyboardThemeRuntime.KEY_KEY_SKIN, pendingKeySkin);
        }
        editor.putBoolean(ExpressivePalette.KEY_FOLLOW, followSwitch.isChecked());
        editor.remove("expressive_stamp");
        editor.apply();
        Toast.makeText(this, "Tema guardado", Toast.LENGTH_SHORT).show();
        renderPreview();
        finish();
    }

    private void resetValues() {
        prefs.edit()
            .putBoolean(KeyboardThemeRuntime.KEY_ENABLED, false)
            .putInt(KeyboardThemeRuntime.KEY_ACCENT, KeyboardThemeRuntime.DEFAULT_ACCENT)
            .putInt(KeyboardThemeRuntime.KEY_KEY_BG, KeyboardThemeRuntime.DEFAULT_KEY_BG)
            .putInt(KeyboardThemeRuntime.KEY_KEY_TEXT, KeyboardThemeRuntime.DEFAULT_KEY_TEXT)
            .putInt(KeyboardThemeRuntime.KEY_RADIUS, KeyboardThemeRuntime.DEFAULT_RADIUS)
            .remove(KeyboardThemeRuntime.KEY_FONT)
            .remove(KeyboardThemeRuntime.KEY_BOARD_BG)
            .remove(KeyboardThemeRuntime.KEY_MOD_BG)
            .remove(KeyboardThemeRuntime.KEY_MOD_TEXT)
            .remove(KeyboardThemeRuntime.KEY_ENTER_BG)
            .remove(KeyboardThemeRuntime.KEY_ENTER_TEXT)
            .remove(KeyboardThemeRuntime.KEY_PRESSED_BG)
            .remove(KeyboardThemeRuntime.KEY_BORDER_COLOR)
            .remove(KeyboardThemeRuntime.KEY_BORDER_WIDTH)
            .remove(KeyboardThemeRuntime.KEY_KEY_SKIN)
            .remove(ExpressivePalette.KEY_FOLLOW)
            .apply();
        pendingKeySkin = null;
        fontPath = null;
        previewTypeface = null;
        loadValues();
        renderPreview();
    }

    private void renderPreview() {
        if (preview == null || borderWidthField == null) {
            return;
        }
        for (int i = 0; i < swatches.size(); i++) {
            Integer color = parseColor(swatchFields.get(i));
            GradientDrawable dot = round(color == null ? 0x00000000 : color, 20);
            dot.setStroke(dp(2), circle);
            swatches.get(i).setBackground(dot);
        }
        int radius = radiusSlider == null ? KeyboardThemeRuntime.DEFAULT_RADIUS : radiusSlider.getProgress();
        if (radiusLabel != null) {
            radiusLabel.setText("Redondeo de teclas: " + radius + " dp");
        }

        // Start from the theme underneath: the generated one if it is active, else dynamic colour.
        int[] theme = ExpressiveZipTheme.activeColors(this);
        if (theme == null) {
            int key = night ? tone(android.R.color.system_neutral1_800, 0xFF303034)
                    : tone(android.R.color.system_neutral1_10, 0xFFFFFFFF);
            int special = night ? tone(android.R.color.system_accent2_700, 0xFF43474E)
                    : tone(android.R.color.system_accent2_100, 0xFFDDE1F0);
            theme = new int[] {
                    night ? tone(android.R.color.system_neutral1_900, 0xFF1B1B1F)
                            : tone(android.R.color.system_accent2_50, 0xFFECEEF6),
                    onSurface, primary, key, special, key};
        }
        preview.board = theme[0];
        preview.keyText = theme[1];
        preview.key = theme[3];
        preview.mod = theme[4];
        preview.modText = theme[1];
        preview.space = theme[5];
        preview.enter = theme[2];
        preview.enterText = onPrimary;
        preview.toolbar = theme[4];
        preview.radius = 10;
        preview.borderWidth = 0;
        preview.typeface = previewTypeface;

        if (enabledSwitch != null && enabledSwitch.isChecked()) {
            preview.key = colorOrDefault(backgroundField, KeyboardThemeRuntime.DEFAULT_KEY_BG);
            preview.keyText = colorOrDefault(textField, KeyboardThemeRuntime.DEFAULT_KEY_TEXT);
            preview.mod = colorOrDefault(modifierBgField, preview.key);
            preview.modText = colorOrDefault(modifierTextField, preview.keyText);
            preview.space = preview.key;
            preview.enter = colorOrDefault(enterBgField, preview.key);
            preview.enterText = colorOrDefault(enterTextField, preview.keyText);
            preview.board = colorOrDefault(boardField, preview.board);
            preview.radius = radius;
            preview.border = colorOrDefault(borderColorField,
                    colorOrDefault(accentField, KeyboardThemeRuntime.DEFAULT_ACCENT));
            int stroke = 2;
            try {
                String value = borderWidthField.getText().toString().trim();
                if (value.length() > 0) {
                    stroke = Math.max(0, Integer.parseInt(value));
                }
            } catch (NumberFormatException invalid) {
                stroke = 2;
            }
            preview.borderWidth = stroke;
        }
        preview.invalidate();
    }

    private void pickFontFile() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra("android.intent.extra.MIME_TYPES", new String[] {
            "font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf",
            "application/x-font", "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQUEST_FONT);
        } catch (Throwable missingPicker) {
            Toast.makeText(this, "No hay un selector de archivos disponible", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_ZIP_IMAGE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                try {
                    ExpressivePalette palette = ExpressivePalette.fromImage(this, data.getData());
                    if (palette != null) {
                        applyFullTheme(palette.seeds, false);
                    }
                } catch (Throwable failure) {
                    Toast.makeText(this, "No se pudo leer la imagen", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        if (requestCode == REQUEST_IMAGE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                try {
                    ExpressivePalette palette = ExpressivePalette.fromImage(this, data.getData());
                    if (palette != null) {
                        followSwitch.setChecked(false);
                        fillPalette(palette);
                    }
                } catch (Throwable failure) {
                    Toast.makeText(this, "No se pudo leer la imagen", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQUEST_PACK) {
            importIconPack(data.getData());
            return;
        }
        if (requestCode == REQUEST_THEMES) {
            importThemeUris(data);
            return;
        }
        if (requestCode == REQUEST_TREE) {
            importThemeTree(data.getData());
            return;
        }
        if (requestCode == REQUEST_EXPORT) {
            writeThemeTo(data.getData());
            return;
        }
        if (requestCode != REQUEST_FONT) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        String copied = copyFontIntoAppStorage(uri);
        if (copied == null) {
            Toast.makeText(this, "No se pudo leer la fuente", Toast.LENGTH_SHORT).show();
            return;
        }
        Typeface loaded = loadTypeface(copied);
        if (loaded == null) {
            Toast.makeText(this, "El archivo no contiene una fuente válida", Toast.LENGTH_SHORT).show();
            new File(copied).delete();
            return;
        }
        fontPath = copied;
        previewTypeface = loaded;
        updateFontLabel();
        renderPreview();
        Toast.makeText(this, "Fuente seleccionada. Pulsa Guardar y aplicar.", Toast.LENGTH_SHORT).show();
    }

    /** Copies the picked document into app storage so Gboard can read it after a reboot. */
    private String copyFontIntoAppStorage(Uri uri) {
        String name = "keyfont.ttf";
        try {
            String display = uri.getLastPathSegment();
            if (display != null && display.toLowerCase().endsWith(".otf")) {
                name = "keyfont.otf";
            }
        } catch (Throwable ignored) {
        }
        File target = new File(getFilesDir(), name);
        new File(getFilesDir(), name.endsWith(".otf") ? "keyfont.ttf" : "keyfont.otf").delete();
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            if (input == null) {
                return null;
            }
            try {
                OutputStream output = new FileOutputStream(target);
                try {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                } finally {
                    output.close();
                }
            } finally {
                input.close();
            }
            return target.getAbsolutePath();
        } catch (Throwable failed) {
            return null;
        }
    }

    private File themeDirectory() {
        File dir = new File(getFilesDir(), "themes");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    private void pickThemeFiles() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
        intent.putExtra("android.intent.extra.MIME_TYPES", new String[] {
            "application/zip", "application/json", "application/octet-stream", "text/plain"
        });
        try {
            startActivityForResult(intent, REQUEST_THEMES);
        } catch (Throwable missingPicker) {
            Toast.makeText(this, "No hay un selector de archivos disponible", Toast.LENGTH_SHORT).show();
        }
    }

    private EditText addOptionalColorField(LinearLayout parent, String label, String hint) {
        EditText field = addColorField(parent, label, "");
        field.setHint(hint);
        return field;
    }

    private static void setOptional(EditText field, String json, String key) {
        long value = jsonLong(json, key, -1L);
        field.setText(value >= 0 ? toHex((int) value) : "");
    }

    private static String loadOptional(SharedPreferences prefs, String key) {
        return prefs.contains(key) ? toHex(prefs.getInt(key, 0)) : "";
    }

    private static void putOptional(SharedPreferences.Editor editor, String key, EditText field) {
        String value = field.getText().toString().trim();
        if (value.length() == 0) {
            editor.remove(key);
        } else {
            Integer parsed = parseColor(field);
            if (parsed == null) {
                editor.remove(key);
            } else {
                editor.putInt(key, parsed);
            }
        }
    }

    private void promptForThemeName() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(Color.BLACK);   // the dialog surface is light, so keep the name readable
        input.setHintTextColor(Color.GRAY);
        input.setHint("Nombre del tema");
        new AlertDialog.Builder(this)
            .setTitle("Guardar tema")
            .setMessage("Los temas guardados aparecerán en la lista y nunca se sobrescribirán.")
            .setView(input)
            .setPositiveButton("Guardar", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    saveThemeAsPreset(input.getText() == null ? "" : input.getText().toString());
                }
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private void saveThemeAsPreset(String requested) {
        String name = requested == null ? "" : requested.trim();
        if (name.length() == 0) {
            name = "Mi tema";
        }
        File target = uniqueThemeFile(name);
        if (!writeText(target, buildThemeJson(name))) {
            Toast.makeText(this, "No se pudo guardar el tema", Toast.LENGTH_SHORT).show();
            return;
        }
        currentThemeName = name;
        prefs.edit().putString(KEY_THEME_NAME, name).apply();
        refreshThemeList();
        String shown = target.getName();
        if (shown.endsWith(".json")) {
            shown = shown.substring(0, shown.length() - 5);
        }
        Toast.makeText(this, "Guardado como " + shown, Toast.LENGTH_SHORT).show();
    }

    /** Never overwrites: an existing name gets a "(2)", "(3)"… suffix instead. */
    private File uniqueThemeFile(String name) {
        String base = sanitizeFileName(name);
        File file = new File(themeDirectory(), base + ".wmtheme.json");
        int index = 2;
        while (file.exists()) {
            file = new File(themeDirectory(), base + " (" + index + ").wmtheme.json");
            index++;
        }
        return file;
    }

    private static String sanitizeFileName(String name) {
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_') {
                cleaned.append(c);
            }
        }
        String result = cleaned.toString().trim();
        return result.length() == 0 ? "theme" : result;
    }

    /** File name for the exported scene, taken from the theme itself. */
    private String exportFileName() {
        String name = currentThemeName;
        if (name == null || name.trim().length() == 0) {
            name = "Mi tema";
        }
        return sanitizeFileName(name) + ".wmtheme.json";
    }

    private void exportTheme() {
        Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra("android.intent.extra.TITLE", exportFileName());
        try {
            startActivityForResult(intent, REQUEST_EXPORT);
        } catch (Throwable missingPicker) {
            Toast.makeText(this, "No hay un selector de destino disponible", Toast.LENGTH_SHORT).show();
        }
    }

    private void writeThemeTo(Uri uri) {
        if (uri == null) {
            return;
        }
        String name = displayName(uri, exportFileName());
        int dot = name.indexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        if (currentThemeName != null && currentThemeName.trim().length() > 0) {
            name = currentThemeName.trim();
        }
        try {
            OutputStream output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                throw new java.io.IOException("no stream");
            }
            try {
                output.write(buildThemeJson(name).getBytes("UTF-8"));
            } finally {
                output.close();
            }
            Toast.makeText(this, "Tema exportado: " + name, Toast.LENGTH_SHORT).show();
        } catch (Throwable failed) {
            Toast.makeText(this, "No se pudo exportar el tema", Toast.LENGTH_SHORT).show();
        }
    }

    /** Serialises the fields exactly the way a .wmtheme.json scene does. */
    private String buildThemeJson(String name) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"id\": \"studio_")
            .append(sanitizeFileName(name).toLowerCase().replace(' ', '_')).append("\",\n");
        json.append("  \"name\": \"").append(name.replace("\\", "")).append("\",\n");
        json.append("  \"studioSaved\": true,\n");
        appendColor(json, "accent", parseColor(accentField));
        appendColor(json, "keyBackground", parseColor(backgroundField));
        appendColor(json, "keyText", parseColor(textField));
        appendColor(json, "boardBackground", parseColor(boardField));
        appendColor(json, "modifierKeyBackground", parseColor(modifierBgField));
        appendColor(json, "modifierKeyText", parseColor(modifierTextField));
        appendColor(json, "enterKeyBackground", parseColor(enterBgField));
        appendColor(json, "enterKeyText", parseColor(enterTextField));
        appendColor(json, "pressedKeyBackground", parseColor(pressedField));
        appendColor(json, "keyBorderColor", parseColor(borderColorField));
        json.append("  \"keyCornerRadiusDp\": ").append(radiusSlider.getProgress()).append(",\n");
        String width = borderWidthField.getText().toString().trim();
        int strokeWidth = 2;
        if (width.length() > 0) {
            try {
                strokeWidth = Math.max(0, Integer.parseInt(width));
            } catch (NumberFormatException invalid) {
                strokeWidth = 2;
            }
        }
        json.append("  \"keyBorderWidthDp\": ").append(strokeWidth);
        // The painted faces are the scene, so the saved/exported file carries them verbatim;
        // without this the theme reloads as flat colours only.
        if (pendingKeySkin != null && pendingKeySkin.trim().length() > 0) {
            json.append(",\n  \"keySkin\": ").append(pendingKeySkin.trim());
        }
        json.append("\n}\n");
        return json.toString();
    }

    private static void appendColor(StringBuilder json, String key, Integer value) {
        if (value == null) {
            return;
        }
        json.append("  \"").append(key).append("\": ")
            .append(value & 0xFFFFFFFFL).append(",\n");
    }

    private static boolean writeText(File file, String text) {
        try {
            OutputStream output = new FileOutputStream(file);
            try {
                output.write(text.getBytes("UTF-8"));
            } finally {
                output.close();
            }
            return true;
        } catch (Throwable failed) {
            return false;
        }
    }

    private void pickThemeFolder() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT_TREE");
        try {
            startActivityForResult(intent, REQUEST_TREE);
        } catch (Throwable missingPicker) {
            Toast.makeText(this, "No hay un selector de carpetas disponible", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Copies every *.wmtheme.json below a picked folder. DocumentsContract is reached
     * reflectively because the build's android.jar predates it.
     */
    private void importThemeTree(Uri treeUri) {
        if (treeUri == null) {
            return;
        }
        int imported = 0;
        try {
            Class<?> documents = Class.forName("android.provider.DocumentsContract");
            java.lang.reflect.Method treeDocId = documents.getMethod("getTreeDocumentId", Uri.class);
            String rootId = (String) treeDocId.invoke(null, treeUri);
            imported = importThemeTreeChildren(treeUri, rootId, documents, 0);
        } catch (Throwable failed) {
            Toast.makeText(this, "No se pudo leer la carpeta", Toast.LENGTH_SHORT).show();
        }
        refreshThemeList();
        Toast.makeText(this, imported == 0
            ? "No se encontraron archivos .wmtheme.json en esa carpeta"
            : "Importados: " + imported + " themes", Toast.LENGTH_SHORT).show();
    }

    private int importThemeTreeChildren(Uri treeUri, String documentId, Class<?> documents, int depth) {
        int imported = 0;
        if (documentId == null || depth > 2) {
            return 0;
        }
        try {
            java.lang.reflect.Method buildChildren = documents.getMethod(
                "buildChildDocumentsUriUsingTree", Uri.class, String.class);
            java.lang.reflect.Method buildDocument = documents.getMethod(
                "buildDocumentUriUsingTree", Uri.class, String.class);
            Uri children = (Uri) buildChildren.invoke(null, treeUri, documentId);
            android.database.Cursor cursor = getContentResolver().query(children, new String[] {
                "document_id", "_display_name", "mime_type"
            }, null, null, null);
            if (cursor == null) {
                return 0;
            }
            try {
                while (cursor.moveToNext()) {
                    String childId = cursor.getString(0);
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    if ("vnd.android.document/directory".equals(mime)) {
                        imported += importThemeTreeChildren(treeUri, childId, documents, depth + 1);
                        continue;
                    }
                    if (name == null || !name.toLowerCase().endsWith(".json")) {
                        continue;
                    }
                    Uri document = (Uri) buildDocument.invoke(null, treeUri, childId);
                    if (copyInto(document, new File(themeDirectory(), name))) {
                        imported++;
                    }
                }
            } finally {
                cursor.close();
            }
        } catch (Throwable failed) {
        }
        return imported;
    }

    private void importThemeUris(Intent data) {
        List<Uri> uris = new ArrayList<Uri>();
        try {
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count; i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
        } catch (Throwable ignored) {
        }
        int imported = 0;
        for (int i = 0; i < uris.size(); i++) {
            Uri uri = uris.get(i);
            String name = displayName(uri, "theme.json").toLowerCase();
            if (name.endsWith(".zip") || name.endsWith(".rar")) {
                if (name.endsWith(".rar")) {
                    Toast.makeText(this, "Los archivos RAR no son compatibles. Extráelos primero.", Toast.LENGTH_LONG).show();
                    continue;
                }
                imported += importThemeZip(uri);
            } else {
                File target = new File(themeDirectory(), displayName(uri, "theme.wmtheme.json"));
                if (copyInto(uri, target)) {
                    imported++;
                }
            }
        }
        refreshThemeList();
        Toast.makeText(this, imported == 0
            ? "No se importaron archivos .wmtheme.json"
            : "Importados: " + imported + " themes", Toast.LENGTH_SHORT).show();
    }

    private int importThemeZip(Uri uri) {
        int imported = 0;
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            if (input == null) {
                return 0;
            }
            ZipInputStream zip = new ZipInputStream(input);
            try {
                ZipEntry entry = zip.getNextEntry();
                while (entry != null) {
                    String name = entry.getName();
                    if (!entry.isDirectory()
                        && name.toLowerCase().endsWith(".json")
                        && name.toLowerCase().contains("wmtheme")) {
                        String base = name.substring(name.lastIndexOf('/') + 1);
                        File target = new File(themeDirectory(), base);
                        OutputStream output = new FileOutputStream(target);
                        try {
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = zip.read(buffer)) != -1) {
                                output.write(buffer, 0, read);
                            }
                        } finally {
                            output.close();
                        }
                        imported++;
                    }
                    entry = zip.getNextEntry();
                }
            } finally {
                zip.close();
                input.close();
            }
        } catch (Throwable failed) {
        }
        return imported;
    }

    private void refreshThemeList() {
        if (themeContainer == null) {
            return;
        }
        themeNames.clear();
        themeFiles.clear();
        themeContainer.removeAllViews();
        File[] files = themeDirectory().listFiles();
        if (files != null) {
            List<File> sorted = new ArrayList<File>();
            for (int i = 0; i < files.length; i++) {
                if (files[i].isFile() && files[i].getName().endsWith(".json")) {
                    sorted.add(files[i]);
                }
            }
            Collections.sort(sorted, new java.util.Comparator<File>() {
                @Override
                public int compare(File left, File right) {
                    boolean leftMine = isSavedHere(left);
                    boolean rightMine = isSavedHere(right);
                    if (leftMine != rightMine) {
                        return leftMine ? -1 : 1;
                    }
                    return left.getName().compareToIgnoreCase(right.getName());
                }
            });
            for (int i = 0; i < sorted.size(); i++) {
                final File file = sorted.get(i);
                String name = readThemeName(file);
                String suffix = fileNameSuffix(name, file);
                if (suffix.length() > 0) {
                    name = name + " " + suffix;
                }
                themeFiles.add(file);
                themeNames.add(name);

                TextView row = new TextView(this);
                row.setText(name);
                row.setTextColor(onSurface);
                row.setTextSize(15f);
                row.setPadding(dp(8), dp(12), dp(8), dp(12));
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        applyPreset(file);
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        showThemeActions(file);
                        return true;
                    }
                });
                themeContainer.addView(row);
            }
        }
    }

    /** "(2)" for the second save of a name, so duplicates stay distinguishable in the list. */
    private static String fileNameSuffix(String displayName, File file) {
        String stripped = file.getName();
        if (stripped.endsWith(".wmtheme.json")) {
            stripped = stripped.substring(0, stripped.length() - ".wmtheme.json".length());
        } else if (stripped.endsWith(".json")) {
            stripped = stripped.substring(0, stripped.length() - 5);
        }
        String base = sanitizeFileName(displayName);
        if (!stripped.startsWith(base) || stripped.equals(base)) {
            return "";
        }
        return stripped.substring(base.length()).trim();
    }

    /** Themes saved from this screen carry a marker and are listed first. */
    private static boolean isSavedHere(File file) {
        try {
            return readText(file).contains(SAVED_MARKER);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String readThemeName(File file) {
        try {
            String name = jsonString(readText(file), "name");
            if (name != null && name.length() > 0) {
                return name;
            }
        } catch (Throwable ignored) {
        }
        String fileName = file.getName();
        return fileName.endsWith(".json") ? fileName.substring(0, fileName.length() - 5) : fileName;
    }

    /** Loads the flat colours and radius a .wmtheme.json scene defines into the editable fields. */
    private void applyPreset(File file) {
        followSwitch.setChecked(false);
        try {
            String json = readText(file);
            long accent = jsonLong(json, "accent", -1L);
            long background = jsonLong(json, "keyBackground", -1L);
            long text = jsonLong(json, "keyText", -1L);
            long radius = jsonLong(json, "keyCornerRadiusDp", -1L);
            setOptional(boardField, json, "boardBackground");
            setOptional(modifierBgField, json, "modifierKeyBackground");
            setOptional(modifierTextField, json, "modifierKeyText");
            setOptional(enterBgField, json, "enterKeyBackground");
            setOptional(enterTextField, json, "enterKeyText");
            setOptional(pressedField, json, "pressedKeyBackground");
            setOptional(borderColorField, json, "keyBorderColor");
            pendingKeySkin = extractJsonObject(json, "keySkin");
            long strokeWidth = jsonLong(json, "keyBorderWidthDp", -1L);
            if (strokeWidth >= 0) {
                borderWidthField.setText(String.valueOf(strokeWidth));
            } else {
                borderWidthField.setText("");
            }
            if (accent >= 0) {
                accentField.setText(toHex((int) accent));
            }
            if (background >= 0) {
                backgroundField.setText(toHex((int) background));
            }
            if (text >= 0) {
                textField.setText(toHex((int) text));
            }
            if (radius >= 0) {
                radiusSlider.setProgress((int) Math.max(0L, Math.min(32L, radius)));
            }
            currentThemeName = readThemeName(file);
            prefs.edit().putString(KEY_THEME_NAME, readThemeName(file)).apply();
            renderPreview();
            Toast.makeText(this, "Tema cargado: " + readThemeName(file) + ". Pulsa Guardar y aplicar.",
                Toast.LENGTH_SHORT).show();
        } catch (Throwable failed) {
            Toast.makeText(this, "No se pudo leer el tema", Toast.LENGTH_SHORT).show();
        }
    }

    /** Long-press menu on a theme row: continue editing it, rename it, or delete it. */
    private void showThemeActions(final File file) {
        final String name = readThemeName(file);
        new AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(new String[] {"Editar tema", "Cambiar nombre", "Eliminar"},
                new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            applyPreset(file);
                        } else if (which == 1) {
                            promptRename(file, name);
                        } else {
                            confirmDelete(file, name);
                        }
                    }
                })
            .show();
    }

    private void promptRename(final File file, String current) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(Color.BLACK);
        input.setHintTextColor(Color.GRAY);
        input.setText(current == null ? "" : current);
        new AlertDialog.Builder(this)
            .setTitle("Cambiar nombre del tema")
            .setView(input)
            .setPositiveButton("Cambiar nombre", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    renameTheme(file, input.getText() == null ? "" : input.getText().toString());
                }
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    /** Renames the scene and its file; an existing name gets a suffix instead of being replaced. */
    private void renameTheme(File file, String requested) {
        String name = requested == null ? "" : requested.trim();
        if (name.length() == 0) {
            Toast.makeText(this, "El nombre no puede estar vacío", Toast.LENGTH_SHORT).show();
            return;
        }
        String oldName = readThemeName(file);
        String json = readText(file);
        String updated = replaceJsonString(json, "name", name);
        String newBase = sanitizeFileName(name);
        File target = newBase.equals(sanitizeFileName(oldName)) ? file : uniqueThemeFile(name);
        if (!writeText(target, updated)) {
            Toast.makeText(this, "No se pudo cambiar el nombre del tema", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!target.equals(file)) {
            file.delete();
        }
        if (oldName.equals(currentThemeName)) {
            currentThemeName = name;
            prefs.edit().putString(KEY_THEME_NAME, name).apply();
        }
        refreshThemeList();
        Toast.makeText(this, "Nuevo nombre: " + readThemeName(target), Toast.LENGTH_SHORT).show();
    }

    private void confirmDelete(final File file, final String name) {
        new AlertDialog.Builder(this)
            .setTitle("Eliminar tema")
            .setMessage("\"" + name + "\" will be removed for good.")
            .setPositiveButton("Eliminar", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (file.delete()) {
                        if (name.equals(currentThemeName)) {
                            currentThemeName = null;
                            prefs.edit().remove(KEY_THEME_NAME).apply();
                        }
                        refreshThemeList();
                        Toast.makeText(KeyboardThemeStudioActivity.this,
                            "Eliminado: " + name, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(KeyboardThemeStudioActivity.this,
                            "No se pudo eliminar el tema", Toast.LENGTH_SHORT).show();
                    }
                }
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    /** Replaces the textual value of one top-level key, leaving nested data untouched. */
    static String replaceJsonString(String json, String key, String value) {
        int at = json.indexOf("\"" + key + "\"");
        if (at < 0) {
            return json;
        }
        int colon = json.indexOf(':', at);
        if (colon < 0) {
            return json;
        }
        int quote = json.indexOf("\"", colon + 1);
        if (quote < 0) {
            return json;
        }
        int end = quote + 1;
        boolean escaped = false;
        while (end < json.length()) {
            char c = json.charAt(end);
            if (escaped) {
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            }
            end++;
        }
        if (end >= json.length()) {
            return json;
        }
        String clean = value.replace("\\", "").replace("\"", "");
        return json.substring(0, quote + 1) + clean + json.substring(end);
    }

    /** Cuts a nested object value (here "keySkin") out of the scene, braces and strings intact. */
    static String extractJsonObject(String json, String key) {
        int at = json.indexOf("\"" + key + "\"");
        if (at < 0) {
            return null;
        }
        int open = json.indexOf('{', at);
        if (open < 0) {
            return null;
        }
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = open; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return json.substring(open, i + 1);
                }
            }
        }
        return null;
    }

    /** Minimal JSON field readers: the build's android.jar predates org.json. */
    private static String jsonString(String json, String key) {
        try {
            int at = json.indexOf("\"" + key + "\"");
            if (at < 0) {
                return null;
            }
            int colon = json.indexOf(':', at);
            if (colon < 0) {
                return null;
            }
            int quote = json.indexOf('"', colon + 1);
            if (quote < 0) {
                return null;
            }
            int end = quote + 1;
            while (end < json.length()) {
                char c = json.charAt(end);
                if (c == 92) {
                    end += 2;
                    continue;
                }
                if (c == '"') {
                    break;
                }
                end++;
            }
            return json.substring(quote + 1, Math.min(end, json.length()));
        } catch (Throwable failed) {
            return null;
        }
    }

    private static long jsonLong(String json, String key, long fallback) {
        try {
            int at = json.indexOf("\"" + key + "\"");
            if (at < 0) {
                return fallback;
            }
            int colon = json.indexOf(':', at);
            if (colon < 0) {
                return fallback;
            }
            int index = colon + 1;
            while (index < json.length() && Character.isWhitespace(json.charAt(index))) {
                index++;
            }
            int start = index;
            if (index < json.length() && (json.charAt(index) == '-' || json.charAt(index) == '+')) {
                index++;
            }
            int digits = index;
            while (index < json.length() && Character.isDigit(json.charAt(index))) {
                index++;
            }
            if (index == digits) {
                return fallback;
            }
            return Long.parseLong(json.substring(start, index));
        } catch (Throwable failed) {
            return fallback;
        }
    }

    private static String readText(File file) {
        try {
            InputStream input = new java.io.FileInputStream(file);
            try {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                return out.toString("UTF-8");
            } finally {
                input.close();
            }
        } catch (Throwable failed) {
            return "";
        }
    }

    private void pickIconPack() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra("android.intent.extra.MIME_TYPES", new String[] {
            "application/zip", "application/x-zip-compressed", "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQUEST_PACK);
        } catch (Throwable missingPicker) {
            Toast.makeText(this, "No hay un selector de archivos disponible", Toast.LENGTH_SHORT).show();
        }
    }

    private void importIconPack(Uri uri) {
        if (uri == null) {
            return;
        }
        File directory = KeyboardIconPackRuntime.packDirectory(this);
        if (!directory.isDirectory() && !directory.mkdirs()) {
            Toast.makeText(this, "No se pudo crear la carpeta del paquete", Toast.LENGTH_SHORT).show();
            return;
        }
        File target = KeyboardIconPackRuntime.activePackFile(this);
        if (!copyInto(uri, target)) {
            Toast.makeText(this, "No se pudo leer el paquete", Toast.LENGTH_SHORT).show();
            return;
        }
        String name = displayName(uri, "pack.wmicons.zip");
        writeActivePackName(name);
        KeyboardIconPackRuntime.reload();
        int icons = KeyboardIconPackRuntime.iconCount(this);
        if (icons == 0) {
            target.delete();
            new File(directory, KeyboardIconPackRuntime.ACTIVE_NAME_FILE).delete();
            KeyboardIconPackRuntime.reload();
            updatePackLabel();
            Toast.makeText(this, "El paquete no contiene archivos icons/*.png", Toast.LENGTH_LONG).show();
            return;
        }
        updatePackLabel();
        Toast.makeText(this, "Iconos aplicados: " + icons + " iconos", Toast.LENGTH_SHORT).show();
    }

    private void clearIconPack() {
        KeyboardIconPackRuntime.activePackFile(this).delete();
        new File(KeyboardIconPackRuntime.packDirectory(this),
            KeyboardIconPackRuntime.ACTIVE_NAME_FILE).delete();
        KeyboardIconPackRuntime.reload();
        updatePackLabel();
        Toast.makeText(this, "Paquete de iconos eliminado", Toast.LENGTH_SHORT).show();
    }

    private void writeActivePackName(String name) {
        try {
            OutputStream out = new FileOutputStream(new File(
                KeyboardIconPackRuntime.packDirectory(this),
                KeyboardIconPackRuntime.ACTIVE_NAME_FILE));
            try {
                out.write(name.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean copyInto(Uri uri, File target) {
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            if (input == null) {
                return false;
            }
            try {
                OutputStream output = new FileOutputStream(target);
                try {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                } finally {
                    output.close();
                }
            } finally {
                input.close();
            }
            return true;
        } catch (Throwable failed) {
            return false;
        }
    }

    private static String displayName(Uri uri, String fallback) {
        try {
            String last = uri.getLastPathSegment();
            if (last != null && last.length() > 0) {
                int slash = last.lastIndexOf('/');
                return slash >= 0 ? last.substring(slash + 1) : last;
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private void updatePackLabel() {
        if (packLabel == null) {
            return;
        }
        File active = KeyboardIconPackRuntime.activePackFile(this);
        if (!active.isFile()) {
            packLabel.setText("No hay ningún paquete de iconos importado");
            return;
        }
        KeyboardIconPackRuntime.reload();
        String name = KeyboardIconPackRuntime.activePackName(this);
        int icons = KeyboardIconPackRuntime.iconCount(this);
        packLabel.setText("En uso: " + name + " (" + icons + " iconos)");
    }

    private void updateFontLabel() {
        if (fontLabel == null) {
            return;
        }
        if (fontPath == null) {
            fontLabel.setText("Usando la fuente de Gboard");
            return;
        }
        fontLabel.setText("En uso: " + new File(fontPath).getName());
    }

    private static Typeface loadTypeface(String path) {
        if (path == null || path.length() == 0) {
            return null;
        }
        try {
            File file = new File(path);
            if (!file.isFile()) {
                return null;
            }
            return Typeface.createFromFile(file);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private int colorOrDefault(EditText field, int fallback) {
        Integer parsed = parseColor(field);
        return parsed == null ? fallback : parsed;
    }

    private static Integer parseColor(EditText field) {
        if (field == null) {
            return null;
        }
        String value = field.getText().toString().trim();
        if (!value.startsWith("#")) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value.substring(1), 16);
            if (value.length() == 7) {
                return (int) (0xFF000000L | parsed);
            }
            if (value.length() == 9) {
                return (int) parsed;
            }
            return null;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static String toHex(int color) {
        return String.format("#%08X", color);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
