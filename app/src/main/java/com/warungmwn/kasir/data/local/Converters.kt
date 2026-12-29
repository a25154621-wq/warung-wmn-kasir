package com.warungwmn.kasir.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter fun toMethod(v: String) = PaymentMethod.valueOf(v)
    @TypeConverter fun fromMethod(v: PaymentMethod) = v.name
    @TypeConverter fun toStatus(v: String) = PaymentStatus.valueOf(v)
    @TypeConverter fun fromStatus(v: PaymentStatus) = v.name
}
