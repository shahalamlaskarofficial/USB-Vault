package com.usbvault.app

import com.usbvault.app.core.crypto.SecureFileWiper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SecureFileWiperTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun wipesSingleFileAndDeletesIt() {
        val file = tempFolder.newFile("secret_staging.bin")
        file.writeBytes(ByteArray(4096) { 0x5A.toByte() })
        val wiped = SecureFileWiper.wipeFile(file, passes = 2)
        assertEquals(4096L, wiped)
        assertFalse(file.exists())
    }

    @Test
    fun wipesNestedStagingDirectoryContentsPreservingRoot() {
        val root = tempFolder.newFolder("workspace")
        val sub = File(root, "sub/deep").apply { mkdirs() }
        val f1 = File(root, "a.tmp").apply { writeText("sensitive A") }
        val f2 = File(sub, "b.tmp").apply { writeText("sensitive B") }

        val summary = SecureFileWiper.wipeDirectoryContents(root, deleteRoot = false)
        assertEquals(2, summary.filesWiped)
        assertTrue(summary.bytesWiped > 0L)
        assertTrue(root.exists())
        assertFalse(f1.exists())
        assertFalse(f2.exists())
        assertEquals(0L, SecureFileWiper.measureWorkspaceBytes(root))
    }
}
