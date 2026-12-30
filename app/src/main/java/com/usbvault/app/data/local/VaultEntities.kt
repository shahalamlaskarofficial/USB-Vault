package com.usbvault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mounted_drives")
data class MountedDriveEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val volumeLabel: String,
    val isRemovableUsb: Boolean,
    val mountedAtMs: Long
)

@Entity(tableName = "vault_records")
data class VaultRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val archiveUri: String,
    val archiveName: String,
    val driveTreeUri: String,
    val driveDisplayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val rawSourceBytes: Long,
    val itemCount: Int,
    val compressionLevel: Int,
    val headerEncrypted: Boolean,
    val sha256: String,
    val hasRecoveryKey: Boolean,
    val recoveryEnvelopeUri: String?,
    val recoveryKeyFingerprint: String?,
    val createdAtMs: Long,
    val lastVerifiedAtMs: Long?,
    val verificationStatus: String // VERIFIED, UNVERIFIED, FAILED
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val actionType: String, // ENCRYPT, DECRYPT, VERIFY, INSPECT, RECOVERY, USB, SECURITY, CLEANUP
    val title: String,
    val detail: String,
    val status: String, // SUCCESS, WARNING, FAILED, CANCELLED
    val durationMs: Long,
    val bytesProcessed: Long
)
