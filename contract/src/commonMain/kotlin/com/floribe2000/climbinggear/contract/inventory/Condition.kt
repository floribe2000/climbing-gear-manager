package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import kotlinx.serialization.Serializable

@Serializable(with = ConditionSerializer::class)
enum class Condition {
    NEW,
    GOOD,

    /** Still usable, but checked more often. */
    WORN,

    /** Not to be used until it has been repaired and inspected. */
    DAMAGED,

    /** Taken out of service for good. */
    RETIRED,

    /** From a newer app version. Can be displayed, but not chosen. */
    UNKNOWN,
    ;

    companion object {
        /** What the user can choose from. */
        val selectable: List<Condition> = entries - UNKNOWN
    }
}

internal object ConditionSerializer :
    FallbackEnumSerializer<Condition>("Condition", Condition.entries, Condition.UNKNOWN)
