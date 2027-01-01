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
import com.mrm.server.Danger
import com.mrm.server.DangerLine
import com.mrm.server.LivingLine
import com.mrm.server.LivingRaised
import com.mrm.server.Muted
import com.mrm.server.PanelBadge
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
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
 * Shared shell of the update and mirror operation-result cards
 * (page «آپدیت و آپگرید»): header with elapsed badge, radar,
 * task-specific summary, failure reason, retry and the folded raw
 * log. The two cards below only supply their titles, phase label,
 * summary block and log command label.
 */
@Composable
internal fun OperationCardShell(
    task: MaintenanceTask,
    result: MaintenanceOperationResult?,
    running: Boolean,
    checking: Boolean,
    elapsed: Long,
    log: String,
    status: String?,
    failed: Boolean,
    startedAt: Long,
    onRetry: (() -> Unit)?,
    runningTitle: String,
    runningSubtitle: String?,
    doneSubtitle: String?,
    phaseLabel: String,
    logCommand: String?,
    summary: @Composable (MaintenanceOperationResult) -> Unit
) {
    var logExpanded by remember(task, startedAt) { mutableStateOf(false) }
    val unknown = result?.unknown == true
    val tone = when {
        unknown -> Warn
        failed || result?.succeeded == false -> Danger
        else -> Accent
    }
    val title = when {
        checking -> "در حال بررسی نتیجه"
        running -> runningTitle
        result != null -> MaintenanceFeedback.updateResultTitle(task, result, log)
        else -> task.label
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(
                1.dp,
                if (tone == Danger) DangerLine
                else if (tone == Warn) MrmAppColors.WarningLine
                else LivingLine,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (running || checking) CircularProgressIndicator(
                Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp
            ) else Icon(
                if (tone == Accent) Icons.Default.CheckCircle
                else Icons.Default.Warning,
                if (tone == Accent) null else "هشدار",
                tint = tone, modifier = Modifier.size(24.dp)
            )
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title, color = TextPrimary, fontSize = 15.sp,
                    lineHeight = 22.sp, fontWeight = FontWeight.SemiBold
                )
                val subtitle = when {
                    checking -> "نتیجه روی سرور بررسی می‌شود."
                    running -> runningSubtitle
                    else -> doneSubtitle
                }
                if (subtitle != null) Text(
                    subtitle, color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            PanelBadge(
                PersianFormat.mixed(
                    "${if (running || checking) "زمان سپری‌شده" else "مدت اجرا"}: " +
                        PersianFormat.digits(
                            MaintenanceFeedback.elapsedLabel(elapsed)
                        )
                ),
                Muted
            )
        }
        if (running || checking || log.isNotBlank()) {
            key(task, startedAt) {
                UpdateRadarCard(
                    radar = MaintenanceFeedback.radar(
                        task = task, log = log,
                        finished = !running && !checking && result != null,
                        failed = failed || result?.succeeded == false
                    ),
                    running = running || checking,
                    phaseLabel = phaseLabel,
                    elapsedLabel = MaintenanceFeedback.elapsedLabel(elapsed),
                    failed = failed || result?.succeeded == false
                )
            }
        }
        result?.let { done ->
            summary(done)
            done.exitCode?.let {
                Text(PersianFormat.exitCode(it), color = Danger, fontSize = 12.sp)
            }
        }
        if (failed && status != null) Text(
            PersianFormat.mixed("علت: $status"),
            color = if (unknown) Warn else Danger,
            fontSize = 12.sp, lineHeight = 17.sp
        )
        if (!running && !checking &&
            (failed || result?.succeeded == false) && onRetry != null
        ) {
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentButton, contentColor = AccentInk
                )
            ) {
                Text("تلاش دوباره", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (log.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("خروجی دستور", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = { logExpanded = !logExpanded },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        if (logExpanded) "جمع‌کردن" else "نمایش",
                        color = Muted, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        if (logExpanded) Icons.Default.ExpandLess
                        else Icons.Default.ExpandMore,
                        null, tint = Muted, modifier = Modifier.size(17.dp)
                    )
                }
            }
            if (logExpanded) {
                RawLogTerminal(
                    log = log,
                    command = logCommand,
                    running = running || checking
                )
            }
        }
    }
}
