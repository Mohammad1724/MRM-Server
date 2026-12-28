package com.mrm.server.ui.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * MRM Server Design System — phase 1 (1.4.15).
 *
 * Luxury Premium, modern, minimal, professional. Since 1.4.27 the
 * palette is the user's dark navy with one neon-orange accent
 * (replacing emerald on graphite), flat surfaces, no decorative
 * gradients, no glass. Tokens live here so pages restyle by
 * consuming components, never by scattering hard-coded values.
 * Warning stays yellow and error red; status always pairs icon +
 * Persian label, so orange success/warning are never colour-alone.
 */
object MrmColors {
    val Background = Color(0xFF060B18)
    val Surface = Color(0xFF0D1730)
    val ElevatedSurface = Color(0xFF14213F)
    val Primary = Color(0xFFFF9A3C)
    val Success = Color(0xFFFF9A3C)
    val Warning = Color(0xFFFFC65C)
    val Error = Color(0xFFE45D66)
    val PrimaryText = Color(0xFFF4F5F6)
    val SecondaryText = Color(0xFFB9C6DE)
    // Quiet metadata (kernel / approximate latency): calmer than
    // SecondaryText while keeping >7:1 contrast on Background.
    val QuietText = Color(0xFF93A5C4)

    // Derived, still tokenised: borders, ink on primary, soft containers.
    val Border = Color(0xFF2E4470)
    val BorderSoft = Color(0xFF24365E)
    val OnPrimary = Color(0xFF2A1503)
    val PrimaryContainer = Color(0xFF241503)
    val SuccessContainer = Color(0xFF241503)
    val WarningContainer = Color(0xFF33270E)
    val ErrorContainer = Color(0xFF33191C)
    val DisabledContent = Color(0xFF7C8AA8)
    val DisabledContainer = Color(0xFF14213F)
}

object MrmSpacing {
    val Xxs = 4.dp
    val Xs = 8.dp
    val Sm = 12.dp
    val Md = 16.dp
    val Lg = 20.dp
    val Xl = 24.dp
    val Xxl = 32.dp
    val ScreenPadding = 16.dp
    val CardPadding = 16.dp
    val SectionGap = 24.dp
    val MinTouchTarget = 48.dp
}

object MrmShapes {
    val Control = RoundedCornerShape(10.dp)
    val Card = RoundedCornerShape(14.dp)
    val Sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val Chip = RoundedCornerShape(999.dp)
    val Dialog = RoundedCornerShape(18.dp)
    val Material = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = Control,
        medium = Card,
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
}

/** Flat premium surfaces: depth from surface steps and borders, not shadow. */
object MrmElevation {
    val Flat = 0.dp
    val Card = 0.dp
    val Raised = 1.dp
    val Sheet = 2.dp
    val Dialog = 3.dp
}

object MrmIconSizes {
    val Small = 18.dp
    val Medium = 22.dp
    val Large = 28.dp
    val TouchTarget = MrmSpacing.MinTouchTarget
}

object MrmButtonStyles {
    val Height = 52.dp
    val MinHeight = MrmSpacing.MinTouchTarget
    val Shape = MrmShapes.Control
    val HorizontalPadding = 20.dp
}

object MrmCardStyles {
    val Shape = MrmShapes.Card
    val Padding = MrmSpacing.CardPadding
    val BorderWidth = 1.dp
    val Elevation = MrmElevation.Card
}

object MrmInputStyles {
    val Shape = MrmShapes.Control
    val MinHeight = 56.dp
    val BorderWidth = 1.dp
    val FocusedBorderWidth = 2.dp
}

/** Status is never colour alone: every indicator pairs icon + Persian label. */
enum class MrmStatus { Success, Warning, Error, Neutral, Running }

object MrmStatusIndicators {
    fun color(status: MrmStatus): Color = when (status) {
        MrmStatus.Success -> MrmColors.Success
        MrmStatus.Warning -> MrmColors.Warning
        MrmStatus.Error -> MrmColors.Error
        MrmStatus.Neutral -> MrmColors.SecondaryText
        MrmStatus.Running -> MrmColors.Primary
    }

    fun container(status: MrmStatus): Color = when (status) {
        MrmStatus.Success -> MrmColors.SuccessContainer
        MrmStatus.Warning -> MrmColors.WarningContainer
        MrmStatus.Error -> MrmColors.ErrorContainer
        MrmStatus.Neutral -> MrmColors.ElevatedSurface
        MrmStatus.Running -> MrmColors.PrimaryContainer
    }
}

/**
 * Vazirmatn type scale. Persian needs generous line height and zero
 * letter-spacing so joined letters are never pulled apart. Minimum
 * sizes stay readable and every style wraps, so large system fonts
 * grow the layout instead of clipping text.
 */
fun mrmTypography(family: FontFamily): Typography {
    fun style(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
        fontFamily = family,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        fontWeight = weight,
        letterSpacing = 0.sp
    )
    return Typography(
        displayLarge = style(32, 44, FontWeight.Bold),
        displayMedium = style(28, 40, FontWeight.Bold),
        displaySmall = style(24, 36, FontWeight.Bold),
        headlineLarge = style(24, 36, FontWeight.Bold),
        headlineMedium = style(20, 32, FontWeight.Bold),
        headlineSmall = style(18, 30, FontWeight.SemiBold),
        titleLarge = style(18, 30, FontWeight.Bold),
        titleMedium = style(16, 26, FontWeight.SemiBold),
        titleSmall = style(15, 24, FontWeight.SemiBold),
        bodyLarge = style(16, 27, FontWeight.Normal),
        bodyMedium = style(14, 23, FontWeight.Normal),
        bodySmall = style(13, 21, FontWeight.Normal),
        labelLarge = style(15, 22, FontWeight.Bold),
        labelMedium = style(13, 20, FontWeight.SemiBold),
        labelSmall = style(12, 18, FontWeight.SemiBold)
    )
}

fun mrmColorScheme() = darkColorScheme(
    primary = MrmColors.Primary,
    onPrimary = MrmColors.OnPrimary,
    primaryContainer = MrmColors.PrimaryContainer,
    onPrimaryContainer = MrmColors.Success,
    secondary = MrmColors.Primary,
    onSecondary = MrmColors.OnPrimary,
    secondaryContainer = MrmColors.ElevatedSurface,
    onSecondaryContainer = MrmColors.PrimaryText,
    tertiary = MrmColors.Warning,
    onTertiary = MrmColors.Background,
    tertiaryContainer = MrmColors.WarningContainer,
    onTertiaryContainer = MrmColors.Warning,
    background = MrmColors.Background,
    onBackground = MrmColors.PrimaryText,
    surface = MrmColors.Surface,
    onSurface = MrmColors.PrimaryText,
    surfaceVariant = MrmColors.ElevatedSurface,
    onSurfaceVariant = MrmColors.SecondaryText,
    surfaceTint = MrmColors.Surface,
    inverseSurface = MrmColors.PrimaryText,
    inverseOnSurface = MrmColors.Background,
    inversePrimary = MrmColors.OnPrimary,
    outline = MrmColors.Border,
    outlineVariant = MrmColors.BorderSoft,
    error = MrmColors.Error,
    onError = MrmColors.Background,
    errorContainer = MrmColors.ErrorContainer,
    onErrorContainer = MrmColors.Error
)
