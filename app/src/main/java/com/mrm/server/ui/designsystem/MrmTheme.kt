package com.mrm.server.ui.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em

/**
 * Design System theme entry point. Existing pages keep their current
 * wiring until a page explicitly opts into this theme.
 */
@Composable
fun MrmTheme(
    fontFamily: FontFamily = FontFamily.SansSerif,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = mrmColorScheme(),
        typography = mrmTypography(fontFamily),
        shapes = MrmShapes.Material
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = fontFamily,
                    letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                    lineHeight = 1.5.em
                )
            ) { content() }
        }
    }
}

