package `in`.vkvspriyaresidency.register.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import `in`.vkvspriyaresidency.register.SortOption
import `in`.vkvspriyaresidency.register.backup.CustomerInvoiceOptions
import `in`.vkvspriyaresidency.register.backup.LocalExportHelper
import `in`.vkvspriyaresidency.register.backup.PdfFormatUtils
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.formatYearMonth
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun SortAndMonthBar(
    sortOption: SortOption,
    selectedMonth: YearMonth?,
    availableMonths: List<YearMonth>,
    onSortChange: (SortOption) -> Unit,
    onMonthChange: (YearMonth?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showMonthMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Month Filter Dropdown
        Box(modifier = Modifier.weight(1f)) {
            OutlinedButton(
                onClick = { showMonthMenu = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                border = BorderStroke(
                    width = if (selectedMonth != null) 1.5.dp else 1.dp,
                    color = if (selectedMonth != null) BrandGreen else BrandBorder
                )
            ) {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = BrandGreen
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatYearMonth(selectedMonth),
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(
                expanded = showMonthMenu,
                onDismissRequest = { showMonthMenu = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            "All Months",
                            fontWeight = if (selectedMonth == null) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        onMonthChange(null)
                        showMonthMenu = false
                    }
                )
                availableMonths.forEach { ym ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                formatYearMonth(ym),
                                fontWeight = if (selectedMonth == ym) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onMonthChange(ym)
                            showMonthMenu = false
                        }
                    )
                }
            }
        }

        // Sort Option Dropdown
        Box(modifier = Modifier.weight(1f)) {
            OutlinedButton(
                onClick = { showSortMenu = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = BrandGreen
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = sortOption.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                SortOption.entries.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                opt.label,
                                fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSortChange(opt)
                            showSortMenu = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistrationCard(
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

@Composable
fun CustomerBillDialog(
    entry: RoomRegistration,
    onSharePdf: (CustomerInvoiceOptions) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val invoiceNo = remember(entry.id) { PdfFormatUtils.computeBillNumber(entry) }
    val qty = if (entry.stayType == "Daily") entry.nights else 1L
    val unitCost = if (qty > 0L) entry.totalAmount / qty.toDouble() else entry.totalAmount

    var billToSubtitle by remember(entry.id) { mutableStateOf(entry.homeCity) }
    var poNumber by remember(entry.id) { mutableStateOf("") }
    var printError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invoice $invoiceNo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bill To: ${entry.guestName} · Apartment ${entry.unitCode}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandGreen
                )
                Text(
                    text = "${PdfFormatUtils.formatInvoiceDate(entry.checkInEpochDay)} → ${PdfFormatUtils.formatInvoiceDate(entry.checkOutEpochDay)} ($qty ${if (entry.stayType == "Daily") "Days" else entry.stayType})",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandMuted
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandSage)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Unit cost", style = MaterialTheme.typography.bodySmall)
                            Text(PdfFormatUtils.formatInvoiceCurrency(unitCost), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", style = MaterialTheme.typography.labelLarge)
                            Text(
                                PdfFormatUtils.formatInvoiceCurrency(entry.totalAmount),
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (entry.advancePaid > 0.0 && entry.balanceDue > 0.0) {
                            HorizontalDivider(color = Color(0xFFCBD9CE))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Balance Due", style = MaterialTheme.typography.bodySmall, color = StatusWarnText)
                                Text(
                                    PdfFormatUtils.formatInvoiceCurrency(entry.balanceDue),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarnText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = billToSubtitle,
                    onValueChange = { billToSubtitle = it },
                    label = { Text("Company / Note under name (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = poNumber,
                    onValueChange = { poNumber = it },
                    label = { Text("PO Number (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = "Uses your VKV invoice template with stamp watermark, HDFC bank details & terms.",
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
                            val opts = CustomerInvoiceOptions(
                                billToSubtitle = billToSubtitle,
                                poNumber = poNumber
                            )
                            scope.launch {
                                try {
                                    LocalExportHelper.printCustomerBill(context, entry, opts)
                                    onDismiss()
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
                            onSharePdf(
                                CustomerInvoiceOptions(
                                    billToSubtitle = billToSubtitle,
                                    poNumber = poNumber
                                )
                            )
                            onDismiss()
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
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
