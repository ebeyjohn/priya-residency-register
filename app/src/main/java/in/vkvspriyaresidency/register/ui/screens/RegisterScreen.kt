package `in`.vkvspriyaresidency.register.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.backup.LocalExportHelper
import `in`.vkvspriyaresidency.register.backup.PdfFormatUtils
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.ui.components.IdProofPhotoDialog
import `in`.vkvspriyaresidency.register.ui.components.KpiMiniCard
import `in`.vkvspriyaresidency.register.ui.components.StatusPill
import `in`.vkvspriyaresidency.register.ui.components.UnitStatusChip
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters
import kotlinx.coroutines.launch

private val STATUS_FILTER_OPTIONS = listOf("All", "Checked In", "Upcoming", "Checked Out", "Cancelled")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    allEntries: List<RoomRegistration>,
    filteredEntries: List<RoomRegistration>,
    searchQuery: String,
    statusFilter: String,
    unitFilter: String?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onToggleUnitFilter: (String) -> Unit,
    onClearUnitFilter: () -> Unit,
    onEditEntry: (RoomRegistration) -> Unit,
    onCheckOut: (RoomRegistration) -> Unit,
    onMarkPaid: (RoomRegistration) -> Unit,
    onDelete: (RoomRegistration) -> Unit,
    onExportPdf: () -> Unit,
    onExportGuestPdf: (RoomRegistration) -> Unit,
    onShareCustomerBill: (RoomRegistration) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<RoomRegistration?>(null) }
    var viewingPhotoEntry by remember { mutableStateOf<RoomRegistration?>(null) }
    var billingEntry by remember { mutableStateOf<RoomRegistration?>(null) }
    var printError by remember { mutableStateOf<String?>(null) }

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

        // 4 Apartment Quick Filter Chips (tap to filter list; tap again to clear)
        item(key = "unit_chips", contentType = "unit_chips") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppConstants.APARTMENT_UNITS.forEach { code ->
                        UnitStatusChip(
                            unitCode = code,
                            occupied = code in occupiedUnits,
                            selected = unitFilter == code,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onToggleUnitFilter(code) }
                        )
                    }
                }
                if (unitFilter != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filtered by Unit $unitFilter (${filteredEntries.size} shown)",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .clickable { onClearUnitFilter() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Show all",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandGreen
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Clear unit filter",
                                tint = BrandGreen,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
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

        // Status Filter Chips (FlowRow avoids nested horizontal scroll fighting vertical drag)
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
                                "Try clearing the apartment filter, search box, or status filter."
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
                    onPrintBill = {
                        printError = null
                        billingEntry = entry
                    },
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
        val billNo = remember(entry.id, entry.checkInEpochDay) { PdfFormatUtils.computeBillNumber(entry) }
        val isPaid = entry.totalAmount > 0.0 && entry.balanceDue <= 0.0
        AlertDialog(
            onDismissRequest = { billingEntry = null },
            title = { Text("Customer Bill · $billNo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${entry.guestName} · Unit ${entry.unitCode} (2BHK)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandGreen
                    )
                    Text(
                        text = "${Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay)} (${entry.nights}n · ${entry.guestCount} guest${if (entry.guestCount == 1) "" else "s"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = BrandSage)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Rent", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (entry.totalAmount > 0.0) Formatters.formatInr(entry.totalAmount) else "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Paid (${entry.paymentMode})", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    Formatters.formatInr(entry.advancePaid),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            HorizontalDivider(color = Color(0xFFCBD9CE))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isPaid) "Status" else "Balance Due",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    if (isPaid) "PAID IN FULL" else Formatters.formatInr(entry.balanceDue),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isPaid) BrandGreen else StatusWarnText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = "ID proof number & photo are excluded from the customer bill for guest privacy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )
                    printError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = StatusErrorText)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    try {
                                        LocalExportHelper.printCustomerBill(context, entry)
                                        billingEntry = null
                                    } catch (ex: Exception) {
                                        printError = "Could not open print preview: ${ex.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print")
                        }
                        OutlinedButton(
                            onClick = {
                                onShareCustomerBill(entry)
                                billingEntry = null
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { billingEntry = null }) { Text("Close") }
            }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegistrationCard(
    entry: RoomRegistration,
    onEdit: () -> Unit,
    onCheckOut: () -> Unit,
    onMarkPaid: () -> Unit,
    onDelete: () -> Unit,
    onViewIdPhoto: () -> Unit,
    onExportGuestPdf: () -> Unit,
    onPrintBill: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit
) {
    val dateRangeLabel = remember(entry.checkInEpochDay, entry.checkOutEpochDay) {
        "${Formatters.formatDateRange(entry.checkInEpochDay, entry.checkOutEpochDay)} (${entry.nights}n)"
    }
    val metaLine = remember(entry.phone, entry.homeCity, entry.idProofType, entry.idProofNumber) {
        buildList {
            if (entry.phone.isNotBlank()) add(entry.phone)
            if (entry.homeCity.isNotBlank()) add(entry.homeCity)
            if (entry.maskedIdNumber.isNotBlank()) add("${entry.idProofType} ${entry.maskedIdNumber}")
        }.joinToString(" · ")
    }
    val rentLabel = remember(entry.totalAmount) {
        if (entry.totalAmount > 0) Formatters.formatInr(entry.totalAmount) else "Rate not set"
    }
    val balanceLabel = remember(entry.balanceDue, entry.paymentMode) {
        "Balance due: ${Formatters.formatInr(entry.balanceDue)} (${entry.paymentMode})"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BrandBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = BrandGreen,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = entry.unitCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandCream,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.guestName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.guestCount} guest${if (entry.guestCount == 1) "" else "s"} · ${entry.stayType} · ${entry.bookingSource}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(entry.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dateRangeLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (entry.vehicleNumber.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.DirectionsCar,
                                contentDescription = null,
                                tint = BrandMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = entry.vehicleNumber,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFEDE8DC))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = rentLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandGreen,
                            fontWeight = FontWeight.Bold
                        )
                        if (entry.paymentStatus != "Unset") {
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(entry.paymentStatus)
                        }
                    }
                    if (entry.balanceDue > 0.0) {
                        Text(
                            text = balanceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarnText
                        )
                    } else if (entry.totalAmount > 0.0) {
                        Text(
                            text = "Paid via ${entry.paymentMode}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.phone.isNotBlank()) {
                        IconButton(onClick = onCall, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Call, contentDescription = "Call", tint = BrandGreen, modifier = Modifier.size(19.dp))
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = BrandMuted, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = StatusErrorText, modifier = Modifier.size(19.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onPrintBill,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Print Bill", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onExportGuestPdf,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("PDF Slip", style = MaterialTheme.typography.labelMedium)
                }
                if (entry.idProofPhotoPath.isNotBlank()) {
                    OutlinedButton(
                        onClick = onViewIdPhoto,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("ID Photo", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (entry.status == "Checked In") {
                    OutlinedButton(
                        onClick = onCheckOut,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ExitToApp, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Check Out", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (entry.balanceDue > 0.0) {
                    OutlinedButton(
                        onClick = onMarkPaid,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Mark Paid", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (entry.phone.isNotBlank()) {
                    OutlinedButton(
                        onClick = onWhatsApp,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
