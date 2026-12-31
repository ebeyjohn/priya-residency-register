package `in`.vkvspriyaresidency.register.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.util.Formatters
import `in`.vkvspriyaresidency.register.util.IdPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class PdfRegisterSummary(
    val totalEntries: Int,
    val totalGuests: Int,
    val totalRent: Double,
    val totalCollected: Double,
    val totalBalance: Double,
    val attachedPhotoCount: Int
)

/**
 * Pure JVM helpers used by [PdfReportExporter] and covered by unit tests.
 */
object PdfFormatUtils {
    fun computeSummary(entries: List<RoomRegistration>): PdfRegisterSummary {
        val billable = entries.filter { it.status != "Cancelled" }
        return PdfRegisterSummary(
            totalEntries = entries.size,
            totalGuests = billable.sumOf { it.guestCount },
            totalRent = billable.sumOf { it.totalAmount },
            totalCollected = billable.sumOf { it.advancePaid },
            totalBalance = billable.sumOf { it.balanceDue },
            attachedPhotoCount = entries.count { it.idProofPhotoPath.isNotBlank() }
        )
    }

    fun sanitizeFileSlug(raw: String, maxLen: Int = 28): String {
        val cleaned = raw.trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        return if (cleaned.isEmpty()) "guest" else cleaned.take(maxLen).trimEnd('_')
    }

    /** Computes a centered fit-inside rectangle preserving aspect ratio. */
    fun fitAspectRect(
        srcWidth: Int,
        srcHeight: Int,
        boxLeft: Float,
        boxTop: Float,
        boxWidth: Float,
        boxHeight: Float
    ): FloatArray {
        if (srcWidth <= 0 || srcHeight <= 0 || boxWidth <= 0f || boxHeight <= 0f) {
            return floatArrayOf(boxLeft, boxTop, boxLeft + boxWidth, boxTop + boxHeight)
        }
        val scale = min(boxWidth / srcWidth.toFloat(), boxHeight / srcHeight.toFloat())
        val drawW = srcWidth * scale
        val drawH = srcHeight * scale
        val left = boxLeft + (boxWidth - drawW) / 2f
        val top = boxTop + (boxHeight - drawH) / 2f
        return floatArrayOf(left, top, left + drawW, top + drawH)
    }

    fun ellipsize(text: String, maxChars: Int): String {
        val clean = text.replace("\r\n", " ").replace("\n", " ").trim()
        return if (clean.length <= maxChars) clean else clean.take((maxChars - 1).coerceAtLeast(1)) + "…"
    }

    fun wrapText(text: String, maxCharsPerLine: Int, maxLines: Int = 4): List<String> {
        val words = text.replace("\r\n", " ").replace("\n", " ").trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = ArrayList<String>(maxLines)
        var current = StringBuilder()
        for (word in words) {
            val candidateLen = if (current.isEmpty()) word.length else current.length + 1 + word.length
            if (candidateLen <= maxCharsPerLine) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size == maxLines) {
                        lines[maxLines - 1] = ellipsize(lines[maxLines - 1] + " " + word, maxCharsPerLine)
                        return lines
                    }
                    current = StringBuilder()
                }
                if (word.length > maxCharsPerLine) {
                    lines.add(ellipsize(word, maxCharsPerLine))
                    if (lines.size == maxLines) return lines
                } else {
                    current.append(word)
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines
    }
}

/**
 * Generates clean, printable A4 PDFs using Android's native [PdfDocument] API:
 * - Full Room Register report (summary KPIs + paginated table + ID proof photo appendix)
 * - Single-guest printable Registration Slip (details + payment + embedded ID proof photo + signature lines)
 */
object PdfReportExporter {
    private const val PAGE_WIDTH = 595   // A4 portrait width (pt)
    private const val PAGE_HEIGHT = 842  // A4 portrait height (pt)
    private const val MARGIN = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val COLOR_GREEN = Color.parseColor("#214431")
    private val COLOR_CREAM = Color.parseColor("#FBF8F1")
    private val COLOR_SAGE = Color.parseColor("#EAF0EA")
    private val COLOR_STRIPE = Color.parseColor("#F7F4EC")
    private val COLOR_BORDER = Color.parseColor("#D8D2C5")
    private val COLOR_TEXT = Color.parseColor("#1E2822")
    private val COLOR_MUTED = Color.parseColor("#5B655F")
    private val COLOR_WARN = Color.parseColor("#9A4A10")
    private val COLOR_GOLD = Color.parseColor("#B68545")

