package `in`.vkvspriyaresidency.register.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import `in`.vkvspriyaresidency.register.applySortAndMonth
import `in`.vkvspriyaresidency.register.backup.CustomerInvoiceOptions
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.formatYearMonth
import `in`.vkvspriyaresidency.register.ui.components.CustomerBillDialog
import `in`.vkvspriyaresidency.register.ui.components.IdProofPhotoDialog
import `in`.vkvspriyaresidency.register.ui.components.KpiMiniCard
import `in`.vkvspriyaresidency.register.ui.components.RegistrationCard
import `in`.vkvspriyaresidency.register.ui.components.SortAndMonthBar
import `in`.vkvspriyaresidency.register.ui.components.StatusPill
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RoomsOverviewScreen(
    allEntries: List<RoomRegistration>,
    availableMonths: List<YearMonth>,
    selectedUnit: String?,
    onSelectUnit: (String?) -> Unit,
    onAddForUnit: (String) -> Unit,
    onEditEntry: (RoomRegistration) -> Unit,
    onCheckOut: (RoomRegistration) -> Unit,
    onMarkPaid: (RoomRegistration) -> Unit,
    onDelete: (RoomRegistration) -> Unit,
    onExportUnitPdf: (unitCode: String, entries: List<RoomRegistration>, label: String) -> Unit,
    onExportGuestPdf: (RoomRegistration) -> Unit,
    onShareCustomerBill: (RoomRegistration, CustomerInvoiceOptions) -> Unit,
    contentPadding: PaddingValues
) {
    if (selectedUnit != null) {
        ApartmentBookingsView(
            unitCode = selectedUnit,
            allEntries = allEntries,
            availableMonths = availableMonths,
            onBack = { onSelectUnit(null) },
            onAddForUnit = { onAddForUnit(selectedUnit) },
            onEditEntry = onEditEntry,
            onCheckOut = onCheckOut,
            onMarkPaid = onMarkPaid,
            onDelete = onDelete,
            onExportUnitPdf = onExportUnitPdf,
            onExportGuestPdf = onExportGuestPdf,
            onShareCustomerBill = onShareCustomerBill,
            contentPadding = contentPadding
        )
        return
    }

    val today = remember { LocalDate.now() }
    val monthLabel = remember {
        "${today.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${today.year}"
    }
    val thisMonth = remember(allEntries) {
        allEntries.filter { it.isInCurrentMonth(today) && it.status != "Cancelled" }
    }
    val totalCollected = remember(thisMonth) { thisMonth.sumOf { it.advancePaid } }
    val totalPending = remember(thisMonth) { thisMonth.sumOf { it.balanceDue } }
    val totalGuests = remember(thisMonth) { thisMonth.sumOf { it.guestCount } }
    val bySource = remember(thisMonth) {
        thisMonth.groupBy { it.bookingSource }
            .mapValues { (_, list) -> list.size to list.sumOf { it.totalAmount } }
            .toList()
            .sortedByDescending { it.second.first }
    }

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
        item(key = "rooms_header") {
            Column {
                Text(
                    text = "4 × 2BHK · TAP AN APARTMENT TO VIEW ALL BOOKINGS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Apartments & Summary",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        // 4 Clickable Apartment Cards
        AppConstants.APARTMENT_UNITS.forEach { code ->
            item(key = code, contentType = "apartment_card") {
                val unitEntries = remember(allEntries, code) { allEntries.filter { it.unitCode == code } }
                val active = remember(unitEntries, today) { unitEntries.firstOrNull { it.isActiveToday(today) } }
                val nextUpcoming = remember(unitEntries, today) {
                    unitEntries
                        .filter { it.status == "Upcoming" && it.checkInEpochDay >= today.toEpochDay() }
                        .minByOrNull { it.checkInEpochDay }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectUnit(code) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BrandBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Apartment $code",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${unitEntries.size} booking${if (unitEntries.size == 1) "" else "s"} recorded · Tap to view all",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrandMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(if (active != null) "Checked In" else "Available")
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = "Open Apartment $code bookings",
                                    tint = BrandMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (active != null) {
                            Text(
                                text = "${active.guestName} · ${active.guestCount} guests (${active.stayType})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Check-out: ${Formatters.formatDate(active.checkOutEpochDay)} · ${active.bookingSource}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (active.balanceDue > 0) {
                                Text(
                                    text = "Pending balance: ${Formatters.formatInr(active.balanceDue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarnText
                                )
                            }
                        } else {
                            Text(
                                text = "Ready for check-in (2BHK · up to 5 guests)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (nextUpcoming != null) {
                                Text(
                                    text = "Next booking: ${nextUpcoming.guestName} on ${Formatters.formatShortDate(nextUpcoming.checkInEpochDay)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrandGreen
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSelectUnit(code) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                            ) {
                                Text("View Bookings (${unitEntries.size})")
                            }
                            OutlinedButton(
                                onClick = { onAddForUnit(code) },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Check In")
                            }
                        }
                    }
                }
            }
        }

        // Monthly Summary Card
        item(key = "monthly_summary") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BrandSage),
                border = BorderStroke(1.dp, Color(0xFFCBD9CE))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "$monthLabel Summary",
                        style = MaterialTheme.typography.titleLarge,
                        color = BrandGreen
                    )
                    SummaryRow("Total Bookings", "${thisMonth.size}")
                    SummaryRow("Total Guests", "$totalGuests")
                    SummaryRow("Amount Collected", Formatters.formatInr(totalCollected))
                    SummaryRow("Pending Balance", Formatters.formatInr(totalPending))

                    if (bySource.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFFCBD9CE))
                        Text(
                            text = "By Booking Source",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandMuted
                        )
                        bySource.forEach { (source, pair) ->
                            SummaryRow(
                                "$source (${pair.first})",
                                Formatters.formatInr(pair.second)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApartmentBookingsView(
    unitCode: String,
    allEntries: List<RoomRegistration>,
    availableMonths: List<YearMonth>,
    onBack: () -> Unit,
    onAddForUnit: () -> Unit,
    onEditEntry: (RoomRegistration) -> Unit,
    onCheckOut: (RoomRegistration) -> Unit,
    onMarkPaid: (RoomRegistration) -> Unit,
    onDelete: (RoomRegistration) -> Unit,
    onExportUnitPdf: (unitCode: String, entries: List<RoomRegistration>, label: String) -> Unit,
    onExportGuestPdf: (RoomRegistration) -> Unit,
    onShareCustomerBill: (RoomRegistration, CustomerInvoiceOptions) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var sortOption by remember(unitCode) { mutableStateOf(SortOption.CHECK_IN_DESC) }
    var monthFilter by remember(unitCode) { mutableStateOf<YearMonth?>(null) }
    var pendingDelete by remember { mutableStateOf<RoomRegistration?>(null) }
    var viewingPhotoEntry by remember { mutableStateOf<RoomRegistration?>(null) }
    var billingEntry by remember { mutableStateOf<RoomRegistration?>(null) }

    val unitAll = remember(allEntries, unitCode) { allEntries.filter { it.unitCode == unitCode } }
    val shownEntries = remember(unitAll, sortOption, monthFilter) {
        unitAll.applySortAndMonth(sortOption, monthFilter)
    }
    val collected = remember(shownEntries) {
        shownEntries.filter { it.status != "Cancelled" }.sumOf { it.advancePaid }
    }
    val pending = remember(shownEntries) {
        shownEntries.filter { it.status != "Cancelled" }.sumOf { it.balanceDue }
    }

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
        item(key = "apt_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to apartments")
                    }
                    Column {
                        Text(
                            text = "APARTMENT BOOKINGS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Apartment $unitCode",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val label = buildList {
                            add("Apartment $unitCode")
                            monthFilter?.let { add(formatYearMonth(it)) }
                            if (sortOption != SortOption.CHECK_IN_DESC) add(sortOption.label)
                        }.joinToString(" · ")
                        onExportUnitPdf(unitCode, shownEntries, label)
                    },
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

        item(key = "apt_kpi") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiMiniCard(
                    value = "${shownEntries.size}",
                    label = "Bookings",
                    highlight = true,
                    modifier = Modifier.weight(0.9f)
                )
                KpiMiniCard(
                    value = Formatters.formatInr(collected),
                    label = "Collected",
                    modifier = Modifier.weight(1.1f)
                )
                KpiMiniCard(
                    value = Formatters.formatInr(pending),
                    label = "Balance",
                    modifier = Modifier.weight(1.1f)
                )
            }
        }

        item(key = "apt_sort_month") {
            SortAndMonthBar(
                sortOption = sortOption,
                selectedMonth = monthFilter,
                availableMonths = availableMonths,
                onSortChange = { sortOption = it },
                onMonthChange = { monthFilter = it }
            )
        }

        if (shownEntries.isEmpty()) {
            item(key = "apt_empty") {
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
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (unitAll.isEmpty()) "No bookings for $unitCode yet" else "No bookings in ${formatYearMonth(monthFilter)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandGreen
                        )
                        Button(
                            onClick = onAddForUnit,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                        ) {
                            Text("Check In to $unitCode")
                        }
                    }
                }
            }
        } else {
            items(
                items = shownEntries,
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

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
