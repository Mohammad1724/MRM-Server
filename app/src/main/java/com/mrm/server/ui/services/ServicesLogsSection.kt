package com.mrm.server.ui.services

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
import com.mrm.server.AccentInk
import com.mrm.server.AppCardShape
import com.mrm.server.Bg
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.Faint
import com.mrm.server.LineSoft
import com.mrm.server.LivingBright
import com.mrm.server.LivingMuted
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PanelBadge
import com.mrm.server.Raised
import com.mrm.server.Surface
import com.mrm.server.SurfaceCard
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.blockedByServerLock
import com.mrm.server.chipColors
import com.mrm.server.fieldColors
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.GraphicalActions
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServiceAction
import com.mrm.server.model.ServiceUnit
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
import com.mrm.server.ui.designsystem.IconButton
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

/**
 * Services + logs as graphical controls. Listing and logs are read-only;
 * start/restart/stop always confirm first and SSH stop is hard-blocked
 * in the model so the user cannot cut this app's own access.
 */
@Composable
internal fun ServicesLogsSection(
    server: ServerProfile,
    vault: CredentialVault,
    autoLoad: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    // Phase 2 (CR-01): service actions and log reads outlive the composition.
    val servicesKey = "services:" + server.id
    var services by rememberProcessState<List<ServiceUnit>?>("$servicesKey:list") { null }
    var loading by rememberProcessState("$servicesKey:loading") { false }
    var busyOperation by rememberProcessState<Pair<String, ServiceAction>?>("$servicesKey:busyOperation") { null }
    var logBusyUnit by rememberProcessState<String?>("$servicesKey:logBusyUnit") { null }
    val busyUnit = busyOperation?.first
    val busyAction = busyOperation?.second
    val actionsBusy = busyUnit != null || logBusyUnit != null
    var query by remember(server.id) { mutableStateOf("") }
    var filter by remember(server.id) { mutableStateOf("all") }
    var confirm by remember(server.id) { mutableStateOf<Pair<ServiceUnit, ServiceAction>?>(null) }
    var logTitle by rememberProcessState<String?>("$servicesKey:logTitle") { null }
    var logText by rememberProcessState("$servicesKey:logText") { "" }
    var logTarget by remember(server.id) { mutableStateOf<ServiceUnit?>(null) }
    var logFailed by rememberProcessState("$servicesKey:logFailed") { false }
    var actionSuccess by rememberProcessState<String?>("$servicesKey:actionSuccess") { null }
    var status by rememberProcessState<String?>("$servicesKey:status") { null }
    var failed by rememberProcessState("$servicesKey:failed") { false }
    val serviceButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = TextPrimary, disabledContentColor = Muted
    )
    val stopButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Danger, disabledContentColor = Muted
    )
    val ops = rememberOperationHost("services", server.id, OperationImpact.REVERSIBLE)
    val reads = rememberOperationHost("services-read", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = loading || actionsBusy) { /* consume while busy */ }
    LaunchedEffect(loading, actionsBusy) { onBusyChange(loading || actionsBusy) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun password(): String? = vault.get(server.id).also {
        if (it == null) { failed = true; status = "رمز این سرور روی گوشی پیدا نشد." }
    }

    fun load(preserveActionFeedback: Boolean = false) {
        if (!preserveActionFeedback) actionSuccess = null
        val pass = password() ?: return
        loading = true; failed = false
        reads.launch("load", "خواندن فهرست سرویس‌ها", foreground = false) {
            val result = JschSshClient().exec(server, pass, GraphicalActions.servicesCommand)
            loading = false
            result.fold(
                { r ->
                    if (r.exitCode != 0) {
                        failed = true
                        fail(error = "کد خروج ${r.exitCode}")
                        val detail = r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) }
                        status = "سرویس‌ها گرفته نشد (${PersianFormat.exitCode(r.exitCode)})" +
                            if (detail.isNotBlank()) ": ${PersianFormat.isolate(detail)}" else ""
                        return@fold
                    }
                    services = GraphicalActions.parseServices(r.stdout)
                    // D3: the list command exited 0 and was parsed.
                    succeed()
                    status = if (services.isNullOrEmpty()) {
                        "سرویسی پیدا نشد؛ شاید این سرور systemd ندارد."
                    } else null
                },
                { e ->
                    failed = true
                    status = "سرویس‌ها گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "فهرست سرویس‌ها گرفته نشد")
                }
            )
        }
    }

    LaunchedEffect(server.id) {
        if (autoLoad && services == null && !actionsBusy) load()
    }

    fun showLog(unit: ServiceUnit?, retry: Boolean = false) {
        logTarget = unit
        if (!retry) {
            logTitle = null
            logFailed = false
        }
        logText = ""
        actionSuccess = null
        fun reportFailure(message: String) {
            failed = true
            status = message
            logTitle = unit?.name ?: "لاگ کل سیستم"
            logText = message
            logFailed = true
        }
        val pass = password()
        if (pass == null) {
            logBusyUnit = null
            reportFailure(status ?: "رمز این سرور روی گوشی پیدا نشد.")
            return
        }
        logBusyUnit = unit?.name ?: "system"
        failed = false
        status = null
        reads.launch("log", "خواندن لاگ سرویس", foreground = false) {
            val result = JschSshClient().exec(server, pass, GraphicalActions.logCommand(unit?.name))
            logBusyUnit = null
            result.fold(
                { r ->
                    if (r.exitCode != 0) {
                        val detail = r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) }
                        reportFailure(
                            "لاگ گرفته نشد (${PersianFormat.exitCode(r.exitCode)})" +
                                if (detail.isNotBlank()) ": ${PersianFormat.isolate(detail)}" else ""
                        )
                        fail(error = "کد خروج ${r.exitCode}")
                        return@fold
                    }
                    logTitle = unit?.name ?: "لاگ کل سیستم"
                    logText = (r.stdout.ifBlank { r.stderr }).takeLast(16_000)
                        .ifBlank { "لاگی برای نمایش نیست." }
                    logFailed = false
                    succeed()
                },
                { e ->
                    val message = "لاگ گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    reportFailure(message)
                    fail(e.message ?: "لاگ سرویس گرفته نشد")
                }
            )
        }
    }

    fun act(unit: ServiceUnit, action: ServiceAction) {
        actionSuccess = null
        val pass = password() ?: return
        busyOperation = unit.name to action; failed = false
        status = PersianFormat.loading("${action.label} ${unit.name}…")
        val started = ops.launch("act", "${action.label} ${unit.name}") {
            val result = JschSshClient().exec(
                server, pass, GraphicalActions.actionCommand(unit.name, action)
            )
            busyOperation = null
            result.fold(
                { r ->
                    if (r.exitCode == 0) {
                        actionSuccess = "${action.label} ${PersianFormat.isolate(unit.name)} انجام شد."
                        // D3: the service command exited 0.
                        succeed()
                        status = null
                        load(preserveActionFeedback = true)
                    } else {
                        failed = true
                        status = "انجام نشد (کد خروج ${PersianFormat.digits(r.exitCode)}): " +
                            PersianFormat.isolate(r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) })
                        fail(error = "کد خروج ${r.exitCode}")
                    }
                },
                { e ->
                    failed = true
                    status = "انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "عملیات سرویس انجام نشد")
                }
            )
        }
        blockedByServerLock(context, started)?.let { message ->
            busyOperation = null
            failed = true
            status = message
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Apps, null, tint = Accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("روشن، خاموش و ری‌استارت سرویس‌ها با دکمه؛ بدون دستور.", color = Muted, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { load() }, enabled = !loading && !actionsBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk,
                        disabledContainerColor = Raised, disabledContentColor = Muted
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (services == null) "نمایش سرویس‌ها" else "تازه‌سازی سرویس‌ها", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showLog(null) }, enabled = !loading && !actionsBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = serviceButtonColors
                ) {
                    if (logBusyUnit == "system") {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Article, null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("لاگ کل سیستم", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
            }
            if (logBusyUnit != null) {
                Text(
                    PersianFormat.loading("در حال گرفتن لاگ…"),
                    color = LivingMuted, fontSize = 12.sp
                )
            }
            actionSuccess?.let { Text(it, color = TermText, fontSize = 12.sp) }
            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }

            services?.let { all ->
                val failedCount = all.count { it.isFailed }
                val runningCount = all.count { it.isRunning }
                Text(
                    PersianFormat.mixed("${PersianFormat.digits(all.size)} سرویس · ${PersianFormat.digits(runningCount)} در حال اجرا"),
                    color = if (failedCount > 0) Warn else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("جستجوی سرویس") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو", tint = Muted)
                            }
                        }
                    }
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("all" to "همه", "running" to "در حال اجرا", "failed" to "خراب", "stopped" to "متوقف")
                        .forEach { (id, label) ->
                            FilterChip(
                                selected = filter == id, onClick = { filter = id },
                                label = { Text(label, fontSize = 12.sp) }, colors = chipColors()
                            )
                        }
                }
                val visible = all.filter { unit ->
                    (query.isBlank() || unit.name.contains(query, true) ||
                        unit.description.contains(query, true)) &&
                        when (filter) {
                            "running" -> unit.isRunning
                            "failed" -> unit.isFailed
                            "stopped" -> !unit.isRunning && !unit.isFailed
                            else -> true
                        }
                }
                if (visible.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (all.isEmpty()) "سرویسی برای نمایش نیست."
                            else if (query.isNotBlank()) "سرویسی با این جستجو و فیلتر پیدا نشد."
                            else "سرویسی با این فیلتر نیست.",
                            color = Muted, fontSize = 12.sp
                        )
                        if (all.isNotEmpty() && (query.isNotBlank() || filter != "all")) {
                            TextButton(onClick = { query = ""; filter = "all" }) {
                                Text("نمایش همهٔ سرویس‌ها", color = Accent)
                            }
                        }
                    }
                }
                visible.take(40).forEach { unit ->
                    val color = when {
                        unit.isFailed -> Danger
                        unit.isRunning -> Accent
                        else -> Faint
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised)
                            .border(1.dp, LineSoft, RoundedCornerShape(12.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    PersianFormat.isolate(unit.name), color = TextPrimary,
                                    fontSize = 13.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold, fontFamily = Mono,
                                    softWrap = true
                                )
                                if (unit.description.isNotBlank()) {
                                    Text(
                                        PersianFormat.mixed(unit.description),
                                        color = Faint, fontSize = 12.sp,
                                        lineHeight = 16.sp, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            PanelBadge(unit.stateLabel, color)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val unitAction = if (busyUnit == unit.name) busyAction else null
                            val actionPadding = PaddingValues(horizontal = 4.dp)
                            val stopBlocked = GraphicalActions.isHardBlocked(unit.name, ServiceAction.STOP)
                            val startContentColor = if (actionsBusy) Muted else Accent
                            val stopContentColor = if (actionsBusy || stopBlocked) Muted else Danger
                            if (!unit.isRunning) {
                                OutlinedButton(
                                    onClick = { confirm = unit to ServiceAction.START },
                                    enabled = !actionsBusy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = actionPadding, colors = serviceButtonColors
                                ) {
                                    if (unitAction == ServiceAction.START) {
                                        CircularProgressIndicator(Modifier.size(15.dp), color = startContentColor, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.PlayArrow, "روشن کردن", tint = startContentColor, modifier = Modifier.size(18.dp))
                                    }
                                    Text("روشن", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { confirm = unit to ServiceAction.RESTART },
                                enabled = !actionsBusy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = actionPadding, colors = serviceButtonColors
                            ) {
                                if (unitAction == ServiceAction.RESTART) {
                                    CircularProgressIndicator(Modifier.size(15.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.RestartAlt, "ری‌استارت", tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                                }
                                Text("ری‌استارت", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (unit.isRunning) {
                                OutlinedButton(
                                    onClick = { confirm = unit to ServiceAction.STOP },
                                    enabled = !actionsBusy && !stopBlocked,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = actionPadding, colors = stopButtonColors
                                ) {
                                    if (unitAction == ServiceAction.STOP) {
                                        CircularProgressIndicator(Modifier.size(15.dp), color = stopContentColor, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Stop, "خاموش کردن", tint = stopContentColor, modifier = Modifier.size(18.dp))
                                    }
                                    Text("خاموش", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { showLog(unit) }, enabled = !actionsBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = actionPadding,
                                colors = serviceButtonColors
                            ) {
                                if (logBusyUnit == unit.name) {
                                    CircularProgressIndicator(Modifier.size(15.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Article, "لاگ", tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                                }
                                Text("لاگ", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (unit.isRunning) {
                            GraphicalActions.protectedReason(unit.name, ServiceAction.STOP)?.let { reason ->
                                Text(reason, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }
                if (visible.size > 40) {
                    Text(
                        PersianFormat.mixed("۴۰ سرویس اول نشان داده شد؛ برای بقیه جستجو کن."),
                        color = Faint, fontSize = 12.sp
                    )
                }
            }

        }
    }

    fun closeLog() {
        if (logBusyUnit != null) return
        logTitle = null
        logText = ""
        logFailed = false
        logTarget = null
    }

    logTitle?.let { title ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = TermText,
            onDismissRequest = { closeLog() },
            title = {
                Text(
                    PersianFormat.mixed("لاگ: $title"),
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                when {
                    logBusyUnit != null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = LivingBright, strokeWidth = 2.dp)
                        Text(PersianFormat.loading("در حال گرفتن لاگ…"), color = LivingMuted, fontSize = 12.sp)
                    }
                    logFailed -> Text(
                        logText, color = Danger, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            logText, color = TermText, fontSize = 11.sp, fontFamily = Mono, lineHeight = 16.sp,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                                .clip(AppCardShape).background(TermBg)
                                .border(1.dp, LineSoft, AppCardShape)
                                .verticalScroll(rememberScrollState()).padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                if (logFailed) {
                    TextButton(onClick = { showLog(logTarget, retry = true) }, enabled = logBusyUnit == null) {
                        Text("تلاش دوباره", color = if (logBusyUnit == null) Accent else Muted, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(onClick = { closeLog() }) { Text("بستن لاگ", color = Accent) }
                }
            },
            dismissButton = if (logFailed) {
                {
                    TextButton(onClick = { closeLog() }, enabled = logBusyUnit == null) {
                        Text("بستن لاگ", color = if (logBusyUnit == null) Muted else Faint)
                    }
                }
            } else null
        )
    }

    confirm?.let { (unit, action) ->
        val warning = GraphicalActions.protectedReason(unit.name, action)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirm = null },
            title = { Text("${action.label} سرویس", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "${unit.name} ${action.label} شود؟" +
                            (warning?.let { "\n\n⚠ $it" } ?: "") +
                            if (action == ServiceAction.STOP) "\n\nتا وقتی دوباره روشنش نکنی، کارش متوقف می‌ماند." else ""
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirm = null; act(unit, action) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == ServiceAction.STOP) Danger else Accent,
                        contentColor = if (action == ServiceAction.STOP) Bg else AccentInk
                    )
                ) { Text("انجام بده", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirm = null }) { Text("لغو", color = TextPrimary) }
            }
        )
    }
}
