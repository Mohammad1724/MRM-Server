package com.mrm.server.ui.dashboard

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.ErrorState
import com.mrm.server.ui.designsystem.LoadingState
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
import com.mrm.server.ui.designsystem.IconButton as MrmIconButton

/**
 * Dashboard presentation (1.4.27 mockup 3, compacted in 1.4.28) built
 * only from the Design System tokens (dark navy + neon orange).
 * These composables receive already-measured values and callbacks
 * from ServerDetailScreen; they never fetch, invent or format
 * server data beyond the shared PersianFormat helpers, and they
 * hold no SSH or navigation logic.
 * Type scale (1.4.34), four clear levels by weight and size:
 * uptime alone 20sp Bold; server name 15sp SemiBold; section
 * titles and percents 13sp SemiBold; stat values, meter labels
 * and tool titles 13sp Medium; everything else 12sp Normal.
 * Orange is reserved for status and the
 * resource chart; tool icons use it softly so they stay alive
 * without competing with titles. Nothing under 12sp. Unknown values arrive as null /
 * «بررسی نشده» and stay unknown on screen. The resource chart is a
 * snapshot meters of the three measured percents — the app has
 * no CPU history, so no history line is drawn or implied.
 */

/**
 * One tool row on the dashboard; [status] is real, measured text.
 * [emphasizeStatus] marks a transient operation result (running,
 * just finished, just failed) so only that moments-old outcome is
 * shown in the semantic colour and SemiBold; a steady health
 * status stays quiet grey even when it is good.
 */
data class DashboardTool(
    val icon: ImageVector,
    val title: String,
    val status: String,
    val statusColor: Color,
    val emphasizeStatus: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Slim header from the mockup: server name + connection badge at
 * the RTL start, refresh/menu at the end with the server address
 * under them. Address is shown once, here.
 */
@Composable
fun DashboardHeader(
    serverName: String,
    hostLabel: String,
    statusLabel: String,
    status: MrmStatus,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onServerTap: (() -> Unit)? = null,
    menu: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .then(
                    if (onServerTap != null) {
                        Modifier.clickable(
                            onClickLabel = "تغییر سرور",
                            role = Role.Button
                        ) { onServerTap.invoke() }
                    } else {
                        Modifier
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    PersianFormat.mixed(serverName),
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MrmColors.PrimaryText,
                    softWrap = true,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                        .semantics { heading() }
                )
                if (onServerTap != null) {
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MrmColors.SecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                StatusBadge(statusLabel, status, compact = true)
            }
            Text(
                PersianFormat.isolate(hostLabel),
                    fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = FontFamily.Monospace,
                color = MrmColors.SecondaryText,
                softWrap = true,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.semantics {
                    contentDescription = "نشانی سرور: $hostLabel"
                }
            )
        }
        if (refreshing) {
            Box(
                Modifier.size(MrmIconSizes.TouchTarget)
                    .semantics { contentDescription = "در حال تازه‌سازی آمار و وضعیت ابزارها" },
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    Modifier.size(MrmIconSizes.Small),
                    color = MrmColors.Primary,
                    strokeWidth = 2.dp
                )
            }
        } else {
            MrmIconButton(
                icon = Icons.Default.Refresh,
                contentDescription = "تازه‌سازی آمار و وضعیت ابزارها",
                onClick = onRefresh
            )
        }
        menu()
    }
}

