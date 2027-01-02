package `in`.vkvspriyaresidency.register.backup

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import `in`.vkvspriyaresidency.register.data.AppDatabase
import `in`.vkvspriyaresidency.register.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets

object LocalExportHelper {
    suspend fun exportAndShareFullBackupZip(
        context: Context,
        db: AppDatabase
    ): BackupArchiveSummary = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(cacheDir, "vkv_backup_${Formatters.fileTimestamp()}.zip")
        val summary = BackupArchiveManager.createFullBackupZip(context, db, file)
        withContext(Dispatchers.Main) {
            shareFile(
                context = context,
                file = file,
                mimeType = "application/zip",
                title = "Save / Share Full Backup (Entries + ID Photos)"
            )
        }
        summary
    }

    suspend fun exportAndShareRegisterPdf(
        context: Context,
        entries: List<`in`.vkvspriyaresidency.register.data.RoomRegistration>,
        filterLabel: String = "All Entries",
        includePhotos: Boolean = true
    ): File = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(cacheDir, "vkv_register_${Formatters.fileTimestamp()}.pdf")
        PdfReportExporter.generateRegisterPdf(context, entries, file, filterLabel, includePhotos)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/pdf", "Save / Share Room Register PDF")
        }
        file
    }

    suspend fun exportAndShareGuestSlipPdf(
        context: Context,
        entry: `in`.vkvspriyaresidency.register.data.RoomRegistration
    ): File = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val slug = PdfFormatUtils.sanitizeFileSlug(entry.guestName)
        val file = File(cacheDir, "vkv_slip_${entry.unitCode}_${slug}_${Formatters.fileTimestamp()}.pdf")
        PdfReportExporter.generateGuestSlipPdf(context, entry, file)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/pdf", "Save / Share Guest Registration Slip PDF")
        }
        file
    }

    suspend fun generateCustomerBillFile(
        context: Context,
        entry: `in`.vkvspriyaresidency.register.data.RoomRegistration,
        options: CustomerInvoiceOptions = CustomerInvoiceOptions()
    ): File = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val slug = PdfFormatUtils.sanitizeFileSlug(entry.guestName)
        val invNo = PdfFormatUtils.computeBillNumber(entry).removePrefix("#")
        val file = File(cacheDir, "${invNo}_Invoice_${entry.unitCode}_${slug}.pdf")
        PdfReportExporter.generateCustomerBillPdf(context, entry, file, options)
    }

    suspend fun exportAndShareCustomerBillPdf(
        context: Context,
        entry: `in`.vkvspriyaresidency.register.data.RoomRegistration,
        options: CustomerInvoiceOptions = CustomerInvoiceOptions()
    ): File = withContext(Dispatchers.IO) {
        val file = generateCustomerBillFile(context, entry, options)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/pdf", "Share Customer Invoice PDF")
        }
        file
    }

    suspend fun printCustomerBill(
        activityContext: Context,
        entry: `in`.vkvspriyaresidency.register.data.RoomRegistration,
        options: CustomerInvoiceOptions = CustomerInvoiceOptions()
    ): File = withContext(Dispatchers.IO) {
        val file = generateCustomerBillFile(activityContext, entry, options)
        val invNo = PdfFormatUtils.computeBillNumber(entry)
        withContext(Dispatchers.Main) {
            val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager
            val jobName = "$invNo - ${entry.guestName}"
            val attributes = android.print.PrintAttributes.Builder()
                .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(android.print.PrintAttributes.COLOR_MODE_COLOR)
                .build()
            printManager.print(jobName, PdfFilePrintAdapter(file, jobName), attributes)
        }
        file
    }

    suspend fun exportAndShareCsv(context: Context, db: AppDatabase) = withContext(Dispatchers.IO) {
        val entries = db.registrationDao().getAllOnce()
        val csv = BackupSerializer.toCsv(entries)
        val file = File(File(context.cacheDir, "backups").apply { mkdirs() }, "vkv_register_${Formatters.fileTimestamp()}.csv")
        file.writeText(csv, StandardCharsets.UTF_8)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "text/csv", "Share Room Register CSV")
        }
    }

    suspend fun exportAndShareJson(context: Context, db: AppDatabase) = withContext(Dispatchers.IO) {
        val entries = db.registrationDao().getAllOnce()
        val json = BackupSerializer.toJson(entries)
        val file = File(File(context.cacheDir, "backups").apply { mkdirs() }, "vkv_register_${Formatters.fileTimestamp()}.json")
        file.writeText(json, StandardCharsets.UTF_8)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/json", "Save / Share JSON Backup")
        }
    }

    suspend fun exportAndShareSqliteDb(context: Context, db: AppDatabase) = withContext(Dispatchers.IO) {
        val file = File(File(context.cacheDir, "backups").apply { mkdirs() }, "vkv_register_${Formatters.fileTimestamp()}.db")
        db.copyDatabaseSnapshotTo(file)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/x-sqlite3", "Save / Share SQLite Database")
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
