package `in`.vkvspriyaresidency.register.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BrandGreen = Color(0xFF214431)
val BrandGreenDark = Color(0xFF183424)
val BrandSage = Color(0xFFEBF1EC)
val BrandSageBorder = Color(0xFFCBD9CE)
val BrandCream = Color(0xFFFBF8F1)
val BrandSand = Color(0xFFF3EEE3)
val BrandBorder = Color(0xFFE5DFD1)
val BrandGold = Color(0xFFB87B33)
val BrandGoldSoft = Color(0xFFF5EBD9)
val BrandInk = Color(0xFF22201C)
val BrandMuted = Color(0xFF5C584E)
val StatusPaidBg = Color(0xFFE2F1E6)
val StatusPaidText = Color(0xFF1F5A34)
val StatusWarnBg = Color(0xFFFFF1DA)
val StatusWarnText = Color(0xFF8C5A14)
val StatusErrorBg = Color(0xFFFDECEA)
val StatusErrorText = Color(0xFFB3261E)

private val PriyaColorScheme = lightColorScheme(
    primary = BrandGreen,
    onPrimary = BrandCream,
    primaryContainer = BrandSage,
    onPrimaryContainer = BrandGreenDark,
    secondary = BrandGold,
    onSecondary = Color.White,
    secondaryContainer = BrandGoldSoft,
    onSecondaryContainer = Color(0xFF5D3A10),
    background = BrandCream,
    onBackground = BrandInk,
    surface = Color.White,
    onSurface = BrandInk,
    surfaceVariant = BrandSand,
    onSurfaceVariant = BrandMuted,
    outline = BrandBorder,
    outlineVariant = Color(0xFFEBE6D9),
    error = StatusErrorText,
    errorContainer = StatusErrorBg
)

private val PriyaTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = BrandInk
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = BrandInk
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = BrandInk
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = BrandInk
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = BrandMuted
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun PriyaRegisterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PriyaColorScheme,
        typography = PriyaTypography,
        content = content
    )
}
