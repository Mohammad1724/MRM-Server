package com.mrm.server.ui.tunnels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.EmptyState
import com.mrm.server.ui.designsystem.InstallBadge
import com.mrm.server.ui.designsystem.MrmListCard
import com.mrm.server.ui.designsystem.MrmListRow
import com.mrm.server.ui.designsystem.MrmRowDivider
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmIconSizes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmStatus
import com.mrm.server.ui.designsystem.MrmTheme
import com.mrm.server.ui.designsystem.PremiumCard
import com.mrm.server.ui.designsystem.StatusBadge

/**
 * Tunnels presentation (phase 4, 1.4.20) built only from the phase-1
 * Design System. These composables receive already-known catalog and
 * precheck values plus callbacks from TunnelsScreen; they never fetch,
 * invent or guess server data, and they hold no SSH, systemd, wizard
 * or navigation logic.
 *
 * Honest state boundary: the real precheck probe only reports which
 * MRM tunnel units exist on the server. It does not report whether a
 * service is running, stopped or failed, so this page never claims
 * Running/Stopped/Failed — a tunnel is «نصب است» (unit present),
 * «نصب نیست» (probe ran, unit absent) or «بررسی نشده» (probe has not
 * completed). Service state is only shown by the existing manage
 * actions' real output (restart/logs/stop) inside the card.
 */

/** Catalog filter; counts come from the real precheck state. */
enum class TunnelFilter(val label: String) {
    ALL("همه"),
    INSTALLED("نصب‌شده"),
    INSTALLABLE("قابل نصب")
}

@Composable
fun TunnelsHeader(tunnelCount: Int, installedCount: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
        Text(
            "تانل‌ها",
            style = MaterialTheme.typography.titleLarge,
            color = MrmColors.PrimaryText
        )
        Text(
            buildString {
                append(PersianFormat.digits(tunnelCount))
                append(" تانل")
                if (installedCount != null && installedCount > 0) {
                    append(" · نصب‌شده روی این سرور: ")
                    append(PersianFormat.digits(installedCount))
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MrmColors.SecondaryText
        )
    }
}

/**
 * The server the catalog acts on. Name, address, connection status
 * and last check only — the same real values the dashboard shows,
 * never repeated inside every tunnel card.
 */
@Composable
fun TunnelServerCard(
    serverName: String,
    hostLabel: String,
    statusLabel: String,
    status: MrmStatus
) {
    PremiumCard(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(MrmSpacing.Sm)
    ) {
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
        }
    }
}

@Composable
fun TunnelFilterRow(
    selected: TunnelFilter,
    installedCount: Int,
    onSelect: (TunnelFilter) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
    ) {
        TunnelFilter.entries.forEach { filter ->
            val label = if (filter == TunnelFilter.INSTALLED && installedCount > 0) {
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
 * One catalog tunnel. The header (icon, name, category, status badge)
 * reads at a glance; the expanded body is supplied by TunnelsScreen
 * and keeps the existing description, manage actions and wizard entry
 * exactly as before. Only the header toggles the accordion, so taps
 * inside the body never collapse it.
 */
@Composable
fun TunnelCard(
    icon: ImageVector,
    name: String,
    typeLabel: String,
    badgeText: String,
    badgeStatus: MrmStatus,
    installed: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    showDivider: Boolean = false,
    content: @Composable () -> Unit
) {
    // Unified 56dp row (1.4.26) inside the parent list card; the
    // expanded body keeps description/manage/wizard exactly as-is.
    Column {
        MrmListRow(
            icon = icon,
            title = name,
            subtitle = typeLabel,
            onClick = onToggle,
            iconTint = if (installed) MrmColors.Primary else MrmColors.SecondaryText,
            clickLabel = if (open) "بستن $name" else "باز کردن $name",
            stateLabel = if (open) "باز است" else "بسته است"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
            ) {
                InstallBadge(badgeText, badgeStatus)
                Icon(
                    if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MrmColors.SecondaryText,
                    modifier = Modifier.size(MrmIconSizes.Medium)
                )
            }
        }
        if (open) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(
                        start = MrmSpacing.CardPadding,
                        end = MrmSpacing.CardPadding,
                        bottom = MrmSpacing.CardPadding
                    ),
                verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) { content() }
        }
        if (showDivider) MrmRowDivider()
    }
}

/**
 * Real catalog facts for the expanded card: category, pinned version
 * and the default listen port/protocol. A zero port means the tunnel
 * needs no inbound port (Cloudflare/Tailscale) and is said plainly
 * instead of showing a fake port.
 */
@Composable
fun TunnelMetaLine(
    categoryLabel: String,
    version: String,
    defaultPort: Int,
    portProtocol: String
) {
    val portPart = if (defaultPort > 0) {
        "پورت پیش‌فرض: " + PersianFormat.isolate(
            "${PersianFormat.digits(defaultPort)} ${portProtocol.uppercase()}"
        )
    } else {
        "بدون پورت ورودی"
    }
    Text(
        PersianFormat.mixed(
            "$categoryLabel · نسخهٔ ${PersianFormat.isolate(version)} · $portPart"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MrmColors.SecondaryText,
        softWrap = true
    )
}

@Composable
fun TunnelsEmptyState(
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

@Preview(name = "MRM Tunnels", showBackground = true, backgroundColor = 0xFF0B0D0F)
@Composable
private fun TunnelsPreview() {
    // Sample values live only in this preview; the real screen is fed
    // by the catalog and the server's tunnel precheck probe.
    MrmTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                Modifier.fillMaxSize().background(MrmColors.Background)
                    .verticalScroll(rememberScrollState())
                    .padding(MrmSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
            ) {
                TunnelsHeader(tunnelCount = 20, installedCount = 1)
                TunnelServerCard(
                    serverName = "سرور نمونه",
                    hostLabel = "example.com:22",
                    statusLabel = "آنلاین",
            status = MrmStatus.Success
                )
                TunnelFilterRow(TunnelFilter.ALL, installedCount = 1) {}
                MrmListCard {
                TunnelCard(
                    icon = Icons.Default.Hub,
                    name = "BackPack",
                    typeLabel = "روی این سرور نصب است",
                    badgeText = "نصب است",
                    badgeStatus = MrmStatus.Success,
                    installed = true,
                    open = true,
                    onToggle = {},
                    showDivider = true
                ) {
                    TunnelMetaLine(
                        categoryLabel = "تونل معکوس",
                        version = "v2.1.0",
                        defaultPort = 8443,
                        portProtocol = "tcp"
                    )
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
                            "ری‌استارت، لاگ و توقف سرویس از همین کارت انجام می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MrmColors.SecondaryText,
                            softWrap = true
                        )
                    }
                }
                TunnelCard(
                    icon = Icons.Default.Shield,
                    name = "WireGuard",
                    typeLabel = "VPN",
                    badgeText = "نصب نیست",
                    badgeStatus = MrmStatus.Neutral,
                    installed = false,
                    open = false,
                    onToggle = {},
                    showDivider = true
                ) {}
                TunnelCard(
                    icon = Icons.Default.Hub,
                    name = "FRP",
                    typeLabel = "تونل معکوس",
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
}
