package com.usbvault.app.core.usb

import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.usbvault.app.core.crypto.StagingItem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

class UsbDriveManager(private val context: Context) {

    companion object {
        private const val COPY_CHUNK_BYTES = 65_536
    }

    fun detectConnectedUsbHardware(): List<ConnectedUsbHardware> {
        val detected = mutableListOf<ConnectedUsbHardware>()
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        usbManager?.deviceList?.values?.forEach { device ->
            val isStorage = isMassStorageDevice(device)
            detected += ConnectedUsbHardware(
                deviceId = device.deviceId,
                deviceName = device.deviceName,
                displayName = buildDeviceDisplayName(device),
                vendorIdHex = "0x%04X".format(device.vendorId),
                productIdHex = "0x%04X".format(device.productId),
                isMassStorage = isStorage
            )
        }

        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        storageManager?.storageVolumes?.forEach { volume ->
            if (volume.isRemovable) {
                val desc = volume.getDescription(context) ?: "USB Storage"
                val uuid = volume.uuid
                val state = volume.state
                val existingIdx = detected.indexOfFirst { it.isMassStorage && it.volumeUuid == null }
                if (existingIdx >= 0) {
                    val prev = detected[existingIdx]
                    detected[existingIdx] = prev.copy(
                        displayName = if (desc.isNotBlank()) desc else prev.displayName,
                        volumeUuid = uuid,
                        volumeState = state
                    )
                } else {
                    detected += ConnectedUsbHardware(
                        deviceId = uuid?.hashCode() ?: desc.hashCode(),
                        deviceName = uuid ?: desc,
                        displayName = desc,
                        vendorIdHex = "USB-MSC",
                        productIdHex = state.uppercase(),
                        isMassStorage = true,
                        volumeUuid = uuid,
                        volumeState = state
                    )
                }
            }
        }
        return detected
    }

    fun persistTreePermission(treeUri: Uri): MountedDrive {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        return inspectMountedDrive(treeUri, System.currentTimeMillis())
    }

