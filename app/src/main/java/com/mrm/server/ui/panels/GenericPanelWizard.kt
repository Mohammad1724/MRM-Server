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
import com.mrm.server.R
import com.mrm.server.pollBounded
import com.mrm.server.launchDetached
import com.mrm.server.Accent
import com.mrm.server.AccentInk
import com.mrm.server.AppControlShape
import com.mrm.server.AppPageHeader
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.DetailRow
import com.mrm.server.Faint
import com.mrm.server.Field
import com.mrm.server.LineSoft
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PasswordField
import com.mrm.server.PrecheckResult
import com.mrm.server.Raised
import com.mrm.server.SurfaceCard
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.WizardFailureRecovery
import com.mrm.server.WizardStep
import com.mrm.server.blockedByServerLock
import com.mrm.server.health.HealthScheduler
import com.mrm.server.launchConfirmed
import com.mrm.server.launchFailureDetail
import com.mrm.server.model.*
import com.mrm.server.operation.OperationCenter
import com.mrm.server.operation.OperationImpact
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationStart
import com.mrm.server.operation.ProcessStateRegistry
import com.mrm.server.operation.rememberOperationHost
import com.mrm.server.operation.rememberProcessState
import com.mrm.server.rememberWizardStep
import com.mrm.server.secureRandomPath
import com.mrm.server.secureRandomPort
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
 * Generic full install wizard for every catalog panel besides
 * PasarGuard/3x-ui (which keep their dedicated wizards). Form fields
 * follow GenericPanelInstall's per-panel requirements; the install
 * itself runs detached on the server with a polled log, then health
 * and credential handover are shown and vault-stored.
 */
