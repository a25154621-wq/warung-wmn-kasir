package com.warungwmn.kasir.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice

data class PairedPrinter(
    val name: String,
    val macAddress: String
)

object BluetoothPrinterHelper {
    @SuppressLint("MissingPermission")
    fun getPairedDevices(adapter: BluetoothAdapter?): List<PairedPrinter> {
        if (adapter == null) return emptyList()
        return adapter.bondedDevices
            .orEmpty()
            .map { device: BluetoothDevice ->
                PairedPrinter(
                    name = device.name ?: "Printer Tanpa Nama",
                    macAddress = device.address
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
