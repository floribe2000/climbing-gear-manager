package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.GearItemRules

/** What the admin has entered for a material, valid or not. All numbers are days. */
internal data class MaterialForm(
    val name: String = "",
    val description: String = "",
    val checkInterval: String = Material.DEFAULT_CHECK_INTERVAL_DAYS.toString(),
    val wornCheckInterval: String = "",
    val lifetime: String = "",
    val lifetimeFromFirstUse: String = "",
    val archived: Boolean = false,
) {
    /** What prevents saving. The input fields already limit the length of the texts. */
    val errors: Set<MaterialFormError>
        get() =
            buildSet {
                if (name.isBlank()) add(MaterialFormError.NAME_MISSING)
                if (days(checkInterval) == null) add(MaterialFormError.CHECK_INTERVAL)
                if (!isEmptyOrDays(wornCheckInterval)) add(MaterialFormError.WORN_CHECK_INTERVAL)
                if (!isEmptyOrDays(lifetime)) add(MaterialFormError.LIFETIME)
                if (!isEmptyOrDays(lifetimeFromFirstUse)) add(MaterialFormError.LIFETIME_FROM_FIRST_USE)
            }

    private fun isEmptyOrDays(text: String) = text.isBlank() || days(text) != null

    /**
     * Puts the entered values into [material]. Only possible without [errors].
     *
     * Fields that are the same as in [initial] keep the value of [material], because another admin may have changed it
     * while the editor was open.
     */
    fun applyTo(
        material: Material,
        initial: MaterialForm,
    ): Material {
        fun <T> edited(
            field: (MaterialForm) -> String,
            current: T,
            parse: (String) -> T,
        ): T = if (field(this) == field(initial)) current else parse(field(this))
        return material.copy(
            name = edited(MaterialForm::name, material.name) { it.trim() },
            description = edited(MaterialForm::description, material.description) { it.trim().ifEmpty { null } },
            checkIntervalDays =
                edited(MaterialForm::checkInterval, material.checkIntervalDays) { requireNotNull(days(it)) },
            wornCheckIntervalDays = edited(MaterialForm::wornCheckInterval, material.wornCheckIntervalDays, ::days),
            maxLifetimeFromManufactureDays =
                edited(MaterialForm::lifetime, material.maxLifetimeFromManufactureDays, ::days),
            maxLifetimeFromFirstUseDays =
                edited(MaterialForm::lifetimeFromFirstUse, material.maxLifetimeFromFirstUseDays, ::days),
            archived = if (archived == initial.archived) material.archived else archived,
        )
    }

    companion object {
        /** Null if the text is not a number of days that the server accepts. */
        fun days(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..GearItemRules.MAX_DAYS }
    }
}

internal enum class MaterialFormError {
    NAME_MISSING,
    CHECK_INTERVAL,
    WORN_CHECK_INTERVAL,
    LIFETIME,
    LIFETIME_FROM_FIRST_USE,
}

internal fun Material.toForm() =
    MaterialForm(
        name = name,
        description = description.orEmpty(),
        checkInterval = checkIntervalDays.toString(),
        wornCheckInterval = wornCheckIntervalDays?.toString().orEmpty(),
        lifetime = maxLifetimeFromManufactureDays?.toString().orEmpty(),
        lifetimeFromFirstUse = maxLifetimeFromFirstUseDays?.toString().orEmpty(),
        archived = archived,
    )
