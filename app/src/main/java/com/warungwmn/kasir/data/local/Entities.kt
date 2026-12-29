package com.warungwmn.kasir.data.local

import androidx.room.*

enum class PaymentMethod { CASH, QRIS_STATIC }
enum class PaymentStatus { PENDING_MUTATION, PAID, VOID }

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val invoiceNo: String,
    val totalAmount: Long,
    val paymentMethod: PaymentMethod,
    val paymentStatus: PaymentStatus,
    val cashReceived: Long? = null,
    val changeAmount: Long? = null,
    val mutationRef: String? = null,
    val createdAtIso: String,
    val businessDate: String
)

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId")]
)
data class TransactionItemEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val productName: String,
    val qty: Int,
    val unitPrice: Long,
    val lineTotal: Long
)

@Entity(tableName = "cash_drawer_movements")
data class CashDrawerMovementEntity(
    @PrimaryKey val id: String,
    val businessDate: String,
    val movementType: String,
    val amount: Long,
    val note: String? = null
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val price: Long,
    val isActive: Boolean = true
)

data class DailySummaryRow(
    val cashPaid: Long,
    val qrisPaid: Long,
    val qrisPending: Long,
    val totalPaidRevenue: Long
)
