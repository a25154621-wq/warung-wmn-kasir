package com.warungwmn.kasir.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.warungwmn.kasir.data.local.ProductEntity
import com.warungwmn.kasir.data.local.TransactionEntity
import com.warungwmn.kasir.printer.PairedPrinter
import java.text.NumberFormat
import java.util.Locale

private fun rp(v: Long): String = "Rp" + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(v)

@Composable
fun KasirScreen(
    state: KasirUiState,
    qrisDrawableRes: Int,
    pairedPrinters: List<PairedPrinter>,
    showPrinterDialog: Boolean,
    onOpenPrinterDialog: () -> Unit,
    onDismissPrinterDialog: () -> Unit,
    onSelectPrinter: (PairedPrinter) -> Unit,
    onPayCash: (Long) -> Unit,
    onPayQris: () -> Unit,
    onConfirmQris: (String, String?) -> Unit,
    onDismissQris: () -> Unit,
    onSaveProduct: (String?, String, Long) -> Unit,
    onAddToCart: (ProductEntity) -> Unit,
    onAddMovement: (String, Long, String?) -> Unit,
    onPrintTrxId: (String) -> Unit
) {
    var cashInput by remember { mutableStateOf("50000") }
    var showClosing by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddProduct by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Warung WMN (${state.businessDate})", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenPrinterDialog, modifier = Modifier.weight(1f)) {
                Text(if (state.savedPrinterMac == null) "Pilih Printer" else "Printer OK")
            }
            OutlinedButton(onClick = { showAddProduct = true }, modifier = Modifier.weight(1f)) {
                Text("+ Produk")
            }
        }

        Card {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Tunai Lunas: ${rp(state.summary.cashPaid)}")
                Text("QRIS Lunas: ${rp(state.summary.qrisPaid)} | Pending: ${rp(state.summary.qrisPending)}")
                Text("Kas Laci: ${rp(state.expectedDrawerCash)}", style = MaterialTheme.typography.titleSmall)
            }
        }

        if (state.products.isNotEmpty()) {
            Text("Produk (tap untuk masuk keranjang)", style = MaterialTheme.typography.labelLarge)
            LazyColumn(Modifier.height(120.dp)) {
                items(state.products, key = { it.id }) { prod ->
                    ListItem(
                        headlineContent = { Text("${prod.name} — ${rp(prod.price)}") },
                        trailingContent = {
                            Row {
                                TextButton(onClick = { editingProduct = prod }) { Text("Edit") }
                                Button(onClick = { onAddToCart(prod) }) { Text("+") }
                            }
                        }
                    )
                }
            }
        }

        Text("Keranjang: ${rp(state.cartTotal)}", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = cashInput,
            onValueChange = { cashInput = it.filter(Char::isDigit) },
            label = { Text("Uang Tunai Diterima") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onPayCash(cashInput.toLongOrNull() ?: state.cartTotal) },
                enabled = state.cart.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("Bayar Tunai") }
            OutlinedButton(
                onClick = onPayQris,
                enabled = state.cart.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("QRIS Statis") }
        }

        OutlinedButton(onClick = { showClosing = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Rekap & Tutup Kas")
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(state.transactions, key = { it.id }) { trx: TransactionEntity ->
                ListItem(
                    headlineContent = { Text("${trx.invoiceNo} • ${rp(trx.totalAmount)}") },
                    supportingContent = { Text("${trx.paymentMethod.name} • ${trx.paymentStatus.name}") },
                    trailingContent = { TextButton(onClick = { onPrintTrxId(trx.id) }) { Text("Cetak") } }
                )
                HorizontalDivider()
            }
        }
    }

    if (showPrinterDialog) {
        PrinterPickerDialog(pairedPrinters, state.savedPrinterMac, onSelectPrinter, onDismissPrinterDialog)
    }

    if (showAddProduct || editingProduct != null) {
        ProductFormDialog(
            initial = editingProduct,
            onSave = onSaveProduct,
            onDismiss = { showAddProduct = false; editingProduct = null }
        )
    }

    state.pendingQrisTrx?.let { trx ->
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissQris,
            title = { Text("QRIS Statis — ${trx.invoiceNo}") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tagihan: ${rp(trx.totalAmount)}")
                    Image(painterResource(qrisDrawableRes), contentDescription = "QRIS Statis", modifier = Modifier.size(210.dp))
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Catatan mutasi") })
                }
            },
            confirmButton = { Button(onClick = { onConfirmQris(trx.id, ref) }) { Text("Sudah Masuk Mutasi") } },
            dismissButton = { TextButton(onClick = onDismissQris) { Text("Simpan Pending") } }
        )
    }

    if (showClosing) {
        var actualCash by remember { mutableStateOf(state.expectedDrawerCash.toString()) }
        var actualQris by remember { mutableStateOf(state.summary.qrisPaid.toString()) }
        var floatInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showClosing = false },
            title = { Text("Tutup Kas ${state.businessDate}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ekspektasi Kas Laci: ${rp(state.expectedDrawerCash)}")
                    OutlinedTextField(value = actualCash, onValueChange = { actualCash = it.filter(Char::isDigit) }, label = { Text("Uang Fisik Laci") })
                    Text("Selisih Tunai: ${rp((actualCash.toLongOrNull() ?: 0L) - state.expectedDrawerCash)}")
                    OutlinedTextField(value = actualQris, onValueChange = { actualQris = it.filter(Char::isDigit) }, label = { Text("Total Mutasi QRIS") })
                    Text("Selisih QRIS: ${rp((actualQris.toLongOrNull() ?: 0L) - state.summary.qrisPaid)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = floatInput, onValueChange = { floatInput = it.filter(Char::isDigit) }, label = { Text("Modal Awal") }, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            floatInput.toLongOrNull()?.let { onAddMovement("OPENING_FLOAT", it, "Modal awal") }
                            floatInput = ""
                        }) { Text("Set") }
                    }
                }
            },
            confirmButton = { Button(onClick = { showClosing = false }) { Text("Selesai") } }
        )
    }
}
