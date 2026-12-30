package com.usbvault.app.core.crypto

import java.io.File

object PathSanitizer {
    private val WINDOWS_RESERVED = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )

    private val INVALID_SEGMENT_CHARS = Regex("[<>:\"|?*\u0000-\u001F]")
    private val INVALID_FILENAME_CHARS = Regex("[/\\<>:\"|?*\u0000-\u001F]")

    fun sanitizeRelativePath(rawPath: String): String {
        val normalized = rawPath
            .replace('\\', '/')
            .replace("\u0000", "")
            .trim()
            .trimStart('/')

        require(normalized.isNotEmpty()) { "Archive entry has an empty path." }

        val segments = normalized.split('/').filter { it.isNotEmpty() }
        require(segments.isNotEmpty()) { "Archive entry has no valid path segments." }

        val cleaned = segments.map { segment ->
            require(segment != "." && segment != "..") {
                "Blocked unsafe path traversal segment in archive entry: $rawPath"
            }
            require(!segment.contains(':')) {
                "Blocked drive/colon prefix in archive entry: $rawPath"
            }
            val safe = segment
                .replace(INVALID_SEGMENT_CHARS, "_")
                .trimEnd('.', ' ')
            require(safe.isNotEmpty()) { "Archive path segment reduced to empty: $rawPath" }
            val base = safe.substringBefore('.').uppercase()
            if (base in WINDOWS_RESERVED) "_$safe" else safe
        }

        return cleaned.joinToString("/")
    }

    fun resolveSafeChild(rootDir: File, rawEntryPath: String): File {
        val safeRelative = sanitizeRelativePath(rawEntryPath)
        val canonicalRoot = rootDir.canonicalFile
        val target = File(canonicalRoot, safeRelative).canonicalFile
        val rootPrefix = canonicalRoot.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        if (target.path != canonicalRoot.path && !target.path.startsWith(rootPrefix)) {
            throw SecurityException("Zip-Slip path traversal blocked: $rawEntryPath")
        }
        return target
    }

    fun sanitizeArchiveFileName(rawName: String): String {
        val stripped = rawName
            .replace(INVALID_FILENAME_CHARS, "_")
            .trim()
            .trim('.')
        val base = if (stripped.isBlank()) "USBVault_${System.currentTimeMillis()}" else stripped
        return if (base.endsWith(".7z", ignoreCase = true)) base else "$base.7z"
    }
}
