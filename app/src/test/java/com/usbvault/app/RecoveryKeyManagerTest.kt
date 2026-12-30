package com.usbvault.app

import com.usbvault.app.core.crypto.RecoveryKeyManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryKeyManagerTest {

    @Test
    fun generatedRecoveryKeyPassesChecksumValidation() {
        val key = RecoveryKeyManager.generateRecoveryKey()
        assertTrue(key.startsWith("UVRK-"))
        assertTrue(RecoveryKeyManager.validateRecoveryKeyFormat(key))
    }

    @Test
    fun tamperedRecoveryKeyFailsChecksum() {
        val key = RecoveryKeyManager.generateRecoveryKey()
        val lastChar = key.last()
        val replacement = if (lastChar == '2') '3' else '2'
        val tampered = key.dropLast(1) + replacement
        assertFalse(RecoveryKeyManager.validateRecoveryKeyFormat(tampered))
    }

    @Test
    fun envelopeRoundTripRecoversExactPassword() {
        val secret = "Tr0ub4dor&3-UsbVault-2026!".toCharArray()
        val bundle = RecoveryKeyManager.createRecoveryBundle(
            archiveName = "finance_backup.7z",
            archiveSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            archivePassword = secret.copyOf()
        )
        val recovered = RecoveryKeyManager.recoverPassword(bundle.envelopeJson, bundle.recoveryKey)
        assertArrayEquals(secret, recovered)
    }

    @Test(expected = SecurityException::class)
    fun wrongRecoveryKeyRejectsEnvelope() {
        val bundle = RecoveryKeyManager.createRecoveryBundle(
            archiveName = "docs.7z",
            archiveSha256 = "abcdef",
            archivePassword = "SecretPassword123!".toCharArray()
        )
        val otherKey = RecoveryKeyManager.generateRecoveryKey()
        RecoveryKeyManager.recoverPassword(bundle.envelopeJson, otherKey)
    }
}
