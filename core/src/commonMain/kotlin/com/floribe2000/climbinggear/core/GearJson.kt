package com.floribe2000.climbinggear.core

import kotlinx.serialization.json.Json

/**
 * The JSON format of the API and of stored payloads.
 *
 * Unknown keys are ignored, so an older app keeps working after new fields are added. Nulls and default values are
 * written out, because in an update a missing key means "unchanged" while `null` means "cleared".
 */
val GearJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }
