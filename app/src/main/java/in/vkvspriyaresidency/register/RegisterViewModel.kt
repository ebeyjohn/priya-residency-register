package `in`.vkvspriyaresidency.register

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import `in`.vkvspriyaresidency.register.backup.BackupArchiveManager
import `in`.vkvspriyaresidency.register.backup.BackupScheduler
import `in`.vkvspriyaresidency.register.backup.CustomerInvoiceOptions
import `in`.vkvspriyaresidency.register.backup.LocalExportHelper
import `in`.vkvspriyaresidency.register.data.BackupStatusState
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.util.IdPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SortOption(val label: String) {
    CHECK_IN_DESC("Newest Date"),
    CHECK_IN_ASC("Oldest Date"),
    RECENTLY_ADDED("Recently Added"),
    NAME_ASC("Name (A–Z)"),
    AMOUNT_DESC("Amount (High–Low)")
}

fun List<RoomRegistration>.applySortAndMonth(
    sortOption: SortOption,
    monthFilter: YearMonth?
): List<RoomRegistration> {
    val byMonth = if (monthFilter == null) {
        this
    } else {
        filter { entry ->
            val d = LocalDate.ofEpochDay(entry.checkInEpochDay)
            d.year == monthFilter.year && d.monthValue == monthFilter.monthValue
        }
    }
    return when (sortOption) {
        SortOption.CHECK_IN_DESC -> byMonth.sortedWith(
            compareByDescending<RoomRegistration> { it.checkInEpochDay }.thenByDescending { it.id }
        )
        SortOption.CHECK_IN_ASC -> byMonth.sortedWith(
            compareBy<RoomRegistration> { it.checkInEpochDay }.thenBy { it.id }
        )
        SortOption.RECENTLY_ADDED -> byMonth.sortedByDescending { it.createdAtMillis }
        SortOption.NAME_ASC -> byMonth.sortedBy { it.guestName.lowercase(Locale.ENGLISH) }
        SortOption.AMOUNT_DESC -> byMonth.sortedWith(
            compareByDescending<RoomRegistration> { it.totalAmount }.thenByDescending { it.checkInEpochDay }
        )
    }
}

private val monthLabelFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)

fun formatYearMonth(ym: YearMonth?): String = ym?.format(monthLabelFormatter) ?: "All Months"

class RegisterViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PriyaRegisterApp
    private val dao = app.database.registrationDao()
    private val prefs = app.backupPrefs

    val allEntries: StateFlow<List<RoomRegistration>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow("All")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _monthFilter = MutableStateFlow<YearMonth?>(null)
    val monthFilter: StateFlow<YearMonth?> = _monthFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.CHECK_IN_DESC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _backupState = MutableStateFlow(prefs.load())
    val backupState: StateFlow<BackupStatusState> = _backupState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast = _toast.asSharedFlow()

    val availableMonths: StateFlow<List<YearMonth>> = allEntries
        .map { entries ->
            val set = LinkedHashSet<YearMonth>()
            set.add(YearMonth.now())
            entries.forEach { e ->
                val d = LocalDate.ofEpochDay(e.checkInEpochDay)
                set.add(YearMonth.of(d.year, d.monthValue))
            }
            set.sortedDescending()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf(YearMonth.now()))

    val filteredEntries: StateFlow<List<RoomRegistration>> = combine(
        allEntries, _searchQuery, _statusFilter, _monthFilter, _sortOption
    ) { entries, query, filter, month, sort ->
        val q = query.trim().lowercase()
        entries.filter { e ->
            val matchesFilter = filter == "All" || e.status == filter
            val matchesQuery = q.isEmpty() ||
                e.guestName.lowercase().contains(q) ||
                e.phone.lowercase().contains(q) ||
                e.unitCode.lowercase().contains(q) ||
                e.bookingSource.lowercase().contains(q) ||
                e.idProofNumber.lowercase().contains(q) ||
                e.homeCity.lowercase().contains(q) ||
                e.vehicleNumber.lowercase().contains(q)
            matchesFilter && matchesQuery
        }.applySortAndMonth(sortOption = sort, monthFilter = month)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setStatusFilter(filter: String) {
        _statusFilter.value = filter
    }

    fun setMonthFilter(month: YearMonth?) {
        _monthFilter.value = month
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun refreshBackupState() {
        _backupState.value = prefs.load()
    }

    fun saveRegistration(entry: RoomRegistration) {
        viewModelScope.launch {
            val stamped = entry.copy(updatedAtMillis = System.currentTimeMillis())
            if (entry.id == 0L) {
                dao.insert(stamped)
                _toast.tryEmit("Registration saved for ${entry.unitCode}")
            } else {
                val previous = allEntries.value.firstOrNull { it.id == entry.id }
                dao.update(stamped)
                if (previous != null &&
                    previous.idProofPhotoPath.isNotBlank() &&
                    previous.idProofPhotoPath != entry.idProofPhotoPath
                ) {
                    IdPhotoStorage.deletePhoto(app, previous.idProofPhotoPath)
                }
                _toast.tryEmit("Updated ${entry.guestName}'s entry")
            }
        }
    }

    fun markCheckedOut(entry: RoomRegistration) {
        viewModelScope.launch {
            dao.update(entry.copy(status = "Checked Out", updatedAtMillis = System.currentTimeMillis()))
            _toast.tryEmit("${entry.guestName} marked Checked Out (${entry.unitCode})")
        }
    }

    fun markPaid(entry: RoomRegistration) {
        viewModelScope.launch {
            dao.update(entry.copy(advancePaid = entry.totalAmount, updatedAtMillis = System.currentTimeMillis()))
            _toast.tryEmit("Marked Paid for ${entry.guestName}")
        }
    }

    fun deleteEntry(entry: RoomRegistration) {
        viewModelScope.launch {
            dao.delete(entry)
            if (entry.idProofPhotoPath.isNotBlank()) {
                IdPhotoStorage.deletePhoto(app, entry.idProofPhotoPath)
            }
            _toast.tryEmit("Deleted entry for ${entry.guestName}")
        }
    }

    fun addSampleEntries() {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val samples = listOf(
                RoomRegistration(
                    unitCode = "1A1",
                    guestName = "Arun Nair",
                    phone = "9847012345",
                    guestCount = 4,
                    checkInEpochDay = today - 1,
                    checkOutEpochDay = today + 2,
                    stayType = "Daily",
                    bookingSource = "WhatsApp / Direct",
                    idProofType = "Aadhaar",
                    idProofNumber = "482910443921",
                    homeCity = "Thrissur",
                    purposeOfVisit = "Wonderla Family Trip",
                    vehicleNumber = "KL 08 AB 1234",
                    totalAmount = 7500.0,
                    advancePaid = 3000.0,
                    paymentMode = "UPI",
                    status = "Checked In",
                    notes = "Requested early check-in"
                ),
                RoomRegistration(
                    unitCode = "2A1",
                    guestName = "Meera Krishnan",
                    phone = "9446098765",
                    guestCount = 2,
                    checkInEpochDay = today - 5,
                    checkOutEpochDay = today + 25,
                    stayType = "Monthly",
                    bookingSource = "WhatsApp / Direct",
                    idProofType = "Aadhaar",
                    idProofNumber = "623490128840",
                    homeCity = "Coimbatore",
                    purposeOfVisit = "Work - Infopark Kakkanad",
                    vehicleNumber = "TN 38 CK 4410",
                    totalAmount = 22000.0,
                    advancePaid = 22000.0,
                    paymentMode = "Bank Transfer",
                    status = "Checked In",
                    notes = "Monthly rent paid on arrival"
                ),
                RoomRegistration(
                    unitCode = "1A2",
                    guestName = "Rahul Menon",
                    phone = "9895123456",
                    guestCount = 5,
                    checkInEpochDay = today + 2,
                    checkOutEpochDay = today + 4,
                    stayType = "Daily",
                    bookingSource = "Airbnb",
                    idProofType = "Driving License",
                    idProofNumber = "KL41202100491",
                    homeCity = "Bengaluru",
                    purposeOfVisit = "Wonderla & Weekend",
                    totalAmount = 5600.0,
                    advancePaid = 5600.0,
                    paymentMode = "Online Portal",
                    status = "Upcoming"
                ),
                RoomRegistration(
                    unitCode = "2A2",
                    guestName = "Divya Varma",
                    phone = "9745001122",
                    guestCount = 3,
                    checkInEpochDay = today - 35,
                    checkOutEpochDay = today - 31,
                    stayType = "Daily",
                    bookingSource = "MakeMyTrip",
                    idProofType = "Passport",
                    idProofNumber = "Z4829103",
                    homeCity = "Chennai",
                    purposeOfVisit = "Family Function",
                    totalAmount = 11200.0,
                    advancePaid = 11200.0,
                    paymentMode = "Online Portal",
                    status = "Checked Out"
                )
            )
            dao.insertAll(samples)
            _toast.tryEmit("Added 4 sample entries")
        }
    }

    // -----------------------------------------------------------
    // Simple Complete Backup (.zip with entries + all ID photos)
    // -----------------------------------------------------------
    fun setWeeklyBackupEnabled(enabled: Boolean) {
        prefs.setWeeklyEnabled(enabled)
        val updated = prefs.load()
        _backupState.value = updated
        BackupScheduler.scheduleWeekly(app, enabled, updated.wifiOnly)
        _toast.tryEmit(if (enabled) "Weekly auto-backup enabled (every 7 days)" else "Weekly auto-backup paused")
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        prefs.setWifiOnly(wifiOnly)
        val updated = prefs.load()
        _backupState.value = updated
        BackupScheduler.scheduleWeekly(app, updated.weeklyEnabled, wifiOnly)
        _toast.tryEmit(if (wifiOnly) "Scheduled backups set to Wi-Fi only" else "Scheduled backups allowed anytime")
    }

    fun onBackupFolderPicked(uri: Uri) {
        val label = BackupArchiveManager.getFriendlyFolderLabel(uri)
        prefs.setBackupFolder(uri.toString(), label)
        _backupState.value = prefs.load()
        _toast.tryEmit("Backup folder set to \"$label\" — backing up weekly!")
        runBackupNow()
    }

    fun clearBackupFolder() {
        prefs.setBackupFolder(null, null)
        _backupState.value = prefs.load()
        _toast.tryEmit("Removed automatic backup folder")
    }

    fun runBackupNow() {
        BackupScheduler.runNow(app)
        _toast.tryEmit("Creating full backup (.zip with ID photos)…")
        viewModelScope.launch {
            delay(2500)
            refreshBackupState()
        }
    }

    fun shareFullBackupZip() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val summary = LocalExportHelper.exportAndShareFullBackupZip(app, app.database)
                val photoText = if (summary.photoCount == 1) "1 ID photo" else "${summary.photoCount} ID photos"
                prefs.recordBackupResult(
                    success = true,
                    summary = "Shared full backup (${summary.entryCount} entries + $photoText)",
                    fileName = summary.file.name
                )
                refreshBackupState()
            } catch (ex: Exception) {
                _toast.tryEmit("Backup share failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreFromBackupUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        BackupArchiveManager.restoreFromStream(app, stream)
                    } ?: throw IllegalStateException("Unable to read selected backup file")
                }
                dao.replaceAll(result.entries)
                val msg = if (result.wasZipArchive) {
                    "Restored ${result.entries.size} entries and ${result.restoredPhotoCount} ID photo${if (result.restoredPhotoCount == 1) "" else "s"}"
                } else {
                    "Restored ${result.entries.size} entries from legacy JSON backup"
                }
                _toast.tryEmit(msg)
            } catch (ex: Exception) {
                _toast.tryEmit("Restore failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportRegisterPdf(useCurrentFilter: Boolean = false, includePhotos: Boolean = true) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val entries = if (useCurrentFilter) filteredEntries.value else allEntries.value
                val filterLabel = if (useCurrentFilter) {
                    val parts = buildList {
                        _monthFilter.value?.let { add(formatYearMonth(it)) }
                        if (statusFilter.value != "All") add(statusFilter.value)
                        val q = searchQuery.value.trim()
                        if (q.isNotEmpty()) add("\"$q\"")
                        if (_sortOption.value != SortOption.CHECK_IN_DESC) add(_sortOption.value.label)
                    }
                    if (parts.isEmpty()) "All Entries" else parts.joinToString(" · ")
                } else {
                    "All Entries"
                }
                LocalExportHelper.exportAndShareRegisterPdf(app, entries, filterLabel, includePhotos)
            } catch (ex: Exception) {
                _toast.tryEmit("PDF export failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportUnitPdf(unitCode: String, entries: List<RoomRegistration>, label: String = "Apartment $unitCode") {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                LocalExportHelper.exportAndShareRegisterPdf(app, entries, label, includePhotos = true)
            } catch (ex: Exception) {
                _toast.tryEmit("PDF export failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportGuestSlipPdf(entry: RoomRegistration) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                LocalExportHelper.exportAndShareGuestSlipPdf(app, entry)
            } catch (ex: Exception) {
                _toast.tryEmit("Guest slip PDF failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun shareCustomerBillPdf(entry: RoomRegistration, options: CustomerInvoiceOptions = CustomerInvoiceOptions()) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                LocalExportHelper.exportAndShareCustomerBillPdf(app, entry, options)
            } catch (ex: Exception) {
                _toast.tryEmit("Invoice PDF failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            try {
                LocalExportHelper.exportAndShareCsv(app, app.database)
            } catch (ex: Exception) {
                _toast.tryEmit("CSV export failed: ${ex.message}")
            }
        }
    }

    fun exportJson() {
        viewModelScope.launch {
            try {
                LocalExportHelper.exportAndShareJson(app, app.database)
            } catch (ex: Exception) {
                _toast.tryEmit("JSON export failed: ${ex.message}")
            }
        }
    }

    fun exportSqliteDb() {
        viewModelScope.launch {
            try {
                LocalExportHelper.exportAndShareSqliteDb(app, app.database)
            } catch (ex: Exception) {
                _toast.tryEmit("Database export failed: ${ex.message}")
            }
        }
    }
}
