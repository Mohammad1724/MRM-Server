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

@Composable
internal fun ThreeXUiWizard(
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit,
    onInstalled: (ServerProfile) -> Unit
) {
    val panel = PanelCatalog.byId("3x-ui")!!
    val wizardKey = "wizard:3x-ui:" + server.id
    val savedStep = rememberWizardStep(server.id)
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
    // Random port + secret path by default: a predictable panel address
    // is found by scanners within a day.
    var portText by remember(server.id) { mutableStateOf(secureRandomPort().toString()) }
    var webBasePath by remember(server.id) { mutableStateOf(secureRandomPath()) }
    var adminUsername by remember(server.id) { mutableStateOf("") }
    var adminPassword by remember(server.id) { mutableStateOf("") }
    var confirmPassword by remember(server.id) { mutableStateOf("") }
    var submitted by remember(server.id) { mutableStateOf(false) }
    var error by rememberProcessState<String?>("$wizardKey:error") { null }
    var progress by rememberProcessState("$wizardKey:progress") {
        PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.NOT_STARTED, null, "")
    }
    var health by rememberProcessState<ThreeXUiInstall.Health?>("$wizardKey:health") { null }
    val ops = rememberOperationHost("wizard:3x-ui", server.id, OperationImpact.IRREVERSIBLE)
    val options = ThreeXUiInstallOptions(
        port = portText.trim().toIntOrNull() ?: -1,
        webBasePath = webBasePath,
        adminUsername = adminUsername.trim(),
        adminPassword = adminPassword
    )
    val errors = ThreeXUiInstall.validate(options, confirmPassword).toMutableMap()
    if (portText.trim().toIntOrNull() == null) {
        errors["port"] = "پورت پنل فقط عدد باشد؛ بین ۱۰۲۴ تا ۶۵۵۳۵."
    }
    // The chosen port must be free on the server, checked against the
    // precheck snapshot again at form/confirm time.
    val portBlocker = precheck?.blockers(panel, options.port)
        ?.firstOrNull { it.contains("اشغال") }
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
            JschSshClient().exec(server, password, ThreeXUiInstall.healthCommand(options))
                .onSuccess { health = ThreeXUiInstall.parseHealth(it.stdout) }
            if (health != null) succeed() else markUnknown("وضعیت نصب از سرور خوانده نشد")
            onInstalled(server.copy(panel = "3x-ui", panelChecked = true))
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
        // Encrypted handover: chosen credentials live in the phone vault
        // (AES-GCM); on the server they only exist in a 0600 file that
        // the install script deletes via trap.
        if (!runCatching {
                vault.put(
                    "panel_admin_3x-ui_${server.id}",
                    "${options.adminUsername}\n${options.adminPassword}\n${options.port}\n${options.normalizedPath}"
                )
            }.getOrDefault(false)) {
            error = "اطلاعات مدیر روی گوشی ذخیره نشد؛ برای امنیت نصب شروع نمی‌شود."
            return
        }
        step = WizardStep.INSTALLING
        progress = PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.RUNNING, null, "")
        val started = ops.launch("install", "نصب پنل 3x-ui", cancellable = false) {
            val launched = launchDetached(server, password, ThreeXUiInstall.launchSpec(options))
            if (!launchConfirmed(launched)) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    launchFailureDetail(launched)
                step = WizardStep.CONFIRM
                return@launch
            }
            val final = pollBounded(
                pollOnce = {
                    JschSshClient().exec(server, password, ThreeXUiInstall.pollCommand)
                        .getOrNull()?.let { ThreeXUiInstall.parseProgress(it.stdout) }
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
                    error = "وضعیت نصب دیگر از سرور گرفته نشد یا انتظار بیش از حد طول کشید؛ نصب روی سرور ادامه دارد. لاگ کامل روی سرور در " + PersianFormat.isolate(ThreeXUiInstall.LOG_PATH) + " است."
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
            title = PersianFormat.mixed("نصب 3x-ui"),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed("گام ۱ از ۳: پیش‌بررسی سرور")
                WizardStep.FORM -> PersianFormat.mixed("گام ۲ از ۳: پورت، مسیر مخفی و مدیر پنل")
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
                        Text(
                            PersianFormat.loading("در حال پیش‌بررسی…"),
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
                        label = "پورت پنل", value = portText,
                        placeholder = "مثلاً 2053",
                        supporting = "پورت تصادفی امن‌تر است؛ اگر اشغال باشد جلوتر نمی‌رویم.",
                        error = fieldError("port") ?: if (submitted) portBlocker else null,
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                    ) { portText = it.filter(Char::isDigit).take(5) }
                    Field(
                        label = "مسیر مخفی پنل", value = webBasePath,
                        placeholder = "مثلاً aB3xY9kLmN2p",
                        supporting = "نشانی پنل همین مسیر را دارد؛ طولانی و تصادفی نگهش دار.",
                        error = fieldError("webBasePath"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                    ) { webBasePath = it }
                    Field(
                        label = "نام کاربری مدیر پنل", value = adminUsername,
                        placeholder = "مثلاً admin", error = fieldError("adminUsername"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                    ) { adminUsername = it }
                    PasswordField(
                        label = "رمز مدیر پنل", value = adminPassword,
                        supporting = "رمزگذاری‌شده روی همین گوشی ذخیره می‌شود و روی سرور فقط در فایل موقت ۶۰۰ می‌ماند که بعد از نصب پاک می‌شود.",
                        error = fieldError("adminPassword"), imeAction = ImeAction.Next
                    ) { adminPassword = it }
                    PasswordField(
                        label = "تکرار رمز مدیر پنل", value = confirmPassword,
                        error = fieldError("confirmPassword"), imeAction = ImeAction.Done
                    ) { confirmPassword = it }
                    Button(
                        onClick = {
                            submitted = true
                            if (errors.isEmpty() && portBlocker == null) step = WizardStep.CONFIRM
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
                    DetailRow("پورت پنل", PersianFormat.isolate(options.port.toString()))
                    DetailRow("مسیر مخفی", "/${options.normalizedPath}/", ltr = true)
                    DetailRow("مدیر پنل", options.adminUsername, ltr = true)
                    DetailRow("رمز مدیر", "••••••••")
                    DetailRow(
                        "نشانی پنل",
                        ThreeXUiInstall.dashboardUrl(options, server.host), ltr = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        PersianFormat.mixed("نصب‌کنندهٔ رسمی 3x-ui روی سرور اجرا می‌شود و سرویس x-ui را نصب می‌کند. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند. چند دقیقه طول می‌کشد."),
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
                            DetailRow(
                                "سرویس پنل",
                                if (h.serviceActive) "فعال است" else "فعال نیست"
                            )
                            DetailRow("داشبورد", if (h.dashboardReachable) "پاسخ می‌دهد" else "هنوز پاسخ نمی‌دهد")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("اطلاعات ورود مدیر", color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        DetailRow(
                            "نشانی پنل",
                            ThreeXUiInstall.dashboardUrl(options, server.host),
                            ltr = true, copyable = true
                        )
                        DetailRow("نام کاربری", options.adminUsername, ltr = true, copyable = true)
                        DetailRow("رمز", options.adminPassword, ltr = true, copyable = true)
                        Text(
                            "نام کاربری، رمز، پورت و مسیر مخفی رمزگذاری‌شده روی گوشی ذخیره شد. پنل فعلاً روی HTTP است؛ برای امنیت، داخل پنل گواهی SSL بگیر و ورود دومرحله‌ای را روشن کن.",
                            color = Warn, fontSize = 12.sp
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
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(ThreeXUiInstall.LOG_PATH)} است.",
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
