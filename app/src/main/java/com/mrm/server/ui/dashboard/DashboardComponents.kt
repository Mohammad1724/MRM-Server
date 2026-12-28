package com.mrm.server.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.ErrorState
import com.mrm.server.ui.designsystem.LoadingState
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmIconSizes
import com.mrm.server.ui.designsystem.MrmShapes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmStatus
import com.mrm.server.ui.designsystem.MrmTheme
import com.mrm.server.ui.designsystem.PremiumCard
import com.mrm.server.ui.designsystem.SectionHeader
import com.mrm.server.ui.designsystem.StatusBadge
import com.mrm.server.ui.designsystem.IconButton as MrmIconButton

/**
 * Dashboard presentation (phase 2, 1.4.16) built only from the phase-1
 * Design System. These composables receive already-measured values and
 * callbacks from ServerDetailScreen; they never fetch, invent or format
 * server data beyond the shared PersianFormat helpers, and they hold no
 * SSH or navigation logic. Unknown values arrive as null / «بررسی نشده»
 * and stay unknown on screen.
 */

/** One tool row on the dashboard; [status] is real, measured text. */
data class DashboardTool(
    val icon: ImageVector,
    val title: String,
    val status: String,
    val statusColor: Color,
    val onClick: () -> Unit
)

@Composable
fun DashboardHeader(
    serverName: String,
    statusLabel: String,
    status: MrmStatus,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    menu: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            // Slim header (1.4.17): server name + connection status
            // only. Address and OS live in the status card below, so
            // they are not repeated here.
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
            ) {
                Text(
                    PersianFormat.mixed(serverName),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MrmColors.PrimaryText,
                    softWrap = true,
                    modifier = Modifier.weight(1f, fill = false)
                )
                StatusBadge(statusLabel, status)
            }
            if (refreshing) {
                Box(
                    Modifier.size(MrmIconSizes.TouchTarget)
                        .semantics { contentDescription = "در حال تازه‌سازی آمار" },
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        Modifier.size(MrmIconSizes.Medium),
                        color = MrmColors.Primary,
                        strokeWidth = 2.dp
                    )
                }
            } else {
                MrmIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "تازه‌سازی آمار",
                    onClick = onRefresh
                )
            }
            menu()
        }
    }
}

/** Label/value line inside the status card; wraps instead of clipping. */
@Composable
private fun DashboardDetailRow(label: String, value: String, ltr: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MrmColors.SecondaryText,
            softWrap = true,
            modifier = Modifier.widthIn(min = 104.dp, max = 150.dp)
        )
        if (ltr) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MrmColors.PrimaryText,
                    softWrap = true,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                PersianFormat.mixed(value),
                style = MaterialTheme.typography.bodyMedium,
                color = MrmColors.PrimaryText,
                softWrap = true,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Overall server state from real fields only: connection status, uptime,
 * address, last check, approximate SSH response time (the measured
 * SSH exec round trip minus the CPU sampling sleep — not a ping),
 * OS/kernel and detected panel. Anything
 * the probe did not report is shown as «بررسی نشده», never guessed.
 */
@Composable
fun DashboardStatusCard(
    uptimeLabel: String,
    hostLabel: String,
    lastCheckedLabel: String,
    latencyLabel: String?,
    osName: String?,
    kernel: String?,
    panelLabel: String
) {
    PremiumCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
            // Connection status lives once, in the header badge.
            Text(
                "وضعیت سرور",
                style = MaterialTheme.typography.titleMedium,
                color = MrmColors.PrimaryText,
                softWrap = true
            )
            DashboardDetailRow("زمان روشن بودن", uptimeLabel)
            DashboardDetailRow("نشانی سرور", hostLabel, ltr = true)
            DashboardDetailRow("آخرین بررسی", lastCheckedLabel)
            latencyLabel?.let { DashboardDetailRow("زمان پاسخ SSH (تقریبی)", it) }
            DashboardDetailRow(
                "سیستم‌عامل",
                osName?.let { PersianFormat.latinPhrase(it) } ?: "بررسی نشده"
            )
            kernel?.let { DashboardDetailRow("کرنل", it, ltr = true) }
            DashboardDetailRow("پنل", panelLabel)
        }
    }
}

