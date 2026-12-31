package com.usbvault.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.usbvault.app.ui.components.ActiveOperationOverlay
import com.usbvault.app.ui.components.FloatingCapsuleNavBar
import com.usbvault.app.ui.components.VaultBackdrop
import com.usbvault.app.ui.components.VaultDestination
import com.usbvault.app.ui.screens.ActivityHistoryScreen
import com.usbvault.app.ui.screens.CryptoStudioScreen
import com.usbvault.app.ui.screens.DashboardScreen
import com.usbvault.app.ui.screens.LockScreen
import com.usbvault.app.ui.screens.SecuritySettingsScreen
import com.usbvault.app.ui.screens.UsbExplorerScreen
import com.usbvault.app.ui.screens.VaultsScreen
import com.usbvault.app.ui.state.MainViewModel
import com.usbvault.app.ui.theme.CarbonElevated
import com.usbvault.app.ui.theme.InkPrimary

private const val ROUTE_HISTORY = "history"

@Composable
fun UsbVaultNavApp(
    viewModel: MainViewModel,
    canUseBiometrics: Boolean,
    onTriggerBiometricUnlock: () -> Unit
) {
    val lockState by viewModel.lockState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val bannerMessage by viewModel.bannerMessage.collectAsState()
    val activeOperation by viewModel.activeOperation.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeBannerMessage()
        }
    }

    // Register all SAF launchers unconditionally so ActivityResult callbacks are never disposed on lock
    val mountTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.endExternalPicker()
        uri?.let { viewModel.mountUsbTree(it) }
    }
    val pickEncryptFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.endExternalPicker()
        if (uris.isNotEmpty()) viewModel.addPickedFilesToEncrypt(uris)
    }
    val pickEncryptFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.endExternalPicker()
        uri?.let { viewModel.addPickedFolderToEncrypt(it) }
    }
    val pickEncryptDestLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.endExternalPicker()
        uri?.let { viewModel.setEncryptDestination(it) }
    }
    val pickDecryptArchiveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.endExternalPicker()
        uri?.let {
            val name = it.lastPathSegment?.substringAfterLast('/') ?: "vault.7z"
            viewModel.stageArchiveForDecryption(it, name)
        }
    }
    val pickDecryptDestLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.endExternalPicker()
        uri?.let { viewModel.setDecryptDestination(it) }
    }
    val pickRecoveryEnvelopeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.endExternalPicker()
        uri?.let { viewModel.setRecoveryEnvelope(it) }
    }

    if (!lockState.isUnlocked) {
        LockScreen(
            state = lockState,
            biometricAllowed = canUseBiometrics && settings.biometricEnabled,
            onSetupMaster = { p1, p2 -> viewModel.setupMasterPassphrase(p1, p2) },
            onUnlock = { p -> viewModel.unlockWithPassphrase(p) },
            onBiometricUnlock = onTriggerBiometricUnlock
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VaultDestination.DASHBOARD.route

    var openCryptoInDecryptMode by remember { mutableStateOf(false) }

    val connectedHardware by viewModel.connectedHardware.collectAsState()
    val mountedDrives by viewModel.mountedDrives.collectAsState()
    val activeDrive by viewModel.activeDrive.collectAsState()
    val breadcrumbs by viewModel.breadcrumbs.collectAsState()
    val explorerEntries by viewModel.filteredEntries.collectAsState()
    val selectedExplorerUris by viewModel.selectedExplorerUris.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val explorerFilter by viewModel.explorerFilter.collectAsState()
    val vaults by viewModel.vaults.collectAsState()
    val logs by viewModel.activityLogs.collectAsState()
    val stagingBytes by viewModel.stagingWorkspaceBytes.collectAsState()

    val encryptSources by viewModel.encryptSources.collectAsState()
    val encryptDestUri by viewModel.encryptDestinationUri.collectAsState()
    val decryptTarget by viewModel.decryptArchiveTarget.collectAsState()
    val decryptDestUri by viewModel.decryptDestinationUri.collectAsState()
    val recoveryEnvelopeUri by viewModel.recoveryEnvelopeUri.collectAsState()
    val lastEncResult by viewModel.lastEncryptionResult.collectAsState()
    val lastDecResult by viewModel.lastDecryptionResult.collectAsState()
    val lastVerifyResult by viewModel.lastVerificationResult.collectAsState()
    val inspectionResult by viewModel.inspectionResult.collectAsState()

    fun navigateTab(dest: VaultDestination) {
        if (currentRoute != dest.route) {
            navController.navigate(dest.route) {
                popUpTo(VaultDestination.DASHBOARD.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    VaultBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 86.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = CarbonElevated,
                        contentColor = InkPrimary
                    )
                }
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = VaultDestination.DASHBOARD.route
                ) {
                    composable(VaultDestination.DASHBOARD.route) {
                        DashboardScreen(
                            connectedHardware = connectedHardware,
                            mountedDrives = mountedDrives,
                            vaults = vaults,
                            recentLogs = logs,
                            onMountUsbClick = { viewModel.beginExternalPicker(); mountTreeLauncher.launch(null) },
                            onRefreshDrives = { viewModel.refreshUsbAndDrives() },
                            onSelectDrive = { drive ->
                                viewModel.selectActiveDrive(drive)
                                navigateTab(VaultDestination.EXPLORER)
                            },
                            onUnmountDrive = { viewModel.unmountDrive(it) },
                            onOpenEncrypt = {
                                openCryptoInDecryptMode = false
                                navigateTab(VaultDestination.CRYPTO)
                            },
                            onOpenDecrypt = {
                                openCryptoInDecryptMode = true
                                navigateTab(VaultDestination.CRYPTO)
                            },
                            onOpenVaults = { navigateTab(VaultDestination.VAULTS) },
                            onOpenHistory = { navController.navigate(ROUTE_HISTORY) },
                            onLockNow = { viewModel.lockVaultNow("Manual lock") }
                        )
                    }

                    composable(VaultDestination.EXPLORER.route) {
                        UsbExplorerScreen(
                            mountedDrives = mountedDrives,
                            activeDrive = activeDrive,
                            breadcrumbs = breadcrumbs,
                            entries = explorerEntries,
                            selectedUris = selectedExplorerUris,
                            searchQuery = searchQuery,
                            sortOption = sortOption,
                            filter = explorerFilter,
                            onMountUsb = { viewModel.beginExternalPicker(); mountTreeLauncher.launch(null) },
                            onSelectDrive = { viewModel.selectActiveDrive(it) },
                            onOpenDirectory = { viewModel.openDirectory(it) },
                            onNavigateBreadcrumb = { viewModel.navigateToBreadcrumb(it) },
                            onNavigateUp = { viewModel.navigateUpDirectory() },
                            onRefresh = { viewModel.refreshCurrentDirectory() },
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onSortChange = { viewModel.updateSortOption(it) },
                            onFilterChange = { viewModel.updateExplorerFilter(it) },
                            onToggleSelect = { viewModel.toggleExplorerSelection(it) },
                            onClearSelection = { viewModel.clearExplorerSelection() },
                            onCreateFolder = { viewModel.createFolderInCurrentDir(it) },
                            onRenameEntry = { entry, newName -> viewModel.renameExplorerEntry(entry, newName) },
                            onEncryptSelected = {
                                viewModel.stageSelectedExplorerItemsForEncryption()
                                openCryptoInDecryptMode = false
                                navigateTab(VaultDestination.CRYPTO)
                            },
                            onEncryptSingle = { entry ->
                                viewModel.stageSingleEntryForEncryption(entry)
                                openCryptoInDecryptMode = false
                                navigateTab(VaultDestination.CRYPTO)
                            },
                            onDecryptVault = { entry ->
                                viewModel.stageArchiveForDecryption(entry.uri, entry.name)
                                openCryptoInDecryptMode = true
                                navigateTab(VaultDestination.CRYPTO)
                            }
                        )
                    }

                    composable(VaultDestination.CRYPTO.route) {
                        CryptoStudioScreen(
                            initialModeDecrypt = openCryptoInDecryptMode,
                            settings = settings,
                            encryptSources = encryptSources,
                            encryptDestinationUri = encryptDestUri,
                            decryptTarget = decryptTarget,
                            decryptDestinationUri = decryptDestUri,
                            recoveryEnvelopeUri = recoveryEnvelopeUri,
                            lastEncryptionResult = lastEncResult,
                            lastDecryptionResult = lastDecResult,
                            onPickFilesToEncrypt = { viewModel.beginExternalPicker(); pickEncryptFilesLauncher.launch(arrayOf("*/*")) },
                            onPickFolderToEncrypt = { viewModel.beginExternalPicker(); pickEncryptFolderLauncher.launch(null) },
                            onRemoveEncryptSource = { viewModel.removeEncryptSource(it) },
                            onPickEncryptDestination = { viewModel.beginExternalPicker(); pickEncryptDestLauncher.launch(null) },
                            onPickArchiveToDecrypt = { viewModel.beginExternalPicker(); pickDecryptArchiveLauncher.launch(arrayOf("*/*")) },
                            onPickDecryptDestination = { viewModel.beginExternalPicker(); pickDecryptDestLauncher.launch(null) },
                            onPickRecoveryEnvelope = { viewModel.beginExternalPicker(); pickRecoveryEnvelopeLauncher.launch(arrayOf("*/*")) },
                            onStartEncrypt = { name, pass, lvl, hdr, solid, threads, verify, recKey ->
                                viewModel.runEncryption(name, pass, lvl, hdr, solid, threads, verify, recKey)
                            },
                            onStartDecryptPassword = { pass -> viewModel.runDecryption(pass) },
                            onStartDecryptRecovery = { key -> viewModel.runDecryptionWithRecoveryKey(key) },
                            onStartVerifyArchive = { uri, name, pass -> viewModel.verifyVaultArchive(uri, name, pass) },
                            onDismissEncryptionResult = { viewModel.dismissEncryptionResult() },
                            onDismissDecryptionResult = { viewModel.dismissDecryptionResult() }
                        )
                    }

                    composable(VaultDestination.VAULTS.route) {
                        VaultsScreen(
                            vaults = vaults,
                            verificationResult = lastVerifyResult,
                            inspectionResult = inspectionResult,
                            onScanDrive = { viewModel.scanActiveDriveForVaults() },
                            onOpenDecrypt = { vault ->
                                viewModel.stageArchiveForDecryption(Uri.parse(vault.archiveUri), vault.archiveName)
                                openCryptoInDecryptMode = true
                                navigateTab(VaultDestination.CRYPTO)
                            },
                            onVerifyVault = { uri, name, pass, id ->
                                viewModel.verifyVaultArchive(uri, name, pass, id)
                            },
                            onInspectVault = { uri, name, pass ->
                                viewModel.inspectVaultArchive(uri, name, pass)
                            },
                            onRemoveRecord = { viewModel.removeVaultRecord(it) },
                            onDismissVerification = { viewModel.dismissVerificationResult() },
                            onDismissInspection = { viewModel.dismissInspectionResult() }
                        )
                    }

                    composable(VaultDestination.SECURITY.route) {
                        SecuritySettingsScreen(
                            settings = settings,
                            stagingBytes = stagingBytes,
                            engineVersion = viewModel.engineVersionLabel,
                            onTimeoutChange = { viewModel.setAutoLockTimeout(it) },
                            onLockOnBackgroundChange = { viewModel.setLockOnBackground(it) },
                            onLockOnUsbDetachChange = { viewModel.setLockOnUsbDetach(it) },
                            onBiometricChange = { viewModel.setBiometricEnabled(it) },
                            onScreenshotBlockingChange = { viewModel.setScreenshotBlocking(it) },
                            onClipboardTimeoutChange = { viewModel.setClipboardClearSec(it) },
                            onChangeMasterPassphrase = { cur, next, cb ->
                                viewModel.changeMasterPassphrase(cur, next, cb)
                            },
                            onScrubTemp = { viewModel.scrubTempWorkspaceNow() },
                            onOpenHistory = { navController.navigate(ROUTE_HISTORY) },
                            onLockNow = { viewModel.lockVaultNow("Manual lock") }
                        )
                    }

                    composable(ROUTE_HISTORY) {
                        ActivityHistoryScreen(
                            logs = logs,
                            onBack = { navController.popBackStack() },
                            onClearHistory = { viewModel.clearHistory() }
                        )
                    }
                }

                if (currentRoute != ROUTE_HISTORY) {
                    FloatingCapsuleNavBar(
                        currentRoute = currentRoute,
                        onSelect = { navigateTab(it) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                ActiveOperationOverlay(
                    operation = activeOperation,
                    onCancel = { viewModel.cancelActiveOperation() }
                )
            }
        }
    }
}
