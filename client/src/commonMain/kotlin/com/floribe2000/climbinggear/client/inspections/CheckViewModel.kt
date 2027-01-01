package com.floribe2000.climbinggear.client.inspections

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionQueries
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.modelKey
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * @property hasNoQuestions this device has not loaded the questions yet, so nothing can be asked
 * @property session null if the item is checked on its own
 * @property similar an identical item of the session with answers that can be taken over, as long as there are none yet
 * @property showErrors whether the user has tried to save
 */
internal data class CheckState(
    val check: Check,
    val hasNoQuestions: Boolean,
    val session: SessionProgress?,
    val similar: SessionItem?,
    val today: LocalDate,
    val showErrors: Boolean,
    val isChanged: Boolean,
    val canSave: Boolean,
)

/** Checks one item with the questions of its category, on its own or as a part of a session. */
internal class CheckViewModel(
    private val route: CheckRoute,
    private val inspections: InspectionRepository,
    sessions: SessionRepository,
    questions: QuestionQueries,
    statuses: ItemStatuses,
    private val engine: SyncEngine,
    private val today: Today,
    private val savedState: SavedStateHandle,
    scope: CoroutineScope,
) : ViewModel(scope) {
    private data class Subject(
        val item: GearItem,
        val questions: List<ChecklistQuestion>,
        val remembered: Map<String, AnswerForm>,
        val hasNoQuestions: Boolean,
        val session: SessionProgress?,
    )

    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    private var form by mutableStateOf(
        savedState.get<String>(DRAFT)?.let { GearJson.decodeFromString<CheckForm>(it) } ?: CheckForm(),
    )
    private var subject by mutableStateOf<Subject?>(null)
    private var canEdit by mutableStateOf(false)
    private var showErrors by mutableStateOf(false)
    private var isSaving by mutableStateOf(false)

    /** Whether the item does not exist. */
    var isMissing by mutableStateOf(false)
        private set

    /** Null while the item is loading, or if it [isMissing]. */
    val state: CheckState?
        get() =
            subject?.let { (item, questions, remembered, hasNoQuestions, session) ->
                CheckState(
                    check = Check(item, questions, form, remembered),
                    hasNoQuestions = hasNoQuestions,
                    session = session,
                    similar = session?.similarTo(item)?.takeIf { form.answers.isEmpty() },
                    today = today.value,
                    showErrors = showErrors,
                    isChanged = form != CheckForm() && !isSaving,
                    canSave = canEdit && !isSaving && !hasNoQuestions && item.condition.canBeChecked,
                )
            }

    init {
        viewModelScope.launch {
            combine(
                statuses.allItemsWithStatus(),
                questions.questions(),
                sessionsWithProgress(sessions, inspections, statuses),
                inspections.inspectionsOf(route.itemId),
            ) { items, allQuestions, allSessions, earlier ->
                items.find { it.item.id == route.itemId }?.item?.let { item ->
                    val asked = allQuestions.filter { it.category == item.category && it.isAsked }
                    Subject(
                        item,
                        asked,
                        rememberedAnswers(asked, earlier),
                        hasNoQuestions = allQuestions.isEmpty(),
                        allSessions.find { it.session.id == route.sessionId },
                    )
                }
            }.combine(engine.state) { found, sync -> found to (found == null && !sync.isFirstSync) }
                .collect { (found, missing) ->
                    subject = found
                    isMissing = missing
                }
        }
        viewModelScope.launch { engine.canEdit.collect { canEdit = it } }
    }

    fun change(update: (Check) -> CheckForm) {
        form = state?.let { update(it.check) } ?: return
        savedState[DRAFT] = GearJson.encodeToString(form)
    }

    /**
     * Saves the check if everything is valid, otherwise shows what is wrong.
     *
     * @param onSaved gets the id of the item of the session that comes next, or null if there is none
     */
    fun save(onSaved: (nextItemId: String?) -> Unit) {
        val current = state ?: return
        if (!current.canSave) return
        val result = current.check.result(today.value)
        if (result == null) {
            showErrors = true
            return
        }
        val next = current.session?.nextOpen(route.itemId)
        isSaving = true
        viewModelScope.launch {
            inspections.record(route.itemId, route.sessionId, result)
            onSaved(next)
        }
    }

    private companion object {
        const val DRAFT = "draft"
    }
}

/** What a newer app has added cannot be shown. */
private val ChecklistQuestion.isAsked get() = !archived && type != QuestionType.UNKNOWN

/**
 * The item of the same model that was checked last.
 *
 * Without a model or a name, nobody knows whether two items are the same.
 */
private fun SessionProgress.similarTo(item: GearItem): SessionItem? =
    items
        .takeIf { item.model != null || item.name != null }
        .orEmpty()
        .filter { it.row.item.id != item.id && it.row.item.modelKey == item.modelKey }
        .filter { it.inspection?.answers?.any { answer -> answer.hasValue } == true }
        .maxWithOrNull(compareBy(InspectionRules.chronological) { it.inspection!! })
