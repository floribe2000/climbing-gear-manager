package com.floribe2000.climbinggear.core

import kotlinx.serialization.Serializable

/**
 * Body of every error response of the API.
 *
 * @property code stable identifier for programs, for example `not_found`
 * @property message explanation for developers; never shown to users and never contains personal data
 */
@Serializable
data class ApiError(
    val code: String,
    val message: String,
)
