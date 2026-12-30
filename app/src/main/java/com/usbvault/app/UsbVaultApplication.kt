package com.usbvault.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UsbVaultApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Defense-in-depth: scrub any residual staging artifacts from prior crashes on startup
        appScope.launch {
            container.vaultRepository.scrubAllStagingFiles("Startup workspace hygiene")
        }
    }
}
