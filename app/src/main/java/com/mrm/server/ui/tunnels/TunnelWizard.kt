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
import com.mrm.server.AppControlShape
import com.mrm.server.AppPageHeader
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.DetailRow
import com.mrm.server.Faint
import com.mrm.server.Field
import com.mrm.server.Line
import com.mrm.server.LineSoft
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PasswordField
import com.mrm.server.R
import com.mrm.server.Raised
import com.mrm.server.SurfaceCard
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.WizardFailureRecovery
import com.mrm.server.WizardStep
import com.mrm.server.blockedByServerLock
import com.mrm.server.chipColors
import com.mrm.server.copySensitive
import com.mrm.server.health.HealthScheduler
import com.mrm.server.launchConfirmed
import com.mrm.server.launchDetached
import com.mrm.server.launchFailureDetail
import com.mrm.server.model.*
import com.mrm.server.model.PasarGuardInstall
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.TunnelInfo
import com.mrm.server.model.TunnelInstall
import com.mrm.server.model.TunnelOptions
import com.mrm.server.model.TunnelPrecheck
import com.mrm.server.model.TunnelPrecheckProbe
import com.mrm.server.model.TunnelRole
import com.mrm.server.model.TunnelSetup
import com.mrm.server.operation.OperationCenter
import com.mrm.server.operation.OperationImpact
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationStart
import com.mrm.server.operation.ProcessStateRegistry
import com.mrm.server.operation.rememberOperationHost
import com.mrm.server.operation.rememberProcessState
import com.mrm.server.pollBounded
import com.mrm.server.randomSecret
import com.mrm.server.rememberWizardStep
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