/** One hero stat: small label over a bold value, centred, wrapping. */
@Composable
private fun DashboardHeroStat(label: String, value: String, modifier: Modifier = Modifier, valueMaxLines: Int = 1) {
    Column(
        modifier.padding(horizontal = MrmSpacing.Xxs)
            .clearAndSetSemantics { contentDescription = "$label: $value" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MrmColors.SecondaryText,
            fontWeight = FontWeight.Normal,
            softWrap = true,
            textAlign = TextAlign.Center
        )
        Text(
            PersianFormat.mixed(value),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MrmColors.PrimaryText,
            softWrap = true,
            maxLines = valueMaxLines,
            overflow = if (valueMaxLines > 1) TextOverflow.Visible else TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Hero from the mockup: small «زمان روشن بودن سرور» label, the
 * uptime as one big number, then panel / OS / last check as three
 * stats. (The kernel/SSH-latency quiet line was removed in the
 * declutter pass; the kernel still lives in the update page details.)
 */
@Composable
fun DashboardHero(
    uptimeLabel: String,
    panelLabel: String,
    osName: String?,
    lastCheckedLabel: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            "زمان روشن بودن سرور",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
            color = MrmColors.SecondaryText,
            softWrap = true,
            textAlign = TextAlign.Center
        )
        Text(
            uptimeLabel,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MrmColors.PrimaryText,
            softWrap = true,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardHeroStat("پنل", panelLabel, Modifier.weight(0.9f))
            Box(
                Modifier.width(1.dp).fillMaxHeight().padding(vertical = 3.dp)
                    .background(MrmColors.Border)
            )
            DashboardHeroStat(
                "سیستم‌عامل",
                osName?.let { PersianFormat.latinPhrase(it) } ?: "بررسی نشده",
                Modifier.weight(1.35f),
                valueMaxLines = 2
            )
            Box(
                Modifier.width(1.dp).fillMaxHeight().padding(vertical = 3.dp)
                    .background(MrmColors.Border)
            )
            DashboardHeroStat("آخرین آمار", lastCheckedLabel, Modifier.weight(0.85f))
        }
    }
}

/**
 * One snapshot meter (1.4.32): label, real detail and percent on
 * one line over a slim 6dp horizontal track. The old vertical
 * blocks were mostly empty navy at low percents and read as three
 * ugly slabs; a horizontal track stays honest and legible at any
 * measured value. Unknown percent stays an empty track with
 * «—» / «بررسی نشده», never a guessed fill. Fill grows from the
 * RTL start; warning/error keep their semantic colours, normal
 * fill is the moonlight orange.
 */
@Composable
fun DashboardResourceBar(
    label: String,
    percent: Int?,
    detail: String,
    modifier: Modifier = Modifier
) {
    val fraction = (percent ?: 0).coerceIn(0, 100) / 100f
    // Honour the system animator scale: with animations off the
    // bars snap straight to the measured value instead of tweening.
    val context = LocalContext.current
    val animatorScale = remember {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        )
    }
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = if (animatorScale > 0f) 900 else 0),
        label = "dashboardResourceBar"
    )
    val barColor = when {
        percent == null -> MrmColors.SecondaryText
        percent >= 85 -> MrmColors.Error
        percent >= 70 -> MrmColors.Warning
        else -> MrmColors.Primary
    }
    Column(
        modifier.clearAndSetSemantics {
            contentDescription = buildString {
                append(label)
                append(": ")
                append(if (percent == null) "بررسی نشده" else PersianFormat.percent(percent))
                if (detail.isNotBlank()) {
                    append("، ")
                    append(detail.replace("\n", " "))
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            Text(
                label,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MrmColors.PrimaryText,
                fontWeight = FontWeight.Medium,
                softWrap = true,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Percent sits beside its label at the RTL start — the
            // same side the bar fills from — instead of across the
            // card at the far end. Detail stays at the end.
            // Vazirmatn SemiBold, not Monospace: the percent is
            // Persian digits, which monospace fonts do not carry.
            Text(
                if (percent == null) "—" else PersianFormat.percent(percent),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = barColor,
                softWrap = false
            )
            Text(
                PersianFormat.mixed(detail),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MrmColors.SecondaryText,
                fontWeight = FontWeight.Normal,
                softWrap = true,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        Box(
            Modifier.fillMaxWidth().height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MrmColors.ElevatedSurface)
        ) {
            if (animated > 0f) {
                Box(
                    Modifier.align(Alignment.CenterStart)
                        .fillMaxHeight()
                        // A tiny measured value stays visible as a
                        // sliver instead of vanishing.
                        .fillMaxWidth(animated.coerceAtLeast(0.02f))
                        .background(barColor)
                )
            }
        }
    }
}

/**
 * Resources card: quiet title, then the snapshot meters of CPU /
 * RAM / disk. Cores/load sit on the CPU row itself, in the same
 * detail slot RAM and disk use for used/total, so no meter is
 * the odd one out and nothing floats alone in the header. No
 * network card exists because the probe reports no traffic
 * counters, and no history line is drawn because the app stores
 * no CPU history.
 */
@Composable
fun DashboardResourcesCard(
    cpuPercent: Int?,
    cpuDetail: String,
    ramPercent: Int?,
    ramDetail: String,
    diskPercent: Int?,
    diskDetail: String
) {
    PremiumCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MrmSpacing.Md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "مصرف لحظه‌ای منابع",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MrmColors.PrimaryText,
                softWrap = true,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DashboardResourceBar("پردازنده", cpuPercent, cpuDetail)
                DashboardResourceBar("رم", ramPercent, ramDetail)
                DashboardResourceBar("دیسک", diskPercent, diskDetail)
            }
        }
    }
}

/** Grouped tool rows in one parent card; compact 48dp rows (1.4.30). */
@Composable
fun DashboardToolsCard(tools: List<DashboardTool>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "ابزارها",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MrmColors.PrimaryText,
            softWrap = true
        )
        MrmListCard {
            tools.forEachIndexed { index, tool ->
                MrmListRow(
                    icon = tool.icon,
                    title = tool.title,
                    subtitle = tool.status,
                    onClick = tool.onClick,
                    // Icons carry the moonlight orange softly —
                    // alive, but quieter than the bar/status orange.
                    // Warning/error subtitles stay semantic, and a
                    // transient operation result (emphasizeStatus)
                    // keeps its Success orange in SemiBold so a
                    // just-finished job is visible; a steady good
                    // health status stays quiet grey.
                    iconTint = MrmColors.Primary.copy(alpha = 0.82f),
                    subtitleColor = when {
                        tool.statusColor == MrmColors.Error ||
                            tool.statusColor == MrmColors.Warning -> tool.statusColor
                        tool.emphasizeStatus &&
                            tool.statusColor == MrmColors.Success -> MrmColors.Success
                        else -> MrmColors.SecondaryText
                    },
                    subtitleFontWeight = if (tool.emphasizeStatus) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    compact = true
                )
                if (index != tools.lastIndex) MrmRowDivider()
            }
        }
    }
}

/**
 * Full dashboard preview with sample values that exist only inside
 * this preview; the real screen passes measured server data
 * through the same components.
 */
@Preview(name = "MRM Dashboard", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DashboardPreview() {
    MrmTheme {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(MrmColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MrmSpacing.Sm, vertical = MrmSpacing.Xxs),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DashboardHeader(
                serverName = "سرور نمونه",
                hostLabel = "server.example.com:22",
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
            DashboardHero(
                uptimeLabel = PersianFormat.uptime(3L * 86_400 + 3_600),
                panelLabel = "PasarGuard",
                osName = "Ubuntu 24.04.5 LTS",
                lastCheckedLabel = "۱۱:۳۵"
            )
            DashboardResourcesCard(
                cpuPercent = 27,
                cpuDetail = "۴ هسته · بار ۱ دقیقه‌ای ۰·۲۲",
                ramPercent = 16,
                ramDetail = "۱·۲ از ۷·۷ گیگ",
                diskPercent = 10,
                diskDetail = "۷·۳ از ۷۶·۴ گیگ"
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
                        "هیچ سرویسی خراب نیست", MrmColors.Success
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
