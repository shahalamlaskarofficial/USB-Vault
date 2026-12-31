package com.usbvault.app.data.repository

import android.content.Context
import android.net.Uri
import com.usbvault.app.core.crypto.ArchiveEntryInfo
import com.usbvault.app.core.crypto.ArchiveProbeInfo
import com.usbvault.app.core.crypto.EncryptionConfig
import com.usbvault.app.core.crypto.PathSanitizer
import com.usbvault.app.core.crypto.RecoveryKeyManager
import com.usbvault.app.core.crypto.SecureFileWiper
import com.usbvault.app.core.crypto.SevenZipEngine
import com.usbvault.app.core.crypto.VerificationOutcome
import com.usbvault.app.core.service.VaultOperationService
import com.usbvault.app.core.usb.ConnectedUsbHardware
import com.usbvault.app.core.usb.ExplorerEntry
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.usb.UsbDriveManager
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.data.local.MountedDriveEntity
import com.usbvault.app.data.local.VaultDatabase
import com.usbvault.app.data.local.VaultRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Arrays
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

enum class OperationKind(val label: String) {
    ENCRYPT("Encrypting to AES-256 .7z"),
    DECRYPT("Decrypting .7z Vault"),
    VERIFY("Verifying Archive Integrity"),
    INSPECT("Inspecting Encrypted Headers")
}

data class ActiveOperationState(
    val kind: OperationKind,
    val title: String,
    val stageLabel: String,
    val currentFile: String,
    val progress: Float,
    val processedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val itemsCompleted: Int,
    val totalItems: Int,
    val isCancellable: Boolean = true
)

data class EncryptionJobResult(
    val archiveUri: Uri,
    val archiveName: String,
    val sha256: String,
    val rawBytes: Long,
    val archiveBytes: Long,
    val itemCount: Int,
    val verifiedOk: Boolean,
    val durationMs: Long,
    val recoveryKey: String?,
    val recoveryFingerprint: String?,
    val recoveryEnvelopeUri: Uri?
)

data class DecryptionJobResult(
    val filesExtracted: Int,
    val bytesExtracted: Long,
    val durationMs: Long
)

