package com.usbvault.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.usbvault.app.core.usb.UsbBroadcastReceiver
import com.usbvault.app.ui.UsbVaultNavApp
import com.usbvault.app.ui.state.MainViewModel
import com.usbvault.app.ui.theme.UsbVaultTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory(application as UsbVaultApplication)
    }

    private var usbReceiver: UsbBroadcastReceiver? = null

    private val processObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            viewModel.onAppBackgrounded()
        }

        override fun onStart(owner: LifecycleOwner) {
            viewModel.onAppForegrounded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)

        val receiver = UsbBroadcastReceiver(
            onUsbAttached = { viewModel.onUsbHardwareAttached() },
            onUsbDetached = { viewModel.onUsbHardwareDetached() }
        )
        UsbBroadcastReceiver.register(this, receiver)
        usbReceiver = receiver

        lifecycleScope.launch {
            viewModel.settings.collectLatest { settings ->
                if (settings.screenshotBlocking) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        setContent {
            UsbVaultTheme {
                UsbVaultNavApp(
                    viewModel = viewModel,
                    canUseBiometrics = canAuthenticateWithBiometrics(),
                    onTriggerBiometricUnlock = { promptBiometricUnlock() }
                )
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        viewModel.recordUserActivity()
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
        usbReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    private fun canAuthenticateWithBiometrics(): Boolean {
        val manager = BiometricManager.from(this)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometricUnlock() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.unlockViaBiometric()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        viewModel.postBannerMessage("Biometric unlock unavailable: $errString")
                    }
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock USB Vault")
            .setSubtitle("Verify your identity to access USB encryption workspace")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(promptInfo)
    }
}