    suspend fun generateRegisterPdf(
        context: Context,
        entries: List<RoomRegistration>,
        destinationFile: File,
        filterLabel: String = "All Entries"
    ): File = withContext(Dispatchers.IO) {
        destinationFile.parentFile?.mkdirs()
        val summary = PdfFormatUtils.computeSummary(entries)
        val doc = PdfDocument()
        var pageNumber = 0
        val generatedText = Formatters.formatDateTime(System.currentTimeMillis())

        try {
            // Table columns totaling 539pt (= CONTENT_WIDTH)
            val colX = floatArrayOf(
                MARGIN,          // 0: Unit (40)
                MARGIN + 40f,    // 1: Guest & Phone (128)
                MARGIN + 168f,   // 2: Stay Dates (98)
                MARGIN + 266f,   // 3: Guests / Source (76)
                MARGIN + 342f,   // 4: ID Proof (84)
                MARGIN + 426f,   // 5: Rent / Paid (63)
                MARGIN + 489f    // 6: Status (50)
            )
            val rowHeight = 32f
            val tableHeaderHeight = 22f
            val maxTableBottom = PAGE_HEIGHT - 44f

            fun startPage(isFirst: Boolean): PdfDocument.Page {
                pageNumber++
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                if (isFirst) {
                    drawFullBanner(
                        canvas = canvas,
                        title = "Room Register Report",
                        subtitle = "Filter: $filterLabel  ·  Generated: $generatedText"
                    )
                } else {
                    drawMiniHeader(canvas, "VKV's Priya Residency — Room Register ($filterLabel)")
                }
                return page
            }

            var page = startPage(isFirst = true)
            var canvas = page.canvas
            var y = 104f

            // Summary KPI Strip
            drawKpiStrip(canvas, y, summary)
            y += 58f

            if (entries.isEmpty()) {
                val emptyPaint = paint(12f, COLOR_MUTED, false)
                canvas.drawText("No room registration entries match this export.", MARGIN, y + 28f, emptyPaint)
                drawFooter(canvas, pageNumber, generatedText)
                doc.finishPage(page)
            } else {
                drawTableHeader(canvas, y, colX, tableHeaderHeight)
                y += tableHeaderHeight

                entries.forEachIndexed { idx, entry ->
                    if (y + rowHeight > maxTableBottom) {
                        drawFooter(canvas, pageNumber, generatedText)
                        doc.finishPage(page)
                        page = startPage(isFirst = false)
                        canvas = page.canvas
                        y = 58f
                        drawTableHeader(canvas, y, colX, tableHeaderHeight)
                        y += tableHeaderHeight
                    }
                    drawTableRow(canvas, y, rowHeight, colX, entry, striped = idx % 2 == 1)
                    y += rowHeight
                }

                // Totals strip at bottom of table
                if (y + 24f > maxTableBottom) {
                    drawFooter(canvas, pageNumber, generatedText)
                    doc.finishPage(page)
                    page = startPage(isFirst = false)
                    canvas = page.canvas
                    y = 58f
                }
                val totalBox = RectF(MARGIN, y + 2f, PAGE_WIDTH - MARGIN, y + 24f)
                canvas.drawRect(totalBox, fillPaint(COLOR_SAGE))
                canvas.drawRect(totalBox, strokePaint(COLOR_BORDER, 0.7f))
                val bold = paint(8.2f, COLOR_GREEN, true)
                canvas.drawText(
                    "Totals (excl. cancelled): ${summary.totalGuests} guests  ·  Rent: ${Formatters.formatInr(summary.totalRent)}  ·  Collected: ${Formatters.formatInr(summary.totalCollected)}  ·  Balance Due: ${Formatters.formatInr(summary.totalBalance)}",
                    MARGIN + 8f,
                    y + 16f,
                    bold
                )
                drawFooter(canvas, pageNumber, generatedText)
                doc.finishPage(page)
            }

            // ID Proof Photos Appendix (2x2 grid per A4 page)
            val entriesWithPhotos = entries.filter {
                it.idProofPhotoPath.isNotBlank() && IdPhotoStorage.resolveFile(context, it.idProofPhotoPath) != null
            }
            if (entriesWithPhotos.isNotEmpty()) {
                val perPage = 4
                val gap = 14f
                val cardW = (CONTENT_WIDTH - gap) / 2f
                val cardH = 330f
                val chunks = entriesWithPhotos.chunked(perPage)
                for (chunk in chunks) {
                    pageNumber++
                    val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    val photoPage = doc.startPage(info)
                    val pCanvas = photoPage.canvas
                    pCanvas.drawColor(Color.WHITE)
                    drawMiniHeader(pCanvas, "VKV's Priya Residency — Guest ID Proof Photos")

                    val topY = 58f
                    chunk.forEachIndexed { idx, entry ->
                        val col = idx % 2
                        val row = idx / 2
                        val left = MARGIN + col * (cardW + gap)
                        val top = topY + row * (cardH + gap)
                        drawPhotoAppendixCard(context, pCanvas, entry, left, top, cardW, cardH)
                    }
                    drawFooter(pCanvas, pageNumber, generatedText)
                    doc.finishPage(photoPage)
                }
            }

            FileOutputStream(destinationFile).use { out ->
                doc.writeTo(out)
            }
            destinationFile
        } finally {
            doc.close()
        }
    }

