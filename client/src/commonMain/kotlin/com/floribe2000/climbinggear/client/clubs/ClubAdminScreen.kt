package com.floribe2000.climbinggear.client.clubs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.BackInterceptor
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.clubs_add
import com.floribe2000.climbinggear.client.resources.clubs_edit_title
import com.floribe2000.climbinggear.client.resources.clubs_empty
import com.floribe2000.climbinggear.client.resources.clubs_load_failed
import com.floribe2000.climbinggear.client.resources.clubs_member_count
import com.floribe2000.climbinggear.client.resources.clubs_members
import com.floribe2000.climbinggear.client.resources.clubs_members_hint
import com.floribe2000.climbinggear.client.resources.clubs_name
import com.floribe2000.climbinggear.client.resources.clubs_name_invalid
import com.floribe2000.climbinggear.client.resources.clubs_save_failed
import com.floribe2000.climbinggear.client.resources.clubs_title
import com.floribe2000.climbinggear.client.resources.core_retry
import com.floribe2000.climbinggear.contract.account.UserSummary
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** All clubs, or the one that is being edited. */
@Composable
internal fun ClubAdminScreen(onBack: () -> Unit) {
    val viewModel = koinViewModel<ClubAdminViewModel>()
    val state = viewModel.state
    val draft = state.draft
    if (draft == null) {
        ClubListPage(state, onBack, onAdd = viewModel::create, onEdit = viewModel::edit, onRetry = viewModel::load)
    } else {
        ClubEditorPage(
            state,
            draft,
            onChange = viewModel::change,
            onSave = viewModel::save,
            onClose = viewModel::close,
        )
    }
}

@Composable
private fun ClubListPage(
    state: ClubAdminState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (ClubDetails) -> Unit,
    onRetry: () -> Unit,
) {
    val clubs = state.clubs
    Screen(
        title = stringResource(Res.string.clubs_title),
        onBack = onBack,
        floatingActionButton = { if (clubs != null) AddButton(stringResource(Res.string.clubs_add), onAdd) },
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            when {
                clubs == null && state.hasFailed -> item { LoadingFailed(onRetry) }
                clubs == null -> item { Loading() }
                clubs.isEmpty() -> item { Message(stringResource(Res.string.clubs_empty)) }
                else -> items(clubs, key = { it.id }) { club -> ClubRow(club, onClick = { onEdit(club) }) }
            }
        }
    }
}

@Composable
private fun LoadingFailed(onRetry: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.clubs_load_failed))
        OutlinedButton(onClick = onRetry) { Text(stringResource(Res.string.core_retry)) }
    }
}

@Composable
private fun ClubRow(
    club: ClubDetails,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = { Text(stringResource(Res.string.clubs_member_count, club.memberIds.size)) },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(club.name)
    }
    HorizontalDivider()
}

@Composable
private fun ClubEditorPage(
    state: ClubAdminState,
    draft: ClubDraft,
    onChange: ((ClubDraft) -> ClubDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    // The list of clubs is not a page of its own, so without this the system would leave both.
    BackInterceptor(enabled = !draft.isChanged, onBack = onClose)
    EditorScreen(
        title = stringResource(if (draft.isNew) Res.string.clubs_add else Res.string.clubs_edit_title),
        isChanged = draft.isChanged,
        canSave = !state.isSaving,
        problems =
            listOfNotNull(
                stringResource(Res.string.clubs_save_failed).takeIf { state.hasFailed },
                stringResource(Res.string.clubs_name_invalid).takeIf { state.showErrors && !draft.isNameValid },
            ),
        onSave = onSave,
        onClose = onClose,
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "fields") { ClubFields(draft, state.showErrors, onChange) }
            items(state.users, key = { it.id }) { user ->
                MemberRow(user, isMember = user.id in draft.memberIds, onToggle = { onChange { it.toggle(user.id) } })
            }
        }
    }
}

@Composable
private fun ClubFields(
    draft: ClubDraft,
    showErrors: Boolean,
    onChange: ((ClubDraft) -> ClubDraft) -> Unit,
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormTextField(
            label = stringResource(Res.string.clubs_name),
            value = draft.name,
            onValueChange = { text -> onChange { it.copy(name = text) } },
            maxLength = Club.MAX_NAME_LENGTH,
            error = stringResource(Res.string.clubs_name_invalid).takeIf { showErrors && !draft.isNameValid },
        )
        Text(stringResource(Res.string.clubs_members), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.clubs_members_hint), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MemberRow(
    user: UserSummary,
    isMember: Boolean,
    onToggle: () -> Unit,
) {
    ListItem(
        leadingContent = { Checkbox(checked = isMember, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = isMember, role = Role.Checkbox, onValueChange = { onToggle() }),
    ) {
        Text(user.username)
    }
}
