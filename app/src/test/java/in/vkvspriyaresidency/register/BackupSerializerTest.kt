package `in`.vkvspriyaresidency.register

import `in`.vkvspriyaresidency.register.backup.BackupSerializer
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupSerializerTest {
    @Test
    fun jsonRoundTripPreservesAllFields() {
        val checkIn = LocalDate.of(2026, 12, 30).toEpochDay()
        val checkOut = LocalDate.of(2027, 1, 2).toEpochDay()
        val original = listOf(
            RoomRegistration(
                id = 7L,
                unitCode = "2A1",
                guestName = "Anu Thomas",
                phone = "9847011122",
                guestCount = 4,
                checkInEpochDay = checkIn,
                checkOutEpochDay = checkOut,
                stayType = "Daily",
                bookingSource = "Airbnb",
                idProofType = "Aadhaar",
                idProofNumber = "123456789012",
                idProofPhotoPath = "id_testphoto12345.jpg",
                homeCity = "Kottayam",
                purposeOfVisit = "Wonderla, Family",
                vehicleNumber = "KL 05 ZZ 9999",
                totalAmount = 8400.0,
                advancePaid = 3000.0,
                paymentMode = "UPI",
                status = "Checked In",
                notes = "Late arrival \"around 9pm\""
            )
        )

        val json = BackupSerializer.toJson(original, exportedAtMillis = 1798650000000L)
        val restored = BackupSerializer.fromJson(json)

        assertEquals(1, restored.size)
        val r = restored.first()
        assertEquals(7L, r.id)
        assertEquals("2A1", r.unitCode)
        assertEquals("Anu Thomas", r.guestName)
        assertEquals(4, r.guestCount)
        assertEquals(5400.0, r.balanceDue, 0.001)
        assertEquals("Partial", r.paymentStatus)
        assertEquals(3L, r.nights)
        assertEquals("•••• 9012", r.maskedIdNumber)
        assertEquals("id_testphoto12345.jpg", r.idProofPhotoPath)
        assertEquals("Late arrival \"around 9pm\"", r.notes)
    }

    @Test
    fun csvEscapesCommasAndQuotesProperly() {
        val entry = RoomRegistration(
            id = 1L,
            unitCode = "1A2",
            guestName = "Joseph, K.",
            phone = "9999999999",
            guestCount = 2,
            checkInEpochDay = LocalDate.of(2026, 12, 30).toEpochDay(),
            checkOutEpochDay = LocalDate.of(2026, 12, 31).toEpochDay(),
            idProofPhotoPath = "id_abc123.jpg",
            notes = "Said \"early checkout\""
        )
        val csv = BackupSerializer.toCsv(listOf(entry))
        assertTrue(csv.contains("\"Joseph, K.\""))
        assertTrue(csv.contains("\"Said \"\"early checkout\"\"\""))
        assertTrue(csv.contains("ID Proof Photo"))
        assertTrue(csv.contains("id_abc123.jpg"))
    }

    @Test
    fun legacyV1BackupWithoutPhotoDefaultsCleanly() {
        val legacyJson = """
            {
              "formatVersion": 1,
              "registrations": [
                {
                  "id": 1,
                  "unitCode": "1A1",
                  "guestName": "Legacy Guest",
                  "checkInEpochDay": 20817,
                  "checkOutEpochDay": 20818
                }
              ]
            }
        """.trimIndent()
        val restored = BackupSerializer.fromJson(legacyJson)
        assertEquals(1, restored.size)
        assertEquals("", restored.first().idProofPhotoPath)
    }
}
