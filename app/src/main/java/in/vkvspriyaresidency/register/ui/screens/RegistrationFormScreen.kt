package `in`.vkvspriyaresidency.register.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.data.epochMillisToLocalDate
import `in`.vkvspriyaresidency.register.data.localDateToEpochMillis
import `in`.vkvspriyaresidency.register.data.nightsBetween
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationFormScreen(
    existing: RoomRegistration?,
    defaultUnit: String,
    onSave: (RoomRegistration) -> Unit,
    onCancel: () -> Unit
) {
    val today = remember { LocalDate.now() }
    var unitCode by remember(existing, defaultUnit) { mutableStateOf(existing?.unitCode ?: defaultUnit) }
    var guestName by remember(existing) { mutableStateOf(existing?.guestName ?: "") }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
    var guestCount by remember(existing) { mutableIntStateOf(existing?.guestCount ?: 2) }
    var checkInDay by remember(existing) { mutableLongStateOf(existing?.checkInEpochDay ?: today.toEpochDay()) }
    var checkOutDay by remember(existing) {
        mutableLongStateOf(existing?.checkOutEpochDay ?: today.plusDays(1).toEpochDay())
    }
    var stayType by remember(existing) { mutableStateOf(existing?.stayType ?: "Daily") }
    var bookingSource by remember(existing) { mutableStateOf(existing?.bookingSource ?: "WhatsApp / Direct") }
    var idProofType by remember(existing) { mutableStateOf(existing?.idProofType ?: "Aadhaar") }
    var idProofNumber by remember(existing) { mutableStateOf(existing?.idProofNumber ?: "") }
    var homeCity by remember(existing) { mutableStateOf(existing?.homeCity ?: "") }
    var purposeOfVisit by remember(existing) { mutableStateOf(existing?.purposeOfVisit ?: "") }
    var vehicleNumber by remember(existing) { mutableStateOf(existing?.vehicleNumber ?: "") }
    var totalAmountText by remember(existing) {
        mutableStateOf(if ((existing?.totalAmount ?: 0.0) > 0) existing!!.totalAmount.toInt().toString() else "")
    }
    var advancePaidText by remember(existing) {
        mutableStateOf(if ((existing?.advancePaid ?: 0.0) > 0) existing!!.advancePaid.toInt().toString() else "")
    }
    var paymentMode by remember(existing) { mutableStateOf(existing?.paymentMode ?: "UPI") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "Checked In") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var nameError by remember { mutableStateOf(false) }

    var showCheckInPicker by remember { mutableStateOf(false) }
    var showCheckOutPicker by remember { mutableStateOf(false) }

    val totalAmount = totalAmountText.toDoubleOrNull() ?: 0.0
    val advancePaid = advancePaidText.toDoubleOrNull() ?: 0.0
    val balanceDue = (totalAmount - advancePaid).coerceAtLeast(0.0)
    val nights = nightsBetween(checkInDay, checkOutDay)

    Scaffold(
        containerColor = BrandCream,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BrandCream),
                title = {
                    Text(
                        text = if (existing == null) "New Room Registration" else "Edit Registration",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Apartment Selection
            SectionLabel("Apartment Unit (4 × 2BHK)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppConstants.APARTMENT_UNITS.forEach { unit ->
                    FilterChip(
                        selected = unitCode == unit,
                        onClick = { unitCode = unit },
                        label = { Text(unit, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandGreen,
                            selectedLabelColor = BrandCream,
                            containerColor = Color.White
                        )
                    )
                }
            }

            // Primary Guest Details
            OutlinedTextField(
                value = guestName,
                onValueChange = {
                    guestName = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Primary Guest Name *") },
                isError = nameError,
                supportingText = if (nameError) { { Text("Guest name is required") } } else null,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone / WhatsApp") },
                    modifier = Modifier.weight(1.3f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = fieldColors()
                )

                // Guest Stepper (1-5 per unit)
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BrandBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (guestCount > 1) guestCount-- },
                            enabled = guestCount > 1
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease guests")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$guestCount",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Text("of ${AppConstants.MAX_GUESTS_PER_UNIT}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(
                            onClick = { if (guestCount < AppConstants.MAX_GUESTS_PER_UNIT) guestCount++ },
                            enabled = guestCount < AppConstants.MAX_GUESTS_PER_UNIT
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Increase guests")
                        }
                    }
                }
            }

            // Dates
            SectionLabel("Stay Dates ($nights night${if (nights == 1L) "" else "s"})")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showCheckInPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Check-in", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatDate(checkInDay), style = MaterialTheme.typography.labelLarge)
                    }
                }
                OutlinedButton(
                    onClick = { showCheckOutPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Check-out", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatDate(checkOutDay), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Stay Type
            SectionLabel("Stay Type")
            ChipRow(AppConstants.STAY_TYPES, stayType) { selected ->
                stayType = selected
                if (existing == null) {
                    checkOutDay = when (selected) {
                        "Weekly" -> checkInDay + 7
                        "Monthly" -> checkInDay + 30
                        else -> (checkInDay + 1).coerceAtLeast(checkOutDay)
                    }
                }
            }

            // Booking Source
            SectionLabel("Booking Source")
            ChipRow(AppConstants.BOOKING_SOURCES, bookingSource) { bookingSource = it }

            // Registration Status
            SectionLabel("Status")
            ChipRow(AppConstants.STATUSES, status) { status = it }

            // ID Proof
            SectionLabel("Guest ID Proof (saved locally on device)")
            ChipRow(AppConstants.ID_PROOF_TYPES, idProofType) { idProofType = it }
            OutlinedTextField(
                value = idProofNumber,
                onValueChange = { idProofNumber = it },
                label = { Text("$idProofType Number") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors()
            )

            // City, Purpose & Vehicle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = homeCity,
                    onValueChange = { homeCity = it },
                    label = { Text("Home City") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it.uppercase() },
                    label = { Text("Vehicle No.") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = fieldColors()
                )
            }
            OutlinedTextField(
                value = purposeOfVisit,
                onValueChange = { purposeOfVisit = it },
                label = { Text("Purpose of Visit (e.g., Wonderla, Work, Family)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = fieldColors()
            )

            // Payment
            SectionLabel("Payment Details (₹)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = totalAmountText,
                    onValueChange = { totalAmountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Total Rent (₹)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = advancePaidText,
                    onValueChange = { advancePaidText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Paid / Advance (₹)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors()
                )
            }
            if (totalAmount > 0.0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandSage)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Balance Due", style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
                        Text(
                            text = Formatters.formatInr(balanceDue),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (balanceDue > 0) StatusWarnText else BrandGreen
                        )
                    }
                }
            }
            ChipRow(AppConstants.PAYMENT_MODES, paymentMode) { paymentMode = it }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                colors = fieldColors()
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (guestName.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    val safeCheckOut = if (checkOutDay <= checkInDay) checkInDay + 1 else checkOutDay
                    onSave(
                        RoomRegistration(
                            id = existing?.id ?: 0L,
                            unitCode = unitCode,
                            guestName = guestName.trim(),
                            phone = phone.trim(),
                            guestCount = guestCount.coerceIn(1, AppConstants.MAX_GUESTS_PER_UNIT),
                            checkInEpochDay = checkInDay,
                            checkOutEpochDay = safeCheckOut,
                            stayType = stayType,
                            bookingSource = bookingSource,
                            idProofType = idProofType,
                            idProofNumber = idProofNumber.trim(),
                            homeCity = homeCity.trim(),
                            purposeOfVisit = purposeOfVisit.trim(),
                            vehicleNumber = vehicleNumber.trim(),
                            totalAmount = totalAmount,
                            advancePaid = advancePaid,
                            paymentMode = paymentMode,
                            status = status,
                            notes = notes.trim(),
                            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
            ) {
                Text(if (existing == null) "Save Room Registration" else "Save Changes")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCheckInPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDateToEpochMillis(LocalDate.ofEpochDay(checkInDay))
        )
        DatePickerDialog(
            onDismissRequest = { showCheckInPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        checkInDay = epochMillisToLocalDate(millis).toEpochDay()
                        if (checkOutDay <= checkInDay) checkOutDay = checkInDay + 1
                    }
                    showCheckInPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showCheckInPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showCheckOutPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDateToEpochMillis(LocalDate.ofEpochDay(checkOutDay))
        )
        DatePickerDialog(
            onDismissRequest = { showCheckOutPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val picked = epochMillisToLocalDate(millis).toEpochDay()
                        checkOutDay = if (picked <= checkInDay) checkInDay + 1 else picked
                    }
                    showCheckOutPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showCheckOutPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = BrandMuted,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(option) },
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

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    focusedBorderColor = BrandGreen,
    unfocusedBorderColor = BrandBorder
)
