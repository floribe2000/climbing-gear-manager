package com.floribe2000.climbinggear.client.clubs

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.client.clubs.api.ClubInventory
import kotlinx.coroutines.flow.Flow

/** The local copy of a `Club`. */
@Entity(tableName = "club")
data class ClubEntity(
    @PrimaryKey val id: String,
    val name: String,
)

/** The local copy of a `ClubMembership` of the signed-in user. */
@Entity(tableName = "club_membership")
data class ClubMembershipEntity(
    @PrimaryKey val id: String,
    val clubId: String,
)

@Dao
interface ClubDao {
    /**
     * The clubs of the user. One that has just been joined is left out until its first pull has finished, because
     * incomplete gear could look as if nothing had to be checked.
     */
    @Query(
        "SELECT id, name FROM club WHERE id IN (SELECT clubId FROM club_membership) " +
            "AND id IN (SELECT clubId FROM club_sync_state WHERE isComplete) ORDER BY name COLLATE NOCASE, id",
    )
    fun clubs(): Flow<List<ClubInventory>>

    @Query("SELECT DISTINCT clubId FROM club_membership")
    suspend fun joinedClubIds(): List<String>

    @Query("SELECT id FROM club WHERE id = :id")
    suspend fun clubIds(id: String): List<String>

    @Query("SELECT id FROM club_membership")
    suspend fun membershipIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(club: ClubEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(membership: ClubMembershipEntity)

    @Query("DELETE FROM club WHERE id = :id")
    suspend fun removeClub(id: String)

    @Query("DELETE FROM club_membership WHERE id = :id")
    suspend fun removeMembership(id: String)
}
