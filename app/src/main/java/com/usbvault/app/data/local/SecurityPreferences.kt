package com.usbvault.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.usbvault.app.core.crypto.CompressionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.securityDataStore by preferencesDataStore(name = "usb_vault_security_prefs")

data class SecuritySettingsState(
    val autoLockTimeoutSeconds: Int = 180,
    val lockOnBackground: Boolean = true,
    val lockOnUsbDetach: Boolean = true,
    val biometricEnabled: Boolean = true,
    val screenshotBlocking: Boolean = true,
    val clipboardClearSeconds: Int = 30,
    val defaultCompressionLevel: Int = CompressionLevel.NORMAL.level,
    val defaultEncryptHeaders: Boolean = true,
    val defaultSolidMode: Boolean = true,
    val defaultVerifyAfterEncrypt: Boolean = true,
    val defaultThreadCount: Int = 2,
    val secureWipePasses: Int = 2
)

class SecurityPreferences(private val context: Context) {
    private object Keys {
        val AUTO_LOCK_TIMEOUT = intPreferencesKey("auto_lock_timeout_sec")
        val LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
        val LOCK_ON_USB_DETACH = booleanPreferencesKey("lock_on_usb_detach")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val SCREENSHOT_BLOCKING = booleanPreferencesKey("screenshot_blocking")
        val CLIPBOARD_CLEAR_SEC = intPreferencesKey("clipboard_clear_sec")
        val DEFAULT_COMPRESSION = intPreferencesKey("default_compression")
        val DEFAULT_ENCRYPT_HEADERS = booleanPreferencesKey("default_encrypt_headers")
        val DEFAULT_SOLID_MODE = booleanPreferencesKey("default_solid_mode")
        val DEFAULT_VERIFY_AFTER = booleanPreferencesKey("default_verify_after")
        val DEFAULT_THREADS = intPreferencesKey("default_threads")
        val WIPE_PASSES = intPreferencesKey("wipe_passes")
    }

    val settingsFlow: Flow<SecuritySettingsState> = context.securityDataStore.data.map { prefs ->
        SecuritySettingsState(
            autoLockTimeoutSeconds = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: 180,
            lockOnBackground = prefs[Keys.LOCK_ON_BACKGROUND] ?: true,
            lockOnUsbDetach = prefs[Keys.LOCK_ON_USB_DETACH] ?: true,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            screenshotBlocking = prefs[Keys.SCREENSHOT_BLOCKING] ?: true,
            clipboardClearSeconds = prefs[Keys.CLIPBOARD_CLEAR_SEC] ?: 30,
            defaultCompressionLevel = prefs[Keys.DEFAULT_COMPRESSION] ?: CompressionLevel.NORMAL.level,
            defaultEncryptHeaders = prefs[Keys.DEFAULT_ENCRYPT_HEADERS] ?: true,
            defaultSolidMode = prefs[Keys.DEFAULT_SOLID_MODE] ?: true,
            defaultVerifyAfterEncrypt = prefs[Keys.DEFAULT_VERIFY_AFTER] ?: true,
            defaultThreadCount = prefs[Keys.DEFAULT_THREADS] ?: 2,
            secureWipePasses = prefs[Keys.WIPE_PASSES] ?: 2
        )
    }

    suspend fun setAutoLockTimeout(seconds: Int) = context.securityDataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT] = seconds }
    suspend fun setLockOnBackground(enabled: Boolean) = context.securityDataStore.edit { it[Keys.LOCK_ON_BACKGROUND] = enabled }
    suspend fun setLockOnUsbDetach(enabled: Boolean) = context.securityDataStore.edit { it[Keys.LOCK_ON_USB_DETACH] = enabled }
    suspend fun setBiometricEnabled(enabled: Boolean) = context.securityDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    suspend fun setScreenshotBlocking(enabled: Boolean) = context.securityDataStore.edit { it[Keys.SCREENSHOT_BLOCKING] = enabled }
    suspend fun setClipboardClearSeconds(seconds: Int) = context.securityDataStore.edit { it[Keys.CLIPBOARD_CLEAR_SEC] = seconds }
    suspend fun setDefaultCompression(level: Int) = context.securityDataStore.edit { it[Keys.DEFAULT_COMPRESSION] = level }
    suspend fun setDefaultEncryptHeaders(enabled: Boolean) = context.securityDataStore.edit { it[Keys.DEFAULT_ENCRYPT_HEADERS] = enabled }
    suspend fun setDefaultSolidMode(enabled: Boolean) = context.securityDataStore.edit { it[Keys.DEFAULT_SOLID_MODE] = enabled }
    suspend fun setDefaultVerifyAfter(enabled: Boolean) = context.securityDataStore.edit { it[Keys.DEFAULT_VERIFY_AFTER] = enabled }
    suspend fun setDefaultThreads(threads: Int) = context.securityDataStore.edit { it[Keys.DEFAULT_THREADS] = threads.coerceIn(1, 4) }
    suspend fun setWipePasses(passes: Int) = context.securityDataStore.edit { it[Keys.WIPE_PASSES] = passes.coerceIn(1, 3) }
}
