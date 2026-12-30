package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.Settings
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class UserSettingsRepository(
    private val dao: UserSettingsDao,
    private val outbox: Outbox,
    private val transactions: LocalTransactions,
) : Settings {
    /** Null until the server has sent them for the first time. */
    val settings: Flow<UserSettings?> = dao.settings().map { it?.toSettings() }

    override val dueSoonWindowDays: Flow<Int> =
        settings
            .map { it?.dueSoonWindowDays ?: UserSettings.DEFAULT_DUE_SOON_WINDOW_DAYS }
            .distinctUntilChanged()

    /** Does nothing before the server has sent the settings, because only the server creates them. */
    suspend fun update(change: (UserSettings) -> UserSettings) =
        transactions.write {
            val entity = dao.find() ?: return@write
            val before = entity.toSettings()
            val after = change(before)
            dao.save(after.toEntity(entity.serverUpdatedAt))
            outbox.update(UserSettings.ENTITY, UserSettings.serializer(), before, after, entity.serverUpdatedAt)
        }
}

class UserSettingsSyncHandler(
    private val dao: UserSettingsDao,
) : SyncHandler<UserSettings>(UserSettings.ENTITY, UserSettings.serializer()) {
    override suspend fun save(record: UserSettings) = dao.save(record.toEntity(serverUpdatedAt = record.updatedAt))

    override suspend fun localIds(owner: OwnerRef): List<String> =
        listOfNotNull(dao.find()?.id?.takeIf { owner == OwnerRef.user(it) })

    override suspend fun remove(id: String) = dao.remove(id)

    override suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = dao.confirm(id, updatedAt)
}
