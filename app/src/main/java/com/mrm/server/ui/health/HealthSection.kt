package com.mrm.server.ui.health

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
import com.mrm.server.DetailRow
import com.mrm.server.LineSoft
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PanelBadge
import com.mrm.server.Raised
import com.mrm.server.SurfaceCard
import com.mrm.server.TermText
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.checkedNowLabel
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.HealthDiagnosis
import com.mrm.server.model.HealthHistoryCodec
import com.mrm.server.model.HealthKeys
import com.mrm.server.model.HealthLatestCodec
import com.mrm.server.model.HealthProbe
import com.mrm.server.model.HealthReport
import com.mrm.server.model.HealthSettingsCodec
import com.mrm.server.model.HealthSeverity
import com.mrm.server.model.HealthSnapshot
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStatus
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

/**
 * Intelligence / alerts stage: real health score and diagnosis for this
 * server from the read-only probe, with history. Background checks and
 * thresholds live in Settings; manual checks here also refresh the
 * alert fingerprints so the worker does not re-notify the same problem.
 */
@Composable
internal fun HealthSection(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    sharedUpdates: Int? = null,
    onBusyChange: (Boolean) -> Unit = {},
    onUpdatesChange: (Int, Long) -> Unit = { _, _ -> },
    onReportChange: (HealthReport?) -> Unit = {}
) {
    var report by remember(server.id) {
        mutableStateOf(HealthLatestCodec.decode(vault.get(HealthKeys.latest(server.id))))
    }
    var history by remember(server.id) {
        mutableStateOf(HealthHistoryCodec.decode(vault.get(HealthKeys.history(server.id))))
    }
    // Phase 2 (CR-01): a health check survives an Activity rebuild.
    val healthKey = "health:" + server.id
    var snapshot by rememberProcessState<HealthSnapshot?>("$healthKey:snapshot") { null }
    var checking by rememberProcessState("$healthKey:checking") { false }
    var status by rememberProcessState<String?>("$healthKey:status") { null }
    var failed by rememberProcessState("$healthKey:failed") { false }
    val ops = rememberOperationHost("health", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = checking) { /* consume while busy */ }
    LaunchedEffect(checking) { onBusyChange(checking) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun check() {
        val password = vault.get(server.id)
        if (password == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        checking = true
        failed = false
        status = PersianFormat.loading("در حال بررسی سلامت سرور…")
        ops.launch("check", "بررسی سلامت سرور", foreground = false) {
            val settings = HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
            val now = System.currentTimeMillis() / 1000
            val started = System.nanoTime()
            val result = JschSshClient().exec(server, password, HealthProbe.command)
            checking = false
            val (snap, rep) = result.fold(
                { r ->
                    val latency = ((System.nanoTime() - started) / 1_000_000 - 700)
                        .coerceAtLeast(0).toInt()
                    val s = HealthProbe.parse(r.stdout, latency)
                    s to HealthDiagnosis.evaluate(s, settings, now)
                },
                { e -> null to HealthDiagnosis.unreachable(e.message, now) }
            )
            snapshot = snap
            report = rep
            onReportChange(rep)
            // Publish to the one shared count home/maintenance read,
            // timestamped by when this check started.
            snap?.updatesAvailable?.let { onUpdatesChange(it, now) }
            history = HealthHistoryCodec.append(
                history, HealthHistoryCodec.recordOf(rep, snap)
            )
            vault.put(HealthKeys.history(server.id), HealthHistoryCodec.encode(history))
            vault.put(HealthKeys.latest(server.id), HealthLatestCodec.encode(rep))
            vault.put(
                HealthKeys.alerts(server.id),
                rep.issues.filter { it.severity != HealthSeverity.INFO }
                    .joinToString(",") { it.fingerprint }
            )
            status = null
            // D3: a parsed snapshot is the real success condition; an
            // unreachable server is a real failure.
            if (snap != null) {
                succeed()
                // R9 (2.2): the health probe reads real server state, so it is a
                // valid recovery path for an UNKNOWN destructive operation.
                ops.clearUnknownForServer()
            } else {
                fail("سرور برای بررسی سلامت پاسخ نداد")
            }
            if (snap != null) {
                onUpdated(
                    server.withStats(snap.stats, checkedNowLabel()).copy(
                        status = if (rep.issues.any { it.severity == HealthSeverity.CRITICAL }) {
                            ServerStatus.WARNING
                        } else ServerStatus.ONLINE
                    )
                )
            } else {
                failed = true
                onUpdated(server.copy(status = ServerStatus.OFFLINE, lastCheckedLabel = checkedNowLabel()))
            }
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "مشکل‌های واقعی همین سرور؛ چیزی که گزارش نشود حدس زده نمی‌شود و پوشش بررسی کمتر می‌شود.",
                color = Muted, fontSize = 12.sp
            )
            OutlinedButton(
                onClick = { check() },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (checking) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = TextPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (report == null) "بررسی سلامت" else "بررسی دوبارهٔ سلامت",
                    color = TextPrimary, fontWeight = FontWeight.Bold
                )
            }
            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }

            val displayReport = report?.let { stored ->
                sharedUpdates?.let { count ->
                    HealthDiagnosis.withUpdateCount(
                        stored, count,
                        HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
                    )
                } ?: stored
            }
            displayReport?.let { rep ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rep.summary, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    val stale = System.currentTimeMillis() / 1000 -
                        rep.checkedAtEpochSeconds > 86_400
                    Text(
                        (if (stale) "این بررسی قدیمی است؛ برای وضعیت فعلی دوباره بررسی کن. " else "") +
                            "پوشش بررسی: ${PersianFormat.percent(rep.coveragePercent)}",
                        color = if (stale) Warn else Muted, fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                if (rep.issues.isEmpty()) {
                    Text("مشکلی پیدا نشد.", color = Accent, fontSize = 13.sp)
                }
                for (issue in rep.issues) {
                    val color = when (issue.severity) {
                        HealthSeverity.CRITICAL -> Danger
                        HealthSeverity.WARNING -> Warn
                        HealthSeverity.INFO -> Muted
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Raised).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                PersianFormat.mixed(issue.title), color = TextPrimary,
                                fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            PanelBadge(
                                when (issue.severity) {
                                    HealthSeverity.CRITICAL -> "جدی"
                                    HealthSeverity.WARNING -> "هشدار"
                                    HealthSeverity.INFO -> "نکته"
                                },
                                color
                            )
                        }
                        Text(PersianFormat.mixed(issue.detail), color = Muted, fontSize = 12.sp)
                        Text(
                            PersianFormat.mixed("راه‌حل: ${issue.recommendation}"),
                            color = color, fontSize = 12.sp
                        )
                    }
                }
            }

            snapshot?.let { snap ->
                DetailRow("سیستم‌عامل", snap.stats.osName ?: "بررسی نشده", ltr = true)
                DetailRow("کرنل", snap.stats.kernel ?: "بررسی نشده", ltr = true)
                DetailRow(
                    "پنل",
                    snap.stats.panel ?: if (snap.stats.panelChecked) "پیدا نشد" else "بررسی نشده",
                    ltr = snap.stats.panel != null
                )
                DetailRow("زمان پاسخ SSH (تقریبی)", PersianFormat.latency(snap.stats.latencyMs))
                val services = snap.panelServices + snap.tunnelServices
                if (services.isNotEmpty()) {
                    Text("وضعیت سرویس‌ها", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    for (service in services) {
                        DetailRow(
                            "${service.kind}: ${service.name}",
                            if (service.state == "active") "فعال" else service.state,
                            ltr = service.state != "active"
                        )
                    }
                }
                (sharedUpdates ?: snap.updatesAvailable)?.let {
                    DetailRow(
                        if (sharedUpdates != null &&
                            sharedUpdates != snap.updatesAvailable
                        ) "بسته در فهرست آپدیت (آخرین شمار مشترک)" else "بسته در فهرست آپدیت",
                        PersianFormat.isolate(PersianFormat.digits(it))
                    )
                }
                if (snap.backupChecked) {
                    val newest = snap.newestBackupEpochSeconds
                    val serverNow = snap.serverEpochSeconds ?: (System.currentTimeMillis() / 1000)
                    DetailRow(
                        "آخرین بکاپ",
                        if (newest == null) "پیدا نشد" else {
                            val days = ((serverNow - newest) / 86_400).toInt()
                            if (days <= 0) "امروز" else PersianFormat.mixed("${PersianFormat.digits(days)} روز پیش")
                        }
                    )
                }
            }

            if (history.isNotEmpty()) {
                Text("تاریخچهٔ سلامت", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                for (record in history.takeLast(5).reversed()) {
                    val cal = java.util.Calendar.getInstance().apply {
                        timeInMillis = record.epochSeconds * 1000
                    }
                    DetailRow(
                        PersianFormat.checkedAt(
                            cal.get(java.util.Calendar.HOUR_OF_DAY),
                            cal.get(java.util.Calendar.MINUTE)
                        ).removePrefix("آخرین بررسی "),
                        PersianFormat.mixed(
                            "${PersianFormat.digits(record.issueCount)} مشکل"
                        )
                    )
                }
            }
        }
    }
}
