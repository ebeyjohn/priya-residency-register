package `in`.vkvspriyaresidency.register.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.ui.components.StatusPill
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RoomsOverviewScreen(
    allEntries: List<RoomRegistration>,
    onAddForUnit: (String) -> Unit,
    onEditEntry: (RoomRegistration) -> Unit,
    contentPadding: PaddingValues
) {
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
        item {
            Column {
                Text(
                    text = "4 × 2BHK · MAX 5 GUESTS EACH (20 TOTAL)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Apartments & Summary",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        // 4 Unit Cards
        AppConstants.APARTMENT_UNITS.forEach { code ->
            item(key = code) {
                val active = allEntries.firstOrNull { it.unitCode == code && it.isActiveToday(today) }
                val nextUpcoming = allEntries
                    .filter { it.unitCode == code && it.status == "Upcoming" && it.checkInEpochDay >= today.toEpochDay() }
                    .minByOrNull { it.checkInEpochDay }

                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            Text(
                                text = "Apartment $code",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(if (active != null) "Checked In" else "Available")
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
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onEditEntry(active) },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("View / Update Entry")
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
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onAddForUnit(code) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                            ) {
                                Text("Check In to $code")
                            }
                        }
                    }
                }
            }
        }

        // Monthly Summary Card
        item {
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
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BrandMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
