package com.floribe2000.climbinggear.contract.inventory

/** The facts worth recording per category, for example the length of a rope. */
object AttributeSchema {
    private val specs: Map<Category, List<AttributeSpec>> =
        mapOf(
            Category.ROPE to
                listOf(
                    AttributeSpec("rope.lengthM", AttributeType.Decimal(min = 1.0, max = 500.0)),
                    AttributeSpec("rope.diameterMm", AttributeType.Decimal(min = 4.0, max = 20.0)),
                ),
            Category.SLING to
                listOf(AttributeSpec("sling.lengthCm", AttributeType.Decimal(min = 1.0, max = 2000.0))),
            Category.CARABINER to
                listOf(
                    AttributeSpec(
                        "carabiner.gateType",
                        AttributeType.Choice(
                            listOf("SOLID", "WIRE", "SCREW", "TWIST_LOCK", "TRIPLE_LOCK", "BALL_LOCK"),
                        ),
                    ),
                ),
        )

    fun forCategory(category: Category): List<AttributeSpec> = specs[category].orEmpty()

    /**
     * Keys of attributes whose value does not fit their type. Keys the schema does not know are fine: they come from
     * a newer app version or were entered before the category was changed.
     */
    fun invalidKeys(
        category: Category,
        attributes: Map<String, String>,
    ): Set<String> =
        forCategory(category)
            .filter { spec -> attributes[spec.key]?.let { !spec.type.accepts(it) } ?: false }
            .mapTo(mutableSetOf()) { it.key }
}

/** @property key stable identifier, also used to look up the translated label */
data class AttributeSpec(
    val key: String,
    val type: AttributeType,
)

/** Values are stored as text. Numbers always use a decimal point, regardless of the user's language. */
sealed interface AttributeType {
    fun accepts(value: String): Boolean

    data class Decimal(
        val min: Double,
        val max: Double,
    ) : AttributeType {
        override fun accepts(value: String): Boolean = decimalFormat.matches(value) && value.toDouble() in min..max

        private companion object {
            // Stricter than toDouble(), which also takes "1e3", "NaN" and surrounding blanks, differently per platform.
            // Not \d, because on Android that includes the digits of all scripts.
            val decimalFormat = Regex("""[0-9]{1,9}(\.[0-9]{1,9})?""")
        }
    }

    data class Choice(
        val values: List<String>,
    ) : AttributeType {
        override fun accepts(value: String): Boolean = value in values
    }
}
