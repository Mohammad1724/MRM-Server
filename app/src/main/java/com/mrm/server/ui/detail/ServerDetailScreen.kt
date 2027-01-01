package com.mrm.server.ui.detail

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
import com.mrm.server.AppCardShape
import com.mrm.server.Danger
import com.mrm.server.ui.firewall.FirewallActions
import com.mrm.server.LineSoft
import com.mrm.server.LivingLine
import com.mrm.server.LivingRaised
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.Muted
import com.mrm.server.ui.optimize.OptimizationActions
import com.mrm.server.Raised
import com.mrm.server.ResourcesSummary
import com.mrm.server.ServerToolSection
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.ToolSheet
import com.mrm.server.ui.update.UpdateActions
import com.mrm.server.Warn
import com.mrm.server.checkedNowLabel
import com.mrm.server.health.HealthScheduler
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
import com.mrm.server.serverStatusLabel
import com.mrm.server.ssh.HostKeyPins
import com.mrm.server.ssh.JschSshClient
import com.mrm.server.ssh.SshResult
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
import com.mrm.server.ui.settings.SettingsScreen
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
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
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
import com.mrm.server.vazirmatnFamily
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServerDetailScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMaintenance: () -> Unit,
    onDelete: () -> Unit,
    onTerminal: () -> Unit,
    onMaintenanceState: (MaintenanceState?) -> Unit = {},
    onToolPageChange: (Boolean) -> Unit = {},
    servers: List<ServerProfile> = emptyList(),
    onSelectServer: (ServerProfile) -> Unit = {}
) {
    val context = LocalContext.current
    var confirmDelete by remember(server.id) { mutableStateOf(false) }
    // Phase 2 (CR-01): a live stats refresh survives rotation.
    var refreshing by rememberProcessState("detail:${server.id}:refreshing") { false }
    var refreshError by rememberProcessState<String?>("detail:${server.id}:refreshError") { null }
    var maintenanceState by remember(server.id) { mutableStateOf<MaintenanceState?>(null) }
    var maintenanceChecking by remember(server.id) { mutableStateOf(false) }
    var maintenanceProbeFailed by remember(server.id) { mutableStateOf(false) }
    var maintenanceEvidenceAt by remember(server.id) { mutableLongStateOf(0L) }
    var maintenanceRefreshRequest by remember(server.id) { mutableIntStateOf(0) }
    // One shared pending-update count: loaded from the vault, refreshed
    // by this probe, and written back for health/maintenance/worker.
    var sharedUpdates by remember(server.id) {
        mutableStateOf(
            UpdateCountCodec.decode(vault.get(UpdateCountKeys.vaultId(server.id)))
        )
    }
    var showServerMenu by remember(server.id) { mutableStateOf(false) }
    var showServerSwitcher by remember(server.id) { mutableStateOf(false) }
    var toolSheet by remember(server.id) { mutableStateOf<ToolSheet?>(null) }
    var sheetVisible by remember(server.id) { mutableStateOf(false) }
    var sheetFocus by remember(server.id) { mutableStateOf(MaintenanceFocus()) }
    val sheetTask = sheetFocus.task
    val focusRequest = sheetFocus.request
    var taskPageVisible by remember(server.id) { mutableStateOf(false) }
    var sheetBusy by remember(server.id) { mutableStateOf(false) }
    var sheetSectionBusy by remember(server.id) { mutableStateOf(false) }
    var sheetOpTask by remember(server.id) { mutableStateOf<MaintenanceTask?>(null) }
    var sheetOpRunning by remember(server.id) { mutableStateOf(false) }
    var sheetOpSucceeded by remember(server.id) { mutableStateOf<Boolean?>(null) }
    var operationHistory by remember(server.id) {
        mutableStateOf(
            OperationHistoryCodec.decode(
                vault.get(OperationHistoryCodec.vaultId(server.id))
            )
        )
    }
    // Phase 2 (CR-01): the dashboard refresh is owned by the process.
    val scope = rememberOperationHost("detail", server.id, OperationImpact.READ_ONLY)
    // 1.4.41: no drawer. Every dashboard tool opens its own
    // full-screen page (the drawer kept fighting scroll/back
    // gestures on the phone); the dock hides while it is open
    // and back returns one step at a time.
    // 1.4.42: back ALWAYS works, even while an operation runs.
    // The operation itself is detached on the server; leaving
    // only hides this page while its section stays composed
    // (1dp, invisible) underneath, so polling, the live log and
    // the result keep updating and the dashboard row shows
    // «در حال انجام» until it finishes.
    LaunchedEffect(sheetVisible) { onToolPageChange(sheetVisible) }
    fun opBelongsTo(sheet: ToolSheet, op: MaintenanceTask?): Boolean =
        when (sheet) {
            ToolSheet.UPDATE -> op?.isUpdateTask == true || op?.isMirrorTask == true
            ToolSheet.OPTIMIZE -> op?.isOptimizeTask == true
            ToolSheet.FIREWALL -> op?.isFirewallTask == true
            else -> false
        }
    fun closeToolSheet(afterClose: () -> Unit = {}) {
        if (!sheetVisible) return
        sheetVisible = false
        taskPageVisible = false
        if (!sheetOpRunning) {
            // Cancel a start that never began; keep a finished
            // task composed so its result stays one tap away.
            sheetFocus = sheetFocus.task?.let { sheetFocus.view(it) }
                ?: sheetFocus.clear()
        }
        afterClose()
    }
    fun openToolSheet(sheet: ToolSheet) {
        if (toolSheet != sheet && !sheetOpRunning) {
            sheetFocus = sheetFocus.clear()
            sheetOpTask = null
            sheetOpSucceeded = null
        }
        toolSheet = sheet
        // Reopening the running operation's tool goes straight
        // to its live progress, not the button list.
        taskPageVisible = sheetOpRunning && opBelongsTo(sheet, sheetOpTask)
        if (!sheetSectionBusy) sheetSectionBusy = false
        sheetVisible = true
    }
    // These tools used to navigate away and re-probe on returning home.
    // In a sheet home stays composed, so refresh its statuses on close.
    LaunchedEffect(sheetVisible, toolSheet) {
        if (!sheetVisible && toolSheet in listOf(
                ToolSheet.SERVICES, ToolSheet.HEALTH, ToolSheet.BACKUP
            )
        ) maintenanceRefreshRequest++
    }

    // A tool-page action opens a task view; only an explicit start request
    // may execute it. Viewing an operation (including a finished one)
    // never starts it again. Package-changing updates confirm separately.
    fun openTask(task: MaintenanceTask, start: Boolean = false) {
        val activeTask = sheetOpTask
        if (sheetOpRunning && activeTask != null) {
            sheetFocus = sheetFocus.view(activeTask)
        } else if (start) {
            sheetOpTask = null
            sheetOpSucceeded = null
            sheetFocus = sheetFocus.start(task)
        } else {
            if (sheetOpTask != task) {
                sheetOpTask = null
                sheetOpSucceeded = null
            }
            sheetFocus = sheetFocus.view(task)
        }
        taskPageVisible = true
        sheetVisible = true
    }
    fun backFromTaskPage() {
        // Back returns to the button list of the same tool page. Keep a
        // running/finished task composed, but cancel any pending start.
        sheetFocus = sheetFocus.task?.let { sheetFocus.view(it) } ?: sheetFocus
        taskPageVisible = false
        sheetVisible = toolSheet != null
    }
    // System back: one press task view -> button list, next press
    // closes the tool page to the dashboard. It works while an
    // operation runs too; the operation continues in background.
    BackHandler(enabled = sheetVisible) {
        if (taskPageVisible) backFromTaskPage()
        else closeToolSheet()
    }
    var updateCountStale by remember(server.id) { mutableStateOf(sharedUpdates != null) }
    var latestHealth by remember(server.id) {
        mutableStateOf(HealthLatestCodec.decode(vault.get(HealthKeys.latest(server.id))))
    }

    fun refresh() {
        if (refreshing) return
        val password = vault.get(server.id)
        if (password == null) {
            refreshError = "رمز این سرور روی گوشی پیدا نشد؛ سرور را دوباره اضافه کن."
            return
        }
        refreshing = true
        refreshError = null
        scope.launch("refresh", "تازه‌سازی آمار سرور") {
            val result = JschSshClient().fetchStats(server, password)
            refreshing = false
            result.fold(
                {
                    succeed()
                    onUpdated(server.withStats(it, checkedNowLabel()))
                },
                {
                    // User-facing only (page-02): no raw exception text.
                    refreshError = "آمار تازه گرفته نشد؛ سرور پاسخ نداد یا ورود رد شد."
                    fail(it.message ?: "آمار سرور گرفته نشد")
                }
            )
        }
    }

    // Real update evidence for the action card: one read-only maintenance
    // probe when home opens, written to the shared count every other
    // surface reads. Failure keeps the last shared count (labelled by
    // its check time) and never invents a number.
    LaunchedEffect(server.id, maintenanceRefreshRequest) {
        refresh()
        val password = vault.get(server.id) ?: return@LaunchedEffect
        maintenanceChecking = true
        maintenanceProbeFailed = false
        val probeStartedAt = System.currentTimeMillis() / 1000
        val result = JschSshClient().exec(server, password, MaintenanceProbe.command)
        maintenanceChecking = false
        val parsed = result.getOrNull()?.let { MaintenanceProbe.parse(it.stdout) }
        val accepted = probeStartedAt >= maintenanceEvidenceAt
        if (accepted) {
            maintenanceEvidenceAt = probeStartedAt
            maintenanceProbeFailed = parsed == null
            maintenanceState = parsed
            onMaintenanceState(parsed)
        }
        val freshCount = parsed?.updatesAvailable
        if (freshCount != null) {
            val winner = UpdateCountCodec.newer(
                sharedUpdates, UpdateCountSnapshot(freshCount, probeStartedAt)
            )
            sharedUpdates = winner
            if (accepted) updateCountStale = winner.count != freshCount
            vault.put(
                UpdateCountKeys.vaultId(server.id),
                UpdateCountCodec.encode(winner)
            )
        } else {
            // Probe failed or reported no count: the shared number is
            // the last recorded one and is labelled as such below.
            if (accepted) updateCountStale = sharedUpdates != null
        }
    }

    fun recordUpdates(updates: Int, startedAt: Long) {
        val winner = UpdateCountCodec.newer(
            sharedUpdates, UpdateCountSnapshot(updates, startedAt)
        )
        sharedUpdates = winner
        updateCountStale = winner.count != updates
        vault.put(UpdateCountKeys.vaultId(server.id), UpdateCountCodec.encode(winner))
    }

    // Problems tile and the action card read the stored health report
    // reconciled with the shared update count. The score itself is not
    // shown on home: a bare number told the user nothing.
    val healthReport = latestHealth?.let { report ->
        sharedUpdates?.count?.let { count ->
            HealthDiagnosis.withUpdateCount(
                report, count,
                HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
            )
        } ?: report
    }
    val problemCount = healthReport?.issues?.count {
        it.severity != HealthSeverity.INFO && it.id != "updates"
    }
    val maintenanceUnavailable = when {
        maintenanceChecking -> PersianFormat.loading("در حال بررسی…") to Muted
        maintenanceProbeFailed -> "بررسی ناموفق" to Warn
        else -> "بررسی نشده" to Muted
    }
    // While the one maintenance probe runs, each tool row names
    // what it is waiting for instead of five identical
    // «در حال بررسی…» subtitles.
    fun checkingStatus(specific: String): Pair<String, Color> =
        if (maintenanceChecking) PersianFormat.loading(specific) to Muted
        else maintenanceUnavailable
    val maintenance = maintenanceState
    val optimizationStatusColor = when {
        maintenance == null -> maintenanceUnavailable.second
        maintenance.bbrConfigUnsafe == true -> Danger
        maintenance.bbrAvailable == false || maintenance.timeSyncAvailable == false ||
            (maintenance.timeSyncActive == true && maintenance.ntpEnabled == false) -> Warn
        maintenance.bbrActive == true && maintenance.timeSyncActive == true -> Accent
        else -> Muted
    }
    val backupStatus = when {
        maintenance == null -> maintenanceUnavailable
        maintenance.newestBackupEpochSeconds != null &&
            maintenance.newestBackupEpochSeconds >
            System.currentTimeMillis() / 1000 + 86_400 ->
            "تاریخ بکاپ جلوتر از ساعت گوشی است" to Warn
        maintenance.newestBackupEpochSeconds != null -> {
            val ageDays = ((System.currentTimeMillis() / 1000 -
                maintenance.newestBackupEpochSeconds) / 86_400)
                .coerceAtLeast(0)
            val label = when (ageDays) {
                0L -> "آخرین بکاپ امروز"
                1L -> "آخرین بکاپ دیروز"
                else -> "آخرین بکاپ ${PersianFormat.digits(ageDays)} روز پیش"
            }
            label to if (ageDays >= 7 || !maintenance.backupChecked) {
                Warn
            } else Accent
        }
        !maintenance.backupChecked -> "بررسی کامل نشد" to Warn
        // No backup at all is a risk on a server where we run destructive tasks.
        else -> "بکاپی پیدا نشد" to Warn
    }
    val serviceStatus = when (val failed = maintenance?.failedServiceCount) {
        null -> maintenanceUnavailable
        0 -> "هیچ سرویسی خراب نیست" to Accent
        else -> "${PersianFormat.digits(failed)} واحد خراب" to Danger
    }
    // Health row mirrors the stored report exactly: real counts by
    // severity (the updates issue stays on its own update row), the
    // check time, and incomplete coverage never reads as fully healthy.
    // Date and time stay one compact token («۲۰۲۶/۱۲/۲۲ ۱۴:۳۰») so
    // the subtitle fits one line instead of orphaning the time.
    fun compactCheckedAt(epochSeconds: Long): String? =
        PersianFormat.checkedAtEpoch(epochSeconds)
            ?.removePrefix("آخرین بررسی: ")?.replace("، ", " ")
            // Dashboard rows carry the date only (declutter); the
            // full date+time stays on the health page itself.
            ?.let { if (it.contains("/")) it.substringBefore(" ") else it }
    val problemStatus = when {
        healthReport == null || problemCount == null -> "بررسی نشده" to Muted
        problemCount == 0 -> {
            val whenLabel = compactCheckedAt(healthReport.checkedAtEpochSeconds)
            val staleHealth = System.currentTimeMillis() / 1000 -
                healthReport.checkedAtEpochSeconds > 86_400
            val base = when {
                staleHealth && whenLabel != null -> "مشکلی نبود · بررسی قدیمی $whenLabel"
                staleHealth -> "بررسی قدیمی است؛ مشکلی نبود"
                whenLabel != null -> "مشکلی نبود · $whenLabel"
                else -> "در بررسی قبلی مشکلی نبود"
            }
            if (healthReport.coveragePercent < 100) {
                "$base · پوشش ${PersianFormat.percent(healthReport.coveragePercent)}" to Warn
            } else base to if (staleHealth) Warn else Accent
        }
        else -> {
            val critical = healthReport.issues.count {
                it.severity == HealthSeverity.CRITICAL && it.id != "updates"
            }
            val warning = healthReport.issues.count {
                it.severity == HealthSeverity.WARNING && it.id != "updates"
            }
            val parts = buildList {
                if (critical > 0) add("${PersianFormat.digits(critical)} مشکل جدی")
                if (warning > 0) add("${PersianFormat.digits(warning)} هشدار")
            }
            val whenLabel = compactCheckedAt(healthReport.checkedAtEpochSeconds)
            val staleHealth = System.currentTimeMillis() / 1000 -
                healthReport.checkedAtEpochSeconds > 86_400
            (parts.joinToString(" و ") + when {
                staleHealth && whenLabel != null -> " · بررسی قدیمی $whenLabel"
                staleHealth -> " · بررسی قدیمی است"
                whenLabel != null -> " · $whenLabel"
                else -> ""
            }) to
                if (critical > 0 && !staleHealth) Danger else Warn
        }
    }
    val cachedUpdates = sharedUpdates
    val updateStatus = when {
        maintenanceChecking && cachedUpdates == null ->
            checkingStatus("شمارش آپدیت‌ها…")
        maintenanceChecking && cachedUpdates != null ->
            if (cachedUpdates.count == 0) checkingStatus("شمارش آپدیت‌ها…")
            else "آخرین شمار: ${PersianFormat.digits(cachedUpdates.count)} آپدیت · در حال بررسی" to Muted
        cachedUpdates == null -> maintenanceUnavailable
        updateCountStale && cachedUpdates.count == 0 ->
            "سرور به‌روز است · آخرین بررسی ذخیره شده" to Accent
        updateCountStale -> "ذخیره‌شده: ${PersianFormat.digits(cachedUpdates.count)} آپدیت" to Warn
        cachedUpdates.count == 0 -> "سرور به‌روز است" to Accent
        maintenanceState?.updateSimulationKnown == true && maintenanceState?.installableUpdates == 0 &&
            (maintenanceState?.deferredUpdates ?: 0) > 0 ->
            "${PersianFormat.digits(cachedUpdates.count)} آپدیت · فعلاً نگه داشته شده" to Warn
        maintenanceState?.installableUpdates?.let { it in 1 until cachedUpdates.count } == true ->
            "${PersianFormat.digits(maintenanceState?.installableUpdates ?: 0)} بسته آماده نصب" to Warn
        maintenanceState?.updateSimulationKnown == false ->
            "${PersianFormat.digits(cachedUpdates.count)} آپدیت در فهرست" to Warn
        else -> "${PersianFormat.digits(cachedUpdates.count)} آپدیت آماده" to Warn
    }
    val updateSheetStatus = "آپدیت یعنی تازه‌کردن فهرست بسته‌ها؛ آپگرید یعنی نصب نسخه‌های تازه"
    val updateOverview = UpdateOverview.from(
        maintenanceState, cachedUpdates, maintenanceChecking, maintenanceProbeFailed, updateCountStale
    )

    // Dashboard (phase 2): presentation from the phase-1 Design System
    // (ui/dashboard + ui/designsystem); every value below is the real
    // measured/stored state above and every tap keeps its old wiring —
    // tools still open the same standard sheet, refresh still probes.
    // One refresh state for the header (page-02): the manual
    // refresh re-runs stats AND the maintenance probe, so the
    // spinner/badge cover the whole round trip, not just stats.
    val dashboardRefreshing = refreshing || maintenanceChecking
    val dashboardStatusLabel = when {
        dashboardRefreshing -> PersianFormat.loading("در حال تازه‌سازی…")
        refreshError != null && server.status != ServerStatus.UNKNOWN ->
            "آخرین وضعیت: ${serverStatusLabel(context, server.status)}"
        server.status == ServerStatus.ONLINE -> "آنلاین"
        server.status == ServerStatus.WARNING || server.status == ServerStatus.OFFLINE ->
            serverStatusLabel(context, server.status)
        else -> "بررسی نشده"
    }
    val dashboardStatus = when {
        dashboardRefreshing -> MrmStatus.Running
        server.status == ServerStatus.ONLINE && refreshError == null -> MrmStatus.Success
        server.status == ServerStatus.WARNING -> MrmStatus.Warning
        server.status == ServerStatus.OFFLINE -> MrmStatus.Error
        refreshError != null -> MrmStatus.Warning
        else -> MrmStatus.Neutral
    }
    fun dashboardTone(color: Color): Color = when (color) {
        Accent -> MrmColors.Success
        Warn -> MrmColors.Warning
        Danger -> MrmColors.Error
        else -> MrmColors.SecondaryText
    }
    // Built once per server, not on every recomposition (page-02).
    val dashboardContext = LocalContext.current
    val dashboardFontFamily = remember(dashboardContext) { vazirmatnFamily(dashboardContext) }
    Box(Modifier.fillMaxSize().background(MrmColors.Background)) {
        MrmTheme(fontFamily = dashboardFontFamily) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(
                    start = MrmSpacing.Sm, end = MrmSpacing.Sm,
                    top = MrmSpacing.Xxs, bottom = MrmSpacing.Xs
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                DashboardHeader(
                    serverName = server.name,
                    hostLabel = if (server.port == 22) server.host
                    else "${server.host}:${server.port}",
                    statusLabel = dashboardStatusLabel,
                    status = dashboardStatus,
                    refreshing = dashboardRefreshing,
                    // Manual refresh re-runs the whole round trip:
                    // stats now, maintenance probe via the effect key.
                    onRefresh = { maintenanceRefreshRequest++; refresh() },
                    onServerTap = { showServerSwitcher = true },
                    menu = {
                        Box {
                            MrmIconButton(
                                icon = Icons.Default.MoreVert,
                                contentDescription = "گزینه‌های سرور",
                                onClick = { showServerMenu = true }
                            )
                            DropdownMenu(
                                expanded = showServerMenu,
                                onDismissRequest = { showServerMenu = false },
                                containerColor = MrmColors.ElevatedSurface
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "فهرست سرورها", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Storage, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onBack() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "ویرایش سرور", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onEdit() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "ترمینال پیشرفته", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Terminal, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onTerminal() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "حذف سرور", color = MrmColors.Error,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Delete, null, tint = MrmColors.Error)
                                    },
                                    onClick = {
                                        showServerMenu = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }
                )
                // Server switcher (revisit): tap the name/address
                // block to jump between servers without leaving home.
                DropdownMenu(
                    expanded = showServerSwitcher,
                    onDismissRequest = { showServerSwitcher = false },
                    containerColor = MrmColors.ElevatedSurface
                ) {
                    servers.forEach { candidate ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (candidate.id == server.id) {
                                        Icon(
                                            Icons.Default.CheckCircle, "سرور فعلی",
                                            tint = MrmColors.Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Spacer(Modifier.size(18.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            PersianFormat.mixed(candidate.name),
                                            color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            PersianFormat.isolate(
                                                if (candidate.port == 22) candidate.host
                                                else "${candidate.host}:${candidate.port}"
                                            ),
                                            color = MrmColors.SecondaryText,
                                            fontSize = 12.sp, lineHeight = 16.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusBadge(
                                        serverStatusLabel(context, candidate.status),
                                        when (candidate.status) {
                                            ServerStatus.ONLINE -> MrmStatus.Success
                                            ServerStatus.WARNING -> MrmStatus.Warning
                                            ServerStatus.OFFLINE -> MrmStatus.Error
                                            else -> MrmStatus.Neutral
                                        },
                                        compact = true
                                    )
                                }
                            },
                            onClick = {
                                showServerSwitcher = false
                                if (candidate.id != server.id) onSelectServer(candidate)
                            }
                        )
                    }
                    if (servers.isNotEmpty()) {
                        HorizontalDivider(color = MrmColors.Border)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "مدیریت سرورها", color = MrmColors.PrimaryText,
                                    fontSize = 13.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Storage, null, tint = MrmColors.SecondaryText)
                            },
                            onClick = {
                                showServerSwitcher = false
                                onBack()
                            }
                        )
                    }
                }
            }

            refreshError?.let {
                // Dashboard type scale (page-02), not the DS
                // typography: title below the server name, body 12sp.
                PremiumCard(
                    Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MrmSpacing.Sm)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
                        ) {
                            Icon(
                                Icons.Default.Warning, "هشدار",
                                tint = MrmColors.Error,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                "آمار تازه گرفته نشد",
                                fontSize = 13.sp, lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MrmColors.PrimaryText, softWrap = true
                            )
                        }
                        Text(
                            PersianFormat.mixed(it),
                            fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                            color = MrmColors.SecondaryText, softWrap = true
                        )
                        if (server.cpuPercent != null || server.ramPercent != null || server.diskPercent != null) {
                            Text(
                                "اعداد زیر آخرین نتیجهٔ ذخیره‌شده‌اند.",
                                fontSize = 12.sp, lineHeight = 16.sp,
                                fontWeight = FontWeight.Normal,
                                color = MrmColors.Warning, softWrap = true
                            )
                        }
                        // Retrying can never succeed while this
                        // server's password is missing on the phone;
                        // the message above already says to re-add it.
                        if (vault.get(server.id) != null) {
                            TextButton(onClick = { refresh() }, enabled = !refreshing, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(
                                    "تلاش دوباره", color = MrmColors.Primary,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            DashboardHero(
                uptimeLabel = PersianFormat.uptime(server.uptimeSeconds),
                panelLabel = when {
                    server.panel != null -> server.panel
                    server.panelChecked -> "پنلی پیدا نشد"
                    else -> "بررسی نشده"
                },
                osName = server.osName,
                // Stored label is «آخرین بررسی ۱۱:۳۵»; the hero stat
                // already carries the «آخرین بررسی» label.
                lastCheckedLabel = server.lastCheckedLabel
                    .removePrefix("آخرین بررسی").trim()
                    .ifBlank { "بررسی نشده" }
            )

            if (refreshing && server.cpuPercent == null &&
                server.ramPercent == null && server.diskPercent == null
            ) {
                PremiumCard(Modifier.fillMaxWidth()) {
                    LoadingState(message = "در حال بررسی وضعیت سرور…")
                }
            } else {
                ResourcesSummary(server)
            }

            // 1.4.42: a running/finished operation stays visible
            // on its dashboard row after backing out of its page;
            // tapping the row reopens the live progress/result.
            fun dashboardOpStatus(sheet: ToolSheet): Pair<String, Color>? {
                val op = sheetOpTask ?: return null
                if (!opBelongsTo(sheet, op)) return null
                val label = if (op == MaintenanceTask.BBR) "BBR" else op.label
                return when {
                    sheetOpRunning ->
                        "در حال انجام: $label… برای دیدن روند بزن" to Warn
                    sheetOpSucceeded == true -> "تمام شد: $label" to Accent
                    sheetOpSucceeded == false -> "ناموفق: $label" to Danger
                    else -> null
                }
            }
            // Page-02: a non-null op status is a transient
            // operation result and is emphasized on its row;
            // steady probe/health statuses stay quiet.
            val updateOpStatus = dashboardOpStatus(ToolSheet.UPDATE)
            val optimizeOpStatus = dashboardOpStatus(ToolSheet.OPTIMIZE)
            val firewallOpStatus = dashboardOpStatus(ToolSheet.FIREWALL)
            DashboardToolsCard(
                listOf(
                    DashboardTool(
                        Icons.Default.SystemUpdate, "آپدیت و آپگرید",
                        updateOpStatus?.first ?: updateStatus.first,
                        dashboardTone(updateOpStatus?.second ?: updateStatus.second),
                        emphasizeStatus = updateOpStatus != null
                    ) { openToolSheet(ToolSheet.UPDATE) },
                    DashboardTool(
                        Icons.Default.Speed, "اپتیمایز، BBR و ساعت",
                        optimizeOpStatus?.first
                            ?: maintenance?.let {
                            "${MaintenanceTask.BBR.stateLabel(it)} · ساعت: " +
                                MaintenanceTask.TIME_SYNC.stateLabel(it)
                        } ?: checkingStatus("بررسی BBR و ساعت…").first,
                        dashboardTone(optimizeOpStatus?.second ?: optimizationStatusColor),
                        emphasizeStatus = optimizeOpStatus != null
                    ) { openToolSheet(ToolSheet.OPTIMIZE) },
                    DashboardTool(
                        Icons.Default.Shield, "فایروال و Fail2Ban",
                        firewallOpStatus?.first
                            ?: maintenance?.let {
                            fun short(label: String) = label
                                .replace("نصب است؛ فعال نیست", "فعال نیست")
                                .replace("فعال است", "فعال")
                                .replace("روشن است", "روشن")
                            "Fail2Ban ${short(MaintenanceTask.FAIL2BAN.stateLabel(it))} · " +
                                "فایروال ${short(MaintenanceTask.UFW.stateLabel(it))}" +
                                if (it.allBannedIps.isNotEmpty()) {
                                    " · ${PersianFormat.digits(it.allBannedIps.size)} IP مسدود"
                                } else ""
                        } ?: checkingStatus("بررسی فایروال و Fail2Ban…").first,
                        dashboardTone(
                            firewallOpStatus?.second
                                ?: when {
                                    maintenance == null -> maintenanceUnavailable.second
                                    // No active firewall is a real exposure, so it
                                    // must not read as neutral information.
                                    maintenance.ufwActive == false -> Warn
                                    maintenance.ufwActive == true -> Accent
                                    else -> Muted
                                }
                        ),
                        emphasizeStatus = firewallOpStatus != null
                    ) { openToolSheet(ToolSheet.FIREWALL) },
                    DashboardTool(
                        Icons.Default.Build, "نگهداری سرور",
                        maintenance?.let {
                            if (it.rebootRequired == true) "ری‌استارت لازم است"
                            else "پاک‌سازی، امنیت و کارهای سرور"
                        } ?: checkingStatus("بررسی نگهداری سرور…").first,
                        dashboardTone(
                            if (maintenance?.rebootRequired == true) Warn else Muted
                        )
                    ) { onMaintenance() },
                    DashboardTool(
                        Icons.Default.Apps, "سرویس‌ها و لاگ‌ها",
                        if (maintenance == null) {
                            checkingStatus("بررسی سرویس‌ها…").first
                        } else serviceStatus.first,
                        dashboardTone(serviceStatus.second)
                    ) { openToolSheet(ToolSheet.SERVICES) },
                    DashboardTool(
                        Icons.Default.Favorite, "مشکل‌ها و سلامت",
                        problemStatus.first, dashboardTone(problemStatus.second)
                    ) { openToolSheet(ToolSheet.HEALTH) },
                    DashboardTool(
                        Icons.Default.Backup, "بکاپ و ریستور",
                        if (maintenance == null) {
                            checkingStatus("بررسی بکاپ‌ها…").first
                        } else backupStatus.first,
                        dashboardTone(backupStatus.second)
                    ) { openToolSheet(ToolSheet.BACKUP) }
                )
            )

            if (confirmDelete) {
                AlertDialog(
                    containerColor = MrmColors.ElevatedSurface,
                    titleContentColor = MrmColors.PrimaryText,
                    textContentColor = MrmColors.SecondaryText,
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("سرور حذف شود؟") },
                    text = {
                        Text(
                            "«${PersianFormat.isolate(server.name)}» و رمز ذخیره‌شده‌اش از این گوشی حذف می‌شوند. خود سرور و پنلش دست نمی‌خورند."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = onDelete) { Text("حذف", color = MrmColors.Error) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
                    }
                )
            }
        }
        }
        if (sheetVisible || sheetTask != null || sheetSectionBusy) toolSheet?.let { sheet ->
            // Full-screen tool page (1.4.41): replaces the drawer.
            // Same content and wiring, one independent page per
            // tool with its own back step; the dashboard stays
            // composed underneath so statuses stay live.
            // 1.4.42: after backing out, the page stays composed
            // hidden (1dp, invisible, no semantics) while a task
            // exists, so a running operation keeps polling in
            // the background and its result is not lost.
            Column(
                if (sheetVisible) {
                    Modifier.fillMaxSize().background(MrmColors.Background)
                } else {
                    Modifier.size(1.dp).alpha(0f).clearAndSetSemantics {}
                }
            ) {
                val sheetScroll = rememberScrollState()
                LaunchedEffect(taskPageVisible) { sheetScroll.scrollTo(0) }
                // Full-height content is what makes the partial
                // detent a fixed half-height opening that scrolls
                // up to expanded; the library's nested scrolling
                // hands the drag between sheet and content.
                Column(
                    Modifier.fillMaxSize()
                        .verticalScroll(sheetScroll)
                        .navigationBarsPadding()
                        .padding(
                            start = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 16.dp else 12.dp,
                            end = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 16.dp else 12.dp,
                            top = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 12.dp else 8.dp,
                            bottom = 24.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(
                        if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 12.dp else 8.dp
                    )
                ) {
                  if (!taskPageVisible) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                            Alignment.Top
                        } else Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(
                            if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 12.dp else 10.dp
                        )
                    ) {
                        Row(
                            Modifier.height(48.dp)
                                .then(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) Modifier.width(48.dp)
                                    else Modifier
                                )
                                .clip(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                        RoundedCornerShape(14.dp)
                                    } else AppCardShape
                                )
                                .background(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) LivingRaised else Raised
                                )
                                .border(
                                    1.dp,
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) LivingLine else LineSoft,
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                        RoundedCornerShape(14.dp)
                                    } else AppCardShape
                                )
                                .clickable(onClickLabel = "برگشت به داشبورد", role = Role.Button) {
                                    closeToolSheet()
                                }
                                .padding(
                                    horizontal = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 0.dp else 12.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                Arrangement.Center
                            } else Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowForward, null, tint = TextPrimary,
                                modifier = Modifier.size(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 24.dp else 20.dp
                                )
                            )
                            if (sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) {
                                Text(
                                    "برگشت", color = TextPrimary, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                when (sheet) {
                                    ToolSheet.UPDATE -> "آپدیت و آپگرید"
                                    ToolSheet.OPTIMIZE -> "اپتیمایز، BBR و ساعت"
                                    ToolSheet.FIREWALL -> "فایروال و Fail2Ban"
                                    ToolSheet.SERVICES -> "سرویس‌ها و لاگ‌ها"
                                    ToolSheet.HEALTH -> "مشکل‌ها و سلامت"
                                    ToolSheet.BACKUP -> "بکاپ و ریستور"
                                },
                                color = TextPrimary,
                                fontSize = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 24.sp else 15.sp,
                                lineHeight = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 34.sp else 22.sp,
                                fontWeight = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                    FontWeight.Bold
                                } else FontWeight.SemiBold
                            )
                            if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                Text(
                                    PersianFormat.mixed(
                                        when (sheet) {
                                            ToolSheet.UPDATE -> updateSheetStatus
                                            ToolSheet.FIREWALL ->
                                                "قانون‌های فایروال، مسدودی ورود و هشدار SSH"
                                            else -> "بهینه‌سازی شبکه و همگام‌سازی ساعت سرور"
                                        }
                                    ),
                                    color = Muted, fontSize = 13.sp, lineHeight = 20.sp
                                )
                            }
                        }
                    }
                    if (sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) Text(
                        PersianFormat.mixed(
                            when (sheet) {
                                ToolSheet.UPDATE -> updateSheetStatus
                                ToolSheet.OPTIMIZE -> maintenanceState?.let {
                                    "${MaintenanceTask.BBR.stateLabel(it)} · ساعت: " +
                                        MaintenanceTask.TIME_SYNC.stateLabel(it)
                                } ?: maintenanceUnavailable.first
                                ToolSheet.FIREWALL -> maintenanceState?.let {
                                    "Fail2Ban: ${MaintenanceTask.FAIL2BAN.stateLabel(it)}" +
                                        " · فایروال: ${MaintenanceTask.UFW.stateLabel(it)}"
                                } ?: maintenanceUnavailable.first
                                ToolSheet.SERVICES -> serviceStatus.first
                                ToolSheet.HEALTH -> problemStatus.first
                                ToolSheet.BACKUP -> "ساخت، دانلود و ریستور آرشیو"
                            }
                        ),
                        color = when (sheet) {
                            ToolSheet.UPDATE -> Muted
                            ToolSheet.OPTIMIZE -> optimizationStatusColor
                            ToolSheet.SERVICES -> serviceStatus.second
                            ToolSheet.HEALTH -> problemStatus.second
                            ToolSheet.BACKUP -> backupStatus.second
                            else -> if (maintenanceState == null) maintenanceUnavailable.second else Muted
                        }, fontSize = 12.sp
                    )
                    // Last/current task status stays visible here after
                    // backing out of its page; tapping a button while
                    // it runs reopens the task view instead of starting over.
                    // On the update page (1.4.45) this lives inside the
                    // status card instead of floating above it.
                    sheetOpTask?.let { op ->
                        val belongs = opBelongsTo(sheet, op)
                        if (belongs && sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val operationLabel = if (op == MaintenanceTask.BBR) "BBR" else op.label
                            Text(
                                PersianFormat.mixed(
                                    when {
                                        sheetOpRunning -> "در حال انجام: $operationLabel…"
                                        sheetOpSucceeded == true -> "تمام شد: $operationLabel"
                                        sheetOpSucceeded == false -> "ناموفق: $operationLabel"
                                        op.isOptimizeTask -> "نتیجه هنوز تأیید نشده: $operationLabel"
                                        else -> "نتیجه نامعلوم: $operationLabel"
                                    }
                                ),
                                color = when {
                                    sheetOpRunning -> Warn
                                    sheetOpSucceeded == true -> Accent
                                    sheetOpSucceeded == false -> Danger
                                    op.isOptimizeTask -> Warn
                                    else -> Muted
                                },
                                fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { openTask(op, start = false) }) {
                                Text(
                                    if (sheetOpRunning) "دیدن روند" else "دیدن نتیجه",
                                    color = Accent, fontSize = 12.sp
                                )
                            }
                        }
                    }
                    when (sheet) {
                        ToolSheet.UPDATE -> {
                            UpdateActions(
                                overview = updateOverview,
                                state = maintenanceState,
                                enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                serverOsName = server.osName,
                                kernel = server.kernel,
                                history = operationHistory,
                                checking = maintenanceChecking,
                                onRefresh = { openTask(MaintenanceTask.PACKAGE_REFRESH, start = true) },
                                onUpgrade = { openTask(MaintenanceTask.UPDATE, start = true) },
                                onCombined = { openTask(MaintenanceTask.UPDATE_AND_UPGRADE, start = true) },
                                onFull = { openTask(MaintenanceTask.FULL_UPGRADE, start = true) },
                                onMirror = { openTask(MaintenanceTask.APT_MIRROR, start = true) },
                                onMirrorRestore = {
                                    openTask(MaintenanceTask.APT_MIRROR_RESTORE, start = true)
                                },
                                onAyeneh = { openTask(MaintenanceTask.AYENEH, start = true) }
                            )
                        }
                        ToolSheet.OPTIMIZE -> {
                            OptimizationActions(
                                state = maintenanceState, checking = maintenanceChecking,
                                failed = maintenanceProbeFailed, enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                onBbr = { openTask(MaintenanceTask.BBR, start = true) },
                                onTime = { openTask(MaintenanceTask.TIME_SYNC, start = true) },
                                onTask = { task -> openTask(task, start = true) },
                                onRetry = { maintenanceRefreshRequest++ }
                            )
                        }
                        ToolSheet.FIREWALL -> {
                            FirewallActions(
                                state = maintenanceState,
                                checking = maintenanceChecking,
                                failed = maintenanceProbeFailed,
                                enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                onTask = { task -> openTask(task, start = true) },
                                onRetry = { maintenanceRefreshRequest++ }
                            )
                        }
                        ToolSheet.SERVICES, ToolSheet.HEALTH, ToolSheet.BACKUP -> {
                            key(sheet) {
                                ServerToolSection(
                                    sheet = sheet,
                                    server = server,
                                    vault = vault,
                                    sharedUpdates = sharedUpdates?.count,
                                    onUpdated = onUpdated,
                                    onBusyChange = { busy ->
                                        if (toolSheet == sheet) sheetSectionBusy = busy
                                    },
                                    onUpdatesChange = ::recordUpdates,
                                    onReportChange = { latestHealth = it }
                                )
                            }
                        }
                    }
                  } else {
                    // Task page inside the same tool page: back at
                    // the top returns to its button list.
                    sheetTask?.let { task ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            Modifier.height(48.dp).clip(AppCardShape)
                                .background(Raised)
                                .border(1.dp, LineSoft, AppCardShape)
                                .clickable(onClickLabel = "برگشت به فهرست دکمه‌ها", role = Role.Button) {
                                    backFromTaskPage()
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ArrowForward, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                            Text("برگشت", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (task) {
                                    MaintenanceTask.PACKAGE_REFRESH -> "آپدیت"
                                    MaintenanceTask.UPDATE -> "آپگرید بسته‌ها"
                                    MaintenanceTask.UPDATE_AND_UPGRADE ->
                                        "آپدیت و آپگرید با هم"
                                    MaintenanceTask.FULL_UPGRADE -> "آپگرید کامل سرور"
                                    MaintenanceTask.BBR -> maintenanceState?.let { task.actionLabel(it) } ?: task.label
                                    else -> task.label
                                },
                                color = TextPrimary, fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (task.isUpdateTask) PersianFormat.mixed(server.name)
                                else PersianFormat.isolate(server.name),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                    }
                    }
                  }
                  // The section stays composed (hidden) on the
                  // button list, on the dashboard after backing
                  // out, and under other tool pages, so polling
                  // continues in the background and the live log
                  // and result stay live (1.4.42).
                  sheetTask?.let { task ->
                    val taskShown = sheetVisible && taskPageVisible &&
                        sheet.isMaintenance
                    Box(
                        Modifier.then(
                            if (taskShown) Modifier.fillMaxWidth()
                            else Modifier.size(1.dp).alpha(0f)
                                .clearAndSetSemantics {}
                        )
                    ) {
                key(task) { MaintenanceSection(
                    server = server,
                    vault = vault,
                    initialState = maintenanceState,
                    autoLoad = true,
                    sharedUpdates = sharedUpdates?.count,
                    focusTask = task,
                    focusRequest = focusRequest,
                    focusStartPending = sheetFocus.startPending,
                    focusVisible = sheetVisible && taskPageVisible &&
                        sheet.isMaintenance,
                    onFocusConsumed = { request -> sheetFocus = sheetFocus.consume(request) },
                    onCancelFocus = { backFromTaskPage() },
                    onRefreshTask = { openTask(MaintenanceTask.PACKAGE_REFRESH, start = true) },
                    allowBackWhileBusy = true,
                    onBusyChange = { sheetBusy = it },
                    onOperationChange = { op, running, succeeded ->
                        // History is the update page's record; only
                        // update/upgrade operations are recorded,
                        // once, on the running -> finished edge.
                        if (sheetOpRunning && !running && op != null &&
                            (op.isUpdateTask || op.isMirrorTask)
                        ) {
                            operationHistory = OperationHistoryCodec.append(
                                operationHistory,
                                OperationHistoryRecord(
                                    task = op,
                                    succeeded = succeeded,
                                    finishedAtEpochSeconds =
                                        System.currentTimeMillis() / 1000
                                )
                            )
                            vault.put(
                                OperationHistoryCodec.vaultId(server.id),
                                OperationHistoryCodec.encode(operationHistory)
                            )
                        }
                        sheetOpTask = op
                        sheetOpRunning = running
                        sheetOpSucceeded = succeeded
                    },
                    onStateChange = { state ->
                        maintenanceEvidenceAt = System.currentTimeMillis() / 1000
                        maintenanceState = state
                        maintenanceProbeFailed = state == null
                        if (state == null && sharedUpdates != null) updateCountStale = true
                        onMaintenanceState(state)
                    },
                    onUpdatesChange = ::recordUpdates
                ) }
                    }
                  }
                }
            }
        }

    }
}
