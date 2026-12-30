package com.floribe2000.climbinggear.client.clubs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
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
 * @property original as the server has it, or an empty club if it is new
 */
data class ClubDraft(
    val original: ClubDetails,
    val isNew: Boolean,
    val name: String = original.name,
    val memberIds: Set<String> = original.memberIds,
) {
    val isNameValid: Boolean get() = Club.isValidName(name.trim())
    val isChanged: Boolean get() = name != original.name || memberIds != original.memberIds

    /** Adds the user to the club, or removes the user from it. */
    fun toggle(userId: String): ClubDraft =
        copy(memberIds = if (userId in memberIds) memberIds - userId else memberIds + userId)
}

/**
 * @property clubs null until they are loaded
 * @property hasFailed the last request did not work
 * @property draft null while the list of clubs is shown
 * @property showErrors whether the user has tried to save
 */
data class ClubAdminState(
    val clubs: List<ClubDetails>? = null,
    val users: List<UserSummary> = emptyList(),
    val hasFailed: Boolean = false,
    val draft: ClubDraft? = null,
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
)

class ClubAdminViewModel(
    private val client: ClubAdminClient,
    private val engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    var state by mutableStateOf(ClubAdminState())
        private set

    init {
        load()
    }

    fun load() {
        state = state.copy(hasFailed = false)
        viewModelScope.launch {
            state =
                try {
                    val (clubs, users) = client.clubs() to client.users()
                    state.copy(clubs = clubs, users = users)
                } catch (_: ApiException) {
                    state.copy(hasFailed = true)
                }
        }
    }

    fun create() = edit(ClubDraft(ClubDetails(Ids.new(), name = "", memberIds = emptySet()), isNew = true))

    fun edit(club: ClubDetails) = edit(ClubDraft(club, isNew = false))

    private fun edit(draft: ClubDraft?) {
        state = state.copy(draft = draft, hasFailed = false, showErrors = false)
    }

    fun change(update: (ClubDraft) -> ClubDraft) {
        state = state.copy(draft = state.draft?.let(update))
    }

    fun close() = edit(null)

    fun save() {
        val draft = state.draft ?: return
        if (state.isSaving) return
        if (!draft.isNameValid) {
            state = state.copy(showErrors = true)
            return
        }
        state = state.copy(isSaving = true, hasFailed = false)
        viewModelScope.launch {
            state =
                try {
                    val saved = client.save(draft.original.id, ClubChange(draft.name.trim(), draft.memberIds))
                    // The admin may have joined or left the club.
                    engine.requestSync()
                    val others = state.clubs.orEmpty().filter { it.id != saved.id }
                    state.copy(
                        clubs = (others + saved).sortedBy { it.name.lowercase() },
                        // The user may have closed this one and opened another one in the meantime.
                        draft = state.draft?.takeIf { it.original.id != saved.id },
                        isSaving = false,
                    )
                } catch (_: ApiException) {
                    state.copy(isSaving = false, hasFailed = true)
                }
        }
    }
}
