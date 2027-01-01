package com.mrm.server.ui.settings

import com.mrm.server.R
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.core.net.toUri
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
import androidx.compose.ui.res.stringResource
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
import com.mrm.server.AppPageHeader
import com.mrm.server.DetailRow
import com.mrm.server.Faint
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.Raised
import com.mrm.server.SurfaceCard
import com.mrm.server.TermText
import com.mrm.server.TextPrimary
import com.mrm.server.ThresholdRow
import com.mrm.server.Warn
import com.mrm.server.chipColors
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
import com.mrm.server.ssh.HostKeyPins
import com.mrm.server.ssh.JschSshClient
import com.mrm.server.ssh.SshResult
import com.mrm.server.ui.security.SecuritySection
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
import com.mrm.server.ui.settings.SettingsScreen
import com.mrm.server.ui.terminal.TerminalScreen
import com.mrm.server.ui.tunnels.TunnelCard
import com.mrm.server.ui.tunnels.TunnelFilter
import com.mrm.server.ui.tunnels.TunnelFilterRow
import com.mrm.server.ui.tunnels.TunnelMetaLine
import com.mrm.server.ui.tunnels.TunnelServerCard
import com.mrm.server.ui.tunnels.TunnelsEmptyState
import com.mrm.server.ui.tunnels.TunnelsHeader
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
internal fun SettingsScreen(
    servers: List<ServerProfile>,
    vault: CredentialVault,
    security: SecuritySettings,
    onSecurityChange: (SecuritySettings) -> Boolean,
    onBack: () -> Unit
) {
    BackHandler(enabled = true) { onBack() }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var settings by remember {
        mutableStateOf(HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS)))
    }
    var status by remember { mutableStateOf<String?>(null) }
    fun notificationsAllowed(): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    var notificationPermissionDenied by remember {
        mutableStateOf(settings.enabled && !notificationsAllowed())
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPermissionDenied = !granted
        status = if (granted) context.getString(R.string.settings_notification_granted) else null
    }
    DisposableEffect(activity, settings.enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val denied = settings.enabled && !notificationsAllowed()
                if (notificationPermissionDenied && !denied && settings.enabled) {
                    status = context.getString(R.string.settings_notification_granted)
                }
                notificationPermissionDenied = denied
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    fun openNotificationSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        )
        for (intent in intents) {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        status = context.getString(R.string.settings_notification_settings_failed)
    }

    fun save(updated: HealthSettings) {
        settings = updated.sanitized()
        vault.put(HealthKeys.SETTINGS, HealthSettingsCodec.encode(settings))
        HealthScheduler.apply(context, settings)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(
            title = stringResource(R.string.settings_title), onBack = onBack,
            backDescription = stringResource(R.string.settings_back_desc)
        )

        SecuritySection(security, onSecurityChange)

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_health_title), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.settings_health_body),
                    color = Muted, fontSize = 12.sp
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = settings.enabled, role = Role.Switch
                    ) { enabled ->
                        save(settings.copy(enabled = enabled))
                        if (enabled && android.os.Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(
                                android.Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                        status = if (enabled) {
                            context.getString(R.string.settings_bg_on)
                        } else context.getString(R.string.settings_bg_off)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.settings_bg_toggle), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                        )
                    )
                }
                if (settings.enabled && notificationPermissionDenied) {
                    Text(
                        stringResource(R.string.settings_no_permission_hint),
                        color = Warn, fontSize = 12.sp
                    )
                    OutlinedButton(
                        onClick = { openNotificationSettings() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Default.Notifications, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_open_notification_settings), color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                Text(stringResource(R.string.settings_interval_question), color = Muted, fontSize = 12.sp)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (minutes in listOf(15, 30, 60, 180)) {
                        FilterChip(
                            selected = settings.intervalMinutes == minutes,
                            onClick = { save(settings.copy(intervalMinutes = minutes)) },
                            label = {
                                Text(
                                    PersianFormat.mixed(
                                        if (minutes < 60) stringResource(
                                            R.string.settings_interval_minutes,
                                            PersianFormat.digits(minutes)
                                        ) else stringResource(
                                            R.string.settings_interval_hours,
                                            PersianFormat.digits(minutes / 60)
                                        )
                                    )
                                )
                            },
                            colors = chipColors()
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = settings.notifyRecovery, role = Role.Switch
                    ) { save(settings.copy(notifyRecovery = it)) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.settings_alert_recovered), color = TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.notifyRecovery,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                        )
                    )
                }
                OutlinedButton(
                    onClick = {
                        HealthScheduler.checkNow(context)
                        status = context.getString(R.string.settings_health_queued)
                    },
                    enabled = servers.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextPrimary, disabledContentColor = Muted
                    )
                ) {
                    Text(stringResource(R.string.settings_health_all_now), color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
                if (servers.isEmpty()) {
                    Text(stringResource(R.string.settings_health_needs_server), color = Muted, fontSize = 12.sp)
                }
                status?.let { Text(it, color = TermText, fontSize = 12.sp) }
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.settings_android_limit)
                    ),
                    color = Warn, fontSize = 12.sp
                )
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_thresholds_title), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                ThresholdRow(
                    stringResource(R.string.settings_cpu), PersianFormat.percent(settings.cpuWarnPercent),
                    canDecrease = settings.cpuWarnPercent > 50, canIncrease = settings.cpuWarnPercent < 99
                ) { delta ->
                    save(settings.copy(cpuWarnPercent = settings.cpuWarnPercent + delta * 5))
                }
                ThresholdRow(
                    stringResource(R.string.settings_ram), PersianFormat.percent(settings.ramWarnPercent),
                    canDecrease = settings.ramWarnPercent > 50, canIncrease = settings.ramWarnPercent < 99
                ) { delta ->
                    save(settings.copy(ramWarnPercent = settings.ramWarnPercent + delta * 5))
                }
                ThresholdRow(
                    stringResource(R.string.settings_disk), PersianFormat.percent(settings.diskWarnPercent),
                    canDecrease = settings.diskWarnPercent > 50, canIncrease = settings.diskWarnPercent < 99
                ) { delta ->
                    save(settings.copy(diskWarnPercent = settings.diskWarnPercent + delta * 5))
                }
                ThresholdRow(
                    stringResource(R.string.settings_backup_age),
                    stringResource(R.string.settings_days, PersianFormat.digits(settings.backupMaxAgeDays)),
                    canDecrease = settings.backupMaxAgeDays > 1, canIncrease = settings.backupMaxAgeDays < 90
                ) { delta ->
                    save(settings.copy(backupMaxAgeDays = settings.backupMaxAgeDays + delta))
                }
                ThresholdRow(
                    stringResource(R.string.settings_updates_count),
                    PersianFormat.isolate(PersianFormat.digits(settings.updatesWarnCount)),
                    canDecrease = settings.updatesWarnCount > 1, canIncrease = settings.updatesWarnCount < 500
                ) { delta ->
                    save(settings.copy(updatesWarnCount = settings.updatesWarnCount + delta * 5))
                }
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.settings_ranges_hint)
                    ),
                    color = Faint, fontSize = 12.sp
                )
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.settings_threshold_note)
                    ),
                    color = Faint, fontSize = 12.sp
                )
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_about), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val versionName = remember {
                    runCatching {
                        context.packageManager
                            .getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: context.getString(R.string.settings_unknown)
                }
                DetailRow(stringResource(R.string.settings_version), versionName, ltr = true)
                DetailRow(stringResource(R.string.settings_font), stringResource(R.string.settings_font_value))
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_history_title), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (servers.isEmpty()) {
                    Text(stringResource(R.string.settings_no_server), color = Muted, fontSize = 12.sp)
                }
                for (server in servers) {
                    val records = HealthHistoryCodec.decode(
                        vault.get(HealthKeys.history(server.id))
                    )
                    val storedLatest = HealthLatestCodec.decode(
                        vault.get(HealthKeys.latest(server.id))
                    )
                    val latest = storedLatest?.let { report ->
                        UpdateCountCodec.decode(
                            vault.get(UpdateCountKeys.vaultId(server.id))
                        )?.count?.let { count ->
                            HealthDiagnosis.withUpdateCount(report, count, settings)
                        } ?: report
                    }
                    DetailRow(
                        server.name,
                        if (latest == null) stringResource(R.string.settings_not_checked) else
                            PersianFormat.mixed(
                                stringResource(
                                    R.string.settings_history_summary,
                                    PersianFormat.digits(latest.issues.count { it.severity != HealthSeverity.INFO }),
                                    PersianFormat.digits(records.size)
                                )
                            )
                    )
                }
            }
        }
    }
}
