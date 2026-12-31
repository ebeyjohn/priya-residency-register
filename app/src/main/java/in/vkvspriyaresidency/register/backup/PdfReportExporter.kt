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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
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
 * - Pre-allocated [PdfPaints] eliminate per-row allocations on large datasets.
 * - Optional ID photo appendix uses fast RGB_565 decoding sized for crisp 2×2 A4 printing.
 * - Buffered 64 KB output writes large PDFs quickly.
 */
object PdfReportExporter {
    private const val PAGE_WIDTH = 595   // A4 portrait width (pt)
    private const val PAGE_HEIGHT = 842  // A4 portrait height (pt)
    private const val MARGIN = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
    private const val IO_BUFFER_SIZE = 65536
    private const val APPENDIX_PHOTO_MAX_EDGE = 720
    private const val SLIP_PHOTO_MAX_EDGE = 1200

    private val COLOR_GREEN = Color.parseColor("#214431")
    private val COLOR_CREAM = Color.parseColor("#FBF8F1")
    private val COLOR_SAGE = Color.parseColor("#EAF0EA")
    private val COLOR_STRIPE = Color.parseColor("#F7F4EC")
    private val COLOR_BORDER = Color.parseColor("#D8D2C5")
    private val COLOR_TEXT = Color.parseColor("#1E2822")
    private val COLOR_MUTED = Color.parseColor("#5B655F")
    private val COLOR_WARN = Color.parseColor("#9A4A10")
    private val COLOR_GOLD = Color.parseColor("#B68545")

    private class PdfPaints {
        private val regular = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val fillGreen = fill(COLOR_GREEN)
        val fillGold = fill(COLOR_GOLD)
        val fillCream = fill(COLOR_CREAM)
        val fillSage = fill(COLOR_SAGE)
        val fillStripe = fill(COLOR_STRIPE)

        val strokeBorderThin = stroke(COLOR_BORDER, 0.5f)
        val strokeBorderMed = stroke(COLOR_BORDER, 0.7f)
        val strokeBorderStrong = stroke(COLOR_BORDER, 0.85f)
        val strokeSigLine = stroke(COLOR_MUTED, 0.8f)

        val bannerKicker = text(9.5f, COLOR_CREAM, bold)
        val bannerTitle = text(18f, Color.WHITE, bold)
        val bannerMeta = text(7.6f, Color.parseColor("#DDE6DF"), regular)
        val bannerSub = text(7.4f, Color.parseColor("#C7D4CA"), regular)
        val miniHeader = text(11f, Color.WHITE, bold)

        val sectionGold = text(8.5f, COLOR_GOLD, bold)
        val kpiLabel = text(6.6f, COLOR_MUTED, bold)
        val kpiGreen = text(11.5f, COLOR_GREEN, bold)
        val kpiWarn = text(11.5f, COLOR_WARN, bold)
        val kpiText = text(11.5f, COLOR_TEXT, bold)

        val tableHeader = text(7.4f, Color.WHITE, bold)
        val unitBold = text(8.2f, COLOR_GREEN, bold)
        val rowPrimary = text(7.4f, COLOR_TEXT, bold)
        val rowSecondary = text(6.6f, COLOR_MUTED, regular)
        val rowPaidGreen = text(6.5f, COLOR_GREEN, regular)
        val rowPaidWarn = text(6.5f, COLOR_WARN, regular)
        val rowStatus = text(6.6f, COLOR_TEXT, bold)
        val totalsBold = text(8.2f, COLOR_GREEN, bold)

        val fieldLabel = text(6.6f, COLOR_MUTED, bold)
        val fieldValue = text(9.6f, COLOR_TEXT, bold)
        val noteText = text(8.8f, COLOR_TEXT, regular)
        val bodyMuted = text(10f, COLOR_MUTED, regular)
        val bodyEmpty = text(12f, COLOR_MUTED, regular)

        val photoTitle = text(9.2f, COLOR_GREEN, bold)
        val photoSub = text(6.9f, COLOR_MUTED, regular)

        val footerLeft = text(6.8f, COLOR_MUTED, regular)
        val footerRight = text(6.8f, COLOR_MUTED, bold)
        val sigLabel = text(8.5f, COLOR_MUTED, regular)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        private fun text(size: Float, color: Int, tf: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = tf
        }

