package com.usbvault.app.core.crypto

import java.io.File
import java.io.RandomAccessFile
import java.security.SecureRandom
import java.util.UUID

object SecureFileWiper {
    private const val BUFFER_SIZE = 65_536
    private val secureRandom = SecureRandom()

    data class ScrubSummary(
        val filesWiped: Int,
        val bytesWiped: Long
    )

    fun wipeFile(file: File, passes: Int = 2): Long {
        if (!file.exists() || !file.isFile) return 0L
        val length = file.length()
        if (length > 0L) {
            try {
                RandomAccessFile(file, "rw").use { raf ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    val totalPasses = passes.coerceIn(1, 3)
                    for (pass in 0 until totalPasses) {
                        raf.seek(0L)
                        var remaining = length
                        val useZeroPass = pass == totalPasses - 1
                        if (useZeroPass) buffer.fill(0)
                        while (remaining > 0L) {
                            val chunk = minOf(remaining, buffer.size.toLong()).toInt()
                            if (!useZeroPass) secureRandom.nextBytes(buffer)
                            raf.write(buffer, 0, chunk)
                            remaining -= chunk
                        }
                        raf.fd.sync()
                    }
                    raf.setLength(0L)
                    raf.fd.sync()
                }
            } catch (_: Exception) {
                // Best-effort overwrite before rename & unlink
            }
        }
        val obfuscated = File(file.parentFile, ".wiped_${UUID.randomUUID().toString().take(12)}")
        val target = if (file.renameTo(obfuscated)) obfuscated else file
        target.delete()
        return length
    }

    fun wipeDirectoryContents(directory: File, deleteRoot: Boolean = false): ScrubSummary {
        if (!directory.exists()) return ScrubSummary(0, 0L)
        var count = 0
        var bytes = 0L

        directory.walkBottomUp().forEach { node ->
            if (node == directory && !deleteRoot) return@forEach
            if (node.isFile) {
                bytes += wipeFile(node)
                count++
            } else if (node.isDirectory) {
                node.delete()
            }
        }
        return ScrubSummary(count, bytes)
    }

    fun measureWorkspaceBytes(directory: File): Long {
        if (!directory.exists()) return 0L
        return directory.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}
