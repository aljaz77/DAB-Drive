package app.dabdrive.ui

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Describes a device well enough to tell which dongle driver it needs. Needs no USB permission. */
fun describe(device: UsbDevice): String = buildString {
    append("ID %04x:%04x".format(device.vendorId, device.productId))
    append("\n${device.manufacturerName.orEmpty()} ${device.productName.orEmpty()}".trimEnd())
    append("\nDevice class ${device.deviceClass}")
    for (i in 0 until device.interfaceCount) {
        val itf = device.getInterface(i)
        append("\n  interface $i: class ${itf.interfaceClass}/${itf.interfaceSubclass}/${itf.interfaceProtocol}, endpoints:")
        for (e in 0 until itf.endpointCount) {
            val endpoint = itf.getEndpoint(e)
            append(" %02x(type %d, %d bytes)".format(endpoint.address, endpoint.type, endpoint.maxPacketSize))
        }
    }
}

@Composable
fun UsbScreen(back: () -> Unit) {
    val context = LocalContext.current
    fun read(): List<String> {
        val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        return manager?.deviceList?.values?.map(::describe).orEmpty()
    }
    var devices by remember { mutableStateOf(read()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 56.dp)) { Text("← Back") }
            Text("USB devices", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { devices = read() }) { Text("Refresh") }
        }
        Text("Plug in the DAB stick, press Refresh, and take a photo of this screen.")
        if (devices.isEmpty()) Text("No USB devices found.", Modifier.padding(top = 16.dp))
        SelectionContainer {
            Column {
                devices.forEach {
                    Text(it, Modifier.padding(top = 16.dp), fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