        private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }

        private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            this.color = color
        }
    }

    suspend fun generateRegisterPdf(
        context: Context,
        entries: List<RoomRegistration>,
        destinationFile: File,
        filterLabel: String = "All Entries",
        includePhotos: Boolean = true
    ): File = withContext(Dispatchers.IO) {
        destinationFile.parentFile?.mkdirs()
        val summary = PdfFormatUtils.computeSummary(entries)
        val paints = PdfPaints()
        val doc = PdfDocument()
        var pageNumber = 0
        val generatedText = Formatters.formatDateTime(System.currentTimeMillis())

        try {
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
            val headerLabels = arrayOf("Unit", "Guest & Phone", "Stay Dates", "Guests / Source", "ID Proof", "Rent / Paid", "Status")
            val reusableRect = RectF()
            val reusableSrc = Rect()

            fun startPage(isFirst: Boolean): PdfDocument.Page {
                pageNumber++
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                if (isFirst) {
                    drawFullBanner(
                        canvas = canvas,
                        paints = paints,
                        title = "Room Register Report",
                        subtitle = "Filter: $filterLabel  ·  Generated: $generatedText"
                    )
                } else {
                    drawMiniHeader(canvas, paints, "VKV's Priya Residency — Room Register ($filterLabel)")
                }
                return page
            }

            var page = startPage(isFirst = true)
            var canvas = page.canvas
            var y = 104f

            drawKpiStrip(canvas, paints, reusableRect, y, summary)
            y += 58f

            if (entries.isEmpty()) {
                canvas.drawText("No room registration entries match this export.", MARGIN, y + 28f, paints.bodyEmpty)
                drawFooter(canvas, paints, pageNumber, generatedText)
                doc.finishPage(page)
            } else {
                drawTableHeader(canvas, paints, y, colX, tableHeaderHeight, headerLabels)
                y += tableHeaderHeight

                entries.forEachIndexed { idx, entry ->
                    if (y + rowHeight > maxTableBottom) {
                        coroutineContext.ensureActive()
                        drawFooter(canvas, paints, pageNumber, generatedText)
                        doc.finishPage(page)
                        page = startPage(isFirst = false)
                        canvas = page.canvas
                        y = 58f
                        drawTableHeader(canvas, paints, y, colX, tableHeaderHeight, headerLabels)
                        y += tableHeaderHeight
                    }
                    drawTableRow(canvas, paints, y, rowHeight, colX, entry, striped = idx % 2 == 1)
                    y += rowHeight
                }

                if (y + 24f > maxTableBottom) {
                    drawFooter(canvas, paints, pageNumber, generatedText)
                    doc.finishPage(page)
                    page = startPage(isFirst = false)
                    canvas = page.canvas
                    y = 58f
                }
                reusableRect.set(MARGIN, y + 2f, PAGE_WIDTH - MARGIN, y + 24f)
                canvas.drawRect(reusableRect, paints.fillSage)
                canvas.drawRect(reusableRect, paints.strokeBorderMed)
                canvas.drawText(
                    "Totals (excl. cancelled): ${summary.totalGuests} guests  ·  Rent: ${Formatters.formatInr(summary.totalRent)}  ·  Collected: ${Formatters.formatInr(summary.totalCollected)}  ·  Balance Due: ${Formatters.formatInr(summary.totalBalance)}",
                    MARGIN + 8f,
                    y + 16f,
                    paints.totalsBold
                )
                drawFooter(canvas, paints, pageNumber, generatedText)
                doc.finishPage(page)
            }

            // ID Proof Photos Appendix (single resolveFile pass, fast RGB_565 decoding)
            if (includePhotos) {
                val entriesWithPhotos = entries.mapNotNull { entry ->
                    if (entry.idProofPhotoPath.isBlank()) null
                    else IdPhotoStorage.resolveFile(context, entry.idProofPhotoPath)?.let { file -> entry to file }
                }
                if (entriesWithPhotos.isNotEmpty()) {
                    val gap = 14f
                    val cardW = (CONTENT_WIDTH - gap) / 2f
                    val cardH = 330f
                    val chunks = entriesWithPhotos.chunked(4)
                    for (chunk in chunks) {
                        coroutineContext.ensureActive()
                        pageNumber++
                        val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        val photoPage = doc.startPage(info)
                        val pCanvas = photoPage.canvas
                        pCanvas.drawColor(Color.WHITE)
                        drawMiniHeader(pCanvas, paints, "VKV's Priya Residency — Guest ID Proof Photos")

                        val topY = 58f
                        chunk.forEachIndexed { idx, (entry, photoFile) ->
                            val col = idx % 2
                            val row = idx / 2
                            val left = MARGIN + col * (cardW + gap)
                            val top = topY + row * (cardH + gap)
                            drawPhotoAppendixCard(
                                canvas = pCanvas,
                                paints = paints,
                                reusableRect = reusableRect,
                                reusableSrc = reusableSrc,
                                entry = entry,
                                photoFile = photoFile,
                                left = left,
                                top = top,
                                width = cardW,
                                height = cardH
                            )
                        }
                        drawFooter(pCanvas, paints, pageNumber, generatedText)
                        doc.finishPage(photoPage)
                    }
                }
            }

            BufferedOutputStream(FileOutputStream(destinationFile), IO_BUFFER_SIZE).use { out ->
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
        val paints = PdfPaints()
        val doc = PdfDocument()
        val generatedText = Formatters.formatDateTime(System.currentTimeMillis())
        val rect = RectF()
        val srcRect = Rect()

        try {
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            drawFullBanner(
                canvas = canvas,
                paints = paints,
                title = "Guest Registration Slip — Unit ${entry.unitCode}",
                subtitle = "Generated: $generatedText  ·  Status: ${entry.status}"
            )

            var y = 104f

            rect.set(MARGIN, y, PAGE_WIDTH - MARGIN, y + 186f)
            canvas.drawRoundRect(rect, 8f, 8f, paints.fillCream)
            canvas.drawRoundRect(rect, 8f, 8f, paints.strokeBorderStrong)

            canvas.drawText("GUEST & STAY DETAILS", MARGIN + 14f, y + 20f, paints.sectionGold)
            val halfW = CONTENT_WIDTH / 2f
            drawField(canvas, paints, MARGIN + 14f, y + 40f, "Primary Guest", entry.guestName, halfW - 20f)
            drawField(canvas, paints, MARGIN + halfW + 6f, y + 40f, "Phone / WhatsApp", entry.phone.ifBlank { "—" }, halfW - 20f)

            drawField(canvas, paints, MARGIN + 14f, y + 74f, "Check-in Date", Formatters.formatDate(entry.checkInEpochDay), halfW - 20f)
            drawField(canvas, paints, MARGIN + halfW + 6f, y + 74f, "Check-out Date", "${Formatters.formatDate(entry.checkOutEpochDay)} (${entry.nights}n)", halfW - 20f)

            drawField(canvas, paints, MARGIN + 14f, y + 108f, "Guests / Stay Type", "${entry.guestCount} of 5  ·  ${entry.stayType}", halfW - 20f)
            drawField(canvas, paints, MARGIN + halfW + 6f, y + 108f, "Booking Source", entry.bookingSource, halfW - 20f)

            drawField(canvas, paints, MARGIN + 14f, y + 142f, "ID Proof", "${entry.idProofType}${if (entry.idProofNumber.isNotBlank()) ": ${entry.idProofNumber}" else ""}", halfW - 20f)
            drawField(canvas, paints, MARGIN + halfW + 6f, y + 142f, "Home City / Vehicle", listOf(entry.homeCity, entry.vehicleNumber).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" }, halfW - 20f)

            y += 198f

            rect.set(MARGIN, y, PAGE_WIDTH - MARGIN, y + 60f)
            canvas.drawRoundRect(rect, 8f, 8f, paints.fillSage)
            canvas.drawRoundRect(rect, 8f, 8f, paints.strokeBorderStrong)
            val qW = CONTENT_WIDTH / 4f
            drawKpiBoxText(canvas, paints, MARGIN + 12f, y + 20f, "TOTAL RENT", if (entry.totalAmount > 0) Formatters.formatInr(entry.totalAmount) else "—", paints.kpiGreen)
            drawKpiBoxText(canvas, paints, MARGIN + qW + 10f, y + 20f, "PAID / ADVANCE", Formatters.formatInr(entry.advancePaid), paints.kpiGreen)
            drawKpiBoxText(canvas, paints, MARGIN + qW * 2 + 10f, y + 20f, "BALANCE DUE", Formatters.formatInr(entry.balanceDue), if (entry.balanceDue > 0) paints.kpiWarn else paints.kpiGreen)
            drawKpiBoxText(canvas, paints, MARGIN + qW * 3 + 10f, y + 20f, "PAYMENT", "${entry.paymentStatus} · ${entry.paymentMode}", paints.kpiText)

            y += 72f

            val metaLines = buildList {
                if (entry.purposeOfVisit.isNotBlank()) add("Purpose of Visit: ${entry.purposeOfVisit}")
                if (entry.notes.isNotBlank()) add("Notes: ${entry.notes}")
            }
            if (metaLines.isNotEmpty()) {
                val noteText = metaLines.joinToString("   |   ")
                val wrapped = PdfFormatUtils.wrapText(noteText, maxCharsPerLine = 92, maxLines = 3)
                val noteH = 22f + wrapped.size * 13f
                rect.set(MARGIN, y, PAGE_WIDTH - MARGIN, y + noteH)
                canvas.drawRoundRect(rect, 6f, 6f, paints.fillStripe)
                canvas.drawRoundRect(rect, 6f, 6f, paints.strokeBorderMed)
                wrapped.forEachIndexed { idx, line ->
                    canvas.drawText(line, MARGIN + 12f, y + 18f + idx * 13f, paints.noteText)
                }
                y += noteH + 12f
            }

            val signatureTop = PAGE_HEIGHT - 104f
            val photoSectionH = (signatureTop - y - 16f).coerceAtLeast(180f)
            rect.set(MARGIN, y, PAGE_WIDTH - MARGIN, y + photoSectionH)
            canvas.drawRoundRect(rect, 8f, 8f, paints.strokeBorderStrong)
            canvas.drawText("ATTACHED ID PROOF PHOTO", MARGIN + 14f, y + 20f, paints.sectionGold)

            val photoFile = if (entry.idProofPhotoPath.isNotBlank()) {
                IdPhotoStorage.resolveFile(context, entry.idProofPhotoPath)
            } else null

            if (photoFile != null) {
                val bmp = IdPhotoStorage.decodeBitmapFromFile(photoFile, maxEdgePx = SLIP_PHOTO_MAX_EDGE, useRgb565 = true)
                if (bmp != null) {
                    try {
                        drawBitmapFit(
                            canvas = canvas,
                            paints = paints,
                            srcRect = srcRect,
                            dstRect = rect,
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
                    canvas.drawText("Could not decode attached ID photo.", MARGIN + 14f, y + 54f, paints.bodyMuted)
                }
            } else {
                canvas.drawText(
                    "No ID proof photo attached to this registration entry.",
                    MARGIN + 14f,
                    y + 54f,
                    paints.bodyMuted
                )
            }

            val sigLineY = PAGE_HEIGHT - 68f
            canvas.drawLine(MARGIN + 12f, sigLineY, MARGIN + 210f, sigLineY, paints.strokeSigLine)
            canvas.drawText("Guest Signature", MARGIN + 12f, sigLineY + 14f, paints.sigLabel)

            canvas.drawLine(PAGE_WIDTH - MARGIN - 210f, sigLineY, PAGE_WIDTH - MARGIN - 12f, sigLineY, paints.strokeSigLine)
            canvas.drawText("Host Signature (VKV's Priya Residency)", PAGE_WIDTH - MARGIN - 210f, sigLineY + 14f, paints.sigLabel)

            drawFooter(canvas, paints, 1, generatedText)
            doc.finishPage(page)

            BufferedOutputStream(FileOutputStream(destinationFile), IO_BUFFER_SIZE).use { out ->
                doc.writeTo(out)
            }
            destinationFile
        } finally {
            doc.close()
        }
    }

    private fun drawFullBanner(canvas: Canvas, paints: PdfPaints, title: String, subtitle: String) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, paints.fillGreen)
        canvas.drawRect(0f, 84f, PAGE_WIDTH.toFloat(), 88f, paints.fillGold)
        canvas.drawText("VKV'S PRIYA RESIDENCY", MARGIN, 28f, paints.bannerKicker)
        canvas.drawText(title, MARGIN, 51f, paints.bannerTitle)
        canvas.drawText(
            "4 × 2BHK Furnished Apartments · Kizhakkambalam–Pattimattom Rd, Kochi 683562 · +91 8606863931",
            MARGIN,
            66f,
            paints.bannerMeta
        )
        canvas.drawText(subtitle, MARGIN, 78f, paints.bannerSub)
    }

    private fun drawMiniHeader(canvas: Canvas, paints: PdfPaints, text: String) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 40f, paints.fillGreen)
        canvas.drawRect(0f, 38f, PAGE_WIDTH.toFloat(), 40f, paints.fillGold)
        canvas.drawText(text, MARGIN, 25f, paints.miniHeader)
    }

    private fun drawKpiStrip(
        canvas: Canvas,
        paints: PdfPaints,
        rect: RectF,
        top: Float,
        summary: PdfRegisterSummary
    ) {
        val gap = 8f
        val boxW = (CONTENT_WIDTH - gap * 3) / 4f
        val boxH = 46f

        val labels = arrayOf("ENTRIES / PHOTOS", "TOTAL GUESTS", "COLLECTED", "BALANCE DUE")
        val values = arrayOf(
            "${summary.totalEntries}  (${summary.attachedPhotoCount} photo${if (summary.attachedPhotoCount == 1) "" else "s"})",
            "${summary.totalGuests} guests",
            Formatters.formatInr(summary.totalCollected),
            Formatters.formatInr(summary.totalBalance)
        )
        for (idx in 0..3) {
            val left = MARGIN + idx * (boxW + gap)
            rect.set(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, 6f, 6f, paints.fillSage)
            canvas.drawRoundRect(rect, 6f, 6f, paints.strokeBorderMed)
            val valPaint = if (idx == 3 && summary.totalBalance > 0) paints.kpiWarn else paints.kpiGreen
            drawKpiBoxText(canvas, paints, left + 10f, top + 16f, labels[idx], values[idx], valPaint)
        }
    }

    private fun drawKpiBoxText(canvas: Canvas, paints: PdfPaints, x: Float, y: Float, label: String, value: String, valuePaint: Paint) {
        canvas.drawText(label, x, y, paints.kpiLabel)
        canvas.drawText(PdfFormatUtils.ellipsize(value, 22), x, y + 18f, valuePaint)
    }

    private fun drawTableHeader(
        canvas: Canvas,
        paints: PdfPaints,
        y: Float,
        colX: FloatArray,
        height: Float,
        headers: Array<String>
    ) {
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + height, paints.fillGreen)
        for (i in headers.indices) {
            canvas.drawText(headers[i], colX[i] + 4f, y + 14.5f, paints.tableHeader)
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        paints: PdfPaints,
        y: Float,
        height: Float,
        colX: FloatArray,
        entry: RoomRegistration,
        striped: Boolean
    ) {
        if (striped) {
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + height, paints.fillStripe)
        }
        canvas.drawLine(MARGIN, y + height, PAGE_WIDTH - MARGIN, y + height, paints.strokeBorderThin)

        val line1 = y + 13f
        val line2 = y + 24f

        canvas.drawText(entry.unitCode, colX[0] + 4f, line1 + 4f, paints.unitBold)

        canvas.drawText(PdfFormatUtils.ellipsize(entry.guestName, 24), colX[1] + 4f, line1, paints.rowPrimary)
        val phoneCity = listOf(entry.phone, entry.homeCity).filter { it.isNotBlank() }.joinToString(" · ")
        canvas.drawText(PdfFormatUtils.ellipsize(phoneCity.ifBlank { "—" }, 26), colX[1] + 4f, line2, paints.rowSecondary)

        canvas.drawText(Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay), colX[2] + 4f, line1, paints.rowPrimary)
        canvas.drawText("${entry.nights} night${if (entry.nights == 1L) "" else "s"} · ${entry.stayType}", colX[2] + 4f, line2, paints.rowSecondary)

        canvas.drawText("${entry.guestCount} guest${if (entry.guestCount == 1) "" else "s"}", colX[3] + 4f, line1, paints.rowPrimary)
        canvas.drawText(PdfFormatUtils.ellipsize(entry.bookingSource, 16), colX[3] + 4f, line2, paints.rowSecondary)

        val idLabel = if (entry.idProofPhotoPath.isNotBlank()) "${entry.idProofType} [IMG]" else entry.idProofType
        canvas.drawText(PdfFormatUtils.ellipsize(idLabel, 18), colX[4] + 4f, line1, paints.rowPrimary)
        canvas.drawText(PdfFormatUtils.ellipsize(entry.maskedIdNumber.ifBlank { "—" }, 18), colX[4] + 4f, line2, paints.rowSecondary)

        val rentText = if (entry.totalAmount > 0) Formatters.formatInr(entry.totalAmount) else "—"
        canvas.drawText(rentText, colX[5] + 4f, line1, paints.rowPrimary)
        canvas.drawText(
            "Pd ${Formatters.formatInr(entry.advancePaid)}",
            colX[5] + 4f,
            line2,
            if (entry.balanceDue > 0) paints.rowPaidWarn else paints.rowPaidGreen
        )

        canvas.drawText(PdfFormatUtils.ellipsize(entry.status, 11), colX[6] + 3f, line1, paints.rowStatus)
        canvas.drawText(PdfFormatUtils.ellipsize(entry.paymentStatus, 11), colX[6] + 3f, line2, paints.rowSecondary)
    }

    private fun drawPhotoAppendixCard(
        canvas: Canvas,
        paints: PdfPaints,
        reusableRect: RectF,
        reusableSrc: Rect,
        entry: RoomRegistration,
        photoFile: File,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        reusableRect.set(left, top, left + width, top + height)
        canvas.drawRoundRect(reusableRect, 8f, 8f, paints.fillCream)
        canvas.drawRoundRect(reusableRect, 8f, 8f, paints.strokeBorderStrong)

        canvas.drawText(
            PdfFormatUtils.ellipsize("${entry.unitCode} · ${entry.guestName}", 32),
            left + 10f,
            top + 18f,
            paints.photoTitle
        )
        val sub = "${entry.idProofType}${if (entry.idProofNumber.isNotBlank()) " · ${entry.idProofNumber}" else ""} · ${Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay)}"
        canvas.drawText(
            PdfFormatUtils.ellipsize(sub, 44),
            left + 10f,
            top + 31f,
            paints.photoSub
        )

        val imgTop = top + 40f
        val imgH = height - 50f
        val imgW = width - 20f
        val bmp = IdPhotoStorage.decodeBitmapFromFile(photoFile, maxEdgePx = APPENDIX_PHOTO_MAX_EDGE, useRgb565 = true)
        if (bmp != null) {
            try {
                drawBitmapFit(canvas, paints, reusableSrc, reusableRect, bmp, left + 10f, imgTop, imgW, imgH)
            } finally {
                bmp.recycle()
            }
        } else {
            canvas.drawText("Photo unavailable", left + 12f, imgTop + 24f, paints.bodyMuted)
        }
    }

    private fun drawField(canvas: Canvas, paints: PdfPaints, x: Float, y: Float, label: String, value: String, maxWidth: Float) {
        canvas.drawText(label.uppercase(), x, y, paints.fieldLabel)
        val approxChars = (maxWidth / 5.1f).toInt().coerceAtLeast(14)
        canvas.drawText(PdfFormatUtils.ellipsize(value, approxChars), x, y + 14f, paints.fieldValue)
    }

    private fun drawBitmapFit(
        canvas: Canvas,
        paints: PdfPaints,
        srcRect: Rect,
        dstRect: RectF,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val fit = PdfFormatUtils.fitAspectRect(bitmap.width, bitmap.height, left, top, width, height)
        srcRect.set(0, 0, bitmap.width, bitmap.height)
        dstRect.set(fit[0], fit[1], fit[2], fit[3])
        canvas.drawBitmap(bitmap, srcRect, dstRect, paints.bitmapPaint)
    }

    private fun drawFooter(canvas: Canvas, paints: PdfPaints, pageNumber: Int, generatedText: String) {
        val y = PAGE_HEIGHT - 20f
        canvas.drawLine(MARGIN, y - 12f, PAGE_WIDTH - MARGIN, y - 12f, paints.strokeBorderThin)
        canvas.drawText("VKV's Priya Residency · vkvspriyaresidency.in · Generated $generatedText", MARGIN, y, paints.footerLeft)
        val pageLabel = "Page $pageNumber"
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - paints.footerRight.measureText(pageLabel), y, paints.footerRight)
    }
}
