package com.usbvault.app.core.crypto

import net.sf.sevenzipjbinding.ArchiveFormat
import net.sf.sevenzipjbinding.ExtractAskMode
import net.sf.sevenzipjbinding.ExtractOperationResult
import net.sf.sevenzipjbinding.IArchiveExtractCallback
import net.sf.sevenzipjbinding.IArchiveOpenCallback
import net.sf.sevenzipjbinding.ICryptoGetTextPassword
import net.sf.sevenzipjbinding.IOutCreateArchive7z
import net.sf.sevenzipjbinding.IOutCreateCallback
import net.sf.sevenzipjbinding.IOutItem7z
import net.sf.sevenzipjbinding.ISequentialInStream
import net.sf.sevenzipjbinding.ISequentialOutStream
import net.sf.sevenzipjbinding.PropID
import net.sf.sevenzipjbinding.SevenZip
import net.sf.sevenzipjbinding.SevenZipException
import net.sf.sevenzipjbinding.impl.OutItemFactory
import net.sf.sevenzipjbinding.impl.RandomAccessFileInStream
import net.sf.sevenzipjbinding.impl.RandomAccessFileOutStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Arrays
import java.util.Date
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class CompressionLevel(val level: Int, val label: String, val subtitle: String) {
    STORE(0, "Store", "Fastest (0x)"),
    FASTEST(1, "Fastest", "Light LZMA2"),
    FAST(3, "Fast", "Quick ratio"),
    NORMAL(5, "Normal", "Balanced"),
    MAXIMUM(7, "Maximum", "High ratio"),
    ULTRA(9, "Ultra", "Max ratio")
}

data class EncryptionConfig(
    val compressionLevel: CompressionLevel = CompressionLevel.NORMAL,
    val encryptHeaders: Boolean = true,
    val solidMode: Boolean = true,
    val threadCount: Int = 2,
    val verifyAfterCreate: Boolean = true
)

