package `in`.vkvspriyaresidency.register.data

object AppConstants {
    val APARTMENT_UNITS = listOf("1A1", "1A2", "2A1", "2A2")
    const val MAX_GUESTS_PER_UNIT = 5
    const val TOTAL_MAX_GUESTS = 20

    val STAY_TYPES = listOf("Daily", "Weekly", "Monthly")

    val BOOKING_SOURCES = listOf(
        "WhatsApp / Direct",
        "Airbnb",
        "MakeMyTrip",
        "Goibibo",
        "Agoda",
        "Walk-in"
    )

    val ID_PROOF_TYPES = listOf(
        "Aadhaar",
        "Passport",
        "Driving License",
        "Voter ID",
        "Other"
    )

    val PAYMENT_MODES = listOf(
        "UPI",
        "Cash",
        "Bank Transfer",
        "Online Portal"
    )

    val STATUSES = listOf(
        "Checked In",
        "Upcoming",
        "Checked Out",
        "Cancelled"
    )

    const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val DRIVE_BACKUP_FOLDER_NAME = "VKV Priya Residency Backups"
    const val WEEKLY_BACKUP_WORK_NAME = "vkv_weekly_drive_backup"
    const val BACKUP_CHANNEL_ID = "weekly_backup_channel"
    const val DB_NAME = "priya_residency_register.db"
}
