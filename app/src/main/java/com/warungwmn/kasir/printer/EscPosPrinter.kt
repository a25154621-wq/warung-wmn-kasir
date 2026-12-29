package com.warungwmn.kasir.printer

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import com.warungwmn.kasir.data.local.PaymentMethod
import com.warungwmn.kasir.data.local.PaymentStatus
import java.io.OutputStream
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

object EscPosPrinter {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-0805F9B34FB")

    private fun rp(amount: Long): String {
        val nf = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        return "Rp" + nf.format(amount)
    }

    private fun padLine(left: String, right: String, width: Int = 32): String {
        val r = right.take(width)
        val maxLeft = (width - r.length - 1).coerceAtLeast(0)
        val l = left.take(maxLeft)
        val spaces = (width - l.length - r.length).coerceAtLeast(1)
        return l + " ".repeat(spaces) + r
    }

    fun buildReceipt(
        invoiceNo: String,
        dateLabel: String,
        items: List<Triple<String, Int, Long>>,
        total: Long,
        method: PaymentMethod,
        status: PaymentStatus,
        cashReceived: Long? = null,
        changeAmount: Long? = null
    ): ByteArray {
        val sb = StringBuilder()
        sb.append("\u001B@")
        sb.append("\u001Ba\u0001")
        sb.append("WARUNG WMN\n")
        sb.append("No: $invoiceNo\n")
        sb.append("$dateLabel\n")
        sb.append("\u001Ba\u0000")
        sb.append("--------------------------------\n")

        for ((name, qty, price) in items) {
            sb.append("$name\n")
            sb.append(padLine("${qty}x${rp(price)}", rp(qty * price)) + "\n")
        }

        sb.append("--------------------------------\n")
        sb.append(padLine("TOTAL", rp(total)) + "\n")
        sb.append(padLine("BAYAR", if (method == PaymentMethod.CASH) "TUNAI" else "QRIS STATIS") + "\n")

        when {
            method == PaymentMethod.CASH && cashReceived != null -> {
                sb.append(padLine("TUNAI", rp(cashReceived)) + "\n")
                sb.append(padLine("KEMBALI", rp(changeAmount ?: 0L)) + "\n")
            }
            method == PaymentMethod.QRIS_STATIC && status == PaymentStatus.PENDING_MUTATION -> {
                sb.append("Status: CEK MUTASI QRIS\n")
            }
            method == PaymentMethod.QRIS_STATIC -> {
                sb.append("Status: LUNAS (MUTASI OK)\n")
            }
        }

        sb.append("--------------------------------\n")
        sb.append("\u001Ba\u0001")
        sb.append("Terima kasih\n\n\n")
        return sb.toString().toByteArray(Charsets.ISO_8859_1)
    }

    fun printToMac(adapter: BluetoothAdapter, macAddress: String, payload: ByteArray) {
        val device = adapter.getRemoteDevice(macAddress)
        val socket: BluetoothSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        adapter.cancelDiscovery()
        socket.connect()
        socket.outputStream.use { out: OutputStream ->
            out.write(payload)
            out.flush()
        }
        socket.close()
    }
}
