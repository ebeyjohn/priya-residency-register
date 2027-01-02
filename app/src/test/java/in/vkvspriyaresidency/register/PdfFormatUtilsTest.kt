package `in`.vkvspriyaresidency.register

import `in`.vkvspriyaresidency.register.backup.PdfFormatUtils
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PdfFormatUtilsTest {
    @Test
    fun computeSummaryExcludesCancelledEntriesAndCountsPhotos() {
        val today = LocalDate.of(2026, 12, 31).toEpochDay()
        val entries = listOf(
            RoomRegistration(
                id = 1,
                unitCode = "1A1",
                guestName = "Arun",
                phone = "9847000001",
                guestCount = 4,
                checkInEpochDay = today,
                checkOutEpochDay = today + 2,
                totalAmount = 6000.0,
                advancePaid = 2000.0,
                status = "Checked In",
                idProofPhotoPath = "id_1.jpg"
            ),
            RoomRegistration(
                id = 2,
                unitCode = "1A2",
                guestName = "Meera",
                phone = "9847000002",
                guestCount = 3,
                checkInEpochDay = today,
                checkOutEpochDay = today + 1,
                totalAmount = 4000.0,
                advancePaid = 4000.0,
                status = "Checked Out"
            ),
            RoomRegistration(
                id = 3,
                unitCode = "2A1",
                guestName = "Cancelled Guest",
                phone = "9847000003",
                guestCount = 5,
                checkInEpochDay = today,
                checkOutEpochDay = today + 1,
                totalAmount = 9000.0,
                advancePaid = 0.0,
                status = "Cancelled"
            )
        )

        val summary = PdfFormatUtils.computeSummary(entries)
        assertEquals(3, summary.totalEntries)
        assertEquals(7, summary.totalGuests)
        assertEquals(10000.0, summary.totalRent, 0.001)
        assertEquals(6000.0, summary.totalCollected, 0.001)
        assertEquals(4000.0, summary.totalBalance, 0.001)
        assertEquals(1, summary.attachedPhotoCount)
    }

    @Test
    fun fitAspectRectCentersAndPreservesRatio() {
        // Wide 2000x1000 photo inside a 200x200 box -> 200x100 centered vertically
        val rect = PdfFormatUtils.fitAspectRect(2000, 1000, 10f, 20f, 200f, 200f)
        assertEquals(10f, rect[0], 0.01f)
        assertEquals(70f, rect[1], 0.01f)
        assertEquals(210f, rect[2], 0.01f)
        assertEquals(170f, rect[3], 0.01f)
    }

    @Test
    fun sanitizeFileSlugAndWrapTextWorkCleanly() {
        assertEquals("Arun_Nair_K", PdfFormatUtils.sanitizeFileSlug("  Arun / Nair, K.! "))
        assertEquals("guest", PdfFormatUtils.sanitizeFileSlug("   "))
        val lines = PdfFormatUtils.wrapText("Family trip to Wonderla Kochi with two kids and early check in", maxCharsPerLine = 22, maxLines = 3)
        assertTrue(lines.size in 2..3)
        assertTrue(lines.all { it.length <= 22 })
    }

    @Test
    fun billNumberAndPerNightRateCalculatedCleanly() {
        val checkIn = LocalDate.of(2026, 12, 1).toEpochDay()
        val daily = RoomRegistration(
            id = 157L,
            unitCode = "2A2",
            guestName = "Nazeeb Riswan",
            phone = "9292028494",
            checkInEpochDay = checkIn,
            checkOutEpochDay = checkIn + 4,
            stayType = "Daily",
            totalAmount = 11200.0,
            advancePaid = 11200.0
        )
        assertEquals("#INV0157", PdfFormatUtils.computeBillNumber(daily))
        assertEquals(2800.0, PdfFormatUtils.computePerNightRate(daily)!!, 0.001)
        assertEquals("01/12/2026", PdfFormatUtils.formatInvoiceDate(daily.checkInEpochDay))
        assertEquals("05/12/2026", PdfFormatUtils.formatInvoiceDate(daily.checkOutEpochDay))
        assertEquals("Rs11,200.00", PdfFormatUtils.formatInvoiceCurrency(daily.totalAmount))
        assertEquals("Rs2,800.00", PdfFormatUtils.formatInvoiceCurrency(2800.0))
        assertEquals("Rs1,25,050.50", PdfFormatUtils.formatInvoiceCurrency(125050.5))
        assertEquals("Eleven Thousand Two Hundred Rupees", PdfFormatUtils.amountInIndianWords(11200.0))
        assertEquals("One Lakh Twenty Five Thousand Fifty Rupees and Fifty Paise", PdfFormatUtils.amountInIndianWords(125050.5))
        assertEquals("+91 92920 28494", PdfFormatUtils.formatInvoicePhone("9292028494"))

        val monthly = daily.copy(id = 0L, stayType = "Monthly", totalAmount = 22000.0)
        assertEquals("#INV0001", PdfFormatUtils.computeBillNumber(monthly))
        org.junit.Assert.assertNull(PdfFormatUtils.computePerNightRate(monthly))
    }
}
