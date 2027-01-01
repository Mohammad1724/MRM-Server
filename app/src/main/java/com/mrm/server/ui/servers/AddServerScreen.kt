package com.mrm.server.ui.servers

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
import androidx.compose.ui.res.stringResource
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
import com.mrm.server.AppControlShape
import com.mrm.server.AppPageHeader
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.Field
import com.mrm.server.Line
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PasswordField
import com.mrm.server.R
import com.mrm.server.Raised
import com.mrm.server.Surface
import com.mrm.server.SurfaceCard
import com.mrm.server.TermText
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.checkedNowLabel
import com.mrm.server.chipColors
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.HostKeys
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ProxyConfig
import com.mrm.server.model.ProxyType
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStats
import com.mrm.server.model.ServerStatus
import com.mrm.server.model.ServerValidation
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
internal fun AddServerScreen(
    vault: CredentialVault,
    initial: ServerProfile? = null,
    onBack: () -> Unit,
    onSaved: (ServerProfile) -> Unit
) {
    // Text now lives in res/values/strings.xml; the context is needed for the
    // labels that are produced outside a composition (save, test, callbacks).
    val context = LocalContext.current
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var host by remember(initial?.id) { mutableStateOf(initial?.host ?: "") }
    var port by remember(initial?.id) { mutableStateOf((initial?.port ?: 22).toString()) }
    var username by remember(initial?.id) { mutableStateOf(initial?.username ?: "root") }
    val originalPassword = remember(initial?.id) { initial?.let { vault.get(it.id) } ?: "" }
    var password by remember(initial?.id) { mutableStateOf(originalPassword) }
    var useProxy by remember(initial?.id) { mutableStateOf(initial?.proxy?.let { it.enabled && it.host.isNotBlank() } == true) }
    var proxyType by remember(initial?.id) {
        mutableStateOf(initial?.proxy?.type?.takeIf { it != ProxyType.NONE } ?: ProxyType.SOCKS5)
    }
    var proxyHost by remember(initial?.id) { mutableStateOf(initial?.proxy?.host ?: "") }
    var proxyPort by remember(initial?.id) { mutableStateOf((initial?.proxy?.port ?: 1080).toString()) }
    var proxyUsername by remember(initial?.id) { mutableStateOf(initial?.proxy?.username ?: "") }
    var proxyPassword by remember(initial?.id) { mutableStateOf(initial?.proxy?.password ?: "") }
    // One stable id for test + save, so the host-key pin learned while
    // testing is the pin the saved server keeps enforcing.
    val profileId = remember(initial?.id) { initial?.id ?: UUID.randomUUID().toString() }
    var pinnedFingerprint by remember(initial?.id) {
        mutableStateOf(initial?.let { vault.get(HostKeys.vaultId(it.id)) })
    }
    var confirmPinReset by remember { mutableStateOf(false) }
    var confirmDiscard by remember(initial?.id) { mutableStateOf(false) }
    // Phase 2 (CR-01): the connection test is owned by the process. Its
    // spinner and its error must therefore live in the process registry,
    // otherwise a rotation hides the result of a test that is still running.
    val formKey = "add:" + (initial?.id ?: "new")
    var submitted by rememberProcessState("$formKey:submitted") { false }
    var testing by rememberProcessState("$formKey:testing") { false }
    var connectionError by rememberProcessState<String?>("$formKey:error") { null }
    val scope = rememberOperationHost("add", profileId, OperationImpact.READ_ONLY)

    fun currentProxy() = ProxyConfig(
        type = if (useProxy) proxyType else ProxyType.NONE,
        host = proxyHost.trim(),
        port = proxyPort.trim().toIntOrNull() ?: 0,
        username = proxyUsername.trim(),
        password = proxyPassword
    )
    val dirty = if (initial == null) {
        name.trim().isNotEmpty() || host.trim().isNotEmpty() || port.trim().toIntOrNull() != 22 ||
            username.trim() != "root" || password.isNotEmpty() || currentProxy() != ProxyConfig()
    } else {
        name.trim() != initial.name.trim() || host.trim() != initial.host.trim() ||
            port.trim().toIntOrNull() != initial.port || username.trim() != initial.username.trim() ||
            password != originalPassword || currentProxy() != initial.proxy
    }
    fun requestBack() {
        if (testing) return
        if (confirmPinReset) { confirmPinReset = false; return }
        if (confirmDiscard) { confirmDiscard = false; return }
        if (dirty) confirmDiscard = true else onBack()
    }
    val errors = ServerValidation.validateFields(
        name, host, port, username, password, currentProxy(), proxyPort
    )
    fun error(key: String) = if (submitted) errors[key] else null

    fun save(status: ServerStatus, label: String, stats: ServerStats? = null) {
        val identityChanged = initial != null &&
            (initial.host != host.trim() || initial.port != port.trim().toInt() ||
                initial.username != username.trim() || initial.proxy != currentProxy())
        // A different host/port is a different endpoint: drop the old pin
        // so the new server is learned fresh instead of false-alarming.
        if (initial != null &&
            (initial.host != host.trim() || initial.port != port.trim().toInt())
        ) {
            vault.remove(HostKeys.vaultId(profileId))
            pinnedFingerprint = null
        }
        val base = ServerProfile(
            profileId, name.trim(), host.trim(),
            port.trim().toInt(), username.trim(), currentProxy(),
            status = status, lastCheckedLabel = label,
            // Editing only the display name keeps known stats; changing the
            // connection identity must not carry another server's stats.
            panel = if (identityChanged) null else initial?.panel,
            panelChecked = if (identityChanged) false else initial?.panelChecked == true,
            osName = if (identityChanged) null else initial?.osName,
            kernel = if (identityChanged) null else initial?.kernel
        )
        val profile = stats?.let { base.withStats(it, label) } ?: base
        if (!runCatching { vault.put(profile.id, password) }.getOrDefault(false)) {
            connectionError = context.getString(R.string.add_server_save_failed)
            return
        }
        onSaved(profile)
    }

    // Consume back while testing; confirm only when there is unsaved input.
    BackHandler(enabled = true) { if (!testing) requestBack() }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(
            title = if (initial == null) stringResource(R.string.add_server_title_add)
                else stringResource(R.string.add_server_title_edit),
            subtitle = if (initial == null) stringResource(R.string.add_server_subtitle_add)
                else stringResource(R.string.add_server_subtitle_edit),
            onBack = { requestBack() },
            backEnabled = !testing
        )

        Field(
            label = stringResource(R.string.add_server_name_label), value = name,
            placeholder = stringResource(R.string.add_server_name_placeholder),
            error = error("name"), imeAction = ImeAction.Next
        ) { name = it; connectionError = null }
        Field(
            label = stringResource(R.string.add_server_host_label), value = host,
            placeholder = stringResource(R.string.add_server_host_placeholder),
            supporting = stringResource(R.string.add_server_host_supporting),
            error = error("host"), keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
        ) { host = it; connectionError = null }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(
                label = stringResource(R.string.add_server_port_label), value = port,
                placeholder = "22",
                supporting = stringResource(
                    R.string.add_server_port_supporting,
                    PersianFormat.isolate(PersianFormat.digits(22))
                ),
                error = error("port"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
            ) { port = it.filter(Char::isDigit).take(5); connectionError = null }
            Field(
                label = stringResource(R.string.add_server_username_label), value = username,
                placeholder = "root",
                supporting = stringResource(R.string.add_server_username_supporting),
                error = error("username"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
            ) { username = it; connectionError = null }
        }
        PasswordField(
            label = stringResource(R.string.add_server_password_label), value = password,
            supporting = stringResource(R.string.add_server_password_supporting),
            error = error("password"), imeAction = ImeAction.Done
        ) { password = it; connectionError = null }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Row(
                Modifier.fillMaxWidth().toggleable(value = useProxy, role = Role.Switch) {
                    useProxy = it; connectionError = null
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.add_server_proxy_title),
                        color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                    Text(
                        stringResource(R.string.add_server_proxy_hint),
                        color = Muted, fontSize = 12.sp
                    )
                }
                Switch(useProxy, null, colors = SwitchDefaults.colors(checkedThumbColor = AccentInk, checkedTrackColor = Accent, uncheckedThumbColor = Muted, uncheckedTrackColor = Raised, uncheckedBorderColor = Line))
            }
            if (useProxy) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        proxyType == ProxyType.SOCKS5,
                        { proxyType = ProxyType.SOCKS5; connectionError = null },
                        { Text("SOCKS5") }
                    , colors = chipColors()
                    )
                    FilterChip(
                        proxyType == ProxyType.HTTP,
                        { proxyType = ProxyType.HTTP; connectionError = null },
                        { Text("HTTP") }
                    , colors = chipColors()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        label = stringResource(R.string.add_server_proxy_host_label), value = proxyHost,
                        placeholder = stringResource(R.string.add_server_proxy_host_placeholder),
                        error = error("proxyHost"),
                        modifier = Modifier.weight(2f),
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                    ) { proxyHost = it; connectionError = null }
                    Field(
                        label = stringResource(R.string.add_server_proxy_port_label), value = proxyPort,
                        placeholder = "1080",
                        error = error("proxyPort"), modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                    ) { proxyPort = it.filter(Char::isDigit).take(5); connectionError = null }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        label = stringResource(R.string.add_server_proxy_user_label), value = proxyUsername,
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                    ) { proxyUsername = it; connectionError = null }
                    PasswordField(
                        label = stringResource(R.string.add_server_proxy_password_label), value = proxyPassword,
                        error = error("proxyPassword"), modifier = Modifier.weight(1f),
                        imeAction = ImeAction.Done
                    ) { proxyPassword = it; connectionError = null }
                }
            }
        }

        if (initial != null) {
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.add_server_key_title),
                        color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                    if (pinnedFingerprint != null) {
                        Text(
                            stringResource(R.string.add_server_key_pinned),
                            color = Muted, fontSize = 12.sp
                        )
                        Text(
                            pinnedFingerprint!!, color = TermText, fontSize = 11.sp,
                            fontFamily = Mono
                        )
                        OutlinedButton(
                            onClick = { confirmPinReset = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                stringResource(R.string.add_server_key_clear),
                                color = Danger, fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.add_server_key_unset),
                            color = Muted, fontSize = 12.sp
                        )
                    }
                }
            }
        }
        if (confirmDiscard) {
            AlertDialog(
                containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
                onDismissRequest = { confirmDiscard = false },
                title = { Text(stringResource(R.string.add_server_discard_title), fontWeight = FontWeight.Bold) },
                text = { Text(stringResource(R.string.add_server_discard_body)) },
                confirmButton = {
                    TextButton(onClick = { confirmDiscard = false; onBack() }) {
                        Text(stringResource(R.string.add_server_discard_confirm), color = Danger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.add_server_discard_cancel), color = Accent) }
                }
            )
        }

        if (confirmPinReset) {
            AlertDialog(
                containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
                onDismissRequest = { confirmPinReset = false },
                title = { Text(stringResource(R.string.add_server_pin_reset_title)) },
                text = {
                    Text(stringResource(R.string.add_server_pin_reset_body))
                },
                confirmButton = {
                    TextButton(onClick = {
                        vault.remove(HostKeys.vaultId(profileId))
                        pinnedFingerprint = null
                        confirmPinReset = false
                    }) { Text(stringResource(R.string.add_server_pin_reset_confirm), color = Danger) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmPinReset = false }) {
                        Text(stringResource(R.string.add_server_pin_reset_cancel))
                    }
                }
            )
        }

        if (submitted && errors.isNotEmpty()) {
            Text(
                stringResource(R.string.add_server_validation_error),
                color = Danger, fontSize = 13.sp
            )
        }
        connectionError?.let {
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Text(
                    stringResource(R.string.add_server_connection_failed),
                    color = Danger, fontWeight = FontWeight.Bold
                )
                Text(it, color = Muted, fontSize = 13.sp)
                Text(
                    stringResource(R.string.add_server_connection_failed_hint),
                    color = Muted, fontSize = 12.sp
                )
            }
        }

        Button(
            onClick = {
                submitted = true
                connectionError = null
                if (errors.isEmpty() && !testing) {
                    testing = true
                    val profile = ServerProfile(
                        profileId, name.trim(), host.trim(), port.trim().toInt(),
                        username.trim(), currentProxy()
                    )
                    scope.launch("test", context.getString(R.string.add_server_operation_title)) {
                        // One login both proves the credentials and fills
                        // the dashboard with real stats + panel detection.
                        val result = JschSshClient().fetchStats(profile, password)
                        testing = false
                        result.fold(
                            {
                                succeed()
                                save(ServerStatus.ONLINE, checkedNowLabel(), it)
                            },
                            {
                                connectionError = context.getString(
                                    R.string.add_server_login_rejected,
                                    it.message ?: it.javaClass.simpleName
                                )
                                fail(it.message ?: context.getString(R.string.add_server_connection_failed))
                            }
                        )
                    }
                }
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = AppControlShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent, contentColor = AccentInk,
                disabledContainerColor = Accent.copy(alpha = .65f),
                disabledContentColor = AccentInk
            )
        ) {
            if (testing) {
                CircularProgressIndicator(
                    Modifier.size(20.dp), color = AccentInk, strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    PersianFormat.loading(stringResource(R.string.add_server_loading)),
                    color = AccentInk, fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    if (connectionError == null) stringResource(R.string.add_server_cta_test)
                    else stringResource(R.string.add_server_cta_retry),
                    color = AccentInk, fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        if (connectionError != null) {
            OutlinedButton(
                onClick = {
                    submitted = true
                    if (errors.isEmpty()) save(
                        ServerStatus.UNKNOWN,
                        context.getString(R.string.add_server_saved_without_test)
                    )
                },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    stringResource(R.string.add_server_save_without_test),
                    color = TextPrimary, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
