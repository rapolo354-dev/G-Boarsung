package dev.jason.gboardpatches.extension.keyboard;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

import java.util.Collections;

import dev.custom.gboardpatches.ui.KeyboardThemeStudioActivity;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

/** Entry that opens the Theme Builder. Shown only when its patch was applied. */
final class GboardThemeStudioEntryFeature implements GboardPatchesSettingsContract.Feature {
    private static final String TITLE = "Editor de temas";
    private static final String SUMMARY = "Colores, redondeo, bordes, fuente e iconos de las teclas";

    @Override
    public String getEntryTitle() {
        return TITLE;
    }

    @Override
    public String getEntrySummary() {
        return SUMMARY;
    }

    @Override
    public boolean isAvailable(Context context) {
        try {
            context.getPackageManager().getActivityInfo(
                    new ComponentName(context, KeyboardThemeStudioActivity.class), 0);
            return true;
        } catch (PackageManager.NameNotFoundException notPatched) {
            return false;
        }
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        GboardPatchesSettingsContract.Row open = new GboardPatchesSettingsContract.ActionRow(
                "Abrir editor de temas", SUMMARY, true, () -> {
                    try {
                        Context context = host.getContext();
                        context.startActivity(new Intent(context, KeyboardThemeStudioActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable failure) {
                        Log.w("GboardPatches", "Failed to open Theme Builder", failure);
                    }
                });
        return new GboardPatchesSettingsContract.Screen(
                TITLE, "", TITLE, SUMMARY,
                Collections.emptyList(),
                Collections.singletonList(new GboardPatchesSettingsContract.Section(
                        TITLE, null, GboardPatchesSettingsContract.SectionStyle.DEFAULT,
                        Collections.singletonList(open))),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }
}
