package com.warungwmn.kasir.data.local

import androidx.room.TypeConverter

enum class PaymentMethod {
    CASH, TRANSFER, QRIS, OTHER
}

enum class PaymentStatus {
    PAID, UNPAID, PENDING, CANCELLED
}

class Converters {
    @TypeConverter
    fun toMethod(value: String): PaymentMethod =
        runCatching { PaymentMethod.valueOf(value) }.getOrDefault(PaymentMethod.CASH)

    @TypeConverter
    fun fromMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toStatus(value: String): PaymentStatus =
        runCatching { PaymentStatus.valueOf(value) }.getOrDefault(PaymentStatus.UNPAID)

    @TypeConverter
    fun fromStatus(value: PaymentStatus): String = value.name
}
