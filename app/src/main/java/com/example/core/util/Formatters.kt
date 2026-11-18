package com.example.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val localeBr = Locale("pt", "BR")
    private val decimalSymbols = DecimalFormatSymbols(localeBr)

    private val kmFormat = DecimalFormat("#,##0.0", decimalSymbols)
    private val currencyFormat = DecimalFormat("R$ #,##0.00", decimalSymbols)
    private val volumeFormat = DecimalFormat("#,##0.00 'L'", decimalSymbols)
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", localeBr)
    private val shortDateFormat = SimpleDateFormat("dd/MM/yyyy", localeBr)

    fun formatKm(km: Double): String = "${kmFormat.format(km)} km"

    fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

    fun formatLiters(liters: Double): String = volumeFormat.format(liters)

    fun formatDate(timestampMillis: Long): String {
        return if (timestampMillis <= 0L) "--/--/----"
        else dateFormat.format(Date(timestampMillis))
    }

    fun formatShortDate(timestampMillis: Long): String {
        return if (timestampMillis <= 0L) "--/--/----"
        else shortDateFormat.format(Date(timestampMillis))
    }

    fun formatTimeOnly(timestampMillis: Long): String {
        return if (timestampMillis <= 0L) "--:--"
        else SimpleDateFormat("HH:mm", localeBr).format(Date(timestampMillis))
    }

    fun formatNumber(value: Double, decimals: Int): String {
        val pattern = if (decimals == 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        return DecimalFormat(pattern, decimalSymbols).format(value)
    }

    fun formatSignedPercent(value: Double): String {
        val prefix = if (value > 0.0) "+" else ""
        return "$prefix${formatNumber(value, 1)}%"
    }
}
