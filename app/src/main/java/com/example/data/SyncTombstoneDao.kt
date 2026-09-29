package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SyncTombstoneDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tombstone: SyncTombstone)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tombstones: List<SyncTombstone>)

    @Query("SELECT * FROM sync_tombstones")
    suspend fun getAll(): List<SyncTombstone>

    @Query("DELETE FROM sync_tombstones WHERE syncId = :syncId")
    suspend fun delete(syncId: String)

    @Query("SELECT COUNT(*) FROM sync_tombstones")
    suspend fun count(): Int

    @Query("DELETE FROM sync_tombstones")
    suspend fun deleteAll()
}
