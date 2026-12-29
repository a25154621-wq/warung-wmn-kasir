package com.warungwmn.kasir

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import com.warungwmn.kasir.data.local.AppDatabase
import com.warungwmn.kasir.data.local.PaymentMethod
import com.warungwmn.kasir.data.prefs.PrinterPrefs
import com.warungwmn.kasir.printer.BluetoothPrinterHelper
import com.warungwmn.kasir.printer.EscPosPrinter
import com.warungwmn.kasir.printer.PairedPrinter
import com.warungwmn.kasir.ui.KasirScreen
import com.warungwmn.kasir.ui.KasirViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val db by lazy {
        Room.databaseBuilder(applicationContext, AppDatabase::class.java, "warung_wmn.db")
            .fallbackToDestructiveMigration()
            .build()
    }
    private val prefs by lazy { PrinterPrefs(this) }
    private val viewModel: KasirViewModel by viewModels {
        KasirViewModel.Factory(db.kasirDao(), prefs.printerMac)
    }

    private val btPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { openPrinterPicker() }

    private var pairedPrintersState by mutableStateOf<List<PairedPrinter>>(emptyList())
    private var showPrinterDialogState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val qrisRes = resources.getIdentifier("qris_warung_wmn", "drawable", packageName)
                .takeIf { it != 0 } ?: android.R.drawable.ic_menu_crop

            KasirScreen(
                state = state,
                qrisDrawableRes = qrisRes,
                pairedPrinters = pairedPrintersState,
                showPrinterDialog = showPrinterDialogState,
                onOpenPrinterDialog = { openPrinterPicker() },
                onDismissPrinterDialog = { showPrinterDialogState = false },
                onSelectPrinter = { dev ->
                    viewModel.selectPrinterMac(dev.macAddress) { prefs.printerMac = it }
                    showPrinterDialogState = false
                    Toast.makeText(this, "Printer aktif: ${dev.name}", Toast.LENGTH_SHORT).show()
                },
                onPayCash = { cash ->
                    viewModel.checkout(PaymentMethod.CASH, cash) { trx -> printReceiptById(trx.id) }
                },
                onPayQris = {
                    viewModel.checkout(PaymentMethod.QRIS_STATIC) { trx -> printReceiptById(trx.id) }
                },
                onConfirmQris = { id, ref -> viewModel.confirmQrisPaid(id, ref) },
                onDismissQris = { viewModel.dismissQrisDialog() },
                onSaveProduct = { id, name, price -> viewModel.saveProduct(id, name, price) },
                onAddToCart = { prod -> viewModel.addToCart(prod) },
                onAddMovement = { type, amt, note -> viewModel.addDrawerMovement(type, amt, note) },
                onPrintTrxId = { id -> printReceiptById(id) }
            )
        }
    }

    private fun hasBluetoothPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun openPrinterPicker() {
        if (!hasBluetoothPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            )
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        pairedPrintersState = BluetoothPrinterHelper.getPairedDevices(adapter)
        showPrinterDialogState = true
    }

    private fun printReceiptById(transactionId: String) {
        if (!hasBluetoothPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            )
            return
        }
        val mac = prefs.printerMac
        if (mac.isNullOrBlank()) {
            Toast.makeText(this, "Pilih printer 58mm dulu", Toast.LENGTH_SHORT).show()
            return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter ?: return

        lifecycleScope.launch {
            val receipt = withContext(Dispatchers.IO) { viewModel.loadReceiptData(transactionId) }
            if (receipt == null) return@launch
            val payload = EscPosPrinter.buildReceipt(
                invoiceNo = receipt.transaction.invoiceNo,
                dateLabel = receipt.transaction.businessDate,
                items = receipt.items,
                total = receipt.transaction.totalAmount,
                method = receipt.transaction.paymentMethod,
                status = receipt.transaction.paymentStatus,
                cashReceived = receipt.transaction.cashReceived,
                changeAmount = receipt.transaction.changeAmount
            )
            val res = withContext(Dispatchers.IO) {
                runCatching { EscPosPrinter.printToMac(adapter, mac, payload) }
            }
            res.onSuccess {
                Toast.makeText(this@MainActivity, "Struk tercetak", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(this@MainActivity, "Gagal cetak: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
