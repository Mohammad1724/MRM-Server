package com.mrm.server.ui.terminal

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
import com.mrm.server.AccentInk
import com.mrm.server.AppPageHeader
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.Raised
import com.mrm.server.SurfaceCard
import com.mrm.server.TermText
import com.mrm.server.blockedByServerLock
import com.mrm.server.chipColors
import com.mrm.server.fieldColors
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
import com.mrm.server.ui.tunnels.TunnelCard
import com.mrm.server.ui.tunnels.TunnelFilter
import com.mrm.server.ui.tunnels.TunnelFilterRow
import com.mrm.server.ui.tunnels.TunnelMetaLine
import com.mrm.server.ui.tunnels.TunnelServerCard
import com.mrm.server.ui.tunnels.TunnelsEmptyState
import com.mrm.server.ui.tunnels.TunnelsHeader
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
internal fun TerminalScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onBack: () -> Unit,
    backDescription: String = "برگشت به سرور"
) {
    val context = LocalContext.current
    var command by remember(server.id) { mutableStateOf("") }
    // Terminal output is LTR; Persian notices must render in their own
    // RTL paragraph. Mixing them into the LTR output reversed the intro
    // sentence and the exit-code line on the phone.
    // Phase 2 (CR-01): a command keeps running while the Activity rebuilds.
    val terminalKey = "terminal:" + server.id
    var output by rememberProcessState("$terminalKey:output") { "" }
    var notice by rememberProcessState<String?>("$terminalKey:notice") {
        "دستور را بنویس و اجرا کن. هر دستور یک اتصال SSH جدا می‌گیرد؛ برنامه‌های تعاملی و دستورهای طولانی اینجا پشتیبانی نمی‌شوند."
    }
    var running by rememberProcessState("$terminalKey:running") { false }
    val ops = rememberOperationHost("terminal", server.id, OperationImpact.DESTRUCTIVE)
    BackHandler(enabled = true) { if (!running) onBack() }

    fun run(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || running) return
        val password = vault.get(server.id)
        if (password == null) {
            notice = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        running = true
        output = "$ $cmd"
        notice = PersianFormat.loading("در حال اجرا…")
        val started = ops.launch("exec", "اجرای دستور") {
            val result = JschSshClient().exec(server, password, cmd)
            running = false
            result.fold(
                { r ->
                    output = buildString {
                        append("$ ").append(cmd).append('\n')
                        if (r.stdout.isNotBlank()) append(r.stdout.trimEnd()).append('\n')
                        if (r.stderr.isNotBlank()) append(r.stderr.trimEnd())
                    }.take(12_000)
                    notice = PersianFormat.exitCode(r.exitCode)
                    // D3: the command reached the server and returned; a
                    // non-zero exit is recorded as a failed operation.
                    if (r.exitCode == 0) succeed() else fail(error = "کد خروج ${r.exitCode}")
                },
                { e ->
                    output = "$ $cmd"
                    notice = "اجرا نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "دستور اجرا نشد")
                }
            )
        }
        blockedByServerLock(context, started)?.let { message ->
            running = false
            notice = message
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(
            title = "ترمینال پیشرفتهٔ ${PersianFormat.isolate(server.name)}",
            subtitle = "اجرای واقعی دستور با ${PersianFormat.isolate("SSH")}؛ با احتیاط، مخصوصاً با کاربر ${PersianFormat.isolate("root")}",
            subtitleColor = Danger,
            onBack = onBack,
            backEnabled = !running,
            backDescription = backDescription
        )
        SurfaceCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 12) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (output.isNotEmpty()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            output,
                            color = TermText, fontSize = 12.sp, fontFamily = Mono, lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                notice?.let {
                    Text(it, color = TermText, fontSize = 12.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "زمان روشن بودن" to "uptime",
                "فضای دیسک" to "df -h /",
                "وضعیت رم" to "free -h",
                "سرویس‌های خراب" to "systemctl --failed"
            ).forEach { (label, preset) ->
                FilterChip(
                    selected = false, enabled = !running,
                    onClick = { command = preset; run(preset) },
                    // Isolate: in the RTL chip the trailing "/" of
                    // "df -h /" is neutral and jumped to the left.
                    label = { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) }, colors = chipColors()
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = command, onValueChange = { command = it },
                    // Persian label keeps an RTL paragraph inside the
                    // LTR command field.
                    label = {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Rtl
                        ) { Text("دستور") }
                    },
                    placeholder = { Text("uname -a") },
                    modifier = Modifier.weight(1f), colors = fieldColors(),
                    shape = RoundedCornerShape(10.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { run(command) })
                )
            }
            Button(
                onClick = { run(command) }, enabled = !running && command.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent, contentColor = AccentInk,
                    disabledContainerColor = Raised, disabledContentColor = Muted
                )
            ) {
                if (running) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Muted, strokeWidth = 2.dp)
                } else {
                    Text("اجرا", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
