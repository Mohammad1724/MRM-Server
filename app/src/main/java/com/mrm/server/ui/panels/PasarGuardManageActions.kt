package com.mrm.server.ui.panels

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
import com.mrm.server.LineSoft
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.blockedByServerLock
import com.mrm.server.health.HealthScheduler
import com.mrm.server.launchConfirmed
import com.mrm.server.launchDetached
import com.mrm.server.launchFailureDetail
import com.mrm.server.model.*
import com.mrm.server.model.PasarGuardAction
import com.mrm.server.model.PasarGuardInstall
import com.mrm.server.model.PasarGuardManage
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerProfile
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

/**
 * Installed-PasarGuard management: restart / logs / update / backup via
 * the official `pasarguard` script over SSH. Restart, update and backup
 * ask first, then run detached on the server with a polled log (they can
 * outlast one SSH exec); logs are read directly, bounded and tailed.
 */
@Composable
internal fun PasarGuardManageActions(server: ServerProfile, vault: CredentialVault) {
    val context = LocalContext.current
    // Phase 2 (CR-01): manage actions are detached on the server; their
    // progress must survive an Activity rebuild.
    val manageKey = "pg-manage:" + server.id
    var confirm by remember(server.id) { mutableStateOf<PasarGuardAction?>(null) }
    var running by rememberProcessState<PasarGuardAction?>("$manageKey:running") { null }
    var status by rememberProcessState<String?>("$manageKey:status") { null }
    var log by rememberProcessState("$manageKey:log") { "" }
    var failed by rememberProcessState("$manageKey:failed") { false }
    val ops = rememberOperationHost("pg-manage", server.id, OperationImpact.REVERSIBLE)
    BackHandler(enabled = running != null) { /* consume while busy */ }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    fun runLogs() {
        val password = sshPassword() ?: return
        running = PasarGuardAction.LOGS
        failed = false
        status = PersianFormat.loading("در حال گرفتن لاگ…")
        log = ""
        ops.launch(
            "logs", "خواندن لاگ پنل", cancellable = false,
            // Read-only: reading the log stays possible while an action runs.
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            val result = JschSshClient().exec(server, password, PasarGuardAction.LOGS.command)
            running = null
            result.fold(
                { r ->
                    log = (r.stdout + r.stderr).trim().takeLast(8_000)
                    failed = log.isBlank()
                    status = if (log.isBlank()) "لاگی برنگشت؛ شاید سرویس پنل بالا نیست."
                    else "آخرین لاگ پنل:"
                    // D3: reading the log worked; an empty log is a real answer,
                    // not a transport failure.
                    succeed()
                },
                { e ->
                    failed = true
                    status = "لاگ گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "لاگ پنل گرفته نشد")
                }
            )
        }
    }

    fun runDetached(action: PasarGuardAction) {
        val password = sshPassword() ?: return
        running = action
        failed = false
        status = "${action.label} در پس‌زمینهٔ سرور شروع شد…"
        log = ""
        val started = ops.launch(
            "action:" + action.name,
            action.label,
            cancellable = false,
            // R9 (2.2): an upgrade is not undoable; a restart or backup is.
            impact = if (action == PasarGuardAction.UPDATE) OperationImpact.IRREVERSIBLE
            else OperationImpact.REVERSIBLE
        ) {
            val launched = launchDetached(server, password, PasarGuardManage.launchSpec(action))
            if (!launchConfirmed(launched)) {
                running = null
                failed = true
                status = "شروع نشد: ${PersianFormat.isolate(launchFailureDetail(context, launched))}"
                fail("اجرای detached روی سرور تأیید نشد")
                return@launch
            }
            // Poll the on-server log until done/failed; closing the app
            // does not kill the action (it is detached with nohup).
            var polls = 0
            while (polls < 200) {
                delay(3_000)
                polls++
                val poll = JschSshClient().exec(server, password, PasarGuardManage.pollCommand(action))
                val progress = poll.getOrNull()
                    ?.let { PasarGuardManage.parseProgress(it.stdout) } ?: continue
                log = progress.logTail.takeLast(8_000)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        running = null
                        failed = false
                        // D3: the detached action reported DONE (exit 0).
                        succeed()
                        status = when (action) {
                            PasarGuardAction.BACKUP ->
                                "بکاپ گرفته شد؛ فایلش روی سرور در ${PersianFormat.isolate("/var/lib/pasarguard/backups/")} است."
                            PasarGuardAction.RESTART -> "پنل ری‌استارت شد."
                            PasarGuardAction.UPDATE -> "آپدیت پنل تمام شد."
                            PasarGuardAction.LOGS -> status
                        }
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        running = null
                        failed = true
                        status = "${action.label} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ لاگ پایین را ببین."
                        fail(error = "کد خروج ${progress.exitCode ?: -1}")
                        return@launch
                    }
                    else -> status = PersianFormat.loading("${action.label} در حال انجام است…")
                }
            }
            running = null
            failed = true
            status = "هنوز تمام نشده؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(PasarGuardManage.logPath(action))} است."
            // D3: the poll window ended without a terminal state.
            markUnknown(status)
        }
        blockedByServerLock(context, started)?.let { message ->
            running = null
            failed = true
            status = message
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            PersianFormat.mixed("PasarGuard روی این سرور نصب است؛ از اینجا مدیریتش کن."),
            color = Accent, fontSize = 12.sp
        )
        for (row in PasarGuardAction.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (action in row) {
                    SecondaryButton(
                        text = if (running == action)
                            PersianFormat.loading(action.label) else action.label,
                        onClick = {
                            if (action.needsConfirmation) confirm = action else runLogs()
                        },
                        enabled = running == null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        status?.let {
            Text(
                it,
                color = if (failed) Danger else TermText,
                fontSize = 12.sp
            )
        }
        if (log.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    log,
                    color = TermText, fontSize = 12.sp, lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }

    confirm?.let { action ->
        ConfirmationDialog(
            title = action.label,
            message = PersianFormat.mixed(action.confirmText),
            confirmText = "انجام بده",
            onConfirm = { confirm = null; runDetached(action) },
            onDismiss = { confirm = null }
        )
    }
}
