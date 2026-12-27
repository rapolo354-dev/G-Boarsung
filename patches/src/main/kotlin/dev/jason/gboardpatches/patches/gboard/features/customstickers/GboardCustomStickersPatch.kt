package dev.jason.gboardpatches.patches.gboard.features.customstickers

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

// Ported from havaem/Gboard-patches (GPL-3.0).
@Suppress("unused")
val gboardCustomStickersPatch = resourcePatch(
    name = "Custom Stickers",
    description = "Create your own sticker packs and use them in Gboard's Stickers tab.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    dependsOn(
        gboardPatchesSettingsPatch,
        gboardCustomStickersFeatureMarkerPatch,
        gboardCustomStickersPackListPatch,
    )
}
