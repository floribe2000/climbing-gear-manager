package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Text that admins write in every language of the app. */
@Serializable
data class LocalizedText(
    val en: String,
    val de: String,
) {
    /** @param language ISO 639 code; English for every language without a translation */
    fun forLanguage(language: String): String = if (language == "de") de else en
}

@Serializable(with = QuestionTypeSerializer::class)
enum class QuestionType {
    YES_NO,
    CHOICE,
    NUMBER,
    TEXT,

    /** From a newer app version. The wizard skips such questions. */
    UNKNOWN,
}

internal object QuestionTypeSerializer :
    FallbackEnumSerializer<QuestionType>("QuestionType", QuestionType.entries, QuestionType.UNKNOWN)

/**
 * A question asked when an item of [category] is inspected. Global, like [Material].
 *
 * @property choices possible answers, only for [QuestionType.CHOICE]
 * @property failAnswer only for [QuestionType.YES_NO]: the answer that makes the inspection fail (true for "yes").
 * Null means that the answer is only recorded. Neither answer is the "good" one by itself.
 * @property failChoices only for [QuestionType.CHOICE]: those of [choices] that make the inspection fail
 */
@Serializable
data class ChecklistQuestion(
    override val id: String,
    val category: Category,
    val text: LocalizedText,
    val helpText: LocalizedText? = null,
    val type: QuestionType,
    val choices: List<String>? = null,
    val failAnswer: Boolean? = null,
    val failChoices: List<String>? = null,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : SyncRecord {
    companion object {
        val ENTITY = SyncEntity("question")
    }
}
