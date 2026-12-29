package com.warungwmn.kasir.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.warungwmn.kasir.printer.PairedPrinter

@Composable
fun PrinterPickerDialog(
    devices: List<PairedPrinter>,
    selectedMac: String?,
    onSelect: (PairedPrinter) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Printer Bluetooth 58mm") },
        text = {
            if (devices.isEmpty()) {
                Text("Tidak ada perangkat paired. Pair printer dulu di Bluetooth HP.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(devices, key = { it.macAddress }) { dev ->
                        val active = dev.macAddress.equals(selectedMac, ignoreCase = true)
                        ListItem(
                            headlineContent = { Text(dev.name) },
                            supportingContent = { Text(dev.macAddress) },
                            trailingContent = { if (active) Text("Aktif") },
                            modifier = Modifier.clickable { onSelect(dev) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
