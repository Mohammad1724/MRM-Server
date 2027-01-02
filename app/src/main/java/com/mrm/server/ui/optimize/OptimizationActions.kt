package com.mrm.server.ui.optimize

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mrm.server.Danger
import com.mrm.server.DnsMenu
import com.mrm.server.LineSoft
import com.mrm.server.OptimizeSection
import com.mrm.server.OptimizeTaskRow
import com.mrm.server.QdiscMenu
import com.mrm.server.SuccessGreen
import com.mrm.server.SurfaceCard
import com.mrm.server.ui.firewall.TelegramAlertMenu
import com.mrm.server.TextPrimary
import com.mrm.server.UpdateUnifiedRow
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.OptimizationHint
import com.mrm.server.model.PersianFormat
import com.mrm.server.operation.OperationCenter
import com.mrm.server.operation.OperationImpact
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationStart
import com.mrm.server.operation.ProcessStateRegistry
import com.mrm.server.operation.rememberOperationHost
import com.mrm.server.operation.rememberProcessState
import com.mrm.server.security.BiometricUnlock
import com.mrm.server.security.CredentialVault
import com.mrm.server.security.VaultRead
import com.mrm.server.ssh.HostKeyPins
import com.mrm.server.ssh.JschSshClient
import com.mrm.server.ssh.SshResult
import com.mrm.server.taskIcon
import com.mrm.server.ui.backup.BackupSection
import com.mrm.server.ui.dashboard.DashboardHeader
import com.mrm.server.ui.dashboard.DashboardHero
import com.mrm.server.ui.dashboard.DashboardResourcesCard
import com.mrm.server.ui.dashboard.DashboardTool
import com.mrm.server.ui.dashboard.DashboardToolsCard
import com.mrm.server.ui.designsystem.ConfirmationDialog
import com.mrm.server.ui.designsystem.ErrorState
import com.mrm.server.ui.designsystem.IconButton as MrmIconButton
import com.mrm.server.ui.designsystem.LoadingState
import com.mrm.server.ui.designsystem.MrmAppColors
import com.mrm.server.ui.designsystem.MrmAppShapes
import com.mrm.server.ui.designsystem.MrmBreakpoints
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmListCard
import com.mrm.server.ui.designsystem.MrmShapes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmStatus
import com.mrm.server.ui.designsystem.MrmTheme
import com.mrm.server.ui.designsystem.PremiumCard
import com.mrm.server.ui.designsystem.PrimaryButton
import com.mrm.server.ui.designsystem.SecondaryButton
import com.mrm.server.ui.designsystem.StatusBadge
import com.mrm.server.ui.designsystem.mrmMotionEnabled
import com.mrm.server.ui.designsystem.mrmScreenTransition
import com.mrm.server.ui.detail.ServerDetailScreen
import com.mrm.server.ui.files.FileActionBar
import com.mrm.server.ui.files.FileBreadcrumb
import com.mrm.server.ui.files.FileClipboardBar
import com.mrm.server.ui.files.FileDiskBar
import com.mrm.server.ui.files.FileEntryCard
import com.mrm.server.ui.files.FileManagerScreen
import com.mrm.server.ui.files.FileSearchBar
import com.mrm.server.ui.files.FileSortRow
import com.mrm.server.ui.files.FileTransferCard
import com.mrm.server.ui.files.FilesEmptyState
import com.mrm.server.ui.files.FilesHeader
import com.mrm.server.ui.files.FilesSectionHeader
import com.mrm.server.ui.health.HealthSection
import com.mrm.server.ui.lock.LockScreen
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.optimize.OptimizationActions
import com.mrm.server.ui.panels.GenericPanelWizard
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
import com.mrm.server.ui.panels.PanelsScreen
import com.mrm.server.ui.panels.PasarGuardWizard
import com.mrm.server.ui.panels.ThreeXUiWizard
import com.mrm.server.ui.security.SecuritySection
import com.mrm.server.ui.services.ServicesLogsSection
import com.mrm.server.ui.settings.SettingsScreen
import com.mrm.server.ui.terminal.TerminalScreen
import com.mrm.server.ui.tunnels.TunnelCard
import com.mrm.server.ui.tunnels.TunnelFilter
import com.mrm.server.ui.tunnels.TunnelFilterRow
import com.mrm.server.ui.tunnels.TunnelMetaLine
import com.mrm.server.ui.tunnels.TunnelServerCard
import com.mrm.server.ui.tunnels.TunnelWizard
import com.mrm.server.ui.tunnels.TunnelsEmptyState
import com.mrm.server.ui.tunnels.TunnelsHeader
import com.mrm.server.ui.tunnels.TunnelsScreen
import com.mrm.server.ui.update.RawLogTerminal
import com.mrm.server.ui.update.UpdateRadarCard
import java.security.SecureRandom
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Extracted from MainActivity.kt in phase F without behaviour changes:
// the body is byte-identical, only the visibility moved from private
// (file) to internal (module). Unused imports are warnings only.

