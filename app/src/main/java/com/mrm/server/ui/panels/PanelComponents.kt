package com.mrm.server.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.EmptyState
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmIconSizes
import com.mrm.server.ui.designsystem.MrmShapes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmStatus
import com.mrm.server.ui.designsystem.MrmTheme
import com.mrm.server.ui.designsystem.PremiumCard
import com.mrm.server.ui.designsystem.SectionHeader
import com.mrm.server.ui.designsystem.StatusBadge

/**
 * Panels presentation (phase 3, 1.4.19) built only from the phase-1
 * Design System. These composables receive already-known catalog and
 * detection values plus callbacks from PanelsScreen; they never fetch,
 * invent or guess server data, and they hold no SSH, wizard or
 * navigation logic. A panel whose install state was never probed
 * arrives as «بررسی نشده» and stays unknown on screen.
 */

/** Catalog filter; counts come from the real detection state. */
enum class PanelFilter(val label: String) {
    ALL("همه"),
    INSTALLED("نصب‌شده"),
    INSTALLABLE("قابل نصب")
}

@Composable
fun PanelsHeader(panelCount: Int, installedName: String?) {
    SectionHeader(
        title = "پنل‌ها",
        subtitle = buildString {
            append(PersianFormat.digits(panelCount))
            append(" پنل")
            if (installedName != null) {
                append(" · نصب‌شده روی این سرور: ")
                append(PersianFormat.isolate(installedName))
            }
        }
    )
}

/**
 * The server the catalog acts on. Name, address, connection status and
 * the detected panel only — the same real values the dashboard shows,
 * never repeated inside every panel card.
 */
@Composable
fun PanelServerCard(
    serverName: String,
    hostLabel: String,
    statusLabel: String,
    status: MrmStatus,
    panelLabel: String = "",
    lastCheckedLabel: String = ""
) {
    PremiumCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) {
                Text(
                    PersianFormat.mixed(serverName),
                    style = MaterialTheme.typography.titleMedium,
                    color = MrmColors.PrimaryText,
                    softWrap = true,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(statusLabel, status)
            }
            Text(
                PersianFormat.isolate(hostLabel),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = MrmColors.SecondaryText,
                softWrap = true
            )
            Text(
                PersianFormat.mixed("$panelLabel · $lastCheckedLabel"),
                style = MaterialTheme.typography.bodySmall,
                color = MrmColors.SecondaryText,
                softWrap = true
            )
        }
    }
}

@Composable
fun PanelFilterRow(
    selected: PanelFilter,
    installedCount: Int,
    onSelect: (PanelFilter) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
    ) {
        PanelFilter.entries.forEach { filter ->
            val label = if (filter == PanelFilter.INSTALLED && installedCount > 0) {
                "${filter.label} (${PersianFormat.digits(installedCount)})"
            } else {
                filter.label
            }
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MrmColors.Surface,
                    labelColor = MrmColors.SecondaryText,
                    selectedContainerColor = MrmColors.PrimaryContainer,
                    selectedLabelColor = MrmColors.Success
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = filter == selected,
                    borderColor = MrmColors.BorderSoft,
                    selectedBorderColor = MrmColors.Primary
                )
            )
        }
    }
}

/**
 * One catalog panel. The header (icon, name, type, status badge) reads
 * at a glance; the expanded body is supplied by PanelsScreen and keeps
 * the existing description, precheck, official command, wizard entry
 * and installed-panel management exactly as before. Only the header
 * toggles the accordion, so taps inside the body never collapse it.
 */
