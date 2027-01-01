package com.mrm.server.ui.security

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
import com.mrm.server.Danger
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PinField
import com.mrm.server.Raised
import com.mrm.server.Surface
import com.mrm.server.SurfaceCard
import com.mrm.server.TermText
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.chipColors
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.PinLock
import com.mrm.server.model.SecuritySettings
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
internal fun SecuritySection(
    security: SecuritySettings,
    onSecurityChange: (SecuritySettings) -> Boolean
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var status by remember { mutableStateOf<String?>(null) }
    // Dialog mode: set / change / disable, all PIN-gated where a PIN exists.
    var dialog by remember { mutableStateOf<String?>(null) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var repeatPin by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var dialogErrorField by remember { mutableStateOf<String?>(null) }
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    val lockedOut = PinLock.isLockedOut(security, nowSeconds)
    LaunchedEffect(dialog, security.lockedUntilEpochSeconds) {
        nowSeconds = System.currentTimeMillis() / 1000
        while (dialog != null && System.currentTimeMillis() / 1000 < security.lockedUntilEpochSeconds) {
            delay(1000)
            nowSeconds = System.currentTimeMillis() / 1000
        }
    }

    fun clearDialogError() {
        dialogError = null
        dialogErrorField = null
    }
    fun closeDialog() {
        dialog = null; currentPin = ""; newPin = ""; repeatPin = ""
        clearDialogError()
    }
    fun storageFailure() {
        dialogError = "تنظیمات امنیتی ذخیره نشد؛ تغییر اعمال نشد. دوباره تلاش کن."
        dialogErrorField = null
    }
    fun wrongCurrentPin() {
        val now = System.currentTimeMillis() / 1000
        val updated = PinLock.failedAttempt(security, now)
        val wait = PinLock.lockoutSeconds(updated.failedAttempts)
        val saved = onSecurityChange(updated)
        nowSeconds = now
        currentPin = ""
        dialogError = if (wait > 0) {
            "PIN فعلی اشتباه است؛ ${PersianFormat.digits(wait.toInt())} ثانیه صبر کن."
        } else "PIN فعلی اشتباه است."
        if (!saved) dialogError += " ذخیرهٔ محدودیت تلاش ناموفق بود."
        dialogErrorField = "current"
    }
    fun submitDialog(mode: String) {
        if (mode != "set" && PinLock.isLockedOut(security, System.currentTimeMillis() / 1000)) return
        when (mode) {
            "set", "change" -> {
                when {
                    mode == "change" && !PinLock.verify(
                        currentPin, security.pinSalt, security.pinHash
                    ) -> wrongCurrentPin()
                    !PinLock.isValidPin(newPin) -> {
                        dialogError = "PIN باید چهار تا هشت رقم باشد."
                        dialogErrorField = "new"
                    }
                    newPin != repeatPin -> {
                        dialogError = "تکرار PIN با PIN تازه یکی نیست."
                        dialogErrorField = "repeat"
                    }
                    else -> {
                        val (salt, hash) = PinLock.hash(newPin)
                        if (!onSecurityChange(PinLock.clearAttempts(security.copy(
                            lockEnabled = true, pinSalt = salt, pinHash = hash
                        )))) {
                            storageFailure()
                            return
                        }
                        status = if (mode == "set") {
                            "قفل اپ روشن شد."
                        } else "PIN عوض شد."
                        closeDialog()
                    }
                }
            }
            else -> {
                if (PinLock.verify(currentPin, security.pinSalt, security.pinHash)) {
                    if (!onSecurityChange(PinLock.clearAttempts(security.copy(
                        lockEnabled = false, biometricEnabled = false, pinSalt = null, pinHash = null
                    )))) {
                        storageFailure()
                        return
                    }
                    status = "قفل اپ خاموش شد."
                    closeDialog()
                } else wrongCurrentPin()
            }
        }
    }
    fun applyFlagSecure(enabled: Boolean) {
        val window = activity?.window ?: return
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("امنیت", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "کلید SSH هر سرور در اولین اتصال ثبت و بعد از آن بررسی می‌شود؛ اگر کلید عوض شود اتصال قطع و هشدار داده می‌شود. رمزها فقط رمزگذاری‌شده با کلید سخت‌افزاری گوشی ذخیره می‌شوند و پشتیبان اندروید برای اپ بسته است.",
                color = Muted, fontSize = 12.sp
            )
            Row(
                Modifier.fillMaxWidth().toggleable(
                    value = security.effectiveLockEnabled, role = Role.Switch
                ) { enabled -> dialog = if (enabled) "set" else "disable" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("قفل اپ با PIN", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (security.effectiveLockEnabled) {
                            "روشن است؛ هنگام باز شدن و بعد از مهلت قفل خودکار PIN می‌خواهد."
                        } else {
                            "خاموش است؛ هر کس گوشی را باز کند سرورها را می‌بیند."
                        },
                        color = Muted, fontSize = 12.sp
                    )
                }
                Switch(
                    checked = security.effectiveLockEnabled,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                        uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                    )
                )
            }
            if (security.effectiveLockEnabled) {
                val biometricAvailable =
                    activity != null && BiometricUnlock.isAvailable(activity)
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = security.biometricEnabled && biometricAvailable,
                        enabled = biometricAvailable, role = Role.Switch
                    ) { enabled ->
                        status = if (!onSecurityChange(security.copy(biometricEnabled = enabled))) {
                            "تنظیمات امنیتی ذخیره نشد؛ تغییر اعمال نشد. دوباره تلاش کن."
                        } else if (enabled) {
                            "باز کردن با اثر انگشت روشن شد."
                        } else "باز کردن با اثر انگشت خاموش شد؛ فقط PIN می‌ماند."
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("باز کردن با اثر انگشت", color = TextPrimary, fontSize = 14.sp)
                        Text(
                            if (biometricAvailable) {
                                "کنار PIN، اثر انگشت یا چهره هم اپ را باز می‌کند."
                            } else {
                                "روی این گوشی اثر انگشت ثبت‌شده‌ای پیدا نشد؛ اول در تنظیمات گوشی ثبتش کن."
                            },
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = security.biometricEnabled && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                        )
                    )
                }
                Text("قفل خودکار بعد از خروج از اپ", color = Muted, fontSize = 12.sp)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (minutes in SecuritySettings.AUTO_LOCK_CHOICES) {
                        FilterChip(
                            selected = security.autoLockMinutes == minutes,
                            onClick = {
                                status = if (onSecurityChange(security.copy(autoLockMinutes = minutes))) null
                                else "تنظیمات امنیتی ذخیره نشد؛ تغییر اعمال نشد. دوباره تلاش کن."
                            },
                            label = {
                                Text(
                                    PersianFormat.mixed(
                                        if (minutes == 0) "بلافاصله"
                                        else "${PersianFormat.digits(minutes)} دقیقه"
                                    )
                                )
                            },
                            colors = chipColors()
                        )
                    }
                }
                OutlinedButton(
                    onClick = { dialog = "change" },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("تغییر PIN", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
                Text(
                    "صادقانه: قفل، درِ ورودی اپ است؛ کلید رمزگذاری خزانه به اثر انگشت بسته نشده تا بررسی پس‌زمینهٔ سلامت وقتی گوشی قفل است هم بتواند به سرورها وصل شود.",
                    color = Warn, fontSize = 12.sp
                )
            }
            Row(
                Modifier.fillMaxWidth().toggleable(
                    value = security.flagSecure, role = Role.Switch
                ) { enabled ->
                    status = if (!onSecurityChange(security.copy(flagSecure = enabled))) {
                        "تنظیمات امنیتی ذخیره نشد؛ تغییر اعمال نشد. دوباره تلاش کن."
                    } else {
                        applyFlagSecure(enabled)
                        if (enabled) "جلوگیری از اسکرین‌شات روشن شد."
                        else "جلوگیری از اسکرین‌شات خاموش شد."
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("جلوگیری از اسکرین‌شات", color = TextPrimary, fontSize = 14.sp)
                    Text(
                        "اسکرین‌شات و پیش‌نمایش اپ در فهرست برنامه‌های اخیر بسته می‌شود.",
                        color = Muted, fontSize = 12.sp
                    )
                }
                Switch(
                    checked = security.flagSecure,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                        uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                    )
                )
            }
            status?.let { Text(it, color = if (it.contains("ذخیره نشد")) Danger else TermText, fontSize = 12.sp) }
        }
    }

    if (dialog != null) {
        val mode = dialog!!
        val submit = { submitDialog(mode) }
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { closeDialog() },
            title = {
                Text(
                    when (mode) {
                        "set" -> "ساختن PIN قفل"
                        "change" -> "تغییر PIN"
                        else -> "خاموش کردن قفل"
                    }
                )
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        when (mode) {
                            "set" -> "PIN چهار تا هشت رقمی انتخاب کن؛ اگر یادت برود راه بازیابی نیست و باید اپ را پاک و سرورها را دوباره اضافه کنی."
                            "change" -> "اول PIN فعلی، بعد PIN تازه را وارد کن."
                            else -> "برای خاموش کردن قفل، PIN فعلی را وارد کن."
                        },
                        color = Muted, fontSize = 13.sp
                    )
                    if (mode != "set") {
                        PinField(
                            "PIN فعلی", currentPin,
                            error = if (dialogErrorField == "current") dialogError else null,
                            enabled = !lockedOut,
                            imeAction = if (mode == "disable") ImeAction.Done else ImeAction.Next,
                            onDone = if (mode == "disable") submit else null
                        ) { currentPin = it; clearDialogError() }
                        if (lockedOut) {
                            Text(
                                PersianFormat.mixed("ورود موقتاً بسته است؛ ${PersianFormat.digits(
                                    (security.lockedUntilEpochSeconds - nowSeconds).coerceAtLeast(1).toInt()
                                )} ثانیه دیگر تلاش کن."),
                                color = Warn, fontSize = 13.sp
                            )
                        }
                    }
                    if (mode != "disable") {
                        PinField(
                            "PIN تازه", newPin,
                            supporting = "چهار تا هشت رقم",
                            error = if (dialogErrorField == "new") dialogError else null,
                            imeAction = ImeAction.Next
                        ) { newPin = it; clearDialogError() }
                        PinField(
                            "تکرار PIN تازه", repeatPin,
                            error = if (dialogErrorField == "repeat") dialogError else null,
                            imeAction = ImeAction.Done, onDone = submit
                        ) { repeatPin = it; clearDialogError() }
                    }
                    if (dialogErrorField == null) {
                        dialogError?.let { Text(PersianFormat.mixed(it), color = Danger, fontSize = 13.sp) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = submit, enabled = mode == "set" || !lockedOut) {
                    Text(
                        when (mode) {
                            "set" -> "روشن کن"
                            "change" -> "تغییر بده"
                            else -> "خاموش کن"
                        },
                        color = if (mode == "disable") Danger else Accent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { closeDialog() }) { Text("انصراف") }
            }
        )
    }
}