    suspend fun generateGuestSlipPdf(
        context: Context,
        entry: RoomRegistration,
        destinationFile: File
    ): File = withContext(Dispatchers.IO) {
        destinationFile.parentFile?.mkdirs()
        val doc = PdfDocument()
        val generatedText = Formatters.formatDateTime(System.currentTimeMillis())

        try {
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            drawFullBanner(
                canvas = canvas,
                title = "Guest Registration Slip — Unit ${entry.unitCode}",
                subtitle = "Generated: $generatedText  ·  Status: ${entry.status}"
            )

            var y = 104f

            // Guest Identity Card
            val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 186f)
            canvas.drawRoundRect(boxRect, 8f, 8f, fillPaint(COLOR_CREAM))
            canvas.drawRoundRect(boxRect, 8f, 8f, strokePaint(COLOR_BORDER, 0.9f))

            canvas.drawText("GUEST & STAY DETAILS", MARGIN + 14f, y + 20f, paint(8.5f, COLOR_GOLD, true))
            val halfW = CONTENT_WIDTH / 2f
            drawField(canvas, MARGIN + 14f, y + 40f, "Primary Guest", entry.guestName, halfW - 20f)
            drawField(canvas, MARGIN + halfW + 6f, y + 40f, "Phone / WhatsApp", entry.phone.ifBlank { "—" }, halfW - 20f)

            drawField(canvas, MARGIN + 14f, y + 74f, "Check-in Date", Formatters.formatDate(entry.checkInEpochDay), halfW - 20f)
            drawField(canvas, MARGIN + halfW + 6f, y + 74f, "Check-out Date", "${Formatters.formatDate(entry.checkOutEpochDay)} (${entry.nights}n)", halfW - 20f)

            drawField(canvas, MARGIN + 14f, y + 108f, "Guests / Stay Type", "${entry.guestCount} of 5  ·  ${entry.stayType}", halfW - 20f)
            drawField(canvas, MARGIN + halfW + 6f, y + 108f, "Booking Source", entry.bookingSource, halfW - 20f)

            drawField(canvas, MARGIN + 14f, y + 142f, "ID Proof", "${entry.idProofType}${if (entry.idProofNumber.isNotBlank()) ": ${entry.idProofNumber}" else ""}", halfW - 20f)
            drawField(canvas, MARGIN + halfW + 6f, y + 142f, "Home City / Vehicle", listOf(entry.homeCity, entry.vehicleNumber).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" }, halfW - 20f)

            y += 198f

            // Payment Summary Strip
            val payRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 60f)
            canvas.drawRoundRect(payRect, 8f, 8f, fillPaint(COLOR_SAGE))
            canvas.drawRoundRect(payRect, 8f, 8f, strokePaint(COLOR_BORDER, 0.8f))
            val qW = CONTENT_WIDTH / 4f
            drawKpiBoxText(canvas, MARGIN + 12f, y + 20f, "TOTAL RENT", if (entry.totalAmount > 0) Formatters.formatInr(entry.totalAmount) else "—", COLOR_GREEN)
            drawKpiBoxText(canvas, MARGIN + qW + 10f, y + 20f, "PAID / ADVANCE", Formatters.formatInr(entry.advancePaid), COLOR_GREEN)
            drawKpiBoxText(canvas, MARGIN + qW * 2 + 10f, y + 20f, "BALANCE DUE", Formatters.formatInr(entry.balanceDue), if (entry.balanceDue > 0) COLOR_WARN else COLOR_GREEN)
            drawKpiBoxText(canvas, MARGIN + qW * 3 + 10f, y + 20f, "PAYMENT", "${entry.paymentStatus} · ${entry.paymentMode}", COLOR_TEXT)

            y += 72f

            // Purpose & Notes
            val metaLines = buildList {
                if (entry.purposeOfVisit.isNotBlank()) add("Purpose of Visit: ${entry.purposeOfVisit}")
                if (entry.notes.isNotBlank()) add("Notes: ${entry.notes}")
            }
            if (metaLines.isNotEmpty()) {
                val noteText = metaLines.joinToString("   |   ")
                val wrapped = PdfFormatUtils.wrapText(noteText, maxCharsPerLine = 92, maxLines = 3)
                val noteH = 22f + wrapped.size * 13f
                val noteRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + noteH)
                canvas.drawRoundRect(noteRect, 6f, 6f, fillPaint(COLOR_STRIPE))
                canvas.drawRoundRect(noteRect, 6f, 6f, strokePaint(COLOR_BORDER, 0.6f))
                wrapped.forEachIndexed { idx, line ->
                    canvas.drawText(line, MARGIN + 12f, y + 18f + idx * 13f, paint(8.8f, COLOR_TEXT, false))
                }
                y += noteH + 12f
            }

