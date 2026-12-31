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
import com.mrm.server.chipColors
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
import com.mrm.server.ui.panels.PasarGuardWizard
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
internal fun PasarGuardWizard(
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit,
    onInstalled: (ServerProfile) -> Unit
) {
    val panel = PanelCatalog.byId("pasarguard")!!
    val wizardKey = "wizard:pasarguard:" + server.id
    val savedStep = rememberWizardStep(server.id)
    // Phase 2 (CR-01): INSTALLING must survive a rotation instead of dropping
    // back to CONFIRM and hiding a running install. Only a real close (or
    // leaving the wizard) resets the step and drops the wizard state.
    var step by rememberProcessState("$wizardKey:step") { savedStep.value }
    fun closeWizard() {
        step = WizardStep.PRECHECK
        savedStep.value = WizardStep.PRECHECK
        ProcessStateRegistry.clearPrefix(wizardKey)
        onClose()
    }
    var precheck by rememberProcessState<PanelPrecheck?>("$wizardKey:precheck") { null }
    var checking by rememberProcessState("$wizardKey:checking") { false }
    var domain by remember(server.id) { mutableStateOf("") }
    var database by remember(server.id) { mutableStateOf(PasarGuardDatabase.TIMESCALEDB) }
    var adminUsername by remember(server.id) { mutableStateOf("") }
    var adminPassword by remember(server.id) { mutableStateOf("") }
    var confirmPassword by remember(server.id) { mutableStateOf("") }
    var submitted by remember(server.id) { mutableStateOf(false) }
    var error by rememberProcessState<String?>("$wizardKey:error") { null }
    var progress by rememberProcessState("$wizardKey:progress") {
        PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.NOT_STARTED, null, "")
    }
    var health by rememberProcessState<PasarGuardInstall.Health?>("$wizardKey:health") { null }
    var tempKey by rememberProcessState<String?>("$wizardKey:tempKey") { null }
    val ops = rememberOperationHost("wizard:pasarguard", server.id, OperationImpact.IRREVERSIBLE)
    val options = PasarGuardInstallOptions(domain.trim(), database, adminUsername.trim(), adminPassword)
    val errors = PasarGuardInstall.validate(options, confirmPassword)
    fun fieldError(key: String) = if (submitted) errors[key] else null

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) error = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
    }

    fun runPrecheck() {
        if (checking) return
        val password = sshPassword() ?: return
        checking = true
        error = null
        ops.launch(
            "precheck", "پیش‌بررسی نصب پنل", foreground = false,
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
                    error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                        (it.message ?: it.javaClass.simpleName)
                    fail(it.message ?: "پیش‌بررسی انجام نشد")
                }
            )
        }
    }

    LaunchedEffect(server.id) { runPrecheck() }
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
            "finish", "بررسی وضعیت نصب", foreground = false,
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            JschSshClient().exec(server, password, PasarGuardInstall.healthCommand)
                .onSuccess { health = PasarGuardInstall.parseHealth(it.stdout) }
            // One-time owner setup key (valid 5 minutes). The admin
            // password itself never leaves the phone vault.
            JschSshClient().exec(server, password, "pasarguard cli generate-temp-key 2>/dev/null || sudo pasarguard cli generate-temp-key 2>/dev/null")
                .onSuccess { r ->
                    tempKey = r.stdout.lineSequence().map { it.trim() }
                        .lastOrNull { it.length >= 16 && it.none(Char::isWhitespace) }
                }
            if (health != null) succeed() else markUnknown("وضعیت نصب از سرور خوانده نشد")
            onInstalled(server.copy(panel = "PasarGuard", panelChecked = true))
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
        // Encrypted handover: admin credentials live only in the vault.
        if (!runCatching {
                vault.put("panel_admin_${server.id}", "${options.adminUsername}\n${options.adminPassword}")
            }.getOrDefault(false)) {
            error = "اطلاعات مدیر روی گوشی ذخیره نشد؛ برای امنیت نصب شروع نمی‌شود."
            return
        }
        step = WizardStep.INSTALLING
        progress = PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.RUNNING, null, "")
        // Detached on the server: not cancellable from here, so no fake
        // cancel button is offered for an irreversible install.
        val started = ops.launch("install", "نصب پنل PasarGuard", cancellable = false) {
            val launched = launchDetached(server, password, PasarGuardInstall.launchSpec(options))
            if (!launchConfirmed(launched)) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    launchFailureDetail(launched)
                step = WizardStep.CONFIRM
                return@launch
            }
            // Poll the background install (bounded); closing the app
            // does not kill it.
            val final = pollBounded(
                pollOnce = {
                    JschSshClient().exec(server, password, PasarGuardInstall.pollCommand)
                        .getOrNull()?.let { PasarGuardInstall.parseProgress(it.stdout) }
                },
                onProgress = { progress = it }
            )
            when (final?.state) {
                PasarGuardInstall.InstallState.DONE -> {
                    succeed()
                    finishChecks(password)
                }
                PasarGuardInstall.InstallState.FAILED -> {
                    fail("نصب روی سرور ناموفق بود")
                    step = WizardStep.RESULT
                }
                else -> {
                    // D3 + R9: no terminal state inside the poll window; the
                    // install may still be running, so record UNKNOWN.
                    markUnknown("نتیجهٔ نصب هنوز معلوم نیست")
                    error = "وضعیت نصب دیگر از سرور گرفته نشد یا انتظار بیش از حد طول کشید؛ نصب روی سرور ادامه دارد. لاگ کامل روی سرور در " + PersianFormat.isolate(PasarGuardInstall.LOG_PATH) + " است."
                    progress = progress.copy(state = PasarGuardInstall.InstallState.FAILED)
                    step = WizardStep.RESULT
                }
            }
        }
        blockedByServerLock(started)?.let { message ->
            error = message
            progress = progress.copy(state = PasarGuardInstall.InstallState.FAILED)
            step = WizardStep.CONFIRM
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 16) {
        AppPageHeader(
            title = PersianFormat.mixed("نصب PasarGuard"),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed("گام ۱ از ۳: پیش‌بررسی سرور")
                WizardStep.FORM -> PersianFormat.mixed("گام ۲ از ۳: دامنه و مدیر پنل")
                WizardStep.CONFIRM -> PersianFormat.mixed("گام ۳ از ۳: تأیید نهایی")
                WizardStep.INSTALLING -> PersianFormat.loading("در حال نصب روی سرور…")
                WizardStep.RESULT -> "نتیجهٔ نصب"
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
                        CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(PersianFormat.loading("در حال پیش‌بررسی…"), color = TextPrimary, fontSize = 13.sp)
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
                    ) { Text("ادامه", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (!checking && precheck == null) {
                    OutlinedButton(
                        onClick = { runPrecheck() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("تلاش دوباره", color = TextPrimary, fontWeight = FontWeight.Bold) }
                }
            }
            WizardStep.FORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        label = "دامنهٔ پنل (اختیاری)", value = domain,
                        placeholder = "مثلاً panel.example.com",
                        supporting = "با دامنه، گواهی SSL خودکار گرفته می‌شود. بدون دامنه، داشبورد فقط با تونل SSH باز می‌شود.",
                        error = fieldError("domain"),
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                    ) { domain = it }
                    Text("پایگاه داده", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PasarGuardDatabase.entries.forEach { db ->
                            FilterChip(
                                selected = database == db,
                                onClick = { database = db },
                                label = { Text(db.label, fontSize = 12.sp) }, colors = chipColors()
                            )
                        }
                    }
                    Field(
                        label = "نام کاربری مدیر پنل", value = adminUsername,
                        placeholder = "مثلاً admin", error = fieldError("adminUsername"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                    ) { adminUsername = it }
                    PasswordField(
                        label = "رمز مدیر پنل", value = adminPassword,
                        supporting = "رمزگذاری‌شده روی همین گوشی می‌ماند؛ به سرور فرستاده نمی‌شود.",
                        error = fieldError("adminPassword"), imeAction = ImeAction.Next
                    ) { adminPassword = it }
                    PasswordField(
                        label = "تکرار رمز مدیر پنل", value = confirmPassword,
                        error = fieldError("confirmPassword"), imeAction = ImeAction.Done
                    ) { confirmPassword = it }
                    Button(
                        onClick = {
                            submitted = true
                            if (errors.isEmpty()) step = WizardStep.CONFIRM
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk)
                    ) { Text("ادامه", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            WizardStep.CONFIRM -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow("سرور", server.name, ltr = true)
                    DetailRow("نشانی", server.host, ltr = true)
                    DetailRow("دامنه", options.domain.ifBlank { "بدون دامنه (تونل SSH)" }, ltr = options.domain.isNotBlank())
                    DetailRow("پایگاه داده", options.database.label)
                    DetailRow("مدیر پنل", options.adminUsername, ltr = true)
                    DetailRow("رمز مدیر", "••••••••")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "نصب‌کنندهٔ رسمی PasarGuard روی سرور اجرا می‌شود و داکر و پنل را نصب می‌کند. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند. چند دقیقه طول می‌کشد.",
                        color = Warn, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { startInstall() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = AppControlShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk)
                    ) { Text("شروع نصب", color = AccentInk, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
            WizardStep.INSTALLING -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "نصب در پس‌زمینهٔ سرور در حال انجام است؛ هر چند ثانیه وضعیت را می‌گیریم.",
                            color = TextPrimary, fontSize = 13.sp
                        )
                    }
                    if (progress.logTail.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                progress.logTail.takeLast(3_000),
                                color = TermText, fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
            WizardStep.RESULT -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (progress.state == PasarGuardInstall.InstallState.DONE) {
                        Text("✓ نصب تمام شد", color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        health?.let { h ->
                            DetailRow("فایل‌های پنل", if (h.filesPresent) "هست" else "پیدا نشد")
                            DetailRow("داشبورد", if (h.dashboardReachable) "پاسخ می‌دهد" else "هنوز پاسخ نمی‌دهد")
                            if (h.containers.isNotEmpty()) {
                                DetailRow("کانتینرها", h.containers.joinToString("، "), ltr = true)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("اطلاعات ورود مدیر", color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        DetailRow("نشانی داشبورد", PasarGuardInstall.dashboardUrl(options, server.host), ltr = true, copyable = true)
                        DetailRow("نام کاربری", options.adminUsername, ltr = true, copyable = true)
                        DetailRow("رمز", options.adminPassword, ltr = true, copyable = true)
                        tempKey?.let { key ->
                            DetailRow("کلید ساخت مالک", key, ltr = true, copyable = true)
                            Text(
                                PersianFormat.mixed("در صفحهٔ ورود داشبورد «Owner access» و بعد «Create owner» را بزن و این کلید یک‌بارمصرف را با نام کاربری و رمز بالا وارد کن. کلید فقط ۵ دقیقه اعتبار دارد."),
                                color = Warn, fontSize = 12.sp
                            )
                        } ?: Text(
                            "کلید ساخت مالک گرفته نشد؛ در ترمینال سرور دستور pasarguard cli generate-temp-key را اجرا کن و با همان نام کاربری و رمز، مالک را بساز.",
                            color = Warn, fontSize = 12.sp
                        )
                        Text(
                            "نام کاربری و رمز مدیر رمزگذاری‌شده روی گوشی ذخیره شد.",
                            color = Faint, fontSize = 12.sp
                        )
                    } else {
                        Text("✕ نصب کامل نشد", color = Danger, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        progress.exitCode?.let {
                            Text(PersianFormat.exitCode(it), color = Muted, fontSize = 12.sp)
                        }
                        if (progress.logTail.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    progress.logTail.takeLast(3_000),
                                    color = Danger, fontSize = 12.sp,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                        .padding(12.dp)
                                )
                            }
                        }
                        Text(
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(PasarGuardInstall.LOG_PATH)} است.",
                            color = Faint, fontSize = 12.sp
                        )
                        WizardFailureRecovery { step = WizardStep.FORM }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { closeWizard() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk)
                    ) { Text("بستن", color = AccentInk, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
        }
    }
}
