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
import com.mrm.server.AccentButton
import com.mrm.server.AccentInk
import com.mrm.server.Button
import com.mrm.server.Faint
import com.mrm.server.LivingRaised
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.Raised
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.UpdateMetrics
import com.mrm.server.UpdateNotice
import com.mrm.server.UpdateUnavailableCard
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.UpdateOverview
import com.mrm.server.model.UpdateTaskHint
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
import com.mrm.server.ui.update.UpdateConfirmation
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
internal fun UpdateConfirmation(
    task: MaintenanceTask,
    state: MaintenanceState?,
    probing: Boolean,
    failed: Boolean,
    status: String?,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onRefresh: (() -> Unit)?
) {
    val blocker = state?.let { task.blocker(it) }
    val hint = task.updateHint(state)
    if (!probing && !failed && hint != UpdateTaskHint.NONE) {
        when (hint) {
            UpdateTaskHint.NO_PACKAGES -> UpdateUnavailableCard(
                "بسته‌ای برای آپگرید نیست",
                "فهرست فعلی خالی است. برای بررسی نسخه‌های تازه، «آپدیت» را بزن؛ چیزی نصب نمی‌شود.",
                Accent, onCancel, onRefresh
            )
            UpdateTaskHint.DEFERRED_ONLY -> UpdateUnavailableCard(
                "بسته‌ای برای آپگرید معمولی آماده نیست",
                blocker ?: "بسته‌های باقی‌مانده فعلاً با آپگرید معمولی نصب نمی‌شوند.",
                Warn, onCancel
            )
            UpdateTaskHint.FULL_NOT_NEEDED -> UpdateUnavailableCard(
                "آپگرید کامل لازم نیست",
                "بسته‌ای که به وابستگی تازه نیاز داشته باشد پیدا نشد. این گزینه فقط برای همان حالت است.",
                Muted, onCancel
            )
            UpdateTaskHint.FULL_PHASED -> UpdateUnavailableCard(
                "بسته‌های مرحله‌ای فعلاً نصب نمی‌شوند",
                blocker ?: "آپگرید کامل هم مرحله‌بندی اوبونتو را دور نمی‌زند؛ باید منتظر نوبت سرور بمانی.",
                Warn, onCancel
            )
            UpdateTaskHint.NONE -> Unit
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(1.dp, MrmAppColors.WarningLine, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, "هشدار",
                tint = Warn, modifier = Modifier.size(24.dp))
            Text("قبل از شروع بدان",
                color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        Text(
            when (task) {
                MaintenanceTask.UPDATE_AND_UPGRADE -> "اول آپدیت: فهرست بسته‌ها تازه می‌شود و چیزی نصب نمی‌شود. بعد آپگرید: نسخه‌های تازهٔ بسته‌های آماده نصب می‌شوند."
                MaintenanceTask.FULL_UPGRADE -> "فرقش با آپگرید معمولی: آپگرید معمولی فقط نسخهٔ تازهٔ بسته‌های آماده را نصب می‌کند؛ آپگرید کامل بسته‌های نگه‌داشته‌شده را هم با نصب وابستگی‌های تازه جلو می‌برد. اگر حذف بسته‌ای لازم باشد، از اپ اجرا نمی‌شود."
                else -> "این آپگرید است، نه آپدیت؛ آپگرید معمولی: نسخه‌های تازهٔ بسته‌های آماده نصب می‌شوند، فهرست مخزن تازه نمی‌شود و وابستگی تازه‌ای نصب نمی‌شود؛ آن کار آپگرید کامل است."
            }, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp
        )
        if (!probing && !failed) state?.let {
            UpdateMetrics(UpdateOverview.from(it, null, probing, failed, false))
            if (it.rebootRequired == true) UpdateNotice("ری‌استارت لازم است", "برای فعال شدن بعضی آپدیت‌ها، سرور باید ری‌استارت شود.")
            else if (it.rebootRequired == false) Text(
                "ری‌استارت لازم نیست", color = Muted, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (task == MaintenanceTask.FULL_UPGRADE) task.confirmationDetails(it)?.let { detail ->
                Text(PersianFormat.mixed(detail), color = Warn, fontSize = 12.sp, lineHeight = 19.sp)
            }
        }
        if (probing) Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(Modifier.size(17.dp), color = Accent, strokeWidth = 2.dp)
            Text("در حال بررسی تازهٔ وضعیت سرور؛ نتیجه مشخص می‌کند آیا آپگرید لازم است.",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.weight(1f))
        } else if (failed || state == null) {
            UpdateNotice("وضعیت تازه معلوم نیست", status ?: "برای تأیید، اول وضعیت سرور باید بررسی شود.")
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    "بررسی دوباره", color = Accent, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (!probing && !failed && blocker != null) UpdateNotice("الان قابل اجرا نیست", blocker)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Warning, null, tint = Warn, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("خطر و برگشت", color = Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(task.risk, color = TextPrimary, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Text(task.reversible, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Button(
            onClick = onConfirm, enabled = state != null && blocker == null && !probing && !failed,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (task == MaintenanceTask.FULL_UPGRADE) Warn else AccentButton,
                contentColor = AccentInk, disabledContainerColor = Raised, disabledContentColor = Faint)
        ) {
            Text(
                when {
                    probing -> "در حال بررسی وضعیت…"
                    task == MaintenanceTask.FULL_UPGRADE -> "تأیید و شروع آپگرید کامل"
                    else -> "تأیید و شروع آپگرید"
                },
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("لغو", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
