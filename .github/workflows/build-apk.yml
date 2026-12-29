package com.warungwmn.kasir.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface KasirDao {
    @Insert
    suspend fun insertTransaction(trx: TransactionEntity)

    @Insert
    suspend fun insertItems(items: List<TransactionItemEntity>)

    @Transaction
    suspend fun saveSale(trx: TransactionEntity, items: List<TransactionItemEntity>) {
        insertTransaction(trx)
        insertItems(items)
    }

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransactionById(transactionId: String): TransactionEntity?

    @Query("SELECT * FROM transaction_items WHERE transactionId = :transactionId ORDER BY rowid ASC")
    suspend fun getItemsByTransactionId(transactionId: String): List<TransactionItemEntity>

    @Query(
        """
        UPDATE transactions
        SET paymentStatus = 'PAID', mutationRef = :ref
        WHERE id = :id AND paymentMethod = 'QRIS_STATIC'
        """
    )
    suspend fun markQrisPaid(id: String, ref: String?)

    @Insert
    suspend fun insertMovement(movement: CashDrawerMovementEntity)

    @Query("SELECT * FROM transactions WHERE businessDate = :businessDate ORDER BY createdAtIso DESC")
    fun observeTransactions(businessDate: String): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT
          COALESCE(SUM(CASE WHEN paymentMethod = 'CASH' AND paymentStatus = 'PAID' THEN totalAmount ELSE 0 END), 0) AS cashPaid,
          COALESCE(SUM(CASE WHEN paymentMethod = 'QRIS_STATIC' AND paymentStatus = 'PAID' THEN totalAmount ELSE 0 END), 0) AS qrisPaid,
          COALESCE(SUM(CASE WHEN paymentMethod = 'QRIS_STATIC' AND paymentStatus = 'PENDING_MUTATION' THEN totalAmount ELSE 0 END), 0) AS qrisPending,
          COALESCE(SUM(CASE WHEN paymentStatus = 'PAID' THEN totalAmount ELSE 0 END), 0) AS totalPaidRevenue
        FROM transactions
        WHERE businessDate = :businessDate AND paymentStatus != 'VOID'
        """
    )
    fun observeSummary(businessDate: String): Flow<DailySummaryRow>

    @Query("SELECT COALESCE(SUM(CASE WHEN movementType = 'OPENING_FLOAT' THEN amount ELSE 0 END), 0) FROM cash_drawer_movements WHERE businessDate = :businessDate")
    fun observeOpeningFloat(businessDate: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN movementType = 'CASH_IN' THEN amount ELSE 0 END), 0) FROM cash_drawer_movements WHERE businessDate = :businessDate")
    fun observeCashIn(businessDate: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN movementType = 'CASH_OUT' THEN amount ELSE 0 END), 0) FROM cash_drawer_movements WHERE businessDate = :businessDate")
    fun observeCashOut(businessDate: String): Flow<Long>

    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)
}
