package `in`.vkvspriyaresidency.register

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import `in`.vkvspriyaresidency.register.backup.BackupScheduler
import `in`.vkvspriyaresidency.register.backup.BackupSerializer
import `in`.vkvspriyaresidency.register.backup.DriveBackupFile
import `in`.vkvspriyaresidency.register.backup.GoogleDriveRestClient
import `in`.vkvspriyaresidency.register.backup.LocalExportHelper
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.BackupStatusState
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.time.LocalDate

class RegisterViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PriyaRegisterApp
    private val dao = app.database.registrationDao()
    private val prefs = app.backupPrefs
    private val driveClient = GoogleDriveRestClient(application, prefs)

    val allEntries: StateFlow<List<RoomRegistration>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow("All")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _backupState = MutableStateFlow(prefs.load())
    val backupState: StateFlow<BackupStatusState> = _backupState.asStateFlow()

    private val _driveFiles = MutableStateFlow<List<DriveBackupFile>>(emptyList())
    val driveFiles: StateFlow<List<DriveBackupFile>> = _driveFiles.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast = _toast.asSharedFlow()

    val filteredEntries: StateFlow<List<RoomRegistration>> = combine(
        allEntries, _searchQuery, _statusFilter
    ) { entries, query, filter ->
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
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setStatusFilter(filter: String) {
        _statusFilter.value = filter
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
                    `in`.vkvspriyaresidency.register.util.IdPhotoStorage.deletePhoto(
                        app,
                        previous.idProofPhotoPath
                    )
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
                `in`.vkvspriyaresidency.register.util.IdPhotoStorage.deletePhoto(app, entry.idProofPhotoPath)
            }
            _toast.tryEmit("Deleted entry for ${entry.guestName}")
        }
    }

    fun clearAllEntries() {
        viewModelScope.launch {
            dao.deleteAll()
            `in`.vkvspriyaresidency.register.util.IdPhotoStorage.clearAllPhotos(app)
            _toast.tryEmit("All registration entries cleared")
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
                    checkInEpochDay = today - 8,
                    checkOutEpochDay = today - 6,
                    stayType = "Daily",
                    bookingSource = "MakeMyTrip",
                    idProofType = "Passport",
                    idProofNumber = "Z4829103",
                    homeCity = "Chennai",
                    purposeOfVisit = "Family Function",
                    totalAmount = 5200.0,
                    advancePaid = 5200.0,
                    paymentMode = "Online Portal",
                    status = "Checked Out"
                )
            )
            dao.insertAll(samples)
            _toast.tryEmit("Added 4 sample entries")
        }
    }

    // -----------------------------------------------------------
    // Backup & Google Drive Controls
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
        _toast.tryEmit(if (wifiOnly) "Backups restricted to Wi-Fi" else "Backups allowed on Wi-Fi or mobile data")
    }

    fun onGoogleSignInSuccess(email: String) {
        prefs.setConnectedEmail(email)
        _backupState.value = prefs.load()
        _toast.tryEmit("Connected Google Drive: $email")
        loadDriveBackups()
    }

    fun disconnectGoogleDrive() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
        GoogleSignIn.getClient(app, gso).signOut()
        prefs.setConnectedEmail(null)
        prefs.setDriveFolderId(null)
        _driveFiles.value = emptyList()
        _backupState.value = prefs.load()
        _toast.tryEmit("Disconnected Google Drive")
    }

    fun runBackupNow() {
        BackupScheduler.runNow(app)
        _toast.tryEmit("Backup started — check status in a few seconds")
        viewModelScope.launch {
            kotlinx.coroutines.delay(3500)
            refreshBackupState()
        }
    }

    fun loadDriveBackups() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                _driveFiles.value = driveClient.listJsonBackups()
            } catch (ex: Exception) {
                _toast.tryEmit(ex.message ?: "Could not load Google Drive backups")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreFromDrive(file: DriveBackupFile) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = driveClient.downloadTextFile(file.id)
                val restored = BackupSerializer.fromJson(json)
                dao.replaceAll(restored)
                _toast.tryEmit("Restored ${restored.size} entries from ${file.name}")
            } catch (ex: Exception) {
                _toast.tryEmit("Restore failed: ${ex.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreFromLocalUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: throw IllegalStateException("Unable to read selected file")
                }
                val restored = BackupSerializer.fromJson(json)
                dao.replaceAll(restored)
                _toast.tryEmit("Restored ${restored.size} entries from file")
            } catch (ex: Exception) {
                _toast.tryEmit("Invalid backup file: ${ex.message}")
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
