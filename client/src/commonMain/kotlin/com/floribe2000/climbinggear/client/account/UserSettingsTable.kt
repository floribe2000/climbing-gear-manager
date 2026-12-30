package com.floribe2000.climbinggear.client.account

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * The local copy of the `UserSettings` of the signed-in user. There is only one row, and none before the first
 * synchronisation.
 *
 * @property serverUpdatedAt when the server last changed the settings
 */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: String,
    val dueSoonWindowDays: Int,
    val timezone: String,
    val locale: String,
    val createdAt: Instant,
    val serverUpdatedAt: Instant,
)

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings")
    fun settings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings")
    suspend fun find(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(settings: UserSettingsEntity)

    @Query("UPDATE user_settings SET serverUpdatedAt = :updatedAt WHERE id = :id")
    suspend fun confirm(
        id: String,
        updatedAt: Instant,
    )

    @Query("DELETE FROM user_settings WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun UserSettings.toEntity(serverUpdatedAt: Instant) =
    UserSettingsEntity(id, dueSoonWindowDays, timezone, locale, createdAt, serverUpdatedAt)

internal fun UserSettingsEntity.toSettings() =
    UserSettings(
        id = id,
        owner = OwnerRef.user(id),
        dueSoonWindowDays = dueSoonWindowDays,
        timezone = timezone,
        locale = locale,
        createdAt = createdAt,
        updatedAt = serverUpdatedAt,
    )
