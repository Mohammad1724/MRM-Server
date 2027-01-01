package com.mrm.server.ui.lock

import com.mrm.server.R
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
import com.mrm.server.AppBackground
import com.mrm.server.AppControlShape
import com.mrm.server.AppHeaderTitle
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.Faint
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.Raised
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.fieldColors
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
import com.mrm.server.ui.health.HealthSection
import com.mrm.server.ui.lock.LockScreen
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
internal fun LockScreen(
    security: SecuritySettings,
    onSecurityChange: (SecuritySettings) -> Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var biometricError by remember { mutableStateOf<String?>(null) }
    var showForgottenPin by remember { mutableStateOf(false) }
    val pinFocusRequester = remember { FocusRequester() }
    val biometricAvailable = remember(activity) {
        activity != null && BiometricUnlock.isAvailable(activity)
    }
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    val lockedOut = PinLock.isLockedOut(security, nowSeconds)
    LaunchedEffect(security.lockedUntilEpochSeconds) {
        nowSeconds = System.currentTimeMillis() / 1000
        while (System.currentTimeMillis() / 1000 < security.lockedUntilEpochSeconds) {
            delay(1000)
            nowSeconds = System.currentTimeMillis() / 1000
        }
    }
    fun unlock() {
        if (onSecurityChange(PinLock.clearAttempts(security))) {
            onUnlocked()
        } else {
            pinError = context.getString(R.string.lock_unlock_save_failed)
        }
    }
    fun tryPin() {
        val now = System.currentTimeMillis() / 1000
        if (PinLock.isLockedOut(security, now)) return
        // The Done key can fire below the minimum length; that is an
        // incomplete entry, not a wrong PIN, and must not spend an attempt.
        if (pin.length !in PinLock.MIN_LENGTH..PinLock.MAX_LENGTH) {
            pinError = context.getString(R.string.lock_pin_length_invalid)
            return
        }
        if (PinLock.verify(pin, security.pinSalt, security.pinHash)) {
            unlock()
        } else {
            val updated = PinLock.failedAttempt(security, now)
            val failed = updated.failedAttempts
            val wait = PinLock.lockoutSeconds(failed)
            val saved = onSecurityChange(updated)
            nowSeconds = now
            pin = ""
            if (wait > 0) biometricError = null
            pinError = when {
                wait > 0 -> PersianFormat.mixed(
                    context.getString(R.string.lock_wrong_pin_wait, PersianFormat.digits(wait.toInt()))
                )
                failed >= 3 -> PersianFormat.mixed(
                    context.getString(R.string.lock_wrong_pin_attempts, PersianFormat.digits(5))
                )
                else -> PersianFormat.mixed(context.getString(R.string.lock_wrong_pin))
            }
            if (!saved) pinError += " " + context.getString(R.string.lock_attempt_limit_save_failed)
        }
    }
    // Offer biometrics immediately when enabled — but never while the
    // PIN lockout is running: a lockout must close every sign-in path.
    // When biometrics cannot be offered, focus the PIN field instead.
    LaunchedEffect(Unit) {
        if (!lockedOut && security.biometricEnabled && activity != null && biometricAvailable) {
            BiometricUnlock.prompt(activity, onSuccess = { unlock() },
                onError = { biometricError = it })
        } else if (!lockedOut) {
            pinFocusRequester.requestFocus()
        }
    }
    if (showForgottenPin) {
        AlertDialog(
            onDismissRequest = { showForgottenPin = false },
            containerColor = MrmColors.ElevatedSurface,
            titleContentColor = MrmColors.PrimaryText,
            textContentColor = MrmColors.SecondaryText,
            title = { Text(stringResource(R.string.lock_recovery_title), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    stringResource(R.string.lock_recovery_body),
                    fontSize = 13.sp, lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgottenPin = false }) {
                    Text(stringResource(R.string.lock_understood), color = Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        )
    }
    Column(
        Modifier.fillMaxSize().background(AppBackground).statusBarsPadding()
            .navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Decorative next to the title: null so TalkBack does not read «قفل» twice.
        Icon(
            Icons.Default.Lock, null, tint = Accent,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.semantics { heading() }) {
            AppHeaderTitle(PersianFormat.mixed(stringResource(R.string.lock_locked_title)), centered = true)
        }
        Text(
            stringResource(R.string.lock_prompt),
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 440.dp)
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = {
                pin = it.filter(Char::isDigit).take(PinLock.MAX_LENGTH)
                pinError = null
                biometricError = null
            },
            label = { Text("PIN") },
            singleLine = true,
            enabled = !lockedOut,
            isError = pinError != null,
            supportingText = {
                Text(
                    pinError ?: PersianFormat.mixed(stringResource(R.string.lock_pin_hint)),
                    color = if (pinError != null) Danger else Muted
                )
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { tryPin() }),
            colors = fieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                .focusRequester(pinFocusRequester)
        )
        // Reserved message slot: biometric/lockout notes appear here without
        // pushing the unlock button down. The lockout countdown updates every
        // second, so its semantics are one static polite announcement instead
        // of a live region repeating the number.
        Box(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(min = 48.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                lockedOut -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clearAndSetSemantics {
                        // clearAndSetSemantics is not a composable scope: ask the
                        // context for the string instead of stringResource.
                        contentDescription =
                            context.getString(R.string.lock_locked_out_desc)
                        liveRegion = LiveRegionMode.Polite
                    }
                ) {
                    Text(
                        PersianFormat.mixed(
                            stringResource(
                                R.string.lock_locked_out_wait,
                                PersianFormat.digits(
                                    (security.lockedUntilEpochSeconds - nowSeconds).coerceAtLeast(1).toInt()
                                )
                            )
                        ),
                        color = Warn, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                }
                biometricError != null -> Text(
                    biometricError.orEmpty(), color = Danger, fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                security.biometricEnabled && !biometricAvailable -> Text(
                    stringResource(R.string.lock_biometric_unavailable),
                    color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { tryPin() },
            enabled = !lockedOut && pin.length >= PinLock.MIN_LENGTH,
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(min = 48.dp),
            shape = AppControlShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent, contentColor = AccentInk,
                disabledContainerColor = Raised, disabledContentColor = Faint
            )
        ) {
            Text(stringResource(R.string.lock_unlock), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        if (security.biometricEnabled && biometricAvailable) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (!lockedOut) {
                        activity?.let { host ->
                            BiometricUnlock.prompt(host, onSuccess = { unlock() },
                                onError = { biometricError = it })
                        }
                    }
                },
                // Closed during a PIN lockout (user decision): every
                // sign-in path waits with the countdown above.
                enabled = !lockedOut,
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(min = 48.dp),
                shape = AppControlShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = TextPrimary, disabledContentColor = Faint
                )
            ) {
                Icon(Icons.Default.Fingerprint, null, tint = LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.lock_unlock_biometric), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { showForgottenPin = true },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(
                stringResource(R.string.lock_forgot_pin), color = Accent,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}
