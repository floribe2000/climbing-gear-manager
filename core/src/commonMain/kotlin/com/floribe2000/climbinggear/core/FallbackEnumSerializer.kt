package com.floribe2000.climbinggear.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Decodes values this app version does not know to [fallback] instead of failing.
 *
 * The original value is not lost: updates carry only changed fields (see `RecordPatch`), so the server keeps it unless
 * the user picks another one. The server never accepts [fallback] itself as a new value.
 */
abstract class FallbackEnumSerializer<E : Enum<E>>(
    serialName: String,
    entries: List<E>,
    private val fallback: E,
) : KSerializer<E> {
    private val byName = entries.associateBy { it.name }

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.floribe2000.climbinggear.$serialName", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: E,
    ) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): E = byName[decoder.decodeString()] ?: fallback
}
