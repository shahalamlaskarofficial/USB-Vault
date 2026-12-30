package com.usbvault.app.core.crypto

import java.security.SecureRandom
import kotlin.math.ln
import kotlin.math.max

enum class StrengthTier(val label: String, val score: Float) {
    EMPTY("Enter password", 0f),
    CRITICAL("Very Weak", 0.16f),
    WEAK("Weak", 0.35f),
    MODERATE("Moderate", 0.58f),
    STRONG("Strong", 0.82f),
    FORTRESS("Fortress", 1.0f)
}

data class PasswordAssessment(
    val tier: StrengthTier,
    val entropyBits: Double,
    val hasLower: Boolean,
    val hasUpper: Boolean,
    val hasDigits: Boolean,
    val hasSymbols: Boolean,
    val length: Int,
    val warnings: List<String>,
    val crackTimeEstimate: String
) {
    val meetsMinimumPolicy: Boolean
        get() = length >= 10 && entropyBits >= 50.0
}

object PasswordStrengthAnalyzer {
    private val secureRandom = SecureRandom()

    private const val LOWER = "abcdefghjkmnpqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{}?"

    private val COMMON_SEQUENCES = listOf(
        "password", "123456", "qwerty", "admin", "letmein", "welcome",
        "usbvault", "abcdef", "000000", "111111", "iloveyou", "secret"
    )

    private val WORDLIST = listOf(
        "cobalt", "cipher", "nebula", "quartz", "vector", "harbor", "zenith", "granite",
        "falcon", "prism", "summit", "voyage", "obsidian", "beacon", "timber", "aurora",
        "copper", "vertex", "canyon", "matrix", "solstice", "anchor", "glacier", "thunder",
        "velvet", "orbital", "compass", "eclipse", "kinetic", "horizon", "bastion", "silver",
        "meadow", "cascade", "sentinel", "phoenix", "dynamo", "crimson", "stratos", "tundra",
        "emerald", "mariner", "vanguard", "radiant", "mercury", "caliber", "delta", "monolith",
        "foundry", "saffron", "voyager", "boulder", "tempest", "citadel", "spectrum", "quantum"
    )

    fun analyze(password: CharArray): PasswordAssessment {
        if (password.isEmpty()) {
            return PasswordAssessment(
                tier = StrengthTier.EMPTY,
                entropyBits = 0.0,
                hasLower = false,
                hasUpper = false,
                hasDigits = false,
                hasSymbols = false,
                length = 0,
                warnings = listOf("Use at least 12 characters with mixed symbols or a 5-word passphrase."),
                crackTimeEstimate = "Instant"
            )
        }

        val hasLower = password.any { it in 'a'..'z' }
        val hasUpper = password.any { it in 'A'..'Z' }
        val hasDigits = password.any { it in '0'..'9' }
        val hasSymbols = password.any { !it.isLetterOrDigit() }

        var charsetSize = 0
        if (hasLower) charsetSize += 26
        if (hasUpper) charsetSize += 26
        if (hasDigits) charsetSize += 10
        if (hasSymbols) charsetSize += 32
        if (charsetSize == 0) charsetSize = 26

        val rawEntropy = password.size * (ln(charsetSize.toDouble()) / ln(2.0))
        val warnings = mutableListOf<String>()
        var penalty = 0.0

        val lowerStr = String(password).lowercase()
        if (COMMON_SEQUENCES.any { lowerStr.contains(it) }) {
            penalty += 24.0
            warnings += "Avoid dictionary words or predictable sequences."
        }

        val uniqueRatio = password.toSet().size.toDouble() / password.size.toDouble()
        if (password.size >= 6 && uniqueRatio < 0.45) {
            penalty += 18.0
            warnings += "Too many repeated characters."
        }

        var sequentialRuns = 0
        var runLen = 1
        for (i in 1 until password.size) {
            val diff = password[i].code - password[i - 1].code
            if (diff == 1 || diff == -1) {
                runLen++
                if (runLen == 4) sequentialRuns++
            } else {
                runLen = 1
            }
        }
        if (sequentialRuns > 0) {
            penalty += 12.0 * sequentialRuns
            warnings += "Contains keyboard or numeric sequences."
        }

        if (password.size < 10) {
            warnings += "Recommended minimum is 12+ characters for offline 7z protection."
        } else if (!hasSymbols && password.size < 16) {
            warnings += "Add symbols or extra length to resist offline GPU cracking."
        }

        val effectiveEntropy = max(0.0, rawEntropy - penalty)

        val tier = when {
            effectiveEntropy < 32.0 -> StrengthTier.CRITICAL
            effectiveEntropy < 50.0 -> StrengthTier.WEAK
            effectiveEntropy < 68.0 -> StrengthTier.MODERATE
            effectiveEntropy < 92.0 -> StrengthTier.STRONG
            else -> StrengthTier.FORTRESS
        }

        return PasswordAssessment(
            tier = tier,
            entropyBits = effectiveEntropy,
            hasLower = hasLower,
            hasUpper = hasUpper,
            hasDigits = hasDigits,
            hasSymbols = hasSymbols,
            length = password.size,
            warnings = warnings,
            crackTimeEstimate = estimateOffline7zCrackTime(effectiveEntropy)
        )
    }

    private fun estimateOffline7zCrackTime(entropyBits: Double): String {
        return when {
            entropyBits < 24 -> "Seconds"
            entropyBits < 36 -> "Minutes to hours"
            entropyBits < 48 -> "Days to weeks"
            entropyBits < 60 -> "Years"
            entropyBits < 75 -> "Centuries"
            entropyBits < 95 -> "Millennia+"
            else -> "Computationally infeasible"
        }
    }

    fun generateStrongPassword(length: Int = 20): String {
        val safeLen = length.coerceIn(14, 64)
        val all = LOWER + UPPER + DIGITS + SYMBOLS
        val chars = CharArray(safeLen)
        chars[0] = LOWER[secureRandom.nextInt(LOWER.length)]
        chars[1] = UPPER[secureRandom.nextInt(UPPER.length)]
        chars[2] = DIGITS[secureRandom.nextInt(DIGITS.length)]
        chars[3] = SYMBOLS[secureRandom.nextInt(SYMBOLS.length)]
        for (i in 4 until safeLen) {
            chars[i] = all[secureRandom.nextInt(all.length)]
        }
        for (i in chars.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        val result = String(chars)
        chars.fill('\u0000')
        return result
    }

    fun generatePassphrase(wordCount: Int = 5): String {
        val count = wordCount.coerceIn(4, 8)
        val parts = (0 until count).map {
            val w = WORDLIST[secureRandom.nextInt(WORDLIST.size)]
            if (it == 0) w.replaceFirstChar { c -> c.uppercase() } else w
        }
        val suffix = 100 + secureRandom.nextInt(900)
        return parts.joinToString("-") + "-$suffix"
    }
}
