package `in`.vkvspriyaresidency.register.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.SortOption
import `in`.vkvspriyaresidency.register.backup.CustomerInvoiceOptions
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.ui.components.CustomerBillDialog
import `in`.vkvspriyaresidency.register.ui.components.IdProofPhotoDialog
import `in`.vkvspriyaresidency.register.ui.components.KpiMiniCard
import `in`.vkvspriyaresidency.register.ui.components.RegistrationCard
import `in`.vkvspriyaresidency.register.ui.components.SortAndMonthBar
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.util.Formatters
import java.time.YearMonth

private val STATUS_FILTER_OPTIONS = listOf("All", "Checked In", "Upcoming", "Checked Out", "Cancelled")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    allEntries: List<RoomRegistration>,
    filteredEntries: List<RoomRegistration>,
    searchQuery: String,
    statusFilter: String,
    sortOption: SortOption,
    selectedMonth: YearMonth?,
    availableMonths: List<YearMonth>,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onMonthChange: (YearMonth?) -> Unit,
    onEditEntry: (RoomRegistration) -> Unit,
    onCheckOut: (RoomRegistration) -> Unit,
    onMarkPaid: (RoomRegistration) -> Unit,
    onDelete: (RoomRegistration) -> Unit,
    onExportPdf: () -> Unit,
    onExportGuestPdf: (RoomRegistration) -> Unit,
    onShareCustomerBill: (RoomRegistration, CustomerInvoiceOptions) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<RoomRegistration?>(null) }
    var viewingPhotoEntry by remember { mutableStateOf<RoomRegistration?>(null) }
    var billingEntry by remember { mutableStateOf<RoomRegistration?>(null) }

    val activeToday = remember(allEntries) { allEntries.filter { it.isActiveToday() } }
    val occupiedUnits = remember(activeToday) { activeToday.map { it.unitCode }.toSet() }
    val inHouseGuests = remember(activeToday) { activeToday.sumOf { it.guestCount } }
    val monthRevenue = remember(allEntries) {
        allEntries.filter { it.isInCurrentMonth() && it.status != "Cancelled" }.sumOf { it.advancePaid }
    }
    val formattedMonthRevenue = remember(monthRevenue) { Formatters.formatInr(monthRevenue) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand Title Header
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VKV'S PRIYA RESIDENCY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Room Register",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // KPI Strip
        item(key = "kpi", contentType = "kpi") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiMiniCard(
                    value = "${occupiedUnits.size} / 4",
                    label = "Active Units",
                    highlight = true,
                    modifier = Modifier.weight(1f)
                )
                KpiMiniCard(
                    value = "$inHouseGuests / ${AppConstants.TOTAL_MAX_GUESTS}",
                    label = "Guests Now",
                    modifier = Modifier.weight(1f)
                )
                KpiMiniCard(
                    value = formattedMonthRevenue,
                    label = "This Month",
                    modifier = Modifier.weight(1.25f)
                )
            }
        }

        // Search Box
        item(key = "search", contentType = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search guest, phone, room, ID, city…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = BrandGreen,
                    unfocusedBorderColor = BrandBorder
                )
            )
        }

        // Month Filter + Sort Bar
        item(key = "sort_month", contentType = "sort_month") {
            SortAndMonthBar(
                sortOption = sortOption,
                selectedMonth = selectedMonth,
                availableMonths = availableMonths,
                onSortChange = onSortChange,
                onMonthChange = onMonthChange
            )
        }

        // Status Filter Chips
        item(key = "status_chips", contentType = "status_chips") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                STATUS_FILTER_OPTIONS.forEach { filter ->
                    val selected = statusFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandGreen,
                            selectedLabelColor = BrandCream,
                            containerColor = Color.White
                        )
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandSage),
                    border = BorderStroke(1.dp, Color(0xFFCBD9CE))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (allEntries.isEmpty()) "No room entries yet" else "No matching entries",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandGreen
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (allEntries.isEmpty()) {
                                "Tap + New Entry to register your first guest. All entries stay saved offline on this device and back up weekly."
                            } else {
                                "Try clearing the month filter, search box, or status filter."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandMuted
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredEntries,
                key = { it.id },
                contentType = { "registration_card" }
            ) { entry ->
                RegistrationCard(
                    entry = entry,
                    onEdit = { onEditEntry(entry) },
                    onCheckOut = { onCheckOut(entry) },
                    onMarkPaid = { onMarkPaid(entry) },
                    onDelete = { pendingDelete = entry },
                    onViewIdPhoto = { viewingPhotoEntry = entry },
                    onExportGuestPdf = { onExportGuestPdf(entry) },
                    onPrintBill = { billingEntry = entry },
                    onCall = {
                        if (entry.phone.isNotBlank()) {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${entry.phone.trim()}"))
                            )
                        }
                    },
                    onWhatsApp = {
                        if (entry.phone.isNotBlank()) {
                            val num = Formatters.normalizePhoneForWhatsApp(entry.phone)
                            val msg = Uri.encode(
                                "Hello ${entry.guestName}, welcome to VKV's Priya Residency (Unit ${entry.unitCode})!"
                            )
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=$msg"))
                            )
                        }
                    }
                )
            }
        }
    }

    billingEntry?.let { entry ->
        CustomerBillDialog(
            entry = entry,
            onSharePdf = { opts -> onShareCustomerBill(entry, opts) },
            onDismiss = { billingEntry = null }
        )
    }

    viewingPhotoEntry?.let { entry ->
        val idMeta = buildList {
            add(entry.unitCode)
            if (entry.idProofType.isNotBlank()) add(entry.idProofType)
            if (entry.idProofNumber.isNotBlank()) add(entry.idProofNumber)
        }.joinToString(" · ")
        IdProofPhotoDialog(
            fileName = entry.idProofPhotoPath,
            title = "${entry.guestName} — ID Proof",
            subtitle = idMeta,
            onDismiss = { viewingPhotoEntry = null }
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete entry?") },
            text = { Text("Remove ${entry.guestName} (${entry.unitCode}) from the local register?") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(entry)
                    pendingDelete = null
                }) {
                    Text("Delete", color = StatusErrorText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
