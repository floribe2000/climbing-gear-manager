package com.floribe2000.climbinggear.client.clubs.api

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.clubs_left
import com.floribe2000.climbinggear.client.resources.clubs_owner
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Names the club that something belongs to. Shows nothing for the user's own gear. */
@Composable
fun OwnerNote(owner: OwnerRef) {
    val clubs by koinInject<Inventories>().clubs.collectAsStateWithLifecycle()
    if (owner.clubId == null) return
    val club = clubs.find { it.id == owner.clubId }
    Text(
        if (club == null) stringResource(Res.string.clubs_left) else stringResource(Res.string.clubs_owner, club.name),
        style = MaterialTheme.typography.labelLarge,
    )
}
