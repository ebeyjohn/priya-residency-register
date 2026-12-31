package `in`.vkvspriyaresidency.register.util

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val displayDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val shortDateFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val fileTimestampFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm", Locale.ENGLISH)
    private val dateTimeFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
    private val inrFormatLocal: ThreadLocal<NumberFormat> = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat =
            NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                maximumFractionDigits = 0
            }
    }

    fun formatDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(displayDateFmt)

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFmt)

    fun formatDateRange(checkInDay: Long, checkOutDay: Long): String =
        "${formatShortDate(checkInDay)} – ${formatDate(checkOutDay)}"

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Never"
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(dateTimeFmt)
    }

    fun fileTimestamp(millis: Long = System.currentTimeMillis()): String =
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(fileTimestampFmt)

    fun formatInr(amount: Double): String = inrFormatLocal.get()!!.format(amount)

    fun normalizePhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }
}
