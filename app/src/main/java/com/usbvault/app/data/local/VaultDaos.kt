package com.usbvault.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MountedDriveDao {
    @Query("SELECT * FROM mounted_drives ORDER BY mountedAtMs DESC")
    fun observeAll(): Flow<List<MountedDriveEntity>>

    @Query("SELECT * FROM mounted_drives ORDER BY mountedAtMs DESC")
    suspend fun getAll(): List<MountedDriveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MountedDriveEntity)

    @Query("DELETE FROM mounted_drives WHERE treeUri = :treeUri")
    suspend fun deleteByUri(treeUri: String)
}

@Dao
interface VaultRecordDao {
    @Query("SELECT * FROM vault_records ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<VaultRecordEntity>>

    @Query("SELECT * FROM vault_records WHERE archiveUri = :archiveUri LIMIT 1")
    suspend fun findByArchiveUri(archiveUri: String): VaultRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VaultRecordEntity): Long

    @Query(
        "UPDATE vault_records SET lastVerifiedAtMs = :verifiedAtMs, verificationStatus = :status, sha256 = :sha256 WHERE id = :id"
    )
    suspend fun updateVerification(id: Long, verifiedAtMs: Long, status: String, sha256: String)

    @Query("DELETE FROM vault_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestampMs DESC LIMIT 300")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}
