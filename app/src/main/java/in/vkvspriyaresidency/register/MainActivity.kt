package `in`.vkvspriyaresidency.register

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.ui.screens.BackupScreen
import `in`.vkvspriyaresidency.register.ui.screens.RegisterScreen
import `in`.vkvspriyaresidency.register.ui.screens.RegistrationFormScreen
import `in`.vkvspriyaresidency.register.ui.screens.RoomsOverviewScreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.PriyaRegisterTheme
import kotlinx.coroutines.launch

private enum class AppTab(val label: String, val icon: ImageVector) {
    REGISTER("Register", Icons.AutoMirrored.Outlined.ReceiptLong),
    ROOMS("Rooms", Icons.Outlined.Apartment),
    BACKUP("Backup", Icons.Outlined.CloudUpload)
}

class MainActivity : ComponentActivity() {
    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional notification permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            PriyaRegisterTheme {
                PriyaRegisterRoot()
            }
        }
    }
}

@Composable
private fun PriyaRegisterRoot(vm: RegisterViewModel = viewModel()) {
    val allEntries by vm.allEntries.collectAsStateWithLifecycle()
    val filteredEntries by vm.filteredEntries.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val statusFilter by vm.statusFilter.collectAsStateWithLifecycle()
    val sortOption by vm.sortOption.collectAsStateWithLifecycle()
    val monthFilter by vm.monthFilter.collectAsStateWithLifecycle()
    val availableMonths by vm.availableMonths.collectAsStateWithLifecycle()
    val backupState by vm.backupState.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val photoCount = remember(allEntries) { allEntries.count { it.idProofPhotoPath.isNotBlank() } }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(AppTab.REGISTER) }
    var selectedRoomsUnit by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<RoomRegistration?>(null) }
    var defaultUnit by remember { mutableStateOf("1A1") }

    LaunchedEffect(Unit) {
        vm.toast.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showForm) {
        RegistrationFormScreen(
            existing = editingEntry,
            defaultUnit = defaultUnit,
            onSave = { entry ->
                vm.saveRegistration(entry)
                showForm = false
                editingEntry = null
            },
            onCancel = {
                showForm = false
                editingEntry = null
            }
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BrandCream,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentTab != AppTab.BACKUP) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingEntry = null
                        defaultUnit = if (currentTab == AppTab.ROOMS) selectedRoomsUnit ?: "1A1" else "1A1"
                        showForm = true
                    },
                    containerColor = BrandGreen,
                    contentColor = BrandCream,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text("New Entry") }
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (currentTab == tab && tab == AppTab.ROOMS) {
                                selectedRoomsUnit = null
                            }
                            currentTab = tab
                            if (tab == AppTab.BACKUP) vm.refreshBackupState()
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandGreen,
                            selectedTextColor = BrandGreen,
                            indicatorColor = BrandSage,
                            unselectedIconColor = BrandMuted,
                            unselectedTextColor = BrandMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (currentTab) {
            AppTab.REGISTER -> RegisterScreen(
                allEntries = allEntries,
                filteredEntries = filteredEntries,
                searchQuery = searchQuery,
                statusFilter = statusFilter,
                sortOption = sortOption,
                selectedMonth = monthFilter,
                availableMonths = availableMonths,
                onSearchChange = vm::setSearchQuery,
                onFilterChange = vm::setStatusFilter,
                onSortChange = vm::setSortOption,
                onMonthChange = vm::setMonthFilter,
                onEditEntry = { entry ->
                    editingEntry = entry
                    defaultUnit = entry.unitCode
                    showForm = true
                },
                onCheckOut = vm::markCheckedOut,
                onMarkPaid = vm::markPaid,
                onDelete = vm::deleteEntry,
                onExportPdf = { vm.exportRegisterPdf(useCurrentFilter = true, includePhotos = true) },
                onExportGuestPdf = vm::exportGuestSlipPdf,
                onShareCustomerBill = vm::shareCustomerBillPdf,
                contentPadding = padding
            )

            AppTab.ROOMS -> RoomsOverviewScreen(
                allEntries = allEntries,
                availableMonths = availableMonths,
                selectedUnit = selectedRoomsUnit,
                onSelectUnit = { selectedRoomsUnit = it },
                onAddForUnit = { unit ->
                    editingEntry = null
                    defaultUnit = unit
                    showForm = true
                },
                onEditEntry = { entry ->
                    editingEntry = entry
                    defaultUnit = entry.unitCode
                    showForm = true
                },
                onCheckOut = vm::markCheckedOut,
                onMarkPaid = vm::markPaid,
                onDelete = vm::deleteEntry,
                onExportUnitPdf = vm::exportUnitPdf,
                onExportGuestPdf = vm::exportGuestSlipPdf,
                onShareCustomerBill = vm::shareCustomerBillPdf,
                contentPadding = padding
            )

            AppTab.BACKUP -> BackupScreen(
                entryCount = allEntries.size,
                photoCount = photoCount,
                backupState = backupState,
                isBusy = isBusy,
                onToggleWeekly = vm::setWeeklyBackupEnabled,
                onToggleWifiOnly = vm::setWifiOnly,
                onBackupFolderPicked = vm::onBackupFolderPicked,
                onClearBackupFolder = vm::clearBackupFolder,
                onBackupNow = vm::runBackupNow,
                onShareFullBackup = vm::shareFullBackupZip,
                onRestoreBackupUri = vm::restoreFromBackupUri,
                onExportPdf = { includePhotos ->
                    vm.exportRegisterPdf(useCurrentFilter = false, includePhotos = includePhotos)
                },
                onExportCsv = vm::exportCsv,
                onExportJson = vm::exportJson,
                onExportDb = vm::exportSqliteDb,
                onAddSamples = vm::addSampleEntries,
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                contentPadding = padding
            )
        }
    }
}