@Composable
internal fun TunnelWizard(
    tunnel: TunnelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit
) {
    val wizardKey = "tunnel-wizard:" + tunnel.id + ":" + server.id
    val savedStep = rememberWizardStep(server.id, tunnel.id)
    // Phase 2 (CR-01): an in-flight install survives a rotation.
    var step by rememberProcessState("$wizardKey:step") { savedStep.value }
    fun closeWizard() {
        step = WizardStep.PRECHECK
        savedStep.value = WizardStep.PRECHECK
        ProcessStateRegistry.clearPrefix(wizardKey)
        onClose()
    }
    var role by remember(server.id, tunnel.id) {
        mutableStateOf(TunnelSetup.defaultRole(tunnel))
    }
    var precheck by rememberProcessState<TunnelPrecheck?>("$wizardKey:precheck") { null }
    var checking by rememberProcessState("$wizardKey:checking") { false }
    var portText by remember(server.id, tunnel.id) {
        mutableStateOf(tunnel.defaultPort.toString())
    }
    var secondaryPortText by remember(server.id, tunnel.id) {
        mutableStateOf(TunnelSetup.defaultSecondaryPort(tunnel).toString())
    }
    var localPortText by remember(server.id, tunnel.id) { mutableStateOf("443") }
    var remoteHost by remember(server.id, tunnel.id) { mutableStateOf("") }
    var remotePortText by remember(server.id, tunnel.id) {
        mutableStateOf(tunnel.defaultPort.toString())
    }
    var domain by remember(server.id, tunnel.id) {
        mutableStateOf(
            when (tunnel.id) {
                "xray", "sing-box" -> "www.cloudflare.com"
                "tailscale" -> "mrm-server"
                else -> ""
            }
        )
    }
    var email by remember(server.id, tunnel.id) { mutableStateOf("") }
    var username by remember(server.id, tunnel.id) {
        mutableStateOf(
            if (tunnel.id in setOf("xray", "sing-box")) UUID.randomUUID().toString()
            else "mrm"
        )
    }
    var secret by remember(server.id, tunnel.id) {
        mutableStateOf(
            if (tunnel.id in setOf("cloudflare", "tailscale", "xray", "sing-box")) ""
            else randomSecret()
        )
    }
    var extra by remember(server.id, tunnel.id) {
        mutableStateOf(
            if (tunnel.id in setOf("tuic", "xray", "sing-box")) {
                UUID.randomUUID().toString()
            } else {
                ""
            }
        )
    }
    var path by remember(server.id, tunnel.id) {
        mutableStateOf(randomSecret().take(8))
    }
    var exitNode by remember(server.id, tunnel.id) { mutableStateOf(false) }
    var submitted by remember(server.id, tunnel.id) { mutableStateOf(false) }
    var error by rememberProcessState<String?>("$wizardKey:error") { null }
    var progress by rememberProcessState("$wizardKey:progress") {
        PasarGuardInstall.InstallProgress(
            PasarGuardInstall.InstallState.NOT_STARTED, null, ""
        )
    }
    var health by rememberProcessState<TunnelInstall.Health?>("$wizardKey:health") { null }
    var handover by rememberProcessState<String?>("$wizardKey:handover") { null }
    var copied by remember(server.id, tunnel.id) { mutableStateOf(false) }
    val ops = rememberOperationHost("tunnel-wizard", server.id, OperationImpact.IRREVERSIBLE)
    val context = LocalContext.current

    val options = TunnelOptions(
        role = role,
        port = portText.trim().toIntOrNull() ?: -1,
        secondaryPort = secondaryPortText.trim().toIntOrNull() ?: -1,
        remoteHost = remoteHost.trim(),
        remotePort = remotePortText.trim().toIntOrNull() ?: -1,
        localPort = localPortText.trim().toIntOrNull() ?: -1,
        domain = domain.trim(),
        email = email.trim(),
        username = username.trim(),
        secret = secret.trim(),
        extra = extra.trim(),
        path = path.trim(),
        exitNode = exitNode
    )
    val errors = TunnelSetup.validate(tunnel, options)
    fun fieldError(key: String) = if (submitted) errors[key] else null

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            error = context.getString(R.string.common_vault_password_missing)
        }
    }

    fun runPrecheck() {
        if (checking) return
        val password = sshPassword() ?: return
        checking = true
        error = null
        ops.launch(
            "precheck", context.getString(R.string.tunnel_wizard_precheck_title), foreground = false,
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            val result = JschSshClient().exec(server, password, TunnelPrecheckProbe.command)
            checking = false
            result.fold(
                {
                    precheck = TunnelPrecheckProbe.parse(it.stdout)
                    succeed()
                },
                {
                    error = context.getString(
                        R.string.tunnel_wizard_precheck_failed,
                        it.message ?: it.javaClass.simpleName
                    )
                    fail(it.message ?: context.getString(R.string.tunnel_wizard_precheck_failed_short))
                }
            )
        }
    }

    LaunchedEffect(server.id, tunnel.id) { runPrecheck() }
    BackHandler(enabled = true) {
        when (step) {
            WizardStep.PRECHECK -> closeWizard()
            WizardStep.FORM -> step = WizardStep.PRECHECK
            WizardStep.CONFIRM -> step = WizardStep.FORM
            WizardStep.RESULT -> closeWizard()
            WizardStep.INSTALLING -> Unit
        }
    }

    fun finishChecks(password: String) {
        ops.launch(
            "finish", context.getString(R.string.tunnel_wizard_finish_title), foreground = false,
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            JschSshClient().exec(
                server, password, TunnelInstall.healthCommand(tunnel, options)
            ).onSuccess { health = TunnelInstall.parseHealth(it.stdout) }
            JschSshClient().exec(
                server, password, TunnelInstall.handoverCommand(tunnel)
            ).onSuccess { result ->
                handover = result.stdout.trim().takeIf { it.isNotBlank() }
            }
            // Handover holds secrets: delete on server only after a committed vault write.
            val saved = runCatching {
                vault.put(
                    "tunnel_${tunnel.id}_${server.id}",
                    listOf(
                        tunnel.name, role.name, handover.orEmpty()
                    ).joinToString("\n")
                )
            }.getOrDefault(false)
            // D3: the tunnel health read is the evidence of a finished install.
            if (health != null) succeed() else markUnknown(context.getString(R.string.tunnel_wizard_health_unknown))
            if (saved) {
                JschSshClient().exec(
                    server, password, TunnelInstall.deleteHandoverCommand(tunnel)
                )
            } else {
                error = context.getString(R.string.tunnel_wizard_delivery_not_saved)
            }
            step = WizardStep.RESULT
        }
    }

    fun startInstall() {
        // A step restored after process death can land on CONFIRM with
        // empty fields; never launch with invalid options.
        if (errors.isNotEmpty()) {
            submitted = true
            step = WizardStep.FORM
            return
        }
        val password = sshPassword() ?: return
        error = null
        step = WizardStep.INSTALLING
        progress = PasarGuardInstall.InstallProgress(
            PasarGuardInstall.InstallState.RUNNING, null, ""
        )
        val started = ops.launch(
            "install",
            context.getString(R.string.tunnel_wizard_install_title, tunnel.name),
            cancellable = false
        ) {
            val launched = launchDetached(
                server, password,
                TunnelInstall.launchSpec(tunnel, options, server.host)
            )
            if (!launchConfirmed(launched)) {
                error = context.getString(
                    R.string.tunnel_wizard_install_start_failed,
                    launchFailureDetail(context, launched)
                )
                step = WizardStep.CONFIRM
                return@launch
            }
            val final = pollBounded(
                pollOnce = {
                    JschSshClient().exec(
                        server, password, TunnelInstall.pollCommand(tunnel)
                    ).getOrNull()?.let { TunnelInstall.parseProgress(it.stdout) }
                },
                onProgress = { progress = it }
            )
            when (final?.state) {
                PasarGuardInstall.InstallState.DONE -> {
                    succeed()
                    finishChecks(password)
                }
                PasarGuardInstall.InstallState.FAILED -> {
                    fail(context.getString(R.string.tunnel_wizard_install_failed))
                    step = WizardStep.RESULT
                }
                else -> {
                    // D3 + R9: no terminal state inside the poll window; the
                    // install may still be running, so record UNKNOWN.
                    markUnknown(context.getString(R.string.tunnel_wizard_install_unknown))
                    error = context.getString(
                        R.string.tunnel_wizard_install_lost,
                        PersianFormat.isolate(TunnelInstall.logPath(tunnel))
                    )
                    progress = progress.copy(
                        state = PasarGuardInstall.InstallState.FAILED
                    )
                    step = WizardStep.RESULT
                }
            }
        }
        blockedByServerLock(context, started)?.let { message ->
            error = message
            progress = progress.copy(state = PasarGuardInstall.InstallState.FAILED)
            step = WizardStep.CONFIRM
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 16) {
        AppPageHeader(
            title = PersianFormat.mixed(
                stringResource(R.string.tunnel_wizard_header_install, tunnel.name)
            ),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed(stringResource(R.string.tunnel_wizard_step_precheck))
                WizardStep.FORM -> PersianFormat.mixed(stringResource(R.string.tunnel_wizard_step_form))
                WizardStep.CONFIRM -> PersianFormat.mixed(stringResource(R.string.tunnel_wizard_step_confirm))
                WizardStep.INSTALLING -> PersianFormat.loading(stringResource(R.string.tunnel_wizard_installing))
                WizardStep.RESULT -> stringResource(R.string.tunnel_wizard_result_title)
            },
            onBack = {
                when (step) {
                    WizardStep.PRECHECK, WizardStep.RESULT -> closeWizard()
                    WizardStep.FORM -> step = WizardStep.PRECHECK
                    WizardStep.CONFIRM -> step = WizardStep.FORM
                    WizardStep.INSTALLING -> Unit
                }
            },
            backEnabled = step != WizardStep.INSTALLING,
            compact = true
        )
        Spacer(Modifier.height(8.dp))
        error?.let {
            Text(it, color = Danger, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }

        when (step) {
            WizardStep.PRECHECK -> {
                if (checking) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            PersianFormat.loading(stringResource(R.string.tunnel_wizard_precheck_loading)),
                            color = TextPrimary, fontSize = 13.sp
                        )
                    }
                }
                precheck?.let { result ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DetailRow(
                            stringResource(R.string.tunnel_wizard_os),
                            result.osName ?: stringResource(R.string.tunnel_wizard_not_read), ltr = true
                        )
                        DetailRow(
                            stringResource(R.string.tunnel_wizard_arch),
                            result.arch ?: stringResource(R.string.tunnel_wizard_not_read), ltr = true
                        )
                        DetailRow(
                            stringResource(R.string.tunnel_wizard_access),
                            if (result.canElevate) stringResource(R.string.tunnel_wizard_root_passwordless)
                            else stringResource(R.string.tunnel_wizard_none)
                        )
                        DetailRow(
                            stringResource(R.string.tunnel_wizard_systemd),
                            if (result.systemdAvailable == true) stringResource(R.string.tunnel_wizard_yes)
                            else stringResource(R.string.tunnel_wizard_not_found)
                        )
                        result.blockers(tunnel, options).forEach { blocker ->
                            Text(
                                PersianFormat.mixed("✕ $blocker"),
                                color = Danger, fontSize = 12.sp
                            )
                        }
                        result.warnings(tunnel, options).forEach { warning ->
                            Text(
                                PersianFormat.mixed("⚠ $warning"),
                                color = Warn, fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { step = WizardStep.FORM },
                        enabled = result.blockers(tunnel, options).isEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk,
                            disabledContainerColor = Raised,
                            disabledContentColor = Muted
                        )
                    ) { Text(stringResource(R.string.tunnel_wizard_continue), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (!checking && precheck == null) {
                    OutlinedButton(
                        onClick = { runPrecheck() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(
                            stringResource(R.string.tunnel_wizard_retry),
                            color = TextPrimary, fontWeight = FontWeight.Bold
                        ) }
                }
            }
            WizardStep.FORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val roleOptions = TunnelSetup.roles(tunnel)
                    if (roleOptions.size > 1) {
                        Text(stringResource(R.string.tunnel_wizard_role_label), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            roleOptions.forEach { (candidate, label) ->
                                FilterChip(
                                    selected = role == candidate,
                                    onClick = { role = candidate },
                                    label = { Text(label, fontSize = 12.sp) },
                                    colors = chipColors()
                                )
                            }
                        }
                    }
                    if (TunnelSetup.needsRemote(tunnel, role)) {
                        Field(
                            label = stringResource(R.string.tunnel_wizard_remote_host), value = remoteHost,
                            placeholder = stringResource(R.string.tunnel_wizard_remote_host_placeholder),
                            error = fieldError("remoteHost"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { remoteHost = it }
                        // bore's control port is fixed; asking for it
                        // was a dead field (model: needsRemotePort).
                        if (TunnelSetup.needsRemotePort(tunnel, role)) {
                            Field(
                                label = stringResource(R.string.tunnel_wizard_remote_port),
                                value = remotePortText,
                                placeholder = stringResource(R.string.tunnel_wizard_port_placeholder),
                                error = fieldError("remotePort"),
                                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                            ) { remotePortText = it.filter(Char::isDigit).take(5) }
                        }
                    }
                    if (TunnelSetup.needsPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.portLabel(tunnel, role), value = portText,
                            placeholder = stringResource(R.string.tunnel_wizard_port_placeholder),
                            supporting = stringResource(R.string.tunnel_wizard_port_supporting),
                            error = fieldError("port"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { portText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsSecondaryPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.secondaryLabel(tunnel),
                            value = secondaryPortText,
                            placeholder = stringResource(R.string.tunnel_wizard_port_placeholder),
                            supporting = stringResource(R.string.tunnel_wizard_secondary_supporting),
                            error = fieldError("secondaryPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { secondaryPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsLocalPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.localLabel(tunnel, role),
                            value = localPortText,
                            placeholder = stringResource(R.string.tunnel_wizard_port_placeholder),
                            error = fieldError("localPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { localPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsDomain(tunnel, role)) {
                        Field(
                            label = TunnelSetup.domainLabel(tunnel), value = domain,
                            placeholder = stringResource(R.string.tunnel_wizard_domain_placeholder),
                            supporting = when (tunnel.id) {
                                "hysteria2" -> stringResource(R.string.tunnel_wizard_domain_hysteria2)
                                "tuic" -> stringResource(R.string.tunnel_wizard_domain_tuic)
                                "tailscale" -> stringResource(R.string.tunnel_wizard_domain_tailscale)
                                else -> stringResource(R.string.tunnel_wizard_domain_default)
                            },
                            error = fieldError("domain"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { domain = it }
                    }
                    if (TunnelSetup.needsEmail(tunnel) && domain.isNotBlank()) {
                        Field(
                            label = stringResource(R.string.tunnel_wizard_email), value = email,
                            placeholder = stringResource(R.string.tunnel_wizard_email_placeholder),
                            error = fieldError("email"),
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, ltr = true
                        ) { email = it }
                    }
                    if (TunnelSetup.needsUsername(tunnel, role)) {
                        Field(
                            label = TunnelSetup.usernameLabel(tunnel), value = username,
                            placeholder = stringResource(R.string.tunnel_wizard_username_placeholder),
                            error = fieldError("username"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { username = it }
                    }
                    if (TunnelSetup.needsExtra(tunnel, role)) {
                        Field(
                            label = TunnelSetup.extraLabel(tunnel, role), value = extra,
                            placeholder = stringResource(R.string.tunnel_wizard_extra_placeholder),
                            error = fieldError("extra"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { extra = it }
                    }
                    if (TunnelSetup.needsPath(tunnel, role)) {
                        Field(
                            label = if (role == TunnelRole.RELAY) {
                                stringResource(R.string.tunnel_wizard_path_relay)
                            } else {
                                stringResource(R.string.tunnel_wizard_path)
                            },
                            value = path,
                            placeholder = stringResource(R.string.tunnel_wizard_path_placeholder),
                            error = fieldError("path"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { path = it }
                    }
                    if (TunnelSetup.needsSecret(tunnel, role)) {
                        PasswordField(
                            label = TunnelSetup.secretLabel(tunnel, role), value = secret,
                            supporting = stringResource(R.string.tunnel_wizard_secret_supporting),
                            error = fieldError("secret"), imeAction = ImeAction.Done
                        ) { secret = it }
                    }
                    if (tunnel.id in setOf("tailscale", "zerotier")) {
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                value = exitNode, role = Role.Switch
                            ) { exitNode = it },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.tunnel_wizard_exit_node),
                                    color = TextPrimary, fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    stringResource(R.string.tunnel_wizard_exit_node_hint),
                                    color = Muted, fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = exitNode,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AccentInk,
                                    checkedTrackColor = Accent,
                                    uncheckedThumbColor = Muted,
                                    uncheckedTrackColor = Raised,
                                    uncheckedBorderColor = Line
                                )
                            )
                        }
                    }
                    precheck?.let { result ->
                        result.blockers(tunnel, options).forEach { blocker ->
                            Text(
                                PersianFormat.mixed("✕ $blocker"),
                                color = Danger, fontSize = 12.sp
                            )
                        }
                    }
                    Button(
                        onClick = {
                            submitted = true
                            val blockers = precheck?.blockers(tunnel, options).orEmpty()
                            if (errors.isEmpty() && blockers.isEmpty()) {
                                step = WizardStep.CONFIRM
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk
                        )
                    ) { Text(stringResource(R.string.tunnel_wizard_continue), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            WizardStep.CONFIRM -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow(stringResource(R.string.tunnel_wizard_server), server.name, ltr = true)
                    DetailRow(stringResource(R.string.tunnel_wizard_address), server.host, ltr = true)
                    DetailRow(
                        stringResource(R.string.tunnel_wizard_role),
                        TunnelSetup.roles(tunnel).firstOrNull { it.first == role }?.second
                            ?: role.name
                    )
                    if (TunnelSetup.needsRemote(tunnel, role)) {
                        DetailRow(
                            stringResource(R.string.tunnel_wizard_remote),
                            if (TunnelSetup.needsRemotePort(tunnel, role)) {
                                "${options.remoteHost}:${options.remotePort}"
                            } else options.remoteHost,
                            ltr = true
                        )
                    }
                    if (TunnelSetup.needsPort(tunnel, role)) {
                        DetailRow(
                            TunnelSetup.portLabel(tunnel, role),
                            PersianFormat.isolate(options.port.toString())
                        )
                    }
                    if (TunnelSetup.needsSecondaryPort(tunnel, role)) {
                        DetailRow(
                            TunnelSetup.secondaryLabel(tunnel),
                            PersianFormat.isolate(options.secondaryPort.toString())
                        )
                    }
                    if (TunnelSetup.needsLocalPort(tunnel, role)) {
                        DetailRow(
                            TunnelSetup.localLabel(tunnel, role),
                            PersianFormat.isolate(options.localPort.toString())
                        )
                    }
                    if (options.domain.isNotBlank() &&
                        TunnelSetup.needsDomain(tunnel, role)
                    ) {
                        DetailRow(TunnelSetup.domainLabel(tunnel), options.domain, ltr = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        PersianFormat.mixed(
                            stringResource(R.string.tunnel_wizard_install_body, tunnel.name, tunnel.version)
                        ),
                        color = Warn, fontSize = 12.sp
                    )
                    precheck?.warnings(tunnel, options)?.forEach { warning ->
                        Text(
                            PersianFormat.mixed("⚠ $warning"),
                            color = Warn, fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { startInstall() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = AppControlShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk
                        )
                    ) {
                        Text(
                            stringResource(R.string.tunnel_wizard_start_install), color = AccentInk,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                    }
                }
            }
            WizardStep.INSTALLING -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.tunnel_wizard_installing_body),
                            color = TextPrimary, fontSize = 13.sp
                        )
                    }
                    if (progress.logTail.isNotBlank()) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Ltr
                        ) {
                            Text(
                                progress.logTail.takeLast(3_000),
                                color = TermText, fontSize = 11.sp, fontFamily = Mono,
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TermBg)
                                    .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
            WizardStep.RESULT -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (progress.state == PasarGuardInstall.InstallState.DONE) {
                        Text(
                            stringResource(R.string.tunnel_wizard_installed), color = Accent,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        health?.let { h ->
                            DetailRow(
                                stringResource(R.string.tunnel_wizard_service),
                                if (h.serviceActive) stringResource(R.string.tunnel_wizard_service_active)
                                else stringResource(R.string.tunnel_wizard_service_inactive)
                            )
                            DetailRow(
                                stringResource(R.string.tunnel_wizard_listen_port),
                                if (h.listening) stringResource(R.string.tunnel_wizard_listening)
                                else stringResource(R.string.tunnel_wizard_not_listening)
                            )
                            DetailRow(stringResource(R.string.tunnel_wizard_service_name), h.unit, ltr = true)
                        }
                        Text(
                            stringResource(R.string.tunnel_wizard_evidence),
                            color = Faint, fontSize = 12.sp
                        )
                        handover?.let { text ->
                            Text(
                                stringResource(R.string.tunnel_wizard_handover),
                                color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp
                            )
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                Text(
                                    text,
                                    color = TermText, fontSize = 11.sp, fontFamily = Mono,
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(TermBg)
                                        .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    copySensitive(context, text)
                                    copied = true
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (copied) stringResource(R.string.tunnel_wizard_copied)
                                    else stringResource(R.string.tunnel_wizard_copy_handover),
                                    color = TextPrimary, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            PersianFormat.mixed(TunnelSetup.resultNote(tunnel, role)),
                            color = Warn, fontSize = 12.sp
                        )
                        Text(
                            stringResource(R.string.tunnel_wizard_handover_saved),
                            color = Faint, fontSize = 12.sp
                        )
                    } else {
                        Text(
                            stringResource(R.string.tunnel_wizard_install_incomplete), color = Danger,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        progress.exitCode?.let {
                            Text(PersianFormat.exitCode(it), color = Muted, fontSize = 12.sp)
                        }
                        if (progress.logTail.isNotBlank()) {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                Text(
                                    progress.logTail.takeLast(3_000),
                                    color = Danger, fontSize = 11.sp, fontFamily = Mono,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(TermBg)
                                        .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                        .padding(12.dp)
                                )
                            }
                        }
                        Text(
                            stringResource(
                                R.string.tunnel_wizard_log_path,
                                PersianFormat.isolate(TunnelInstall.logPath(tunnel))
                            ),
                            color = Faint, fontSize = 12.sp
                        )
                        WizardFailureRecovery { step = WizardStep.FORM }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { closeWizard() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk
                        )
                    ) {
                        Text(
                            stringResource(R.string.tunnel_wizard_close), color = AccentInk,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
