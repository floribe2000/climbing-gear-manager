package com.floribe2000.climbinggear.client.account.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_login
import com.floribe2000.climbinggear.client.resources.account_login_intro
import com.floribe2000.climbinggear.client.resources.account_problem_expired
import com.floribe2000.climbinggear.client.resources.account_problem_failed
import com.floribe2000.climbinggear.client.resources.account_problem_unreachable
import com.floribe2000.climbinggear.client.resources.app_name
import org.jetbrains.compose.resources.stringResource

/** Shown while nobody is signed in. The login itself happens on Keycloak's page. */
@Composable
fun LoginScreen(
    problem: LoginProblem?,
    onLogin: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.headlineLarge)
        Text(
            stringResource(Res.string.account_login_intro),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 400.dp),
        )
        problem?.let {
            Text(problemText(it), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Button(onClick = onLogin) { Text(stringResource(Res.string.account_login)) }
    }
}

@Composable
private fun problemText(problem: LoginProblem): String =
    stringResource(
        when (problem) {
            LoginProblem.UNREACHABLE -> Res.string.account_problem_unreachable
            LoginProblem.FAILED -> Res.string.account_problem_failed
            LoginProblem.SESSION_EXPIRED -> Res.string.account_problem_expired
        },
    )
