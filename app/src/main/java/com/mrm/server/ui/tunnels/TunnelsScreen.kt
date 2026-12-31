package com.mrm.server.ui.tunnels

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
import com.mrm.server.TunnelManageActions
import com.mrm.server.TunnelWizard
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
import com.mrm.server.tunnelIcon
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
internal fun TunnelsScreen(
    servers: List<ServerProfile>,
    initialServer: ServerProfile?,
    vault: CredentialVault,
    onSelectServer: (ServerProfile) -> Unit,
    onAddServer: () -> Unit
) {
    var serverId by remember(initialServer?.id, servers.size) {
        mutableStateOf(initialServer?.id ?: servers.firstOrNull()?.id)
    }
    val server = servers.firstOrNull { it.id == serverId } ?: servers.firstOrNull()
    var openTunnelId by remember(server?.id) { mutableStateOf<String?>(null) }
    var wizardTunnelId by remember(server?.id) { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember(server?.id) { mutableStateOf(TunnelFilter.ALL) }
    var precheck by remember(server?.id) { mutableStateOf<TunnelPrecheck?>(null) }
    var precheckChecking by remember(server?.id) { mutableStateOf(server != null) }
    var precheckError by remember(server?.id) { mutableStateOf<String?>(null) }
    var precheckRequest by remember(server?.id) { mutableStateOf(0) }

    LaunchedEffect(server?.id, precheckRequest) {
        val current = server ?: return@LaunchedEffect
        precheckChecking = true
        precheckError = null
        val password = vault.get(current.id)
        if (password == null) {
            precheckChecking = false
            precheckError = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return@LaunchedEffect
        }
        val result = JschSshClient().exec(current, password, TunnelPrecheckProbe.command)
        precheckChecking = false
        result.fold(
            { response ->
                val parsed = TunnelPrecheckProbe.parse(response.stdout)
                val complete = response.exitCode == 0 &&
                    response.stdout.lineSequence().any { it.trim().startsWith("units=") }
                when {
                    !complete || parsed.systemdAvailable == null ->
                        precheckError = "بررسی تانل‌ها ناموفق بود؛ اتصال و دسترسی سرور را بررسی کن و دوباره تلاش کن."
                    parsed.systemdAvailable == false ->
                        precheckError = PersianFormat.mixed("systemd روی سرور پیدا نشد؛ وضعیت نصب تانل‌ها قابل بررسی نیست.")
                    else -> precheck = parsed
                }
            },
            { precheckError = "بررسی تانل‌ها ناموفق بود؛ اتصال و دسترسی سرور را بررسی کن و دوباره تلاش کن." }
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        TunnelsHeader(
            tunnelCount = TunnelCatalog.all.size,
            installedCount = precheck?.let { probe ->
                TunnelCatalog.all.count { TunnelInstall.isInstalled(it, probe.installedUnits) }
            }
        )
        if (server == null) {
            TunnelsEmptyState(
                title = "اول یک سرور اضافه کن",
                message = "تانل روی سرور نصب می‌شود؛ بدون سرور چیزی برای نصب نیست.",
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
                            openTunnelId = null
                            wizardTunnelId = null
                        },
                        label = { Text(PersianFormat.isolate(candidate.name), fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget),
                        colors = chipColors()
                    )
                }
            }
        }
        TunnelServerCard(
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

        val wizardTunnel = wizardTunnelId?.let { TunnelCatalog.byId(it) }
        if (wizardTunnel != null) {
            TunnelWizard(
                tunnel = wizardTunnel,
                server = server,
                vault = vault,
                onClose = {
                    wizardTunnelId = null
                    precheckRequest++
                }
            )
            return@Column
        }

        if (precheckChecking && precheck == null) {
            PremiumCard(Modifier.fillMaxWidth()) {
                LoadingState(
                    PersianFormat.loading("در حال بررسی تانل‌های نصب‌شده…") +
                        " وضعیت نصب هنوز تأیید نشده است."
                )
            }
        } else if (precheckError != null && !precheckChecking) {
            ErrorState(
                title = "بررسی تانل‌ها ناموفق بود",
                message = precheckError.orEmpty() + if (precheck != null) {
                    " وضعیت نصب قبلی نمایش داده می‌شود."
                } else {
                    " وضعیت نصب هنوز تأیید نشده است."
                },
                onRetry = { precheckRequest++ }
            )
        } else if (precheckChecking) {
            Text(
                PersianFormat.loading("در حال بررسی تانل‌های نصب‌شده…") +
                    " وضعیت نصب قبلی نمایش داده می‌شود.",
                color = MrmColors.SecondaryText, fontSize = 12.sp
            )
        }

        fun isInstalled(tunnel: TunnelInfo): Boolean =
            TunnelInstall.isInstalled(tunnel, precheck?.installedUnits ?: emptySet())
        val searchTerm = query.trim()
        val searchedTunnels = TunnelCatalog.all.filter { tunnel ->
            searchTerm.isEmpty() || tunnel.name.contains(searchTerm, ignoreCase = true) ||
                tunnel.description.contains(searchTerm, ignoreCase = true)
        }
        val visibleTunnels = searchedTunnels.filter { tunnel ->
            when (filter) {
                TunnelFilter.ALL -> true
                TunnelFilter.INSTALLED -> isInstalled(tunnel)
                TunnelFilter.INSTALLABLE -> precheck != null && !isInstalled(tunnel)
            }
        }
        CatalogSearch(
            query = query, label = "جستجوی تانل", emptyMessage = "تانلی با این جستجو پیدا نشد.",
            hasResults = searchedTunnels.isNotEmpty(), onQueryChange = { query = it }
        )
        TunnelFilterRow(
            selected = filter,
            installedCount = TunnelCatalog.all.count { isInstalled(it) },
            onSelect = { filter = it }
        )
        if (visibleTunnels.isEmpty() && searchedTunnels.isNotEmpty()) {
            TunnelsEmptyState(
                title = when (filter) {
                    TunnelFilter.INSTALLED -> "تانل نصب‌شده‌ای پیدا نشد"
                    TunnelFilter.INSTALLABLE -> "تانل قابل نصبی پیدا نشد"
                    TunnelFilter.ALL -> "تانلی پیدا نشد"
                },
                message = if (precheck == null) {
                    "وضعیت نصب تانل‌های این سرور هنوز بررسی نشده است."
                } else {
                    "فیلتر دیگری را انتخاب کن تا بقیهٔ تانل‌ها دیده شوند."
                },
                actionText = "نمایش همهٔ تانل‌ها",
                onAction = { filter = TunnelFilter.ALL }
            )
        }
        if (visibleTunnels.isNotEmpty()) MrmListCard {
        visibleTunnels.forEachIndexed { tunnelIndex, tunnel ->
            val installed = isInstalled(tunnel)
            val open = openTunnelId == tunnel.id
            // Honest install state: the probe only reports which MRM
            // units exist, never whether the service is running, so
            // no Running/Stopped/Failed is claimed here.
            val badgeText: String
            val badgeStatus: MrmStatus
            when {
                installed -> {
                    badgeText = "نصب است"
                    badgeStatus = MrmStatus.Success
                }
                precheck == null -> {
                    badgeText = "بررسی نشده"
                    badgeStatus = MrmStatus.Warning
                }
                else -> {
                    badgeText = "نصب نیست"
                    badgeStatus = MrmStatus.Neutral
                }
            }
            TunnelCard(
                icon = tunnelIcon(tunnel.category),
                name = tunnel.name,
                typeLabel = if (installed) "روی این سرور نصب است"
                else tunnel.category.label,
                badgeText = badgeText,
                badgeStatus = badgeStatus,
                installed = installed,
                open = open,
                onToggle = { openTunnelId = if (open) null else tunnel.id },
                showDivider = tunnelIndex != visibleTunnels.lastIndex
            ) {
                Text(
                    PersianFormat.mixed(tunnel.description),
                    color = MrmColors.SecondaryText, fontSize = 13.sp, lineHeight = 21.sp
                )
                TunnelMetaLine(
                    categoryLabel = tunnel.category.label,
                    version = tunnel.version,
                    defaultPort = tunnel.defaultPort,
                    portProtocol = tunnel.portProtocol
                )
                if (installed) {
                    val detected = TunnelInstall.detectedUnits(
                        tunnel, precheck?.installedUnits ?: emptySet()
                    )
                    Text(
                        PersianFormat.mixed(
                            "واحد سرویس شناسایی‌شده: " +
                                detected.joinToString("، ") {
                                    PersianFormat.isolate(it)
                                }
                        ),
                        color = MrmColors.SecondaryText, fontSize = 12.sp
                    )
                    TunnelManageActions(
                        tunnel = tunnel, server = server, vault = vault,
                        unit = TunnelInstall.primaryUnit(
                            tunnel, precheck?.installedUnits ?: emptySet()
                        )
                    )
                    SecondaryButton(
                        text = PersianFormat.mixed("پیکربندی دوبارهٔ ${tunnel.name}"),
                        onClick = { wizardTunnelId = tunnel.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PrimaryButton(
                        text = PersianFormat.mixed("شروع نصب ${tunnel.name}"),
                        onClick = { wizardTunnelId = tunnel.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        }
    }
}
