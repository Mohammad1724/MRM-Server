package com.mrm.server.ui.update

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
import com.mrm.server.Accent
import com.mrm.server.Danger
import com.mrm.server.LivingLine
import com.mrm.server.LivingRaised
import com.mrm.server.Muted
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.UpdateMetrics
import com.mrm.server.UpdateRunningBar
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.UpdateOverview
import com.mrm.server.model.UpdateOverviewKind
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
import com.mrm.server.ui.optimize.OptimizationOperationCard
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
import com.mrm.server.ui.update.UpdateOverviewCard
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
internal fun UpdateOverviewCard(
    overview: UpdateOverview,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {}
) {
    val installable = overview.installable
    val overviewState = when (overview.kind) {
        UpdateOverviewKind.CHECKING -> Triple(
            "در حال بررسی وضعیت…",
            overview.count?.let { "آخرین شمار: ${PersianFormat.digits(it)} آپدیت" }
                ?: "فهرست و وضعیت نصب بسته‌ها از سرور گرفته می‌شود.",
            Muted
        )
        UpdateOverviewKind.FAILED -> Triple(
            "بررسی انجام نشد", "وضعیت تازهٔ بسته‌ها معلوم نیست؛ دوباره بررسی کن.", Danger
        )
        UpdateOverviewKind.UNKNOWN -> Triple(
            "وضعیت هنوز بررسی نشده", "برای دیدن تعداد و وضعیت بسته‌ها، «آپدیت» را بزن.", Muted
        )
        UpdateOverviewKind.STALE -> Triple(
            "آخرین وضعیت ذخیره‌شده",
            overview.count?.let {
                if (it == 0) "در آخرین بررسی آپدیتی نبود؛ وضعیت تازه قطعی نیست."
                else "${PersianFormat.digits(it)} آپدیت در آخرین بررسی؛ قطعی نیست."
            } ?: "وضعیت تازهٔ بسته‌ها معلوم نیست.",
            if (overview.count == 0) Muted else Warn
        )
        UpdateOverviewKind.UP_TO_DATE -> Triple(
            "سرور به‌روز است", "کاری لازم نیست.", Accent
        )
        UpdateOverviewKind.AVAILABLE -> when {
            installable == 0 && (overview.deferred ?: 0) > 0 -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                "فعلاً هیچ‌کدام با آپگرید معمولی نصب نمی‌شود.", Warn
            )
            installable == 0 -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                "هیچ بسته‌ای الان قابل نصب نیست؛ دلیلش مشخص نشد.", Warn
            )
            installable != null && installable < (overview.count ?: 0) -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                if (overview.deferred != null) "${PersianFormat.digits(installable)} بسته آماده است · ${PersianFormat.digits((overview.count ?: 0) - installable)} فعلاً نگه داشته شده"
                else "${PersianFormat.digits(installable)} بسته آماده است؛ وضعیت بقیه مشخص نشد.", Warn
            )
            else -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                if (installable != null) "${PersianFormat.digits(installable)} بسته آماده است" else "وضعیت نصب هر بسته هنوز مشخص نشد.", Warn
            )
        }
    }
    // 1.4.45: a running/finished operation is part of this card,
    // not floating text above it, so it can never contradict the
    // package status underneath (the screenshot defect).
    val operationLabel = when (operationTask) {
        MaintenanceTask.PACKAGE_REFRESH -> "آپدیت فهرست بسته‌ها"
        MaintenanceTask.UPDATE -> "آپگرید بسته‌ها"
        MaintenanceTask.UPDATE_AND_UPGRADE -> "آپدیت و آپگرید با هم"
        MaintenanceTask.FULL_UPGRADE -> "آپگرید کامل سرور"
        MaintenanceTask.APT_MIRROR -> "تعویض میرور apt"
        MaintenanceTask.APT_MIRROR_RESTORE -> "برگشت به میرور قبلی"
        MaintenanceTask.AYENEH -> "آینه"
        else -> operationTask?.label
    }
    val (title, detail, color) = if (operationTask == null || operationLabel == null) {
        overviewState
    } else when {
        operationRunning -> Triple(
            "در حال انجام: $operationLabel",
            when (operationTask) {
                MaintenanceTask.PACKAGE_REFRESH ->
                    "مرحلهٔ ۱ از ۱ — فقط فهرست تازه گرفته می‌شود"
                MaintenanceTask.UPDATE ->
                    "نسخه‌های تازهٔ بسته‌های آماده نصب می‌شود"
                MaintenanceTask.UPDATE_AND_UPGRADE ->
                    "اول فهرست تازه، بعد نصب نسخه‌های آماده"
                MaintenanceTask.FULL_UPGRADE ->
                    "نسخه‌های تازه و وابستگی‌های تازه نصب می‌شود"
                MaintenanceTask.APT_MIRROR ->
                    "تست سرعت و انتخاب سریع‌ترین میرور apt"
                MaintenanceTask.APT_MIRROR_RESTORE ->
                    "منابع apt از بکاپ قبلی برمی‌گردند"
                MaintenanceTask.AYENEH ->
                    "تست سرعت میرورهای ابزارهای توسعه"
                else -> "روند زنده و لاگ عملیات در دسترس است"
            },
            Accent
        )
        operationSucceeded == true -> Triple(
            "تمام شد: $operationLabel", overviewState.second, Accent
        )
        operationSucceeded == false -> Triple(
            "ناموفق: $operationLabel",
            "برای دیدن دلیل و لاگ، نتیجه را باز کن.", Danger
        )
        else -> Triple(
            "نتیجه نامعلوم: $operationLabel",
            "برای دیدن روند و لاگ، نتیجه را باز کن.", Warn
        )
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(LivingRaised)
            .border(1.dp, LivingLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (operationTask == null &&
                overview.kind == UpdateOverviewKind.CHECKING
            ) {
                CircularProgressIndicator(
                    Modifier.size(19.dp), color = Accent, strokeWidth = 2.dp
                )
            } else {
                Icon(
                    when {
                        operationRunning -> Icons.Default.Schedule
                        operationTask != null && operationSucceeded == true ->
                            Icons.Default.CheckCircle
                        operationTask != null && operationSucceeded == false ->
                            Icons.Default.Warning
                        operationTask != null -> Icons.Default.Info
                        color == Accent -> Icons.Default.CheckCircle
                        overview.kind == UpdateOverviewKind.FAILED ->
                            Icons.Default.Warning
                        overview.kind == UpdateOverviewKind.UNKNOWN ->
                            Icons.Default.Info
                        else -> Icons.Default.SystemUpdate
                    },
                    null, tint = color, modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    PersianFormat.mixed(title), color = TextPrimary,
                    fontSize = 15.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    PersianFormat.mixed(detail),
                    color = if (color == Danger) Danger else Muted,
                    fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            val chipCount = if (operationTask == null) overview.count else null
            if (chipCount != null && chipCount > 0) {
                Box(
                    Modifier.clip(RoundedCornerShape(99.dp)).background(Warn)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        PersianFormat.digits(chipCount),
                        color = MrmAppColors.WarningInk, fontSize = 12.sp,
                        lineHeight = 16.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (operationRunning) UpdateRunningBar()
        if (!operationRunning &&
            overview.kind != UpdateOverviewKind.UP_TO_DATE
        ) {
            UpdateMetrics(overview)
            if (overview.rebootRequired == false) Text(
                "ری‌استارت لازم نیست", color = Muted, fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        val checkedLabel = PersianFormat.checkedAtEpoch(overview.checkedAt)
        if (checkedLabel != null || operationTask != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (checkedLabel != null) {
                    Text(
                        checkedLabel, color = Muted, fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (operationTask != null) {
                    TextButton(
                        onClick = onViewOperation,
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            if (operationRunning) "دیدن روند" else "دیدن نتیجه",
                            color = Accent, fontSize = 13.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
