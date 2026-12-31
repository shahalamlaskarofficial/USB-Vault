package com.usbvault.app.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.usbvault.app.UsbVaultApplication
import com.usbvault.app.core.crypto.ArchiveEntryInfo
import com.usbvault.app.core.crypto.ArchiveProbeInfo
import com.usbvault.app.core.crypto.CompressionLevel
import com.usbvault.app.core.crypto.EncryptionConfig
import com.usbvault.app.core.crypto.MasterLockManager
import com.usbvault.app.core.crypto.SevenZipEngine
import com.usbvault.app.core.crypto.VerificationOutcome
import com.usbvault.app.core.usb.BreadcrumbNode
import com.usbvault.app.core.usb.ConnectedUsbHardware
import com.usbvault.app.core.usb.ExplorerEntry
import com.usbvault.app.core.usb.ExplorerFilter
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.usb.SortOption
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.data.local.SecuritySettingsState
import com.usbvault.app.data.local.VaultRecordEntity
import com.usbvault.app.data.repository.ActiveOperationState
import com.usbvault.app.data.repository.DecryptionJobResult
import com.usbvault.app.data.repository.EncryptionJobResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Arrays

data class StagedSourceTarget(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean
)

data class VaultInspectionResult(
    val archiveName: String,
    val probe: ArchiveProbeInfo,
    val entries: List<ArchiveEntryInfo>
)

data class LockScreenState(
    val isConfigured: Boolean = false,
    val isUnlocked: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutRemainingMs: Long = 0L,
    val errorMessage: String? = null
)

