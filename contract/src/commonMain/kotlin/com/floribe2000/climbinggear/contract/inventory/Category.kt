package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import kotlinx.serialization.Serializable

@Serializable(with = CategorySerializer::class)
enum class Category {
    ROPE,
    SLING,
    HARNESS,
    HELMET,
    CARABINER,
    QUICKDRAW,
    BELAY_DEVICE,

    /** Cams, nuts and other gear placed in the rock. */
    PROTECTION,
    ICE_SCREW,
    CRAMPONS,
    ICE_TOOL,
    VIA_FERRATA_SET,
    OTHER,

    /** From a newer app version. Can be displayed, but not chosen. */
    UNKNOWN,
    ;

    companion object {
        /** What the user can choose from. */
        val selectable: List<Category> = entries - UNKNOWN
    }
}

internal object CategorySerializer :
    FallbackEnumSerializer<Category>("Category", Category.entries, Category.UNKNOWN)
