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
import com.mrm.server.LineSoft
import com.mrm.server.OptimizeSection
import com.mrm.server.OptimizeTaskRow
import com.mrm.server.SuccessGreen
import com.mrm.server.SurfaceCard
import com.mrm.server.UpdateUnifiedRow
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.MaintenanceTask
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
import com.mrm.server.ui.firewall.FirewallActions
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
 * Firewall stage 1 (1.4.56): same flat row language as the
 * optimize page. Real status lives inside each action row, the
 * small «!» help sits beside titles, good status is green, the
 * running operation is a row inside the first card and
 * «بررسی دوباره وضعیت» is always at the bottom. Docker UFW
 * bypass closing and IP whitelisting are not built here.
 */
@Composable
internal fun FirewallActions(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    enabled: Boolean,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {},
    onTask: (MaintenanceTask) -> Unit = {},
    onRetry: () -> Unit = {}
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OptimizeSection("فایروال UFW") {
            operationTask?.let { op ->
                UpdateUnifiedRow(
                    title = when {
                        operationRunning -> "در حال انجام: ${op.label}…"
                        operationSucceeded == true -> "تمام شد: ${op.label}"
                        operationSucceeded == false -> "ناموفق: ${op.label}"
                        else -> "نتیجه هنوز تأیید نشده: ${op.label}"
                    },
                    subtitle = if (operationRunning) {
                        "برای دیدن روند زنده بزن"
                    } else "برای دیدن نتیجه بزن",
                    icon = taskIcon(op),
                    iconTone = when {
                        operationRunning -> Warn
                        operationSucceeded == true -> SuccessGreen
                        operationSucceeded == false -> Danger
                        else -> Warn
                    },
                    onClick = onViewOperation
                )
                HorizontalDivider(color = LineSoft)
            }
            OptimizeTaskRow(
                MaintenanceTask.UFW, state, checking, failed, enabled, onTask,
                info = "روشن‌کردن فایروال اول پورت SSH و پورت‌های " +
                    "شنوندهٔ بیرونی فعلی را اجازه می‌دهد و بعد پیش‌فرض " +
                    "ورودی را می‌بندد تا پنل و تانل قطع نشوند. سرویس " +
                    "فقط محلی باز نمی‌شود. خاموش‌کردن، قانون‌ها را نگه می‌دارد.",
                warning = state?.ufwActive == false,
                good = state?.ufwActive == true
            )
            HorizontalDivider(color = LineSoft)
            UfwRulesMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.SSH_RATE_LIMIT, state, checking, failed,
                enabled, onTask,
                info = "قانون limit روی پورت واقعی SSH می‌نشیند: " +
                    "۶ اتصال تازه یا بیشتر از یک IP در ۳۰ ثانیه، " +
                    "اتصال بعدی را موقتاً رد می‌کند. اجازهٔ SSH " +
                    "پایین‌تر می‌ماند تا برگشت قفل نکند.",
                warning = state?.ufwInstalled == false,
                good = state?.sshRateLimited == true
            )
        }
        OptimizeSection("Fail2Ban") {
            OptimizeTaskRow(
                MaintenanceTask.FAIL2BAN, state, checking, failed, enabled, onTask,
                info = "۵ ورود ناموفق SSH در ۱۰ دقیقه، یک ساعت " +
                    "مسدود می‌شود. تنظیم اپ فایل جداست و jail.local " +
                    "دستی تو بازنویسی نمی‌شود؛ فعال بودن jail بعد از " +
                    "ری‌لود از خود Fail2Ban تأیید می‌شود.",
                warning = state?.fail2banActive == false,
                good = state?.fail2banActive == true &&
                    state.mrmFail2banApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.FAIL2BAN_RECIDIVE, state, checking, failed,
                enabled, onTask,
                info = "IPای که در یک روز چند بار مسدود شود، یک " +
                    "هفته مسدود می‌شود. اگر recidive دستی خودت فعال " +
                    "باشد دست نمی‌خورد و از اینجا خاموش نمی‌شود.",
                warning = state?.recidiveActive == true &&
                    state.mrmRecidiveApplied != true,
                good = state?.recidiveActive == true &&
                    state.mrmRecidiveApplied == true
            )
            HorizontalDivider(color = LineSoft)
            Fail2banBannedMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
            HorizontalDivider(color = LineSoft)
            Fail2banIgnoreMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        OptimizeSection("هشدار ورود") {
            SshLoginAlertMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
            UpdateUnifiedRow(
                title = "بررسی دوباره وضعیت",
                subtitle = if (checking) {
                    "در حال بررسی وضعیت فایروال…"
                } else "قانون‌ها، مسدودها و وضعیت فایروال از سرور تازه خوانده می‌شود",
                icon = Icons.Default.Refresh,
                enabled = enabled && !checking,
                dimmed = !enabled || checking,
                onClick = onRetry
            )
        }
    }
}
