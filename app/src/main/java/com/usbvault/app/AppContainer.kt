package com.usbvault.app

import android.content.Context
import com.usbvault.app.core.crypto.MasterLockManager
import com.usbvault.app.core.usb.UsbDriveManager
import com.usbvault.app.data.local.SecurityPreferences
import com.usbvault.app.data.local.VaultDatabase
import com.usbvault.app.data.repository.VaultRepository

class AppContainer(context: Context) {
    val database: VaultDatabase = VaultDatabase.getInstance(context)
    val securityPreferences: SecurityPreferences = SecurityPreferences(context)
    val masterLockManager: MasterLockManager = MasterLockManager(context)
    val usbDriveManager: UsbDriveManager = UsbDriveManager(context)
    val vaultRepository: VaultRepository = VaultRepository(
        context = context,
        database = database,
        usbDriveManager = usbDriveManager
    )
}
