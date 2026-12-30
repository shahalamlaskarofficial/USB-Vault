package com.usbvault.app

import com.usbvault.app.core.crypto.PasswordStrengthAnalyzer
import com.usbvault.app.core.crypto.StrengthTier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordStrengthAnalyzerTest {

    @Test
    fun emptyPasswordIsEmptyTier() {
        val result = PasswordStrengthAnalyzer.analyze(CharArray(0))
        assertTrue(result.tier == StrengthTier.EMPTY)
        assertFalse(result.meetsMinimumPolicy)
    }

    @Test
    fun weakCommonPasswordPenalized() {
        val result = PasswordStrengthAnalyzer.analyze("password123".toCharArray())
        assertTrue(result.tier == StrengthTier.CRITICAL || result.tier == StrengthTier.WEAK)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test
    fun generatedStrongPasswordMeetsPolicy() {
        val pwd = PasswordStrengthAnalyzer.generateStrongPassword(20)
        val result = PasswordStrengthAnalyzer.analyze(pwd.toCharArray())
        assertTrue(pwd.length == 20)
        assertTrue(result.meetsMinimumPolicy)
        assertTrue(result.tier == StrengthTier.STRONG || result.tier == StrengthTier.FORTRESS)
    }

    @Test
    fun generatedPassphraseIsHighEntropy() {
        val phrase = PasswordStrengthAnalyzer.generatePassphrase(5)
        val result = PasswordStrengthAnalyzer.analyze(phrase.toCharArray())
        assertTrue(result.entropyBits >= 80.0)
        assertTrue(result.meetsMinimumPolicy)
    }
}