class MainViewModel(
    private val app: UsbVaultApplication
) : ViewModel() {

    private val container = app.container
    private val repository = container.vaultRepository
    private val lockManager = container.masterLockManager
    private val preferences = container.securityPreferences

    val settings: StateFlow<SecuritySettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SecuritySettingsState())

    val vaults: StateFlow<List<VaultRecordEntity>> = repository.vaultsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeOperation: StateFlow<ActiveOperationState?> = repository.activeOperation

    private val _lockState = MutableStateFlow(
        LockScreenState(
            isConfigured = lockManager.isMasterLockConfigured(),
            isUnlocked = false,
            failedAttempts = lockManager.getLockStatus().failedAttempts,
            lockoutRemainingMs = lockManager.getLockStatus().remainingLockoutMs()
        )
    )
    val lockState: StateFlow<LockScreenState> = _lockState.asStateFlow()

    private val _connectedHardware = MutableStateFlow<List<ConnectedUsbHardware>>(emptyList())
    val connectedHardware: StateFlow<List<ConnectedUsbHardware>> = _connectedHardware.asStateFlow()

    private val _mountedDrives = MutableStateFlow<List<MountedDrive>>(emptyList())
    val mountedDrives: StateFlow<List<MountedDrive>> = _mountedDrives.asStateFlow()

    private val _activeDrive = MutableStateFlow<MountedDrive?>(null)
    val activeDrive: StateFlow<MountedDrive?> = _activeDrive.asStateFlow()

    private val _breadcrumbs = MutableStateFlow<List<BreadcrumbNode>>(emptyList())
    val breadcrumbs: StateFlow<List<BreadcrumbNode>> = _breadcrumbs.asStateFlow()

    private val _rawEntries = MutableStateFlow<List<ExplorerEntry>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NAME_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _explorerFilter = MutableStateFlow(ExplorerFilter.ALL)
    val explorerFilter: StateFlow<ExplorerFilter> = _explorerFilter.asStateFlow()

    val filteredEntries: StateFlow<List<ExplorerEntry>> = combine(
        _rawEntries,
        _searchQuery,
        _sortOption,
        _explorerFilter
    ) { entries, query, sort, filter ->
        val afterFilter = entries.filter { entry ->
            when (filter) {
                ExplorerFilter.ALL -> true
                ExplorerFilter.VAULTS -> entry.isSevenZip
                ExplorerFilter.FOLDERS -> entry.isDirectory
                ExplorerFilter.DOCUMENTS -> !entry.isDirectory && entry.extension in setOf(
                    "pdf", "doc", "docx", "txt", "md", "xls", "xlsx", "csv", "ppt", "pptx"
                )
                ExplorerFilter.MEDIA -> !entry.isDirectory && entry.extension in setOf(
                    "jpg", "jpeg", "png", "webp", "mp4", "mkv", "mov", "mp3", "wav", "flac"
                )
            }
        }
        val afterQuery = if (query.isBlank()) {
            afterFilter
        } else {
            afterFilter.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
        val comparator = when (sort) {
            SortOption.NAME_ASC -> compareBy<ExplorerEntry>({ !it.isDirectory }, { it.name.lowercase() })
            SortOption.NAME_DESC -> compareBy<ExplorerEntry>({ !it.isDirectory }).thenByDescending { it.name.lowercase() }
            SortOption.SIZE_DESC -> compareBy<ExplorerEntry>({ !it.isDirectory }).thenByDescending { it.sizeBytes }
            SortOption.DATE_DESC -> compareBy<ExplorerEntry>({ !it.isDirectory }).thenByDescending { it.lastModifiedMs }
            SortOption.TYPE -> compareBy<ExplorerEntry>({ !it.isDirectory }, { it.extension }, { it.name.lowercase() })
        }
        afterQuery.sortedWith(comparator)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedExplorerUris = MutableStateFlow<Set<Uri>>(emptySet())
    val selectedExplorerUris: StateFlow<Set<Uri>> = _selectedExplorerUris.asStateFlow()

    // Crypto Studio staging inputs
    private val _encryptSources = MutableStateFlow<List<StagedSourceTarget>>(emptyList())
    val encryptSources: StateFlow<List<StagedSourceTarget>> = _encryptSources.asStateFlow()

    private val _encryptDestinationUri = MutableStateFlow<Uri?>(null)
    val encryptDestinationUri: StateFlow<Uri?> = _encryptDestinationUri.asStateFlow()

    private val _decryptArchiveTarget = MutableStateFlow<StagedSourceTarget?>(null)
    val decryptArchiveTarget: StateFlow<StagedSourceTarget?> = _decryptArchiveTarget.asStateFlow()

    private val _decryptDestinationUri = MutableStateFlow<Uri?>(null)
    val decryptDestinationUri: StateFlow<Uri?> = _decryptDestinationUri.asStateFlow()

    private val _recoveryEnvelopeUri = MutableStateFlow<Uri?>(null)
    val recoveryEnvelopeUri: StateFlow<Uri?> = _recoveryEnvelopeUri.asStateFlow()

    private val _lastEncryptionResult = MutableStateFlow<EncryptionJobResult?>(null)
    val lastEncryptionResult: StateFlow<EncryptionJobResult?> = _lastEncryptionResult.asStateFlow()

    private val _lastDecryptionResult = MutableStateFlow<DecryptionJobResult?>(null)
    val lastDecryptionResult: StateFlow<DecryptionJobResult?> = _lastDecryptionResult.asStateFlow()

    private val _lastVerificationResult = MutableStateFlow<Pair<String, VerificationOutcome>?>(null)
    val lastVerificationResult: StateFlow<Pair<String, VerificationOutcome>?> = _lastVerificationResult.asStateFlow()

    private val _inspectionResult = MutableStateFlow<VaultInspectionResult?>(null)
    val inspectionResult: StateFlow<VaultInspectionResult?> = _inspectionResult.asStateFlow()

    private val _stagingWorkspaceBytes = MutableStateFlow(0L)
    val stagingWorkspaceBytes: StateFlow<Long> = _stagingWorkspaceBytes.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var lastActivityEpochMs: Long = System.currentTimeMillis()
    private var backgroundedAtEpochMs: Long = 0L
    @Volatile
    private var externalPickerOpenedAtMs: Long = 0L

    private fun isExternalPickerActive(): Boolean {
        val openedAt = externalPickerOpenedAtMs
        return openedAt > 0L && (System.currentTimeMillis() - openedAt) < 5 * 60 * 1000L
    }

    fun beginExternalPicker() {
        externalPickerOpenedAtMs = System.currentTimeMillis()
        lastActivityEpochMs = System.currentTimeMillis()
    }

    fun endExternalPicker() {
        externalPickerOpenedAtMs = 0L
        lastActivityEpochMs = System.currentTimeMillis()
    }

    val engineVersionLabel: String = SevenZipEngine.engineVersionLabel()

    init {
        refreshUsbAndDrives()
        startSecurityMonitorLoop()
    }

    private fun startSecurityMonitorLoop() {
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val ls = _lockState.value
                if (!ls.isUnlocked && ls.lockoutRemainingMs > 0L) {
                    val remaining = lockManager.getLockStatus().remainingLockoutMs()
                    _lockState.value = ls.copy(lockoutRemainingMs = remaining)
                }
                if (ls.isUnlocked && activeOperation.value == null && !isExternalPickerActive()) {
                    val timeoutSec = settings.value.autoLockTimeoutSeconds
                    if (timeoutSec > 0) {
                        val idleMs = System.currentTimeMillis() - lastActivityEpochMs
                        if (idleMs >= timeoutSec * 1000L) {
                            lockVaultNow("Inactivity auto-lock (${timeoutSec}s)")
                        }
                    }
                }
            }
        }
    }

    fun recordUserActivity() {
        lastActivityEpochMs = System.currentTimeMillis()
    }

    fun onAppBackgrounded() {
        backgroundedAtEpochMs = System.currentTimeMillis()
        if (isExternalPickerActive()) return
        if (settings.value.lockOnBackground && activeOperation.value == null && _lockState.value.isUnlocked) {
            lockVaultNow("App moved to background")
        }
    }

    fun onAppForegrounded() {
        val now = System.currentTimeMillis()
        if (!isExternalPickerActive() && _lockState.value.isUnlocked && activeOperation.value == null && backgroundedAtEpochMs > 0L) {
            val timeoutMs = settings.value.autoLockTimeoutSeconds * 1000L
            if (timeoutMs > 0 && now - backgroundedAtEpochMs > timeoutMs) {
                lockVaultNow("Session expired while backgrounded")
            }
        }
        refreshUsbAndDrives()
    }

    fun onUsbHardwareAttached() {
        refreshUsbAndDrives()
        postBannerMessage("USB device detected. Mount via SAF to browse or encrypt directly.")
    }

    fun onUsbHardwareDetached() {
        refreshUsbAndDrives()
        if (settings.value.lockOnUsbDetach && _lockState.value.isUnlocked) {
            lockVaultNow("USB drive detached")
        }
    }

    fun setupMasterPassphrase(passphrase: CharArray, confirm: CharArray) {
        try {
            if (passphrase.size < 6) {
                _lockState.value = _lockState.value.copy(errorMessage = "Use at least 6 characters for Master Lock.")
                return
            }
            if (!passphrase.contentEquals(confirm)) {
                _lockState.value = _lockState.value.copy(errorMessage = "Passphrases do not match.")
                return
            }
            lockManager.setupMasterPassphrase(passphrase)
            lastActivityEpochMs = System.currentTimeMillis()
            _lockState.value = LockScreenState(isConfigured = true, isUnlocked = true)
            viewModelScope.launch {
                repository.logEvent("SECURITY", "Master Vault Lock initialized", "PBKDF2-HMAC-SHA256 (210k) + Android Keystore", "SUCCESS")
            }
        } finally {
            Arrays.fill(passphrase, '\u0000')
            Arrays.fill(confirm, '\u0000')
        }
    }

    fun unlockWithPassphrase(passphrase: CharArray) {
        try {
            when (val result = lockManager.verifyMasterPassphrase(passphrase)) {
                is MasterLockManager.VerifyResult.Success -> {
                    lastActivityEpochMs = System.currentTimeMillis()
                    _lockState.value = LockScreenState(isConfigured = true, isUnlocked = true)
                }
                is MasterLockManager.VerifyResult.LockedOut -> {
                    _lockState.value = _lockState.value.copy(
                        failedAttempts = result.failedAttempts,
                        lockoutRemainingMs = result.remainingMs,
                        errorMessage = "Too many failed attempts. Wait ${Formatters.formatDuration(result.remainingMs)}."
                    )
                }
                is MasterLockManager.VerifyResult.InvalidCredentials -> {
                    val backoffMsg = if (result.nextLockoutMs > 0) {
                        " Cooldown active: ${Formatters.formatDuration(result.nextLockoutMs)}."
                    } else ""
                    _lockState.value = _lockState.value.copy(
                        failedAttempts = result.failedAttempts,
                        lockoutRemainingMs = result.nextLockoutMs,
                        errorMessage = "Incorrect passphrase (attempt ${result.failedAttempts}).$backoffMsg"
                    )
                    viewModelScope.launch {
                        repository.logEvent("SECURITY", "Failed unlock attempt #${result.failedAttempts}", "Brute-force protection active", "WARNING")
                    }
                }
            }
        } finally {
            Arrays.fill(passphrase, '\u0000')
        }
    }

    fun unlockViaBiometric() {
        val status = lockManager.getLockStatus()
        if (status.remainingLockoutMs() > 0L) {
            _lockState.value = _lockState.value.copy(
                lockoutRemainingMs = status.remainingLockoutMs(),
                errorMessage = "Cooldown active. Wait before unlocking."
            )
            return
        }
        lastActivityEpochMs = System.currentTimeMillis()
        _lockState.value = LockScreenState(isConfigured = true, isUnlocked = true)
    }

    fun changeMasterPassphrase(current: CharArray, updated: CharArray, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                if (updated.size < 6) {
                    onResult("New passphrase must be at least 6 characters.")
                    return@launch
                }
                when (lockManager.changeMasterPassphrase(current, updated)) {
                    is MasterLockManager.VerifyResult.Success -> {
                        repository.logEvent("SECURITY", "Master passphrase rotated", "New 256-bit salt & PBKDF2-SHA256 verifier", "SUCCESS")
                        onResult("Master passphrase updated.")
                    }
                    is MasterLockManager.VerifyResult.LockedOut -> onResult("Temporarily locked due to failed attempts.")
                    is MasterLockManager.VerifyResult.InvalidCredentials -> onResult("Current passphrase is incorrect.")
                }
            } finally {
                Arrays.fill(current, '\u0000')
                Arrays.fill(updated, '\u0000')
            }
        }
    }

    fun lockVaultNow(reason: String = "Manual lock") {
        _lockState.value = _lockState.value.copy(isUnlocked = false, errorMessage = null)
        _inspectionResult.value = null
        viewModelScope.launch {
            repository.scrubAllStagingFiles("Vault locked ($reason)")
            _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
        }
    }

    fun refreshUsbAndDrives() {
        viewModelScope.launch {
            _connectedHardware.value = repository.detectHardware()
            val refreshed = repository.refreshMountedDrives()
            _mountedDrives.value = refreshed
            _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()

            val current = _activeDrive.value
            val updatedActive = refreshed.firstOrNull { it.treeUri == current?.treeUri }
                ?: refreshed.firstOrNull { it.isOnline }
                ?: refreshed.firstOrNull()
            if (updatedActive != null && (current == null || current.treeUri != updatedActive.treeUri)) {
                selectActiveDrive(updatedActive)
            } else if (updatedActive == null) {
                _activeDrive.value = null
                _breadcrumbs.value = emptyList()
                _rawEntries.value = emptyList()
            }
        }
    }

    fun mountUsbTree(treeUri: Uri) {
        viewModelScope.launch {
            try {
                val drive = repository.mountDrive(treeUri)
                val refreshed = repository.refreshMountedDrives()
                _mountedDrives.value = refreshed
                _connectedHardware.value = repository.detectHardware()
                val active = refreshed.firstOrNull { it.treeUri == treeUri } ?: drive
                selectActiveDrive(active)
                postBannerMessage("Mounted ${active.displayName}")

                // Scan for existing .7z vaults in background so UI updates immediately
                val discovered = runCatching { repository.scanAndRegisterVaults(active) }.getOrDefault(0)
                if (discovered > 0) {
                    postBannerMessage("Indexed $discovered .7z vault(s) on ${active.displayName}")
                }
            } catch (e: Exception) {
                postBannerMessage("Failed to mount drive: ${e.message ?: "Permission error"}")
            }
        }
    }

    fun unmountDrive(drive: MountedDrive) {
        viewModelScope.launch {
            repository.unmountDrive(drive.treeUri, drive.displayName)
            if (_activeDrive.value?.treeUri == drive.treeUri) {
                _activeDrive.value = null
            }
            refreshUsbAndDrives()
            postBannerMessage("Unmounted ${drive.displayName}")
        }
    }

    fun selectActiveDrive(drive: MountedDrive) {
        _activeDrive.value = drive
        _selectedExplorerUris.value = emptySet()
        _breadcrumbs.value = listOf(BreadcrumbNode(drive.treeUri, drive.displayName))
        if (_encryptDestinationUri.value == null) _encryptDestinationUri.value = drive.treeUri
        if (_decryptDestinationUri.value == null) _decryptDestinationUri.value = drive.treeUri
        loadDirectory(drive.treeUri, "")
    }

    fun openDirectory(entry: ExplorerEntry) {
        if (!entry.isDirectory) return
        _selectedExplorerUris.value = emptySet()
        _breadcrumbs.value = _breadcrumbs.value + BreadcrumbNode(entry.uri, entry.name)
        loadDirectory(entry.uri, entry.relativePath)
    }

    fun navigateToBreadcrumb(index: Int) {
        val current = _breadcrumbs.value
        if (index !in current.indices) return
        val trimmed = current.take(index + 1)
        _breadcrumbs.value = trimmed
        _selectedExplorerUris.value = emptySet()
        val relPrefix = trimmed.drop(1).joinToString("/") { it.label }
        loadDirectory(trimmed.last().uri, relPrefix)
    }

    fun navigateUpDirectory(): Boolean {
        val current = _breadcrumbs.value
        if (current.size <= 1) return false
        navigateToBreadcrumb(current.lastIndex - 1)
        return true
    }

    fun refreshCurrentDirectory() {
        val node = _breadcrumbs.value.lastOrNull() ?: return
        val relPrefix = _breadcrumbs.value.drop(1).joinToString("/") { it.label }
        loadDirectory(node.uri, relPrefix)
    }

    private fun loadDirectory(uri: Uri, relPrefix: String) {
        viewModelScope.launch {
            _rawEntries.value = repository.listDirectory(uri, relPrefix)
        }
    }

    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun updateSortOption(option: SortOption) { _sortOption.value = option }
    fun updateExplorerFilter(filter: ExplorerFilter) { _explorerFilter.value = filter }

    fun toggleExplorerSelection(uri: Uri) {
        val set = _selectedExplorerUris.value.toMutableSet()
        if (!set.add(uri)) set.remove(uri)
        _selectedExplorerUris.value = set
    }

    fun clearExplorerSelection() { _selectedExplorerUris.value = emptySet() }

    fun createFolderInCurrentDir(name: String) {
        val parent = _breadcrumbs.value.lastOrNull()?.uri ?: return
        viewModelScope.launch {
            val ok = repository.createFolder(parent, name)
            if (ok) {
                refreshCurrentDirectory()
                postBannerMessage("Created folder '$name'")
            } else {
                postBannerMessage("Could not create folder on this drive.")
            }
        }
    }

    fun renameExplorerEntry(entry: ExplorerEntry, newName: String) {
        viewModelScope.launch {
            val ok = repository.renameEntry(entry.uri, entry.name, newName)
            if (ok) {
                refreshCurrentDirectory()
                postBannerMessage("Renamed to '$newName'")
            } else {
                postBannerMessage("Rename failed on this drive.")
            }
        }
    }

    fun stageSelectedExplorerItemsForEncryption() {
        val selected = _selectedExplorerUris.value
        val matched = _rawEntries.value.filter { it.uri in selected }
        if (matched.isEmpty()) return
        _encryptSources.value = matched.map {
            StagedSourceTarget(it.uri, it.name, it.isDirectory)
        }
        _breadcrumbs.value.lastOrNull()?.uri?.let { _encryptDestinationUri.value = it }
        _selectedExplorerUris.value = emptySet()
    }

    fun stageSingleEntryForEncryption(entry: ExplorerEntry) {
        _encryptSources.value = listOf(StagedSourceTarget(entry.uri, entry.name, entry.isDirectory))
        _breadcrumbs.value.lastOrNull()?.uri?.let { _encryptDestinationUri.value = it }
    }

    fun addPickedFilesToEncrypt(uris: List<Uri>) {
        val existing = _encryptSources.value.map { it.uri }.toSet()
        val added = uris.filterNot { it in existing }.map { uri ->
            StagedSourceTarget(uri, repository.resolveDocumentName(uri), isDirectory = false)
        }
        _encryptSources.value = _encryptSources.value + added
    }

    fun addPickedFolderToEncrypt(treeUri: Uri) {
        val name = repository.resolveDocumentName(treeUri)
        if (_encryptSources.value.none { it.uri == treeUri }) {
            _encryptSources.value = _encryptSources.value + StagedSourceTarget(treeUri, name, isDirectory = true)
        }
    }

    fun removeEncryptSource(uri: Uri) {
        _encryptSources.value = _encryptSources.value.filterNot { it.uri == uri }
    }

    fun clearEncryptSources() {
        _encryptSources.value = emptyList()
    }

    fun setEncryptDestination(uri: Uri) { _encryptDestinationUri.value = uri }

    fun stageArchiveForDecryption(uri: Uri, name: String) {
        _decryptArchiveTarget.value = StagedSourceTarget(uri, name, isDirectory = false)
        if (_decryptDestinationUri.value == null) {
            _decryptDestinationUri.value = _breadcrumbs.value.lastOrNull()?.uri ?: _activeDrive.value?.treeUri
        }
    }

    fun setDecryptDestination(uri: Uri) { _decryptDestinationUri.value = uri }
    fun setRecoveryEnvelope(uri: Uri?) { _recoveryEnvelopeUri.value = uri }

    fun runEncryption(
        archiveName: String,
        password: CharArray,
        compressionLevel: CompressionLevel,
        encryptHeaders: Boolean,
        solidMode: Boolean,
        threadCount: Int,
        verifyAfterCreate: Boolean,
        generateRecoveryKey: Boolean
    ) {
        val sources = _encryptSources.value
        val destUri = _encryptDestinationUri.value ?: _activeDrive.value?.treeUri
        if (sources.isEmpty()) {
            Arrays.fill(password, '\u0000')
            postBannerMessage("Add at least one file or folder to encrypt.")
            return
        }
        if (destUri == null) {
            Arrays.fill(password, '\u0000')
            postBannerMessage("Mount or select a USB destination folder first.")
            return
        }
        val active = _activeDrive.value
        val driveUri = active?.treeUri ?: destUri
        val driveName = active?.displayName ?: "USB Storage"

        viewModelScope.launch {
            try {
                val result = repository.encryptSelectionToUsb(
                    sourceUris = sources.map { it.uri },
                    destinationDirUri = destUri,
                    driveTreeUri = driveUri,
                    driveDisplayName = driveName,
                    archiveNameInput = archiveName,
                    password = password,
                    config = EncryptionConfig(
                        compressionLevel = compressionLevel,
                        encryptHeaders = encryptHeaders,
                        solidMode = solidMode,
                        threadCount = threadCount,
                        verifyAfterCreate = verifyAfterCreate
                    ),
                    generateRecoveryKey = generateRecoveryKey
                )
                _lastEncryptionResult.value = result
                _encryptSources.value = emptyList()
                refreshCurrentDirectory()
                _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
            } catch (e: Exception) {
                postBannerMessage(e.message ?: "Encryption error occurred.")
            } finally {
                Arrays.fill(password, '\u0000')
            }
        }
    }

    fun runDecryption(password: CharArray) {
        val target = _decryptArchiveTarget.value
        val destUri = _decryptDestinationUri.value ?: _activeDrive.value?.treeUri
        if (target == null || destUri == null) {
            Arrays.fill(password, '\u0000')
            postBannerMessage("Select a .7z vault and destination folder.")
            return
        }
        viewModelScope.launch {
            try {
                val result = repository.decryptVaultToUsb(
                    archiveUri = target.uri,
                    archiveName = target.name,
                    destinationDirUri = destUri,
                    password = password
                )
                _lastDecryptionResult.value = result
                refreshCurrentDirectory()
                _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
            } catch (e: Exception) {
                postBannerMessage(e.message ?: "Decryption failed.")
            } finally {
                Arrays.fill(password, '\u0000')
            }
        }
    }

    fun runDecryptionWithRecoveryKey(recoveryKey: String) {
        val target = _decryptArchiveTarget.value
        val envelopeUri = _recoveryEnvelopeUri.value
        val destUri = _decryptDestinationUri.value ?: _activeDrive.value?.treeUri
        if (target == null || envelopeUri == null || destUri == null) {
            postBannerMessage("Select the .7z archive, companion .uvkey envelope, and destination folder.")
            return
        }
        viewModelScope.launch {
            var recovered: CharArray? = null
            try {
                recovered = repository.recoverPasswordFromEnvelopeUri(envelopeUri, recoveryKey)
                val result = repository.decryptVaultToUsb(
                    archiveUri = target.uri,
                    archiveName = target.name,
                    destinationDirUri = destUri,
                    password = recovered
                )
                _lastDecryptionResult.value = result
                refreshCurrentDirectory()
            } catch (e: Exception) {
                postBannerMessage(e.message ?: "Offline recovery failed.")
            } finally {
                recovered?.let { Arrays.fill(it, '\u0000') }
                _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
            }
        }
    }

    fun verifyVaultArchive(archiveUri: Uri, archiveName: String, password: CharArray, vaultId: Long? = null) {
        viewModelScope.launch {
            try {
                val outcome = repository.verifyArchive(archiveUri, archiveName, password, vaultId)
                _lastVerificationResult.value = archiveName to outcome
            } catch (e: Exception) {
                postBannerMessage(e.message ?: "Integrity verification failed.")
            } finally {
                Arrays.fill(password, '\u0000')
                _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
            }
        }
    }

    fun inspectVaultArchive(archiveUri: Uri, archiveName: String, password: CharArray) {
        viewModelScope.launch {
            try {
                val (probe, entries) = repository.inspectArchive(archiveUri, archiveName, password)
                _inspectionResult.value = VaultInspectionResult(archiveName, probe, entries)
            } catch (e: Exception) {
                postBannerMessage(e.message ?: "Unable to inspect archive headers.")
            } finally {
                Arrays.fill(password, '\u0000')
            }
        }
    }

    fun scanActiveDriveForVaults() {
        val drive = _activeDrive.value ?: run {
            postBannerMessage("Mount a USB drive first to scan for .7z vaults.")
            return
        }
        viewModelScope.launch {
            val found = repository.scanAndRegisterVaults(drive)
            postBannerMessage(
                if (found > 0) "Indexed $found new .7z archive(s) from ${drive.displayName}"
                else "All .7z archives on ${drive.displayName} are already indexed."
            )
        }
    }

    fun removeVaultRecord(id: Long) {
        viewModelScope.launch { repository.removeVaultFromRegistry(id) }
    }

    fun scrubTempWorkspaceNow() {
        viewModelScope.launch {
            val summary = repository.scrubAllStagingFiles("Manual secure wipe")
            _stagingWorkspaceBytes.value = repository.getStagingBytesOnDisk()
            postBannerMessage(
                if (summary.filesWiped > 0) "Wiped ${summary.filesWiped} temp file(s) (${Formatters.formatBytes(summary.bytesWiped)})."
                else "Temporary staging workspace is already completely clean."
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearActivityHistory()
            postBannerMessage("Activity audit log cleared.")
        }
    }

    fun cancelActiveOperation() = repository.requestCancelActiveOperation()
    fun dismissEncryptionResult() { _lastEncryptionResult.value = null }
    fun dismissDecryptionResult() { _lastDecryptionResult.value = null }
    fun dismissVerificationResult() { _lastVerificationResult.value = null }
    fun dismissInspectionResult() { _inspectionResult.value = null }
    fun postBannerMessage(msg: String) { _bannerMessage.value = msg }
    fun consumeBannerMessage() { _bannerMessage.value = null }

    // Security preference mutators
    fun setAutoLockTimeout(sec: Int) = viewModelScope.launch { preferences.setAutoLockTimeout(sec) }
    fun setLockOnBackground(on: Boolean) = viewModelScope.launch { preferences.setLockOnBackground(on) }
    fun setLockOnUsbDetach(on: Boolean) = viewModelScope.launch { preferences.setLockOnUsbDetach(on) }
    fun setBiometricEnabled(on: Boolean) = viewModelScope.launch { preferences.setBiometricEnabled(on) }
    fun setScreenshotBlocking(on: Boolean) = viewModelScope.launch { preferences.setScreenshotBlocking(on) }
    fun setClipboardClearSec(sec: Int) = viewModelScope.launch { preferences.setClipboardClearSeconds(sec) }
    fun setDefaultCompression(lvl: Int) = viewModelScope.launch { preferences.setDefaultCompression(lvl) }
    fun setDefaultEncryptHeaders(on: Boolean) = viewModelScope.launch { preferences.setDefaultEncryptHeaders(on) }
    fun setDefaultSolidMode(on: Boolean) = viewModelScope.launch { preferences.setDefaultSolidMode(on) }
    fun setDefaultVerifyAfter(on: Boolean) = viewModelScope.launch { preferences.setDefaultVerifyAfter(on) }
    fun setDefaultThreads(threads: Int) = viewModelScope.launch { preferences.setDefaultThreads(threads) }

    companion object {
        fun factory(app: UsbVaultApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(app) as T
                }
            }
    }
}
