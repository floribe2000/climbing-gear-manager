package com.floribe2000.climbinggear.client.gearconfig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.firstOf
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionQueries
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** How many questions are asked for every category. */
internal class QuestionCategoriesViewModel(
    questions: QuestionQueries,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    /** Null while loading. */
    val counts: StateFlow<Map<Category, Int>?> =
        combine(questions.questions(), engine.state) { all, sync ->
            all
                .filterNot { it.archived }
                .groupingBy { it.category }
                .eachCount()
                .takeUnless { all.isEmpty() && sync.isFirstSync }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/** All questions for one [category], for the admins who maintain them. */
internal class QuestionListViewModel(
    category: Category,
    repository: GearConfigRepository,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ConfigListViewModel<ChecklistQuestion>(
        records = repository.questions().map { all -> all.filter { it.category == category } },
        engine = engine,
        scope = scope,
        save = repository::saveQuestions,
        withSortOrder = { question, sortOrder -> question.copy(sortOrder = sortOrder) },
    )

internal class QuestionEditorViewModel(
    private val route: QuestionEditorRoute,
    private val repository: GearConfigRepository,
    engine: SyncEngine,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ConfigEditorViewModel<QuestionForm>(engine, scope) {
    init {
        if (route.id == null) {
            draft = ConfigDraft(QuestionForm())
        } else {
            viewModelScope.launch {
                val stored = repository.questions().map { all -> all.find { it.id == route.id } }
                draft = ConfigDraft(engine.firstOf(stored) { isMissing = it }.toForm())
            }
        }
    }

    override fun isValid(form: QuestionForm): Boolean = form.errors.isEmpty()

    override suspend fun store(draft: ConfigDraft<QuestionForm>) {
        val id = route.id ?: newId
        val all = repository.questions().first()
        val question =
            all.find { it.id == id } ?: ChecklistQuestion(
                id = id,
                category = route.checkedCategory,
                text = draft.form.text.toText(),
                type = draft.form.type,
                sortOrder = all.filter { it.category == route.checkedCategory }.nextSortOrder(),
                updatedAt = clock.now(),
            )
        // A new one takes everything from the form, also what the user left as it was.
        val initial = if (route.id == null) QuestionForm(type = QuestionType.UNKNOWN) else draft.initial
        repository.saveQuestions(listOf(draft.form.applyTo(question, initial)))
        engine.requestSync()
    }
}