data class StagingItem(
    val file: File?,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

data class ArchiveEntryInfo(
    val index: Int,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val packedSizeBytes: Long,
    val isEncrypted: Boolean,
    val lastModifiedMs: Long?,
    val crcHex: String?
)

data class ArchiveProbeInfo(
    val headersEncrypted: Boolean,
    val contentEncrypted: Boolean,
    val entryCount: Int,
    val totalUnpackedBytes: Long
)

data class ProgressSnapshot(
    val processedBytes: Long,
    val totalBytes: Long,
    val currentItemName: String,
    val itemsCompleted: Int,
    val totalItems: Int
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) 0f else (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class EncryptionOutcome(
    val archiveFile: File,
    val sha256: String,
    val itemCount: Int,
    val rawBytes: Long,
    val archiveBytes: Long,
    val verifiedOk: Boolean,
    val durationMs: Long
)

data class DecryptionOutcome(
    val extractedFilesCount: Int,
    val extractedBytes: Long,
    val durationMs: Long
)

data class VerificationOutcome(
    val valid: Boolean,
    val entriesChecked: Int,
    val failedEntries: List<String>,
    val archiveSha256: String,
    val durationMs: Long,
    val errorSummary: String?
)

object SevenZipEngine {
    private const val STREAM_CHUNK_BYTES = 65_536

    fun engineVersionLabel(): String {
        return try {
            val v = SevenZip.getSevenZipVersion()
            "7-Zip ${v.major}.${v.minor} (Native JNI)"
        } catch (_: Throwable) {
            "7-Zip Native Engine"
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_CHUNK_BYTES)
        FileInputStream(file).use { fis ->
            while (true) {
                val read = fis.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun probeArchive(archiveFile: File): ArchiveProbeInfo {
        RandomAccessFile(archiveFile, "r").use { raf ->
            val inStream = RandomAccessFileInStream(raf)
            return try {
                val openCallback = object : IArchiveOpenCallback {
                    override fun setTotal(files: Long?, bytes: Long?) {}
                    override fun setCompleted(files: Long?, bytes: Long?) {}
                }
                SevenZip.openInArchive(ArchiveFormat.SEVEN_ZIP, inStream, openCallback).use { archive ->
                    var anyEncrypted = false
                    var totalBytes = 0L
                    val count = archive.numberOfItems
                    for (i in 0 until count) {
                        val enc = (archive.getProperty(i, PropID.ENCRYPTED) as? Boolean) == true
                        if (enc) anyEncrypted = true
                        val size = (archive.getProperty(i, PropID.SIZE) as? Long) ?: 0L
                        totalBytes += size
                    }
                    ArchiveProbeInfo(
                        headersEncrypted = false,
                        contentEncrypted = anyEncrypted,
                        entryCount = count,
                        totalUnpackedBytes = totalBytes
                    )
                }
            } catch (e: SevenZipException) {
                val msg = buildExtendedMessage(e).lowercase()
                val isHeaderEncrypted = msg.contains("password") ||
                    msg.contains("encrypted") ||
                    msg.contains("cannot open") ||
                    msg.contains("headers")
                ArchiveProbeInfo(
                    headersEncrypted = isHeaderEncrypted,
                    contentEncrypted = isHeaderEncrypted,
                    entryCount = -1,
                    totalUnpackedBytes = 0L
                )
            }
        }
    }

    fun inspectArchiveEntries(
        archiveFile: File,
        password: CharArray
    ): List<ArchiveEntryInfo> {
        val secretCopy = password.copyOf()
        try {
            RandomAccessFile(archiveFile, "r").use { raf ->
                val inStream = RandomAccessFileInStream(raf)
                val openCallback = PasswordOpenCallback(secretCopy)
                SevenZip.openInArchive(ArchiveFormat.SEVEN_ZIP, inStream, openCallback).use { archive ->
                    val result = ArrayList<ArchiveEntryInfo>(archive.numberOfItems)
                    for (i in 0 until archive.numberOfItems) {
                        val path = (archive.getProperty(i, PropID.PATH) as? String) ?: "entry_$i"
                        val isDir = (archive.getProperty(i, PropID.IS_FOLDER) as? Boolean) == true
                        val size = (archive.getProperty(i, PropID.SIZE) as? Long) ?: 0L
                        val packed = (archive.getProperty(i, PropID.PACKED_SIZE) as? Long) ?: 0L
                        val encrypted = (archive.getProperty(i, PropID.ENCRYPTED) as? Boolean) == true
                        val modified = (archive.getProperty(i, PropID.LAST_MODIFICATION_TIME) as? Date)?.time
                        val crcInt = archive.getProperty(i, PropID.CRC) as? Int
                        val crcHex = crcInt?.let { "%08X".format(it) }
                        result += ArchiveEntryInfo(
                            index = i,
                            path = path,
                            isDirectory = isDir,
                            sizeBytes = size,
                            packedSizeBytes = packed,
                            isEncrypted = encrypted,
                            lastModifiedMs = modified,
                            crcHex = crcHex
                        )
                    }
                    return result
                }
            }
        } catch (e: SevenZipException) {
            throw mapSevenZipException(e, "Failed to open archive. Check password or file integrity.")
        } finally {
            Arrays.fill(secretCopy, '\u0000')
        }
    }

    fun createEncryptedArchive(
        items: List<StagingItem>,
        outputArchiveFile: File,
        password: CharArray,
        config: EncryptionConfig,
        cancelFlag: AtomicBoolean,
        onProgress: (ProgressSnapshot) -> Unit
    ): EncryptionOutcome {
        require(items.isNotEmpty()) { "Select at least one file or folder to encrypt." }
        require(password.isNotEmpty()) { "A password is required for AES-256 encryption." }

        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()
        val totalRawBytes = items.sumOf { if (it.isDirectory) 0L else it.sizeBytes }
        val openStreams = mutableListOf<Closeable>()
        val itemsCompleted = AtomicLong(0L)

        try {
            if (outputArchiveFile.exists()) outputArchiveFile.delete()
            outputArchiveFile.parentFile?.mkdirs()

            RandomAccessFile(outputArchiveFile, "rw").use { raf ->
                val outStream = RandomAccessFileOutStream(raf)
                val outArchive: IOutCreateArchive7z = SevenZip.openOutArchive7z()
                outArchive.use { archive ->
                    archive.setLevel(config.compressionLevel.level)
                    archive.setSolid(config.solidMode)
                    archive.setHeaderEncryption(config.encryptHeaders)
                    archive.setThreadCount(config.threadCount.coerceIn(1, 4))

                    val callback = object : IOutCreateCallback<IOutItem7z>, ICryptoGetTextPassword {
                        private var currentItemName: String = items.first().relativePath
                        private var reportedTotal: Long = totalRawBytes.coerceAtLeast(1L)
                        private var lastStream: FileInputStream? = null

                        override fun cryptoGetTextPassword(): String {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            return String(secretCopy)
                        }

                        override fun setOperationResult(operationResultOk: Boolean) {
                            runCatching { lastStream?.close() }
                            lastStream = null
                            if (!operationResultOk) {
                                throw SevenZipException("7-Zip failed while compressing $currentItemName")
                            }
                            itemsCompleted.incrementAndGet()
                        }

                        override fun setTotal(total: Long) {
                            if (total > 0L) reportedTotal = total
                        }

                        override fun setCompleted(complete: Long) {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            onProgress(
                                ProgressSnapshot(
                                    processedBytes = complete.coerceAtMost(reportedTotal),
                                    totalBytes = reportedTotal,
                                    currentItemName = currentItemName,
                                    itemsCompleted = itemsCompleted.get().toInt(),
                                    totalItems = items.size
                                )
                            )
                        }

                        override fun getItemInformation(
                            index: Int,
                            outItemFactory: OutItemFactory<IOutItem7z>
                        ): IOutItem7z {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            val src = items[index]
                            currentItemName = src.relativePath
                            val outItem = outItemFactory.createOutItem()
                            outItem.propertyPath = PathSanitizer.sanitizeRelativePath(src.relativePath)
                            outItem.propertyIsDir = src.isDirectory
                            if (!src.isDirectory) {
                                outItem.dataSize = src.sizeBytes
                            }
                            if (src.lastModifiedMs > 0L) {
                                outItem.propertyLastModificationTime = Date(src.lastModifiedMs)
                            }
                            return outItem
                        }

                        override fun getStream(index: Int): ISequentialInStream? {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            runCatching { lastStream?.close() }
                            lastStream = null

                            val src = items[index]
                            if (src.isDirectory || src.file == null) return null

                            val fis = FileInputStream(src.file)
                            lastStream = fis
                            openStreams += fis
                            return ChunkedSequentialInStream(fis, cancelFlag)
                        }
                    }

                    archive.createArchive(outStream, items.size, callback)
                }
            }

            if (cancelFlag.get()) throw CancellationException("Encryption cancelled by user")

            val verifiedOk = if (config.verifyAfterCreate) {
                val verifyResult = verifyArchiveIntegrity(
                    archiveFile = outputArchiveFile,
                    password = secretCopy,
                    cancelFlag = cancelFlag,
                    onProgress = {}
                )
                if (!verifyResult.valid) {
                    throw IllegalStateException(
                        verifyResult.errorSummary ?: "Post-encryption archive integrity verification failed."
                    )
                }
                true
            } else {
                false
            }

            val sha256 = computeSha256(outputArchiveFile)
            val duration = System.currentTimeMillis() - startedAt

            return EncryptionOutcome(
                archiveFile = outputArchiveFile,
                sha256 = sha256,
                itemCount = items.size,
                rawBytes = totalRawBytes,
                archiveBytes = outputArchiveFile.length(),
                verifiedOk = verifiedOk,
                durationMs = duration
            )
        } catch (e: CancellationException) {
            SecureFileWiper.wipeFile(outputArchiveFile)
            throw e
        } catch (e: SevenZipException) {
            SecureFileWiper.wipeFile(outputArchiveFile)
            if (cancelFlag.get()) throw CancellationException("Encryption cancelled by user")
            throw mapSevenZipException(e, "7-Zip encryption failed.")
        } finally {
            openStreams.forEach { runCatching { it.close() } }
            Arrays.fill(secretCopy, '\u0000')
        }
    }

    fun decryptArchive(
        archiveFile: File,
        destinationDir: File,
        password: CharArray,
        cancelFlag: AtomicBoolean,
        onProgress: (ProgressSnapshot) -> Unit
    ): DecryptionOutcome {
        require(archiveFile.exists()) { "Archive file not found." }
        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()
        destinationDir.mkdirs()

        try {
            RandomAccessFile(archiveFile, "r").use { raf ->
                val inStream = RandomAccessFileInStream(raf)
                val openCallback = PasswordOpenCallback(secretCopy)
                SevenZip.openInArchive(ArchiveFormat.SEVEN_ZIP, inStream, openCallback).use { archive ->
                    val totalItems = archive.numberOfItems
                    var totalExpectedBytes = 0L
                    for (i in 0 until totalItems) {
                        totalExpectedBytes += (archive.getProperty(i, PropID.SIZE) as? Long) ?: 0L
                    }

                    var extractedFiles = 0
                    var extractedBytes = 0L
                    var activeOutStream: FileOutputStream? = null
                    var activeItemPath = ""
                    var activeIsFolder = false
                    var itemsDone = 0
                    var lastResultError: String? = null

                    val extractCallback = object : IArchiveExtractCallback, ICryptoGetTextPassword {
                        private var reportedTotal = totalExpectedBytes.coerceAtLeast(1L)

                        override fun cryptoGetTextPassword(): String {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            return String(secretCopy)
                        }

                        override fun setTotal(total: Long) {
                            if (total > 0L) reportedTotal = total
                        }

                        override fun setCompleted(complete: Long) {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            onProgress(
                                ProgressSnapshot(
                                    processedBytes = complete.coerceAtMost(reportedTotal),
                                    totalBytes = reportedTotal,
                                    currentItemName = activeItemPath,
                                    itemsCompleted = itemsDone,
                                    totalItems = totalItems
                                )
                            )
                        }

                        override fun getStream(index: Int, extractAskMode: ExtractAskMode): ISequentialOutStream? {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            runCatching { activeOutStream?.close() }
                            activeOutStream = null

                            val rawPath = (archive.getProperty(index, PropID.PATH) as? String)
                                ?.takeIf { it.isNotBlank() }
                                ?: "item_$index"
                            activeItemPath = rawPath
                            activeIsFolder = (archive.getProperty(index, PropID.IS_FOLDER) as? Boolean) == true

                            if (extractAskMode != ExtractAskMode.EXTRACT) return null

                            val target = PathSanitizer.resolveSafeChild(destinationDir, rawPath)
                            if (activeIsFolder) {
                                target.mkdirs()
                                return null
                            }

                            target.parentFile?.mkdirs()
                            val fos = FileOutputStream(target)
                            activeOutStream = fos
                            return object : ISequentialOutStream {
                                override fun write(data: ByteArray): Int {
                                    if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                                    fos.write(data)
                                    extractedBytes += data.size
                                    return data.size
                                }
                            }
                        }

                        override fun prepareOperation(extractAskMode: ExtractAskMode) {}

                        override fun setOperationResult(extractOperationResult: ExtractOperationResult) {
                            runCatching { activeOutStream?.flush() }
                            runCatching { activeOutStream?.close() }
                            activeOutStream = null

                            if (extractOperationResult != ExtractOperationResult.OK) {
                                lastResultError = describeExtractResult(extractOperationResult, activeItemPath)
                                throw SevenZipException(lastResultError)
                            }
                            itemsDone++
                            if (!activeIsFolder) extractedFiles++
                        }
                    }

                    try {
                        archive.extract(null, false, extractCallback)
                    } finally {
                        runCatching { activeOutStream?.close() }
                    }

                    if (cancelFlag.get()) throw CancellationException("Decryption cancelled by user")
                    if (lastResultError != null) throw SecurityException(lastResultError)

                    return DecryptionOutcome(
                        extractedFilesCount = extractedFiles,
                        extractedBytes = extractedBytes,
                        durationMs = System.currentTimeMillis() - startedAt
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SevenZipException) {
            if (cancelFlag.get()) throw CancellationException("Decryption cancelled by user")
            throw mapSevenZipException(e, "Decryption failed. Incorrect password or corrupted archive.")
        } finally {
            Arrays.fill(secretCopy, '\u0000')
        }
    }

    fun verifyArchiveIntegrity(
        archiveFile: File,
        password: CharArray,
        cancelFlag: AtomicBoolean,
        onProgress: (ProgressSnapshot) -> Unit
    ): VerificationOutcome {
        require(archiveFile.exists()) { "Archive file not found." }
        val startedAt = System.currentTimeMillis()
        val secretCopy = password.copyOf()
        val sha256 = computeSha256(archiveFile)

        try {
            RandomAccessFile(archiveFile, "r").use { raf ->
                val inStream = RandomAccessFileInStream(raf)
                val openCallback = PasswordOpenCallback(secretCopy)
                SevenZip.openInArchive(ArchiveFormat.SEVEN_ZIP, inStream, openCallback).use { archive ->
                    val totalItems = archive.numberOfItems
                    var totalExpected = 0L
                    for (i in 0 until totalItems) {
                        totalExpected += (archive.getProperty(i, PropID.SIZE) as? Long) ?: 0L
                    }

                    val failedEntries = mutableListOf<String>()
                    var checked = 0
                    var currentPath = ""

                    val testCallback = object : IArchiveExtractCallback, ICryptoGetTextPassword {
                        private var reportedTotal = totalExpected.coerceAtLeast(1L)

                        override fun cryptoGetTextPassword(): String {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            return String(secretCopy)
                        }

                        override fun setTotal(total: Long) {
                            if (total > 0L) reportedTotal = total
                        }

                        override fun setCompleted(complete: Long) {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            onProgress(
                                ProgressSnapshot(
                                    processedBytes = complete.coerceAtMost(reportedTotal),
                                    totalBytes = reportedTotal,
                                    currentItemName = currentPath,
                                    itemsCompleted = checked,
                                    totalItems = totalItems
                                )
                            )
                        }

                        override fun getStream(index: Int, extractAskMode: ExtractAskMode): ISequentialOutStream? {
                            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
                            currentPath = (archive.getProperty(index, PropID.PATH) as? String) ?: "item_$index"
                            return null
                        }

                        override fun prepareOperation(extractAskMode: ExtractAskMode) {}

                        override fun setOperationResult(extractOperationResult: ExtractOperationResult) {
                            checked++
                            if (extractOperationResult != ExtractOperationResult.OK) {
                                failedEntries += describeExtractResult(extractOperationResult, currentPath)
                            }
                        }
                    }

                    archive.extract(null, true, testCallback)

                    if (cancelFlag.get()) throw CancellationException("Verification cancelled by user")

                    return VerificationOutcome(
                        valid = failedEntries.isEmpty() && checked == totalItems,
                        entriesChecked = checked,
                        failedEntries = failedEntries,
                        archiveSha256 = sha256,
                        durationMs = System.currentTimeMillis() - startedAt,
                        errorSummary = failedEntries.firstOrNull()
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SevenZipException) {
            if (cancelFlag.get()) throw CancellationException("Verification cancelled by user")
            val mapped = mapSevenZipException(e, "Wrong password or damaged archive header.")
            return VerificationOutcome(
                valid = false,
                entriesChecked = 0,
                failedEntries = listOf(mapped.message ?: "Verification error"),
                archiveSha256 = sha256,
                durationMs = System.currentTimeMillis() - startedAt,
                errorSummary = mapped.message
            )
        } finally {
            Arrays.fill(secretCopy, '\u0000')
        }
    }

    private class PasswordOpenCallback(
        private val passwordChars: CharArray
    ) : IArchiveOpenCallback, ICryptoGetTextPassword {
        override fun setTotal(files: Long?, bytes: Long?) {}
        override fun setCompleted(files: Long?, bytes: Long?) {}
        override fun cryptoGetTextPassword(): String = String(passwordChars)
    }

    private class ChunkedSequentialInStream(
        private val inputStream: FileInputStream,
        private val cancelFlag: AtomicBoolean
    ) : ISequentialInStream {
        override fun read(data: ByteArray): Int {
            if (cancelFlag.get()) throw SevenZipException("Cancelled by user")
            val maxRead = minOf(data.size, STREAM_CHUNK_BYTES)
            val bytesRead = inputStream.read(data, 0, maxRead)
            return if (bytesRead <= 0) 0 else bytesRead
        }

        override fun close() {
            runCatching { inputStream.close() }
        }
    }

    private fun describeExtractResult(result: ExtractOperationResult, itemPath: String): String {
        return when (result.name) {
            "WRONG_PASSWORD" -> "Incorrect password while decrypting '$itemPath'."
            "CRCERROR" -> "CRC-32 checksum mismatch on '$itemPath' (wrong password or corrupted data)."
            "DATAERROR" -> "Decryption or stream data error on '$itemPath' (wrong password or corrupted archive)."
            "UNSUPPORTEDMETHOD" -> "Unsupported compression method in '$itemPath'."
            else -> "Archive error (${result.name}) on '$itemPath'."
        }
    }

    private fun buildExtendedMessage(e: SevenZipException): String {
        val sb = StringBuilder()
        var current: Throwable? = e
        var depth = 0
        while (current != null && depth < 5) {
            current.message?.let {
                if (sb.isNotEmpty()) sb.append(" | ")
                sb.append(it)
            }
            current = current.cause
            depth++
        }
        return sb.toString()
    }

    private fun mapSevenZipException(e: SevenZipException, fallback: String): SecurityException {
        val raw = buildExtendedMessage(e)
        val lower = raw.lowercase()
        val friendly = when {
            lower.contains("wrong_password") || lower.contains("wrong password") ||
                lower.contains("crcerror") || lower.contains("dataerror") ||
                lower.contains("cannot open") || lower.contains("password") ->
                "Authentication failed: wrong password or corrupted encrypted header."
            lower.contains("out of memory") || lower.contains("0x8007000e") ->
                "Insufficient memory for this compression level. Try 'Normal', 'Fast', or 'Store' level."
            else -> "$fallback (${e.message ?: "7-Zip error"})"
        }
        return SecurityException(friendly, e)
    }
}