    fun releaseTreePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(treeUri, flags)
        }
    }

    fun getPersistedTreeUris(): List<Pair<Uri, Long>> {
        return runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
                .map { it.uri to it.persistedTime }
        }.getOrDefault(emptyList())
    }

    fun inspectMountedDrive(treeUri: Uri, mountedAtMs: Long): MountedDrive {
        val doc = DocumentFile.fromTreeUri(context, treeUri)
        val online = doc != null && doc.exists() && doc.canRead()
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        val isRemovable = !treeDocId.startsWith("primary:", ignoreCase = true)
        val volumePrefix = treeDocId.substringBefore(':', "USB").ifBlank { "USB" }
        val docNameClean = doc?.name?.trim()?.trimEnd(':')?.takeIf { it.isNotBlank() }
        val rawName = docNameClean ?: if (isRemovable) volumePrefix else "Internal Storage"

        val (totalBytes, freeBytes) = queryCapacity(isRemovable, volumePrefix)

        return MountedDrive(
            treeUri = treeUri,
            displayName = rawName,
            volumeLabel = if (isRemovable) "USB OTG • $volumePrefix" else "Local Storage",
            totalBytes = totalBytes,
            availableBytes = freeBytes,
            isRemovableUsb = isRemovable,
            isOnline = online,
            mountedAtMs = mountedAtMs
        )
    }

    fun listDirectory(
        directoryUri: Uri,
        baseRelativePath: String = ""
    ): List<ExplorerEntry> {
        val dir = resolveDocumentFile(directoryUri) ?: return emptyList()
        if (!dir.exists() || !dir.isDirectory) return emptyList()

        return dir.listFiles().mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            val relPath = if (baseRelativePath.isEmpty()) name else "$baseRelativePath/$name"
            ExplorerEntry(
                uri = child.uri,
                name = name,
                isDirectory = child.isDirectory,
                sizeBytes = if (child.isDirectory) 0L else child.length(),
                lastModifiedMs = child.lastModified(),
                mimeType = child.type ?: if (child.isDirectory) "vnd.android.document/directory" else "application/octet-stream",
                relativePath = relPath
            )
        }
    }

    fun createSubfolder(parentUri: Uri, folderName: String): DocumentFile? {
        val sanitized = folderName.trim().replace(Regex("[/\\:*?\"<>|]"), "_")
        if (sanitized.isEmpty()) return null
        val parent = resolveDocumentFile(parentUri) ?: return null
        return parent.createDirectory(sanitized)
    }

    fun renameEntry(entryUri: Uri, newName: String): Boolean {
        val sanitized = newName.trim().replace(Regex("[/\\:*?\"<>|]"), "_")
        if (sanitized.isEmpty()) return false
        val doc = resolveDocumentFile(entryUri) ?: return false
        return doc.renameTo(sanitized)
    }

    fun findVaultArchivesOnDrive(treeUri: Uri, maxDepth: Int = 4): List<ExplorerEntry> {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        if (!root.exists()) return emptyList()
        val found = mutableListOf<ExplorerEntry>()
        scanForVaults(root, "", 0, maxDepth, found)
        return found
    }

    private fun scanForVaults(
        dir: DocumentFile,
        prefix: String,
        depth: Int,
        maxDepth: Int,
        out: MutableList<ExplorerEntry>
    ) {
        if (depth > maxDepth) return
        dir.listFiles().forEach { child ->
            val name = child.name ?: return@forEach
            val rel = if (prefix.isEmpty()) name else "$prefix/$name"
            if (child.isDirectory) {
                scanForVaults(child, rel, depth + 1, maxDepth, out)
            } else if (name.endsWith(".7z", ignoreCase = true)) {
                out += ExplorerEntry(
                    uri = child.uri,
                    name = name,
                    isDirectory = false,
                    sizeBytes = child.length(),
                    lastModifiedMs = child.lastModified(),
                    mimeType = child.type ?: "application/x-7z-compressed",
                    relativePath = rel
                )
            }
        }
    }

    fun stageUrisForEncryption(
        sourceUris: List<Uri>,
        stagingDir: File,
        cancelFlag: AtomicBoolean,
        onCopyProgress: (copiedBytes: Long, currentName: String) -> Unit
    ): List<StagingItem> {
        stagingDir.mkdirs()
        val items = mutableListOf<StagingItem>()
        var copiedTotal = 0L

        for (uri in sourceUris) {
            if (cancelFlag.get()) throw CancellationException("Cancelled by user")
            val doc = resolveDocumentFile(uri) ?: continue
            val rootName = doc.name ?: "item_${System.currentTimeMillis()}"
            if (doc.isDirectory) {
                copiedTotal = stageDirectoryRecursive(
                    doc = doc,
                    relPath = rootName,
                    stagingDir = stagingDir,
                    items = items,
                    copiedSoFar = copiedTotal,
                    cancelFlag = cancelFlag,
                    onCopyProgress = onCopyProgress
                )
            } else {
                val destFile = File(stagingDir, rootName)
                destFile.parentFile?.mkdirs()
                copiedTotal = copyUriToFile(doc.uri, destFile, copiedTotal, rootName, cancelFlag, onCopyProgress)
                items += StagingItem(
                    file = destFile,
                    relativePath = rootName,
                    isDirectory = false,
                    sizeBytes = destFile.length(),
                    lastModifiedMs = doc.lastModified()
                )
            }
        }
        return items
    }

    private fun stageDirectoryRecursive(
        doc: DocumentFile,
        relPath: String,
        stagingDir: File,
        items: MutableList<StagingItem>,
        copiedSoFar: Long,
        cancelFlag: AtomicBoolean,
        onCopyProgress: (Long, String) -> Unit
    ): Long {
        if (cancelFlag.get()) throw CancellationException("Cancelled by user")
        var copied = copiedSoFar
        items += StagingItem(
            file = null,
            relativePath = relPath,
            isDirectory = true,
            sizeBytes = 0L,
            lastModifiedMs = doc.lastModified()
        )
        doc.listFiles().forEach { child ->
            if (cancelFlag.get()) throw CancellationException("Cancelled by user")
            val childName = child.name ?: return@forEach
            val childRel = "$relPath/$childName"
            if (child.isDirectory) {
                copied = stageDirectoryRecursive(
                    doc = child,
                    relPath = childRel,
                    stagingDir = stagingDir,
                    items = items,
                    copiedSoFar = copied,
                    cancelFlag = cancelFlag,
                    onCopyProgress = onCopyProgress
                )
            } else {
                val destFile = File(stagingDir, childRel)
                destFile.parentFile?.mkdirs()
                copied = copyUriToFile(child.uri, destFile, copied, childRel, cancelFlag, onCopyProgress)
                items += StagingItem(
                    file = destFile,
                    relativePath = childRel,
                    isDirectory = false,
                    sizeBytes = destFile.length(),
                    lastModifiedMs = child.lastModified()
                )
            }
        }
        return copied
    }

    fun copyUriToLocalFile(
        sourceUri: Uri,
        destFile: File,
        cancelFlag: AtomicBoolean,
        onProgress: (Long) -> Unit = {}
    ): Long {
        destFile.parentFile?.mkdirs()
        return copyUriToFile(sourceUri, destFile, 0L, destFile.name, cancelFlag) { copied, _ ->
            onProgress(copied)
        }
    }

    fun writeFileToSafDirectory(
        destinationDirUri: Uri,
        fileName: String,
        mimeType: String,
        sourceFile: File,
        cancelFlag: AtomicBoolean,
        onProgress: (Long) -> Unit = {}
    ): Uri {
        val dir = resolveDocumentFile(destinationDirUri)
            ?: throw IllegalStateException("Destination USB directory is not accessible.")

        var targetName = fileName
        var counter = 1
        while (dir.findFile(targetName) != null) {
            val dotIdx = fileName.lastIndexOf('.')
            targetName = if (dotIdx > 0) {
                "${fileName.substring(0, dotIdx)}_($counter)${fileName.substring(dotIdx)}"
            } else {
                "${fileName}_($counter)"
            }
            counter++
        }

        val created = dir.createFile(mimeType, targetName)
            ?: throw IllegalStateException("Could not create '$targetName' on USB drive. Verify write permission.")

        val outStream = context.contentResolver.openOutputStream(created.uri, "w")
            ?: throw IllegalStateException("Unable to open USB output stream for '$targetName'.")

        var written = 0L
        outStream.use { os ->
            FileInputStream(sourceFile).use { fis ->
                val buffer = ByteArray(COPY_CHUNK_BYTES)
                while (true) {
                    if (cancelFlag.get()) {
                        created.delete()
                        throw CancellationException("Cancelled by user")
                    }
                    val read = fis.read(buffer)
                    if (read <= 0) break
                    os.write(buffer, 0, read)
                    written += read
                    onProgress(written)
                }
                os.flush()
            }
        }
        return created.uri
    }

    fun writeTextFileToSafDirectory(
        destinationDirUri: Uri,
        fileName: String,
        mimeType: String,
        content: String
    ): Uri {
        val dir = resolveDocumentFile(destinationDirUri)
            ?: throw IllegalStateException("Destination folder is not accessible.")
        val created = dir.createFile(mimeType, fileName)
            ?: throw IllegalStateException("Unable to create '$fileName'.")
        context.contentResolver.openOutputStream(created.uri, "w")?.use { os ->
            os.write(content.toByteArray(Charsets.UTF_8))
            os.flush()
        } ?: throw IllegalStateException("Unable to write to '$fileName'.")
        return created.uri
    }

    fun copyLocalDirectoryToSaf(
        localRootDir: File,
        destinationDirUri: Uri,
        cancelFlag: AtomicBoolean,
        onProgress: (copiedBytes: Long, currentName: String) -> Unit
    ): Int {
        val targetRoot = resolveDocumentFile(destinationDirUri)
            ?: throw IllegalStateException("Destination USB folder is no longer accessible.")
        var filesWritten = 0
        var bytesWritten = 0L

        fun copyRecursive(srcDir: File, dstDoc: DocumentFile, relPrefix: String) {
            srcDir.listFiles()?.forEach { child ->
                if (cancelFlag.get()) throw CancellationException("Cancelled by user")
                val childRel = if (relPrefix.isEmpty()) child.name else "$relPrefix/${child.name}"
                if (child.isDirectory) {
                    val subDoc = dstDoc.findFile(child.name)?.takeIf { it.isDirectory }
                        ?: dstDoc.createDirectory(child.name)
                        ?: throw IllegalStateException("Could not create folder '${child.name}' on USB.")
                    copyRecursive(child, subDoc, childRel)
                } else {
                    val createdUri = writeFileToSafDirectory(
                        destinationDirUri = dstDoc.uri,
                        fileName = child.name,
                        mimeType = "application/octet-stream",
                        sourceFile = child,
                        cancelFlag = cancelFlag
                    ) { chunkBytes ->
                        onProgress(bytesWritten + chunkBytes, childRel)
                    }
                    if (createdUri != Uri.EMPTY) {
                        bytesWritten += child.length()
                        filesWritten++
                    }
                }
            }
        }

        copyRecursive(localRootDir, targetRoot, "")
        return filesWritten
    }

    fun readTextFromUri(uri: Uri): String {
        val input: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot read file from selected URI.")
        return input.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun resolveDocumentName(uri: Uri): String {
        return resolveDocumentFile(uri)?.name
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Selected Item"
    }

    fun resolveDocumentFile(uri: Uri): DocumentFile? {
        return try {
            if (DocumentsContract.isTreeUri(uri)) {
                DocumentFile.fromTreeUri(context, uri)
            } else {
                DocumentFile.fromSingleUri(context, uri)
            }
        } catch (_: Exception) {
            DocumentFile.fromSingleUri(context, uri)
        }
    }

    private fun copyUriToFile(
        sourceUri: Uri,
        destFile: File,
        startingBytes: Long,
        label: String,
        cancelFlag: AtomicBoolean,
        onCopyProgress: (Long, String) -> Unit
    ): Long {
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: throw IllegalStateException("Unable to open input stream for $label")
        var total = startingBytes
        input.use { ins ->
            FileOutputStream(destFile).use { fos ->
                val buffer = ByteArray(COPY_CHUNK_BYTES)
                while (true) {
                    if (cancelFlag.get()) throw CancellationException("Cancelled by user")
                    val read = ins.read(buffer)
                    if (read <= 0) break
                    fos.write(buffer, 0, read)
                    total += read
                    onCopyProgress(total, label)
                }
                fos.flush()
            }
        }
        return total
    }

    private fun queryCapacity(isRemovable: Boolean, volumePrefix: String): Pair<Long, Long> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.firstOrNull { vol ->
                (isRemovable && vol.isRemovable && (vol.uuid == null || vol.uuid.equals(volumePrefix, ignoreCase = true))) ||
                    (!isRemovable && vol.isPrimary)
            }?.directory?.let { dir ->
                return runCatching {
                    val stat = StatFs(dir.absolutePath)
                    stat.totalBytes to stat.availableBytes
                }.getOrDefault(0L to 0L)
            }
        }

        if (!isRemovable) {
            return runCatching {
                val stat = StatFs(context.filesDir.absolutePath)
                stat.totalBytes to stat.availableBytes
            }.getOrDefault(0L to 0L)
        }

        return runCatching {
            val mountPath = File("/storage/$volumePrefix")
            if (mountPath.exists() && mountPath.canRead()) {
                val stat = StatFs(mountPath.absolutePath)
                stat.totalBytes to stat.availableBytes
            } else {
                0L to 0L
            }
        }.getOrDefault(0L to 0L)
    }

    private fun isMassStorageDevice(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE) return true
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE) {
                return true
            }
        }
        return false
    }

    private fun buildDeviceDisplayName(device: UsbDevice): String {
        val mfg = device.manufacturerName?.trim().orEmpty()
        val prod = device.productName?.trim().orEmpty()
        return when {
            mfg.isNotEmpty() && prod.isNotEmpty() -> "$mfg $prod"
            prod.isNotEmpty() -> prod
            mfg.isNotEmpty() -> "$mfg USB Storage"
            else -> "USB Mass Storage (${device.deviceId})"
        }
    }
}