@Composable
internal fun GenericPanelWizard(
    panel: PanelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit,
    onInstalled: (ServerProfile) -> Unit
) {
    val context = LocalContext.current
    val wizardKey = "wizard:" + panel.id + ":" + server.id
    val savedStep = rememberWizardStep(server.id, panel.id)
    // Phase 2 (CR-01): an in-flight install survives a rotation.
    var step by rememberProcessState("$wizardKey:step") { savedStep.value }
    fun closeWizard() {
        step = WizardStep.PRECHECK
        savedStep.value = WizardStep.PRECHECK
        ProcessStateRegistry.clearPrefix(wizardKey)
        onClose()
    }
    var precheck by rememberProcessState<PanelPrecheck?>("$wizardKey:precheck") { null }
    var checking by rememberProcessState("$wizardKey:checking") { false }
    var domain by remember(server.id, panel.id) { mutableStateOf("") }
    var email by remember(server.id, panel.id) { mutableStateOf("") }
    var portText by remember(server.id, panel.id) {
        mutableStateOf(
            when (panel.id) {
                "wg-easy" -> "51820"
                else -> secureRandomPort().toString()
            }
        )
    }
    var secondaryPortText by remember(server.id, panel.id) {
        mutableStateOf(secureRandomPort().toString())
    }
    var path by remember(server.id, panel.id) { mutableStateOf(secureRandomPath()) }
    var adminUsername by remember(server.id, panel.id) { mutableStateOf("") }
    var adminPassword by remember(server.id, panel.id) { mutableStateOf("") }
    var confirmPassword by remember(server.id, panel.id) { mutableStateOf("") }
    var submitted by remember(server.id, panel.id) { mutableStateOf(false) }
    var error by rememberProcessState<String?>("$wizardKey:error") { null }
    var progress by rememberProcessState("$wizardKey:progress") {
        PasarGuardInstall.InstallProgress(
            PasarGuardInstall.InstallState.NOT_STARTED, null, ""
        )
    }
    var health by rememberProcessState<GenericPanelInstall.Health?>("$wizardKey:health") { null }
    var handover by rememberProcessState<String?>("$wizardKey:handover") { null }
    val ops = rememberOperationHost("wizard:" + panel.id, server.id, OperationImpact.IRREVERSIBLE)
    val options = GenericPanelInstallOptions(
        domain = domain.trim(),
        email = email.trim(),
        port = portText.trim().toIntOrNull() ?: -1,
        secondaryPort = secondaryPortText.trim().toIntOrNull() ?: -1,
        path = path,
        adminUsername = adminUsername.trim(),
        adminPassword = adminPassword
    )
    val errors = GenericPanelInstall.validate(panel, options, confirmPassword).toMutableMap()
    if (GenericPanelInstall.needsPort(panel) && portText.trim().toIntOrNull() == null) {
        errors["port"] = context.getString(R.string.generic_port_invalid)
    }
    if (GenericPanelInstall.needsSecondaryPort(panel) &&
        secondaryPortText.trim().toIntOrNull() == null
    ) {
        errors["secondaryPort"] = context.getString(R.string.generic_secondary_port_invalid)
    }
    // Chosen ports must be free, checked against the precheck snapshot.
    val chosenPorts = buildList {
        if (GenericPanelInstall.needsPort(panel)) add(options.port)
        if (GenericPanelInstall.needsSecondaryPort(panel)) add(options.secondaryPort)
    }
    val portBlocker = precheck?.let { result ->
        chosenPorts.firstOrNull { it in result.listeningPorts }
            ?.let { context.getString(R.string.generic_port_busy, PersianFormat.isolate(it.toString())) }
    }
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
            "precheck", context.getString(R.string.wizard_op_precheck_panel), foreground = false,
            // Read-only: never single-flighted against this family's install.
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            val result = JschSshClient().exec(server, password, PanelPrecheckProbe.command)
            checking = false
            result.fold(
                {
                    precheck = PanelPrecheckProbe.parse(it.stdout)
                    succeed()
                },
                {
                    error = context.getString(R.string.wizard_precheck_failed, it.message ?: it.javaClass.simpleName) +
                        (it.message ?: it.javaClass.simpleName)
                    fail(it.message ?: context.getString(R.string.wizard_precheck_failed_short))
                }
            )
        }
    }

    LaunchedEffect(server.id, panel.id) { runPrecheck() }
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
            "finish", context.getString(R.string.wizard_op_finish), foreground = false,
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            JschSshClient().exec(
                server, password, GenericPanelInstall.healthCommand(panel, options)
            ).onSuccess { health = GenericPanelInstall.parseHealth(it.stdout) }
            GenericPanelInstall.handoverCommand(panel)?.let { command ->
                JschSshClient().exec(server, password, command).onSuccess { result ->
                    handover = result.stdout.trim().takeIf { it.isNotBlank() }
                        ?.lineSequence()?.map { it.trim() }
                        ?.lastOrNull { it.isNotBlank() }
                }
            }
            // Encrypted handover record for every panel.
            val saved = runCatching {
                vault.put(
                    "panel_admin_${panel.id}_${server.id}",
                    listOf(
                        GenericPanelInstall.dashboardUrl(panel, options, server.host, health?.scheme),
                        options.adminUsername,
                        options.adminPassword,
                        handover.orEmpty()
                    ).joinToString("\n")
                )
            }.getOrDefault(false)
            if (saved) {
                GenericPanelInstall.deleteHandoverCommand(panel)?.let { command ->
                    JschSshClient().exec(server, password, command)
                }
            } else {
                error = context.getString(R.string.generic_panel_not_stored)
            }
            if (health != null) succeed() else markUnknown(context.getString(R.string.wizard_health_unknown))
            onInstalled(server.copy(panel = panel.name, panelChecked = true))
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
        val started = ops.launch("install", context.getString(R.string.generic_op_install, panel.name) + panel.name, cancellable = false) {
            val launched = launchDetached(
                server, password,
                GenericPanelInstall.launchSpec(panel, options, server.host)
            )
            if (!launchConfirmed(launched)) {
                error = context.getString(R.string.wizard_install_start_failed, launchFailureDetail(context, launched)) +
                    launchFailureDetail(context, launched)
                step = WizardStep.CONFIRM
                return@launch
            }
            val final = pollBounded(
                pollOnce = {
                    JschSshClient().exec(
                        server, password, GenericPanelInstall.pollCommand(panel)
                    ).getOrNull()?.let { GenericPanelInstall.parseProgress(it.stdout) }
                },
                onProgress = { progress = it }
            )
            when (final?.state) {
                PasarGuardInstall.InstallState.DONE -> {
                    succeed()
                    finishChecks(password)
                }
                PasarGuardInstall.InstallState.FAILED -> {
                    fail(context.getString(R.string.wizard_install_failed))
                    step = WizardStep.RESULT
                }
                else -> {
                    // D3 + R9: no terminal state inside the poll window; the
                    // install may still be running, so record UNKNOWN.
                    markUnknown(context.getString(R.string.wizard_install_unknown))
                    error = context.getString(
                        R.string.wizard_install_lost,
                        PersianFormat.isolate(GenericPanelInstall.logPath(panel))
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
            title = PersianFormat.mixed(stringResource(R.string.generic_title, panel.name)),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed(stringResource(R.string.wizard_step_precheck))
                WizardStep.FORM -> PersianFormat.mixed(stringResource(R.string.generic_step_form))
                WizardStep.CONFIRM -> PersianFormat.mixed(stringResource(R.string.wizard_step_confirm))
                WizardStep.INSTALLING -> PersianFormat.loading(stringResource(R.string.wizard_installing))
                WizardStep.RESULT -> stringResource(R.string.wizard_result_title)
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
                            PersianFormat.loading(stringResource(R.string.wizard_precheck_loading)),
                            color = TextPrimary, fontSize = 13.sp
                        )
                    }
                }
                precheck?.let { result ->
                    PrecheckResult(panel, result)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { step = WizardStep.FORM },
                        enabled = result.blockers(panel).isEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk,
                            disabledContainerColor = Raised,
                            disabledContentColor = Muted
                        )
                    ) { Text(stringResource(R.string.wizard_continue), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (!checking && precheck == null) {
                    OutlinedButton(
                        onClick = { runPrecheck() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.wizard_retry), color = TextPrimary, fontWeight = FontWeight.Bold) }
                }
            }
            WizardStep.FORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (GenericPanelInstall.needsDomain(panel) ||
                        GenericPanelInstall.optionalDomain(panel)
                    ) {
                        Field(
                            label = if (GenericPanelInstall.needsDomain(panel)) {
                                stringResource(R.string.generic_domain_label)
                            } else {
                                stringResource(R.string.generic_domain_optional_label)
                            },
                            value = domain,
                            placeholder = stringResource(R.string.generic_domain_placeholder),
                            supporting = when {
                                GenericPanelInstall.needsDomain(panel) ->
                                    stringResource(R.string.generic_domain_required_hint)
                                panel.id == "wg-easy" ->
                                    stringResource(R.string.generic_domain_wg_hint)
                                panel.id == "outline" ->
                                    stringResource(R.string.generic_domain_outline_hint)
                                else -> stringResource(R.string.generic_domain_default_hint)
                            },
                            error = fieldError("domain"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { domain = it }
                    }
                    if (GenericPanelInstall.needsEmail(panel)) {
                        Field(
                            label = if (GenericPanelInstall.emailRequired(panel)) {
                                stringResource(R.string.generic_email_label)
                            } else {
                                stringResource(R.string.generic_email_optional_label)
                            },
                            value = email,
                            placeholder = stringResource(R.string.generic_email_placeholder),
                            supporting = if (panel.id == "rebecca") {
                                stringResource(R.string.generic_email_rebecca_hint)
                            } else {
                                stringResource(R.string.generic_email_default_hint)
                            },
                            error = fieldError("email"),
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, ltr = true
                        ) { email = it }
                    }
                    if (GenericPanelInstall.needsPort(panel)) {
                        Field(
                            label = GenericPanelInstall.portLabel(panel), value = portText,
                            placeholder = stringResource(R.string.threexui_port_placeholder),
                            supporting = stringResource(R.string.threexui_port_supporting),
                            error = fieldError("port") ?: if (submitted) portBlocker else null,
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { portText = it.filter(Char::isDigit).take(5) }
                    }
                    if (GenericPanelInstall.needsSecondaryPort(panel)) {
                        Field(
                            label = GenericPanelInstall.secondaryPortLabel(panel),
                            value = secondaryPortText,
                            placeholder = stringResource(R.string.generic_secondary_port_placeholder),
                            error = fieldError("secondaryPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { secondaryPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (GenericPanelInstall.needsPath(panel)) {
                        Field(
                            label = stringResource(R.string.threexui_path_label), value = path,
                            placeholder = stringResource(R.string.threexui_path_placeholder),
                            supporting = stringResource(R.string.threexui_path_supporting),
                            error = fieldError("path"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { path = it }
                    }
                    if (GenericPanelInstall.needsCredentials(panel)) {
                        Field(
                            label = stringResource(R.string.pasarguard_admin_user_label), value = adminUsername,
                            placeholder = stringResource(R.string.pasarguard_admin_user_placeholder),
                            error = fieldError("adminUsername"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { adminUsername = it }
                        PasswordField(
                            label = stringResource(R.string.pasarguard_admin_pass_label), value = adminPassword,
                            supporting = stringResource(R.string.threexui_pass_supporting),
                            error = fieldError("adminPassword"), imeAction = ImeAction.Next
                        ) { adminPassword = it }
                        PasswordField(
                            label = stringResource(R.string.pasarguard_admin_pass_confirm), value = confirmPassword,
                            error = fieldError("confirmPassword"), imeAction = ImeAction.Done
                        ) { confirmPassword = it }
                    }
                    if (!GenericPanelInstall.needsCredentials(panel)) {
                        Text(
                            PersianFormat.mixed(GenericPanelInstall.resultNote(panel)),
                            color = Warn, fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = {
                            submitted = true
                            if (errors.isEmpty() && portBlocker == null) {
                                step = WizardStep.CONFIRM
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk
                        )
                    ) { Text(stringResource(R.string.wizard_continue), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            WizardStep.CONFIRM -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow(stringResource(R.string.wizard_server), server.name, ltr = true)
                    DetailRow(stringResource(R.string.wizard_address), server.host, ltr = true)
                    if (options.domain.isNotBlank()) {
                        DetailRow(stringResource(R.string.pasarguard_domain_row), options.domain, ltr = true)
                    }
                    if (options.email.isNotBlank()) {
                        DetailRow(stringResource(R.string.generic_email_row), options.email, ltr = true)
                    }
                    if (GenericPanelInstall.needsPort(panel)) {
                        DetailRow(
                            GenericPanelInstall.portLabel(panel),
                            PersianFormat.isolate(options.port.toString())
                        )
                    }
                    if (GenericPanelInstall.needsSecondaryPort(panel)) {
                        DetailRow(
                            GenericPanelInstall.secondaryPortLabel(panel),
                            PersianFormat.isolate(options.secondaryPort.toString())
                        )
                    }
                    if (GenericPanelInstall.needsPath(panel)) {
                        DetailRow(stringResource(R.string.threexui_path_row), "/${options.normalizedPath}/", ltr = true)
                    }
                    if (GenericPanelInstall.needsCredentials(panel)) {
                        DetailRow(stringResource(R.string.pasarguard_admin_row), options.adminUsername, ltr = true)
                        DetailRow(stringResource(R.string.pasarguard_admin_pass_row), "••••••••")
                    }
                    DetailRow(
                        stringResource(R.string.threexui_panel_url_row),
                        GenericPanelInstall.dashboardUrl(panel, options, server.host),
                        ltr = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        PersianFormat.mixed(
                            stringResource(R.string.generic_install_body, panel.name)
                        ),
                        color = Warn, fontSize = 12.sp
                    )
                    Text(
                        PersianFormat.mixed(panel.description),
                        color = Muted, fontSize = 12.sp
                    )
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
                            stringResource(R.string.wizard_start_install), color = AccentInk,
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
                            stringResource(R.string.wizard_installing_body),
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
                            stringResource(R.string.wizard_installed), color = Accent,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        health?.let { h ->
                            DetailRow(
                                stringResource(R.string.pasarguard_files_row),
                                if (h.filesPresent) stringResource(R.string.wizard_yes)
                                else stringResource(R.string.wizard_not_found)
                            )
                            if (h.containers.isNotEmpty()) {
                                DetailRow(
                                    stringResource(R.string.pasarguard_containers_row),
                                    h.containers.joinToString(
                                        stringResource(R.string.panel_list_separator)
                                    ),
                                    ltr = true
                                )
                            } else {
                                DetailRow(
                                    stringResource(R.string.threexui_service_row),
                                    if (h.serviceActive) stringResource(R.string.wizard_service_active)
                                    else stringResource(R.string.wizard_service_inactive)
                                )
                            }
                            DetailRow(
                                stringResource(R.string.pasarguard_dashboard_row),
                                if (h.dashboardReachable) stringResource(R.string.pasarguard_dashboard_ok)
                                else stringResource(R.string.pasarguard_dashboard_pending)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.generic_handover_title), color = Muted,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                        DetailRow(
                            stringResource(R.string.threexui_panel_url_row),
                            GenericPanelInstall.dashboardUrl(panel, options, server.host, health?.scheme),
                            ltr = true, copyable = true
                        )
                        if (GenericPanelInstall.needsCredentials(panel)) {
                            DetailRow(stringResource(R.string.pasarguard_username_row), options.adminUsername, ltr = true, copyable = true)
                            DetailRow(stringResource(R.string.pasarguard_password_row), options.adminPassword, ltr = true, copyable = true)
                        }
                        handover?.let { secret ->
                            DetailRow(
                                GenericPanelInstall.handoverLabel(panel), secret,
                                ltr = true, copyable = true
                            )
                        }
                        Text(
                            PersianFormat.mixed(GenericPanelInstall.resultNote(panel)),
                            color = Warn, fontSize = 12.sp
                        )
                        Text(
                            stringResource(R.string.generic_handover_saved),
                            color = Faint, fontSize = 12.sp
                        )
                    } else {
                        Text(
                            stringResource(R.string.wizard_install_incomplete), color = Danger,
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
                            R.string.wizard_log_path,
                            PersianFormat.isolate(GenericPanelInstall.logPath(panel))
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
                            stringResource(R.string.wizard_close), color = AccentInk,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
