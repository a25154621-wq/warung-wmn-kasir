package com.warungwmn.kasir.data.prefs

import android.content.Context

class PrinterPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("warung_wmn_prefs", Context.MODE_PRIVATE)

    var printerMac: String?
        get() = prefs.getString("printer_mac", null)
        set(value) = prefs.edit().putString("printer_mac", value).apply()
}
