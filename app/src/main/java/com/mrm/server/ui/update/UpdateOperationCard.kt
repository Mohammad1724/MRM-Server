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
import com.mrm.server.Muted
import com.mrm.server.UpdateNotice
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceFeedback
import com.mrm.server.model.MaintenanceOperationResult
import com.mrm.server.model.MaintenanceTask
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
import com.mrm.server.ui.firewall.Fail2banBannedMenu
import com.mrm.server.ui.firewall.Fail2banIgnoreMenu
import com.mrm.server.ui.firewall.FirewallActions
import com.mrm.server.ui.firewall.SshLoginAlertMenu
import com.mrm.server.ui.firewall.TelegramAlertMenu
import com.mrm.server.ui.firewall.UfwRulesMenu
import com.mrm.server.ui.health.HealthSection
import com.mrm.server.ui.lock.LockScreen
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.optimize.OptimizationActions
import com.mrm.server.ui.optimize.OptimizationOperationCard
import com.mrm.server.ui.panels.GenericPanelWizard
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelDetail
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
import com.mrm.server.ui.panels.PanelsScreen
import com.mrm.server.ui.panels.PasarGuardManageActions
import com.mrm.server.ui.panels.PasarGuardWizard
import com.mrm.server.ui.panels.ThreeXUiWizard
import com.mrm.server.ui.security.SecuritySection
import com.mrm.server.ui.servers.AddServerScreen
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
import com.mrm.server.ui.update.OperationCardShell
import com.mrm.server.ui.update.RawLogTerminal
import com.mrm.server.ui.update.UpdateActions
import com.mrm.server.ui.update.UpdateOperationCard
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
internal fun UpdateOperationCard(
    task: MaintenanceTask,
    result: MaintenanceOperationResult?,
    running: Boolean,
    checking: Boolean,
    elapsed: Long,
    log: String,
    status: String?,
    failed: Boolean,
    startedAt: Long,
    onRetry: (() -> Unit)? = null
) {
    val phase = when {
        checking -> "در حال بررسی وضعیت تازهٔ بسته‌ها"
        running && log.isBlank() && status?.contains("قبل از شروع") == true ->
            "در حال گرفتن وضعیت تازهٔ قبل از شروع"
        else -> MaintenanceFeedback.phase(task, log).let {
            if (it.startsWith("خطا در گرفتن بسته‌ها:")) {
                "برخی مخازن پاسخ ندادند؛ جزئیات در لاگ است."
            } else {
                it
            }
        }
    }
    OperationCardShell(
        task = task, result = result, running = running, checking = checking,
        elapsed = elapsed, log = log, status = status, failed = failed,
        startedAt = startedAt, onRetry = onRetry,
        runningTitle = if (task == MaintenanceTask.PACKAGE_REFRESH) {
            "آپدیت در حال انجام"
        } else {
            "آپگرید در حال انجام"
        },
        runningSubtitle = "اگر برگردی، کار روی سرور ادامه دارد؛ از داشبورد و همین صفحه قابل پیگیری است.",
        doneSubtitle = if (task == MaintenanceTask.PACKAGE_REFRESH &&
            result?.succeeded == true
        ) {
            "فقط اطلاعات مخازن تازه شد؛ هیچ بسته‌ای نصب یا آپگرید نشد."
        } else {
            null
        },
        phaseLabel = phase,
        logCommand = when (task) {
            MaintenanceTask.PACKAGE_REFRESH -> "apt update"
            MaintenanceTask.UPDATE -> "apt upgrade"
            MaintenanceTask.UPDATE_AND_UPGRADE -> "apt update && apt upgrade"
            MaintenanceTask.FULL_UPGRADE -> "apt full-upgrade"
            else -> null
        },
        summary = { done ->
            val resultTitle = MaintenanceFeedback.updateResultTitle(task, done, log)
            val after = done.afterUpdates
            if (after != null) {
                val before = done.beforeUpdates
                // آپدیت only refreshes the list: packages that remain
                // are not installed yet and need آپگرید — say exactly
                // that instead of the old wording, which read as if
                // the update had not worked.
                val summary = when {
                    task == MaintenanceTask.PACKAGE_REFRESH && after == 0 ->
                        "فهرست تازه است و بسته‌ای برای آپگرید نیست."
                    task == MaintenanceTask.PACKAGE_REFRESH && before != null && after > before ->
                        "${PersianFormat.digits(after - before)} آپدیت تازه پیدا شد؛ در مجموع " +
                            "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند. " +
                            "آپدیت فقط فهرست را تازه کرد؛ برای نصبشان «آپگرید» را بزن."
                    task == MaintenanceTask.PACKAGE_REFRESH ->
                        "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند؛ " +
                            "آپدیت فقط فهرست را تازه کرد و چیزی نصب نشد. " +
                            "برای نصبشان «آپگرید» را بزن."
                    after == 0 && resultTitle != "سرور به‌روز است" -> "فهرست آپدیت‌ها خالی است."
                    after == 0 -> null
                    before != null && before != after ->
                        "بسته‌های نصب‌نشده: قبل ${PersianFormat.digits(before)} ← بعد ${PersianFormat.digits(after)}"
                    else -> "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند."
                }
                summary?.let {
                    Text(
                        PersianFormat.mixed(it), color = Muted,
                        fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
            } else if (done.succeeded) {
                UpdateNotice(
                    "بررسی نتیجه انجام نشد",
                    "عملیات روی سرور تمام شد، اما وضعیت تازهٔ بسته‌ها گرفته نشد."
                )
            }
            if (done.changedPackages.isNotEmpty()) Text(
                PersianFormat.mixed(
                    "از فهرست آپدیت خارج شدند: " + done.changedPackages.joinToString("، ")
                ),
                color = Accent, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (done.newlyPendingPackages.isNotEmpty()) Text(
                PersianFormat.mixed(
                    "تازه به فهرست آپدیت اضافه شدند: " + done.newlyPendingPackages.joinToString("، ")
                ),
                color = Warn, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (done.remainingPhasedPackages.isNotEmpty()) UpdateNotice(
                "بسته‌های مرحله‌ای هنوز مانده‌اند",
                "هنوز مرحله‌ای مانده‌اند و اوبونتو فعلاً نصبشان نمی‌کند: " +
                    done.remainingPhasedPackages.joinToString("، ") +
                    ". تکرار آپدیت یا آپگرید زودترشان نمی‌کند."
            )
            if (done.remainingKeptBackPackages.isNotEmpty()) UpdateNotice(
                "بسته‌های نگه‌داشته‌شده هنوز مانده‌اند",
                "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند: " +
                    done.remainingKeptBackPackages.joinToString("، ") +
                    ". آپگرید معمولی نصبشان نمی‌کند؛ گزینهٔ آپگرید کامل جدا بررسی می‌شود."
            )
        }
    )
}
