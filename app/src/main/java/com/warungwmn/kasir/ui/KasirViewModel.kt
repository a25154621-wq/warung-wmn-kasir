package com.warungwmn.kasir.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.warungwmn.kasir.data.local.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class CartItem(val name: String, val qty: Int, val unitPrice: Long)

data class ReceiptData(
    val transaction: TransactionEntity,
    val items: List<Triple<String, Int, Long>>
)

data class KasirUiState(
    val businessDate: String = "",
    val cart: List<CartItem> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val summary: DailySummaryRow = DailySummaryRow(0, 0, 0, 0),
    val openingFloat: Long = 0,
    val cashIn: Long = 0,
    val cashOut: Long = 0,
    val transactions: List<TransactionEntity> = emptyList(),
    val pendingQrisTrx: TransactionEntity? = null,
    val savedPrinterMac: String? = null
) {
    val cartTotal: Long get() = cart.sumOf { it.qty * it.unitPrice }
    val expectedDrawerCash: Long get() = openingFloat + cashIn - cashOut + summary.cashPaid
}

class KasirViewModel(
    private val dao: KasirDao,
    initialPrinterMac: String?
) : ViewModel() {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val today = ZonedDateTime.now(zone).format(DateTimeFormatter.ISO_LOCAL_DATE)

    private val cartFlow = MutableStateFlow(
        listOf(CartItem("Kopi Susu WMN", 1, 10_000))
    )
    private val pendingQrisFlow = MutableStateFlow<TransactionEntity?>(null)
    private val printerMacFlow = MutableStateFlow(initialPrinterMac)

    private val cashFlow = combine(
        dao.observeSummary(today),
        dao.observeOpeningFloat(today),
        dao.observeCashIn(today),
        dao.observeCashOut(today)
    ) { summary, openFloat, cashIn, cashOut ->
        listOf(summary, openFloat, cashIn, cashOut)
    }

    val uiState: StateFlow<KasirUiState> = combine(
        cartFlow,
        dao.observeProducts(),
        cashFlow,
        dao.observeTransactions(today),
        pendingQrisFlow,
        printerMacFlow
    ) { cart, products, cashArr, trxList, pendingQris, mac ->
        val summary = cashArr[0] as DailySummaryRow
        val openFloat = cashArr[1] as Long
        val cashIn = cashArr[2] as Long
        val cashOut = cashArr[3] as Long
        KasirUiState(
            businessDate = today,
            cart = cart,
            products = products,
            summary = summary,
            openingFloat = openFloat,
            cashIn = cashIn,
            cashOut = cashOut,
            transactions = trxList,
            pendingQrisTrx = pendingQris,
            savedPrinterMac = mac
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KasirUiState(businessDate = today, savedPrinterMac = initialPrinterMac))

    fun addToCart(product: ProductEntity) {
        val list = cartFlow.value.toMutableList()
        val idx = list.indexOfFirst { it.name == product.name && it.unitPrice == product.price }
        if (idx >= 0) {
            val item = list[idx]
            list[idx] = item.copy(qty = item.qty + 1)
        } else {
            list.add(CartItem(product.name, 1, product.price))
        }
        cartFlow.value = list
    }

    fun saveProduct(id: String?, name: String, price: Long) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || price <= 0L) return
        viewModelScope.launch {
            dao.upsertProduct(
                ProductEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    name = cleanName,
                    price = price,
                    isActive = true
                )
            )
        }
    }

    fun selectPrinterMac(mac: String, saveToPrefs: (String) -> Unit) {
        saveToPrefs(mac)
        printerMacFlow.value = mac
    }

    fun checkout(method: PaymentMethod, cashReceived: Long? = null, onCreated: (TransactionEntity) -> Unit) {
        val currentCart = cartFlow.value
        if (currentCart.isEmpty()) return
        val total = currentCart.sumOf { it.qty * it.unitPrice }
        val now = ZonedDateTime.now(zone)
        val id = UUID.randomUUID().toString()
        val invoice = "WMN-${now.format(DateTimeFormatter.ofPattern("HHmmss"))}-${id.take(4).uppercase()}"

        val status = if (method == PaymentMethod.CASH) PaymentStatus.PAID else PaymentStatus.PENDING_MUTATION
        val change = if (method == PaymentMethod.CASH) ((cashReceived ?: total) - total).coerceAtLeast(0) else null

        val trx = TransactionEntity(
            id = id,
            invoiceNo = invoice,
            totalAmount = total,
            paymentMethod = method,
            paymentStatus = status,
            cashReceived = if (method == PaymentMethod.CASH) (cashReceived ?: total) else null,
            changeAmount = change,
            createdAtIso = now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            businessDate = today
        )
        val items = currentCart.map {
            TransactionItemEntity(
                id = UUID.randomUUID().toString(),
                transactionId = id,
                productName = it.name,
                qty = it.qty,
                unitPrice = it.unitPrice,
                lineTotal = it.qty * it.unitPrice
            )
        }

        viewModelScope.launch {
            dao.saveSale(trx, items)
            cartFlow.value = emptyList()
            if (method == PaymentMethod.QRIS_STATIC) {
                pendingQrisFlow.value = trx
            }
            onCreated(trx)
        }
    }

    suspend fun loadReceiptData(transactionId: String): ReceiptData? {
        val trx = dao.getTransactionById(transactionId) ?: return null
        val items = dao.getItemsByTransactionId(transactionId).map {
            Triple(it.productName, it.qty, it.unitPrice)
        }
        return ReceiptData(trx, items)
    }

    fun confirmQrisPaid(trxId: String, ref: String?) {
        viewModelScope.launch {
            dao.markQrisPaid(trxId, ref?.ifBlank { null })
            pendingQrisFlow.value = null
        }
    }

    fun dismissQrisDialog() {
        pendingQrisFlow.value = null
    }

    fun addDrawerMovement(type: String, amount: Long, note: String?) {
        if (amount <= 0) return
        viewModelScope.launch {
            dao.insertMovement(
                CashDrawerMovementEntity(
                    id = UUID.randomUUID().toString(),
                    businessDate = today,
                    movementType = type,
                    amount = amount,
                    note = note
                )
            )
        }
    }

    class Factory(private val dao: KasirDao, private val initialPrinterMac: String?) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return KasirViewModel(dao, initialPrinterMac) as T
        }
    }
}
