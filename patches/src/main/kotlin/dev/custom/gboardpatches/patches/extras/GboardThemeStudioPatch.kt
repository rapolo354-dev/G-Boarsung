package dev.custom.gboardpatches.patches.extras

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD
import org.w3c.dom.Element

// Theme Builder ported from GLYPHCHEMY (GPL-3.0).
private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val ACTIVITY = "dev.custom.gboardpatches.ui.KeyboardThemeStudioActivity"
private const val SOFT_KEY_VIEW = "Lcom/google/android/libraries/inputmethod/widgets/SoftKeyView;"
private const val SOFT_KEY_DEF = "Lcom/google/android/libraries/inputmethod/metadata/SoftKeyDef;"

private val gboardThemeStudioActivityPatch = resourcePatch(
    description = "Registers the Theme Builder activity.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    execute {
        document("AndroidManifest.xml").use { manifest ->
            val application = manifest.getElementsByTagName("application").item(0) as Element
            val activity = manifest.createElement("activity")
            activity.setAttributeNS(ANDROID_NS, "android:name", ACTIVITY)
            activity.setAttributeNS(ANDROID_NS, "android:exported", "false")
            activity.setAttributeNS(
                ANDROID_NS,
                "android:theme",
                "@android:style/Theme.Material.Light.NoActionBar",
            )
            application.appendChild(activity)
        }
    }
}

@Suppress("unused")
val gboardThemeStudioPatch = bytecodePatch(
    name = "Gboard Theme Builder",
    description = "Customize key colors, corners, borders, fonts and icon packs.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    dependsOn(
        gboardPatchesSettingsPatch,
        gboardPatchesExtensionCarrierPatch,
        gboardThemeStudioActivityPatch,
    )

    execute {
        val bindKey = findMutableMethodOrThrow(
            classType = SOFT_KEY_VIEW,
            name = "A",
            returnType = "V",
            parameterTypes = listOf(SOFT_KEY_DEF),
        )
        // Each call is inserted at the start, so the theme runs before the icon pack.
        listOf(
            "Ldev/custom/gboardpatches/ui/KeyboardIconPackRuntime;" to "applyIcon",
            "Ldev/custom/gboardpatches/ui/KeyboardThemeRuntime;" to "applyKey",
        ).forEach { (owner, hook) ->
            bindKey.injectStaticCall(
                hookOwner = owner,
                hookName = hook,
                hookParameterTypes = listOf("Landroid/view/View;", "Ljava/lang/Object;"),
                paramCount = 2,
                includeReceiver = true,
            )
        }
    }
}
