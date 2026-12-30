package com.usbvault.app

import com.usbvault.app.core.crypto.PathSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PathSanitizerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun normalizesNestedCrossPlatformPath() {
        val cleaned = PathSanitizer.sanitizeRelativePath("docs\\2026/tax_report.pdf")
        assertEquals("docs/2026/tax_report.pdf", cleaned)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blocksZipSlipDotDotTraversal() {
        PathSanitizer.sanitizeRelativePath("../../etc/passwd")
    }

    @Test(expected = IllegalArgumentException::class)
    fun blocksWindowsDriveColonPrefix() {
        PathSanitizer.sanitizeRelativePath("C:/Windows/System32/cmd.exe")
    }

    @Test
    fun escapesWindowsReservedDeviceNames() {
        val cleaned = PathSanitizer.sanitizeRelativePath("folder/CON.txt")
        assertEquals("folder/_CON.txt", cleaned)
    }

    @Test
    fun resolveSafeChildStaysInsideRoot() {
        val root = tempFolder.newFolder("extract")
        val child = PathSanitizer.resolveSafeChild(root, "nested/data.bin")
        assertTrue(child.canonicalPath.startsWith(root.canonicalPath))
    }

    @Test
    fun sanitizeArchiveFileNameAppends7z() {
        assertEquals("My_Backup.7z", PathSanitizer.sanitizeArchiveFileName("My/Backup"))
        assertEquals("already.7z", PathSanitizer.sanitizeArchiveFileName("already.7z"))
    }
}