/** Animated resource ring; unknown percent stays «—» / «بررسی نشده». */
@Composable
fun DashboardResourceRing(
    label: String,
    percent: Int?,
    detail: String,
    modifier: Modifier = Modifier,
    ringSize: Dp? = null
) {
    // Scale the ring with the system font scale (main-branch
    // accessibility refinement) so the percentage keeps the same
    // relationship to its container at large font sizes.
    val fontScale = LocalDensity.current.fontScale
    val resolvedRingSize = ringSize ?: (76.dp * fontScale)
    val ringStroke = 9.dp * (resolvedRingSize / 76.dp)
    val fraction = (percent ?: 0).coerceIn(0, 100) / 100f
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 900),
        label = "dashboardResourceRing"
    )
    val ringColor = when {
        percent == null -> MrmColors.SecondaryText
        percent >= 85 -> MrmColors.Error
        percent >= 70 -> MrmColors.Warning
        else -> MrmColors.Primary
    }
    Column(
        modifier.semantics {
            contentDescription = buildString {
                append(label)
                append(": ")
                append(if (percent == null) "بررسی نشده" else PersianFormat.percent(percent))
                append("، ")
                append(detail.replace("\n", " "))
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(resolvedRingSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = ringStroke.toPx()
                drawArc(
                    color = MrmColors.ElevatedSurface,
                    startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (animated > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f, sweepAngle = 360f * animated,
                        useCenter = false,
                        // Round caps inflate tiny values (2% looked like
                        // a blob); butt cap keeps the arc proportional.
                        style = Stroke(
                            width = stroke,
                            cap = if (animated < 0.06f) StrokeCap.Butt else StrokeCap.Round
                        )
                    )
                }
            }
            Text(
                if (percent == null) "—" else PersianFormat.percent(percent),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = MrmColors.PrimaryText,
                softWrap = true,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(MrmSpacing.Xxs + 2.dp))
        Text(
            label,
            modifier = Modifier.heightIn(min = 20.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MrmColors.SecondaryText,
            softWrap = true,
            textAlign = TextAlign.Center
        )
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MrmColors.SecondaryText,
            modifier = Modifier.heightIn(min = 36.dp).padding(horizontal = 1.dp),
            textAlign = TextAlign.Center,
            softWrap = true
        )
    }
}

/** CPU / RAM / disk from the measured snapshot; no network card exists
 *  because the probe reports no traffic counters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardResourcesCard(
    cpuLabel: String,
    cpuPercent: Int?,
    cpuDetail: String,
    ramPercent: Int?,
    ramDetail: String,
    diskPercent: Int?,
    diskDetail: String
) {
    PremiumCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)) {
            SectionHeader(title = "منابع سیستم")
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val availableWidth = maxWidth
                val fontScale = LocalDensity.current.fontScale
                val desiredRingSize = 76.dp * fontScale
                val ringSize = if (desiredRingSize > availableWidth) {
                    availableWidth
                } else {
                    desiredRingSize
                }
                val ringColumnWidth = if (ringSize + MrmSpacing.Sm > availableWidth) {
                    availableWidth
                } else {
                    ringSize + MrmSpacing.Sm
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs),
                    verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm),
                    maxItemsInEachRow = 3
                ) {
                    val ringModifier = Modifier
                        .width(ringColumnWidth)
                        .weight(1f)
                    DashboardResourceRing(
                        cpuLabel, cpuPercent, cpuDetail, ringModifier, ringSize
                    )
                    DashboardResourceRing("رم", ramPercent, ramDetail, ringModifier, ringSize)
                    DashboardResourceRing(
                        "دیسک", diskPercent, diskDetail, ringModifier, ringSize
                    )
                }
            }
        }
    }
}

/** Grouped tool rows in one premium card; each row is a 56dp+ target. */
@Composable
fun DashboardToolsCard(tools: List<DashboardTool>) {
    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)) {
        SectionHeader(title = "ابزارها")
        PremiumCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) {
            Column {
                tools.forEachIndexed { index, tool ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(onClickLabel = tool.title, role = Role.Button) {
                                tool.onClick()
                            }
                            .heightIn(min = 56.dp)
                            .padding(
                                horizontal = MrmSpacing.Md,
                                vertical = MrmSpacing.Sm
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(MrmShapes.Control)
                                .background(MrmColors.ElevatedSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                tool.icon,
                                contentDescription = null,
                                tint = MrmColors.Primary,
                                modifier = Modifier.size(MrmIconSizes.Medium)
                            )
                        }
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                tool.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MrmColors.PrimaryText,
                                softWrap = true
                            )
                            Text(
                                PersianFormat.mixed(tool.status),
                                style = MaterialTheme.typography.bodySmall,
                                color = tool.statusColor,
                                softWrap = true
                            )
                        }
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = null,
                            tint = MrmColors.SecondaryText,
                            modifier = Modifier.size(MrmIconSizes.Small)
                        )
                    }
                    if (index != tools.lastIndex) {
                        Box(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = MrmSpacing.Md)
                                .height(1.dp)
                                .background(MrmColors.BorderSoft)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full dashboard preview with sample values that exist only inside this
 * preview; the real screen passes measured server data through the same
 * components.
 */
@Preview(name = "MRM Dashboard", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DashboardPreview() {
    MrmTheme {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(MrmColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(MrmSpacing.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Md)
        ) {
            DashboardHeader(
                serverName = "سرور نمونه",
                statusLabel = "آنلاین",
                status = MrmStatus.Success,
                refreshing = false,
                onRefresh = {},
                menu = {
                    MrmIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "گزینه‌های سرور",
                        onClick = {}
                    )
                }
            )
            DashboardStatusCard(
                uptimeLabel = PersianFormat.uptime(16L * 86_400 + 15L * 3_600),
                hostLabel = "server.example.com:22",
                lastCheckedLabel = "آخرین بررسی ۰۸:۰۰",
                latencyLabel = PersianFormat.latency(42),
                osName = "Ubuntu 24.04.5 LTS",
                kernel = "6.8.0-147-generic",
                panelLabel = "PasarGuard نصب است"
            )
            DashboardResourcesCard(
                cpuLabel = "پردازنده",
                cpuPercent = 10,
                cpuDetail = "۴ هسته · بار ۰·۴۲",
                ramPercent = 16,
                ramDetail = "۱·۲ از ۷·۷ گیگ",
                diskPercent = 30,
                diskDetail = "۲۳·۰ از ۷۶·۴ گیگ"
            )
            DashboardToolsCard(
                listOf(
                    DashboardTool(
                        Icons.Default.SystemUpdate, "آپدیت و آپگرید",
                        "سرور به‌روز است", MrmColors.Success
                    ) {},
                    DashboardTool(
                        Icons.Default.Speed, "اپتیمایز، BBR و ساعت",
                        "BBR فعال است · ساعت: همگام است", MrmColors.Success
                    ) {},
                    DashboardTool(
                        Icons.Default.Shield, "فایروال و Fail2Ban",
                        "Fail2Ban: فعال · فایروال: روشن", MrmColors.SecondaryText
                    ) {},
                    DashboardTool(
                        Icons.Default.Apps, "سرویس‌ها و لاگ‌ها",
                        "واحد خرابی نیست", MrmColors.Success
                    ) {},
                    DashboardTool(
                        Icons.Default.Favorite, "مشکل‌ها و سلامت",
                        "در بررسی قبلی مشکلی نبود", MrmColors.Success
                    ) {},
                    DashboardTool(
                        Icons.Default.Backup, "بکاپ و ریستور",
                        "آخرین بکاپ امروز", MrmColors.Success
                    ) {}
                )
            )
            LoadingState(message = "در حال بررسی وضعیت سرور…")
            ErrorState(
                title = "آمار تازه گرفته نشد",
                message = "سرور پاسخ نداد یا ورود رد شد. اعداد بالا آخرین نتیجهٔ ذخیره‌شده‌اند.",
                onRetry = {}
            )
        }
    }
}
