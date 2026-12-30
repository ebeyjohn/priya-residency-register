package `in`.vkvspriyaresidency.register.backup

import `in`.vkvspriyaresidency.register.data.RoomRegistration
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object BackupSerializer {
    private const val BACKUP_FORMAT_VERSION = 2

    fun toJson(entries: List<RoomRegistration>, exportedAtMillis: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("app", "VKV's Priya Residency Register")
        root.put("formatVersion", BACKUP_FORMAT_VERSION)
        root.put("exportedAtMillis", exportedAtMillis)
        root.put("recordCount", entries.size)

        val arr = JSONArray()
        for (e in entries) {
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("unitCode", e.unitCode)
            obj.put("guestName", e.guestName)
            obj.put("phone", e.phone)
            obj.put("guestCount", e.guestCount)
            obj.put("checkInEpochDay", e.checkInEpochDay)
            obj.put("checkOutEpochDay", e.checkOutEpochDay)
            obj.put("stayType", e.stayType)
            obj.put("bookingSource", e.bookingSource)
            obj.put("idProofType", e.idProofType)
            obj.put("idProofNumber", e.idProofNumber)
            obj.put("idProofPhotoPath", e.idProofPhotoPath)
            obj.put("homeCity", e.homeCity)
            obj.put("purposeOfVisit", e.purposeOfVisit)
            obj.put("vehicleNumber", e.vehicleNumber)
            obj.put("totalAmount", e.totalAmount)
            obj.put("advancePaid", e.advancePaid)
            obj.put("paymentMode", e.paymentMode)
            obj.put("status", e.status)
            obj.put("notes", e.notes)
            obj.put("createdAtMillis", e.createdAtMillis)
            obj.put("updatedAtMillis", e.updatedAtMillis)
            arr.put(obj)
        }
        root.put("registrations", arr)
        return root.toString(2)
    }

    fun fromJson(json: String): List<RoomRegistration> {
        val root = JSONObject(json)
        val arr = root.getJSONArray("registrations")
        val list = ArrayList<RoomRegistration>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                RoomRegistration(
                    id = obj.optLong("id", 0L),
                    unitCode = obj.optString("unitCode", "1A1"),
                    guestName = obj.optString("guestName", ""),
                    phone = obj.optString("phone", ""),
                    guestCount = obj.optInt("guestCount", 1),
                    checkInEpochDay = obj.getLong("checkInEpochDay"),
                    checkOutEpochDay = obj.getLong("checkOutEpochDay"),
                    stayType = obj.optString("stayType", "Daily"),
                    bookingSource = obj.optString("bookingSource", "WhatsApp / Direct"),
                    idProofType = obj.optString("idProofType", "Aadhaar"),
                    idProofNumber = obj.optString("idProofNumber", ""),
                    idProofPhotoPath = obj.optString("idProofPhotoPath", ""),
                    homeCity = obj.optString("homeCity", ""),
                    purposeOfVisit = obj.optString("purposeOfVisit", ""),
                    vehicleNumber = obj.optString("vehicleNumber", ""),
                    totalAmount = obj.optDouble("totalAmount", 0.0),
                    advancePaid = obj.optDouble("advancePaid", 0.0),
                    paymentMode = obj.optString("paymentMode", "UPI"),
                    status = obj.optString("status", "Checked In"),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    fun toCsv(entries: List<RoomRegistration>): String {
        val sb = StringBuilder()
        sb.appendLine(
            listOf(
                "ID", "Unit", "Guest Name", "Phone", "Guests",
                "Check-In", "Check-Out", "Nights", "Stay Type", "Booking Source",
                "ID Proof Type", "ID Proof Number", "ID Proof Photo", "Home City", "Purpose", "Vehicle No",
                "Total (INR)", "Advance Paid (INR)", "Balance Due (INR)",
                "Payment Mode", "Payment Status", "Status", "Notes"
            ).joinToString(",") { csvEscape(it) }
        )
        for (e in entries) {
            sb.appendLine(
                listOf(
                    e.id.toString(),
                    e.unitCode,
                    e.guestName,
                    e.phone,
                    e.guestCount.toString(),
                    LocalDate.ofEpochDay(e.checkInEpochDay).toString(),
                    LocalDate.ofEpochDay(e.checkOutEpochDay).toString(),
                    e.nights.toString(),
                    e.stayType,
                    e.bookingSource,
                    e.idProofType,
                    e.idProofNumber,
                    e.idProofPhotoPath,
                    e.homeCity,
                    e.purposeOfVisit,
                    e.vehicleNumber,
                    e.totalAmount.toString(),
                    e.advancePaid.toString(),
                    e.balanceDue.toString(),
                    e.paymentMode,
                    e.paymentStatus,
                    e.status,
                    e.notes
                ).joinToString(",") { csvEscape(it) }
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val sanitized = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (sanitized.contains(',') || sanitized.contains('"')) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }
}
