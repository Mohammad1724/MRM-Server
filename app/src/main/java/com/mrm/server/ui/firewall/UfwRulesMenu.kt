package com.mrm.server.ui.firewall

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
import com.mrm.server.Field
import com.mrm.server.LineSoft
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.SuccessGreen
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.UpdateUnifiedRow
import com.mrm.server.Warn
import com.mrm.server.chipColors
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.FirewallActionConfig
import com.mrm.server.model.MaintenanceState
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
import com.mrm.server.ui.firewall.UfwRulesMenu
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
 * UFW rule manager: the real rules from the probe, delete with
 * the protected SSH/panel guard, and open/close one port. A
 * protected rule shows why it cannot be deleted instead of a
 * dead button; nothing non-tappable looks tappable.
 */
@Composable
internal fun UfwRulesMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var portText by rememberSaveable { mutableStateOf("") }
    var protocol by rememberSaveable { mutableStateOf("tcp") }
    val port = FirewallActionConfig.parsePort(portText)
    val protectedPorts = state?.protectedFirewallPorts.orEmpty()
    val isProtected = port != null && port in protectedPorts
    val alreadyAllowed = port != null && state?.ufwRules?.any {
        it.action == "ALLOW" && it.port == port && it.protocol == protocol &&
            it.direction == "IN" && it.from == "Anywhere" && !it.ipv6
    } == true
    val alreadyDenied = port != null && state?.ufwRules?.any {
        it.action == "DENY" && it.port == port && it.protocol == protocol &&
            it.direction == "IN" && it.from == "Anywhere" && !it.ipv6
    } == true
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "مدیر قانون‌های UFW",
            subtitle = when {
                checking -> "در حال خواندن قانون‌های واقعی…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.ufwInstalled == false -> "UFW نصب نیست"
                else -> "${PersianFormat.digits(state.ufwRules.size)} قانون" +
                    (state.ufwDefaultIncoming?.let {
                        "؛ ورودی پیش‌فرض: $it"
                    } ?: "") +
                    if (state.ufwActive == true) "؛ فایروال روشن است"
                    else "؛ فایروال خاموش است"
            },
            icon = Icons.Default.Rule,
            iconTone = if (state?.ufwActive == true) SuccessGreen else null,
            warning = state?.ufwInstalled == false,
            info = "قانون‌های واقعی UFW از سرور خوانده می‌شوند. " +
                "پورت SSH و پورت شناخته‌شدهٔ پنل که واقعاً شنونده " +
                "یا منتشرشده است محافظت می‌شود و بسته یا بی‌اجازه " +
                "نمی‌شود. حذف، درست قبل از اجرا با قانون فعلی " +
                "سرور تطبیق داده می‌شود. پورت منتشرشدهٔ Docker از " +
                "UFW رد می‌شود و قانون UFW به‌تنهایی جلویش را " +
                "نمی‌گیرد؛ کنارش برچسب Docker می‌نشیند.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state == null || state.ufwRules.isEmpty()) {
                    Text(
                        if (state?.ufwInstalled == false) {
                            "UFW نصب نیست؛ اول فایروال را روشن کن."
                        } else "قانونی از سرور خوانده نشد.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else {
                    state.ufwRules.forEach { rule ->
                        val ruleProtected = rule.action in setOf("ALLOW", "LIMIT") &&
                            rule.guardedPorts.any { it in protectedPorts }
                        val ruleDocker = rule.guardedPorts.any {
                            it in (state?.dockerPublishedPorts ?: emptySet())
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    PersianFormat.mixed(
                                        (if (rule.number > 0) {
                                            "${PersianFormat.digits(rule.number)}. "
                                        } else "") + rule.summary +
                                            if (ruleProtected) "؛ محافظت‌شده" else ""
                                    ),
                                    color = TextPrimary, fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides LayoutDirection.Ltr
                                ) {
                                    Text(
                                        rule.raw, color = Muted,
                                        fontSize = 12.sp, lineHeight = 16.sp,
                                        textAlign = TextAlign.Start
                                    )
                                }
                            }
                            if (ruleProtected) {
                                Text(
                                    if (ruleDocker) "Docker" else "SSH/پنل",
                                    color = SuccessGreen,
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        FirewallActionConfig.selectedRule = rule
                                        onTask(MaintenanceTask.UFW_RULE_DELETE)
                                    },
                                    enabled = !dimmed,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("حذف", color = Danger, fontSize = 12.sp)
                                }
                            }
                        }
                        HorizontalDivider(color = LineSoft)
                    }
                }
                Field(
                    label = "پورت",
                    value = portText,
                    placeholder = "مثلاً 2097",
                    supporting = "پورت SSH و پنل محافظت‌شده بسته نمی‌شود",
                    error = if (portText.isNotBlank() && port == null) {
                        "پورت باید بین ۱ تا ۶۵۵۳۵ باشد"
                    } else null,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { portText = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        protocol == "tcp",
                        { protocol = "tcp" },
                        { Text("TCP") },
                        colors = chipColors()
                    )
                    FilterChip(
                        protocol == "udp",
                        { protocol = "udp" },
                        { Text("UDP") },
                        colors = chipColors()
                    )
                }
                if (isProtected) {
                    Text(
                        "این پورت محافظت‌شده است (SSH یا پنلِ در حال شنود یا منتشرشده) و بسته نمی‌شود.",
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else if (alreadyAllowed || alreadyDenied) {
                    Text(
                        if (alreadyAllowed) {
                            "این پورت همین حالا باز است."
                        } else "این پورت همین حالا بسته است.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else if (port != null && state?.listeningTcpPorts?.contains(port) == true) {
                    Text(
                        "این پورت همین حالا روی سرور شنونده است؛ بستنش کاربران همان سرویس را قطع می‌کند.",
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            FirewallActionConfig.rulePort = port
                            FirewallActionConfig.ruleProtocol = protocol
                            onTask(MaintenanceTask.UFW_RULE_ALLOW)
                        },
                        enabled = !dimmed && port != null && !alreadyAllowed &&
                            state?.ufwInstalled == true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("باز کردن پورت", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            FirewallActionConfig.rulePort = port
                            FirewallActionConfig.ruleProtocol = protocol
                            onTask(MaintenanceTask.UFW_RULE_DENY)
                        },
                        enabled = !dimmed && port != null && !isProtected &&
                            !alreadyDenied && state?.ufwInstalled == true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("بستن پورت", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
