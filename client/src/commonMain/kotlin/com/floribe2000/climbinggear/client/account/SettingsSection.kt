package com.floribe2000.climbinggear.client.account

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_due_soon
import com.floribe2000.climbinggear.client.resources.account_due_soon_days
import com.floribe2000.climbinggear.client.resources.account_due_soon_hint
import com.floribe2000.climbinggear.client.resources.account_settings_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val windowChoices = listOf(7, 14, 30, 60, 90)

/** What the user can choose for all devices. Part of the account page, and saved immediately. */
@Composable
internal fun SettingsSection() {
    val viewModel = koinViewModel<SettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    Text(stringResource(Res.string.account_settings_title), style = MaterialTheme.typography.titleMedium)
    ChoiceField(
        label = stringResource(Res.string.account_due_soon),
        value = state.dueSoonWindowDays,
        // Another version of the app may offer other numbers.
        options = (windowChoices + listOfNotNull(state.dueSoonWindowDays)).distinct().sorted(),
        optionLabel = { stringResource(Res.string.account_due_soon_days, it) },
        onValueChange = viewModel::changeDueSoonWindow,
        enabled = state.canEdit && state.dueSoonWindowDays != null,
        hint = stringResource(Res.string.account_due_soon_hint),
    )
}