@Composable
internal fun OptimizationActions(
    state: MaintenanceState?, checking: Boolean, failed: Boolean, enabled: Boolean,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {},
    onBbr: () -> Unit, onTime: () -> Unit, onRetry: () -> Unit,
    onTask: (MaintenanceTask) -> Unit = {}
) {
    // 1.4.49: same flat row language as the update page. Status is
    // said once, inside the action row it belongs to; there are no
    // half-empty status cards repeating the header and the buttons.
    val bbrHint = state?.let { MaintenanceTask.BBR.optimizationHint(it) }
    val bbrSubtitle = when {
        checking -> "در حال بررسی وضعیت شبکه…"
        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
        state == null -> "وضعیت بررسی نشده"
        bbrHint == OptimizationHint.BBR_EXTERNAL ->
            "BBR فعال است؛ تنظیم دستی دست نمی‌خورد"
        bbrHint == OptimizationHint.BBR_UNSUPPORTED ->
            "کرنل از BBR پشتیبانی نمی‌کند"
        bbrHint == OptimizationHint.BBR_UNSAFE ->
            "فایل تنظیم امن نیست؛ جزئیات را ببین"
        state.mrmBbrApplied == true && state.bbrActive == true ->
            "BBR فعال است؛ فقط تنظیم اپ حذف می‌شود"
        state.mrmBbrApplied == true && state.bbrActive == false ->
            "تنظیم اپ هست ولی BBR فعال نیست"
        state.mrmBbrApplied == true ->
            "تنظیم اپ هست؛ فعال بودن BBR نامعلوم است"
        state.congestionControl != null -> buildString {
            append("الگوریتم فعلی: ${state.congestionControl}")
            state.defaultQdisc?.let { append("؛ صف: $it") }
        }
        else -> "الگوریتم فعلی نامعلوم است"
    } + if (
        !checking && !failed && state?.mrmBbrApplied == true &&
        state.bbrBackupPresent == false
    ) "؛ پشتیبان مقدارهای قبلی پیدا نشد" else ""
    val timeHint = state?.let { MaintenanceTask.TIME_SYNC.optimizationHint(it) }
    val serverClock = state?.let {
        PersianFormat.serverClock(it.serverClockEpochSeconds, it.timezone)
    }
    val timeSubtitle = buildString {
        append(
            when {
                checking -> "در حال بررسی وضعیت ساعت…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.timeSyncActive == true && state.ntpEnabled == false ->
                    "همگام است؛ NTP خاموش است"
                state.timeSyncActive == true -> "همگام است"
                state.ntpEnabled == true && state.timeSyncActive == false ->
                    "NTP روشن است؛ هنوز همگام نیست"
                state.ntpEnabled == true ->
                    "NTP روشن است؛ همگام بودن نامعلوم است"
                timeHint == OptimizationHint.TIME_UNSUPPORTED ->
                    "ابزار همگام‌سازی پیدا نشد"
                state.ntpEnabled == false -> "NTP خاموش است"
                state.timeSyncActive == false -> "همگام نیست"
                else -> "وضعیت نامعلوم است"
            }
        )
        if (!checking && !failed && serverClock != null) {
            append("؛ ساعت سرور $serverClock")
        }
        if (!checking && !failed && serverClock != null) {
            append("؛ منطقهٔ زمانی ${state?.timezone ?: "UTC"}")
        } else if (!checking && !failed) state?.timezone?.let {
            append("؛ منطقهٔ زمانی $it")
        }
        if (!checking && !failed && serverClock != null) {
            PersianFormat.timezoneDifferenceNote(state?.timezone)?.let {
                append("؛ $it")
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "عملیات", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
            )
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                operationTask?.let { op ->
                    val operationLabel = when {
                        op == MaintenanceTask.BBR -> "BBR"
                        op.isDnsTask -> "DNS"
                        else -> op.label
                    }
                    UpdateUnifiedRow(
                        title = when {
                            operationRunning -> "در حال انجام: $operationLabel…"
                            operationSucceeded == true -> "تمام شد: $operationLabel"
                            operationSucceeded == false -> "ناموفق: $operationLabel"
                            else -> "نتیجه هنوز تأیید نشده: $operationLabel"
                        },
                        subtitle = if (operationRunning) {
                            "برای دیدن روند زنده بزن"
                        } else "برای دیدن نتیجه بزن",
                        icon = taskIcon(op),
                        iconTone = when {
                            operationRunning -> Warn
                            operationSucceeded == true -> SuccessGreen
                            operationSucceeded == false -> Danger
                            else -> Warn
                        },
                        onClick = onViewOperation
                    )
                    HorizontalDivider(color = LineSoft)
                }
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.BBR.actionLabel(it) }
                        ?: "فعال‌سازی BBR",
                    subtitle = bbrSubtitle,
                    icon = Icons.Default.Speed,
                    iconTone = if (state?.bbrActive == true) SuccessGreen else null,
                    warning = bbrHint == OptimizationHint.BBR_UNSUPPORTED ||
                        bbrHint == OptimizationHint.BBR_UNSAFE ||
                        (
                            state?.mrmBbrApplied == true &&
                                state.bbrBackupPresent == false
                            ),
                    info = "BBR الگوریتم کنترل ازدحام شبکه است و با صف fq " +
                        "برای سرعت و پایداری تانل‌ها به کار می‌رود. " +
                        "قبل از تغییر تأیید می‌گیری و تنظیم اپ از همین‌جا برگشت‌پذیر است.",
                    dimmed = !enabled,
                    onClick = onBbr
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.NET_PROFILE.actionLabel(it) }
                        ?: "پروفایل شبکهٔ سرور VPN",
                    subtitle = when {
                        checking -> "در حال بررسی وضعیت شبکه…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.mrmNetProfileApplied == true ->
                            "فعال است؛ بافر TCP تا ۶۴ مگابایت، صف اتصال ۸۱۹۲"
                        state.tcpRmemMax != null ->
                            "بافر فعلی TCP: ${PersianFormat.mib(state.tcpRmemMax)}؛ " +
                                "صف اتصال: ${state.somaxconn?.let { PersianFormat.digits(it) } ?: "نامعلوم"}"
                        else -> "وضعیت نامعلوم است"
                    },
                    icon = Icons.Default.Router,
                    iconTone = if (state?.mrmNetProfileApplied == true) {
                        SuccessGreen
                    } else null,
                    info = "بافرهای TCP و UDP و صف اتصال را برای سرور پرکاربر " +
                        "بزرگ‌تر می‌کند و keepalive اتصال مرده را زودتر پیدا می‌کند. " +
                        "مقدارهای قبلی ذخیره می‌شوند و از همین‌جا برگشت‌پذیر است.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.NET_PROFILE) }
                )
                HorizontalDivider(color = LineSoft)
                DnsMenu(
                    state = state, checking = checking, failed = failed,
                    dimmed = !enabled, onTask = onTask
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.NOFILE_LIMIT.actionLabel(it) }
                        ?: "سقف فایل باز (nofile)",
                    subtitle = when {
                        checking -> "در حال بررسی سقف فایل باز…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.mrmNofileApplied == true ->
                            "فعال است؛ سقف ۱٬۰۴۸٬۵۷۶ برای سرویس‌های تازه"
                        state.nofileSoftLimit != null ->
                            "سقف فعلی: ${PersianFormat.digits(state.nofileSoftLimit)}؛ " +
                                "پیشنهاد: ۱٬۰۴۸٬۵۷۶"
                        else -> "وضعیت نامعلوم است"
                    },
                    icon = Icons.Default.FolderOpen,
                    iconTone = if (state?.mrmNofileApplied == true) {
                        SuccessGreen
                    } else null,
                    info = "سقف فایل و سوکت باز سرویس‌ها را بالا می‌برد تا پنل و " +
                        "تانل پرکاربر به خطای too many open files نخورند. سرویس " +
                        "در حال اجرا بعد از ری‌استارت خودش سقف تازه را می‌گیرد.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.NOFILE_LIMIT) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.ZRAM.actionLabel(it) }
                        ?: "سواپ فشردهٔ zram",
                    subtitle = when {
                        checking -> "در حال بررسی zram…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.zramActive == true && state.mrmZramApplied == true ->
                            "فعال است؛ ${PersianFormat.gib(state.zramSizeKb)}" +
                                (state.zramAlgorithm?.let { "؛ $it" } ?: "")
                        state.zramActive == true ->
                            "zram دستی فعال است؛ تنظیمش دست نمی‌خورد"
                        state.zramAvailable == false ->
                            "کرنل از zram پشتیبانی نمی‌کند"
                        state.memTotalKb != null ->
                            "فعال نیست؛ نصف رم (${PersianFormat.gib(state.memTotalKb / 2)}) سواپ فشرده می‌شود"
                        else -> "فعال نیست"
                    },
                    icon = Icons.Default.Compress,
                    iconTone = if (state?.zramActive == true) SuccessGreen else null,
                    warning = state?.zramAvailable == false,
                    info = "سواپ فشرده داخل خود رم است؛ زیر فشار رم جلوی کشته شدن " +
                        "پنل و تانل را می‌گیرد و از سواپ دیسکی خیلی سریع‌تر است. " +
                        "بعد از ری‌استارت هم برمی‌گردد و از همین‌جا خاموش می‌شود.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.ZRAM) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "همگام‌سازی ساعت",
                    subtitle = timeSubtitle,
                    icon = Icons.Default.Schedule,
                    iconTone = if (
                        state?.timeSyncActive == true && state.ntpEnabled != false
                    ) SuccessGreen else null,
                    warning = timeHint == OptimizationHint.TIME_UNSUPPORTED ||
                        (state?.timeSyncActive == true && state.ntpEnabled == false),
                    info = "NTP ساعت سرور را با ساعت دقیق همگام می‌کند؛ " +
                        "ساعت غلط گواهی SSL و توکن‌ها را خراب می‌کند. " +
                        "این عملیات فقط همگام‌سازی ساعت را روشن می‌کند و " +
                        "منطقهٔ زمانی عوض نمی‌شود.",
                    dimmed = !enabled,
                    onClick = onTime
                )
            }
        }
        OptimizeSection("سلامت و دیسک") {
            OptimizeTaskRow(
                MaintenanceTask.SERVER_HEALTH_REPORT, state, checking, failed,
                enabled, onTask,
                info = "فقط خواندنی است: سرویس خراب، ری‌استارت لازم، " +
                    "انقضای گواهی، پورت‌های بیرون از UFW و Docker، " +
                    "کمبود رم و ورود ناموفق SSH با عدد واقعی گزارش می‌شود؛ " +
                    "امتیاز ساختگی داده نمی‌شود.",
                warning = (state?.failedServiceCount ?: 0) > 0 ||
                    (state?.certNearestDays ?: 99) <= 14 ||
                    (state?.exposedPortCount ?: 0) > 0,
                good = state?.failedServiceCount == 0 &&
                    (state.certNearestDays ?: 99) > 14 &&
                    state.exposedPortCount == 0
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DISK_ANALYSIS, state, checking, failed,
                enabled, onTask,
                info = "فقط اندازه می‌گیرد و پیش‌نمایش پاک‌سازی را ذخیره " +
                    "می‌کند: کرنل قدیمی، لاگ چرخیده، coredump، کش‌ها، " +
                    "فایل موقت و فایل حذف‌شدهٔ هنوز باز.",
                warning = (state?.diskUsedPercent ?: 0) >= 90,
                good = state?.diskPreviewTotalKb != null
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DEEP_CLEANUP, state, checking, failed,
                enabled, onTask,
                info = "فقط با پیش‌نمایش تازهٔ تحلیل دیسک و تأیید جدا " +
                    "اجرا می‌شود. Volume و دیتابیس و ایمیج Docker و " +
                    "فایل کاربر دست نمی‌خورند.",
                warning = state?.diskPreviewEpochSeconds == null,
                good = false
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DOCKER_LOG_LIMIT, state, checking, failed,
                enabled, onTask,
                info = "لاگ کانتینر تازه سقف ۱۰ مگابایت و ۳ فایل می‌گیرد " +
                    "تا دیسک پر نشود. Docker ری‌استارت می‌شود و تنظیم " +
                    "قبلی برای برگشت بکاپ می‌شود.",
                good = state?.mrmDockerLogLimit == true
            )
        }
        OptimizeSection("پایش و هشدار") {
            OptimizeTaskRow(
                MaintenanceTask.MONITORING, state, checking, failed,
                enabled, onTask,
                info = "هر ۵ دقیقه مصرف پردازنده، بار، رم، دیسک و شبکه " +
                    "ثبت می‌شود و vnStat ترافیک روزانه و ماهانه را نگه " +
                    "می‌دارد تا علت کندی بعداً معلوم باشد.",
                good = state?.mrmMonitorApplied == true
            )
            HorizontalDivider(color = LineSoft)
            TelegramAlertMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        OptimizeSection("حافظه و اتصال") {
            OptimizeTaskRow(
                MaintenanceTask.CONNTRACK, state, checking, failed,
                enabled, onTask,
                info = "سقف جدول ردیابی اتصال متناسب با رم بالا می‌رود " +
                    "تا با کاربر و Docker زیاد، اتصال تازه بی‌صدا دراپ " +
                    "نشود. مقدار قبلی برای برگشت ذخیره می‌شود.",
                warning = state?.conntrackMax != null &&
                    state.conntrackCount != null &&
                    state.conntrackCount > state.conntrackMax * 8 / 10,
                good = state?.mrmConntrackApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.EARLYOOM, state, checking, failed,
                enabled, onTask,
                info = "قبل از فریز کامل سرور زیر فشار رم، پروسس " +
                    "پرمصرف را محافظه‌کارانه می‌بندد تا SSH از دست " +
                    "نرود. sshd و systemd محافظت می‌شوند و swappiness " +
                    "متناسب با zram یا سواپ دیسکی تنظیم می‌شود.",
                good = state?.mrmEarlyoomApplied == true &&
                    state.earlyoomActive == true
            )
        }
        OptimizeSection("شبکهٔ پیشرفته") {
            OptimizeTaskRow(
                MaintenanceTask.NETWORK_DIAGNOSTICS, state, checking, failed,
                enabled, onTask,
                info = "فقط خواندنی: MTU، خطا و drop، retransmit، صف، " +
                    "جدول اتصال، پینگ، MTU مسیر و سرعت دانلود با فایل " +
                    "آزمایشی ۱۰ مگابایتی اندازه گرفته می‌شود.",
                warning = ((state?.interfaceRxDrops ?: 0) +
                    (state?.interfaceTxDrops ?: 0)) > 0,
                good = state?.defaultInterface != null &&
                    (state.interfaceRxErrors ?: 0L) == 0L &&
                    (state.interfaceTxErrors ?: 0L) == 0L
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.RPS, state, checking, failed,
                enabled, onTask,
                info = "پردازش بسته‌های ورودی بین همهٔ هسته‌ها پخش " +
                    "می‌شود تا یک هسته گلوگاه تانل‌ها نشود. ماسک قبلی " +
                    "ذخیره و بعد از ری‌استارت هم اعمال می‌شود.",
                warning = (state?.cpuCount ?: 0) == 1,
                good = state?.mrmRpsApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.MSS_CLAMP, state, checking, failed,
                enabled, onTask,
                info = "MSS اتصال TCP عبوری و خروجی با اندازهٔ مسیر " +
                    "هماهنگ می‌شود تا «وصل می‌شود ولی صفحه باز نمی‌شود» " +
                    "در تانل‌ها کمتر شود. قانون در زنجیرهٔ جدای اپ است.",
                good = state?.mrmMssApplied == true
            )
            HorizontalDivider(color = LineSoft)
            QdiscMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
            UpdateUnifiedRow(
                title = "بررسی دوباره وضعیت",
                subtitle = if (checking) {
                    "در حال بررسی وضعیت اپتیمایز…"
                } else "وضعیت همهٔ ابزارهای اپتیمایز از سرور تازه خوانده می‌شود",
                icon = Icons.Default.Refresh,
                enabled = enabled && !checking,
                dimmed = !enabled || checking,
                onClick = onRetry
            )
        }
    }
}
