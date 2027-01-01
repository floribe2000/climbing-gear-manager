package com.floribe2000.climbinggear.client.gearconfig

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.core.Ids
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Something that an admin is creating or changing.
 *
 * @property initial the form before the user changed anything
 * @property showErrors the user has tried to save
 * @property hasFailed the server did not save it, or could not be reached
 */
internal data class ConfigDraft<F>(
    val initial: F,
    val form: F = initial,
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val hasFailed: Boolean = false,
) {
    val isChanged: Boolean get() = form != initial
}

/** What the editors for the global configuration have in common. They save on the server, so they need a connection. */
internal abstract class ConfigEditorViewModel<F>(
    protected val engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    /** The id of a new record. Always the same, so that saving again after a lost answer does not add a second one. */
    protected val newId = Ids.new()

    /** Null while loading. Compose state, because text fields lose the cursor if their text comes back late. */
    var draft by mutableStateOf<ConfigDraft<F>?>(null)
        protected set

    /** Whether there is nothing to edit under this address. */
    var isMissing by mutableStateOf(false)
        protected set

    protected abstract fun isValid(form: F): Boolean

    /** @throws ApiException if the server did not save it */
    protected abstract suspend fun store(draft: ConfigDraft<F>)

    fun change(update: (F) -> F) {
        // What is entered while saving would be lost, because the editor closes afterwards.
        draft = draft?.takeUnless { it.isSaving }?.let { it.copy(form = update(it.form)) } ?: draft
    }

    /** Saves if everything is valid, otherwise shows what is wrong. */
    fun save(onSaved: () -> Unit) {
        val current = draft?.takeUnless { it.isSaving }?.copy(showErrors = true, hasFailed = false) ?: return
        draft = current
        if (!isValid(current.form)) return
        draft = current.copy(isSaving = true)
        viewModelScope.launch {
            try {
                store(current)
                onSaved()
            } catch (_: ApiException) {
                draft = current.copy(hasFailed = true)
                // Another admin may have changed the record. Then the next attempt starts from there.
                engine.requestSync()
            }
        }
    }
}
