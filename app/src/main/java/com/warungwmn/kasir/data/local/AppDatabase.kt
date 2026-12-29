package com.warungwmn.kasir.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TransactionEntity::class,
        TransactionItemEntity::class,
        CashDrawerMovementEntity::class,
        ProductEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun kasirDao(): KasirDao
}