class VaultRepository(
    private val context: Context,
    private val database: VaultDatabase,
    private val usbDriveManager: UsbDriveManager
) {
    private val stagingRootDir: File = File(context.cacheDir, "usb_vault_secure_staging").apply { mkdirs() }
    private val activeCancelFlag = AtomicBoolean(false)

    private val _activeOperation = MutableStateFlow<ActiveOperationState?>(null)
    val activeOperation: StateFlow<ActiveOperationState?> = _activeOperation.asStateFlow()

    val vaultsFlow: Flow<List<VaultRecordEntity>> = database.vaultRecordDao().observeAll()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = database.activityLogDao().observeRecent()
    val mountedDrivesDbFlow: Flow<List<MountedDriveEntity>> = database.mountedDriveDao().observeAll()

    fun requestCancelActiveOperation() {
        activeCancelFlag.set(true)
    }

    fun getStagingBytesOnDisk(): Long = SecureFileWiper.measureWorkspaceBytes(stagingRootDir)

    suspend fun scrubAllStagingFiles(reason: String): SecureFileWiper.ScrubSummary = withContext(Dispatchers.IO) {
        val summary = SecureFileWiper.wipeDirectoryContents(stagingRootDir, deleteRoot = false)
        if (summary.filesWiped > 0) {
            logEvent(
                actionType = "CLEANUP",
                title = "Secure temp workspace wiped",
                detail = "$reason • ${summary.filesWiped} file(s), ${Formatters.formatBytes(summary.bytesWiped)}",
                status = "SUCCESS",
                bytes = summary.bytesWiped
            )
        }
        summary
    }

    suspend fun detectHardware(): List<ConnectedUsbHardware> = withContext(Dispatchers.IO) {
        usbDriveManager.detectConnectedUsbHardware()
    }

    suspend fun mountDrive(treeUri: Uri): MountedDrive = withContext(Dispatchers.IO) {
        val drive = usbDriveManager.persistTreePermission(treeUri)
        database.mountedDriveDao().upsert(
            MountedDriveEntity(
                treeUri = treeUri.toString(),
                displayName = drive.displayName,
                volumeLabel = drive.volumeLabel,
                isRemovableUsb = drive.isRemovableUsb,
                mountedAtMs = drive.mountedAtMs
            )
        )
        logEvent(
            actionType = "USB",
            title = "Mounted ${drive.displayName}",
            detail = drive.volumeLabel,
            status = "SUCCESS"
        )
        drive
    }

    suspend fun unmountDrive(treeUri: Uri, displayName: String) = withContext(Dispatchers.IO) {
        usbDriveManager.releaseTreePermission(treeUri)
        database.mountedDriveDao().deleteByUri(treeUri.toString())
        logEvent(
            actionType = "USB",
            title = "Unmounted $displayName",
            detail = "Released SAF read/write access",
            status = "SUCCESS"
        )
    }

    suspend fun refreshMountedDrives(): List<MountedDrive> = withContext(Dispatchers.IO) {
        val stored = database.mountedDriveDao().getAll()
        val storedUris = stored.map { it.treeUri }.toSet()

        // Auto-sync any already-granted Android SAF tree permissions (e.g. after Allow or app restart)
        val persistedTrees = usbDriveManager.getPersistedTreeUris()
        for ((uri, persistedTime) in persistedTrees) {
            val uriStr = uri.toString()
            if (uriStr !in storedUris) {
                val inspected = usbDriveManager.inspectMountedDrive(
                    uri,
                    persistedTime.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
                database.mountedDriveDao().upsert(
                    MountedDriveEntity(
                        treeUri = uriStr,
                        displayName = inspected.displayName,
                        volumeLabel = inspected.volumeLabel,
                        isRemovableUsb = inspected.isRemovableUsb,
                        mountedAtMs = inspected.mountedAtMs
                    )
                )
            }
        }

        database.mountedDriveDao().getAll().map { entity ->
            usbDriveManager.inspectMountedDrive(Uri.parse(entity.treeUri), entity.mountedAtMs)
        }
    }

    suspend fun listDirectory(directoryUri: Uri, relativePrefix: String = ""): List<ExplorerEntry> =
        withContext(Dispatchers.IO) {
            usbDriveManager.listDirectory(directoryUri, relativePrefix)
        }

    suspend fun createFolder(parentUri: Uri, name: String): Boolean = withContext(Dispatchers.IO) {
        val created = usbDriveManager.createSubfolder(parentUri, name) != null
        if (created) {
            logEvent("USB", "Created folder '$name'", "Direct USB SAF directory operation", "SUCCESS")
        }
        created
    }

    suspend fun renameEntry(entryUri: Uri, oldName: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val ok = usbDriveManager.renameEntry(entryUri, newName)
        if (ok) {
            logEvent("USB", "Renamed '$oldName' -> '$newName'", "Direct USB SAF rename", "SUCCESS")
        }
        ok
    }

    suspend fun scanAndRegisterVaults(drive: MountedDrive): Int = withContext(Dispatchers.IO) {
        val archives = usbDriveManager.findVaultArchivesOnDrive(drive.treeUri)
        var newlyAdded = 0
        for (entry in archives) {
            val existing = database.vaultRecordDao().findByArchiveUri(entry.uri.toString())
            if (existing == null) {
                database.vaultRecordDao().upsert(
                    VaultRecordEntity(
                        archiveUri = entry.uri.toString(),
                        archiveName = entry.name,
                        driveTreeUri = drive.treeUri.toString(),
                        driveDisplayName = drive.displayName,
                        relativePath = entry.relativePath,
                        sizeBytes = entry.sizeBytes,
                        rawSourceBytes = entry.sizeBytes,
                        itemCount = 0,
                        compressionLevel = 5,
                        headerEncrypted = true,
                        sha256 = "Pending verification",
                        hasRecoveryKey = false,
                        recoveryEnvelopeUri = null,
                        recoveryKeyFingerprint = null,
                        createdAtMs = entry.lastModifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        lastVerifiedAtMs = null,
                        verificationStatus = "UNVERIFIED"
                    )
                )
                newlyAdded++
            }
        }
        newlyAdded
    }

    suspend fun removeVaultFromRegistry(id: Long) = withContext(Dispatchers.IO) {
        database.vaultRecordDao().deleteById(id)
    }

    suspend fun clearActivityHistory() = withContext(Dispatchers.IO) {
        database.activityLogDao().clearAll()
    }

    suspend fun logEvent(
        actionType: String,
        title: String,
        detail: String,
        status: String,
        durationMs: Long = 0L,
        bytes: Long = 0L
    ) = withContext(Dispatchers.IO) {
        database.activityLogDao().insert(
            ActivityLogEntity(
                timestampMs = System.currentTimeMillis(),
                actionType = actionType,
                title = title,
                detail = detail,
                status = status,
                durationMs = durationMs,
                bytesProcessed = bytes
            )
        )
    }

    /**
     * Full non-destructive AES-256 .7z encryption pipeline:
     * 1. Stage selected files/folders from USB/device SAF into isolated cache workspace
     * 2. Run native 7-Zip AES-256 + header encryption + optional integrity verification
     * 3. Stream finished .7z directly to USB destination directory
     * 4. Optionally generate & save companion .uvkey offline recovery envelope
     * 5. Securely overwrite & unlink all temporary files in finally{}
     * Original source files are NEVER modified or deleted.
     */
    suspend fun encryptSelectionToUsb(
        sourceUris: List<Uri>,
        destinationDirUri: Uri,
        driveTreeUri: Uri,
        driveDisplayName: String,
        archiveNameInput: String,
        password: CharArray,
        config: EncryptionConfig,
        generateRecoveryKey: Boolean
    ): EncryptionJobResult = withContext(Dispatchers.IO) {
        activeCancelFlag.set(false)
        val jobDir = File(stagingRootDir, "enc_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val inputDir = File(jobDir, "input").apply { mkdirs() }
        val archiveName = PathSanitizer.sanitizeArchiveFileName(archiveNameInput)
        val stagedArchive = File(jobDir, archiveName)
        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()

        try {
            updateProgress(
                OperationKind.ENCRYPT,
                archiveName,
                "Reading source files (originals preserved)...",
                "",
                0.05f,
                0L,
                0L,
                startedAt,
                0,
                sourceUris.size
            )

            val stagedItems = usbDriveManager.stageUrisForEncryption(
                sourceUris = sourceUris,
                stagingDir = inputDir,
                cancelFlag = activeCancelFlag
            ) { copied, name ->
                updateProgress(
                    OperationKind.ENCRYPT,
                    archiveName,
                    "Staging from storage...",
                    name,
                    0.18f,
                    copied,
                    copied.coerceAtLeast(1L),
                    startedAt,
                    0,
                    sourceUris.size
                )
            }

            require(stagedItems.isNotEmpty()) { "No readable files or folders found in selection." }

            val outcome = SevenZipEngine.createEncryptedArchive(
                items = stagedItems,
                outputArchiveFile = stagedArchive,
                password = secretCopy,
                config = config,
                cancelFlag = activeCancelFlag
            ) { snap ->
                val scaledProgress = 0.20f + (snap.fraction * 0.62f)
                updateProgress(
                    OperationKind.ENCRYPT,
                    archiveName,
                    "AES-256 LZMA2 Compressing & Encrypting...",
                    snap.currentItemName,
                    scaledProgress,
                    snap.processedBytes,
                    snap.totalBytes,
                    startedAt,
                    snap.itemsCompleted,
                    snap.totalItems
                )
            }

            updateProgress(
                OperationKind.ENCRYPT,
                archiveName,
                "Writing encrypted .7z to USB drive...",
                archiveName,
                0.86f,
                0L,
                outcome.archiveBytes,
                startedAt,
                stagedItems.size,
                stagedItems.size
            )

            val destArchiveUri = usbDriveManager.writeFileToSafDirectory(
                destinationDirUri = destinationDirUri,
                fileName = archiveName,
                mimeType = "application/x-7z-compressed",
                sourceFile = outcome.archiveFile,
                cancelFlag = activeCancelFlag
            ) { written ->
                val writeFrac = if (outcome.archiveBytes > 0L) written.toFloat() / outcome.archiveBytes else 1f
                updateProgress(
                    OperationKind.ENCRYPT,
                    archiveName,
                    "Writing encrypted .7z to USB drive...",
                    archiveName,
                    0.85f + (writeFrac * 0.12f),
                    written,
                    outcome.archiveBytes,
                    startedAt,
                    stagedItems.size,
                    stagedItems.size
                )
            }

            var recoveryKey: String? = null
            var recoveryFingerprint: String? = null
            var recoveryEnvelopeUri: Uri? = null

            if (generateRecoveryKey) {
                updateProgress(
                    OperationKind.ENCRYPT,
                    archiveName,
                    "Generating 256-bit offline recovery envelope...",
                    "$archiveName.uvkey",
                    0.98f,
                    outcome.archiveBytes,
                    outcome.archiveBytes,
                    startedAt,
                    stagedItems.size,
                    stagedItems.size
                )
                val bundle = RecoveryKeyManager.createRecoveryBundle(
                    archiveName = archiveName,
                    archiveSha256 = outcome.sha256,
                    archivePassword = secretCopy
                )
                recoveryKey = bundle.recoveryKey
                recoveryFingerprint = bundle.keyFingerprint
                recoveryEnvelopeUri = usbDriveManager.writeTextFileToSafDirectory(
                    destinationDirUri = destinationDirUri,
                    fileName = "$archiveName.uvkey",
                    mimeType = "application/json",
                    content = bundle.envelopeJson
                )
            }

            val totalDuration = System.currentTimeMillis() - startedAt
            database.vaultRecordDao().upsert(
                VaultRecordEntity(
                    archiveUri = destArchiveUri.toString(),
                    archiveName = archiveName,
                    driveTreeUri = driveTreeUri.toString(),
                    driveDisplayName = driveDisplayName,
                    relativePath = archiveName,
                    sizeBytes = outcome.archiveBytes,
                    rawSourceBytes = outcome.rawBytes,
                    itemCount = outcome.itemCount,
                    compressionLevel = config.compressionLevel.level,
                    headerEncrypted = config.encryptHeaders,
                    sha256 = outcome.sha256,
                    hasRecoveryKey = generateRecoveryKey,
                    recoveryEnvelopeUri = recoveryEnvelopeUri?.toString(),
                    recoveryKeyFingerprint = recoveryFingerprint,
                    createdAtMs = System.currentTimeMillis(),
                    lastVerifiedAtMs = if (outcome.verifiedOk) System.currentTimeMillis() else null,
                    verificationStatus = if (outcome.verifiedOk) "VERIFIED" else "UNVERIFIED"
                )
            )

            logEvent(
                actionType = "ENCRYPT",
                title = "Encrypted $archiveName",
                detail = "${outcome.itemCount} item(s) • ${Formatters.formatBytes(outcome.rawBytes)} -> ${Formatters.formatBytes(outcome.archiveBytes)} • Header Enc: ${if (config.encryptHeaders) "ON" else "OFF"}",
                status = "SUCCESS",
                durationMs = totalDuration,
                bytes = outcome.rawBytes
            )

            EncryptionJobResult(
                archiveUri = destArchiveUri,
                archiveName = archiveName,
                sha256 = outcome.sha256,
                rawBytes = outcome.rawBytes,
                archiveBytes = outcome.archiveBytes,
                itemCount = outcome.itemCount,
                verifiedOk = outcome.verifiedOk,
                durationMs = totalDuration,
                recoveryKey = recoveryKey,
                recoveryFingerprint = recoveryFingerprint,
                recoveryEnvelopeUri = recoveryEnvelopeUri
            )
        } catch (e: CancellationException) {
            logEvent("ENCRYPT", "Cancelled $archiveName", "User aborted operation; temp data wiped", "CANCELLED")
            throw e
        } catch (e: Exception) {
            logEvent("ENCRYPT", "Failed encrypting $archiveName", e.message ?: "Unknown error", "FAILED")
            throw e
        } finally {
            Arrays.fill(secretCopy, '\u0000')
            SecureFileWiper.wipeDirectoryContents(jobDir, deleteRoot = true)
            clearOperation()
        }
    }

    suspend fun decryptVaultToUsb(
        archiveUri: Uri,
        archiveName: String,
        destinationDirUri: Uri,
        password: CharArray
    ): DecryptionJobResult = withContext(Dispatchers.IO) {
        activeCancelFlag.set(false)
        val jobDir = File(stagingRootDir, "dec_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val localArchive = File(jobDir, PathSanitizer.sanitizeArchiveFileName(archiveName))
        val extractDir = File(jobDir, "extracted").apply { mkdirs() }
        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()

        try {
            updateProgress(
                OperationKind.DECRYPT,
                archiveName,
                "Reading encrypted archive from USB...",
                archiveName,
                0.10f,
                0L,
                0L,
                startedAt,
                0,
                1
            )

            val archiveSize = usbDriveManager.copyUriToLocalFile(
                sourceUri = archiveUri,
                destFile = localArchive,
                cancelFlag = activeCancelFlag
            )

            val outcome = SevenZipEngine.decryptArchive(
                archiveFile = localArchive,
                destinationDir = extractDir,
                password = secretCopy,
                cancelFlag = activeCancelFlag
            ) { snap ->
                updateProgress(
                    OperationKind.DECRYPT,
                    archiveName,
                    "Decrypting AES-256 stream...",
                    snap.currentItemName,
                    0.15f + (snap.fraction * 0.55f),
                    snap.processedBytes,
                    snap.totalBytes,
                    startedAt,
                    snap.itemsCompleted,
                    snap.totalItems
                )
            }

            updateProgress(
                OperationKind.DECRYPT,
                archiveName,
                "Writing decrypted files to destination...",
                archiveName,
                0.74f,
                0L,
                outcome.extractedBytes,
                startedAt,
                0,
                outcome.extractedFilesCount
            )

            val filesWritten = usbDriveManager.copyLocalDirectoryToSaf(
                localRootDir = extractDir,
                destinationDirUri = destinationDirUri,
                cancelFlag = activeCancelFlag
            ) { copied, name ->
                val frac = if (outcome.extractedBytes > 0L) copied.toFloat() / outcome.extractedBytes else 1f
                updateProgress(
                    OperationKind.DECRYPT,
                    archiveName,
                    "Writing decrypted files to USB...",
                    name,
                    0.74f + (frac * 0.25f),
                    copied,
                    outcome.extractedBytes,
                    startedAt,
                    0,
                    outcome.extractedFilesCount
                )
            }

            val totalDuration = System.currentTimeMillis() - startedAt
            logEvent(
                actionType = "DECRYPT",
                title = "Decrypted $archiveName",
                detail = "$filesWritten file(s) extracted (${Formatters.formatBytes(outcome.extractedBytes)}) • Archive preserved",
                status = "SUCCESS",
                durationMs = totalDuration,
                bytes = outcome.extractedBytes.coerceAtLeast(archiveSize)
            )

            DecryptionJobResult(
                filesExtracted = filesWritten,
                bytesExtracted = outcome.extractedBytes,
                durationMs = totalDuration
            )
        } catch (e: CancellationException) {
            logEvent("DECRYPT", "Cancelled decryption of $archiveName", "Temp files wiped", "CANCELLED")
            throw e
        } catch (e: Exception) {
            logEvent("DECRYPT", "Failed decrypting $archiveName", e.message ?: "Decryption failed", "FAILED")
            throw e
        } finally {
            Arrays.fill(secretCopy, '\u0000')
            SecureFileWiper.wipeDirectoryContents(jobDir, deleteRoot = true)
            clearOperation()
        }
    }

    suspend fun verifyArchive(
        archiveUri: Uri,
        archiveName: String,
        password: CharArray,
        vaultRecordId: Long? = null
    ): VerificationOutcome = withContext(Dispatchers.IO) {
        activeCancelFlag.set(false)
        val jobDir = File(stagingRootDir, "ver_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val localArchive = File(jobDir, PathSanitizer.sanitizeArchiveFileName(archiveName))
        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()

        try {
            updateProgress(
                OperationKind.VERIFY,
                archiveName,
                "Loading archive for in-memory CRC-32 test...",
                archiveName,
                0.15f,
                0L,
                0L,
                startedAt,
                0,
                1
            )

            val archiveSize = usbDriveManager.copyUriToLocalFile(
                sourceUri = archiveUri,
                destFile = localArchive,
                cancelFlag = activeCancelFlag
            )

            val outcome = SevenZipEngine.verifyArchiveIntegrity(
                archiveFile = localArchive,
                password = secretCopy,
                cancelFlag = activeCancelFlag
            ) { snap ->
                updateProgress(
                    OperationKind.VERIFY,
                    archiveName,
                    "Verifying AES-256 & CRC-32 checksums...",
                    snap.currentItemName,
                    0.20f + (snap.fraction * 0.78f),
                    snap.processedBytes,
                    snap.totalBytes,
                    startedAt,
                    snap.itemsCompleted,
                    snap.totalItems
                )
            }

            val statusLabel = if (outcome.valid) "VERIFIED" else "FAILED"
            val targetId = vaultRecordId ?: database.vaultRecordDao().findByArchiveUri(archiveUri.toString())?.id
            if (targetId != null) {
                database.vaultRecordDao().updateVerification(
                    id = targetId,
                    verifiedAtMs = System.currentTimeMillis(),
                    status = statusLabel,
                    sha256 = outcome.archiveSha256
                )
            }

            logEvent(
                actionType = "VERIFY",
                title = if (outcome.valid) "Verified $archiveName" else "Verification failed: $archiveName",
                detail = if (outcome.valid) {
                    "${outcome.entriesChecked} entry CRC-32 OK • SHA-256 ${Formatters.formatShortHash(outcome.archiveSha256)}"
                } else {
                    outcome.errorSummary ?: "Integrity check failed"
                },
                status = if (outcome.valid) "SUCCESS" else "FAILED",
                durationMs = outcome.durationMs,
                bytes = archiveSize
            )

            outcome
        } finally {
            Arrays.fill(secretCopy, '\u0000')
            SecureFileWiper.wipeDirectoryContents(jobDir, deleteRoot = true)
            clearOperation()
        }
    }

    suspend fun inspectArchive(
        archiveUri: Uri,
        archiveName: String,
        password: CharArray
    ): Pair<ArchiveProbeInfo, List<ArchiveEntryInfo>> = withContext(Dispatchers.IO) {
        activeCancelFlag.set(false)
        val jobDir = File(stagingRootDir, "insp_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val localArchive = File(jobDir, PathSanitizer.sanitizeArchiveFileName(archiveName))
        val secretCopy = password.copyOf()
        try {
            usbDriveManager.copyUriToLocalFile(archiveUri, localArchive, activeCancelFlag)
            val probe = SevenZipEngine.probeArchive(localArchive)
            val entries = SevenZipEngine.inspectArchiveEntries(localArchive, secretCopy)
            logEvent(
                actionType = "INSPECT",
                title = "Inspected $archiveName",
                detail = "${entries.size} entries • Headers encrypted: ${if (probe.headersEncrypted) "YES" else "NO"}",
                status = "SUCCESS"
            )
            probe to entries
        } finally {
            Arrays.fill(secretCopy, '\u0000')
            SecureFileWiper.wipeDirectoryContents(jobDir, deleteRoot = true)
        }
    }

    suspend fun recoverPasswordFromEnvelopeUri(envelopeUri: Uri, recoveryKey: String): CharArray =
        withContext(Dispatchers.IO) {
            val json = usbDriveManager.readTextFromUri(envelopeUri)
            val recovered = RecoveryKeyManager.recoverPassword(json, recoveryKey)
            logEvent(
                actionType = "RECOVERY",
                title = "Offline recovery key verified",
                detail = "Unwrapped AES-256-GCM .uvkey envelope locally",
                status = "SUCCESS"
            )
            recovered
        }

    fun resolveDocumentName(uri: Uri): String = usbDriveManager.resolveDocumentName(uri)

    private fun updateProgress(
        kind: OperationKind,
        title: String,
        stageLabel: String,
        currentFile: String,
        progress: Float,
        processedBytes: Long,
        totalBytes: Long,
        startedAtMs: Long,
        itemsCompleted: Int,
        totalItems: Int
    ) {
        val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000.0).coerceAtLeast(0.25)
        val speed = if (processedBytes > 0L) (processedBytes / elapsedSec).toLong() else 0L
        val clamped = progress.coerceIn(0f, 1f)
        _activeOperation.value = ActiveOperationState(
            kind = kind,
            title = title,
            stageLabel = stageLabel,
            currentFile = currentFile,
            progress = clamped,
            processedBytes = processedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speed,
            itemsCompleted = itemsCompleted,
            totalItems = totalItems
        )
        VaultOperationService.startOrUpdate(
            context = context,
            title = "${kind.label}: $title",
            detail = "$stageLabel (${(clamped * 100).toInt()}%)",
            percent = (clamped * 100).toInt()
        )
    }

    private fun clearOperation() {
        _activeOperation.value = null
        VaultOperationService.stop(context)
    }
}
