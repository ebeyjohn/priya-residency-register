package `in`.vkvspriyaresidency.register.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Entity(tableName = "registrations")
data class RoomRegistration(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val unitCode: String,
    val guestName: String,
    val phone: String,
    val guestCount: Int = 2,
    val checkInEpochDay: Long,
    val checkOutEpochDay: Long,
    val stayType: String = "Daily",
    val bookingSource: String = "WhatsApp / Direct",
    val idProofType: String = "Aadhaar",
    val idProofNumber: String = "",
    val idProofPhotoPath: String = "",
    val homeCity: String = "",
    val purposeOfVisit: String = "",
    val vehicleNumber: String = "",
    val totalAmount: Double = 0.0,
    val advancePaid: Double = 0.0,
    val paymentMode: String = "UPI",
    val status: String = "Checked In",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val balanceDue: Double
        get() = (totalAmount - advancePaid).coerceAtLeast(0.0)

    val paymentStatus: String
        get() = when {
            totalAmount <= 0.0 -> "Unset"
            advancePaid >= totalAmount -> "Paid"
            advancePaid > 0.0 -> "Partial"
            else -> "Pending"
        }

    val nights: Long
        get() = (checkOutEpochDay - checkInEpochDay).coerceAtLeast(1L)

    val maskedIdNumber: String
        get() {
            val cleaned = idProofNumber.trim()
            if (cleaned.isEmpty()) return ""
            if (cleaned.length <= 4) return cleaned
            return "•••• ${cleaned.takeLast(4)}"
        }

    fun isInCurrentMonth(today: LocalDate = LocalDate.now()): Boolean {
        val checkInDate = LocalDate.ofEpochDay(checkInEpochDay)
        return checkInDate.year == today.year && checkInDate.month == today.month
    }

    fun isActiveToday(today: LocalDate = LocalDate.now()): Boolean {
        if (status != "Checked In") return false
        val day = today.toEpochDay()
        return checkInEpochDay <= day && day <= checkOutEpochDay
    }
}

fun epochMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()

fun localDateToEpochMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

fun nightsBetween(checkInDay: Long, checkOutDay: Long): Long =
    ChronoUnit.DAYS.between(LocalDate.ofEpochDay(checkInDay), LocalDate.ofEpochDay(checkOutDay)).coerceAtLeast(1L)
