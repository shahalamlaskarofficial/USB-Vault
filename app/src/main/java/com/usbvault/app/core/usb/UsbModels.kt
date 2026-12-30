package com.usbvault.app.core.usb

import android.net.Uri

data class ConnectedUsbHardware(
    val deviceId: Int,
    val deviceName: String,
    val displayName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val isMassStorage: Boolean,
    val volumeUuid: String? = null,
    val volumeState: String? = null
)

data class MountedDrive(
    val treeUri: Uri,
    val displayName: String,
    val volumeLabel: String,
    val totalBytes: Long,
    val availableBytes: Long,
    val isRemovableUsb: Boolean,
    val isOnline: Boolean,
    val mountedAtMs: Long
) {
    val usedBytes: Long
        get() = (totalBytes - availableBytes).coerceAtLeast(0L)

    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class ExplorerEntry(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String,
    val relativePath: String
) {
    val isSevenZip: Boolean
        get() = !isDirectory && name.endsWith(".7z", ignoreCase = true)

    val isRecoveryEnvelope: Boolean
        get() = !isDirectory && name.endsWith(".uvkey", ignoreCase = true)

    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()
}

data class BreadcrumbNode(
    val uri: Uri,
    val label: String
)

enum class SortOption(val label: String) {
    NAME_ASC("Name (A-Z)"),
    NAME_DESC("Name (Z-A)"),
    SIZE_DESC("Largest First"),
    DATE_DESC("Newest First"),
    TYPE("Type")
}

enum class ExplorerFilter(val label: String) {
    ALL("All"),
    VAULTS("Encrypted .7z"),
    FOLDERS("Folders"),
    DOCUMENTS("Docs"),
    MEDIA("Media")
}
