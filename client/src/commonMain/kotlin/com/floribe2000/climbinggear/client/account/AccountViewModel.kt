package com.floribe2000.climbinggear.client.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.contract.account.UserInfo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AccountViewModel(
    private val session: AuthSession,
    val user: UserInfo,
    private val engine: SyncEngine,
    private val syncDao: SyncDao,
    policy: SyncPolicy,
) : ViewModel() {
    val sync: StateFlow<SyncState> = engine.state

    val rejectedChanges: StateFlow<List<DeadLetterEntity>> =
        syncDao.deadLetters().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Whether changes that were not sent survive signing out. */
    val keepsPendingChanges: Boolean = !policy.onlineOnly

    fun syncNow() = engine.requestSync()

    fun dismissRejectedChanges() {
        viewModelScope.launch { syncDao.clearDeadLetters() }
    }

    fun logout() {
        viewModelScope.launch { session.logout() }
    }
}
