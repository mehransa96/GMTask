package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Links and state of Google sync on this device (see [GoogleLink]). */
@Dao
interface GoogleSyncDao {
    @Query("SELECT stateValue FROM google_sync_state WHERE stateKey = :key")
    fun observe(key: String): kotlinx.coroutines.flow.Flow<String?>

    @Query("SELECT EXISTS(SELECT 1 FROM sync_tombstones WHERE syncId = :id)")
    suspend fun isDeleted(id: String): Boolean

    @Query("SELECT * FROM google_links WHERE service = :service")
    suspend fun links(service: String): List<GoogleLink>

    @Query("SELECT * FROM google_links WHERE service = :service AND localSyncId = :localSyncId")
    suspend fun linkForLocal(service: String, localSyncId: String): GoogleLink?

    @Query("SELECT * FROM google_links WHERE service = :service AND remoteId = :remoteId")
    suspend fun linkForRemote(service: String, remoteId: String): GoogleLink?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLink(link: GoogleLink)

    @Query("DELETE FROM google_links WHERE service = :service AND localSyncId = :localSyncId")
    suspend fun deleteLink(service: String, localSyncId: String)

    @Query("SELECT stateValue FROM google_sync_state WHERE stateKey = :key")
    suspend fun state(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putState(state: GoogleSyncState)

    @Query("DELETE FROM google_sync_state WHERE stateKey = :key")
    suspend fun deleteState(key: String)

    /**
     * Forgets every link and cursor. Required whenever the local rows are wiped (account switch,
     * sign-out). Links are retained on a Google-only disconnect so a reconnect can resume safely.
     */
    @Query("DELETE FROM google_links")
    suspend fun clearLinks()

    @Query("DELETE FROM google_sync_state")
    suspend fun clearState()
}
