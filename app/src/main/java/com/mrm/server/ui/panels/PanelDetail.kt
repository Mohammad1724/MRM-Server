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
import com.mrm.server.Faint
import com.mrm.server.LineSoft
import com.mrm.server.Muted
import com.mrm.server.PrecheckResult
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.PanelAvailability
import com.mrm.server.model.PanelInfo
import com.mrm.server.model.PanelPrecheck
import com.mrm.server.model.PanelPrecheckProbe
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

@Composable
internal fun PanelDetail(
    panel: PanelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    detected: Boolean,
    onStartWizard: () -> Unit
) {
    // Phase 2 (CR-01): the precheck result survives a rebuild.
    val detailKey = "panel-detail:" + server.id + ":" + panel.id
    var checking by rememberProcessState("$detailKey:checking") { false }
    var precheck by rememberProcessState<PanelPrecheck?>("$detailKey:precheck") { null }
    var error by rememberProcessState<String?>("$detailKey:error") { null }
    var copied by remember(panel.id) { mutableStateOf(false) }
    var showCommand by remember(panel.id) { mutableStateOf(false) }
    val ops = rememberOperationHost("panel-precheck", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = checking) { /* consume while busy */ }
    val clipboard = LocalClipboardManager.current

    fun runPrecheck() {
        if (checking) return
        val password = vault.get(server.id)
        if (password == null) {
            error = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        checking = true
        error = null
        ops.launch("precheck", "پیش‌بررسی پنل", foreground = false) {
            val result = JschSshClient().exec(server, password, PanelPrecheckProbe.command)
            checking = false
            result.fold(
                {
                    precheck = PanelPrecheckProbe.parse(it.stdout)
                    succeed()
                },
                {
                    error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                        (it.message ?: it.javaClass.simpleName)
                    fail(it.message ?: "پیش‌بررسی انجام نشد")
                }
            )
        }
    }

    // Installed PasarGuard: real management actions instead of the
    // install precheck / official command block.
    if (panel.id == "pasarguard" && detected) {
        PasarGuardManageActions(server = server, vault = vault)
        return
    }
    if (detected) {
        Text(
            PersianFormat.mixed("${panel.name} روی این سرور نصب است؛ نصب دوباره انجام نمی‌شود."),
            color = Accent, fontSize = 12.sp
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (panel.availability == PanelAvailability.MANAGE_ONLY) {
            Text(
                PersianFormat.mixed(
                    if (detected) "این پنل روی سرور هست. نصب تازه‌اش را انجام نمی‌دهیم؛ برای ادامه، مهاجرت به PasarGuard مسیر درست است."
                    else "نصب تازهٔ این پنل را انجام نمی‌دهیم؛ پروژه‌اش نگهداری نمی‌شود. PasarGuard جایگزین زنده‌اش است."
                ),
                color = Warn, fontSize = 12.sp
            )
        }
        SecondaryButton(
            text = if (checking) PersianFormat.loading("در حال پیش‌بررسی…")
            else "پیش‌بررسی سرور",
            onClick = { runPrecheck() },
            enabled = !checking,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { message ->
            ErrorState(
                title = "پیش‌بررسی انجام نشد",
                message = message,
                onRetry = { runPrecheck() }
            )
        }
        precheck?.let { PrecheckResult(panel, it) }

        panel.officialCommand?.let { command ->
            // The raw command is reference material, not the main action:
            // keep it collapsed so it cannot eat half the screen, and cap
            // its height with its own scroll when shown.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable { showCommand = !showCommand },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "دستور رسمی نصب", color = Muted,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (showCommand) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    if (showCommand) "پنهان کردن دستور" else "نمایش دستور",
                    tint = Muted, modifier = Modifier.size(20.dp)
                )
            }
            if (showCommand) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        command,
                        color = TermText, fontSize = 12.sp, lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
                SecondaryButton(
                    text = if (copied) "کپی شد" else "کپی دستور",
                    onClick = {
                        clipboard.setText(AnnotatedString(command))
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (panel.availability == PanelAvailability.FULL_INSTALL) {
            if (!detected) {
                PrimaryButton(
                    text = PersianFormat.mixed("شروع نصب ${panel.name}"),
                    onClick = onStartWizard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (panel.availability == PanelAvailability.PREVIEW_ONLY) {
            Text(
                "نصب خودکار این پنل هنوز داخل اپ نیست؛ فعلاً پیش‌بررسی و دستور رسمی را داری و می‌توانی در ترمینال اجراش کنی.",
                color = Faint, fontSize = 12.sp
            )
        }
    }
}
