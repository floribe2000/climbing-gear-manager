package com.floribe2000.climbinggear.client.clubs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.contract.account.UserSummary
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.core.Ids
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A club that is being created or changed.
 *
 * @property original as it was when the editor was opened, or an empty club if it is new
 * @property isInvalid the user has tried to save an invalid name
 * @property hasFailed the last attempt to save did not work
 */
data class ClubDraft(
    val original: ClubDetails,
    val isNew: Boolean,
    val name: String = original.name,
    val memberIds: Set<String> = original.memberIds,
    val isInvalid: Boolean = false,
    val hasFailed: Boolean = false,
) {
    val isNameValid: Boolean get() = Club.isValidName(name.trim())
    val isChanged: Boolean get() = name != original.name || memberIds != original.memberIds

    /** Adds the user to the club, or removes the user from it. */
    fun toggle(userId: String): ClubDraft =
        copy(memberIds = if (userId in memberIds) memberIds - userId else memberIds + userId)

    /** What the user has changed, on top of what other admins have changed since the editor was opened. */
    fun applyTo(current: ClubDetails) =
        ClubChange(
            name = if (name == original.name) current.name else name.trim(),
            memberIds = current.memberIds - (original.memberIds - memberIds) + (memberIds - original.memberIds),
        )
}

/**
 * @property clubs null until they are loaded
 * @property hasLoadingFailed the clubs could not be loaded
 * @property draft null while the list of clubs is shown
 */
data class ClubAdminState(
    val clubs: List<ClubDetails>? = null,
    val users: List<UserSummary> = emptyList(),
    val hasLoadingFailed: Boolean = false,
    val draft: ClubDraft? = null,
    val isSaving: Boolean = false,
)

/** @param requestSync called after a change, because the admin may have joined or left the club */
class ClubAdminViewModel(
    private val client: ClubAdminClient,
    private val requestSync: () -> Unit,
    scope: CoroutineScope,
) : ViewModel(scope) {
    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    var state by mutableStateOf(ClubAdminState())
        private set

    init {
        load()
    }

    fun load() {
        state = state.copy(hasLoadingFailed = false)
        viewModelScope.launch {
            state =
                try {
                    val (clubs, users) = client.clubs() to client.users()
                    state.copy(clubs = clubs, users = users)
                } catch (_: ApiException) {
                    state.copy(hasLoadingFailed = true)
                }
        }
    }

    fun create() = open(ClubDraft(ClubDetails(Ids.new(), name = "", memberIds = emptySet()), isNew = true))

    fun edit(club: ClubDetails) = open(ClubDraft(club, isNew = false))

    private fun open(draft: ClubDraft?) {
        state = state.copy(draft = draft)
    }

    fun change(update: (ClubDraft) -> ClubDraft) = open(state.draft?.let(update))

    fun close() {
        open(null)
        // Shows changes of other admins, and a club whose saving seemed to fail although it reached the server.
        load()
    }

    /** Saves the club if the name is valid, and then returns to the list. */
    fun save() {
        val draft = state.draft ?: return
        when {
            state.isSaving -> Unit
            !draft.isNameValid -> open(draft.copy(isInvalid = true))
            !draft.isChanged -> close()
            else -> store(draft.copy(hasFailed = false))
        }
    }

    private fun store(draft: ClubDraft) {
        state = state.copy(draft = draft, isSaving = true)
        viewModelScope.launch {
            val saved =
                try {
                    val current = client.clubs().find { it.id == draft.original.id } ?: draft.original
                    client.save(current.id, draft.applyTo(current))
                } catch (_: ApiException) {
                    null
                }
            state = state.copy(isSaving = false)
            if (saved != null) {
                val others = state.clubs.orEmpty().filter { it.id != saved.id }
                state = state.copy(clubs = (others + saved).sortedBy { it.name.lowercase() })
                requestSync()
            }
            // The user may have closed the editor in the meantime, or even opened another club.
            val open = state.draft?.takeIf { it.original.id == draft.original.id } ?: return@launch
            when {
                saved == null -> open(open.copy(hasFailed = true))

                open == draft -> close()

                // What was entered while saving is not saved yet.
                else -> open(open.copy(original = saved, isNew = false))
            }
        }
    }
}