@Composable
fun PanelCard(
    icon: ImageVector,
    name: String,
    typeLabel: String,
    badgeText: String,
    badgeStatus: MrmStatus,
    installed: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    PremiumCard(
        Modifier.fillMaxWidth(),
        elevated = installed
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)) {
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = MrmSpacing.MinTouchTarget)
                    .clickable(
                        onClickLabel = if (open) "بستن $name" else "باز کردن $name",
                        role = Role.Button
                    ) { onToggle() }
                    .semantics {
                        stateDescription = if (open) "باز است" else "بسته است"
                        contentDescription = "$name، $badgeText"
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(MrmShapes.Control)
                        .background(
                            if (installed) MrmColors.PrimaryContainer
                            else MrmColors.ElevatedSurface
                        )
                        .border(
                            1.dp,
                            if (installed) MrmColors.Primary else MrmColors.BorderSoft,
                            MrmShapes.Control
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (installed) MrmColors.Success
                        else MrmColors.SecondaryText,
                        modifier = Modifier.size(MrmIconSizes.Medium)
                    )
                }
                Spacer(Modifier.width(MrmSpacing.Sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        PersianFormat.isolate(name),
                        style = MaterialTheme.typography.titleSmall,
                        color = MrmColors.PrimaryText,
                        softWrap = true
                    )
                    Text(
                        typeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MrmColors.SecondaryText,
                        softWrap = true
                    )
                }
                StatusBadge(badgeText, badgeStatus)
                Spacer(Modifier.width(MrmSpacing.Xxs))
                Icon(
                    if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MrmColors.SecondaryText,
                    modifier = Modifier.size(MrmIconSizes.Medium)
                )
            }
            if (open) content()
        }
    }
}

/** Real catalog facts for the expanded card: port and minimums. */
@Composable
fun PanelMetaLine(panelPort: Int?, minRamGb: Int, minDiskGb: Int) {
    val parts = buildList {
        if (panelPort != null) {
            add("پورت پنل ${PersianFormat.digits(panelPort)}")
        }
        add("حداقل رم ${PersianFormat.digits(minRamGb)} گیگ")
        add("دیسک ${PersianFormat.digits(minDiskGb)} گیگ")
    }
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MrmColors.SecondaryText,
        softWrap = true
    )
}

@Composable
fun PanelsEmptyState(
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    PremiumCard(Modifier.fillMaxWidth()) {
        EmptyState(
            title = title,
            message = message,
            icon = Icons.Default.Info,
            actionText = actionText,
            onAction = onAction
        )
    }
}

@Preview(name = "MRM Panels", showBackground = true, backgroundColor = 0xFF0B0D0F)
@Composable
private fun PanelsPreview() {
    // Sample values live only in this preview; the real screen is fed
    // by the catalog and the server's detected panel.
    MrmTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                Modifier.fillMaxSize().background(MrmColors.Background)
                    .verticalScroll(rememberScrollState())
                    .padding(MrmSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
            ) {
                PanelsHeader(panelCount = 12, installedName = "PasarGuard")
                PanelServerCard(
                    serverName = "سرور نمونه",
                    hostLabel = "example.com:22",
                    statusLabel = "آنلاین",
                    status = MrmStatus.Success,
                    panelLabel = "PasarGuard",
                    lastCheckedLabel = "آخرین بررسی: امروز"
                )
                PanelFilterRow(PanelFilter.ALL, installedCount = 1) {}
                PanelCard(
                    icon = Icons.Default.Dashboard,
                    name = "PasarGuard",
                    typeLabel = "روی این سرور فعال است",
                    badgeText = "نصب است",
                    badgeStatus = MrmStatus.Success,
                    installed = true,
                    open = true,
                    onToggle = {}
                ) {
                    PanelMetaLine(panelPort = 8000, minRamGb = 1, minDiskGb = 10)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MrmColors.Success,
                            modifier = Modifier.size(MrmIconSizes.Small)
                        )
                        Text(
                            "مدیریت پنل نصب‌شده از همین کارت انجام می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MrmColors.SecondaryText,
                            softWrap = true
                        )
                    }
                }
                PanelCard(
                    icon = Icons.Default.Hub,
                    name = "Rebecca",
                    typeLabel = "پنل هم‌خانوادهٔ PasarGuard",
                    badgeText = "نصب نیست",
                    badgeStatus = MrmStatus.Neutral,
                    installed = false,
                    open = false,
                    onToggle = {}
                ) {}
                PanelCard(
                    icon = Icons.Default.Hub,
                    name = "Marzban",
                    typeLabel = "پنل قدیمی، بدون نگهداری فعال",
                    badgeText = "بررسی نشده",
                    badgeStatus = MrmStatus.Warning,
                    installed = false,
                    open = false,
                    onToggle = {}
                ) {}
            }
        }
    }
}
