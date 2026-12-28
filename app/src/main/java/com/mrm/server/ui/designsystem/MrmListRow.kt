package com.mrm.server.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.PersianFormat

/**
 * Shared list row (1.4.26) for panels, tunnels and dashboard tools,
 * on the user's exact row rules: 56dp row, 16dp horizontal padding,
 * 22dp icon at the RTL start, 15sp bold title #F4F5F6, 13sp
 * subtitle #A5ABB2, no text under 12sp, zero vertical gap with a
 * 1dp #262C31 divider, arrow/action at the end, touch target at
 * least 48dp, parent card 14dp on #14171A. Height is a minimum so
 * large system fonts grow the row instead of clipping text.
 */
object MrmRowStyles {
    val Height = 56.dp
    val HorizontalPadding = 16.dp
    val VerticalPadding = 8.dp
    val IconSize = 22.dp
    val DividerThickness = 1.dp
    val BadgeHeight = 28.dp
    val BadgePadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    val BadgeIconSize = 14.dp
}

/** Parent card for a unified list: flat #14171A, 14dp, no padding. */
@Composable
fun MrmListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    PremiumCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column { content() }
    }
}

/** 1dp #262C31 divider between rows; rows themselves have no gap. */
@Composable
fun MrmRowDivider() {
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = MrmRowStyles.HorizontalPadding)
            .height(MrmRowStyles.DividerThickness)
            .background(MrmColors.Border)
    )
}

/**
 * Install badge, identical size and padding everywhere:
 * «نصب است» soft emerald chip with #20B982 text, «نصب نیست» grey
 * chip with #A5ABB2 text; unknown/warning keep their honest amber.
 * Icon + label, never colour alone.
 */
@Composable
fun InstallBadge(
    text: String,
    status: MrmStatus,
    modifier: Modifier = Modifier
) {
    val (container, content, icon) = when (status) {
        MrmStatus.Success, MrmStatus.Running ->
            Triple(MrmColors.PrimaryContainer, MrmColors.Primary, Icons.Default.CheckCircle)
        MrmStatus.Warning ->
            Triple(MrmColors.WarningContainer, MrmColors.Warning, Icons.Default.Warning)
        MrmStatus.Error ->
            Triple(MrmColors.ErrorContainer, MrmColors.Error, Icons.Default.Warning)
        MrmStatus.Neutral ->
            Triple(MrmColors.ElevatedSurface, MrmColors.SecondaryText, Icons.Default.Info)
    }
    Surface(
        modifier = modifier.semantics { contentDescription = "وضعیت: $text" },
        shape = MrmShapes.Chip,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.heightIn(min = MrmRowStyles.BadgeHeight)
                .padding(MrmRowStyles.BadgePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(MrmRowStyles.BadgeIconSize)
            )
            Text(
                text,
                color = content,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                softWrap = true
            )
        }
    }
}

/**
 * One unified list row. [trailing] is the end action (badge, arrow
 * or both); when null a small end arrow is shown. [stateLabel]
 * feeds the screen-reader state (open/closed) when relevant.
 */
@Composable
fun MrmListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MrmColors.Primary,
    subtitleColor: Color = MrmColors.SecondaryText,
    clickLabel: String = title,
    stateLabel: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth()
            .heightIn(min = MrmRowStyles.Height)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = MrmColors.Primary.copy(alpha = 0.18f)),
                onClickLabel = clickLabel,
                role = Role.Button
            ) { onClick() }
            .semantics {
                contentDescription = "$title، $subtitle"
                if (stateLabel != null) stateDescription = stateLabel
            }
            .padding(
                horizontal = MrmRowStyles.HorizontalPadding,
                vertical = MrmRowStyles.VerticalPadding
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(MrmRowStyles.IconSize)
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                PersianFormat.mixed(title),
                color = MrmColors.PrimaryText,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                softWrap = true
            )
            Text(
                PersianFormat.mixed(subtitle),
                color = subtitleColor,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                softWrap = true
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = MrmColors.SecondaryText,
                modifier = Modifier.size(MrmRowStyles.IconSize)
            )
        }
    }
}
