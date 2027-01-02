package com.mrm.server.ui.maintenance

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
import com.mrm.server.launchDetached
import com.mrm.server.Accent
import com.mrm.server.AccentInk
import com.mrm.server.AppCardShape
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.LineSoft
import com.mrm.server.MirrorConfirmation
import com.mrm.server.MirrorOperationCard
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OptimizationConfirmation
import com.mrm.server.ui.optimize.OptimizationOperationCard
import com.mrm.server.OptimizationStatusCard
import com.mrm.server.OutlinedButton
import com.mrm.server.PanelBadge
import com.mrm.server.Raised
import com.mrm.server.SuccessGreen
import com.mrm.server.Surface
import com.mrm.server.SurfaceCard
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.ui.update.UpdateConfirmation
import com.mrm.server.ui.update.UpdateOperationCard
import com.mrm.server.ui.update.UpdateOverviewCard
import com.mrm.server.UpdateUnifiedRow
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.launchConfirmed
import com.mrm.server.launchFailureDetail
import com.mrm.server.model.*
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
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
import com.mrm.server.ui.settings.SettingsScreen
import com.mrm.server.ui.terminal.TerminalScreen
import com.mrm.server.ui.tunnels.TunnelCard
import com.mrm.server.ui.tunnels.TunnelFilter
import com.mrm.server.ui.tunnels.TunnelFilterRow
import com.mrm.server.ui.tunnels.TunnelMetaLine
import com.mrm.server.ui.tunnels.TunnelServerCard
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

/**
 * Update / optimize stage: read-only precheck first, then per-task
 * confirmation naming the risk, detached background run with live log,
 * and a fresh precheck when it finishes. Nothing runs without the
 * explicit «انجام بده» tap.
 */
