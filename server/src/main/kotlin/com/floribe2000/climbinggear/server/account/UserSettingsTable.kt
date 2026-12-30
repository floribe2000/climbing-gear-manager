package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder

/** Has a row for every user, whose id is also the id of the row. */
internal object UserSettingsTable : OwnedSyncTable<UserSettings>("user_settings") {
    private val dueSoonWindowDays = integer("due_soon_window_days")
    private val timezone = text("timezone")
    private val locale = text("locale")

    override fun toRecord(row: ResultRow) =
        UserSettings(
            id = row[id].toString(),
            owner = ownerOf(row),
            dueSoonWindowDays = row[dueSoonWindowDays],
            timezone = row[timezone],
            locale = row[locale],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: UserSettings,
    ) {
        row[dueSoonWindowDays] = record.dueSoonWindowDays
        row[timezone] = record.timezone
        row[locale] = record.locale
    }
}
