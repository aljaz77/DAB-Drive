package app.dabdrive

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.jvspier.dabplay.AndroidDongle
import io.github.jvspier.dabplay.engine.DabEngine
import io.github.jvspier.dabplay.usbDongleKind

private const val ACTION_PERMISSION = "app.dabdrive.USB_PERMISSION"

/** Hands a plugged-in DAB stick to the engine once Android allows access to it. */
class UsbConnector(private val context: Context, private val engine: DabEngine) {
    private val usb = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    fun start() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val device = IntentCompat.getParcelableExtra(intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                when (intent.action) {
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> engine.detached(device?.deviceName)
                    ACTION_PERMISSION -> connect(askPermission = false)
                }
            }
        }
        val filter = IntentFilter(ACTION_PERMISSION).apply { addAction(UsbManager.ACTION_USB_DEVICE_DETACHED) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        connect(askPermission = false)
    }

    fun connect(askPermission: Boolean) {
        val manager = usb ?: return
        val device = manager.deviceList.values.firstOrNull { usbDongleKind(it) != null } ?: return
        if (manager.hasPermission(device)) {
            engine.attach(AndroidDongle(manager, device))
        } else if (askPermission) {
            val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val intent = Intent(ACTION_PERMISSION).setPackage(context.packageName)
            manager.requestPermission(device, PendingIntent.getBroadcast(context, 0, intent, flags))
        }
    }
}
