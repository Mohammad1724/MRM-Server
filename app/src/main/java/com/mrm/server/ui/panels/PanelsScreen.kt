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
import com.mrm.server.CatalogSearch
import com.mrm.server.PanelDetail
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
import com.mrm.server.panelIcon
import com.mrm.server.panelTypeLabel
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
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
import com.mrm.server.ui.panels.PanelsScreen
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

@Composable
internal fun PanelsScreen(
    servers: List<ServerProfile>,
    initialServer: ServerProfile?,
    vault: CredentialVault,
    onSelectServer: (ServerProfile) -> Unit,
    onAddServer: () -> Unit,
    onServerUpdated: (ServerProfile) -> Unit
) {
    var serverId by remember(initialServer?.id, servers.size) {
        mutableStateOf(initialServer?.id ?: servers.firstOrNull()?.id)
    }
    val server = servers.firstOrNull { it.id == serverId } ?: servers.firstOrNull()
    // Accordion: exactly one panel expanded; the installed one starts open.
    var openPanelId by remember(server?.id) {
        mutableStateOf(PanelCatalog.byDetectedName(server?.panel)?.id)
    }
    var wizardPanelId by remember(server?.id) { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember(server?.id) { mutableStateOf(PanelFilter.ALL) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        PanelsHeader(
            panelCount = PanelCatalog.all.size,
            installedName = server?.panel
        )
        if (server == null) {
            PanelsEmptyState(
                title = "اول یک سرور اضافه کن",
                message = "پنل روی سرور نصب می‌شود؛ بدون سرور چیزی برای نصب نیست.",
                actionText = "افزودن سرور",
                onAction = onAddServer
            )
            return@Column
        }
        if (servers.size > 1) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                servers.forEach { candidate ->
                    FilterChip(
                        selected = candidate.id == server.id,
                        onClick = {
                            serverId = candidate.id
                            onSelectServer(candidate)
                            openPanelId = null
                            wizardPanelId = null
                        },
                        label = { Text(PersianFormat.isolate(candidate.name), fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget),
                        colors = chipColors()
                    )
                }
            }
        }
        PanelServerCard(
            serverName = server.name,
            hostLabel = "${server.host}:${server.port}",
            statusLabel = when (server.status) {
                ServerStatus.ONLINE -> "آنلاین"
                ServerStatus.WARNING -> "هشدار"
                ServerStatus.OFFLINE -> "آفلاین"
                ServerStatus.UNKNOWN -> "بررسی نشده"
            },
            status = when (server.status) {
                ServerStatus.ONLINE -> MrmStatus.Success
                ServerStatus.WARNING -> MrmStatus.Warning
                ServerStatus.OFFLINE -> MrmStatus.Error
                ServerStatus.UNKNOWN -> MrmStatus.Neutral
            },
        )

        when (wizardPanelId) {
            "pasarguard" -> {
                PasarGuardWizard(
                    server = server,
                    vault = vault,
                    onClose = { wizardPanelId = null },
                    onInstalled = { updated -> onServerUpdated(updated) }
                )
                return@Column
            }
            "3x-ui" -> {
                ThreeXUiWizard(
                    server = server,
                    vault = vault,
                    onClose = { wizardPanelId = null },
                    onInstalled = { updated -> onServerUpdated(updated) }
                )
                return@Column
            }
            else -> {
                val wizardPanel = wizardPanelId?.let { PanelCatalog.byId(it) }
                if (wizardPanel != null && wizardPanel.id in GenericPanelInstall.supportedIds) {
                    GenericPanelWizard(
                        panel = wizardPanel,
                        server = server,
                        vault = vault,
                        onClose = { wizardPanelId = null },
                        onInstalled = { updated -> onServerUpdated(updated) }
                    )
                    return@Column
                }
            }
        }

        val searchTerm = query.trim()
        val searchedPanels = PanelCatalog.all.filter { panel ->
            searchTerm.isEmpty() || panel.name.contains(searchTerm, ignoreCase = true) ||
                panel.description.contains(searchTerm, ignoreCase = true)
        }
        fun isDetected(panel: PanelInfo): Boolean =
            server.panel?.equals(panel.name, ignoreCase = true) == true
        val visiblePanels = searchedPanels.filter { panel ->
            when (filter) {
                PanelFilter.ALL -> true
                PanelFilter.INSTALLED -> isDetected(panel)
                PanelFilter.INSTALLABLE ->
                    panel.availability == PanelAvailability.FULL_INSTALL && !isDetected(panel)
            }
        }
        CatalogSearch(
            query = query, label = "جستجوی پنل", emptyMessage = "پنلی با این جستجو پیدا نشد.",
            hasResults = searchedPanels.isNotEmpty(), onQueryChange = { query = it }
        )
        PanelFilterRow(
            selected = filter,
            installedCount = PanelCatalog.all.count { isDetected(it) },
            onSelect = { filter = it }
        )
        if (visiblePanels.isEmpty() && searchedPanels.isNotEmpty()) {
            PanelsEmptyState(
                title = when (filter) {
                    PanelFilter.INSTALLED -> "پنل نصب‌شده‌ای پیدا نشد"
                    PanelFilter.INSTALLABLE -> "پنل قابل نصبی پیدا نشد"
                    PanelFilter.ALL -> "پنلی پیدا نشد"
                },
                message = if (filter == PanelFilter.INSTALLED && !server.panelChecked) {
                    "پنل این سرور هنوز بررسی نشده است؛ از داشبورد سرور را تازه‌سازی کن."
                } else {
                    "فیلتر دیگری را انتخاب کن تا بقیهٔ پنل‌ها دیده شوند."
                },
                actionText = "نمایش همهٔ پنل‌ها",
                onAction = { filter = PanelFilter.ALL }
            )
        }
        if (visiblePanels.isNotEmpty()) MrmListCard {
        visiblePanels.forEachIndexed { panelIndex, panel ->
            val detected = isDetected(panel)
            val open = openPanelId == panel.id
            // Honest install state: detected by the real probe, not
            // installed only when the probe actually ran, otherwise
            // unknown — never guessed.
            val badgeText: String
            val badgeStatus: MrmStatus
            when {
                detected -> {
                    badgeText = "نصب است"
                    badgeStatus = MrmStatus.Success
                }
                !server.panelChecked -> {
                    badgeText = "بررسی نشده"
                    badgeStatus = MrmStatus.Warning
                }
                panel.availability == PanelAvailability.MANAGE_ONLY -> {
                    badgeText = "نصب تازه نمی‌شود"
                    badgeStatus = MrmStatus.Warning
                }
                else -> {
                    badgeText = "نصب نیست"
                    badgeStatus = MrmStatus.Neutral
                }
            }
            PanelCard(
                icon = panelIcon(panel.id),
                name = panel.name,
                typeLabel = if (detected) "روی این سرور فعال است"
                else panelTypeLabel(panel.id),
                badgeText = badgeText,
                badgeStatus = badgeStatus,
                installed = detected,
                open = open,
                onToggle = { openPanelId = if (open) null else panel.id },
                showDivider = panelIndex != visiblePanels.lastIndex
            ) {
                // Description only when expanded, with Latin/digit
                // tokens isolated (۸۰۰۰ / ۲۰۹۵ / ۲۲٫۰۴ reversed raw).
                Text(
                    PersianFormat.mixed(panel.description),
                    color = MrmColors.SecondaryText, fontSize = 13.sp, lineHeight = 21.sp
                )
                PanelMetaLine(panel.panelPort, panel.minRamGb, panel.minDiskGb)
                PanelDetail(
                    panel = panel,
                    server = server,
                    vault = vault,
                    detected = detected,
                    onStartWizard = { wizardPanelId = panel.id }
                )
            }
        }
        }
    }
}
