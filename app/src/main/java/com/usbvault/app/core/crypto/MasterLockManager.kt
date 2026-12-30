package com.usbvault.app.core.crypto

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class MasterLockManager(
    context: Context,
    private val keystoreManager: KeystoreManager = KeystoreManager()
) {
    companion object {
        private const val LOCK_STATE_FILE = "vault_master_lock.sec"
        private const val KDF_ALGO = "PBKDF2WithHmacSHA256"
        private const val ITERATIONS = 210_000
        private const val SALT_LEN = 32
        private const val HASH_BITS = 256

        fun computeBackoffDurationMs(failedAttempts: Int): Long = when {
            failedAttempts < 3 -> 0L
            failedAttempts == 3 -> 5_000L
            failedAttempts == 4 -> 15_000L
            failedAttempts == 5 -> 60_000L
            failedAttempts == 6 -> 180_000L
            else -> 300_000L
        }
    }

    private val stateFile = File(context.noBackupFilesDir, LOCK_STATE_FILE)
    private val secureRandom = SecureRandom()

    data class LockStatus(
        val isConfigured: Boolean,
        val failedAttempts: Int,
        val lockoutUntilMs: Long
    ) {
        fun remainingLockoutMs(nowMs: Long = System.currentTimeMillis()): Long =
            (lockoutUntilMs - nowMs).coerceAtLeast(0L)
    }

    sealed class VerifyResult {
        data object Success : VerifyResult()
        data class LockedOut(val remainingMs: Long, val failedAttempts: Int) : VerifyResult()
        data class InvalidCredentials(val failedAttempts: Int, val nextLockoutMs: Long) : VerifyResult()
    }

    fun isMasterLockConfigured(): Boolean = stateFile.exists()

    fun getLockStatus(): LockStatus {
        val json = readDecryptedState() ?: return LockStatus(false, 0, 0L)
        return LockStatus(
            isConfigured = true,
            failedAttempts = json.optInt("failedAttempts", 0),
            lockoutUntilMs = json.optLong("lockoutUntilMs", 0L)
        )
    }

    fun setupMasterPassphrase(passphrase: CharArray) {
        require(passphrase.size >= 6) { "Master passphrase must be at least 6 characters." }
        val salt = ByteArray(SALT_LEN).also { secureRandom.nextBytes(it) }
        val hash = deriveHash(passphrase, salt, ITERATIONS)
        try {
            val payload = JSONObject().apply {
                put("v", 1)
                put("iterations", ITERATIONS)
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("hash", Base64.encodeToString(hash, Base64.NO_WRAP))
                put("failedAttempts", 0)
                put("lockoutUntilMs", 0L)
                put("updatedAt", System.currentTimeMillis())
            }
            writeEncryptedState(payload)
        } finally {
            Arrays.fill(hash, 0.toByte())
        }
    }

    fun verifyMasterPassphrase(passphrase: CharArray): VerifyResult {
        val now = System.currentTimeMillis()
        val state = readDecryptedState() ?: return VerifyResult.InvalidCredentials(0, 0L)
        val failed = state.optInt("failedAttempts", 0)
        val lockoutUntil = state.optLong("lockoutUntilMs", 0L)

        if (now < lockoutUntil) {
            return VerifyResult.LockedOut(lockoutUntil - now, failed)
        }

        val iterations = state.getInt("iterations")
        val salt = Base64.decode(state.getString("salt"), Base64.NO_WRAP)
        val expectedHash = Base64.decode(state.getString("hash"), Base64.NO_WRAP)
        val candidateHash = deriveHash(passphrase, salt, iterations)

        return try {
            if (MessageDigest.isEqual(expectedHash, candidateHash)) {
                state.put("failedAttempts", 0)
                state.put("lockoutUntilMs", 0L)
                writeEncryptedState(state)
                VerifyResult.Success
            } else {
                val nextFailed = failed + 1
                val backoff = computeBackoffDurationMs(nextFailed)
                state.put("failedAttempts", nextFailed)
                state.put("lockoutUntilMs", if (backoff > 0) now + backoff else 0L)
                writeEncryptedState(state)
                VerifyResult.InvalidCredentials(nextFailed, backoff)
            }
        } finally {
            Arrays.fill(expectedHash, 0.toByte())
            Arrays.fill(candidateHash, 0.toByte())
        }
    }

    fun changeMasterPassphrase(currentPassphrase: CharArray, newPassphrase: CharArray): VerifyResult {
        val check = verifyMasterPassphrase(currentPassphrase)
        if (check is VerifyResult.Success) {
            setupMasterPassphrase(newPassphrase)
        }
        return check
    }

    private fun deriveHash(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, HASH_BITS)
        val factory = SecretKeyFactory.getInstance(KDF_ALGO)
        val encoded = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return encoded
    }

    private fun writeEncryptedState(json: JSONObject) {
        val plain = json.toString().toByteArray(Charsets.UTF_8)
        try {
            val encrypted = keystoreManager.encryptToBase64(plain)
            val tmp = File(stateFile.parentFile, "$LOCK_STATE_FILE.tmp")
            tmp.writeText(encrypted, Charsets.UTF_8)
            if (!tmp.renameTo(stateFile)) {
                stateFile.writeText(encrypted, Charsets.UTF_8)
                tmp.delete()
            }
        } finally {
            Arrays.fill(plain, 0.toByte())
        }
    }

    private fun readDecryptedState(): JSONObject? {
        if (!stateFile.exists()) return null
        return try {
            val encrypted = stateFile.readText(Charsets.UTF_8)
            val plain = keystoreManager.decryptFromBase64(encrypted)
            try {
                JSONObject(String(plain, Charsets.UTF_8))
            } finally {
                Arrays.fill(plain, 0.toByte())
            }
        } catch (_: Exception) {
            null
        }
    }
}