            // Attached ID Proof Photo Section
            val signatureTop = PAGE_HEIGHT - 104f
            val photoSectionH = (signatureTop - y - 16f).coerceAtLeast(180f)
            val photoFrame = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + photoSectionH)
            canvas.drawRoundRect(photoFrame, 8f, 8f, strokePaint(COLOR_BORDER, 0.8f))
            canvas.drawText("ATTACHED ID PROOF PHOTO", MARGIN + 14f, y + 20f, paint(8.5f, COLOR_GOLD, true))

            val hasPhoto = entry.idProofPhotoPath.isNotBlank() &&
                IdPhotoStorage.resolveFile(context, entry.idProofPhotoPath) != null
            if (hasPhoto) {
                val bmp = IdPhotoStorage.decodeBitmap(context, entry.idProofPhotoPath, maxEdgePx = 1400)
                if (bmp != null) {
                    try {
                        drawBitmapFit(
                            canvas = canvas,
                            bitmap = bmp,
                            left = MARGIN + 14f,
                            top = y + 30f,
                            width = CONTENT_WIDTH - 28f,
                            height = photoSectionH - 44f
                        )
                    } finally {
                        bmp.recycle()
                    }
                } else {
                    canvas.drawText("Could not decode attached ID photo.", MARGIN + 14f, y + 54f, paint(10f, COLOR_MUTED, false))
                }
            } else {
                canvas.drawText(
                    "No ID proof photo attached to this registration entry.",
                    MARGIN + 14f,
                    y + 54f,
                    paint(10f, COLOR_MUTED, false)
                )
            }

            // Signature Lines
            val sigLineY = PAGE_HEIGHT - 68f
            val linePaint = strokePaint(COLOR_MUTED, 0.8f)
            canvas.drawLine(MARGIN + 12f, sigLineY, MARGIN + 210f, sigLineY, linePaint)
            canvas.drawText("Guest Signature", MARGIN + 12f, sigLineY + 14f, paint(8.5f, COLOR_MUTED, false))

            canvas.drawLine(PAGE_WIDTH - MARGIN - 210f, sigLineY, PAGE_WIDTH - MARGIN - 12f, sigLineY, linePaint)
            canvas.drawText("Host Signature (VKV's Priya Residency)", PAGE_WIDTH - MARGIN - 210f, sigLineY + 14f, paint(8.5f, COLOR_MUTED, false))

            drawFooter(canvas, 1, generatedText)
            doc.finishPage(page)

            FileOutputStream(destinationFile).use { out ->
                doc.writeTo(out)
            }
            destinationFile
        } finally {
            doc.close()
        }
    }

    private fun drawFullBanner(canvas: Canvas, title: String, subtitle: String) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, fillPaint(COLOR_GREEN))
        canvas.drawRect(0f, 84f, PAGE_WIDTH.toFloat(), 88f, fillPaint(COLOR_GOLD))
        canvas.drawText("VKV'S PRIYA RESIDENCY", MARGIN, 28f, paint(9.5f, COLOR_CREAM, true))
        canvas.drawText(title, MARGIN, 51f, paint(18f, Color.WHITE, true))
        canvas.drawText(
            "4 × 2BHK Furnished Apartments · Kizhakkambalam–Pattimattom Rd, Kochi 683562 · +91 8606863931",
            MARGIN,
            66f,
            paint(7.6f, Color.parseColor("#DDE6DF"), false)
        )
        canvas.drawText(subtitle, MARGIN, 78f, paint(7.4f, Color.parseColor("#C7D4CA"), false))
    }

    private fun drawMiniHeader(canvas: Canvas, text: String) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 40f, fillPaint(COLOR_GREEN))
        canvas.drawRect(0f, 38f, PAGE_WIDTH.toFloat(), 40f, fillPaint(COLOR_GOLD))
        canvas.drawText(text, MARGIN, 25f, paint(11f, Color.WHITE, true))
    }

    private fun drawKpiStrip(canvas: Canvas, top: Float, summary: PdfRegisterSummary) {
        val gap = 8f
        val boxW = (CONTENT_WIDTH - gap * 3) / 4f
        val boxH = 46f
        val items = listOf(
            Triple("ENTRIES / PHOTOS", "${summary.totalEntries}  (${summary.attachedPhotoCount} photo${if (summary.attachedPhotoCount == 1) "" else "s"})", COLOR_GREEN),
            Triple("TOTAL GUESTS", "${summary.totalGuests} guests", COLOR_GREEN),
            Triple("COLLECTED", Formatters.formatInr(summary.totalCollected), COLOR_GREEN),
            Triple("BALANCE DUE", Formatters.formatInr(summary.totalBalance), if (summary.totalBalance > 0) COLOR_WARN else COLOR_GREEN)
        )
        items.forEachIndexed { idx, (label, value, valueColor) ->
            val left = MARGIN + idx * (boxW + gap)
            val rect = RectF(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, 6f, 6f, fillPaint(COLOR_SAGE))
            canvas.drawRoundRect(rect, 6f, 6f, strokePaint(COLOR_BORDER, 0.7f))
            drawKpiBoxText(canvas, left + 10f, top + 16f, label, value, valueColor)
        }
    }

    private fun drawKpiBoxText(canvas: Canvas, x: Float, y: Float, label: String, value: String, valueColor: Int) {
        canvas.drawText(label, x, y, paint(6.6f, COLOR_MUTED, true))
        canvas.drawText(PdfFormatUtils.ellipsize(value, 22), x, y + 18f, paint(11.5f, valueColor, true))
    }

    private fun drawTableHeader(canvas: Canvas, y: Float, colX: FloatArray, height: Float) {
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + height, fillPaint(COLOR_GREEN))
        val headers = listOf("Unit", "Guest & Phone", "Stay Dates", "Guests / Source", "ID Proof", "Rent / Paid", "Status")
        val p = paint(7.4f, Color.WHITE, true)
        headers.forEachIndexed { i, title ->
            canvas.drawText(title, colX[i] + 4f, y + 14.5f, p)
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        y: Float,
        height: Float,
        colX: FloatArray,
        entry: RoomRegistration,
        striped: Boolean
    ) {
        if (striped) {
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + height, fillPaint(COLOR_STRIPE))
        }
        canvas.drawLine(MARGIN, y + height, PAGE_WIDTH - MARGIN, y + height, strokePaint(COLOR_BORDER, 0.5f))

        val primary = paint(7.4f, COLOR_TEXT, true)
        val secondary = paint(6.6f, COLOR_MUTED, false)
        val line1 = y + 13f
        val line2 = y + 24f

        canvas.drawText(entry.unitCode, colX[0] + 4f, line1 + 4f, paint(8.2f, COLOR_GREEN, true))

        canvas.drawText(PdfFormatUtils.ellipsize(entry.guestName, 24), colX[1] + 4f, line1, primary)
        val phoneCity = listOf(entry.phone, entry.homeCity).filter { it.isNotBlank() }.joinToString(" · ")
        canvas.drawText(PdfFormatUtils.ellipsize(phoneCity.ifBlank { "—" }, 26), colX[1] + 4f, line2, secondary)

        canvas.drawText(Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay), colX[2] + 4f, line1, primary)
        canvas.drawText("${entry.nights} night${if (entry.nights == 1L) "" else "s"} · ${entry.stayType}", colX[2] + 4f, line2, secondary)

        canvas.drawText("${entry.guestCount} guest${if (entry.guestCount == 1) "" else "s"}", colX[3] + 4f, line1, primary)
        canvas.drawText(PdfFormatUtils.ellipsize(entry.bookingSource, 16), colX[3] + 4f, line2, secondary)

        val idLabel = if (entry.idProofPhotoPath.isNotBlank()) "${entry.idProofType} [IMG]" else entry.idProofType
        canvas.drawText(PdfFormatUtils.ellipsize(idLabel, 18), colX[4] + 4f, line1, primary)
        canvas.drawText(PdfFormatUtils.ellipsize(entry.maskedIdNumber.ifBlank { "—" }, 18), colX[4] + 4f, line2, secondary)

        val rentText = if (entry.totalAmount > 0) Formatters.formatInr(entry.totalAmount) else "—"
        canvas.drawText(rentText, colX[5] + 4f, line1, primary)
        val paidColor = if (entry.balanceDue > 0) COLOR_WARN else COLOR_GREEN
        canvas.drawText(
            "Pd ${Formatters.formatInr(entry.advancePaid)}",
            colX[5] + 4f,
            line2,
            paint(6.5f, paidColor, false)
        )

        canvas.drawText(PdfFormatUtils.ellipsize(entry.status, 11), colX[6] + 3f, line1, paint(6.6f, COLOR_TEXT, true))
        canvas.drawText(PdfFormatUtils.ellipsize(entry.paymentStatus, 11), colX[6] + 3f, line2, secondary)
    }

    private suspend fun drawPhotoAppendixCard(
        context: Context,
        canvas: Canvas,
        entry: RoomRegistration,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val rect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(rect, 8f, 8f, fillPaint(COLOR_CREAM))
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint(COLOR_BORDER, 0.8f))

        canvas.drawText(
            PdfFormatUtils.ellipsize("${entry.unitCode} · ${entry.guestName}", 32),
            left + 10f,
            top + 18f,
            paint(9.2f, COLOR_GREEN, true)
        )
        val sub = "${entry.idProofType}${if (entry.idProofNumber.isNotBlank()) " · ${entry.idProofNumber}" else ""} · ${Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay)}"
        canvas.drawText(
            PdfFormatUtils.ellipsize(sub, 44),
            left + 10f,
            top + 31f,
            paint(6.9f, COLOR_MUTED, false)
        )

        val imgTop = top + 40f
        val imgH = height - 50f
        val imgW = width - 20f
        val bmp = IdPhotoStorage.decodeBitmap(context, entry.idProofPhotoPath, maxEdgePx = 1100)
        if (bmp != null) {
            try {
                drawBitmapFit(canvas, bmp, left + 10f, imgTop, imgW, imgH)
            } finally {
                bmp.recycle()
            }
        } else {
            canvas.drawText("Photo unavailable", left + 12f, imgTop + 24f, paint(8.5f, COLOR_MUTED, false))
        }
    }

    private fun drawField(canvas: Canvas, x: Float, y: Float, label: String, value: String, maxWidth: Float) {
        canvas.drawText(label.uppercase(), x, y, paint(6.6f, COLOR_MUTED, true))
        val approxChars = (maxWidth / 5.1f).toInt().coerceAtLeast(14)
        canvas.drawText(PdfFormatUtils.ellipsize(value, approxChars), x, y + 14f, paint(9.6f, COLOR_TEXT, true))
    }

    private fun drawBitmapFit(
        canvas: Canvas,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val fit = PdfFormatUtils.fitAspectRect(bitmap.width, bitmap.height, left, top, width, height)
        val src = Rect(0, 0, bitmap.width, bitmap.height)
        val dst = RectF(fit[0], fit[1], fit[2], fit[3])
        canvas.drawBitmap(bitmap, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, generatedText: String) {
        val y = PAGE_HEIGHT - 20f
        canvas.drawLine(MARGIN, y - 12f, PAGE_WIDTH - MARGIN, y - 12f, strokePaint(COLOR_BORDER, 0.5f))
        canvas.drawText("VKV's Priya Residency · vkvspriyaresidency.in · Generated $generatedText", MARGIN, y, paint(6.8f, COLOR_MUTED, false))
        val pageLabel = "Page $pageNumber"
        val p = paint(6.8f, COLOR_MUTED, true)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - p.measureText(pageLabel), y, p)
    }

    private fun paint(size: Float, color: Int, bold: Boolean): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }
}
