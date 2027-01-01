package com.floribe2000.climbinggear.client.clubs

import com.floribe2000.climbinggear.client.clubs.api.ClubInventory
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/** Every session starts with the user's own gear. */
class LocalInventories(
    private val dao: ClubDao,
    user: UserInfo,
    scope: CoroutineScope,
) : Inventories {
    private val own = OwnerRef.user(user.id)
    private val choice = MutableStateFlow<String?>(null)

    override val clubs: StateFlow<List<ClubInventory>> =
        dao.clubs().stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val chosen: StateFlow<OwnerRef> =
        combine(choice, clubs) { choice, clubs ->
            clubs.find { it.id == choice }?.let { OwnerRef.club(it.id) } ?: own
        }.stateIn(scope, SharingStarted.Eagerly, own)

    override suspend fun loadClubs(): List<ClubInventory> = dao.clubs().first()

    override fun choose(clubId: String?) {
        choice.value = clubId
    }
}