@Composable
internal fun MaintenanceSection(
    server: ServerProfile,
    vault: CredentialVault,
    initialState: MaintenanceState? = null,
    autoLoad: Boolean = false,
    sharedUpdates: Int? = null,
    focusTask: MaintenanceTask? = null,
    focusRequest: Int = 0,
    focusStartPending: Boolean = false,
    focusVisible: Boolean = true,
    onFocusConsumed: (Int) -> Unit = {},
    onCancelFocus: () -> Unit = {},
    onRefreshTask: (() -> Unit)? = null,
    allowBackWhileBusy: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {},
    onOperationChange: (MaintenanceTask?, Boolean, Boolean?) -> Unit = { _, _, _ -> },
    onUpdatesChange: (Int, Long) -> Unit = { _, _ -> },
    onStateChange: (MaintenanceState?) -> Unit = {}
) {
    val context = LocalContext.current
    // Phase 2 (CR-01): every piece of operation state below is owned by the
    // process, not by this composition. A rotation, a window resize or a
    // split-screen rebuild therefore re-reads the live operation instead of
    // losing its progress, log and result while the server keeps working.
    val maintKey = "maint:" + server.id
    var state by rememberProcessState<MaintenanceState?>("$maintKey:state") { initialState }
    LaunchedEffect(initialState) {
        if (initialState != null && state == null) state = initialState
    }
    var probing by rememberProcessState("$maintKey:probing") {
        autoLoad && (focusTask?.needsUpdateConfirmation == true || focusTask?.needsOptimizeConfirmation == true || focusTask?.needsFirewallConfirmation == true || focusTask?.needsMirrorConfirmation == true)
    }
    var confirm by rememberProcessState<MaintenanceTask?>("$maintKey:confirm") { null }
    var running by rememberProcessState<MaintenanceTask?>("$maintKey:running") { null }
    var status by rememberProcessState<String?>("$maintKey:status") { null }
    var log by rememberProcessState("$maintKey:log") { "" }
    var failed by rememberProcessState("$maintKey:failed") { false }
    var operationTask by rememberProcessState<MaintenanceTask?>("$maintKey:operationTask") { null }
    var operationBefore by rememberProcessState<MaintenanceState?>("$maintKey:operationBefore") { null }
    var operationResult by rememberProcessState<MaintenanceOperationResult?>("$maintKey:operationResult") { null }
    var operationStartedAt by rememberProcessState("$maintKey:operationStartedAt") { 0L }
    var operationElapsed by rememberProcessState("$maintKey:operationElapsed") { 0L }
    var checkingResult by rememberProcessState("$maintKey:checkingResult") { false }
    // Two families on purpose: a read-only probe must never block a real
    // operation, and a second run must never start while one is in flight.
    val ops = rememberOperationHost("maint-run", server.id, OperationImpact.IRREVERSIBLE)
    val probes = rememberOperationHost("maint-probe", server.id, OperationImpact.READ_ONLY)
    LaunchedEffect(running, checkingResult, operationStartedAt) {
        while ((running != null || checkingResult) && operationStartedAt > 0L) {
            operationElapsed =
                ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
            delay(1_000)
        }
    }
    BackHandler(enabled = !allowBackWhileBusy && (running != null || probing) && confirm == null && operationTask == null) { /* consume while busy at the list */ }
    // System back inside the focused task page steps back without
    // ever finishing the activity: confirm -> operation view ->
    // host list. Enabled for the whole task page (the sheet host
    // sets focusTask; the other host enables it only while a
    // confirm/operation is showing), in every phase — probing,
    // confirming, running, finished — so no press can fall
    // through to the default finish. Guarded by focusVisible so
    // the keep-composed-hidden instance never swallows list-level
    // back. While running, backing out keeps the operation going
    // on the server; its card returns here when the result lands.
    BackHandler(enabled = focusVisible && (focusTask != null || confirm != null || operationTask != null)) {
        when {
            confirm != null -> {
                confirm = null
                onCancelFocus()
            }
            operationTask != null -> {
                if (!allowBackWhileBusy) {
                    operationTask = null
                    operationResult = null
                }
                onCancelFocus()
            }
            else -> onCancelFocus()
        }
    }
    LaunchedEffect(probing, running) { onBusyChange(probing || running != null) }
    LaunchedEffect(operationTask, running, checkingResult, operationResult) {
        onOperationChange(
            operationTask,
            running != null || checkingResult,
            when {
                operationResult?.unknown == true -> null
                operationTask?.isOptimizeTask == true || operationTask?.isFirewallTask == true -> when (operationResult?.optimizationOutcome) {
                    OptimizationOutcome.VERIFIED -> true
                    OptimizationOutcome.FAILED, OptimizationOutcome.UNCHANGED -> false
                    OptimizationOutcome.PENDING, OptimizationOutcome.UNVERIFIED -> null
                    null -> null
                }
                else -> operationResult?.succeeded
            }
        )
    }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    suspend fun probeNow(
        password: String,
        afterTask: Boolean = false
    ): MaintenanceState? {
        probing = true
        if (!afterTask) {
            failed = false
            status = PersianFormat.loading("در حال بررسی تازهٔ وضعیت سیستم…")
        }
        val probeStartedAt = System.currentTimeMillis() / 1000
        val result = JschSshClient().exec(server, password, MaintenanceProbe.command)
        probing = false
        return result.fold(
            { r ->
                val parsed = MaintenanceProbe.parse(r.stdout)
                state = parsed
                onStateChange(parsed)
                parsed.updatesAvailable?.let { onUpdatesChange(it, probeStartedAt) }
                if (!afterTask) status = null
                parsed
            },
            { e ->
                failed = true
                // Never keep presenting a cached count as current
                // after a failed fresh check.
                state = null
                onStateChange(null)
                status = if (focusTask?.isOptimizeTask == true || focusTask?.isFirewallTask == true) {
                    "بررسی تازهٔ وضعیت انجام نشد؛ نتیجه قطعی نیست: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                } else {
                    "بررسی تازه انجام نشد؛ شمار قبلی قطعی نیست: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                }
                null
            }
        )
    }

    fun probe(afterTask: Boolean = false) {
        val password = sshPassword()
        if (password == null) {
            probing = false
            return
        }
        if (!afterTask) {
            probing = true
            failed = false
            operationTask = null
            operationResult = null
            operationBefore = null
        }
        probes.launch("probe", "بررسی وضعیت سرور", foreground = false) {
            val fresh = probeNow(password, afterTask)
            // D3: a probe that returned a parsed state really succeeded.
            if (fresh != null) succeed() else fail("وضعیت سرور خوانده نشد")
            // R9 (2.2): a trustworthy fresh state releases the UNKNOWN lock of
            // the whole server, not just this family.
            if (fresh != null) ops.clearUnknownForServer()
        }
    }

    // Entry refreshes cached evidence. An explicit package-list refresh
    // already performs a fresh precheck in run(), so do not probe twice.
    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): after a rebuild the operation is still owned by the
        // process, so an automatic probe must not wipe its card or its status.
        if (autoLoad && running == null &&
            !(focusTask == MaintenanceTask.PACKAGE_REFRESH && focusStartPending)
        ) probe()
    }

    fun run(task: MaintenanceTask) {
        val current = state ?: if (task == MaintenanceTask.PACKAGE_REFRESH) MaintenanceState() else return
        val password = sshPassword() ?: return
        // A second tap (or a tap that races the Activity rebuild) must never
        // re-run an irreversible task.
        if (running != null) return
        running = task
        operationTask = task
        operationBefore = current
        operationResult = null
        operationStartedAt = System.currentTimeMillis()
        operationElapsed = 0
        failed = false
        log = ""
        status = PersianFormat.loading("در حال گرفتن وضعیت تازهٔ قبل از شروع…")
        // The task is detached with nohup on the server, so it cannot be
        // cancelled from here: offering a cancel button would only abandon
        // the poller and lie about the state. The user gets an honest
        // "unknown + recheck" instead, and the notification says so.
        val started = ops.launch("run:" + task.name, "اجرای ${task.label}", cancellable = false) {
            val freshBefore = probeNow(password, afterTask = true)
            if (freshBefore == null) {
                running = null
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, current, null, operationElapsed
                )
                status = "عملیات شروع نشد، چون وضعیت تازهٔ سرور گرفته نشد."
                fail("وضعیت تازهٔ سرور گرفته نشد")
                return@launch
            }
            operationBefore = freshBefore
            val freshBlocker = task.blocker(freshBefore)
            if (freshBlocker != null) {
                running = null
                if (task.optimizationHint(freshBefore) != OptimizationHint.NONE) {
                    operationTask = null
                    operationBefore = null
                    operationResult = null
                    failed = false
                    status = null
                    confirm = task
                    return@launch
                }
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, freshBefore, freshBefore, operationElapsed
                )
                status = "عملیات شروع نشد: $freshBlocker"
                fail("پیش‌نیاز عملیات برقرار نبود")
                return@launch
            }
            status = PersianFormat.loading("${task.actionLabel(freshBefore)} شروع شد؛ روی سرور در حال انجام است…")
            val launched = launchDetached(
                server, password, MaintenanceRun.launchSpec(task, freshBefore, freshBefore.sshConnectionPort ?: server.port)
            )
            if (!launchConfirmed(launched)) {
                running = null
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, freshBefore, null, operationElapsed
                )
                status = "شروع نشد: ${PersianFormat.isolate(launchFailureDetail(context, launched))}"
                fail("اجرای detached روی سرور تأیید نشد")
                return@launch
            }
            var polls = 0
            var pollFailures = 0
            var linkLost = false
            while (polls < 300) {
                delay(2_000)
                polls++
                val poll = JschSshClient().exec(server, password, MaintenanceRun.pollCommand(task))
                val progress = poll.getOrNull()
                    ?.let { MaintenanceRun.parseProgress(it.stdout) }
                if (progress == null) {
                    // Phase 2: a dropped SSH link is reported as such instead
                    // of being retried silently for ten minutes. After five
                    // consecutive failures the real state is unknown, and the
                    // user is told exactly that.
                    pollFailures++
                    if (pollFailures >= 5) {
                        linkLost = true
                        break
                    }
                    status = PersianFormat.loading(
                        "ارتباط با سرور قطع شد؛ تلاش دوباره (" +
                            PersianFormat.digits(pollFailures) + "/۵)…"
                    )
                    continue
                }
                pollFailures = 0
                log = progress.logTail.takeLast(16_000)
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        running = null
                        checkingResult = true
                        failed = false
                        status = if (task == MaintenanceTask.REBOOT) {
                            "سرور در حال ری‌استارت است؛ چند دقیقه صبر کن و بعد آمار را تازه کن."
                        } else {
                            "${task.actionLabel(current)} انجام شد؛ در حال بررسی نتیجه روی سرور…"
                        }
                        val after = if (task == MaintenanceTask.REBOOT) null
                            else probeNow(password, afterTask = true)
                        checkingResult = false
                        operationElapsed =
                            ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                        operationResult = MaintenanceFeedback.result(
                            task, true, freshBefore, after, operationElapsed
                        )
                        if (task != MaintenanceTask.REBOOT && after != null && !task.isOptimizeTask && !task.isFirewallTask) {
                            status = "${task.actionLabel(current)} با موفقیت انجام شد."
                        }
                        // D3: the detached script reported DONE (exit 0), so the
                        // operation itself succeeded even when the following
                        // verification could not re-read the server.
                        succeed()
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        running = null
                        checkingResult = true
                        failed = true
                        status = "${task.actionLabel(current)} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ در حال بررسی وضعیت تازه…"
                        val after = probeNow(password, afterTask = true)
                        checkingResult = false
                        operationElapsed =
                            ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                        operationResult = MaintenanceFeedback.result(
                            task, false, freshBefore, after, operationElapsed,
                            progress.exitCode
                        )
                        failed = true
                        status = "${task.actionLabel(freshBefore)} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ لاگ را ببین."
                        fail(error = "کد خروج ${progress.exitCode ?: -1}")
                        return@launch
                    }
                    else -> status = PersianFormat.loading(
                        MaintenanceFeedback.phase(task, log)
                    )
                }
            }
            running = null
            failed = true
            operationElapsed =
                ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
            operationResult = MaintenanceFeedback.result(
                task, false, freshBefore, null, operationElapsed, unknown = true
            )
            status = if (linkLost) {
                "ارتباط با سرور قطع شد و وضعیت واقعی عملیات نامعلوم است؛ کار ممکن است روی سرور ادامه داشته باشد. با «بررسی دوباره» نتیجه را بگیر. لاگ: " +
                    PersianFormat.isolate(MaintenanceRun.logPath(task))
            } else {
                "نتیجه هنوز معلوم نیست؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(MaintenanceRun.logPath(task))} است."
            }
            // D3 + R9: the remote task may still be running; record UNKNOWN so
            // the family stays locked until a fresh check resolves it.
            markUnknown(status)
        }
        if (started is OperationStart.FamilyBusy) {
            running = null
            failed = true
            // R9: distinguish "another operation is running" from "the previous
            // one is unresolved" so the user gets the recovery instruction.
            status = if (started.snapshot.phase == OperationPhase.UNKNOWN) {
                "وضعیت عملیات قبلی روی این سرور نامعلوم است؛ اول «بررسی دوباره» را بزن تا وضعیت تعیین تکلیف شود."
            } else {
                "یک عملیات دیگر روی این سرور در حال اجراست؛ تا پایان آن صبر کن."
            }
        }
    }

    fun recheckOptimization(task: MaintenanceTask) {
        val previous = operationResult ?: return
        val password = sshPassword() ?: return
        checkingResult = true
        probes.launch("recheck", "بررسی دوبارهٔ نتیجه", foreground = false) {
            val after = probeNow(password, afterTask = true)
            checkingResult = false
            if (after != null) {
                // D3: a re-check that read the server is a successful operation,
                // and R9: it resolves the UNKNOWN lock of the server.
                succeed()
                ops.clearUnknownForServer()
            } else {
                fail("وضعیت تازه خوانده نشد")
            }
            if (after != null) {
                val evidence = MaintenanceFeedback.optimizationOutcome(task, true, operationBefore, after)
                val observed = evidence == OptimizationOutcome.VERIFIED || evidence == OptimizationOutcome.PENDING
                val succeeded = previous.succeeded || (previous.unknown && observed)
                operationResult = MaintenanceFeedback.result(
                    task, succeeded, operationBefore, after, operationElapsed, previous.exitCode,
                    unknown = previous.unknown && !observed
                )
                failed = !succeeded && !previous.unknown
            }
        }
    }

    // Navigation and execution are separate. Only an explicit pending
    // action starts work; viewing a running/finished result is read-only.
    var focusStarted by remember(server.id, focusTask, focusRequest) {
        mutableStateOf(false)
    }
    LaunchedEffect(focusTask, focusRequest, focusStartPending, focusVisible, state, probing, running) {
        val task = focusTask ?: return@LaunchedEffect
        if (!focusVisible) {
            if (confirm?.isUpdateTask == true || confirm?.isOptimizeTask == true || confirm?.isFirewallTask == true || confirm?.isMirrorTask == true) confirm = null
            return@LaunchedEffect
        }
        if (confirm != null && confirm != task) confirm = null
        if (!focusStartPending || focusStarted || running != null) return@LaunchedEffect
        if (task.needsUpdateConfirmation || task.needsOptimizeConfirmation || task.needsFirewallConfirmation || task.needsMirrorConfirmation) {
            if (operationResult != null) {
                operationTask = null
                operationResult = null
                operationBefore = null
                log = ""
                status = null
                failed = false
            }
            focusStarted = true
            onFocusConsumed(focusRequest)
            confirm = task
            if (!probing) probe()
        } else if (!probing && (state != null || task == MaintenanceTask.PACKAGE_REFRESH)) {
            if (operationResult != null) {
                operationTask = null
                operationResult = null
                operationBefore = null
                log = ""
                status = null
                failed = false
            }
            focusStarted = true
            onFocusConsumed(focusRequest)
            run(task)
        }
    }

    SurfaceCard(
        Modifier.fillMaxWidth(),
        contentPadding = if (focusTask == null || focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask) 0 else 10,
        plain = focusTask == null || focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(
                if (focusTask == null) 16.dp else if (focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask) 12.dp else 6.dp
            )
        ) {
            if (focusTask?.isUpdateTask == true) {
                val confirmation = confirm
                if (confirmation != null && confirmation.isUpdateTask && operationTask == null) {
                    UpdateConfirmation(
                        task = confirmation,
                        state = state, probing = probing, failed = failed, status = status,
                        onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null && confirmation.blocker(current) == null &&
                                confirmation.updateHint(current) == UpdateTaskHint.NONE && !probing && !failed && running == null) {
                                confirm = null
                                run(confirmation)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() },
                        onRefresh = onRefreshTask
                    )
                } else if (operationTask == null && (probing || failed)) {
                    UpdateOverviewCard(UpdateOverview.from(state, null, probing, failed, false))
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent)
                    }
                }
            } else if (focusTask != null && (focusTask.isOptimizeTask || focusTask.isFirewallTask)) {
                if (confirm == focusTask && operationTask == null) {
                    OptimizationConfirmation(
                        task = focusTask, state = state, probing = probing, failed = failed,
                        status = status, onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null && focusTask.blocker(current) == null &&
                                focusTask.optimizationHint(current) == OptimizationHint.NONE && !probing && !failed && running == null) {
                                confirm = null
                                run(focusTask)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() }
                    )
                } else if (operationTask == null && (probing || failed)) {
                    OptimizationStatusCard(focusTask, state, probing, failed)
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent)
                    }
                }
            } else if (focusTask != null && focusTask.isMirrorTask) {
                if (confirm == focusTask && operationTask == null) {
                    MirrorConfirmation(
                        task = focusTask, state = state, probing = probing,
                        failed = failed, status = status,
                        onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null &&
                                focusTask.blocker(current) == null &&
                                !probing && !failed && running == null
                            ) {
                                confirm = null
                                run(focusTask)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() }
                    )
                } else if (operationTask == null && (probing || failed)) {
                    if (probing) Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            Modifier.size(17.dp), color = Accent, strokeWidth = 2.dp
                        )
                        Text(
                            "در حال بررسی تازهٔ وضعیت سرور…",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent, fontSize = 12.sp)
                    }
                }
            } else if (focusTask != null) {
                TextButton(
                    onClick = { probe() },
                    enabled = !probing && running == null,
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (probing) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Muted, strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("بررسی دوباره", color = Muted, fontSize = 12.sp)
                }
            } else {
                // 1.4.50: recheck is the last flat row of the
                // maintenance categories below, same place as the
                // optimize page, not a lone button at the top.
            }
            operationTask?.let { task ->
                val result = operationResult
                val isRunning = running == task || checkingResult
                val cardFailed = result != null && !result.succeeded
                if (focusTask?.isUpdateTask == true) {
                    UpdateOperationCard(
                        task = task, result = result, running = running == task,
                        checking = checkingResult, elapsed = operationElapsed, log = log,
                        status = status, failed = failed, startedAt = operationStartedAt,
                        onRetry = {
                            if (task == MaintenanceTask.PACKAGE_REFRESH) {
                                operationTask = null; operationResult = null
                                failed = false; status = null
                                run(task)
                            } else {
                                operationTask = null; operationResult = null
                                failed = false; status = null
                                confirm = task
                                probe()
                            }
                        }
                    )
                } else if (task.isMirrorTask) {
                    MirrorOperationCard(
                        task = task, result = result,
                        running = running == task, checking = checkingResult,
                        elapsed = operationElapsed, log = log, status = status,
                        failed = failed, startedAt = operationStartedAt,
                        onRetry = {
                            operationTask = null; operationResult = null
                            failed = false; status = null
                            confirm = task
                            probe()
                        }
                    )
                } else if (task.isOptimizeTask || task.isFirewallTask) {
                    OptimizationOperationCard(
                        task = task, result = result, before = operationBefore, state = state,
                        running = running == task, checking = checkingResult, elapsed = operationElapsed,
                        log = log, status = status, failed = failed, startedAt = operationStartedAt,
                        onRecheck = { recheckOptimization(task) }
                    )
                } else Column(
                    Modifier.fillMaxWidth().clip(AppCardShape)
                        .background(if (cardFailed) MrmAppColors.ErrorContainerDeep else MrmAppColors.WarningContainerDeep)
                        .border(
                            1.dp,
                            if (cardFailed) Danger else Accent,
                            AppCardShape
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when {
                                checkingResult -> "تمام شد؛ در حال بررسی نتیجه: ${task.label}"
                                isRunning -> "در حال انجام: ${task.label}"
                                result?.succeeded == true -> "انجام شد: ${task.label}"
                                else -> "ناموفق: ${task.label}"
                            },
                            color = TextPrimary, fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        PanelBadge(
                            PersianFormat.mixed(
                                "${if (isRunning) "زمان سپری‌شده" else "مدت اجرا"}: ${PersianFormat.digits(MaintenanceFeedback.elapsedLabel(operationElapsed))}"
                            ),
                            if (isRunning) Warn else if (cardFailed) Danger else Accent
                        )
                    }
                    if (isRunning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp
                            )
                            Text(
                                if (focusTask != null) {
                                    "می‌توانی برگردی؛ کار روی سرور ادامه دارد و نتیجه در همین صفحه، بالای فهرست دکمه‌ها دیده می‌شود."
                                } else {
                                    "عملیات روی سرور ادامه دارد؛ این صفحه را نبند."
                                },
                                color = Warn, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            PersianFormat.mixed(MaintenanceFeedback.phase(task, log)),
                            color = TextPrimary, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        // Progress from the real log's stage markers;
                        // tasks without markers show a moving segment.
                        // Custom RTL bar (gate bans LinearProgressIndicator).
                        val progress = when {
                            checkingResult -> 0.97f
                            else -> MaintenanceFeedback.progress(task, log)
                        }
                        Text(
                            if (progress != null)
                                "پیشرفت تقریبی: ${PersianFormat.percent((progress * 100).toInt())}"
                            else "درصد دقیق معلوم نیست؛ مرحلهٔ فعلی بالا نوشته شده است.",
                            color = Muted, fontSize = 12.sp
                        )
                        Box(
                            Modifier.fillMaxWidth().height(8.dp)
                                .clip(RoundedCornerShape(99.dp)).background(Raised)
                        ) {
                            if (progress != null) {
                                Box(
                                    Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .align(Alignment.CenterStart)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            } else if (mrmMotionEnabled()) {
                                val transition = rememberInfiniteTransition(
                                    label = "taskProgress"
                                )
                                val slide by transition.animateFloat(
                                    initialValue = 0f, targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        tween(1_100, easing = LinearEasing),
                                        RepeatMode.Restart
                                    ),
                                    label = "taskProgressSlide"
                                )
                                Box(
                                    Modifier.fillMaxWidth(0.3f).fillMaxHeight()
                                        .align(
                                            androidx.compose.ui.BiasAlignment(
                                                horizontalBias = 1f - 2f * slide,
                                                verticalBias = 0f
                                            )
                                        )
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            } else {
                                // Reduced motion: a still segment, never a loop.
                                Box(
                                    Modifier.fillMaxWidth(0.3f).fillMaxHeight()
                                        .align(Alignment.Center)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            }
                        }
                    }
                    if (result != null) {
                        Text(
                            PersianFormat.mixed(
                                "زمان کل: ${PersianFormat.digits(MaintenanceFeedback.elapsedLabel(operationElapsed))}"
                            ),
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    if (task in listOf(
                            MaintenanceTask.PACKAGE_REFRESH,
                            MaintenanceTask.UPDATE,
                            MaintenanceTask.UPDATE_AND_UPGRADE,
                            MaintenanceTask.FULL_UPGRADE
                        )
                    ) operationBefore?.updatesAvailable?.let { before ->
                        val after = result?.afterUpdates
                        val text = when {
                            after == 0 -> "سرور به‌روز است"
                            after != null && (before > 0 || after > 0) ->
                                "آپدیت‌های آماده: قبل ${PersianFormat.digits(before)} ← بعد ${PersianFormat.digits(after)}"
                            isRunning && before > 0 ->
                                "آپدیت‌های آماده قبل از شروع: ${PersianFormat.digits(before)}"
                            else -> null
                        }
                        if (text != null) Text(
                            PersianFormat.mixed(text),
                            color = if (after == 0) Accent else Muted, fontSize = 12.sp,
                            fontWeight = if (after == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    result?.exitCode?.let { code ->
                        Text(
                            PersianFormat.mixed("کد خروج: ${PersianFormat.digits(code)}"),
                            color = Danger, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    result?.takeIf {
                        task in listOf(
                            MaintenanceTask.PACKAGE_REFRESH,
                            MaintenanceTask.UPDATE,
                            MaintenanceTask.UPDATE_AND_UPGRADE,
                            MaintenanceTask.FULL_UPGRADE
                        )
                    }?.let { done ->
                        if (done.changedPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    (if (task == MaintenanceTask.UPDATE || task == MaintenanceTask.UPDATE_AND_UPGRADE || task == MaintenanceTask.FULL_UPGRADE)
                                        "از فهرست آپدیت خارج شدند: "
                                    else "دیگر در فهرست آماده نیستند: ") +
                                        done.changedPackages.joinToString("، ")
                                ),
                                color = Accent, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.newlyPendingPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "تازه به فهرست آپدیت اضافه شدند: " +
                                        done.newlyPendingPackages.joinToString("، ")
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.remainingPhasedPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "هنوز مرحله‌ای مانده‌اند و اوبونتو فعلاً نصبشان نمی‌کند: " +
                                        done.remainingPhasedPackages.joinToString("، ") +
                                        ". تکرار آپدیت یا آپگرید زودترشان نمی‌کند؛ صبر کن تا نوبت سرور برسد."
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.remainingKeptBackPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند: " +
                                        done.remainingKeptBackPackages.joinToString("، ") +
                                        ". آپگرید معمولی نصبشان نمی‌کند؛ راه امن در توضیح فهرست آپدیت‌هاست."
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.changedPackages.isEmpty() &&
                            done.newlyPendingPackages.isEmpty() &&
                            done.remainingPhasedPackages.isEmpty() &&
                            done.remainingKeptBackPackages.isEmpty() &&
                            done.afterUpdates != null &&
                            task in listOf(
                                MaintenanceTask.PACKAGE_REFRESH,
                                MaintenanceTask.UPDATE,
                                MaintenanceTask.FULL_UPGRADE
                            )
                        ) {
                            if (focusTask == null) Text(
                                "نام بستهٔ تغییریافته‌ای در بررسی قبل و بعد دیده نشد.",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                    }
                    status?.let {
                        Text(it, color = if (cardFailed) Danger else TermText, fontSize = 12.sp)
                    }
                    if (log.isNotBlank()) {
                        var logExpanded by remember(server.id, operationTask, focusRequest) {
                            mutableStateOf(focusTask != null)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "لاگ سرور", color = Muted, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = { logExpanded = !logExpanded },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp, vertical = 2.dp
                                )
                            ) {
                                Text(
                                    if (logExpanded) "جمع‌کردن لاگ" else "نمایش لاگ کامل",
                                    color = Muted, fontSize = 12.sp
                                )
                            }
                        }
                        val logScroll = rememberScrollState()
                        // Collapsed: exactly 3 whole lines (no wrap, fixed
                        // line height + padding) so no half line is cut.
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                log.lineSequence().toList()
                                    .takeLast(if (logExpanded) 80 else 3)
                                    .joinToString("\n"),
                                color = TermText, fontSize = 12.sp,
                                lineHeight = 16.sp, fontFamily = Mono,
                                softWrap = logExpanded,
                                maxLines = if (logExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                                    .then(
                                        if (logExpanded) {
                                            Modifier.heightIn(max = 220.dp)
                                                .verticalScroll(logScroll)
                                        } else {
                                            // Intrinsic height: exactly the
                                            // 3 whole lines + padding.
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TermBg)
                                    .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    } else if (isRunning) {
                        Text(
                            "منتظر اولین خروجی سرور…", color = Muted, fontSize = 12.sp
                        )
                    }
                }
            }

            if (focusTask == null) {
                // 1.4.50: one flat row language with categories,
                // like the update and optimize pages. Tasks that
                // already own a page (update/upgrade, mirror,
                // Ayeneh, BBR, time, Fail2Ban, UFW) are not repeated
                // here; only the remaining maintenance work lives
                // on this page, so nothing is duplicated and no
                // capability is lost.
                val current = state
                if (current == null) {
                    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                        UpdateUnifiedRow(
                            title = "بررسی وضعیت سرور",
                            subtitle = when {
                                probing -> "در حال بررسی وضعیت سرور…"
                                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                                else -> "وضعیت کارهای نگهداری از سرور خوانده می‌شود"
                            },
                            icon = Icons.Default.Refresh,
                            enabled = !probing && running == null,
                            dimmed = probing || running != null,
                            onClick = { probe() }
                        )
                    }
                } else {
                    val categories = listOf(
                        "امنیت" to listOf(
                            MaintenanceTask.SSH_HARDEN,
                            MaintenanceTask.UNATTENDED
                        ),
                        "پاک‌سازی و فضا" to listOf(
                            MaintenanceTask.CLEANUP,
                            MaintenanceTask.JOURNAL,
                            MaintenanceTask.DOCKER_CLEANUP
                        ),
                        "سیستم" to listOf(
                            MaintenanceTask.SWAP,
                            MaintenanceTask.REBOOT
                        )
                    )
                    categories.forEach { (category, tasks) ->
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                category, color = TextPrimary, fontSize = 13.sp,
                                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                            )
                            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                                tasks.forEachIndexed { index, task ->
                                    if (index > 0) HorizontalDivider(color = LineSoft)
                                    val blocker = task.blocker(current)
                                    val good = when (task) {
                                        MaintenanceTask.SSH_HARDEN ->
                                            current.mrmSshHardening == true
                                        MaintenanceTask.UNATTENDED ->
                                            current.unattendedActive == true
                                        MaintenanceTask.JOURNAL ->
                                            current.mrmJournalLimit == true
                                        MaintenanceTask.SWAP ->
                                            (current.swapTotalKb ?: 0) > 0
                                        else -> false
                                    }
                                    UpdateUnifiedRow(
                                        title = task.actionLabel(current),
                                        subtitle = when {
                                            running == task ->
                                                MaintenanceFeedback.phase(task, log)
                                            probing ->
                                                "در حال بررسی تازه؛ وضعیت قبلی: " +
                                                    task.stateLabel(current)
                                            else -> task.stateLabel(current)
                                        },
                                        icon = taskIcon(task),
                                        iconTone = if (good) SuccessGreen else null,
                                        warning = task == MaintenanceTask.REBOOT &&
                                            current.rebootRequired == true,
                                        info = task.description,
                                        enabled = blocker == null &&
                                            running == null && !probing,
                                        dimmed = blocker != null || probing ||
                                            (running != null && running != task),
                                        onClick = { confirm = task }
                                    )
                                }
                            }
                        }
                    }
                    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                        UpdateUnifiedRow(
                            title = "بررسی دوباره وضعیت",
                            subtitle = if (probing) {
                                "در حال بررسی وضعیت کارهای نگهداری…"
                            } else "وضعیت کارهای نگهداری از سرور تازه خوانده می‌شود",
                            icon = Icons.Default.Refresh,
                            enabled = !probing && running == null,
                            dimmed = probing || running != null,
                            onClick = { probe() }
                        )
                    }
                }
            }

            if (operationTask == null && !(focusTask?.isUpdateTask == true && confirm?.isUpdateTask == true) &&
                !(focusTask?.isOptimizeTask == true && confirm?.isOptimizeTask == true) &&
                !(focusTask?.isFirewallTask == true && confirm?.isFirewallTask == true) &&
                !(focusTask?.isMirrorTask == true && confirm?.isMirrorTask == true)) {
                status?.let {
                    Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp)
                }
            }
        }
    }

    confirm?.takeIf { (focusTask?.isUpdateTask != true || !it.isUpdateTask) &&
        (focusTask?.isOptimizeTask != true || !it.isOptimizeTask) &&
        (focusTask?.isFirewallTask != true || !it.isFirewallTask) &&
        (focusTask?.isMirrorTask != true || !it.isMirrorTask) }?.let { task ->
        val current = state
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirm = null },
            title = { Text(current?.let { task.actionLabel(it) } ?: task.label, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        buildString {
                            append(task.description)
                            current?.let { task.confirmationDetails(it) }
                                ?.let { append("\n\n").append(it) }
                            append("\n\nخطر: ").append(task.risk)
                            append("\n\nبرگشت: ").append(task.reversible)
                        }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirm = null; run(task) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("انجام بده", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirm = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }
}
