package com.usbvault.app.core.crypto

import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object RecoveryKeyManager {
    private const val PREFIX = "UVRK"
    private const val ENVELOPE_VERSION = 1
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val KDF_ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val secureRandom = SecureRandom()

    data class RecoveryBundle(
        val recoveryKey: String,
        val keyFingerprint: String,
        val envelopeJson: String
    )

    fun generateRecoveryKey(): String {
        val raw = ByteArray(20)
        secureRandom.nextBytes(raw)
        val encodedBody = encodeBase32(raw)
        val checksum = computeChecksum(encodedBody)
        Arrays.fill(raw, 0.toByte())
        val groups = (encodedBody + checksum).chunked(4)
        return "$PREFIX-" + groups.joinToString("-")
    }

    fun normalizeKey(input: String): String {
        return input.trim()
            .uppercase()
            .replace(" ", "")
            .replace("_", "-")
    }

    fun validateRecoveryKeyFormat(input: String): Boolean {
        val normalized = normalizeKey(input)
        if (!normalized.startsWith("$PREFIX-")) return false
        val stripped = normalized.removePrefix("$PREFIX-").replace("-", "")
        if (stripped.length != 36) return false
        if (stripped.any { it !in ALPHABET }) return false
        val body = stripped.substring(0, 32)
        val providedCheck = stripped.substring(32, 36)
        return MessageDigest.isEqual(
            providedCheck.toByteArray(Charsets.UTF_8),
            computeChecksum(body).toByteArray(Charsets.UTF_8)
        )
    }

    fun fingerprint(recoveryKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizeKey(recoveryKey).toByteArray(Charsets.UTF_8))
        return digest.take(6).joinToString("") { "%02X".format(it) }
    }

    fun createRecoveryBundle(
        archiveName: String,
        archiveSha256: String,
        archivePassword: CharArray
    ): RecoveryBundle {
        val recoveryKey = generateRecoveryKey()
        val envelope = createEnvelopeForKey(
            recoveryKey = recoveryKey,
            archiveName = archiveName,
            archiveSha256 = archiveSha256,
            archivePassword = archivePassword
        )
        return RecoveryBundle(
            recoveryKey = recoveryKey,
            keyFingerprint = fingerprint(recoveryKey),
            envelopeJson = envelope
        )
    }

    fun createEnvelopeForKey(
        recoveryKey: String,
        archiveName: String,
        archiveSha256: String,
        archivePassword: CharArray
    ): String {
        require(validateRecoveryKeyFormat(recoveryKey)) { "Invalid recovery key format" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyChars = normalizeKey(recoveryKey).toCharArray()
        val derivedKey = deriveAesKey(keyChars, salt, KDF_ITERATIONS)
        val passwordBytes = String(archivePassword).toByteArray(Charsets.UTF_8)

        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val aad = "USBVAULT-UVKEY-V$ENVELOPE_VERSION|$archiveName".toByteArray(Charsets.UTF_8)
            cipher.init(Cipher.ENCRYPT_MODE, derivedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(passwordBytes)

            val json = JSONObject().apply {
                put("format", "USB_VAULT_RECOVERY_ENVELOPE")
                put("version", ENVELOPE_VERSION)
                put("archiveName", archiveName)
                put("archiveSha256", archiveSha256)
                put("kdf", KDF_ALGORITHM)
                put("iterations", KDF_ITERATIONS)
                put("keyFingerprint", fingerprint(recoveryKey))
                put("salt", Base64.getEncoder().encodeToString(salt))
                put("iv", Base64.getEncoder().encodeToString(iv))
                put("ciphertext", Base64.getEncoder().encodeToString(ciphertext))
                put("createdAtEpochMs", System.currentTimeMillis())
            }
            return json.toString(2)
        } finally {
            Arrays.fill(keyChars, '\u0000')
            Arrays.fill(passwordBytes, 0.toByte())
            Arrays.fill(derivedKey.encoded, 0.toByte())
        }
    }

    fun recoverPassword(envelopeJson: String, recoveryKeyInput: String): CharArray {
        val normalized = normalizeKey(recoveryKeyInput)
        require(validateRecoveryKeyFormat(normalized)) {
            "Recovery key checksum failed. Verify all characters and dashes."
        }

        val json = JSONObject(envelopeJson)
        val version = json.optInt("version", -1)
        require(version == ENVELOPE_VERSION) { "Unsupported recovery envelope version: $version" }

        val archiveName = json.getString("archiveName")
        val iterations = json.getInt("iterations")
        val salt = Base64.getDecoder().decode(json.getString("salt"))
        val iv = Base64.getDecoder().decode(json.getString("iv"))
        val ciphertext = Base64.getDecoder().decode(json.getString("ciphertext"))

        val keyChars = normalized.toCharArray()
        val derivedKey = deriveAesKey(keyChars, salt, iterations)
        var plainBytes: ByteArray? = null

        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val aad = "USBVAULT-UVKEY-V$version|$archiveName".toByteArray(Charsets.UTF_8)
            cipher.init(Cipher.DECRYPT_MODE, derivedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            plainBytes = cipher.doFinal(ciphertext)
            return String(plainBytes, Charsets.UTF_8).toCharArray()
        } catch (e: Exception) {
            throw SecurityException("Recovery key did not match this vault envelope or envelope was tampered.", e)
        } finally {
            Arrays.fill(keyChars, '\u0000')
            plainBytes?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun formatPrintableRecoverySheet(
        archiveName: String,
        archiveSha256: String,
        recoveryKey: String,
        fingerprint: String
    ): String = buildString {
        appendLine("============================================================")
        appendLine("              USB VAULT - OFFLINE RECOVERY KEY              ")
        appendLine("============================================================")
        appendLine("Archive Name   : $archiveName")
        appendLine("Archive SHA-256: $archiveSha256")
        appendLine("Key Fingerprint: $fingerprint")
        appendLine()
        appendLine("RECOVERY KEY:")
        appendLine("  $recoveryKey")
        appendLine()
        appendLine("1. Store this key offline (paper or hardware password manager).")
        appendLine("2. Keep the companion .uvkey envelope beside your .7z archive.")
        appendLine("3. Never save this key unencrypted on the same USB drive.")
        appendLine("============================================================")
    }

    private fun deriveAesKey(chars: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encodeBase32(data: ByteArray): String {
        val sb = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                sb.append(ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            sb.append(ALPHABET[index])
        }
        return sb.toString()
    }

    private fun computeChecksum(body: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest("UVRK:$body".toByteArray(Charsets.UTF_8))
        return buildString(4) {
            for (i in 0 until 4) {
                append(ALPHABET[(hash[i].toInt() and 0xFF) % ALPHABET.length])
            }
        }
    }
}
