package `in`.vkvspriyaresidency.register.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorBg
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusPaidBg
import `in`.vkvspriyaresidency.register.ui.theme.StatusPaidText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnBg
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText

@Composable
fun StatusPill(label: String, modifier: Modifier = Modifier) {
    val (bg, fg) = when (label) {
        "Checked In", "Paid" -> StatusPaidBg to StatusPaidText
        "Upcoming", "Partial", "Pending" -> StatusWarnBg to StatusWarnText
        "Cancelled" -> StatusErrorBg to StatusErrorText
        else -> BrandSage to BrandMuted
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UnitStatusChip(
    unitCode: String,
    occupied: Boolean,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = when {
        selected -> BrandGreen
        occupied -> StatusWarnBg
        else -> StatusPaidBg
    }
    val dot = when {
        selected -> Color(0xFFFBF8F1)
        occupied -> StatusWarnText
        else -> StatusPaidText
    }
    val borderColor = when {
        selected -> BrandGreen
        occupied -> Color(0xFFEBD3A9)
        else -> Color(0xFFC2DEC8)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = unitCode,
                style = MaterialTheme.typography.labelMedium,
                color = dot,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun KpiMiniCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) BrandGreen else Color.White
        ),
        border = if (highlight) null else BorderStroke(1.dp, BrandBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlight) Color(0xFFFBF8F1) else BrandGreen,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlight) Color(0xFFDFEBDF) else BrandMuted,
                maxLines = 1
            )
        }
    }
}
