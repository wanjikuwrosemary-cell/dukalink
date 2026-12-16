package com.emvrm.dukalink.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US)

    fun format(amount: Double): String {
        val safeAmount = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val formatter = DecimalFormat("#,##0.##", symbols)
        val prefix = AppSettings.current.currencyPrefix.trim().ifBlank { "KSh" }
        return "$prefix ${formatter.format(safeAmount)}"
    }
}
