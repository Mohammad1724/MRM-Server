package com.mrm.server.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmIconSizes
import com.mrm.server.ui.designsystem.MrmShapes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmTheme

/**
 * «بیشتر» page (1.4.25), rebuilt on the phase-1 Design System:
 * graphite background, flat charcoal cards (14dp), one emerald
 * accent, 56dp rows, 22dp icons, no text under 12sp, secondary
 * text #A5ABB2 on #14171A (contrast above 7:1). Navigation and
 * behaviour are unchanged: servers, advanced terminal, settings.
 */
@Composable
fun MorePage(
    onServers: () -> Unit,
    onTerminal: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .background(MrmColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(MrmSpacing.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.SectionGap)
    ) {
        Text(
            "بیشتر",
            color = MrmColors.PrimaryText,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                .semantics { contentDescription = "صفحهٔ بیشتر" }
        )
        MoreGroup(
            icon = Icons.Default.Storage,
            title = "سرورها",
            subtitle = "انتخاب، افزودن و ویرایش سرورها",
            onClick = onServers
        )
        MoreGroup(
            icon = Icons.Default.Terminal,
            title = "ترمینال پیشرفته",
            subtitle = "اجرای دستور روی سرور انتخاب‌شده",
            onClick = onTerminal
        )
        MoreGroup(
            icon = Icons.Default.Settings,
            title = "تنظیمات",
            subtitle = "قفل اپ، هشدارها و تنظیمات",
            onClick = onSettings
        )
    }
}

/** One flat group card holding its 56dp row; divider-ready for more rows. */
@Composable
fun MoreGroup(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(MrmShapes.Card)
            .background(MrmColors.Surface)
            .border(1.dp, MrmColors.Border, MrmShapes.Card)
    ) {
        MoreRow(icon = icon, title = title, subtitle = subtitle, onClick = onClick)
    }
}

@Composable
fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showDivider: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = MrmColors.Primary.copy(alpha = 0.18f)),
                onClickLabel = title,
                role = Role.Button
            ) { onClick() }
            .padding(horizontal = MrmSpacing.CardPadding, vertical = MrmSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MrmColors.Primary,
            modifier = Modifier.size(MrmIconSizes.Medium)
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = MrmColors.PrimaryText,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                subtitle,
                color = MrmColors.SecondaryText,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = MrmColors.SecondaryText,
            modifier = Modifier.size(MrmIconSizes.Medium)
        )
    }
    if (showDivider) {
        Box(
            Modifier.fillMaxWidth()
                .padding(horizontal = MrmSpacing.CardPadding)
                .height(1.dp)
                .background(MrmColors.Border)
        )
    }
}

@Preview(name = "MRM More", showBackground = true, backgroundColor = 0xFF0B0D0F)
@Composable
private fun MorePagePreview() {
    MrmTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            MorePage(onServers = {}, onTerminal = {}, onSettings = {})
        }
    }
}
