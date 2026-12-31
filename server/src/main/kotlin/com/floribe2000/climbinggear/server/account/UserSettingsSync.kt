package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import java.time.ZoneId

/** Clients can only change the settings. [Accounts] creates them. */
class UserSettingsSync :
    OwnedSyncHandler<UserSettings>(UserSettings.ENTITY, UserSettings.serializer(), UserSettingsTable) {
    override val allowedOps = setOf(MutationOp.UPDATE)

    override fun isValid(
        write: SyncWrite,
        record: UserSettings,
        previous: UserSettings?,
    ): Boolean =
        record.dueSoonWindowDays in UserSettings.DUE_SOON_WINDOW_DAYS &&
            record.locale in UserSettings.LOCALES &&
            record.timezone in ZoneId.getAvailableZoneIds()
}
