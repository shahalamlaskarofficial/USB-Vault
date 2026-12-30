package com.usbvault.app.core.usb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Build

class UsbBroadcastReceiver(
    private val onUsbAttached: () -> Unit,
    private val onUsbDetached: () -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            UsbManager.ACTION_USB_DEVICE_ATTACHED,
            Intent.ACTION_MEDIA_MOUNTED -> onUsbAttached()

            UsbManager.ACTION_USB_DEVICE_DETACHED,
            Intent.ACTION_MEDIA_EJECT,
            Intent.ACTION_MEDIA_UNMOUNTED,
            Intent.ACTION_MEDIA_REMOVED -> onUsbDetached()
        }
    }

    companion object {
        fun register(context: Context, receiver: UsbBroadcastReceiver) {
            val usbFilter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            val mediaFilter = IntentFilter().apply {
                addAction(Intent.ACTION_MEDIA_MOUNTED)
                addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(Intent.ACTION_MEDIA_EJECT)
                addAction(Intent.ACTION_MEDIA_REMOVED)
                addDataScheme("file")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, usbFilter, Context.RECEIVER_NOT_EXPORTED)
                context.registerReceiver(receiver, mediaFilter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(receiver, usbFilter)
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(receiver, mediaFilter)
            }
        }
    }
}
