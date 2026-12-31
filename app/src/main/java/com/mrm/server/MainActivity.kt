package com.mrm.server

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mrm.server.model.*
import com.mrm.server.operation.OperationCenter
import com.mrm.server.operation.OperationImpact
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationStart
import com.mrm.server.operation.ProcessStateRegistry
import com.mrm.server.operation.rememberOperationHost
import com.mrm.server.operation.rememberProcessState
import com.mrm.server.health.HealthScheduler
import com.mrm.server.security.BiometricUnlock
import com.mrm.server.security.CredentialVault
import com.mrm.server.security.VaultRead
import com.mrm.server.ssh.HostKeyPins
import com.mrm.server.ssh.JschSshClient
import com.mrm.server.ssh.SshResult
import com.mrm.server.ui.dashboard.DashboardHeader
import com.mrm.server.ui.dashboard.DashboardResourcesCard
import com.mrm.server.ui.dashboard.DashboardHero
import com.mrm.server.ui.dashboard.DashboardTool
import com.mrm.server.ui.dashboard.DashboardToolsCard
import com.mrm.server.ui.designsystem.ConfirmationDialog
import com.mrm.server.ui.designsystem.ErrorState
import com.mrm.server.ui.designsystem.LoadingState
import com.mrm.server.ui.designsystem.MrmAppColors
import com.mrm.server.ui.designsystem.mrmMotionEnabled
import com.mrm.server.ui.designsystem.mrmScreenTransition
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
import com.mrm.server.ui.designsystem.IconButton as MrmIconButton
import com.mrm.server.ui.designsystem.StatusBadge
import com.mrm.server.ui.files.FileActionBar
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.files.FileBreadcrumb
import com.mrm.server.ui.files.FileClipboardBar
import com.mrm.server.ui.files.FileEntryCard
import com.mrm.server.ui.files.FileSearchBar
import com.mrm.server.ui.files.FileDiskBar
import com.mrm.server.ui.files.FileSortRow
import com.mrm.server.ui.files.FileTransferCard
import com.mrm.server.ui.files.FilesEmptyState
import com.mrm.server.ui.files.FilesHeader
import com.mrm.server.ui.files.FilesSectionHeader
import com.mrm.server.ui.update.RawLogTerminal
import com.mrm.server.ui.update.UpdateRadarCard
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID

// Action-first home (approved 2026-12-24) plus the graphical file
// manager. The rest of the app keeps the navy/neon-orange system;
// no purple glass returns.
//
// Phase A (UI audit): every colour below now comes from MrmAppColors in the
// design system. The local names are kept so no call site changes, and the hex
// values are unchanged, so this is a pure de-duplication: 26 literals lived in
// this file and the same roles were being re-declared in the terminal too.
private val Bg = MrmAppColors.Background
private val Surface = MrmAppColors.Surface
private val Raised = MrmAppColors.Raised
private val Line = MrmAppColors.Border
private val LineSoft = MrmAppColors.BorderSoft
private val TextPrimary = MrmAppColors.TextStrong
private val Muted = MrmAppColors.TextMuted
private val Faint = MrmAppColors.TextQuiet
private val Accent = MrmAppColors.Accent
private val AccentInk = MrmAppColors.OnAccent
private val AccentSoft = MrmAppColors.AccentContainer
private val Warn = MrmAppColors.Warning
private val Danger = MrmAppColors.Error
private val DangerLine = MrmAppColors.ErrorBorder
private val AccentButton = MrmAppColors.Accent
private val SuccessGreen = MrmAppColors.Success
private val TermText = MrmAppColors.TerminalText
private val TermBg = MrmAppColors.TerminalBackground
private val Mono = FontFamily.Monospace
private val LivingBg = MrmAppColors.Background
private val LivingSurface = MrmAppColors.Surface
private val LivingRaised = MrmAppColors.CardRaised
private val LivingLine = MrmAppColors.CardBorder
private val LivingMuted = MrmAppColors.CardTextMuted
private val LivingBright = MrmAppColors.Accent
private val AppBackgroundTop = MrmAppColors.GradientTop
private val AppBackgroundBottom = MrmAppColors.GradientBottom
private val AppBackground = Brush.verticalGradient(
    listOf(AppBackgroundTop, AppBackgroundBottom)
)
private val AppControlShape = MrmAppShapes.Control
private val AppCardShape = MrmAppShapes.Card
private const val PROFILE_STORE_ID = "server_profiles_v1"

/**
 * Vazirmatn is fetched into generated font resources by CI
 * (tools/fetch_vazirmatn.py) because the binary files cannot travel
 * through the repository push route. Resolving by name keeps local
 * builds without those generated files compiling and running: they
 * fall back to the system sans-serif instead of crashing. A partial
 * family also falls back as a whole, so weights never mix two faces.
 * Terminal output and measured numbers stay monospace by design.
 */
private fun vazirmatnFamily(context: Context): FontFamily {
    val weights = listOf(
        "vazirmatn_regular" to FontWeight.Normal,
        "vazirmatn_medium" to FontWeight.Medium,
        "vazirmatn_semibold" to FontWeight.SemiBold,
        "vazirmatn_bold" to FontWeight.Bold
    )
    val fonts = weights.map { (name, weight) ->
        val id = context.resources.getIdentifier(name, "font", context.packageName)
        if (id == 0) return FontFamily.SansSerif
        Font(id, weight)
    }
    return FontFamily(fonts)
}

/**
 * One type scale for the whole app. Persian needs more line height
 * than Latin defaults, and letter-spacing must stay zero so joined
 * Persian letters are never pulled apart.
 */
private fun appTypography(family: FontFamily): Typography {
    fun style(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
        fontFamily = family,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        fontWeight = weight,
        letterSpacing = 0.sp
    )
    return Typography(
        displayLarge = style(32, 42, FontWeight.Bold),
        displayMedium = style(28, 38, FontWeight.Bold),
        displaySmall = style(24, 34, FontWeight.Bold),
        headlineLarge = style(24, 34, FontWeight.Bold),
        headlineMedium = style(20, 30, FontWeight.Bold),
        headlineSmall = style(18, 28, FontWeight.SemiBold),
        titleLarge = style(18, 28, FontWeight.Bold),
        titleMedium = style(16, 24, FontWeight.SemiBold),
        titleSmall = style(14, 21, FontWeight.SemiBold),
        bodyLarge = style(15, 24, FontWeight.Normal),
        bodyMedium = style(13, 20, FontWeight.Normal),
        bodySmall = style(12, 19, FontWeight.Normal),
        labelLarge = style(14, 20, FontWeight.Bold),
        labelMedium = style(12, 17, FontWeight.SemiBold),
        labelSmall = style(11, 16, FontWeight.SemiBold)
    )
}

// Secret paths / panel ports must not come from the predictable
// default Random; SecureRandom is thread-safe and shared.
private val secureRandom = SecureRandom()
private fun secureRandomPort(): Int = 10000 + secureRandom.nextInt(50001)
private fun secureRandomPath(length: Int = 14): String {
    val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    return buildString(length) {
        repeat(length) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
    }
}

enum class Screen {
    HOME, SERVERS, ADD, EDIT, DETAIL, FILES, TERMINAL, PANELS, TUNNELS, SETTINGS,
    HEALTH, SERVICES, MAINTENANCE, BACKUP, MORE
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = CredentialVault(this)
        // Host-key pins live in the vault; register before any SSH use so
        // first connections record (TOFU) and later ones enforce the pin.
        HostKeyPins.register(
            // A corrupt pin fails closed: the sentinel never matches a
            // presented fingerprint, so the verdict is CHANGED and the
            // connection aborts instead of re-trusting on first use.
            provider = { serverId ->
                when (val read = vault.readState(HostKeys.vaultId(serverId))) {
                    is VaultRead.Ok -> read.value
                    VaultRead.Missing -> null
                    VaultRead.Corrupt -> "CORRUPT"
                }
            },
            learner = { serverId, fingerprint, _ ->
                vault.put(HostKeys.vaultId(serverId), fingerprint)
            }
        )
        // Phase 2 (CR-01): long operations are owned by the process, not by a
        // composition. Install the foreground-service bridge once, before any
        // screen can start an operation.
        OperationCenter.install(applicationContext)
        // Screenshot/recents protection applies from the first frame.
        // Fresh installs (no stored settings) default it ON; a corrupt
        // entry also fails closed. Stored settings are never rewritten.
        val security = when (val read = vault.readState(SecuritySettings.VAULT_ID)) {
            is VaultRead.Ok -> SecuritySettingsCodec.decode(read.value)
            VaultRead.Missing -> SecuritySettings(flagSecure = true)
            VaultRead.Corrupt -> SecuritySettings.recovery()
        }
        if (security.flagSecure) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        val fontFamily = vazirmatnFamily(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    onPrimary = AccentInk,
                    primaryContainer = AccentSoft,
                    onPrimaryContainer = Accent,
                    secondary = Accent,
                    onSecondary = AccentInk,
                    secondaryContainer = Raised,
                    onSecondaryContainer = TextPrimary,
                    tertiary = Warn,
                    onTertiary = Bg,
                    tertiaryContainer = Raised,
                    onTertiaryContainer = Warn,
                    background = AppBackgroundBottom,
                    onBackground = TextPrimary,
                    surface = Surface,
                    onSurface = TextPrimary,
                    surfaceVariant = Raised,
                    onSurfaceVariant = Muted,
                    surfaceTint = Surface,
                    inverseSurface = TextPrimary,
                    inverseOnSurface = Bg,
                    inversePrimary = AccentInk,
                    outline = Line,
                    outlineVariant = LineSoft,
                    error = Danger,
                    onError = Bg,
                    errorContainer = MrmAppColors.ErrorContainer,
                    onErrorContainer = Danger
                ),
                typography = appTypography(fontFamily),
                shapes = Shapes(
                    extraSmall = RoundedCornerShape(8.dp),
                    small = AppControlShape,
                    medium = AppCardShape,
                    large = RoundedCornerShape(16.dp),
                    extraLarge = RoundedCornerShape(20.dp)
                )
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    // Plain Text calls carry explicit sizes/weights all
                    // over the app. Keep Vazirmatn and a relative Persian
                    // line height universal without overriding their sizes
                    // or colours; explicit line heights still win.
                    ProvideTextStyle(
                        TextStyle(
                            fontFamily = fontFamily,
                            letterSpacing = 0.sp,
                            lineHeight = 1.5.em
                        )
                    ) {
                        MrmServerApp(vault)
                    }
                }
            }
        }
    }
}

@Composable
fun MrmServerApp(vault: CredentialVault) {
    // Screen + selection survive process death (saved as plain name/id
    // strings); the live objects are re-resolved from persisted data.
    var savedScreenName by rememberSaveable { mutableStateOf(Screen.HOME.name) }
    var screen by remember {
        mutableStateOf(
            runCatching { Screen.valueOf(savedScreenName) }.getOrDefault(Screen.HOME)
        )
    }
    LaunchedEffect(screen) { savedScreenName = screen.name }
    // A section page running a server task locks visible navigation
    // (header back + dock), matching the sections' system-Back guard:
    // leaving mid-upgrade/restore would lose polling and status while
    // the detached task keeps running.
    var sectionBusy by remember { mutableStateOf(false) }
    var toolPageOpen by remember { mutableStateOf(false) }
    // Home's read-only maintenance probe is handed to the maintenance
    // page so «دیدن فهرست آپدیت‌ها» shows the same list immediately
    // instead of probing again and possibly losing it to a timeout.
    var cachedMaintenance by remember {
        mutableStateOf<Pair<String, MaintenanceState>?>(null)
    }
    LaunchedEffect(screen) {
        if (screen !in listOf(
                Screen.HEALTH, Screen.SERVICES, Screen.MAINTENANCE, Screen.BACKUP
            )
        ) sectionBusy = false
    }
    var savedSelectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var moreOrigin by rememberSaveable { mutableStateOf(false) }
    // Persistent list: profiles (including proxy credentials) are stored
    // only as CredentialVault ciphertext; SSH passwords stay per-server
    // vault entries. No sample servers are ever seeded.
    var servers by remember {
        mutableStateOf(ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID)))
    }
    // Start on the first persisted server: panels/tunnels/settings read
    // the list directly, so a null selection made only the terminal tab
    // claim no server exists while the saved server was right there.
    var selected by remember { mutableStateOf(servers.resolveSelected(savedSelectedId)) }
    LaunchedEffect(selected?.id) { savedSelectedId = selected?.id }
    val appContext = LocalContext.current
    val initialSecurityRead = remember { vault.readState(SecuritySettings.VAULT_ID) }
    // Present-but-undecryptable security settings fail closed: the app
    // starts locked with a recovery message, never silently unlocked
    // with the PIN forgotten. Missing settings = fresh install, where
    // screenshot protection defaults on.
    val securityCorrupt = initialSecurityRead is VaultRead.Corrupt
    var security by remember {
        mutableStateOf(
            when (initialSecurityRead) {
                is VaultRead.Ok -> SecuritySettingsCodec.decode(initialSecurityRead.value)
                VaultRead.Missing -> SecuritySettings(flagSecure = true)
                VaultRead.Corrupt -> SecuritySettings.recovery()
            }
        )
    }
    var locked by remember { mutableStateOf(securityCorrupt || security.requiresRecovery || security.effectiveLockEnabled) }
    fun saveSecurity(updated: SecuritySettings): Boolean {
        val cleaned = updated.sanitized()
        if (cleaned.requiresRecovery) return false
        val saved = runCatching {
            vault.put(SecuritySettings.VAULT_ID, SecuritySettingsCodec.encode(cleaned))
        }.getOrDefault(false)
        if (saved || PinLock.onlyAttemptsChanged(security, cleaned)) security = cleaned
        return saved
    }
    // Auto-lock: remember when the app left the foreground; on return,
    // re-lock if the chosen timeout passed (0 = immediately).
    var backgroundedAt by remember { mutableStateOf<Long?>(null) }
    val activity = appContext as? FragmentActivity
    DisposableEffect(activity, security.autoLockMinutes, security.effectiveLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP ->
                    backgroundedAt = SystemClock.elapsedRealtime()
                Lifecycle.Event.ON_START -> {
                    if (security.effectiveLockEnabled && PinLock.shouldAutoLock(
                            backgroundedAt, SystemClock.elapsedRealtime(),
                            security.autoLockMinutes
                        )
                    ) locked = true
                    backgroundedAt = null
                }
                else -> Unit
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        HealthScheduler.apply(
            appContext, HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
        )
    }
    fun persist(updated: List<ServerProfile>) {
        servers = updated
        // Keep the selection pointing at the fresh copy, or at another
        // saved server after a delete; null only when none remain.
        selected = updated.resolveSelected(selected?.id)
        vault.put(PROFILE_STORE_ID, ServerProfileCodec.encode(updated))
    }
    fun backFromNested() {
        screen = if (moreOrigin) Screen.MORE else Screen.HOME
        moreOrigin = false
    }
    fun upsert(profile: ServerProfile) {
        val previous = servers.firstOrNull { it.id == profile.id }
        if (previous != null && (previous.host != profile.host ||
                previous.port != profile.port || previous.username != profile.username)
        ) {
            // The shared update count and health report belonged to
            // the old endpoint; keeping either would resurrect the
            // two-different-numbers defect after an edit.
            vault.remove(UpdateCountKeys.vaultId(profile.id))
            vault.remove(HealthKeys.latest(profile.id))
            vault.remove(HealthKeys.history(profile.id))
            vault.remove(HealthKeys.alerts(profile.id))
            vault.remove(OperationHistoryCodec.vaultId(profile.id))
        }
        persist(if (servers.any { it.id == profile.id }) {
            servers.map { if (it.id == profile.id) profile else it }
        } else servers + profile)
        selected = profile
    }

    if (securityCorrupt || security.requiresRecovery) {
        CorruptSecurityLockScreen()
        return
    }
    if (locked && security.effectiveLockEnabled) {
        LockScreen(
            security = security,
            onSecurityChange = { saveSecurity(it) },
            onUnlocked = { locked = false }
        )
        return
    }

    BackHandler(enabled = !sectionBusy && screen in listOf(
        Screen.PANELS, Screen.TUNNELS, Screen.FILES, Screen.MORE
    )) {
        moreOrigin = false
        screen = Screen.HOME
    }

    Box(Modifier.fillMaxSize().background(AppBackground), contentAlignment = Alignment.TopCenter) {
        // Phase E (responsive): the column stops growing at a readable width and
        // centres on wider windows. It is a maximum, so a phone renders exactly
        // as before; the gradient background still fills the whole window.
        // Keep every screen title below the status bar.
        Column(
            Modifier.widthIn(max = MrmBreakpoints.MaxContentWidth).fillMaxWidth()
                .fillMaxHeight().statusBarsPadding().navigationBarsPadding()
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // Phase D (motion): one purposeful transition for every screen
                // change. The system's "remove animations" setting turns it into
                // the instant cut the app had before, so nothing is animated for
                // a user who asked for no motion. The when block reads no state
                // besides the destination, so only the destination is animated.
                val motionEnabled = mrmMotionEnabled()
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { mrmScreenTransition(motionEnabled) },
                    label = "screen"
                ) { activeScreen ->
                    when (activeScreen) {
                    Screen.SERVERS -> ServersScreen(
                        servers,
                        onAdd = { screen = Screen.ADD },
                        onBack = { backFromNested() },
                        backDescription = if (moreOrigin) "برگشت به بیشتر" else "برگشت به خانه"
                    ) {
                        selected = it; moreOrigin = false; screen = Screen.HOME
                    }
                    Screen.ADD -> AddServerScreen(
                        vault = vault,
                        onBack = { screen = Screen.SERVERS }
                    ) { profile -> upsert(profile); moreOrigin = false; screen = Screen.HOME }
                    Screen.EDIT -> selected?.let { current ->
                        AddServerScreen(
                            vault = vault,
                            initial = current,
                            onBack = { screen = Screen.HOME }
                        ) { profile -> upsert(profile); screen = Screen.HOME }
                    } ?: EmptyServersScreen { screen = Screen.ADD }
                    Screen.HOME, Screen.DETAIL -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerDetailScreen(
                            server = current,
                            vault = vault,
                            servers = servers,
                            onSelectServer = { picked ->
                                selected = picked; moreOrigin = false; screen = Screen.HOME
                            },
                            onUpdated = { updated -> upsert(updated) },
                            onBack = { moreOrigin = false; screen = Screen.SERVERS },
                            onEdit = { moreOrigin = false; screen = Screen.EDIT },
                            onMaintenance = { selected = current; screen = Screen.MAINTENANCE },
                            onToolPageChange = { toolPageOpen = it },
                            onMaintenanceState = { state ->
                                cachedMaintenance = state?.let { current.id to it }
                            },
                            onDelete = {
                                vault.remove(current.id)
                                vault.remove(HostKeys.vaultId(current.id))
                                vault.remove("panel_admin_${current.id}")
                                vault.remove("backup_pass_${current.id}")
                                vault.remove(HealthKeys.history(current.id))
                                vault.remove(HealthKeys.latest(current.id))
                                vault.remove(HealthKeys.alerts(current.id))
                                vault.remove(UpdateCountKeys.vaultId(current.id))
                                vault.remove(OperationHistoryCodec.vaultId(current.id))
                                // Panel/tunnel handovers whose ids embed
                                // a panel/tunnel name must not orphan.
                                vault.purgeServerSecrets(current.id)
                                // Phase 2 (CR-01): the process-owned screen
                                // and operation state of a deleted server must
                                // not outlive it.
                                OperationCenter.cancelServer(current.id)
                                ProcessStateRegistry.clearForServer(current.id)
                                // persist() re-resolves the selection to a
                                // remaining server (or null if none remain).
                                persist(servers.filterNot { it.id == current.id })
                                moreOrigin = false
                                screen = if (servers.size > 1) Screen.HOME else Screen.SERVERS
                            },
                            onTerminal = { moreOrigin = false; screen = Screen.TERMINAL }
                        )
                    } ?: EmptyServersScreen("خانه") { screen = Screen.ADD }
                    Screen.FILES -> servers.resolveSelected(selected?.id)?.let {
                        FileManagerScreen(it, vault) { screen = Screen.HOME }
                    } ?: EmptyServersScreen("فایل‌ها") { screen = Screen.ADD }
                    Screen.HEALTH -> servers.resolveSelected(selected?.id)?.let { current ->
                        HealthPage(
                            server = current,
                            vault = vault,
                            onUpdated = { updated -> upsert(updated) },
                            backEnabled = !sectionBusy,
                            onBusyChange = { sectionBusy = it },
                            onBack = { screen = Screen.HOME }
                        )
                    } ?: EmptyServersScreen("سلامت") { screen = Screen.ADD }
                    Screen.SERVICES -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = "سرویس‌ها و لاگ‌ها",
                            subtitle = current.name,
                            icon = Icons.Default.Apps,
                            backEnabled = !sectionBusy,
                            onBack = { screen = Screen.HOME }
                        ) {
                            ServicesLogsSection(
                                current, vault, autoLoad = true,
                                onBusyChange = { sectionBusy = it }
                            )
                        }
                    } ?: EmptyServersScreen("سرویس‌ها") { screen = Screen.ADD }
                    Screen.MAINTENANCE -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = "نگهداری سرور",
                            subtitle = "پاک‌سازی، امنیت و کارهای سرور",
                            icon = Icons.Default.Build,
                            backEnabled = !sectionBusy,
                            onBack = { screen = Screen.HOME }
                        ) {
                            MaintenanceSection(
                                server = current,
                                vault = vault,
                                initialState = cachedMaintenance
                                    ?.takeIf { it.first == current.id }?.second,
                                autoLoad = true,
                                sharedUpdates = UpdateCountCodec.decode(
                                    vault.get(UpdateCountKeys.vaultId(current.id))
                                )?.count,
                                onBusyChange = { sectionBusy = it },
                                onStateChange = { state ->
                                    cachedMaintenance = state?.let { current.id to it }
                                },
                                onUpdatesChange = { updates, startedAt ->
                                    val existing = UpdateCountCodec.decode(
                                        vault.get(UpdateCountKeys.vaultId(current.id))
                                    )
                                    val winner = UpdateCountCodec.newer(
                                        existing,
                                        UpdateCountSnapshot(updates, startedAt)
                                    )
                                    vault.put(
                                        UpdateCountKeys.vaultId(current.id),
                                        UpdateCountCodec.encode(winner)
                                    )
                                }
                            )
                        }
                    } ?: EmptyServersScreen("کارهای سرور") { screen = Screen.ADD }
                    Screen.BACKUP -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = "بکاپ و ریستور",
                            subtitle = current.name,
                            icon = Icons.Default.Backup,
                            backEnabled = !sectionBusy,
                            onBack = { screen = Screen.HOME }
                        ) {
                            BackupSection(
                                current, vault, autoLoad = true,
                                onBusyChange = { sectionBusy = it }
                            )
                        }
                    } ?: EmptyServersScreen("بکاپ") { screen = Screen.ADD }
                    Screen.TERMINAL -> servers.resolveSelected(selected?.id)?.let {
                        TerminalScreen(
                            it, vault, onBack = { backFromNested() },
                            backDescription = if (moreOrigin) "برگشت به بیشتر" else "برگشت به سرور"
                        )
                    } ?: EmptyServersScreen("ترمینال") { screen = Screen.ADD }
                    Screen.PANELS -> PanelsScreen(
                        servers = servers,
                        initialServer = selected,
                        vault = vault,
                        onSelectServer = { selected = it },
                        onAddServer = { screen = Screen.ADD },
                        onServerUpdated = { upsert(it) }
                    )
                    Screen.TUNNELS -> TunnelsScreen(
                        servers = servers,
                        initialServer = selected,
                        vault = vault,
                        onSelectServer = { selected = it },
                        onAddServer = { screen = Screen.ADD }
                    )
                    Screen.MORE -> MoreScreen(
                        onSettings = { moreOrigin = true; screen = Screen.SETTINGS },
                        onTerminal = {
                            moreOrigin = true
                            if (servers.resolveSelected(selected?.id) != null) {
                                screen = Screen.TERMINAL
                            } else screen = Screen.SERVERS
                        },
                        onServers = { moreOrigin = true; screen = Screen.SERVERS }
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        servers, vault, security, onSecurityChange = { saveSecurity(it) },
                        onBack = { moreOrigin = false; screen = Screen.MORE }
                    )
                    }
                }
            }
            // Horizontal bottom dock ONLY (flat bar, hairline top border). It hides
            // on the add-server form and whenever the keyboard is open, so
            // it never covers fields or the submit button.
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (screen != Screen.ADD && screen != Screen.EDIT && !imeVisible && !toolPageOpen) {
                HorizontalDock(screen, enabled = !sectionBusy) { destination ->
                    moreOrigin = false
                    if (destination == Screen.HOME || destination == Screen.FILES) {
                        selected = servers.resolveSelected(selected?.id)
                    }
                    screen = destination
                }
            }
        }
    }
}

/**
 * Phase 2.2.1 (R9): one wording for a start that the server-wide lock refused.
 *
 * Since every mutating operation now needs a server that is free of running or
 * unresolved sensitive work, a refusal can reach screens that used to ignore the
 * return value. Returning the message here keeps those screens from silently
 * doing nothing, without touching their layout.
 */
private fun blockedByServerLock(start: OperationStart): String? {
    if (start !is OperationStart.FamilyBusy) return null
    val prior = start.snapshot
    return if (prior.phase == OperationPhase.UNKNOWN) {
        "وضعیت عملیات قبلی روی این سرور نامعلوم است (${PersianFormat.isolate(prior.title)})؛ " +
            "اول «بررسی دوباره» را بزن تا قفل آزاد شود."
    } else {
        "یک عملیات حساس دیگر روی این سرور در حال اجراست (${PersianFormat.isolate(prior.title)})؛ " +
            "تا پایانش صبر کن."
    }
}

@Composable
private fun HorizontalDock(
    current: Screen,
    enabled: Boolean = true,
    onSelect: (Screen) -> Unit
) {
    // Section dock (stage 1, 1.4.0): server tools, panels, tunnels,
    // files, more. Settings/terminal/servers live under «بیشتر».
    val items = listOf(
        Triple(Screen.HOME, Icons.Default.Speed, "ابزار سرور"),
        Triple(Screen.PANELS, Icons.Default.Dashboard, "پنل‌ها"),
        Triple(Screen.TUNNELS, Icons.Default.Hub, "تانل‌ها"),
        Triple(Screen.FILES, Icons.Default.Folder, "فایل‌ها"),
        Triple(Screen.MORE, Icons.Default.Apps, "بیشتر")
    )
    Box(
        Modifier.fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
    ) {
        Row(
            Modifier.widthIn(max = MrmBreakpoints.MaxContentWidth).fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MrmAppColors.Surface)
                .border(1.dp, MrmAppColors.CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            items.forEach { (screen, icon, label) ->
                val active = current == screen ||
                    (screen == Screen.HOME && current in listOf(
                        Screen.DETAIL, Screen.HEALTH, Screen.SERVICES,
                        Screen.MAINTENANCE, Screen.BACKUP
                    )) ||
                    (screen == Screen.MORE && current in listOf(
                        Screen.SERVERS, Screen.ADD, Screen.EDIT,
                        Screen.TERMINAL, Screen.SETTINGS
                    ))
                val itemColor = when {
                    !enabled -> if (active) LivingMuted else Faint
                    active -> LivingBright
                    else -> LivingMuted
                }
                val itemBackground = when {
                    !active -> Color.Transparent
                    enabled -> MrmAppColors.Raised
                    else -> LivingRaised
                }
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(itemBackground)
                        .semantics {
                            selected = active
                            if (!enabled) disabled()
                        }
                        .clickable(
                            enabled = enabled,
                            onClickLabel = label,
                            role = Role.Tab
                        ) {
                            onSelect(screen)
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        icon, null,
                        tint = itemColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        label,
                        color = itemColor,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// These private wrappers deliberately shadow Material's default pill buttons
// in this file. All existing call sites inherit the same corner and touch target;
// callers still control enabled state, colours and explicit layout.
@Composable
private fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AppControlShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    androidx.compose.material3.Button(
        onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = shape, colors = colors, contentPadding = contentPadding, content = content
    )
}

@Composable
private fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AppControlShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = shape, colors = colors, contentPadding = contentPadding, content = content
    )
}

@Composable
private fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AppControlShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    androidx.compose.material3.TextButton(
        onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = shape, colors = colors, contentPadding = contentPadding, content = content
    )
}

@Composable
private fun SurfaceCard(
    modifier: Modifier = Modifier,
    contentPadding: Int = 12,
    plain: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.then(
            if (plain) Modifier else Modifier.clip(AppCardShape).background(Surface)
                .border(1.dp, Line, AppCardShape)
        ).padding(contentPadding.dp),
        content = content
    )
}

/** Shared page titles: 24sp for pages, 20sp for nested install wizards. */
@Composable
private fun AppHeaderTitle(
    title: String,
    compact: Boolean = false,
    centered: Boolean = false
) {
    Text(
        title,
        color = TextPrimary,
        style = if (compact) MaterialTheme.typography.headlineMedium
            else MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start
    )
}

/** One header shell; each page keeps its own actions and navigation callbacks. */
@Composable
private fun AppPageHeader(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = LivingMuted,
    icon: ImageVector? = null,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    backDescription: String = "برگشت",
    compact: Boolean = false,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                enabled = backEnabled,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                    .background(LivingRaised)
                    .border(1.dp, LivingLine, RoundedCornerShape(16.dp))
            ) {
                Icon(
                    Icons.Default.ArrowForward, backDescription,
                    tint = if (backEnabled) TextPrimary else Faint
                )
            }
        }
        if (icon != null) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                    .background(AccentSoft)
                    .border(1.dp, MrmAppColors.WarningBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = LivingBright, modifier = Modifier.size(25.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            AppHeaderTitle(title, compact = compact)
            subtitle?.let {
                Text(
                    it, color = subtitleColor,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }
        }
        if (actions != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { actions() }
        }
    }
}

@Composable
private fun ServersScreen(
    servers: List<ServerProfile>,
    onAdd: () -> Unit,
    onBack: (() -> Unit)? = null,
    backDescription: String = "برگشت به خانه",
    onOpen: (ServerProfile) -> Unit
) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(
            title = "سرورها",
            onBack = onBack,
            backDescription = backDescription,
            actions = {
                // The empty state already has the one add button; only show
                // this compact add action once the list has servers.
                if (servers.isNotEmpty()) {
                    IconButton(
                        onClick = onAdd,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Accent)
                    ) {
                        Icon(Icons.Default.Add, "افزودن سرور", tint = AccentInk)
                    }
                }
            }
        )
        if (servers.isNotEmpty()) {
            // Honest fleet summary derived only from saved profiles, so a
            // single-server list does not leave half the screen blank.
            val online = servers.count { it.status == ServerStatus.ONLINE }
            val panels = servers.count { it.panel != null }
            val warnings = servers.count {
                it.status == ServerStatus.WARNING || it.status == ServerStatus.OFFLINE ||
                    (it.diskPercent ?: 0) >= 90 || (it.ramPercent ?: 0) >= 90
            }
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniMetric("سرورها", PersianFormat.isolate(PersianFormat.digits(servers.size)), Modifier.weight(1f))
                    MiniMetric("آنلاین", PersianFormat.isolate(PersianFormat.digits(online)), Modifier.weight(1f))
                    MiniMetric("پنل", PersianFormat.isolate(PersianFormat.digits(panels)), Modifier.weight(1f))
                    MiniMetric("هشدار", PersianFormat.isolate(PersianFormat.digits(warnings)), Modifier.weight(1f))
                }
            }
        }
        if (servers.isEmpty()) {
            // Centre the one useful card instead of leaving the lower half
            // of the screen as a single blank block.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyServersCard(onAdd)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(servers, key = { it.id }) { server ->
                    SurfaceCard(Modifier.fillMaxWidth().clickable { onOpen(server) }, contentPadding = 12) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(server.status)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    PersianFormat.mixed(server.name), color = TextPrimary,
                                    fontWeight = FontWeight.Bold, fontSize = 16.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    PersianFormat.mixed(server.panelLabel), color = Muted, fontSize = 12.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    serverStatusLabel(server.status), color = serverStatusColor(server.status),
                                    fontSize = 12.sp, lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(PersianFormat.latency(server.latencyMs), color = Muted, fontSize = 12.sp, fontFamily = Mono)
                                Text(server.lastCheckedLabel, color = Faint, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniMetric("پردازنده", PersianFormat.percent(server.cpuPercent), Modifier.weight(1f))
                            MiniMetric("رم", PersianFormat.percent(server.ramPercent), Modifier.weight(1f))
                            MiniMetric("دیسک", PersianFormat.percent(server.diskPercent), Modifier.weight(1f))
                        }
                        if (server.diskPercent != null) {
                            Spacer(Modifier.height(8.dp))
                            ResourceBar("", server.diskPercent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(Raised)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            value, color = TextPrimary, fontSize = 14.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.Bold, fontFamily = Mono, maxLines = 1
        )
    }
}

@Composable
private fun EmptyServersCard(onAdd: () -> Unit) {
    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 16) {
        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Raised)
                    .border(1.dp, Line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Storage, null, tint = Accent, modifier = Modifier.size(24.dp)) }
        }
        Text(
            "اولین سرورت را اضافه کن", color = TextPrimary,
            fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp
        )
        Text(
            "نشانی و رمز سرور را بده؛ اتصال را همان‌جا تست می‌کنیم.",
            color = Muted, fontSize = 13.sp, lineHeight = 21.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk)
        ) { Text("افزودن سرور", color = AccentInk, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun EmptyServersScreen(title: String = "سرورها", onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Title must match the tapped tab: the terminal tab used to show
        // «سرورها» over the empty card, which read as the servers tab
        // having lost the saved server.
        AppPageHeader(title = title)
        EmptyServersCard(onAdd)
    }
}

private fun serverStatusLabel(status: ServerStatus): String = when (status) {
    ServerStatus.ONLINE -> "آنلاین"
    ServerStatus.WARNING -> "هشدار"
    ServerStatus.OFFLINE -> "آفلاین"
    ServerStatus.UNKNOWN -> "نامشخص"
}

private fun serverStatusColor(status: ServerStatus): Color = when (status) {
    ServerStatus.ONLINE -> Accent
    ServerStatus.WARNING -> Warn
    ServerStatus.OFFLINE -> Danger
    ServerStatus.UNKNOWN -> Faint
}

@Composable
private fun StatusDot(status: ServerStatus) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(serverStatusColor(status)))
}

@Composable
private fun ResourceBar(label: String, percent: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = Muted, fontSize = 12.sp)
                Text(PersianFormat.percent(percent), color = TextPrimary, fontSize = 12.sp, fontFamily = Mono)
            }
        }
        // Custom bar instead of LinearProgressIndicator: in this RTL layout
        // Alignment.CenterStart is the right edge, so the fill grows from
        // the right (start) towards the left, matching reading direction.
        Box(
            Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(Raised)
        ) {
            Box(
                Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (percent >= 90) Danger else Accent)
            )
        }
    }
}

@Composable
private fun AddServerScreen(
    vault: CredentialVault,
    initial: ServerProfile? = null,
    onBack: () -> Unit,
    onSaved: (ServerProfile) -> Unit
) {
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
            connectionError = "رمز SSH روی گوشی ذخیره نشد؛ سرور ذخیره نمی‌شود. فضای گوشی و قفل امن آن را بررسی کن و دوباره تلاش کن."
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
            title = if (initial == null) "افزودن سرور" else "ویرایش سرور",
            subtitle = if (initial == null) "IP و رمز را بده؛ اتصال را همان‌جا تست می‌کنیم."
                else "تغییرها بعد از تست اتصال ذخیره می‌شوند.",
            onBack = { requestBack() },
            backEnabled = !testing
        )

        Field(
            label = "نام سرور", value = name, placeholder = "مثلاً فرانکفورت",
            error = error("name"), imeAction = ImeAction.Next
        ) { name = it; connectionError = null }
        Field(
            label = "نشانی IP یا دامنه", value = host,
            placeholder = "مثلاً server.example.com",
            supporting = "بدون http و بدون مسیر",
            error = error("host"), keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
        ) { host = it; connectionError = null }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(
                label = "پورت SSH", value = port, placeholder = "22",
                supporting = "معمولاً ${PersianFormat.isolate("۲۲")}", error = error("port"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
            ) { port = it.filter(Char::isDigit).take(5); connectionError = null }
            Field(
                label = "نام کاربری", value = username, placeholder = "root",
                supporting = "معمولاً root", error = error("username"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
            ) { username = it; connectionError = null }
        }
        PasswordField(
            label = "رمز عبور SSH", value = password,
            supporting = "فقط رمزگذاری‌شده روی همین گوشی می‌ماند",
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
                    Text("اتصال از طریق پروکسی", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "فقط وقتی اتصال مستقیم به سرور نمی‌رسد",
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
                        label = "نشانی پروکسی", value = proxyHost,
                        placeholder = "مثلاً 127.0.0.1", error = error("proxyHost"),
                        modifier = Modifier.weight(2f),
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                    ) { proxyHost = it; connectionError = null }
                    Field(
                        label = "پورت پروکسی", value = proxyPort, placeholder = "1080",
                        error = error("proxyPort"), modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                    ) { proxyPort = it.filter(Char::isDigit).take(5); connectionError = null }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        label = "نام کاربری پروکسی (اختیاری)", value = proxyUsername,
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                    ) { proxyUsername = it; connectionError = null }
                    PasswordField(
                        label = "رمز پروکسی (اختیاری)", value = proxyPassword,
                        error = error("proxyPassword"), modifier = Modifier.weight(1f),
                        imeAction = ImeAction.Done
                    ) { proxyPassword = it; connectionError = null }
                }
            }
        }

        if (initial != null) {
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("کلید SSH سرور", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (pinnedFingerprint != null) {
                        Text(
                            "اثر انگشت کلید ثبت شده و در هر اتصال بررسی می‌شود؛ اگر کلید سرور عوض شود اتصال قطع و هشدار داده می‌شود.",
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
                            Text("پاک کردن پین کلید", color = Danger, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            "هنوز کلیدی ثبت نشده؛ در اولین اتصال بعدی اثر انگشت کلید سرور ثبت و از آن به بعد بررسی می‌شود.",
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
                title = { Text("تغییرها ذخیره نشده‌اند", fontWeight = FontWeight.Bold) },
                text = { Text("اگر از این صفحه خارج شوی، اطلاعاتی که وارد کرده‌ای از دست می‌روند.") },
                confirmButton = {
                    TextButton(onClick = { confirmDiscard = false; onBack() }) {
                        Text("خروج بدون ذخیره", color = Danger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDiscard = false }) { Text("ادامهٔ ویرایش", color = Accent) }
                }
            )
        }

        if (confirmPinReset) {
            AlertDialog(
                containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
                onDismissRequest = { confirmPinReset = false },
                title = { Text("پین کلید پاک شود؟") },
                text = {
                    Text("فقط وقتی پاکش کن که خودت سرور را عوض یا سیستم‌عاملش را تازه نصب کرده‌ای. در اتصال بعدی کلید تازه بدون هشدار ثبت می‌شود.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        vault.remove(HostKeys.vaultId(profileId))
                        pinnedFingerprint = null
                        confirmPinReset = false
                    }) { Text("پاک کن", color = Danger) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmPinReset = false }) { Text("انصراف") }
                }
            )
        }

        if (submitted && errors.isNotEmpty()) {
            Text(
                "چند فیلد ناقص یا اشتباه است؛ زیر هر فیلد نوشتم چه چیزی را اصلاح کنی.",
                color = Danger, fontSize = 13.sp
            )
        }
        connectionError?.let {
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Text("اتصال برقرار نشد", color = Danger, fontWeight = FontWeight.Bold)
                Text(it, color = Muted, fontSize = 13.sp)
                Text(
                    "نشانی، پورت، رمز و پروکسی را بررسی کن و دوباره بزن؛ یا سرور را بدون تست ذخیره کن.",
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
                    scope.launch("test", "بررسی اتصال و ورود به سرور") {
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
                                connectionError =
                                    "سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                                    (it.message ?: it.javaClass.simpleName)
                                fail(it.message ?: "اتصال برقرار نشد")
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
                Text(PersianFormat.loading("در حال اتصال و گرفتن آمار…"), color = AccentInk, fontWeight = FontWeight.Bold)
            } else {
                Text(
                    if (connectionError == null) "اتصال و شناسایی خودکار" else "تلاش دوباره",
                    color = AccentInk, fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        if (connectionError != null) {
            OutlinedButton(
                onClick = {
                    submitted = true
                    if (errors.isEmpty()) save(ServerStatus.UNKNOWN, "بدون تست اتصال ذخیره شد")
                },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp)
            ) {
                Text("ذخیره بدون تست", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Surface, labelColor = Muted, iconColor = Muted,
    selectedContainerColor = AccentSoft, selectedLabelColor = Accent,
    selectedLeadingIconColor = Accent,
    disabledContainerColor = Surface, disabledLabelColor = Faint,
    disabledLeadingIconColor = Faint,
    disabledSelectedContainerColor = Raised
)

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
    focusedBorderColor = Accent, unfocusedBorderColor = Line,
    focusedLabelColor = Accent, unfocusedLabelColor = Muted,
    focusedPlaceholderColor = Faint,
    unfocusedPlaceholderColor = Faint,
    focusedSupportingTextColor = Faint,
    unfocusedSupportingTextColor = Faint,
    errorTextColor = TextPrimary,
    errorBorderColor = Danger,
    errorLabelColor = Danger,
    errorSupportingTextColor = Danger,
    errorCursorColor = Danger,
    focusedContainerColor = Surface, unfocusedContainerColor = Surface,
    errorContainerColor = Surface, disabledContainerColor = Surface,
    cursorColor = Accent
)

@Composable
private fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    supporting: String? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    // Latin values (host/domain/email/username/port/path/secret) read
    // left-to-right even inside the RTL form; the Persian label and
    // supporting text keep their RTL paragraph.
    ltr: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        isError = error != null,
        modifier = modifier,
        colors = fieldColors(),
        shape = AppControlShape,
        singleLine = true,
        textStyle = if (ltr) {
            LocalTextStyle.current.copy(
                textDirection = TextDirection.Ltr, textAlign = TextAlign.Start
            )
        } else LocalTextStyle.current,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction)
    )
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    supporting: String? = null,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    // Passwords/secrets are Latin input; LTR by default.
    ltr: Boolean = true,
    onChange: (String) -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        isError = error != null,
        modifier = modifier,
        colors = fieldColors(),
        shape = AppControlShape,
        singleLine = true,
        textStyle = if (ltr) {
            LocalTextStyle.current.copy(
                textDirection = TextDirection.Ltr, textAlign = TextAlign.Start
            )
        } else LocalTextStyle.current,
        visualTransformation = if (visible) VisualTransformation.None
            else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password, imeAction = imeAction
        ),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "پنهان کردن رمز" else "نمایش رمز",
                    tint = Muted
                )
            }
        }
    )
}

/** «آخرین بررسی ۱۴:۵۵» in Persian digits, from the phone clock. */
private fun checkedNowLabel(): String {
    val cal = java.util.Calendar.getInstance()
    return PersianFormat.checkedAt(
        cal.get(java.util.Calendar.HOUR_OF_DAY),
        cal.get(java.util.Calendar.MINUTE)
    )
}

/** «۱۴:۵۵» in Persian digits for a stored epoch-second timestamp. */
private fun epochTimeLabel(epochSeconds: Long): String {
    val cal = java.util.Calendar.getInstance().apply {
        timeInMillis = epochSeconds * 1000
    }
    return PersianFormat.isolate(
        PersianFormat.digits(
            "%02d:%02d".format(
                cal.get(java.util.Calendar.HOUR_OF_DAY),
                cal.get(java.util.Calendar.MINUTE)
            )
        )
    )
}

/**
 * Standalone section routes (including restored screens) share a page shell.
 * From home, services, health and backup use the same sheet as the maintenance tools.
 */
@Composable
private fun ServerSectionPage(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backEnabled: Boolean = true,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    BackHandler(enabled = backEnabled) { onBack() }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppPageHeader(
                title = title,
                subtitle = PersianFormat.isolate(subtitle),
                icon = icon,
                onBack = onBack,
                backEnabled = backEnabled,
                backDescription = "برگشت به خانه"
            )
            content()
        }
    }
}

@Composable
private fun HealthPage(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    backEnabled: Boolean = true,
    onBusyChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    var sharedUpdates by remember(server.id) {
        mutableStateOf(
            UpdateCountCodec.decode(
                vault.get(UpdateCountKeys.vaultId(server.id))
            )?.count
        )
    }
    ServerSectionPage(
        title = "سلامت و تشخیص",
        subtitle = server.name,
        icon = Icons.Default.Favorite,
        backEnabled = backEnabled,
        onBack = onBack
    ) {
        HealthSection(
            server = server,
            vault = vault,
            onUpdated = onUpdated,
            sharedUpdates = sharedUpdates,
            onBusyChange = onBusyChange,
            onUpdatesChange = { updates, startedAt ->
                val existing = UpdateCountCodec.decode(
                    vault.get(UpdateCountKeys.vaultId(server.id))
                )
                val winner = UpdateCountCodec.newer(
                    existing, UpdateCountSnapshot(updates, startedAt)
                )
                sharedUpdates = winner.count
                vault.put(
                    UpdateCountKeys.vaultId(server.id),
                    UpdateCountCodec.encode(winner)
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerDetailScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMaintenance: () -> Unit,
    onDelete: () -> Unit,
    onTerminal: () -> Unit,
    onMaintenanceState: (MaintenanceState?) -> Unit = {},
    onToolPageChange: (Boolean) -> Unit = {},
    servers: List<ServerProfile> = emptyList(),
    onSelectServer: (ServerProfile) -> Unit = {}
) {
    var confirmDelete by remember(server.id) { mutableStateOf(false) }
    // Phase 2 (CR-01): a live stats refresh survives rotation.
    var refreshing by rememberProcessState("detail:${server.id}:refreshing") { false }
    var refreshError by rememberProcessState<String?>("detail:${server.id}:refreshError") { null }
    var maintenanceState by remember(server.id) { mutableStateOf<MaintenanceState?>(null) }
    var maintenanceChecking by remember(server.id) { mutableStateOf(false) }
    var maintenanceProbeFailed by remember(server.id) { mutableStateOf(false) }
    var maintenanceEvidenceAt by remember(server.id) { mutableStateOf(0L) }
    var maintenanceRefreshRequest by remember(server.id) { mutableStateOf(0) }
    // One shared pending-update count: loaded from the vault, refreshed
    // by this probe, and written back for health/maintenance/worker.
    var sharedUpdates by remember(server.id) {
        mutableStateOf(
            UpdateCountCodec.decode(vault.get(UpdateCountKeys.vaultId(server.id)))
        )
    }
    var showServerMenu by remember(server.id) { mutableStateOf(false) }
    var showServerSwitcher by remember(server.id) { mutableStateOf(false) }
    var toolSheet by remember(server.id) { mutableStateOf<ToolSheet?>(null) }
    var sheetVisible by remember(server.id) { mutableStateOf(false) }
    var sheetFocus by remember(server.id) { mutableStateOf(MaintenanceFocus()) }
    val sheetTask = sheetFocus.task
    val focusRequest = sheetFocus.request
    var taskPageVisible by remember(server.id) { mutableStateOf(false) }
    var sheetBusy by remember(server.id) { mutableStateOf(false) }
    var sheetSectionBusy by remember(server.id) { mutableStateOf(false) }
    var sheetOpTask by remember(server.id) { mutableStateOf<MaintenanceTask?>(null) }
    var sheetOpRunning by remember(server.id) { mutableStateOf(false) }
    var sheetOpSucceeded by remember(server.id) { mutableStateOf<Boolean?>(null) }
    var operationHistory by remember(server.id) {
        mutableStateOf(
            OperationHistoryCodec.decode(
                vault.get(OperationHistoryCodec.vaultId(server.id))
            )
        )
    }
    // Phase 2 (CR-01): the dashboard refresh is owned by the process.
    val scope = rememberOperationHost("detail", server.id, OperationImpact.READ_ONLY)
    // 1.4.41: no drawer. Every dashboard tool opens its own
    // full-screen page (the drawer kept fighting scroll/back
    // gestures on the phone); the dock hides while it is open
    // and back returns one step at a time.
    // 1.4.42: back ALWAYS works, even while an operation runs.
    // The operation itself is detached on the server; leaving
    // only hides this page while its section stays composed
    // (1dp, invisible) underneath, so polling, the live log and
    // the result keep updating and the dashboard row shows
    // «در حال انجام» until it finishes.
    LaunchedEffect(sheetVisible) { onToolPageChange(sheetVisible) }
    fun opBelongsTo(sheet: ToolSheet, op: MaintenanceTask?): Boolean =
        when (sheet) {
            ToolSheet.UPDATE -> op?.isUpdateTask == true || op?.isMirrorTask == true
            ToolSheet.OPTIMIZE -> op?.isOptimizeTask == true
            ToolSheet.FIREWALL -> op?.isFirewallTask == true
            else -> false
        }
    fun closeToolSheet(afterClose: () -> Unit = {}) {
        if (!sheetVisible) return
        sheetVisible = false
        taskPageVisible = false
        if (!sheetOpRunning) {
            // Cancel a start that never began; keep a finished
            // task composed so its result stays one tap away.
            sheetFocus = sheetFocus.task?.let { sheetFocus.view(it) }
                ?: sheetFocus.clear()
        }
        afterClose()
    }
    fun openToolSheet(sheet: ToolSheet) {
        if (toolSheet != sheet && !sheetOpRunning) {
            sheetFocus = sheetFocus.clear()
            sheetOpTask = null
            sheetOpSucceeded = null
        }
        toolSheet = sheet
        // Reopening the running operation's tool goes straight
        // to its live progress, not the button list.
        taskPageVisible = sheetOpRunning && opBelongsTo(sheet, sheetOpTask)
        if (!sheetSectionBusy) sheetSectionBusy = false
        sheetVisible = true
    }
    // These tools used to navigate away and re-probe on returning home.
    // In a sheet home stays composed, so refresh its statuses on close.
    LaunchedEffect(sheetVisible, toolSheet) {
        if (!sheetVisible && toolSheet in listOf(
                ToolSheet.SERVICES, ToolSheet.HEALTH, ToolSheet.BACKUP
            )
        ) maintenanceRefreshRequest++
    }

    // A tool-page action opens a task view; only an explicit start request
    // may execute it. Viewing an operation (including a finished one)
    // never starts it again. Package-changing updates confirm separately.
    fun openTask(task: MaintenanceTask, start: Boolean = false) {
        val activeTask = sheetOpTask
        if (sheetOpRunning && activeTask != null) {
            sheetFocus = sheetFocus.view(activeTask)
        } else if (start) {
            sheetOpTask = null
            sheetOpSucceeded = null
            sheetFocus = sheetFocus.start(task)
        } else {
            if (sheetOpTask != task) {
                sheetOpTask = null
                sheetOpSucceeded = null
            }
            sheetFocus = sheetFocus.view(task)
        }
        taskPageVisible = true
        sheetVisible = true
    }
    fun backFromTaskPage() {
        // Back returns to the button list of the same tool page. Keep a
        // running/finished task composed, but cancel any pending start.
        sheetFocus = sheetFocus.task?.let { sheetFocus.view(it) } ?: sheetFocus
        taskPageVisible = false
        sheetVisible = toolSheet != null
    }
    // System back: one press task view -> button list, next press
    // closes the tool page to the dashboard. It works while an
    // operation runs too; the operation continues in background.
    BackHandler(enabled = sheetVisible) {
        if (taskPageVisible) backFromTaskPage()
        else closeToolSheet()
    }
    var updateCountStale by remember(server.id) { mutableStateOf(sharedUpdates != null) }
    var latestHealth by remember(server.id) {
        mutableStateOf(HealthLatestCodec.decode(vault.get(HealthKeys.latest(server.id))))
    }

    fun refresh() {
        if (refreshing) return
        val password = vault.get(server.id)
        if (password == null) {
            refreshError = "رمز این سرور روی گوشی پیدا نشد؛ سرور را دوباره اضافه کن."
            return
        }
        refreshing = true
        refreshError = null
        scope.launch("refresh", "تازه‌سازی آمار سرور") {
            val result = JschSshClient().fetchStats(server, password)
            refreshing = false
            result.fold(
                {
                    succeed()
                    onUpdated(server.withStats(it, checkedNowLabel()))
                },
                {
                    // User-facing only (page-02): no raw exception text.
                    refreshError = "آمار تازه گرفته نشد؛ سرور پاسخ نداد یا ورود رد شد."
                    fail(it.message ?: "آمار سرور گرفته نشد")
                }
            )
        }
    }

    // Real update evidence for the action card: one read-only maintenance
    // probe when home opens, written to the shared count every other
    // surface reads. Failure keeps the last shared count (labelled by
    // its check time) and never invents a number.
    LaunchedEffect(server.id, maintenanceRefreshRequest) {
        refresh()
        val password = vault.get(server.id) ?: return@LaunchedEffect
        maintenanceChecking = true
        maintenanceProbeFailed = false
        val probeStartedAt = System.currentTimeMillis() / 1000
        val result = JschSshClient().exec(server, password, MaintenanceProbe.command)
        maintenanceChecking = false
        val parsed = result.getOrNull()?.let { MaintenanceProbe.parse(it.stdout) }
        val accepted = probeStartedAt >= maintenanceEvidenceAt
        if (accepted) {
            maintenanceEvidenceAt = probeStartedAt
            maintenanceProbeFailed = parsed == null
            maintenanceState = parsed
            onMaintenanceState(parsed)
        }
        val freshCount = parsed?.updatesAvailable
        if (freshCount != null) {
            val winner = UpdateCountCodec.newer(
                sharedUpdates, UpdateCountSnapshot(freshCount, probeStartedAt)
            )
            sharedUpdates = winner
            if (accepted) updateCountStale = winner.count != freshCount
            vault.put(
                UpdateCountKeys.vaultId(server.id),
                UpdateCountCodec.encode(winner)
            )
        } else {
            // Probe failed or reported no count: the shared number is
            // the last recorded one and is labelled as such below.
            if (accepted) updateCountStale = sharedUpdates != null
        }
    }

    fun recordUpdates(updates: Int, startedAt: Long) {
        val winner = UpdateCountCodec.newer(
            sharedUpdates, UpdateCountSnapshot(updates, startedAt)
        )
        sharedUpdates = winner
        updateCountStale = winner.count != updates
        vault.put(UpdateCountKeys.vaultId(server.id), UpdateCountCodec.encode(winner))
    }

    // Problems tile and the action card read the stored health report
    // reconciled with the shared update count. The score itself is not
    // shown on home: a bare number told the user nothing.
    val healthReport = latestHealth?.let { report ->
        sharedUpdates?.count?.let { count ->
            HealthDiagnosis.withUpdateCount(
                report, count,
                HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
            )
        } ?: report
    }
    val problemCount = healthReport?.issues?.count {
        it.severity != HealthSeverity.INFO && it.id != "updates"
    }
    val maintenanceUnavailable = when {
        maintenanceChecking -> PersianFormat.loading("در حال بررسی…") to Muted
        maintenanceProbeFailed -> "بررسی ناموفق" to Warn
        else -> "بررسی نشده" to Muted
    }
    // While the one maintenance probe runs, each tool row names
    // what it is waiting for instead of five identical
    // «در حال بررسی…» subtitles.
    fun checkingStatus(specific: String): Pair<String, Color> =
        if (maintenanceChecking) PersianFormat.loading(specific) to Muted
        else maintenanceUnavailable
    val maintenance = maintenanceState
    val optimizationStatusColor = when {
        maintenance == null -> maintenanceUnavailable.second
        maintenance.bbrConfigUnsafe == true -> Danger
        maintenance.bbrAvailable == false || maintenance.timeSyncAvailable == false ||
            (maintenance.timeSyncActive == true && maintenance.ntpEnabled == false) -> Warn
        maintenance.bbrActive == true && maintenance.timeSyncActive == true -> Accent
        else -> Muted
    }
    val backupStatus = when {
        maintenance == null -> maintenanceUnavailable
        maintenance.newestBackupEpochSeconds != null &&
            maintenance.newestBackupEpochSeconds >
            System.currentTimeMillis() / 1000 + 86_400 ->
            "تاریخ بکاپ جلوتر از ساعت گوشی است" to Warn
        maintenance.newestBackupEpochSeconds != null -> {
            val ageDays = ((System.currentTimeMillis() / 1000 -
                maintenance.newestBackupEpochSeconds) / 86_400)
                .coerceAtLeast(0)
            val label = when (ageDays) {
                0L -> "آخرین بکاپ امروز"
                1L -> "آخرین بکاپ دیروز"
                else -> "آخرین بکاپ ${PersianFormat.digits(ageDays)} روز پیش"
            }
            label to if (ageDays >= 7 || !maintenance.backupChecked) {
                Warn
            } else Accent
        }
        !maintenance.backupChecked -> "بررسی کامل نشد" to Warn
        // No backup at all is a risk on a server where we run destructive tasks.
        else -> "بکاپی پیدا نشد" to Warn
    }
    val serviceStatus = when (val failed = maintenance?.failedServiceCount) {
        null -> maintenanceUnavailable
        0 -> "هیچ سرویسی خراب نیست" to Accent
        else -> "${PersianFormat.digits(failed)} واحد خراب" to Danger
    }
    // Health row mirrors the stored report exactly: real counts by
    // severity (the updates issue stays on its own update row), the
    // check time, and incomplete coverage never reads as fully healthy.
    // Date and time stay one compact token («۲۰۲۶/۱۲/۲۲ ۱۴:۳۰») so
    // the subtitle fits one line instead of orphaning the time.
    fun compactCheckedAt(epochSeconds: Long): String? =
        PersianFormat.checkedAtEpoch(epochSeconds)
            ?.removePrefix("آخرین بررسی: ")?.replace("، ", " ")
            // Dashboard rows carry the date only (declutter); the
            // full date+time stays on the health page itself.
            ?.let { if (it.contains("/")) it.substringBefore(" ") else it }
    val problemStatus = when {
        healthReport == null || problemCount == null -> "بررسی نشده" to Muted
        problemCount == 0 -> {
            val whenLabel = compactCheckedAt(healthReport.checkedAtEpochSeconds)
            val staleHealth = System.currentTimeMillis() / 1000 -
                healthReport.checkedAtEpochSeconds > 86_400
            val base = when {
                staleHealth && whenLabel != null -> "مشکلی نبود · بررسی قدیمی $whenLabel"
                staleHealth -> "بررسی قدیمی است؛ مشکلی نبود"
                whenLabel != null -> "مشکلی نبود · $whenLabel"
                else -> "در بررسی قبلی مشکلی نبود"
            }
            if (healthReport.coveragePercent < 100) {
                "$base · پوشش ${PersianFormat.percent(healthReport.coveragePercent)}" to Warn
            } else base to if (staleHealth) Warn else Accent
        }
        else -> {
            val critical = healthReport.issues.count {
                it.severity == HealthSeverity.CRITICAL && it.id != "updates"
            }
            val warning = healthReport.issues.count {
                it.severity == HealthSeverity.WARNING && it.id != "updates"
            }
            val parts = buildList {
                if (critical > 0) add("${PersianFormat.digits(critical)} مشکل جدی")
                if (warning > 0) add("${PersianFormat.digits(warning)} هشدار")
            }
            val whenLabel = compactCheckedAt(healthReport.checkedAtEpochSeconds)
            val staleHealth = System.currentTimeMillis() / 1000 -
                healthReport.checkedAtEpochSeconds > 86_400
            (parts.joinToString(" و ") + when {
                staleHealth && whenLabel != null -> " · بررسی قدیمی $whenLabel"
                staleHealth -> " · بررسی قدیمی است"
                whenLabel != null -> " · $whenLabel"
                else -> ""
            }) to
                if (critical > 0 && !staleHealth) Danger else Warn
        }
    }
    val cachedUpdates = sharedUpdates
    val updateStatus = when {
        maintenanceChecking && cachedUpdates == null ->
            checkingStatus("شمارش آپدیت‌ها…")
        maintenanceChecking && cachedUpdates != null ->
            if (cachedUpdates.count == 0) checkingStatus("شمارش آپدیت‌ها…")
            else "آخرین شمار: ${PersianFormat.digits(cachedUpdates.count)} آپدیت · در حال بررسی" to Muted
        cachedUpdates == null -> maintenanceUnavailable
        updateCountStale && cachedUpdates.count == 0 ->
            "سرور به‌روز است · آخرین بررسی ذخیره شده" to Accent
        updateCountStale -> "ذخیره‌شده: ${PersianFormat.digits(cachedUpdates.count)} آپدیت" to Warn
        cachedUpdates.count == 0 -> "سرور به‌روز است" to Accent
        maintenanceState?.updateSimulationKnown == true && maintenanceState?.installableUpdates == 0 &&
            (maintenanceState?.deferredUpdates ?: 0) > 0 ->
            "${PersianFormat.digits(cachedUpdates.count)} آپدیت · فعلاً نگه داشته شده" to Warn
        maintenanceState?.installableUpdates?.let { it in 1 until cachedUpdates.count } == true ->
            "${PersianFormat.digits(maintenanceState?.installableUpdates ?: 0)} بسته آماده نصب" to Warn
        maintenanceState?.updateSimulationKnown == false ->
            "${PersianFormat.digits(cachedUpdates.count)} آپدیت در فهرست" to Warn
        else -> "${PersianFormat.digits(cachedUpdates.count)} آپدیت آماده" to Warn
    }
    val updateSheetStatus = "آپدیت یعنی تازه‌کردن فهرست بسته‌ها؛ آپگرید یعنی نصب نسخه‌های تازه"
    val updateOverview = UpdateOverview.from(
        maintenanceState, cachedUpdates, maintenanceChecking, maintenanceProbeFailed, updateCountStale
    )

    // Dashboard (phase 2): presentation from the phase-1 Design System
    // (ui/dashboard + ui/designsystem); every value below is the real
    // measured/stored state above and every tap keeps its old wiring —
    // tools still open the same standard sheet, refresh still probes.
    // One refresh state for the header (page-02): the manual
    // refresh re-runs stats AND the maintenance probe, so the
    // spinner/badge cover the whole round trip, not just stats.
    val dashboardRefreshing = refreshing || maintenanceChecking
    val dashboardStatusLabel = when {
        dashboardRefreshing -> PersianFormat.loading("در حال تازه‌سازی…")
        refreshError != null && server.status != ServerStatus.UNKNOWN ->
            "آخرین وضعیت: ${serverStatusLabel(server.status)}"
        server.status == ServerStatus.ONLINE -> "آنلاین"
        server.status == ServerStatus.WARNING || server.status == ServerStatus.OFFLINE ->
            serverStatusLabel(server.status)
        else -> "بررسی نشده"
    }
    val dashboardStatus = when {
        dashboardRefreshing -> MrmStatus.Running
        server.status == ServerStatus.ONLINE && refreshError == null -> MrmStatus.Success
        server.status == ServerStatus.WARNING -> MrmStatus.Warning
        server.status == ServerStatus.OFFLINE -> MrmStatus.Error
        refreshError != null -> MrmStatus.Warning
        else -> MrmStatus.Neutral
    }
    fun dashboardTone(color: Color): Color = when (color) {
        Accent -> MrmColors.Success
        Warn -> MrmColors.Warning
        Danger -> MrmColors.Error
        else -> MrmColors.SecondaryText
    }
    // Built once per server, not on every recomposition (page-02).
    val dashboardContext = LocalContext.current
    val dashboardFontFamily = remember(dashboardContext) { vazirmatnFamily(dashboardContext) }
    Box(Modifier.fillMaxSize().background(MrmColors.Background)) {
        MrmTheme(fontFamily = dashboardFontFamily) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(
                    start = MrmSpacing.Sm, end = MrmSpacing.Sm,
                    top = MrmSpacing.Xxs, bottom = MrmSpacing.Xs
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                DashboardHeader(
                    serverName = server.name,
                    hostLabel = if (server.port == 22) server.host
                    else "${server.host}:${server.port}",
                    statusLabel = dashboardStatusLabel,
                    status = dashboardStatus,
                    refreshing = dashboardRefreshing,
                    // Manual refresh re-runs the whole round trip:
                    // stats now, maintenance probe via the effect key.
                    onRefresh = { maintenanceRefreshRequest++; refresh() },
                    onServerTap = { showServerSwitcher = true },
                    menu = {
                        Box {
                            MrmIconButton(
                                icon = Icons.Default.MoreVert,
                                contentDescription = "گزینه‌های سرور",
                                onClick = { showServerMenu = true }
                            )
                            DropdownMenu(
                                expanded = showServerMenu,
                                onDismissRequest = { showServerMenu = false },
                                containerColor = MrmColors.ElevatedSurface
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "فهرست سرورها", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Storage, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onBack() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "ویرایش سرور", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onEdit() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "ترمینال پیشرفته", color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Terminal, null, tint = MrmColors.SecondaryText)
                                    },
                                    onClick = { showServerMenu = false; onTerminal() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "حذف سرور", color = MrmColors.Error,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Delete, null, tint = MrmColors.Error)
                                    },
                                    onClick = {
                                        showServerMenu = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }
                )
                // Server switcher (revisit): tap the name/address
                // block to jump between servers without leaving home.
                DropdownMenu(
                    expanded = showServerSwitcher,
                    onDismissRequest = { showServerSwitcher = false },
                    containerColor = MrmColors.ElevatedSurface
                ) {
                    servers.forEach { candidate ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (candidate.id == server.id) {
                                        Icon(
                                            Icons.Default.CheckCircle, "سرور فعلی",
                                            tint = MrmColors.Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Spacer(Modifier.size(18.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            PersianFormat.mixed(candidate.name),
                                            color = MrmColors.PrimaryText,
                                            fontSize = 13.sp, lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            PersianFormat.isolate(
                                                if (candidate.port == 22) candidate.host
                                                else "${candidate.host}:${candidate.port}"
                                            ),
                                            color = MrmColors.SecondaryText,
                                            fontSize = 12.sp, lineHeight = 16.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusBadge(
                                        serverStatusLabel(candidate.status),
                                        when (candidate.status) {
                                            ServerStatus.ONLINE -> MrmStatus.Success
                                            ServerStatus.WARNING -> MrmStatus.Warning
                                            ServerStatus.OFFLINE -> MrmStatus.Error
                                            else -> MrmStatus.Neutral
                                        },
                                        compact = true
                                    )
                                }
                            },
                            onClick = {
                                showServerSwitcher = false
                                if (candidate.id != server.id) onSelectServer(candidate)
                            }
                        )
                    }
                    if (servers.isNotEmpty()) {
                        HorizontalDivider(color = MrmColors.Border)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "مدیریت سرورها", color = MrmColors.PrimaryText,
                                    fontSize = 13.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Storage, null, tint = MrmColors.SecondaryText)
                            },
                            onClick = {
                                showServerSwitcher = false
                                onBack()
                            }
                        )
                    }
                }
            }


            refreshError?.let {
                // Dashboard type scale (page-02), not the DS
                // typography: title below the server name, body 12sp.
                PremiumCard(
                    Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MrmSpacing.Sm)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
                        ) {
                            Icon(
                                Icons.Default.Warning, "هشدار",
                                tint = MrmColors.Error,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                "آمار تازه گرفته نشد",
                                fontSize = 13.sp, lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MrmColors.PrimaryText, softWrap = true
                            )
                        }
                        Text(
                            PersianFormat.mixed(it),
                            fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                            color = MrmColors.SecondaryText, softWrap = true
                        )
                        if (server.cpuPercent != null || server.ramPercent != null || server.diskPercent != null) {
                            Text(
                                "اعداد زیر آخرین نتیجهٔ ذخیره‌شده‌اند.",
                                fontSize = 12.sp, lineHeight = 16.sp,
                                fontWeight = FontWeight.Normal,
                                color = MrmColors.Warning, softWrap = true
                            )
                        }
                        // Retrying can never succeed while this
                        // server's password is missing on the phone;
                        // the message above already says to re-add it.
                        if (vault.get(server.id) != null) {
                            TextButton(onClick = { refresh() }, enabled = !refreshing, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(
                                    "تلاش دوباره", color = MrmColors.Primary,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            DashboardHero(
                uptimeLabel = PersianFormat.uptime(server.uptimeSeconds),
                panelLabel = when {
                    server.panel != null -> server.panel
                    server.panelChecked -> "پنلی پیدا نشد"
                    else -> "بررسی نشده"
                },
                osName = server.osName,
                // Stored label is «آخرین بررسی ۱۱:۳۵»; the hero stat
                // already carries the «آخرین بررسی» label.
                lastCheckedLabel = server.lastCheckedLabel
                    .removePrefix("آخرین بررسی").trim()
                    .ifBlank { "بررسی نشده" }
            )

            if (refreshing && server.cpuPercent == null &&
                server.ramPercent == null && server.diskPercent == null
            ) {
                PremiumCard(Modifier.fillMaxWidth()) {
                    LoadingState(message = "در حال بررسی وضعیت سرور…")
                }
            } else {
                ResourcesSummary(server)
            }

            // 1.4.42: a running/finished operation stays visible
            // on its dashboard row after backing out of its page;
            // tapping the row reopens the live progress/result.
            fun dashboardOpStatus(sheet: ToolSheet): Pair<String, Color>? {
                val op = sheetOpTask ?: return null
                if (!opBelongsTo(sheet, op)) return null
                val label = if (op == MaintenanceTask.BBR) "BBR" else op.label
                return when {
                    sheetOpRunning ->
                        "در حال انجام: $label… برای دیدن روند بزن" to Warn
                    sheetOpSucceeded == true -> "تمام شد: $label" to Accent
                    sheetOpSucceeded == false -> "ناموفق: $label" to Danger
                    else -> null
                }
            }
            // Page-02: a non-null op status is a transient
            // operation result and is emphasized on its row;
            // steady probe/health statuses stay quiet.
            val updateOpStatus = dashboardOpStatus(ToolSheet.UPDATE)
            val optimizeOpStatus = dashboardOpStatus(ToolSheet.OPTIMIZE)
            val firewallOpStatus = dashboardOpStatus(ToolSheet.FIREWALL)
            DashboardToolsCard(
                listOf(
                    DashboardTool(
                        Icons.Default.SystemUpdate, "آپدیت و آپگرید",
                        updateOpStatus?.first ?: updateStatus.first,
                        dashboardTone(updateOpStatus?.second ?: updateStatus.second),
                        emphasizeStatus = updateOpStatus != null
                    ) { openToolSheet(ToolSheet.UPDATE) },
                    DashboardTool(
                        Icons.Default.Speed, "اپتیمایز، BBR و ساعت",
                        optimizeOpStatus?.first
                            ?: maintenance?.let {
                            "${MaintenanceTask.BBR.stateLabel(it)} · ساعت: " +
                                MaintenanceTask.TIME_SYNC.stateLabel(it)
                        } ?: checkingStatus("بررسی BBR و ساعت…").first,
                        dashboardTone(optimizeOpStatus?.second ?: optimizationStatusColor),
                        emphasizeStatus = optimizeOpStatus != null
                    ) { openToolSheet(ToolSheet.OPTIMIZE) },
                    DashboardTool(
                        Icons.Default.Shield, "فایروال و Fail2Ban",
                        firewallOpStatus?.first
                            ?: maintenance?.let {
                            fun short(label: String) = label
                                .replace("نصب است؛ فعال نیست", "فعال نیست")
                                .replace("فعال است", "فعال")
                                .replace("روشن است", "روشن")
                            "Fail2Ban ${short(MaintenanceTask.FAIL2BAN.stateLabel(it))} · " +
                                "فایروال ${short(MaintenanceTask.UFW.stateLabel(it))}" +
                                if (it.allBannedIps.isNotEmpty()) {
                                    " · ${PersianFormat.digits(it.allBannedIps.size)} IP مسدود"
                                } else ""
                        } ?: checkingStatus("بررسی فایروال و Fail2Ban…").first,
                        dashboardTone(
                            firewallOpStatus?.second
                                ?: when {
                                    maintenance == null -> maintenanceUnavailable.second
                                    // No active firewall is a real exposure, so it
                                    // must not read as neutral information.
                                    maintenance.ufwActive == false -> Warn
                                    maintenance.ufwActive == true -> Accent
                                    else -> Muted
                                }
                        ),
                        emphasizeStatus = firewallOpStatus != null
                    ) { openToolSheet(ToolSheet.FIREWALL) },
                    DashboardTool(
                        Icons.Default.Build, "نگهداری سرور",
                        maintenance?.let {
                            if (it.rebootRequired == true) "ری‌استارت لازم است"
                            else "پاک‌سازی، امنیت و کارهای سرور"
                        } ?: checkingStatus("بررسی نگهداری سرور…").first,
                        dashboardTone(
                            if (maintenance?.rebootRequired == true) Warn else Muted
                        )
                    ) { onMaintenance() },
                    DashboardTool(
                        Icons.Default.Apps, "سرویس‌ها و لاگ‌ها",
                        if (maintenance == null) {
                            checkingStatus("بررسی سرویس‌ها…").first
                        } else serviceStatus.first,
                        dashboardTone(serviceStatus.second)
                    ) { openToolSheet(ToolSheet.SERVICES) },
                    DashboardTool(
                        Icons.Default.Favorite, "مشکل‌ها و سلامت",
                        problemStatus.first, dashboardTone(problemStatus.second)
                    ) { openToolSheet(ToolSheet.HEALTH) },
                    DashboardTool(
                        Icons.Default.Backup, "بکاپ و ریستور",
                        if (maintenance == null) {
                            checkingStatus("بررسی بکاپ‌ها…").first
                        } else backupStatus.first,
                        dashboardTone(backupStatus.second)
                    ) { openToolSheet(ToolSheet.BACKUP) }
                )
            )

            if (confirmDelete) {
                AlertDialog(
                    containerColor = MrmColors.ElevatedSurface,
                    titleContentColor = MrmColors.PrimaryText,
                    textContentColor = MrmColors.SecondaryText,
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("سرور حذف شود؟") },
                    text = {
                        Text(
                            "«${PersianFormat.isolate(server.name)}» و رمز ذخیره‌شده‌اش از این گوشی حذف می‌شوند. خود سرور و پنلش دست نمی‌خورند."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = onDelete) { Text("حذف", color = MrmColors.Error) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
                    }
                )
            }
        }
        }
        if (sheetVisible || sheetTask != null || sheetSectionBusy) toolSheet?.let { sheet ->
            // Full-screen tool page (1.4.41): replaces the drawer.
            // Same content and wiring, one independent page per
            // tool with its own back step; the dashboard stays
            // composed underneath so statuses stay live.
            // 1.4.42: after backing out, the page stays composed
            // hidden (1dp, invisible, no semantics) while a task
            // exists, so a running operation keeps polling in
            // the background and its result is not lost.
            Column(
                if (sheetVisible) {
                    Modifier.fillMaxSize().background(MrmColors.Background)
                } else {
                    Modifier.size(1.dp).alpha(0f).clearAndSetSemantics {}
                }
            ) {
                val sheetScroll = rememberScrollState()
                LaunchedEffect(taskPageVisible) { sheetScroll.scrollTo(0) }
                // Full-height content is what makes the partial
                // detent a fixed half-height opening that scrolls
                // up to expanded; the library's nested scrolling
                // hands the drag between sheet and content.
                Column(
                    Modifier.fillMaxSize()
                        .verticalScroll(sheetScroll)
                        .navigationBarsPadding()
                        .padding(
                            start = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 16.dp else 12.dp,
                            end = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 16.dp else 12.dp,
                            top = if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 12.dp else 8.dp,
                            bottom = 24.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(
                        if ((sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) && !taskPageVisible) 12.dp else 8.dp
                    )
                ) {
                  if (!taskPageVisible) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                            Alignment.Top
                        } else Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(
                            if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 12.dp else 10.dp
                        )
                    ) {
                        Row(
                            Modifier.height(48.dp)
                                .then(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) Modifier.width(48.dp)
                                    else Modifier
                                )
                                .clip(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                        RoundedCornerShape(14.dp)
                                    } else AppCardShape
                                )
                                .background(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) LivingRaised else Raised
                                )
                                .border(
                                    1.dp,
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) LivingLine else LineSoft,
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                        RoundedCornerShape(14.dp)
                                    } else AppCardShape
                                )
                                .clickable(onClickLabel = "برگشت به داشبورد", role = Role.Button) {
                                    closeToolSheet()
                                }
                                .padding(
                                    horizontal = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 0.dp else 12.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                Arrangement.Center
                            } else Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowForward, null, tint = TextPrimary,
                                modifier = Modifier.size(
                                    if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 24.dp else 20.dp
                                )
                            )
                            if (sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) {
                                Text(
                                    "برگشت", color = TextPrimary, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                when (sheet) {
                                    ToolSheet.UPDATE -> "آپدیت و آپگرید"
                                    ToolSheet.OPTIMIZE -> "اپتیمایز، BBR و ساعت"
                                    ToolSheet.FIREWALL -> "فایروال و Fail2Ban"
                                    ToolSheet.SERVICES -> "سرویس‌ها و لاگ‌ها"
                                    ToolSheet.HEALTH -> "مشکل‌ها و سلامت"
                                    ToolSheet.BACKUP -> "بکاپ و ریستور"
                                },
                                color = TextPrimary,
                                fontSize = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 24.sp else 15.sp,
                                lineHeight = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) 34.sp else 22.sp,
                                fontWeight = if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                    FontWeight.Bold
                                } else FontWeight.SemiBold
                            )
                            if (sheet == ToolSheet.UPDATE || sheet == ToolSheet.OPTIMIZE || sheet == ToolSheet.FIREWALL) {
                                Text(
                                    PersianFormat.mixed(
                                        when (sheet) {
                                            ToolSheet.UPDATE -> updateSheetStatus
                                            ToolSheet.FIREWALL ->
                                                "قانون‌های فایروال، مسدودی ورود و هشدار SSH"
                                            else -> "بهینه‌سازی شبکه و همگام‌سازی ساعت سرور"
                                        }
                                    ),
                                    color = Muted, fontSize = 13.sp, lineHeight = 20.sp
                                )
                            }
                        }
                    }
                    if (sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) Text(
                        PersianFormat.mixed(
                            when (sheet) {
                                ToolSheet.UPDATE -> updateSheetStatus
                                ToolSheet.OPTIMIZE -> maintenanceState?.let {
                                    "${MaintenanceTask.BBR.stateLabel(it)} · ساعت: " +
                                        MaintenanceTask.TIME_SYNC.stateLabel(it)
                                } ?: maintenanceUnavailable.first
                                ToolSheet.FIREWALL -> maintenanceState?.let {
                                    "Fail2Ban: ${MaintenanceTask.FAIL2BAN.stateLabel(it)}" +
                                        " · فایروال: ${MaintenanceTask.UFW.stateLabel(it)}"
                                } ?: maintenanceUnavailable.first
                                ToolSheet.SERVICES -> serviceStatus.first
                                ToolSheet.HEALTH -> problemStatus.first
                                ToolSheet.BACKUP -> "ساخت، دانلود و ریستور آرشیو"
                            }
                        ),
                        color = when (sheet) {
                            ToolSheet.UPDATE -> Muted
                            ToolSheet.OPTIMIZE -> optimizationStatusColor
                            ToolSheet.SERVICES -> serviceStatus.second
                            ToolSheet.HEALTH -> problemStatus.second
                            ToolSheet.BACKUP -> backupStatus.second
                            else -> if (maintenanceState == null) maintenanceUnavailable.second else Muted
                        }, fontSize = 12.sp
                    )
                    // Last/current task status stays visible here after
                    // backing out of its page; tapping a button while
                    // it runs reopens the task view instead of starting over.
                    // On the update page (1.4.45) this lives inside the
                    // status card instead of floating above it.
                    sheetOpTask?.let { op ->
                        val belongs = opBelongsTo(sheet, op)
                        if (belongs && sheet != ToolSheet.UPDATE && sheet != ToolSheet.OPTIMIZE && sheet != ToolSheet.FIREWALL) Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val operationLabel = if (op == MaintenanceTask.BBR) "BBR" else op.label
                            Text(
                                PersianFormat.mixed(
                                    when {
                                        sheetOpRunning -> "در حال انجام: $operationLabel…"
                                        sheetOpSucceeded == true -> "تمام شد: $operationLabel"
                                        sheetOpSucceeded == false -> "ناموفق: $operationLabel"
                                        op.isOptimizeTask -> "نتیجه هنوز تأیید نشده: $operationLabel"
                                        else -> "نتیجه نامعلوم: $operationLabel"
                                    }
                                ),
                                color = when {
                                    sheetOpRunning -> Warn
                                    sheetOpSucceeded == true -> Accent
                                    sheetOpSucceeded == false -> Danger
                                    op.isOptimizeTask -> Warn
                                    else -> Muted
                                },
                                fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { openTask(op, start = false) }) {
                                Text(
                                    if (sheetOpRunning) "دیدن روند" else "دیدن نتیجه",
                                    color = Accent, fontSize = 12.sp
                                )
                            }
                        }
                    }
                    when (sheet) {
                        ToolSheet.UPDATE -> {
                            UpdateActions(
                                overview = updateOverview,
                                state = maintenanceState,
                                enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                serverOsName = server.osName,
                                kernel = server.kernel,
                                history = operationHistory,
                                checking = maintenanceChecking,
                                onRefresh = { openTask(MaintenanceTask.PACKAGE_REFRESH, start = true) },
                                onUpgrade = { openTask(MaintenanceTask.UPDATE, start = true) },
                                onCombined = { openTask(MaintenanceTask.UPDATE_AND_UPGRADE, start = true) },
                                onFull = { openTask(MaintenanceTask.FULL_UPGRADE, start = true) },
                                onMirror = { openTask(MaintenanceTask.APT_MIRROR, start = true) },
                                onMirrorRestore = {
                                    openTask(MaintenanceTask.APT_MIRROR_RESTORE, start = true)
                                },
                                onAyeneh = { openTask(MaintenanceTask.AYENEH, start = true) }
                            )
                        }
                        ToolSheet.OPTIMIZE -> {
                            OptimizationActions(
                                state = maintenanceState, checking = maintenanceChecking,
                                failed = maintenanceProbeFailed, enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                onBbr = { openTask(MaintenanceTask.BBR, start = true) },
                                onTime = { openTask(MaintenanceTask.TIME_SYNC, start = true) },
                                onTask = { task -> openTask(task, start = true) },
                                onRetry = { maintenanceRefreshRequest++ }
                            )
                        }
                        ToolSheet.FIREWALL -> {
                            FirewallActions(
                                state = maintenanceState,
                                checking = maintenanceChecking,
                                failed = maintenanceProbeFailed,
                                enabled = !sheetOpRunning,
                                operationTask = sheetOpTask?.takeIf {
                                    opBelongsTo(sheet, it)
                                },
                                operationRunning = sheetOpRunning,
                                operationSucceeded = sheetOpSucceeded,
                                onViewOperation = {
                                    sheetOpTask?.let { openTask(it, start = false) }
                                },
                                onTask = { task -> openTask(task, start = true) },
                                onRetry = { maintenanceRefreshRequest++ }
                            )
                        }
                        ToolSheet.SERVICES, ToolSheet.HEALTH, ToolSheet.BACKUP -> {
                            key(sheet) {
                                ServerToolSection(
                                    sheet = sheet,
                                    server = server,
                                    vault = vault,
                                    sharedUpdates = sharedUpdates?.count,
                                    onUpdated = onUpdated,
                                    onBusyChange = { busy ->
                                        if (toolSheet == sheet) sheetSectionBusy = busy
                                    },
                                    onUpdatesChange = ::recordUpdates,
                                    onReportChange = { latestHealth = it }
                                )
                            }
                        }
                    }
                  } else {
                    // Task page inside the same tool page: back at
                    // the top returns to its button list.
                    sheetTask?.let { task ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            Modifier.height(48.dp).clip(AppCardShape)
                                .background(Raised)
                                .border(1.dp, LineSoft, AppCardShape)
                                .clickable(onClickLabel = "برگشت به فهرست دکمه‌ها", role = Role.Button) {
                                    backFromTaskPage()
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ArrowForward, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                            Text("برگشت", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (task) {
                                    MaintenanceTask.PACKAGE_REFRESH -> "آپدیت"
                                    MaintenanceTask.UPDATE -> "آپگرید بسته‌ها"
                                    MaintenanceTask.UPDATE_AND_UPGRADE ->
                                        "آپدیت و آپگرید با هم"
                                    MaintenanceTask.FULL_UPGRADE -> "آپگرید کامل سرور"
                                    MaintenanceTask.BBR -> maintenanceState?.let { task.actionLabel(it) } ?: task.label
                                    else -> task.label
                                },
                                color = TextPrimary, fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (task.isUpdateTask) PersianFormat.mixed(server.name)
                                else PersianFormat.isolate(server.name),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                    }
                    }
                  }
                  // The section stays composed (hidden) on the
                  // button list, on the dashboard after backing
                  // out, and under other tool pages, so polling
                  // continues in the background and the live log
                  // and result stay live (1.4.42).
                  sheetTask?.let { task ->
                    val taskShown = sheetVisible && taskPageVisible &&
                        sheet.isMaintenance
                    Box(
                        Modifier.then(
                            if (taskShown) Modifier.fillMaxWidth()
                            else Modifier.size(1.dp).alpha(0f)
                                .clearAndSetSemantics {}
                        )
                    ) {
                key(task) { MaintenanceSection(
                    server = server,
                    vault = vault,
                    initialState = maintenanceState,
                    autoLoad = true,
                    sharedUpdates = sharedUpdates?.count,
                    focusTask = task,
                    focusRequest = focusRequest,
                    focusStartPending = sheetFocus.startPending,
                    focusVisible = sheetVisible && taskPageVisible &&
                        sheet.isMaintenance,
                    onFocusConsumed = { request -> sheetFocus = sheetFocus.consume(request) },
                    onCancelFocus = { backFromTaskPage() },
                    onRefreshTask = { openTask(MaintenanceTask.PACKAGE_REFRESH, start = true) },
                    allowBackWhileBusy = true,
                    onBusyChange = { sheetBusy = it },
                    onOperationChange = { op, running, succeeded ->
                        // History is the update page's record; only
                        // update/upgrade operations are recorded,
                        // once, on the running -> finished edge.
                        if (sheetOpRunning && !running && op != null &&
                            (op.isUpdateTask || op.isMirrorTask)
                        ) {
                            operationHistory = OperationHistoryCodec.append(
                                operationHistory,
                                OperationHistoryRecord(
                                    task = op,
                                    succeeded = succeeded,
                                    finishedAtEpochSeconds =
                                        System.currentTimeMillis() / 1000
                                )
                            )
                            vault.put(
                                OperationHistoryCodec.vaultId(server.id),
                                OperationHistoryCodec.encode(operationHistory)
                            )
                        }
                        sheetOpTask = op
                        sheetOpRunning = running
                        sheetOpSucceeded = succeeded
                    },
                    onStateChange = { state ->
                        maintenanceEvidenceAt = System.currentTimeMillis() / 1000
                        maintenanceState = state
                        maintenanceProbeFailed = state == null
                        if (state == null && sharedUpdates != null) updateCountStale = true
                        onMaintenanceState(state)
                    },
                    onUpdatesChange = ::recordUpdates
                ) }
                    }
                  }
                }
            }
        }

    }
}


/** All grouped server tools open as full-screen pages (1.4.41). */
private enum class ToolSheet {
    UPDATE, OPTIMIZE, FIREWALL, SERVICES, HEALTH, BACKUP;

    val isMaintenance: Boolean
        get() = this == UPDATE || this == OPTIMIZE || this == FIREWALL
}

@Composable
private fun SheetTaskButton(
    title: String,
    subtitle: String,
    primary: Boolean = false,
    command: String? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(AppCardShape)
            .background(if (primary) AccentButton else Raised)
            .then(
                if (primary) Modifier
                else Modifier.border(1.dp, LineSoft, AppCardShape)
            )
            .clickable(onClickLabel = title, role = Role.Button) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title, color = if (primary) AccentInk else TextPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
            Text(
                subtitle, color = if (primary) AccentInk else MrmAppColors.TextOnAccentSoft,
                fontSize = 13.sp, lineHeight = 19.sp
            )
        }
        if (command != null) {
            Text(
                PersianFormat.isolate(command), color = Faint, fontSize = 12.sp,
                fontFamily = Mono
            )
        }
    }
}

@Composable
private fun OptimizationActions(
    state: MaintenanceState?, checking: Boolean, failed: Boolean, enabled: Boolean,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {},
    onBbr: () -> Unit, onTime: () -> Unit, onRetry: () -> Unit,
    onTask: (MaintenanceTask) -> Unit = {}
) {
    // 1.4.49: same flat row language as the update page. Status is
    // said once, inside the action row it belongs to; there are no
    // half-empty status cards repeating the header and the buttons.
    val bbrHint = state?.let { MaintenanceTask.BBR.optimizationHint(it) }
    val bbrSubtitle = when {
        checking -> "در حال بررسی وضعیت شبکه…"
        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
        state == null -> "وضعیت بررسی نشده"
        bbrHint == OptimizationHint.BBR_EXTERNAL ->
            "BBR فعال است؛ تنظیم دستی دست نمی‌خورد"
        bbrHint == OptimizationHint.BBR_UNSUPPORTED ->
            "کرنل از BBR پشتیبانی نمی‌کند"
        bbrHint == OptimizationHint.BBR_UNSAFE ->
            "فایل تنظیم امن نیست؛ جزئیات را ببین"
        state.mrmBbrApplied == true && state.bbrActive == true ->
            "BBR فعال است؛ فقط تنظیم اپ حذف می‌شود"
        state.mrmBbrApplied == true && state.bbrActive == false ->
            "تنظیم اپ هست ولی BBR فعال نیست"
        state.mrmBbrApplied == true ->
            "تنظیم اپ هست؛ فعال بودن BBR نامعلوم است"
        state.congestionControl != null -> buildString {
            append("الگوریتم فعلی: ${state.congestionControl}")
            state.defaultQdisc?.let { append("؛ صف: $it") }
        }
        else -> "الگوریتم فعلی نامعلوم است"
    } + if (
        !checking && !failed && state?.mrmBbrApplied == true &&
        state.bbrBackupPresent == false
    ) "؛ پشتیبان مقدارهای قبلی پیدا نشد" else ""
    val timeHint = state?.let { MaintenanceTask.TIME_SYNC.optimizationHint(it) }
    val serverClock = state?.let {
        PersianFormat.serverClock(it.serverClockEpochSeconds, it.timezone)
    }
    val timeSubtitle = buildString {
        append(
            when {
                checking -> "در حال بررسی وضعیت ساعت…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.timeSyncActive == true && state.ntpEnabled == false ->
                    "همگام است؛ NTP خاموش است"
                state.timeSyncActive == true -> "همگام است"
                state.ntpEnabled == true && state.timeSyncActive == false ->
                    "NTP روشن است؛ هنوز همگام نیست"
                state.ntpEnabled == true ->
                    "NTP روشن است؛ همگام بودن نامعلوم است"
                timeHint == OptimizationHint.TIME_UNSUPPORTED ->
                    "ابزار همگام‌سازی پیدا نشد"
                state.ntpEnabled == false -> "NTP خاموش است"
                state.timeSyncActive == false -> "همگام نیست"
                else -> "وضعیت نامعلوم است"
            }
        )
        if (!checking && !failed && serverClock != null) {
            append("؛ ساعت سرور $serverClock")
        }
        if (!checking && !failed && serverClock != null) {
            append("؛ منطقهٔ زمانی ${state?.timezone ?: "UTC"}")
        } else if (!checking && !failed) state?.timezone?.let {
            append("؛ منطقهٔ زمانی $it")
        }
        if (!checking && !failed && serverClock != null) {
            PersianFormat.timezoneDifferenceNote(state?.timezone)?.let {
                append("؛ $it")
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "عملیات", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
            )
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                operationTask?.let { op ->
                    val operationLabel = when {
                        op == MaintenanceTask.BBR -> "BBR"
                        op.isDnsTask -> "DNS"
                        else -> op.label
                    }
                    UpdateUnifiedRow(
                        title = when {
                            operationRunning -> "در حال انجام: $operationLabel…"
                            operationSucceeded == true -> "تمام شد: $operationLabel"
                            operationSucceeded == false -> "ناموفق: $operationLabel"
                            else -> "نتیجه هنوز تأیید نشده: $operationLabel"
                        },
                        subtitle = if (operationRunning) {
                            "برای دیدن روند زنده بزن"
                        } else "برای دیدن نتیجه بزن",
                        icon = taskIcon(op),
                        iconTone = when {
                            operationRunning -> Warn
                            operationSucceeded == true -> SuccessGreen
                            operationSucceeded == false -> Danger
                            else -> Warn
                        },
                        onClick = onViewOperation
                    )
                    HorizontalDivider(color = LineSoft)
                }
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.BBR.actionLabel(it) }
                        ?: "فعال‌سازی BBR",
                    subtitle = bbrSubtitle,
                    icon = Icons.Default.Speed,
                    iconTone = if (state?.bbrActive == true) SuccessGreen else null,
                    warning = bbrHint == OptimizationHint.BBR_UNSUPPORTED ||
                        bbrHint == OptimizationHint.BBR_UNSAFE ||
                        (
                            state?.mrmBbrApplied == true &&
                                state.bbrBackupPresent == false
                            ),
                    info = "BBR الگوریتم کنترل ازدحام شبکه است و با صف fq " +
                        "برای سرعت و پایداری تانل‌ها به کار می‌رود. " +
                        "قبل از تغییر تأیید می‌گیری و تنظیم اپ از همین‌جا برگشت‌پذیر است.",
                    dimmed = !enabled,
                    onClick = onBbr
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.NET_PROFILE.actionLabel(it) }
                        ?: "پروفایل شبکهٔ سرور VPN",
                    subtitle = when {
                        checking -> "در حال بررسی وضعیت شبکه…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.mrmNetProfileApplied == true ->
                            "فعال است؛ بافر TCP تا ۶۴ مگابایت، صف اتصال ۸۱۹۲"
                        state.tcpRmemMax != null ->
                            "بافر فعلی TCP: ${PersianFormat.mib(state.tcpRmemMax)}؛ " +
                                "صف اتصال: ${state.somaxconn?.let { PersianFormat.digits(it) } ?: "نامعلوم"}"
                        else -> "وضعیت نامعلوم است"
                    },
                    icon = Icons.Default.Router,
                    iconTone = if (state?.mrmNetProfileApplied == true) {
                        SuccessGreen
                    } else null,
                    info = "بافرهای TCP و UDP و صف اتصال را برای سرور پرکاربر " +
                        "بزرگ‌تر می‌کند و keepalive اتصال مرده را زودتر پیدا می‌کند. " +
                        "مقدارهای قبلی ذخیره می‌شوند و از همین‌جا برگشت‌پذیر است.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.NET_PROFILE) }
                )
                HorizontalDivider(color = LineSoft)
                DnsMenu(
                    state = state, checking = checking, failed = failed,
                    dimmed = !enabled, onTask = onTask
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.NOFILE_LIMIT.actionLabel(it) }
                        ?: "سقف فایل باز (nofile)",
                    subtitle = when {
                        checking -> "در حال بررسی سقف فایل باز…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.mrmNofileApplied == true ->
                            "فعال است؛ سقف ۱٬۰۴۸٬۵۷۶ برای سرویس‌های تازه"
                        state.nofileSoftLimit != null ->
                            "سقف فعلی: ${PersianFormat.digits(state.nofileSoftLimit)}؛ " +
                                "پیشنهاد: ۱٬۰۴۸٬۵۷۶"
                        else -> "وضعیت نامعلوم است"
                    },
                    icon = Icons.Default.FolderOpen,
                    iconTone = if (state?.mrmNofileApplied == true) {
                        SuccessGreen
                    } else null,
                    info = "سقف فایل و سوکت باز سرویس‌ها را بالا می‌برد تا پنل و " +
                        "تانل پرکاربر به خطای too many open files نخورند. سرویس " +
                        "در حال اجرا بعد از ری‌استارت خودش سقف تازه را می‌گیرد.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.NOFILE_LIMIT) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = state?.let { MaintenanceTask.ZRAM.actionLabel(it) }
                        ?: "سواپ فشردهٔ zram",
                    subtitle = when {
                        checking -> "در حال بررسی zram…"
                        failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                        state == null -> "وضعیت بررسی نشده"
                        state.zramActive == true && state.mrmZramApplied == true ->
                            "فعال است؛ ${PersianFormat.gib(state.zramSizeKb)}" +
                                (state.zramAlgorithm?.let { "؛ $it" } ?: "")
                        state.zramActive == true ->
                            "zram دستی فعال است؛ تنظیمش دست نمی‌خورد"
                        state.zramAvailable == false ->
                            "کرنل از zram پشتیبانی نمی‌کند"
                        state.memTotalKb != null ->
                            "فعال نیست؛ نصف رم (${PersianFormat.gib(state.memTotalKb / 2)}) سواپ فشرده می‌شود"
                        else -> "فعال نیست"
                    },
                    icon = Icons.Default.Compress,
                    iconTone = if (state?.zramActive == true) SuccessGreen else null,
                    warning = state?.zramAvailable == false,
                    info = "سواپ فشرده داخل خود رم است؛ زیر فشار رم جلوی کشته شدن " +
                        "پنل و تانل را می‌گیرد و از سواپ دیسکی خیلی سریع‌تر است. " +
                        "بعد از ری‌استارت هم برمی‌گردد و از همین‌جا خاموش می‌شود.",
                    dimmed = !enabled,
                    onClick = { onTask(MaintenanceTask.ZRAM) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "همگام‌سازی ساعت",
                    subtitle = timeSubtitle,
                    icon = Icons.Default.Schedule,
                    iconTone = if (
                        state?.timeSyncActive == true && state.ntpEnabled != false
                    ) SuccessGreen else null,
                    warning = timeHint == OptimizationHint.TIME_UNSUPPORTED ||
                        (state?.timeSyncActive == true && state.ntpEnabled == false),
                    info = "NTP ساعت سرور را با ساعت دقیق همگام می‌کند؛ " +
                        "ساعت غلط گواهی SSL و توکن‌ها را خراب می‌کند. " +
                        "این عملیات فقط همگام‌سازی ساعت را روشن می‌کند و " +
                        "منطقهٔ زمانی عوض نمی‌شود.",
                    dimmed = !enabled,
                    onClick = onTime
                )
            }
        }
        OptimizeSection("سلامت و دیسک") {
            OptimizeTaskRow(
                MaintenanceTask.SERVER_HEALTH_REPORT, state, checking, failed,
                enabled, onTask,
                info = "فقط خواندنی است: سرویس خراب، ری‌استارت لازم، " +
                    "انقضای گواهی، پورت‌های بیرون از UFW و Docker، " +
                    "کمبود رم و ورود ناموفق SSH با عدد واقعی گزارش می‌شود؛ " +
                    "امتیاز ساختگی داده نمی‌شود.",
                warning = (state?.failedServiceCount ?: 0) > 0 ||
                    (state?.certNearestDays ?: 99) <= 14 ||
                    (state?.exposedPortCount ?: 0) > 0,
                good = state?.failedServiceCount == 0 &&
                    (state.certNearestDays ?: 99) > 14
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DISK_ANALYSIS, state, checking, failed,
                enabled, onTask,
                info = "فقط اندازه می‌گیرد و پیش‌نمایش پاک‌سازی را ذخیره " +
                    "می‌کند: کرنل قدیمی، لاگ چرخیده، coredump، کش‌ها، " +
                    "فایل موقت و فایل حذف‌شدهٔ هنوز باز.",
                warning = (state?.diskUsedPercent ?: 0) >= 90,
                good = state?.diskPreviewTotalKb != null
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DEEP_CLEANUP, state, checking, failed,
                enabled, onTask,
                info = "فقط با پیش‌نمایش تازهٔ تحلیل دیسک و تأیید جدا " +
                    "اجرا می‌شود. Volume و دیتابیس و ایمیج Docker و " +
                    "فایل کاربر دست نمی‌خورند.",
                warning = state?.diskPreviewEpochSeconds == null,
                good = false
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.DOCKER_LOG_LIMIT, state, checking, failed,
                enabled, onTask,
                info = "لاگ کانتینر تازه سقف ۱۰ مگابایت و ۳ فایل می‌گیرد " +
                    "تا دیسک پر نشود. Docker ری‌استارت می‌شود و تنظیم " +
                    "قبلی برای برگشت بکاپ می‌شود.",
                good = state?.mrmDockerLogLimit == true
            )
        }
        OptimizeSection("پایش و هشدار") {
            OptimizeTaskRow(
                MaintenanceTask.MONITORING, state, checking, failed,
                enabled, onTask,
                info = "هر ۵ دقیقه مصرف پردازنده، بار، رم، دیسک و شبکه " +
                    "ثبت می‌شود و vnStat ترافیک روزانه و ماهانه را نگه " +
                    "می‌دارد تا علت کندی بعداً معلوم باشد.",
                good = state?.mrmMonitorApplied == true
            )
            HorizontalDivider(color = LineSoft)
            TelegramAlertMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        OptimizeSection("حافظه و اتصال") {
            OptimizeTaskRow(
                MaintenanceTask.CONNTRACK, state, checking, failed,
                enabled, onTask,
                info = "سقف جدول ردیابی اتصال متناسب با رم بالا می‌رود " +
                    "تا با کاربر و Docker زیاد، اتصال تازه بی‌صدا دراپ " +
                    "نشود. مقدار قبلی برای برگشت ذخیره می‌شود.",
                warning = state?.conntrackMax != null &&
                    state.conntrackCount != null &&
                    state.conntrackCount > state.conntrackMax * 8 / 10,
                good = state?.mrmConntrackApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.EARLYOOM, state, checking, failed,
                enabled, onTask,
                info = "قبل از فریز کامل سرور زیر فشار رم، پروسس " +
                    "پرمصرف را محافظه‌کارانه می‌بندد تا SSH از دست " +
                    "نرود. sshd و systemd محافظت می‌شوند و swappiness " +
                    "متناسب با zram یا سواپ دیسکی تنظیم می‌شود.",
                good = state?.mrmEarlyoomApplied == true &&
                    state.earlyoomActive == true
            )
        }
        OptimizeSection("شبکهٔ پیشرفته") {
            OptimizeTaskRow(
                MaintenanceTask.NETWORK_DIAGNOSTICS, state, checking, failed,
                enabled, onTask,
                info = "فقط خواندنی: MTU، خطا و drop، retransmit، صف، " +
                    "جدول اتصال، پینگ، MTU مسیر و سرعت دانلود با فایل " +
                    "آزمایشی ۱۰ مگابایتی اندازه گرفته می‌شود.",
                warning = ((state?.interfaceRxDrops ?: 0) +
                    (state?.interfaceTxDrops ?: 0)) > 0,
                good = state?.defaultInterface != null &&
                    (state.interfaceRxErrors ?: 0L) == 0L &&
                    (state.interfaceTxErrors ?: 0L) == 0L
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.RPS, state, checking, failed,
                enabled, onTask,
                info = "پردازش بسته‌های ورودی بین همهٔ هسته‌ها پخش " +
                    "می‌شود تا یک هسته گلوگاه تانل‌ها نشود. ماسک قبلی " +
                    "ذخیره و بعد از ری‌استارت هم اعمال می‌شود.",
                warning = (state?.cpuCount ?: 0) == 1,
                good = state?.mrmRpsApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.MSS_CLAMP, state, checking, failed,
                enabled, onTask,
                info = "MSS اتصال TCP عبوری و خروجی با اندازهٔ مسیر " +
                    "هماهنگ می‌شود تا «وصل می‌شود ولی صفحه باز نمی‌شود» " +
                    "در تانل‌ها کمتر شود. قانون در زنجیرهٔ جدای اپ است.",
                good = state?.mrmMssApplied == true
            )
            HorizontalDivider(color = LineSoft)
            QdiscMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
            UpdateUnifiedRow(
                title = "بررسی دوباره وضعیت",
                subtitle = if (checking) {
                    "در حال بررسی وضعیت اپتیمایز…"
                } else "وضعیت همهٔ ابزارهای اپتیمایز از سرور تازه خوانده می‌شود",
                icon = Icons.Default.Refresh,
                enabled = enabled && !checking,
                dimmed = !enabled || checking,
                onClick = onRetry
            )
        }
    }
}

/**
 * Optimize stage 2 (1.4.54) sections in the same flat row
 * language as stage 1: one section header, one card, hairline
 * dividers, real status inside each action row, small «!» help
 * beside every title and no chevron on anything that is not a
 * menu. Nothing here looks tappable that is not.
 */
@Composable
private fun OptimizeSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
        )
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
            content()
        }
    }
}

@Composable
private fun OptimizeTaskRow(
    task: MaintenanceTask,
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    enabled: Boolean,
    onTask: (MaintenanceTask) -> Unit,
    info: String,
    warning: Boolean = false,
    good: Boolean = false
) {
    UpdateUnifiedRow(
        title = state?.let { task.actionLabel(it) } ?: task.label,
        subtitle = when {
            checking -> "در حال بررسی وضعیت…"
            failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
            state == null -> "وضعیت بررسی نشده"
            else -> task.stateLabel(state)
        },
        icon = taskIcon(task),
        iconTone = if (good) SuccessGreen else null,
        warning = warning,
        info = info,
        dimmed = !enabled,
        onClick = { onTask(task) }
    )
}

/**
 * Firewall stage 1 (1.4.56): same flat row language as the
 * optimize page. Real status lives inside each action row, the
 * small «!» help sits beside titles, good status is green, the
 * running operation is a row inside the first card and
 * «بررسی دوباره وضعیت» is always at the bottom. Docker UFW
 * bypass closing and IP whitelisting are not built here.
 */
@Composable
private fun FirewallActions(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    enabled: Boolean,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {},
    onTask: (MaintenanceTask) -> Unit = {},
    onRetry: () -> Unit = {}
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OptimizeSection("فایروال UFW") {
            operationTask?.let { op ->
                UpdateUnifiedRow(
                    title = when {
                        operationRunning -> "در حال انجام: ${op.label}…"
                        operationSucceeded == true -> "تمام شد: ${op.label}"
                        operationSucceeded == false -> "ناموفق: ${op.label}"
                        else -> "نتیجه هنوز تأیید نشده: ${op.label}"
                    },
                    subtitle = if (operationRunning) {
                        "برای دیدن روند زنده بزن"
                    } else "برای دیدن نتیجه بزن",
                    icon = taskIcon(op),
                    iconTone = when {
                        operationRunning -> Warn
                        operationSucceeded == true -> SuccessGreen
                        operationSucceeded == false -> Danger
                        else -> Warn
                    },
                    onClick = onViewOperation
                )
                HorizontalDivider(color = LineSoft)
            }
            OptimizeTaskRow(
                MaintenanceTask.UFW, state, checking, failed, enabled, onTask,
                info = "روشن‌کردن فایروال اول پورت SSH و پورت‌های " +
                    "شنوندهٔ بیرونی فعلی را اجازه می‌دهد و بعد پیش‌فرض " +
                    "ورودی را می‌بندد تا پنل و تانل قطع نشوند. سرویس " +
                    "فقط محلی باز نمی‌شود. خاموش‌کردن، قانون‌ها را نگه می‌دارد.",
                warning = state?.ufwActive == false,
                good = state?.ufwActive == true
            )
            HorizontalDivider(color = LineSoft)
            UfwRulesMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.SSH_RATE_LIMIT, state, checking, failed,
                enabled, onTask,
                info = "قانون limit روی پورت واقعی SSH می‌نشیند: " +
                    "۶ اتصال تازه یا بیشتر از یک IP در ۳۰ ثانیه، " +
                    "اتصال بعدی را موقتاً رد می‌کند. اجازهٔ SSH " +
                    "پایین‌تر می‌ماند تا برگشت قفل نکند.",
                warning = state?.ufwInstalled == false,
                good = state?.sshRateLimited == true
            )
        }
        OptimizeSection("Fail2Ban") {
            OptimizeTaskRow(
                MaintenanceTask.FAIL2BAN, state, checking, failed, enabled, onTask,
                info = "۵ ورود ناموفق SSH در ۱۰ دقیقه، یک ساعت " +
                    "مسدود می‌شود. تنظیم اپ فایل جداست و jail.local " +
                    "دستی تو بازنویسی نمی‌شود؛ فعال بودن jail بعد از " +
                    "ری‌لود از خود Fail2Ban تأیید می‌شود.",
                warning = state?.fail2banActive == false,
                good = state?.fail2banActive == true &&
                    state.mrmFail2banApplied == true
            )
            HorizontalDivider(color = LineSoft)
            OptimizeTaskRow(
                MaintenanceTask.FAIL2BAN_RECIDIVE, state, checking, failed,
                enabled, onTask,
                info = "IPای که در یک روز چند بار مسدود شود، یک " +
                    "هفته مسدود می‌شود. اگر recidive دستی خودت فعال " +
                    "باشد دست نمی‌خورد و از اینجا خاموش نمی‌شود.",
                warning = state?.recidiveActive == true &&
                    state.mrmRecidiveApplied != true,
                good = state?.recidiveActive == true &&
                    state.mrmRecidiveApplied == true
            )
            HorizontalDivider(color = LineSoft)
            Fail2banBannedMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
            HorizontalDivider(color = LineSoft)
            Fail2banIgnoreMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        OptimizeSection("هشدار ورود") {
            SshLoginAlertMenu(
                state = state, checking = checking, failed = failed,
                dimmed = !enabled, onTask = onTask
            )
        }
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
            UpdateUnifiedRow(
                title = "بررسی دوباره وضعیت",
                subtitle = if (checking) {
                    "در حال بررسی وضعیت فایروال…"
                } else "قانون‌ها، مسدودها و وضعیت فایروال از سرور تازه خوانده می‌شود",
                icon = Icons.Default.Refresh,
                enabled = enabled && !checking,
                dimmed = !enabled || checking,
                onClick = onRetry
            )
        }
    }
}

/**
 * UFW rule manager: the real rules from the probe, delete with
 * the protected SSH/panel guard, and open/close one port. A
 * protected rule shows why it cannot be deleted instead of a
 * dead button; nothing non-tappable looks tappable.
 */
@Composable
private fun UfwRulesMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var portText by rememberSaveable { mutableStateOf("") }
    var protocol by rememberSaveable { mutableStateOf("tcp") }
    val port = FirewallActionConfig.parsePort(portText)
    val protectedPorts = state?.protectedFirewallPorts.orEmpty()
    val isProtected = port != null && port in protectedPorts
    val alreadyAllowed = port != null && state?.ufwRules?.any {
        it.action == "ALLOW" && it.port == port && it.protocol == protocol &&
            it.direction == "IN" && it.from == "Anywhere"
    } == true
    val alreadyDenied = port != null && state?.ufwRules?.any {
        it.action == "DENY" && it.port == port && it.protocol == protocol &&
            it.direction == "IN" && it.from == "Anywhere"
    } == true
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "مدیر قانون‌های UFW",
            subtitle = when {
                checking -> "در حال خواندن قانون‌های واقعی…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.ufwInstalled == false -> "UFW نصب نیست"
                else -> "${PersianFormat.digits(state.ufwRules.size)} قانون" +
                    (state.ufwDefaultIncoming?.let {
                        "؛ ورودی پیش‌فرض: $it"
                    } ?: "") +
                    if (state.ufwActive == true) "؛ فایروال روشن است"
                    else "؛ فایروال خاموش است"
            },
            icon = Icons.Default.Rule,
            iconTone = if (state?.ufwActive == true) SuccessGreen else null,
            warning = state?.ufwInstalled == false,
            info = "قانون‌های واقعی UFW از سرور خوانده می‌شوند. " +
                "پورت SSH و پورت شناخته‌شدهٔ پنل که واقعاً شنونده " +
                "یا منتشرشده است محافظت می‌شود و بسته یا بی‌اجازه " +
                "نمی‌شود. حذف، درست قبل از اجرا با قانون فعلی " +
                "سرور تطبیق داده می‌شود.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state == null || state.ufwRules.isEmpty()) {
                    Text(
                        if (state?.ufwInstalled == false) {
                            "UFW نصب نیست؛ اول فایروال را روشن کن."
                        } else "قانونی از سرور خوانده نشد.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else {
                    state.ufwRules.forEach { rule ->
                        val ruleProtected = rule.action in setOf("ALLOW", "LIMIT") &&
                            rule.port != null && rule.port in protectedPorts
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    PersianFormat.mixed(
                                        (if (rule.number > 0) {
                                            "${PersianFormat.digits(rule.number)}. "
                                        } else "") + rule.summary +
                                            if (ruleProtected) "؛ محافظت‌شده" else ""
                                    ),
                                    color = TextPrimary, fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides LayoutDirection.Ltr
                                ) {
                                    Text(
                                        rule.raw, color = Muted,
                                        fontSize = 12.sp, lineHeight = 16.sp,
                                        textAlign = TextAlign.Start
                                    )
                                }
                            }
                            if (ruleProtected) {
                                Text(
                                    "SSH/پنل", color = SuccessGreen,
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        FirewallActionConfig.selectedRule = rule
                                        onTask(MaintenanceTask.UFW_RULE_DELETE)
                                    },
                                    enabled = !dimmed,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("حذف", color = Danger, fontSize = 12.sp)
                                }
                            }
                        }
                        HorizontalDivider(color = LineSoft)
                    }
                }
                Field(
                    label = "پورت",
                    value = portText,
                    placeholder = "مثلاً 2097",
                    supporting = "پورت SSH و پنل محافظت‌شده بسته نمی‌شود",
                    error = if (portText.isNotBlank() && port == null) {
                        "پورت باید بین ۱ تا ۶۵۵۳۵ باشد"
                    } else null,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { portText = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        protocol == "tcp",
                        { protocol = "tcp" },
                        { Text("TCP") },
                        colors = chipColors()
                    )
                    FilterChip(
                        protocol == "udp",
                        { protocol = "udp" },
                        { Text("UDP") },
                        colors = chipColors()
                    )
                }
                if (isProtected) {
                    Text(
                        "این پورت محافظت‌شده است (SSH یا پنلِ در حال شنود یا منتشرشده) و بسته نمی‌شود.",
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else if (alreadyAllowed || alreadyDenied) {
                    Text(
                        if (alreadyAllowed) {
                            "این پورت همین حالا باز است."
                        } else "این پورت همین حالا بسته است.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else if (port != null && state?.listeningTcpPorts?.contains(port) == true) {
                    Text(
                        "این پورت همین حالا روی سرور شنونده است؛ بستنش کاربران همان سرویس را قطع می‌کند.",
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            FirewallActionConfig.rulePort = port
                            FirewallActionConfig.ruleProtocol = protocol
                            onTask(MaintenanceTask.UFW_RULE_ALLOW)
                        },
                        enabled = !dimmed && port != null && !alreadyAllowed &&
                            state?.ufwInstalled == true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("باز کردن پورت", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            FirewallActionConfig.rulePort = port
                            FirewallActionConfig.ruleProtocol = protocol
                            onTask(MaintenanceTask.UFW_RULE_DENY)
                        },
                        enabled = !dimmed && port != null && !isProtected &&
                            !alreadyDenied && state?.ufwInstalled == true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("بستن پورت", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/** Banned IPs from sshd and recidive, each with its unban action. */
@Composable
private fun Fail2banBannedMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "IPهای مسدود",
            subtitle = when {
                checking -> "در حال خواندن فهرست مسدودها…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                else -> MaintenanceTask.FAIL2BAN_UNBAN.stateLabel(state)
            },
            icon = Icons.Default.Block,
            iconTone = if (state?.fail2banActive == true &&
                state.allBannedIps.isEmpty()
            ) SuccessGreen else null,
            warning = (state?.allBannedIps?.size ?: 0) > 0,
            info = "فهرست واقعی IPهای مسدود از jailهای sshd و " +
                "recidive خوانده می‌شود. آزاد کردن از هر دو jail " +
                "انجام و بعد دوباره از Fail2Ban تأیید می‌شود.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state == null || state.allBannedIps.isEmpty()) {
                    Text(
                        if (state?.fail2banActive != true) {
                            "Fail2Ban فعال نیست."
                        } else "IP مسدودی نیست.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else {
                    state.allBannedIps.forEach { ip ->
                        val jails = buildList {
                            if (ip in state.fail2banBannedIps) add("sshd")
                            if (ip in state.fail2banRecidiveBannedIps) add("recidive")
                        }.joinToString(" و ")
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides LayoutDirection.Ltr
                                ) {
                                    Text(
                                        ip, color = TextPrimary, fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Start
                                    )
                                }
                                Text(
                                    "مسدود در $jails",
                                    color = Muted, fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            TextButton(
                                onClick = {
                                    FirewallActionConfig.unbanIp = ip
                                    onTask(MaintenanceTask.FAIL2BAN_UNBAN)
                                },
                                enabled = !dimmed,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("آزاد کردن", color = Accent, fontSize = 12.sp)
                            }
                        }
                        HorizontalDivider(color = LineSoft)
                    }
                }
            }
        }
    }
}

/** ignoreip self-exemption: current entries, remove, add, my IP. */
@Composable
private fun Fail2banIgnoreMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var ipText by rememberSaveable { mutableStateOf("") }
    val entry = ipText.trim()
    val valid = FirewallActionConfig.isValidIgnoreEntry(entry)
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "معافیت IP خودت",
            subtitle = when {
                checking -> "در حال خواندن معافیت‌ها…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                else -> MaintenanceTask.FAIL2BAN_IGNORE_IP.stateLabel(state) +
                    (state.sshClientIp?.let { "؛ IP تو از دید سرور: $it" } ?: "")
            },
            icon = Icons.Default.VerifiedUser,
            iconTone = if (state?.mrmFail2banIgnoreIps?.isNotEmpty() == true) {
                SuccessGreen
            } else null,
            info = "IP ثابت خودت را معاف کن تا با رمز اشتباه هم " +
                "مسدود نشوی. بازهٔ خیلی بزرگ پذیرفته نمی‌شود و " +
                "معافیت دستی تو حذف نمی‌شود. اگر با پروکسی وصل " +
                "می‌شوی، IP پروکسی دیده می‌شود؛ آن را معاف نکن.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val ignoreIps = state?.mrmFail2banIgnoreIps.orEmpty()
                if (ignoreIps.isEmpty()) {
                    Text(
                        "معافیت اپ ثبت نشده است.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                } else {
                    ignoreIps.forEach { existing ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                Text(
                                    existing, color = TextPrimary,
                                    fontSize = 13.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            TextButton(
                                onClick = {
                                    FirewallActionConfig.ignoreIp = existing
                                    onTask(MaintenanceTask.FAIL2BAN_IGNORE_IP)
                                },
                                enabled = !dimmed,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("برداشتن", color = Danger, fontSize = 12.sp)
                            }
                        }
                        HorizontalDivider(color = LineSoft)
                    }
                }
                Field(
                    label = "IP یا بازهٔ کوچک",
                    value = ipText,
                    placeholder = "IP ثابت خودت",
                    supporting = "فقط IP ثابت خودت؛ بازهٔ بزرگ پذیرفته نمی‌شود",
                    error = if (entry.isNotBlank() && !valid) {
                        "IP یا بازهٔ کوچک معتبر نیست"
                    } else null,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { ipText = it }
                )
                if (state?.sshClientIp != null) {
                    OutlinedButton(
                        onClick = { ipText = state.sshClientIp },
                        enabled = !dimmed,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            "استفاده از IP فعلی من (${state.sshClientIp})",
                            fontSize = 12.sp
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        FirewallActionConfig.ignoreIp = entry
                        onTask(MaintenanceTask.FAIL2BAN_IGNORE_IP)
                    },
                    enabled = !dimmed && valid &&
                        state?.fail2banInstalled == true &&
                        entry !in state.mrmFail2banIgnoreIps,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("معاف کردن این IP", fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Successful SSH login Telegram alert. Shares the bot/chat env
 * file with the optimize-page alerts; disabling one never
 * silently breaks the other. Token travels only on stdin.
 */
@Composable
private fun SshLoginAlertMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var tokenText by remember { mutableStateOf("") }
    var chatText by remember { mutableStateOf("") }
    val tokenValid = TelegramAlertConfig.isValidToken(tokenText)
    val chatValid = TelegramAlertConfig.isValidChatId(chatText)
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "هشدار تلگرام ورود موفق SSH",
            subtitle = when {
                checking -> "در حال بررسی وضعیت هشدار ورود…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                else -> MaintenanceTask.SSH_LOGIN_ALERT.stateLabel(state)
            },
            icon = Icons.Default.NotificationsActive,
            iconTone = if (state?.mrmSshLoginAlertApplied == true &&
                state.sshLoginAlertTimerActive == true
            ) SuccessGreen else null,
            warning = state?.mrmSshLoginAlertApplied == true &&
                state.sshLoginAlertTimerActive != true,
            info = "هر ورود موفق تازه با نام کاربر، IP مبدأ، روش " +
                "ورود و ساعت فرستاده می‌شود؛ ورودهای قبلی دوباره " +
                "فرستاده نمی‌شوند. توکن فقط از راه stdin به سرور " +
                "می‌رود و در لاگ دیده نمی‌شود.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state?.telegramConfigPresent == true &&
                    state.mrmSshLoginAlertApplied != true
                ) {
                    OutlinedButton(
                        onClick = { onTask(MaintenanceTask.SSH_LOGIN_ALERT) },
                        enabled = !dimmed,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            "روشن کردن با ربات ذخیره‌شده",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
                PasswordField(
                    label = "توکن ربات تلگرام",
                    value = tokenText,
                    supporting = "توکن رباتی که خودت با BotFather ساخته‌ای",
                    error = if (tokenText.isNotBlank() && !tokenValid) {
                        "قالب توکن درست نیست"
                    } else null,
                    imeAction = ImeAction.Next,
                    onChange = { tokenText = it }
                )
                Field(
                    label = "شناسهٔ چت",
                    value = chatText,
                    placeholder = "123456789",
                    supporting = "شناسهٔ عددی چت یا نام کاربری کانال با @",
                    error = if (chatText.isNotBlank() && !chatValid) {
                        "شناسهٔ چت معتبر نیست"
                    } else null,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { chatText = it }
                )
                OutlinedButton(
                    onClick = {
                        TelegramAlertConfig.botToken = tokenText.trim()
                        TelegramAlertConfig.chatId = chatText.trim()
                        tokenText = ""
                        chatText = ""
                        onTask(MaintenanceTask.SSH_LOGIN_ALERT)
                    },
                    enabled = !dimmed && tokenValid && chatValid,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        if (state?.mrmSshLoginAlertApplied == true) {
                            "به‌روزرسانی ربات و چت"
                        } else "ذخیره و روشن کردن هشدار ورود",
                        fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            if (state?.mrmSshLoginAlertApplied == true) {
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "فرستادن پیام تست ورود",
                    subtitle = "با همان ربات و چت ذخیره‌شده روی سرور",
                    icon = Icons.Default.Send,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = { onTask(MaintenanceTask.SSH_LOGIN_ALERT_TEST) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "خاموش کردن هشدار ورود SSH",
                    subtitle = "تایمر و اسکریپت ورود حذف می‌شوند؛ توکن فقط اگر هشدار دیگری نباشد حذف می‌شود",
                    icon = Icons.Default.NotificationsOff,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = {
                        TelegramAlertConfig.clear()
                        onTask(MaintenanceTask.SSH_LOGIN_ALERT)
                    }
                )
            }
        }
    }
}

/**
 * Telegram alerts (stage 2): one expandable row like the DNS
 * menu. Token and chat id are entered here, validated on the
 * phone and handed to the model holder only when the save
 * button is tapped; they travel to the server on stdin and are
 * never shown again. Test and disable rows appear only when
 * alerts are really configured on the server.
 */
@Composable
private fun TelegramAlertMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Token/chat live in memory only, never in saved state.
    var tokenText by remember { mutableStateOf("") }
    var chatText by remember { mutableStateOf("") }
    val tokenValid = TelegramAlertConfig.isValidToken(tokenText)
    val chatValid = TelegramAlertConfig.isValidChatId(chatText)
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "هشدار تلگرام",
            subtitle = when {
                checking -> "در حال بررسی وضعیت هشدار…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                else -> MaintenanceTask.TELEGRAM_ALERTS.stateLabel(state)
            },
            icon = Icons.Default.NotificationsActive,
            iconTone = if (state?.mrmTelegramApplied == true &&
                state.telegramTimerActive == true
            ) SuccessGreen else null,
            warning = state?.mrmTelegramApplied == true &&
                state.telegramTimerActive != true,
            info = "دیسک پر، سرویس خراب و گواهی نزدیک انقضا هر ۵ " +
                "دقیقه بررسی می‌شود و هشدار تکراری حداکثر هر ۶ ساعت " +
                "یک بار می‌آید تا اسپم نشود. توکن فقط از راه stdin " +
                "به سرور می‌رود و در لاگ دیده نمی‌شود.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PasswordField(
                    label = "توکن ربات تلگرام",
                    value = tokenText,
                    supporting = "توکن رباتی که خودت با BotFather ساخته‌ای",
                    error = if (tokenText.isNotBlank() && !tokenValid) {
                        "قالب توکن درست نیست"
                    } else null,
                    imeAction = ImeAction.Next,
                    onChange = { tokenText = it }
                )
                Field(
                    label = "شناسهٔ چت",
                    value = chatText,
                    placeholder = "123456789",
                    supporting = "شناسهٔ عددی چت یا نام کاربری کانال با @",
                    error = if (chatText.isNotBlank() && !chatValid) {
                        "شناسهٔ چت معتبر نیست"
                    } else null,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { chatText = it }
                )
                OutlinedButton(
                    onClick = {
                        TelegramAlertConfig.botToken = tokenText.trim()
                        TelegramAlertConfig.chatId = chatText.trim()
                        tokenText = ""
                        chatText = ""
                        onTask(MaintenanceTask.TELEGRAM_ALERTS)
                    },
                    enabled = !dimmed && tokenValid && chatValid,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (state?.mrmTelegramApplied == true) {
                            "به‌روزرسانی ربات و چت"
                        } else "ذخیره و روشن کردن هشدار",
                        color = TextPrimary, fontWeight = FontWeight.Bold
                    )
                }
            }
            if (state?.mrmTelegramApplied == true) {
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "فرستادن پیام تست",
                    subtitle = "با همان ربات و چت ذخیره‌شده روی سرور",
                    icon = Icons.Default.Send,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = { onTask(MaintenanceTask.TELEGRAM_ALERT_TEST) }
                )
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "خاموش کردن هشدار تلگرام",
                    subtitle = "تایمر و اسکریپت و فایل توکن از سرور حذف می‌شوند",
                    icon = Icons.Default.NotificationsOff,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = {
                        TelegramAlertConfig.clear()
                        onTask(MaintenanceTask.TELEGRAM_ALERTS)
                    }
                )
            }
        }
    }
}

/**
 * Qdisc choice (stage 2): one expandable row; current queue is
 * the main row's subtitle, fq_codel and CAKE are their own
 * action rows and restore appears only when a backup exists.
 */
@Composable
private fun QdiscMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "صف شبکه (fq_codel / CAKE)",
            subtitle = when {
                checking -> "در حال خواندن صف فعلی…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.qdiscKind != null -> "صف فعلی: ${state.qdiscKind}" +
                    if (state.mrmQdiscApplied == true) "؛ تنظیم اپ است" else ""
                state.defaultQdisc != null -> "صف پیش‌فرض: ${state.defaultQdisc}"
                else -> "صف فعلی نامعلوم است"
            },
            icon = Icons.Default.Queue,
            iconTone = if (state?.mrmQdiscApplied == true) {
                SuccessGreen
            } else null,
            warning = state?.mrmBbrApplied == true,
            info = "fq_codel و CAKE تأخیر زیر بار را برای ریله و تانل " +
                "کم می‌کنند. صف قبلی برای برگشت ذخیره می‌شود. اگر " +
                "BBR اپ فعال باشد، اول باید خاموش شود چون با صف fq " +
                "کار می‌کند.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            UpdateUnifiedRow(
                title = "انتخاب صف fq_codel",
                subtitle = MaintenanceTask.QDISC_FQ_CODEL.stateLabel(
                    state ?: MaintenanceState()
                ),
                icon = if (state?.qdiscKind == "fq_codel") {
                    Icons.Default.CheckCircle
                } else Icons.Default.Queue,
                iconTone = if (state?.qdiscKind == "fq_codel") {
                    SuccessGreen
                } else null,
                dimmed = dimmed,
                showChevron = false,
                onClick = { onTask(MaintenanceTask.QDISC_FQ_CODEL) }
            )
            HorizontalDivider(color = LineSoft)
            UpdateUnifiedRow(
                title = "انتخاب صف CAKE",
                subtitle = MaintenanceTask.QDISC_CAKE.stateLabel(
                    state ?: MaintenanceState()
                ),
                icon = if (state?.qdiscKind == "cake") {
                    Icons.Default.CheckCircle
                } else Icons.Default.Queue,
                iconTone = if (state?.qdiscKind == "cake") {
                    SuccessGreen
                } else null,
                dimmed = dimmed,
                showChevron = false,
                onClick = { onTask(MaintenanceTask.QDISC_CAKE) }
            )
            if (state?.qdiscBackupPresent == true) {
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "برگشت به صف قبلی",
                    subtitle = "صف قبل از انتخاب با این اپ برگردانده می‌شود",
                    icon = Icons.Default.History,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = { onTask(MaintenanceTask.QDISC_RESTORE) }
                )
            }
        }
    }
}

/**
 * DNS switcher (stage 1, 1.4.52): one expandable row like the
 * «میرور» menu. Current DNS is the main row's subtitle; every
 * provider is its own action row with its servers as subtitle,
 * plus speed test, a custom address field and restore. Nothing
 * here looks tappable that is not.
 */
@Composable
private fun DnsMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var customText by rememberSaveable { mutableStateOf("") }
    val customServers = DnsProviders.parseCustom(customText)
    val currentTask = state?.let { DnsProviders.matchingTask(it.dnsServers) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "تعویض DNS",
            subtitle = when {
                checking -> "در حال خواندن DNS فعلی…"
                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                state == null -> "وضعیت بررسی نشده"
                state.dnsServers.isEmpty() -> "DNS فعلی نامعلوم است"
                else -> "فعلی: ${DnsProviders.currentLabel(state)}"
            },
            icon = Icons.Default.Dns,
            iconTone = if (state?.mrmDnsApplied == true) SuccessGreen else null,
            info = "شکن و 403 و الکترو و رادار و بگذر برای باز شدن " +
                "سرویس‌های محدود به IP ایران‌اند؛ کلادفلر و گوگل و Quad9 " +
                "جهانی‌اند. قبل از تعویض بکاپ گرفته می‌شود، بعد از تعویض " +
                "حل نام تست می‌شود و اگر رد شود وضعیت قبلی خودکار برمی‌گردد.",
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            DnsProviders.providers.forEach { (task, servers) ->
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = DnsProviders.labelFor(task),
                    subtitle = servers.joinToString(" و ") +
                        if (task == currentTask) "؛ فعلی" else "",
                    icon = if (task == currentTask) {
                        Icons.Default.CheckCircle
                    } else Icons.Default.Dns,
                    iconTone = if (task == currentTask) SuccessGreen else null,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = { onTask(task) }
                )
            }
            HorizontalDivider(color = LineSoft)
            UpdateUnifiedRow(
                title = "تست سرعت DNSها",
                subtitle = "سرعت پاسخ هر هشت DNS و DNS فعلی از خود سرور؛ بدون تغییر تنظیم",
                icon = Icons.Default.Speed,
                dimmed = dimmed,
                showChevron = false,
                onClick = { onTask(MaintenanceTask.DNS_SPEED_TEST) }
            )
            HorizontalDivider(color = LineSoft)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Field(
                    label = "DNS دلخواه",
                    value = customText,
                    placeholder = "1.1.1.1 1.0.0.1",
                    supporting = "یک یا دو آدرس IPv4 با فاصله جدا کن",
                    error = if (customText.isNotBlank() && customServers.isEmpty()) {
                        "آدرس معتبر نیست؛ یک یا دو IPv4 درست وارد کن"
                    } else null,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    ltr = true,
                    onChange = { customText = it }
                )
                OutlinedButton(
                    onClick = {
                        DnsProviders.customServers = customServers
                        onTask(MaintenanceTask.DNS_CUSTOM)
                    },
                    enabled = !dimmed && customServers.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("اعمال DNS دلخواه", color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
            if (state?.mrmDnsBackup == true) {
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = "برگشت به DNS پیش‌فرض",
                    subtitle = "وضعیت قبل از اولین تعویض با این اپ برمی‌گردد",
                    icon = Icons.Default.History,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = { onTask(MaintenanceTask.DNS_RESTORE) }
                )
            }
        }
    }
}

@Composable
private fun OptimizationStatusCard(
    task: MaintenanceTask, state: MaintenanceState?, checking: Boolean, failed: Boolean
) {
    // Compact status for confirmation/result only; the optimize
    // list itself carries status inside its action rows (1.4.49).
    val title = when {
        task == MaintenanceTask.BBR -> "BBR"
        task == MaintenanceTask.TIME_SYNC -> "همگام‌سازی ساعت"
        task.isDnsTask -> "DNS"
        else -> task.label
    }
    val icon = taskIcon(task)
    val good = state != null && when (task) {
        MaintenanceTask.BBR -> state.bbrActive == true
        MaintenanceTask.TIME_SYNC ->
            state.timeSyncActive == true && state.ntpEnabled != false
        MaintenanceTask.NET_PROFILE -> state.mrmNetProfileApplied == true
        MaintenanceTask.NOFILE_LIMIT -> state.mrmNofileApplied == true
        MaintenanceTask.ZRAM -> state.zramActive == true
        MaintenanceTask.SERVER_HEALTH_REPORT ->
            state.failedServiceCount == 0 &&
                (state.certNearestDays ?: 99) > 14 &&
                (state.exposedPortCount ?: 0) == 0
        MaintenanceTask.DISK_ANALYSIS -> state.diskPreviewTotalKb != null
        MaintenanceTask.DOCKER_LOG_LIMIT -> state.mrmDockerLogLimit == true
        MaintenanceTask.CONNTRACK -> state.mrmConntrackApplied == true
        MaintenanceTask.MONITORING -> state.mrmMonitorApplied == true
        MaintenanceTask.TELEGRAM_ALERTS,
        MaintenanceTask.TELEGRAM_ALERT_TEST ->
            state.mrmTelegramApplied == true &&
                state.telegramTimerActive == true
        MaintenanceTask.EARLYOOM ->
            state.mrmEarlyoomApplied == true && state.earlyoomActive == true
        MaintenanceTask.NETWORK_DIAGNOSTICS -> state.defaultInterface != null
        MaintenanceTask.RPS -> state.mrmRpsApplied == true
        MaintenanceTask.MSS_CLAMP -> state.mrmMssApplied == true
        MaintenanceTask.QDISC_FQ_CODEL -> state.qdiscKind == "fq_codel"
        MaintenanceTask.QDISC_CAKE -> state.qdiscKind == "cake"
        MaintenanceTask.FAIL2BAN ->
            state.fail2banActive == true && state.mrmFail2banApplied == true
        MaintenanceTask.UFW -> state.ufwActive == true
        MaintenanceTask.UFW_RULE_ALLOW, MaintenanceTask.UFW_RULE_DENY,
        MaintenanceTask.UFW_RULE_DELETE -> state.ufwInstalled == true
        MaintenanceTask.SSH_RATE_LIMIT -> state.sshRateLimited == true
        MaintenanceTask.FAIL2BAN_RECIDIVE ->
            state.recidiveActive == true && state.mrmRecidiveApplied == true
        MaintenanceTask.FAIL2BAN_UNBAN ->
            state.fail2banActive == true && state.allBannedIps.isEmpty()
        MaintenanceTask.FAIL2BAN_IGNORE_IP ->
            state.mrmFail2banIgnoreIps.isNotEmpty()
        MaintenanceTask.SSH_LOGIN_ALERT, MaintenanceTask.SSH_LOGIN_ALERT_TEST ->
            state.mrmSshLoginAlertApplied == true &&
                state.sshLoginAlertTimerActive == true
        else -> task.isDnsTask && state.dnsServers.isNotEmpty()
    }
    val subtitle = when {
        checking -> "در حال بررسی وضعیت…"
        failed -> "بررسی انجام نشد"
        state == null -> "وضعیت بررسی نشده"
        task == MaintenanceTask.BBR -> buildString {
            append(task.stateLabel(state))
            state.defaultQdisc?.let { append("؛ صف $it") }
            if (state.bbrActive == true && state.mrmBbrApplied == false) {
                append("؛ تنظیم دستی یا خارج از اپ است")
            }
            if (state.mrmBbrApplied == true && state.bbrBackupPresent == false) {
                append("؛ پشتیبان مقدارهای قبلی پیدا نشد")
            }
        }
        task == MaintenanceTask.TIME_SYNC -> buildString {
            append(task.stateLabel(state))
            val clock = PersianFormat.serverClock(
                state.serverClockEpochSeconds, state.timezone
            )
            clock?.let { append("؛ ساعت سرور $it") }
            if (clock != null) {
                append("؛ منطقهٔ زمانی ${state.timezone ?: "UTC"}")
                PersianFormat.timezoneDifferenceNote(state.timezone)?.let {
                    append("؛ $it")
                }
            } else state.timezone?.let { append("؛ منطقهٔ زمانی $it") }
        }
        else -> task.stateLabel(state)
    }
    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
        UpdateUnifiedRow(
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconTone = if (good) SuccessGreen else null,
            warning = failed ||
                (task == MaintenanceTask.BBR && state?.bbrConfigUnsafe == true) ||
                (task == MaintenanceTask.BBR && state?.bbrAvailable == false) ||
                (task == MaintenanceTask.ZRAM && state?.zramAvailable == false) ||
                (
                    task == MaintenanceTask.TIME_SYNC &&
                        state?.timeSyncActive == true && state.ntpEnabled == false
                    ),
            showChevron = false,
            clickableRow = false,
            onClick = {}
        )
    }
}

@Composable
private fun OptimizationConfirmation(
    task: MaintenanceTask, state: MaintenanceState?, probing: Boolean, failed: Boolean, status: String?,
    onRetry: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit
) {
    val hint = task.optimizationHint(state)
    val blocker = state?.let { task.blocker(it) }
    if (!probing && !failed && hint != OptimizationHint.NONE) {
        val (title, detail, tone) = when (hint) {
            OptimizationHint.BBR_EXTERNAL -> Triple("BBR از قبل فعال است", blocker ?: "تنظیم خارج از اپ دست نمی‌خورد.", SuccessGreen)
            OptimizationHint.BBR_UNSUPPORTED -> Triple("کرنل از BBR پشتیبانی نمی‌کند", blocker ?: "تنظیم شبکه عوض نمی‌شود.", Warn)
            OptimizationHint.BBR_UNSAFE -> Triple("فایل تنظیم امن نیست", blocker ?: "برای جلوگیری از تغییر فایل دیگری، عملیات انجام نمی‌شود.", Danger)
            OptimizationHint.TIME_SYNCED -> Triple("ساعت همین حالا همگام است", if (state?.ntpEnabled == true)
                "روشن بودن NTP و همگام بودن ساعت تأیید شد؛ تغییری لازم نیست." else "همگام بودن ساعت تأیید شد؛ تغییری لازم نیست.", SuccessGreen)
            OptimizationHint.TIME_UNSUPPORTED -> Triple("ابزار همگام‌سازی پیدا نشد", blocker ?: "تنظیم ساعت عوض نمی‌شود.", Warn)
            OptimizationHint.DNS_ALREADY -> Triple(
                "DNS همین حالا ${DnsProviders.labelFor(task)} است",
                "سرور همین حالا از همین DNS استفاده می‌کند؛ تغییری لازم نیست.",
                SuccessGreen
            )
            OptimizationHint.ZRAM_EXTERNAL -> Triple("zram از قبل فعال است", blocker ?: "تنظیم خارج از اپ دست نمی‌خورد.", SuccessGreen)
            OptimizationHint.ZRAM_UNSUPPORTED -> Triple("کرنل از zram پشتیبانی نمی‌کند", blocker ?: "چیزی عوض نمی‌شود.", Warn)
            OptimizationHint.EARLYOOM_EXTERNAL -> Triple("earlyoom از قبل فعال است", blocker ?: "تنظیم خارج از اپ دست نمی‌خورد.", SuccessGreen)
            OptimizationHint.QDISC_ALREADY -> Triple("همین صف از قبل فعال است", "صف فعلی سرور همین انتخاب است؛ تغییری لازم نیست.", SuccessGreen)
            OptimizationHint.RPS_SINGLE_CORE -> Triple("سرور فقط یک هسته دارد", blocker ?: "RPS روی یک هسته فایده‌ای ندارد.", Warn)
            OptimizationHint.RECIDIVE_EXTERNAL -> Triple("مسدودی بلندمدت از قبل فعال است", blocker ?: "تنظیم خارج از اپ دست نمی‌خورد.", SuccessGreen)
            OptimizationHint.NONE -> Triple("", "", Muted)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OptimizationStatusCard(task, state, false, false)
            if (tone == SuccessGreen || tone == Danger) {
                Text(PersianFormat.mixed(title), color = tone, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(PersianFormat.mixed(detail), color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                if (tone == SuccessGreen) Text("هیچ تغییری انجام نشد.", color = Muted, fontSize = 12.sp)
            } else UpdateNotice(title, detail)
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("برگشت", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LivingRaised)
            .border(1.dp, LivingLine, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(taskIcon(task), null, tint = Accent, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(PersianFormat.mixed(when {
                    task == MaintenanceTask.BBR && state?.mrmBbrApplied == true -> "تأیید حذف تنظیم BBR"
                    task.isDnsTask && task != MaintenanceTask.DNS_SPEED_TEST -> "تأیید تعویض DNS"
                    task == MaintenanceTask.DNS_SPEED_TEST -> "تأیید تست سرعت DNSها"
                    task.isFirewallTask -> "تأیید تغییر فایروال"
                    else -> "تأیید تغییر تنظیم"
                }),
                    color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("هنوز هیچ تغییری انجام نشده است.", color = Muted, fontSize = 12.sp)
            }
        }
        Text(task.description, color = TextPrimary, fontSize = 13.sp, lineHeight = 20.sp)
        if (probing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
            Text("در حال بررسی تازهٔ وضعیت سرور…", color = Muted, fontSize = 12.sp)
        } else if (failed || state == null) {
            UpdateNotice("وضعیت تازه گرفته نشد", status ?: "برای تأیید، اول وضعیت سرور باید بررسی شود.")
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text("بررسی دوباره", color = TextPrimary)
            }
        } else {
            OptimizationStatusCard(task, state, false, false)
            task.confirmationDetails(state)?.let { Text(PersianFormat.mixed(it), color = Muted, fontSize = 12.sp, lineHeight = 19.sp) }
            blocker?.let { UpdateNotice("الان قابل اجرا نیست", it) }
        }
        UpdateNotice("خطر", task.risk)
        Text(task.reversible, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Button(
            onClick = onConfirm, enabled = state != null && blocker == null && !probing && !failed,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk,
                disabledContainerColor = Raised, disabledContentColor = Muted)
        ) {
            Text(when {
                task == MaintenanceTask.BBR && state?.mrmBbrApplied == true ->
                    "تأیید و حذف تنظیم BBR"
                task == MaintenanceTask.BBR -> "تأیید و فعال‌سازی BBR"
                task == MaintenanceTask.TIME_SYNC -> "تأیید و روشن کردن NTP"
                task == MaintenanceTask.DNS_SPEED_TEST -> "تأیید و شروع تست سرعت"
                task == MaintenanceTask.DNS_RESTORE -> "تأیید و برگشت به DNS پیش‌فرض"
                task.isDnsTask -> "تأیید و تعویض DNS"
                state != null -> "تأیید و ${task.actionLabel(state)}"
                else -> "تأیید و اجرا"
            }, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("لغو و برگشت", color = TextPrimary)
        }
    }
}

@Composable
private fun OptimizationOperationCard(
    task: MaintenanceTask, result: MaintenanceOperationResult?, before: MaintenanceState?, state: MaintenanceState?,
    running: Boolean, checking: Boolean, elapsed: Long, log: String, status: String?, failed: Boolean,
    startedAt: Long, onRecheck: () -> Unit
) {
    var logExpanded by remember(task, startedAt) { mutableStateOf(false) }
    val outcome = result?.optimizationOutcome
    val tone = when {
        running || checking -> Accent
        outcome == OptimizationOutcome.VERIFIED -> SuccessGreen
        outcome == OptimizationOutcome.FAILED || outcome == OptimizationOutcome.UNCHANGED -> Danger
        outcome != null -> Warn
        else -> Muted
    }
    val title = when {
        checking -> "در حال بررسی نتیجه"
        running -> when {
            task == MaintenanceTask.BBR -> "در حال تغییر تنظیم BBR"
            task == MaintenanceTask.TIME_SYNC -> "در حال همگام‌سازی ساعت"
            task == MaintenanceTask.DNS_SPEED_TEST -> "در حال تست سرعت DNSها"
            task.isDnsTask -> "در حال تعویض DNS"
            else -> "در حال انجام: ${task.label}"
        }
        result != null -> MaintenanceFeedback.optimizationTitle(task, result, before)
        else -> task.label
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LivingRaised)
            .border(1.dp, if (tone == Accent) LivingLine else tone, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(if (tone == Accent) AccentSoft else Raised),
                contentAlignment = Alignment.Center) {
                if (running || checking) CircularProgressIndicator(Modifier.size(21.dp), color = Accent, strokeWidth = 2.dp)
                else Icon(if (outcome == OptimizationOutcome.VERIFIED) Icons.Default.CheckCircle else Icons.Default.Info,
                    null, tint = tone, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(PersianFormat.mixed(title), color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (running || checking) Text(if (checking) "وضعیت تازه از سرور گرفته می‌شود." else "اگر برگردی، کار روی سرور ادامه دارد؛ از داشبورد و همین صفحه قابل پیگیری است.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            PanelBadge(PersianFormat.mixed("${if (running || checking) "زمان سپری‌شده" else "مدت اجرا"}: ${PersianFormat.digits(MaintenanceFeedback.elapsedLabel(elapsed))}"), Muted)
        }
        if (running || checking) {
            Text(PersianFormat.mixed(if (checking) "در حال بررسی وضعیت تازهٔ سرور" else if (log.isBlank() && status?.contains("قبل از شروع") == true)
                "در حال گرفتن وضعیت تازهٔ قبل از شروع" else MaintenanceFeedback.phase(task, log)),
                color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val progress = if (checking) 0.97f else MaintenanceFeedback.progress(task, log)
            Text(
                if (progress != null)
                    "پیشرفت تقریبی: ${PersianFormat.percent((progress * 100).toInt())}"
                else "درصد دقیق معلوم نیست؛ مرحلهٔ فعلی بالا نوشته شده است.",
                color = Muted, fontSize = 12.sp
            )
            Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)).background(Raised)) {
                if (progress != null) Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(99.dp)).background(Accent)) else if (mrmMotionEnabled()) {
                    val transition = rememberInfiniteTransition(label = "optimizationProgress")
                    val slide by transition.animateFloat(initialValue = 0f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing), RepeatMode.Restart), label = "optimizationProgressSlide")
                    Box(Modifier.fillMaxWidth(0.3f).fillMaxHeight().align(
                        androidx.compose.ui.BiasAlignment(horizontalBias = 1f - 2f * slide, verticalBias = 0f)
                    ).clip(RoundedCornerShape(99.dp)).background(Accent))
                } else Box(Modifier.fillMaxWidth(0.3f).fillMaxHeight().align(Alignment.Center)
                    .clip(RoundedCornerShape(99.dp)).background(Accent))
            }
        }
        if (result != null && !checking) {
            when (outcome) {
                OptimizationOutcome.PENDING -> when (task) {
                    MaintenanceTask.BBR -> UpdateNotice(
                        "مقدار قبلی معلوم نیست", "فایل تنظیم اپ حذف شد، اما BBR هنوز فعال است. برای جلوگیری از تغییر تنظیمات دیگر، مقدار فعلی عوض نشد؛ ممکن است بعد از ری‌استارت خاموش شود."
                    )
                    MaintenanceTask.TIME_SYNC -> UpdateNotice(
                        "روشن بودن با همگام بودن فرق دارد", "NTP روشن است ولی سرور هنوز همگام بودن ساعت را تأیید نکرده؛ ممکن است چند دقیقه طول بکشد. وضعیت را دوباره بررسی کن."
                    )
                    else -> UpdateNotice(
                        "نتیجه هنوز کامل تأیید نشده", "تنظیم نوشته شد ولی وضعیت تازهٔ سرور هنوز آن را کامل نشان نمی‌دهد؛ وضعیت را دوباره بررسی کن."
                    )
                }
                OptimizationOutcome.UNVERIFIED -> UpdateNotice("نتیجه قطعی نیست", if (result.unknown)
                    "نتیجهٔ عملیات هنوز معلوم نیست؛ کار ممکن است روی سرور ادامه داشته باشد." else
                    "عملیات پایان یافت، اما وضعیت تازهٔ سرور گرفته نشد یا تغییر قابل تأیید نبود.")
                OptimizationOutcome.UNCHANGED -> UpdateNotice("تغییر دیده نشد", when {
                    task == MaintenanceTask.BBR ->
                        "تنظیم یا مقدار مؤثر BBR تغییر نکرده است؛ جزئیات فنی را ببین."
                    task == MaintenanceTask.TIME_SYNC ->
                        "NTP هنوز روشن نیست؛ سرویس یا دسترسی سرور را بررسی کن."
                    task.isDnsTask ->
                        "DNS فعلی عوض نشده است؛ اگر تست حل نام رد شده باشد، وضعیت قبلی خودکار برگشته است."
                    else -> "وضعیت تازه همان قبلی است؛ جزئیات فنی را ببین."
                })
                OptimizationOutcome.FAILED -> UpdateNotice("عملیات ناموفق بود", "تنظیم تأیید نشد؛ جزئیات فنی را ببین. اگر تغییر ناقص بود، وضعیت تازه در همین صفحه دیده می‌شود.")
                OptimizationOutcome.VERIFIED -> Text(when {
                    task == MaintenanceTask.BBR && before?.mrmBbrApplied == true ->
                        "فایل تنظیم اپ حذف شد و مقدارهای قبلی برگشتند."
                    task == MaintenanceTask.BBR ->
                        "BBR و صف fq فعال و روی سرور تأیید شدند."
                    task == MaintenanceTask.TIME_SYNC ->
                        "همگام بودن واقعی ساعت روی سرور تأیید شد؛ منطقهٔ زمانی تغییر نکرد."
                    task == MaintenanceTask.DNS_SPEED_TEST ->
                        "سرعت پاسخ هر DNS در جزئیات فنی آمده است؛ سریع‌ترین را از فهرست انتخاب کن."
                    task == MaintenanceTask.DNS_RESTORE ->
                        "DNS به وضعیت قبل از اولین تعویض برگشت و حل نام روی سرور تأیید شد."
                    task.isDnsTask ->
                        "DNS تازه روی سرور تأیید شد و حل نام کار می‌کند."
                    task == MaintenanceTask.NET_PROFILE ->
                        "پروفایل شبکه روی سرور تأیید شد؛ مقدارهای قبلی برای برگشت ذخیره‌اند."
                    task == MaintenanceTask.NOFILE_LIMIT ->
                        "سقف فایل باز روی سرور تأیید شد؛ سرویس در حال اجرا بعد از ری‌استارت خودش آن را می‌گیرد."
                    task == MaintenanceTask.ZRAM ->
                        "zram روی سرور فعال و تأیید شد و بعد از ری‌استارت هم برمی‌گردد."
                    task == MaintenanceTask.SERVER_HEALTH_REPORT ->
                        "گزارش از وضعیت واقعی سرور گرفته شد؛ جزئیاتش در لاگ همین صفحه است."
                    task == MaintenanceTask.DISK_ANALYSIS ->
                        "پیش‌نمایش پاک‌سازی ذخیره شد؛ حالا پاک‌سازی عمیق با همان عددها تأیید می‌گیرد."
                    task == MaintenanceTask.DEEP_CLEANUP ->
                        "پاک‌سازی انجام شد و پیش‌نمایش مصرف شد؛ فضای آزادشده در جزئیات فنی آمده است."
                    task == MaintenanceTask.DOCKER_LOG_LIMIT ->
                        "سقف لاگ Docker روی سرور تأیید شد؛ کانتینر موجود بعد از ساخته‌شدن دوباره آن را می‌گیرد."
                    task == MaintenanceTask.CONNTRACK ->
                        "سقف جدول اتصال‌ها روی سرور تأیید شد؛ مقدار قبلی برای برگشت ذخیره است."
                    task == MaintenanceTask.MONITORING ->
                        "پایش منابع و vnStat روی سرور تأیید شدند؛ ترافیک روزانه و ماهانه در ردیف پایش دیده می‌شود."
                    task == MaintenanceTask.TELEGRAM_ALERTS ->
                        "وضعیت هشدار تلگرام روی سرور تأیید شد؛ برای اطمینان پیام تست را بفرست."
                    task == MaintenanceTask.TELEGRAM_ALERT_TEST ->
                        "پیام تست فرستاده شد؛ اگر نرسید، شناسهٔ چت و دسترسی سرور به تلگرام را بررسی کن."
                    task == MaintenanceTask.EARLYOOM ->
                        "محافظ کمبود رم و swappiness روی سرور تأیید شدند."
                    task == MaintenanceTask.NETWORK_DIAGNOSTICS ->
                        "تشخیص شبکه از اندازه‌گیری واقعی سرور گرفته شد؛ جزئیاتش در لاگ همین صفحه است."
                    task == MaintenanceTask.RPS ->
                        "RPS روی کارت شبکهٔ اصلی تأیید شد و بعد از ری‌استارت هم برمی‌گردد."
                    task == MaintenanceTask.MSS_CLAMP ->
                        "قانون MSS clamp روی سرور تأیید شد و بعد از ری‌استارت هم برمی‌گردد."
                    task == MaintenanceTask.QDISC_FQ_CODEL ||
                        task == MaintenanceTask.QDISC_CAKE ||
                        task == MaintenanceTask.QDISC_RESTORE ->
                        "صف شبکه روی سرور تأیید شد؛ صف قبلی برای برگشت ذخیره است."
                    task.isFirewallTask ->
                        "تغییر فایروال روی سرور با پروب تازه تأیید شد؛ وضعیت واقعی در کارت زیر آمده است."
                    else -> "تغییر روی سرور تأیید شد."
                }, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                null -> Unit
            }
            if (state != null && !result.unknown) OptimizationStatusCard(task, state, false, false)
            if (outcome != OptimizationOutcome.VERIFIED) OutlinedButton(onClick = onRecheck, modifier = Modifier.fillMaxWidth()) {
                Text("بررسی دوباره وضعیت", color = TextPrimary)
            }
            result.exitCode?.let { Text(PersianFormat.exitCode(it), color = Danger, fontSize = 12.sp) }
        }
        if (failed && status != null && !running && !checking) Text(PersianFormat.mixed(status),
            color = if (outcome == OptimizationOutcome.UNVERIFIED) Warn else Danger, fontSize = 12.sp, lineHeight = 19.sp)
        if (log.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("جزئیات فنی", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { logExpanded = !logExpanded }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                    Text(if (logExpanded) "جمع‌کردن لاگ" else "نمایش لاگ کامل", color = Muted, fontSize = 12.sp)
                    Icon(if (logExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = Muted, modifier = Modifier.size(17.dp))
                }
            }
            if (logExpanded) {
                val logScroll = rememberScrollState()
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(log.lineSequence().toList().takeLast(80).joinToString("\n"), color = TermText,
                        fontSize = 12.sp, lineHeight = 18.sp, fontFamily = Mono,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp).verticalScroll(logScroll)
                            .clip(RoundedCornerShape(12.dp)).background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp)).padding(10.dp))
                }
            }
        }
    }
}

@Composable
private fun UpdateActions(
    overview: UpdateOverview,
    state: MaintenanceState?,
    enabled: Boolean,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {},
    serverOsName: String? = null,
    kernel: String? = null,
    history: List<OperationHistoryRecord> = emptyList(),
    checking: Boolean = false,
    onRefresh: () -> Unit,
    onUpgrade: () -> Unit,
    onCombined: () -> Unit,
    onFull: () -> Unit,
    onMirror: () -> Unit = {},
    onMirrorRestore: () -> Unit = {},
    onAyeneh: () -> Unit = {}
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        UpdateOverviewCard(
            overview,
            operationTask = operationTask,
            operationRunning = operationRunning,
            operationSucceeded = operationSucceeded,
            onViewOperation = onViewOperation
        )
        if (state?.rebootRequired == true) {
            UpdateNotice(
                "ری‌استارت لازم است",
                "برای فعال شدن بعضی آپدیت‌ها، سرور باید ری‌استارت شود."
            )
        }
        Column(Modifier.fillMaxWidth()) {
            Text(
                "عملیات", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
            )
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
        val nothingToInstall = overview.count == 0 && state?.updatesAvailable != null
        // Order is the workflow (1.4.38): first آپدیت (refresh the
        // list, installs nothing), then آپگرید (install ready
        // packages). Full upgrade below explains its difference.
        // 1.4.45 unified page: every operation is the same row —
        // same height, icon tile, type and chevron as the approved
        // mockup. While an operation runs, openTask redirects a tap
        // to its live progress instead of starting a second one, so
        // No row is ever disabled: with nothing to install the
        // tap opens the explanation instead of dead-tapping.
        UpdateUnifiedRow(
            title = "آپدیت",
            subtitle = "قدم اول؛ فقط فهرست بسته‌ها تازه می‌شود",
            icon = Icons.Default.Refresh,
            dimmed = !enabled,
            onClick = onRefresh
        )
        HorizontalDivider(color = LineSoft)
        UpdateUnifiedRow(
            title = "آپگرید بسته‌ها",
            subtitle = if (nothingToInstall) {
                "الان بسته‌ای برای نصب نیست"
            } else "قدم دوم؛ نسخه‌های تازهٔ بسته‌های آماده نصب می‌شود",
            icon = Icons.Default.Download,
            dimmed = !enabled,
            onClick = onUpgrade
        )
        HorizontalDivider(color = LineSoft)
        UpdateUnifiedRow(
            title = "آپدیت و آپگرید با هم",
            subtitle = "پشت سر هم، با تأیید جدا برای هر قدم",
            icon = Icons.Default.SwapVert,
            dimmed = !enabled,
            onClick = onCombined
        )
        HorizontalDivider(color = LineSoft)
        if (state?.packageManager != "dnf") {
            UpdateUnifiedRow(
                title = "آپگرید کامل سرور",
                subtitle = when {
                    (state?.keptBackUpdates ?: 0) > 0 ->
                        "پیشرفته؛ مثل آپگرید معمولی، ولی وابستگی تازه هم نصب می‌کند"
                    state != null && (state.phasedUpdates ?: 0) > 0 &&
                        (state.updatesAvailable == 0 || state.keptBackUpdates == 0) ->
                        "پیشرفته؛ وابستگی تازه هم نصب می‌کند، ولی برای بسته‌های مرحله‌ای راه‌حل نیست"
                    (state?.phasedUpdates ?: 0) > 0 ->
                        "پیشرفته؛ وابستگی تازه هم نصب می‌کند؛ بسته‌های مرحله‌ای نصب نمی‌شوند"
                    state != null && state.packageManager == "apt" &&
                        (state.updatesAvailable == 0 || state.keptBackUpdates == 0) ->
                        "پیشرفته؛ فقط وقتی وابستگی تازه لازم است"
                    state?.packageManager == "apt" ->
                        "پیشرفته؛ وابستگی تازه هم نصب می‌کند؛ وضعیت نگه‌داشته‌شده‌ها نامعلوم است"
                    else -> "پیشرفته؛ وابستگی تازه هم نصب می‌کند؛ فقط apt و با تأیید جدا"
                },
                icon = Icons.Default.MyLocation,
                warning = (state?.keptBackUpdates ?: 0) > 0,
                dimmed = !enabled,
                onClick = onFull
            )
        }
        // 1.4.45: apt mirror switching and Ayeneh are one «میرور»
        // menu row, not two separate rows; inside it they stay two
        // clearly separate sections (apt vs pip/npm/Gradle/Maven).
        HorizontalDivider(color = LineSoft)
        MirrorMenu(
            state = state,
            checking = checking,
            dimmed = !enabled,
            onMirror = onMirror,
            onMirrorRestore = onMirrorRestore,
            onAyeneh = onAyeneh
        )
        }
        }
        // 1.4.46: details/history are reference, not operations —
        // their own section and card, outside «عملیات».
        Column(Modifier.fillMaxWidth()) {
            Text(
                "جزئیات و سابقه", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
            )
            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                UpdateDetailsCard(
                    state = state,
                    serverOsName = serverOsName,
                    kernel = kernel
                )
                HorizontalDivider(color = LineSoft)
                UpdateHistoryCard(history)
            }
        }
    }
}

@Composable
private fun UpdateDetailRow(
    label: String, value: String, tone: Color = TextPrimary, latinValue: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Text(
            // Whole Latin phrases (OS, kernel, mirror URL) stay one
            // LTR isolate; token-wise mixed() flips their order.
            if (latinValue) PersianFormat.latinPhrase(value) else PersianFormat.mixed(value),
            color = tone, fontSize = 13.sp,
            fontWeight = FontWeight.Medium, lineHeight = 18.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * One expand cue for every expandable block on this page (RTL convention):
 * closed = ‹ like the other rows, open = ⌄ pointing down.
 */
@Composable
private fun UpdateExpandChevron(expanded: Boolean, tint: Color) {
    Icon(
        Icons.Default.ChevronLeft, null, tint = tint,
        modifier = Modifier.size(20.dp).rotate(if (expanded) -90f else 0f)
    )
}

@Composable
private fun UpdateDetailsCard(
    state: MaintenanceState?,
    serverOsName: String?,
    kernel: String?
) {
    // Collapsed by default, below the history: reference info,
    // not part of the operations flow (user asked why it was
    // always on screen). One tap expands it.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "جزئیات سرور و بسته‌ها",
            subtitle = "سیستم‌عامل، کرنل، مدیر بسته و بسته‌های نگه‌داشته‌شده",
            icon = Icons.Default.Info,
            expanded = expanded,
            onClick = { expanded = !expanded }
        )
        if (expanded) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        val osName = state?.osName ?: serverOsName
        if (osName != null) UpdateDetailRow("سیستم‌عامل", osName, latinValue = true)
        if (kernel != null) UpdateDetailRow("کرنل", kernel, latinValue = true)
        state?.packageManager?.let { UpdateDetailRow("مدیر بسته", it) }
        state?.updateCacheEpochSeconds?.let { epoch ->
            PersianFormat.checkedAtEpoch(epoch)
                ?.removePrefix("آخرین بررسی: ")?.let { whenLabel ->
                    UpdateDetailRow("آخرین تازه‌سازی فهرست", whenLabel)
                }
        }
        when (state?.rebootRequired) {
            true -> UpdateDetailRow(
                "نیاز به ری‌استارت", "بله؛ برای فعال شدن بعضی آپدیت‌ها", Warn
            )
            false -> UpdateDetailRow("نیاز به ری‌استارت", "نه", Muted)
            null -> Unit
        }
        when (state?.unattendedActive) {
            true -> UpdateDetailRow("آپدیت خودکار امنیتی", "فعال است", Accent)
            false -> UpdateDetailRow("آپدیت خودکار امنیتی", "فعال نیست", Warn)
            null -> Unit
        }
        state?.diskFreeKb?.let {
            UpdateDetailRow("فضای خالی دیسک", PersianFormat.gib(it))
        }
        if ((state?.phasedUpdates ?: 0) > 0) UpdateDetailRow(
            "بسته‌های مرحله‌ای",
            "${PersianFormat.digits(state?.phasedUpdates ?: 0)} بسته؛ فعلاً نصب نمی‌شوند",
            Warn
        )
        if ((state?.keptBackUpdates ?: 0) > 0) UpdateDetailRow(
            "بسته‌های نگه‌داشته‌شده",
            "${PersianFormat.digits(state?.keptBackUpdates ?: 0)} بسته؛ وابستگی تازه می‌خواهند",
            Warn
        )
        if ((state?.phasedUpdates ?: 0) > 0) Text(
            "چرا مرحله‌ای‌ها می‌مانند؟ اوبونتو بعضی آپدیت‌ها را تدریجی " +
                "برای سرورها آزاد می‌کند؛ آپدیت و آپگرید زودتر نصبشان " +
                "نمی‌کنند و باید صبر کنی تا نوبت این سرور برسد.",
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp
        )
        if ((state?.keptBackUpdates ?: 0) > 0) Text(
            "چرا نگه‌داشته‌شده‌ها می‌مانند؟ آپگرید معمولی وابستگی تازه " +
                "نصب نمی‌کند؛ برای آن‌ها «آپگرید کامل سرور» جداست.",
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp
        )
        // Package sources: aggregate counts per suite from the
        // real pending list; the package list itself stays hidden.
        val sources = state?.updatePackages
            ?.mapNotNull { it.suite?.takeIf { suite -> suite.isNotBlank() } }
            ?.groupingBy { it }?.eachCount()
            ?.entries?.sortedByDescending { it.value }
            .orEmpty()
        if (sources.isNotEmpty()) {
            Text(
                "منابع بسته‌های منتظر", color = Muted, fontSize = 13.sp,
                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold
            )
            sources.take(4).forEach { (suite, count) ->
                UpdateDetailRow(
                    PersianFormat.latinPhrase(suite),
                    "${PersianFormat.digits(count)} بسته"
                )
            }
            if (sources.size > 4) Text(
                PersianFormat.mixed(
                    "و ${PersianFormat.digits(sources.size - 4)} منبع دیگر"
                ),
                color = Faint, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        if (state == null && osName == null && kernel == null) Text(
            "جزئیات هنوز بررسی نشده است.",
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp
        )
        }
        }
    }
}

@Composable
private fun UpdateHistoryCard(history: List<OperationHistoryRecord>) {
    // Last on the page and collapsed by default: past results are
    // reference, not the next action. One row, same as the others.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "تاریخچهٔ آخرین عملیات",
            subtitle = if (history.isEmpty()) {
                "هنوز عملیاتی ثبت نشده"
            } else "${PersianFormat.digits(history.size)} نتیجهٔ ثبت‌شده",
            icon = Icons.Default.History,
            expanded = expanded,
            onClick = { expanded = !expanded }
        )
        if (expanded) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        if (history.isEmpty()) {
            Text(
                "هنوز عملیاتی از این صفحه ثبت نشده؛ بعد از اولین آپدیت، آپگرید یا تعویض میرور، نتیجه‌اش اینجا دیده می‌شود.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp
            )
        } else {
            history.take(5).forEach { record ->
                val (outcome, tone) = when (record.succeeded) {
                    true -> "تمام شد" to Accent
                    false -> "ناموفق" to Danger
                    null -> "نتیجه نامعلوم" to Warn
                }
                val whenLabel = PersianFormat.checkedAtEpoch(
                    record.finishedAtEpochSeconds
                )?.removePrefix("آخرین بررسی: ")
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        when (record.succeeded) {
                            true -> Icons.Default.CheckCircle
                            false -> Icons.Default.Warning
                            null -> Icons.Default.Info
                        },
                        null, tint = tone, modifier = Modifier.size(20.dp)
                    )
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            PersianFormat.mixed(
                                if (record.task == MaintenanceTask.BBR) "BBR"
                                else record.task.label
                            ),
                            color = TextPrimary, fontSize = 13.sp,
                            lineHeight = 18.sp, fontWeight = FontWeight.Medium
                        )
                        if (whenLabel != null) Text(
                            whenLabel, color = Faint, fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Text(
                        outcome, color = tone, fontSize = 13.sp,
                        lineHeight = 18.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        }
        }
    }
}

/**
 * The one row language of the update page (Concept-1 redesign,
 * 2026-12-29): flat dashboard-style rows — bare icon, no card;
 * hairline dividers are drawn by the parent group in
 * UpdateActions. Clicks/semantics stay exactly as before.
 */
@Composable
private fun UpdateUnifiedRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    warning: Boolean = false,
    iconTone: Color? = null,
    expanded: Boolean? = null,
    // Long explanation hidden behind a «!» badge; opens on tap.
    info: String? = null,
    showChevron: Boolean = true,
    clickableRow: Boolean = true,
    onClick: () -> Unit
) {
    // Dimmed (an operation is running) fades the row like disabled
    // but taps still redirect to the live operation view.
    val faded = !enabled || dimmed
    var infoOpen by rememberSaveable(title) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(
                if (clickableRow) Modifier.clickable(
                    enabled = enabled, onClickLabel = title, role = Role.Button
                ) { onClick() } else Modifier
            )
            .semantics {
                if (expanded != null) {
                    stateDescription = if (expanded) "باز است" else "بسته است"
                }
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            icon, null,
            tint = when {
                faded -> Faint
                warning -> Warn
                iconTone != null -> iconTone
                else -> Accent
            },
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // 1.4.48: the small «!» help badge sits beside the
            // title itself, not as a large badge at the row edge.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    PersianFormat.mixed(title),
                    color = if (faded) Faint else TextPrimary,
                    fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (info != null) {
                    InfoBadge(open = infoOpen, label = "توضیح $title") {
                        infoOpen = !infoOpen
                    }
                }
            }
            // Subtitle (current state) always shows; the «!» note
            // opens below it instead of replacing it (1.4.47).
            if (subtitle.isNotEmpty()) Text(
                PersianFormat.mixed(subtitle),
                color = if (faded) Faint else Muted,
                fontSize = 12.sp, lineHeight = 16.sp
            )
            if (info != null && infoOpen) {
                Text(
                    PersianFormat.mixed(info),
                    color = if (faded) Faint else Muted,
                    fontSize = 12.sp, lineHeight = 16.sp
                )
            }
        }
        // Same ‹ glyph as every other row; open turns it to point
        // down. The two mirror action rows opt out (1.4.48): their
        // title-side «!» is cue enough and the chevron was noise.
        if (showChevron) {
            Icon(
                Icons.Default.ChevronLeft,
                null,
                tint = if (faded) Faint else Muted,
                modifier = Modifier.size(20.dp)
                    .rotate(if (expanded == true) -90f else 0f)
            )
        }
    }
}
/** The «!» help badge: compact 24dp target around a 14dp ring. */
@Composable
private fun InfoBadge(open: Boolean, label: String, onToggle: () -> Unit) {
    val tone = if (open) Accent else Muted
    Box(
        Modifier.size(24.dp)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(14.dp).border(1.dp, tone, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "!", color = tone, fontSize = 12.sp, lineHeight = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * One «میرور» menu row (1.4.45). Inside it, apt mirror switching
 * and Ayeneh stay two separate sections: apt is for the server's
 * own packages, Ayeneh is for pip/npm/Gradle/Maven and never apt.
 * Every action keeps its old wiring, confirmation and rollback.
 */
@Composable
private fun MirrorMenu(
    state: MaintenanceState?,
    checking: Boolean,
    dimmed: Boolean = false,
    onMirror: () -> Unit,
    onMirrorRestore: () -> Unit,
    onAyeneh: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val dnf = state?.packageManager == "dnf"
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = "میرور",
            subtitle = if (dnf) "آینهٔ ابزار توسعه" else "apt و آینه",
            icon = Icons.Default.SwapHoriz,
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            // 1.4.47: no separate fact rows for the current apt
            // mirror or Ayeneh — each fact is the subtitle of its
            // own action row, so nothing looks tappable that is
            // not. The «!» help badge stays on the action rows.
            // Only the dnf note and the backup fact remain rows:
            // neither has an action row of its own here.
            HorizontalDivider(color = LineSoft)
            if (dnf) {
                MirrorStatusRow(
                    title = "میرور apt",
                    value = "روی این سرور نیست (dnf)",
                    info = "این سرور dnf دارد؛ میرور apt برایش نیست."
                )
                HorizontalDivider(color = LineSoft)
            } else {
                if (state?.aptMirrorBackup == true) {
                    val whenLabel = state.aptMirrorBackupEpochSeconds?.let { epoch ->
                        PersianFormat.checkedAtEpoch(epoch)?.removePrefix("آخرین بررسی: ")
                    }
                    MirrorStatusRow(
                        title = "بکاپ میرور قبلی",
                        value = if (whenLabel != null) "هست؛ $whenLabel" else "هست",
                        valueTone = Accent
                    )
                    HorizontalDivider(color = LineSoft)
                }
                UpdateUnifiedRow(
                    title = "تست سرعت و انتخاب بهترین میرور",
                    subtitle = "میرور فعلی: " + (state?.aptMirror?.let {
                        PersianFormat.latinPhrase(it)
                    } ?: if (checking) "در حال خواندن…" else "هنوز خوانده نشده"),
                    info = "برای آپدیت و آپگرید بسته‌های خود سرور است؛ سریع‌ترین میرور انتخاب می‌شود و تعویض با بکاپ و برگشت خودکار است",
                    icon = Icons.Default.Speed,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = onMirror
                )
                if (state?.aptMirrorBackup == true) {
                    HorizontalDivider(color = LineSoft)
                    UpdateUnifiedRow(
                        title = "برگشت به میرور قبلی",
                        subtitle = "",
                        info = "منابع apt از بکاپ قبلی برمی‌گردند؛ برگشت هم برگشت‌پذیر است",
                        icon = Icons.Default.History,
                        dimmed = dimmed,
                        onClick = onMirrorRestore
                    )
                }
                HorizontalDivider(color = LineSoft)
            }
            UpdateUnifiedRow(
                title = if (state?.ayenehInstalled == true) "تست سرعت آینه" else "نصب و تست آینه",
                subtitle = "آینهٔ ابزار توسعه: " + when (state?.ayenehInstalled) {
                    true -> "نصب است"
                    false -> "نصب نیست"
                    null -> "بررسی نشده"
                },
                info = "برای pip و npm و Gradle و Maven است، نه apt؛ " + when {
                    state?.ayenehInstalled == true ->
                        "هر سه رجیستری PyPI و npm و Gradle بنچمارک می‌شوند و بسته‌ای نصب نمی‌شود"
                    state?.gitAvailable == true && state.cargoAvailable == true ->
                        "از سورس پین‌شده ساخته و بعد تست می‌شود"
                    state?.ayenehInstalled == false ->
                        "ابزار لازم روی سرور نیست و فایل بدون تأیید امضا نصب نمی‌شود"
                    else -> "اول وضعیت سرور بررسی می‌شود"
                },
                icon = Icons.Default.SwapHoriz,
                dimmed = dimmed,
                showChevron = false,
                onClick = onAyeneh
            )
        }
    }
}

/**
 * A fact about the server, not an action: muted label, plain value,
 * no arrow, no tap. The «!» only opens a note under the value.
 */
@Composable
private fun MirrorStatusRow(
    title: String,
    value: String,
    valueTone: Color = TextPrimary,
    latinValue: Boolean = false,
    info: String? = null
) {
    var infoOpen by rememberSaveable(title) { mutableStateOf(false) }
    // 1.4.46: same 14/9 padding as UpdateUnifiedRow; the value sits
    // in a framed inset box so a fact never reads as a tappable row.
    // No chevron here — only the «!» help badge is tappable.
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(PersianFormat.mixed(title), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            if (info != null) InfoBadge(open = infoOpen, label = "توضیح $title") { infoOpen = !infoOpen }
        }
        Text(
            if (latinValue) PersianFormat.latinPhrase(value) else PersianFormat.mixed(value),
            color = valueTone, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(Raised).border(1.dp, LineSoft, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
        if (info != null && infoOpen) Text(
            PersianFormat.mixed(info),
            color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun MirrorConfirmation(
    task: MaintenanceTask,
    state: MaintenanceState?,
    probing: Boolean,
    failed: Boolean,
    status: String?,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val blocker = state?.let { task.blocker(it) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(1.dp, LivingLine, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(taskIcon(task), null, tint = Accent, modifier = Modifier.size(24.dp))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    PersianFormat.mixed(
                        state?.let { task.actionLabel(it) } ?: task.label
                    ),
                    color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "هنوز هیچ تغییری انجام نشده است.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
        Text(
            PersianFormat.mixed(task.description),
            color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp
        )
        if (probing) Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                Modifier.size(17.dp), color = Accent, strokeWidth = 2.dp
            )
            Text(
                "در حال بررسی تازهٔ وضعیت سرور…",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.weight(1f)
            )
        } else if (failed || state == null) {
            UpdateNotice(
                "وضعیت تازه معلوم نیست",
                status ?: "برای تأیید، اول وضعیت سرور باید بررسی شود."
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    "بررسی دوباره", color = Accent, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            task.confirmationDetails(state)?.let { detail ->
                Text(
                    PersianFormat.mixed(detail),
                    color = Muted, fontSize = 12.sp, lineHeight = 19.sp
                )
            }
            if (blocker != null) UpdateNotice("الان قابل اجرا نیست", blocker)
        }
        UpdateNotice("خطر", task.risk)
        Text(
            PersianFormat.mixed(task.reversible),
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp
        )
        Button(
            onClick = onConfirm,
            enabled = state != null && blocker == null && !probing && !failed,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentButton, contentColor = AccentInk,
                disabledContainerColor = Raised, disabledContentColor = Faint
            )
        ) {
            Text(
                when {
                    probing -> "در حال بررسی وضعیت…"
                    task == MaintenanceTask.APT_MIRROR ->
                        "تأیید و تست سرعت میرورها"
                    task == MaintenanceTask.APT_MIRROR_RESTORE ->
                        "تأیید و برگشت به میرور قبلی"
                    state?.ayenehInstalled == true -> "تأیید و تست سرعت آینه"
                    else -> "تأیید و نصب آینه"
                },
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text("لغو", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Shared shell of the update and mirror operation-result cards
 * (page «آپدیت و آپگرید»): header with elapsed badge, radar,
 * task-specific summary, failure reason, retry and the folded raw
 * log. The two cards below only supply their titles, phase label,
 * summary block and log command label.
 */
@Composable
private fun OperationCardShell(
    task: MaintenanceTask,
    result: MaintenanceOperationResult?,
    running: Boolean,
    checking: Boolean,
    elapsed: Long,
    log: String,
    status: String?,
    failed: Boolean,
    startedAt: Long,
    onRetry: (() -> Unit)?,
    runningTitle: String,
    runningSubtitle: String?,
    doneSubtitle: String?,
    phaseLabel: String,
    logCommand: String?,
    summary: @Composable (MaintenanceOperationResult) -> Unit
) {
    var logExpanded by remember(task, startedAt) { mutableStateOf(false) }
    val unknown = result?.unknown == true
    val tone = when {
        unknown -> Warn
        failed || result?.succeeded == false -> Danger
        else -> Accent
    }
    val title = when {
        checking -> "در حال بررسی نتیجه"
        running -> runningTitle
        result != null -> MaintenanceFeedback.updateResultTitle(task, result, log)
        else -> task.label
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(
                1.dp,
                if (tone == Danger) DangerLine
                else if (tone == Warn) MrmAppColors.WarningLine
                else LivingLine,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (running || checking) CircularProgressIndicator(
                Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp
            ) else Icon(
                if (tone == Accent) Icons.Default.CheckCircle
                else Icons.Default.Warning,
                if (tone == Accent) null else "هشدار",
                tint = tone, modifier = Modifier.size(24.dp)
            )
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title, color = TextPrimary, fontSize = 15.sp,
                    lineHeight = 22.sp, fontWeight = FontWeight.SemiBold
                )
                val subtitle = when {
                    checking -> "نتیجه روی سرور بررسی می‌شود."
                    running -> runningSubtitle
                    else -> doneSubtitle
                }
                if (subtitle != null) Text(
                    subtitle, color = Muted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            PanelBadge(
                PersianFormat.mixed(
                    "${if (running || checking) "زمان سپری‌شده" else "مدت اجرا"}: " +
                        PersianFormat.digits(
                            MaintenanceFeedback.elapsedLabel(elapsed)
                        )
                ),
                Muted
            )
        }
        if (running || checking || log.isNotBlank()) {
            key(task, startedAt) {
                UpdateRadarCard(
                    radar = MaintenanceFeedback.radar(
                        task = task, log = log,
                        finished = !running && !checking && result != null,
                        failed = failed || result?.succeeded == false
                    ),
                    running = running || checking,
                    phaseLabel = phaseLabel,
                    elapsedLabel = MaintenanceFeedback.elapsedLabel(elapsed),
                    failed = failed || result?.succeeded == false
                )
            }
        }
        result?.let { done ->
            summary(done)
            done.exitCode?.let {
                Text(PersianFormat.exitCode(it), color = Danger, fontSize = 12.sp)
            }
        }
        if (failed && status != null) Text(
            PersianFormat.mixed("علت: $status"),
            color = if (unknown) Warn else Danger,
            fontSize = 12.sp, lineHeight = 17.sp
        )
        if (!running && !checking &&
            (failed || result?.succeeded == false) && onRetry != null
        ) {
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentButton, contentColor = AccentInk
                )
            ) {
                Text("تلاش دوباره", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (log.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("خروجی دستور", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = { logExpanded = !logExpanded },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        if (logExpanded) "جمع‌کردن" else "نمایش",
                        color = Muted, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        if (logExpanded) Icons.Default.ExpandLess
                        else Icons.Default.ExpandMore,
                        null, tint = Muted, modifier = Modifier.size(17.dp)
                    )
                }
            }
            if (logExpanded) {
                RawLogTerminal(
                    log = log,
                    command = logCommand,
                    running = running || checking
                )
            }
        }
    }
}

@Composable
private fun MirrorOperationCard(
    task: MaintenanceTask,
    result: MaintenanceOperationResult?,
    running: Boolean,
    checking: Boolean,
    elapsed: Long,
    log: String,
    status: String?,
    failed: Boolean,
    startedAt: Long,
    onRetry: (() -> Unit)? = null
) {
    OperationCardShell(
        task = task, result = result, running = running, checking = checking,
        elapsed = elapsed, log = log, status = status, failed = failed,
        startedAt = startedAt, onRetry = onRetry,
        runningTitle = when (task) {
            MaintenanceTask.APT_MIRROR -> "تست سرعت میرورها در حال انجام"
            MaintenanceTask.APT_MIRROR_RESTORE -> "برگشت میرور در حال انجام"
            else -> "آینه در حال انجام"
        },
        runningSubtitle = "اگر برگردی، کار روی سرور ادامه دارد؛ از داشبورد و همین صفحه قابل پیگیری است.",
        doneSubtitle = null,
        phaseLabel = if (checking) {
            "در حال بررسی وضعیت تازهٔ سرور"
        } else {
            MaintenanceFeedback.phase(task, log)
        },
        logCommand = when (task) {
            MaintenanceTask.APT_MIRROR -> "apt mirror speed test"
            MaintenanceTask.APT_MIRROR_RESTORE -> "apt mirror restore"
            else -> "ayeneh-cli run pypi/npm/gradle"
        },
        summary = {
            val summary = when {
                log.contains("mirror unchanged") ->
                    "میرور فعلی سریع‌ترین بود و هیچ فایلی عوض نشد."
                log.contains("mirror done") ->
                    "میرور تازه انتخاب شد، از منابع قبلی بکاپ هست و آپدیت فهرست با میرور تازه موفق بود."
                log.contains("mirror restored") ->
                    "منابع apt از بکاپ قبلی برگشتند و آپدیت فهرست موفق بود."
                log.contains("mirror rollback done") ->
                    "تغییر جواب نداد و منابع قبلی خودکار برگشتند."
                log.contains("benchmark complete") ->
                    "هر سه رجیستری PyPI و npm و Gradle تست شدند؛ رتبهٔ میرورها در خروجی دستور است."
                else -> null
            }
            summary?.let {
                Text(
                    PersianFormat.mixed(it), color = Muted,
                    fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    )
}


@Composable
private fun UpdateOverviewCard(
    overview: UpdateOverview,
    operationTask: MaintenanceTask? = null,
    operationRunning: Boolean = false,
    operationSucceeded: Boolean? = null,
    onViewOperation: () -> Unit = {}
) {
    val installable = overview.installable
    val overviewState = when (overview.kind) {
        UpdateOverviewKind.CHECKING -> Triple(
            "در حال بررسی وضعیت…",
            overview.count?.let { "آخرین شمار: ${PersianFormat.digits(it)} آپدیت" }
                ?: "فهرست و وضعیت نصب بسته‌ها از سرور گرفته می‌شود.",
            Muted
        )
        UpdateOverviewKind.FAILED -> Triple(
            "بررسی انجام نشد", "وضعیت تازهٔ بسته‌ها معلوم نیست؛ دوباره بررسی کن.", Danger
        )
        UpdateOverviewKind.UNKNOWN -> Triple(
            "وضعیت هنوز بررسی نشده", "برای دیدن تعداد و وضعیت بسته‌ها، «آپدیت» را بزن.", Muted
        )
        UpdateOverviewKind.STALE -> Triple(
            "آخرین وضعیت ذخیره‌شده",
            overview.count?.let {
                if (it == 0) "در آخرین بررسی آپدیتی نبود؛ وضعیت تازه قطعی نیست."
                else "${PersianFormat.digits(it)} آپدیت در آخرین بررسی؛ قطعی نیست."
            } ?: "وضعیت تازهٔ بسته‌ها معلوم نیست.",
            if (overview.count == 0) Muted else Warn
        )
        UpdateOverviewKind.UP_TO_DATE -> Triple(
            "سرور به‌روز است", "کاری لازم نیست.", Accent
        )
        UpdateOverviewKind.AVAILABLE -> when {
            installable == 0 && (overview.deferred ?: 0) > 0 -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                "فعلاً هیچ‌کدام با آپگرید معمولی نصب نمی‌شود.", Warn
            )
            installable == 0 -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                "هیچ بسته‌ای الان قابل نصب نیست؛ دلیلش مشخص نشد.", Warn
            )
            installable != null && installable < (overview.count ?: 0) -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                if (overview.deferred != null) "${PersianFormat.digits(installable)} بسته آماده است · ${PersianFormat.digits((overview.count ?: 0) - installable)} فعلاً نگه داشته شده"
                else "${PersianFormat.digits(installable)} بسته آماده است؛ وضعیت بقیه مشخص نشد.", Warn
            )
            else -> Triple(
                "${PersianFormat.digits(overview.count ?: 0)} بسته هنوز نصب نشده‌اند",
                if (installable != null) "${PersianFormat.digits(installable)} بسته آماده است" else "وضعیت نصب هر بسته هنوز مشخص نشد.", Warn
            )
        }
    }
    // 1.4.45: a running/finished operation is part of this card,
    // not floating text above it, so it can never contradict the
    // package status underneath (the screenshot defect).
    val operationLabel = when (operationTask) {
        MaintenanceTask.PACKAGE_REFRESH -> "آپدیت فهرست بسته‌ها"
        MaintenanceTask.UPDATE -> "آپگرید بسته‌ها"
        MaintenanceTask.UPDATE_AND_UPGRADE -> "آپدیت و آپگرید با هم"
        MaintenanceTask.FULL_UPGRADE -> "آپگرید کامل سرور"
        MaintenanceTask.APT_MIRROR -> "تعویض میرور apt"
        MaintenanceTask.APT_MIRROR_RESTORE -> "برگشت به میرور قبلی"
        MaintenanceTask.AYENEH -> "آینه"
        else -> operationTask?.label
    }
    val (title, detail, color) = if (operationTask == null || operationLabel == null) {
        overviewState
    } else when {
        operationRunning -> Triple(
            "در حال انجام: $operationLabel",
            when (operationTask) {
                MaintenanceTask.PACKAGE_REFRESH ->
                    "مرحلهٔ ۱ از ۱ — فقط فهرست تازه گرفته می‌شود"
                MaintenanceTask.UPDATE ->
                    "نسخه‌های تازهٔ بسته‌های آماده نصب می‌شود"
                MaintenanceTask.UPDATE_AND_UPGRADE ->
                    "اول فهرست تازه، بعد نصب نسخه‌های آماده"
                MaintenanceTask.FULL_UPGRADE ->
                    "نسخه‌های تازه و وابستگی‌های تازه نصب می‌شود"
                MaintenanceTask.APT_MIRROR ->
                    "تست سرعت و انتخاب سریع‌ترین میرور apt"
                MaintenanceTask.APT_MIRROR_RESTORE ->
                    "منابع apt از بکاپ قبلی برمی‌گردند"
                MaintenanceTask.AYENEH ->
                    "تست سرعت میرورهای ابزارهای توسعه"
                else -> "روند زنده و لاگ عملیات در دسترس است"
            },
            Accent
        )
        operationSucceeded == true -> Triple(
            "تمام شد: $operationLabel", overviewState.second, Accent
        )
        operationSucceeded == false -> Triple(
            "ناموفق: $operationLabel",
            "برای دیدن دلیل و لاگ، نتیجه را باز کن.", Danger
        )
        else -> Triple(
            "نتیجه نامعلوم: $operationLabel",
            "برای دیدن روند و لاگ، نتیجه را باز کن.", Warn
        )
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(LivingRaised)
            .border(1.dp, LivingLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (operationTask == null &&
                overview.kind == UpdateOverviewKind.CHECKING
            ) {
                CircularProgressIndicator(
                    Modifier.size(19.dp), color = Accent, strokeWidth = 2.dp
                )
            } else {
                Icon(
                    when {
                        operationRunning -> Icons.Default.Schedule
                        operationTask != null && operationSucceeded == true ->
                            Icons.Default.CheckCircle
                        operationTask != null && operationSucceeded == false ->
                            Icons.Default.Warning
                        operationTask != null -> Icons.Default.Info
                        color == Accent -> Icons.Default.CheckCircle
                        overview.kind == UpdateOverviewKind.FAILED ->
                            Icons.Default.Warning
                        overview.kind == UpdateOverviewKind.UNKNOWN ->
                            Icons.Default.Info
                        else -> Icons.Default.SystemUpdate
                    },
                    null, tint = color, modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    PersianFormat.mixed(title), color = TextPrimary,
                    fontSize = 15.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    PersianFormat.mixed(detail),
                    color = if (color == Danger) Danger else Muted,
                    fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            val chipCount = if (operationTask == null) overview.count else null
            if (chipCount != null && chipCount > 0) {
                Box(
                    Modifier.clip(RoundedCornerShape(99.dp)).background(Warn)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        PersianFormat.digits(chipCount),
                        color = MrmAppColors.WarningInk, fontSize = 12.sp,
                        lineHeight = 16.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (operationRunning) UpdateRunningBar()
        if (!operationRunning &&
            overview.kind != UpdateOverviewKind.UP_TO_DATE
        ) {
            UpdateMetrics(overview)
            if (overview.rebootRequired == false) Text(
                "ری‌استارت لازم نیست", color = Muted, fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        val checkedLabel = PersianFormat.checkedAtEpoch(overview.checkedAt)
        if (checkedLabel != null || operationTask != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (checkedLabel != null) {
                    Text(
                        checkedLabel, color = Muted, fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (operationTask != null) {
                    TextButton(
                        onClick = onViewOperation,
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            if (operationRunning) "دیدن روند" else "دیدن نتیجه",
                            color = Accent, fontSize = 13.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/** Indeterminate running bar: no invented percentage. */
@Composable
private fun UpdateRunningBar() {
    // Phase D (motion): the sweeping segment is decorative; with reduced motion
    // it sits still in the middle instead of looping forever.
    val slide = if (mrmMotionEnabled()) {
        val transition = rememberInfiniteTransition(label = "updateRunning")
        transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(1_100, easing = LinearEasing), RepeatMode.Restart
            ),
            label = "updateRunningSlide"
        ).value
    } else {
        0.5f
    }
    Box(
        Modifier.fillMaxWidth().height(6.dp)
            .clip(RoundedCornerShape(99.dp)).background(Raised)
    ) {
        Box(
            Modifier.fillMaxWidth(0.35f).fillMaxHeight()
                .align(
                    androidx.compose.ui.BiasAlignment(
                        horizontalBias = 1f - 2f * slide, verticalBias = 0f
                    )
                )
                .clip(RoundedCornerShape(99.dp)).background(Accent)
        )
    }
}

@Composable
private fun UpdateMetrics(overview: UpdateOverview) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UpdateMetric("قابل نصب", overview.installable?.let { PersianFormat.isolate(PersianFormat.digits(it)) } ?: "—")
        UpdateMetric("امنیتی", overview.security?.let { PersianFormat.isolate(PersianFormat.digits(it)) } ?: "—")
        UpdateMetric("حجم دانلود", overview.downloadBytes?.let { PersianFormat.bytes(it) } ?: "—")
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.UpdateMetric(label: String, value: String) {
    Column(
        Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            value, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UpdateActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    primary: Boolean = false,
    tertiary: Boolean = false,
    warning: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    // Dashboard language (1.4.36): compact 48dp row, 13sp Medium
    // title, 12sp subtitle; the primary action is soft orange
    // (container + border + icon), never a full bright block.
    val foreground = when {
        !enabled -> Faint
        warning -> Warn
        else -> TextPrimary
    }
    val iconTint = when {
        !enabled -> Faint
        primary -> Accent
        warning -> Warn
        else -> Accent.copy(alpha = 0.82f)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MrmShapes.Card)
            .then(
                when {
                    primary && enabled -> Modifier.background(AccentSoft)
                        .border(1.dp, Accent, MrmShapes.Card)
                    else -> Modifier.background(Raised)
                        .border(1.dp, LineSoft, MrmShapes.Card)
                }
            )
            .clickable(enabled = enabled, onClickLabel = title, role = Role.Button) { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                PersianFormat.mixed(title), color = foreground, fontSize = 13.sp,
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium
            )
            Text(
                PersianFormat.mixed(subtitle),
                color = if (enabled) Muted else Faint,
                fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        Icon(Icons.Default.ChevronLeft, null, tint = Muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun UpdateNotice(title: String, detail: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MrmAppColors.WarningContainer)
            .border(1.dp, MrmAppColors.WarningLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Warning, "هشدار", tint = Warn,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                PersianFormat.mixed(title), color = Warn, fontSize = 13.sp,
                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold
            )
            Text(
                PersianFormat.mixed(detail), color = MrmAppColors.WarningText,
                fontSize = 12.sp, lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun UpdateUnavailableCard(
    title: String, detail: String, tone: Color, onBack: () -> Unit, onRefresh: (() -> Unit)? = null
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(1.dp, LivingLine, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (tone == Accent) Icons.Default.CheckCircle else Icons.Default.Info,
                null, tint = tone, modifier = Modifier.size(24.dp))
            Text(
                title, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(PersianFormat.mixed(detail), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        if (onRefresh != null) Button(
            onClick = onRefresh, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentButton, contentColor = AccentInk)
        ) {
            Text("آپدیت", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        } else OutlinedButton(
            onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(
                "برگشت به فهرست دکمه‌ها", color = TextPrimary, fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun UpdateConfirmation(
    task: MaintenanceTask,
    state: MaintenanceState?,
    probing: Boolean,
    failed: Boolean,
    status: String?,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onRefresh: (() -> Unit)?
) {
    val blocker = state?.let { task.blocker(it) }
    val hint = task.updateHint(state)
    if (!probing && !failed && hint != UpdateTaskHint.NONE) {
        when (hint) {
            UpdateTaskHint.NO_PACKAGES -> UpdateUnavailableCard(
                "بسته‌ای برای آپگرید نیست",
                "فهرست فعلی خالی است. برای بررسی نسخه‌های تازه، «آپدیت» را بزن؛ چیزی نصب نمی‌شود.",
                Accent, onCancel, onRefresh
            )
            UpdateTaskHint.DEFERRED_ONLY -> UpdateUnavailableCard(
                "بسته‌ای برای آپگرید معمولی آماده نیست",
                blocker ?: "بسته‌های باقی‌مانده فعلاً با آپگرید معمولی نصب نمی‌شوند.",
                Warn, onCancel
            )
            UpdateTaskHint.FULL_NOT_NEEDED -> UpdateUnavailableCard(
                "آپگرید کامل لازم نیست",
                "بسته‌ای که به وابستگی تازه نیاز داشته باشد پیدا نشد. این گزینه فقط برای همان حالت است.",
                Muted, onCancel
            )
            UpdateTaskHint.FULL_PHASED -> UpdateUnavailableCard(
                "بسته‌های مرحله‌ای فعلاً نصب نمی‌شوند",
                blocker ?: "آپگرید کامل هم مرحله‌بندی اوبونتو را دور نمی‌زند؛ باید منتظر نوبت سرور بمانی.",
                Warn, onCancel
            )
            UpdateTaskHint.NONE -> Unit
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LivingRaised)
            .border(1.dp, MrmAppColors.WarningLine, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, "هشدار",
                tint = Warn, modifier = Modifier.size(24.dp))
            Text("قبل از شروع بدان",
                color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        Text(
            when (task) {
                MaintenanceTask.UPDATE_AND_UPGRADE -> "اول آپدیت: فهرست بسته‌ها تازه می‌شود و چیزی نصب نمی‌شود. بعد آپگرید: نسخه‌های تازهٔ بسته‌های آماده نصب می‌شوند."
                MaintenanceTask.FULL_UPGRADE -> "فرقش با آپگرید معمولی: آپگرید معمولی فقط نسخهٔ تازهٔ بسته‌های آماده را نصب می‌کند؛ آپگرید کامل بسته‌های نگه‌داشته‌شده را هم با نصب وابستگی‌های تازه جلو می‌برد. اگر حذف بسته‌ای لازم باشد، از اپ اجرا نمی‌شود."
                else -> "این آپگرید است، نه آپدیت؛ آپگرید معمولی: نسخه‌های تازهٔ بسته‌های آماده نصب می‌شوند، فهرست مخزن تازه نمی‌شود و وابستگی تازه‌ای نصب نمی‌شود؛ آن کار آپگرید کامل است."
            }, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp
        )
        if (!probing && !failed) state?.let {
            UpdateMetrics(UpdateOverview.from(it, null, probing, failed, false))
            if (it.rebootRequired == true) UpdateNotice("ری‌استارت لازم است", "برای فعال شدن بعضی آپدیت‌ها، سرور باید ری‌استارت شود.")
            else if (it.rebootRequired == false) Text(
                "ری‌استارت لازم نیست", color = Muted, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (task == MaintenanceTask.FULL_UPGRADE) task.confirmationDetails(it)?.let { detail ->
                Text(PersianFormat.mixed(detail), color = Warn, fontSize = 12.sp, lineHeight = 19.sp)
            }
        }
        if (probing) Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(Modifier.size(17.dp), color = Accent, strokeWidth = 2.dp)
            Text("در حال بررسی تازهٔ وضعیت سرور؛ نتیجه مشخص می‌کند آیا آپگرید لازم است.",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.weight(1f))
        } else if (failed || state == null) {
            UpdateNotice("وضعیت تازه معلوم نیست", status ?: "برای تأیید، اول وضعیت سرور باید بررسی شود.")
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    "بررسی دوباره", color = Accent, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (!probing && !failed && blocker != null) UpdateNotice("الان قابل اجرا نیست", blocker)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Warning, null, tint = Warn, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("خطر و برگشت", color = Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(task.risk, color = TextPrimary, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Text(task.reversible, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Button(
            onClick = onConfirm, enabled = state != null && blocker == null && !probing && !failed,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (task == MaintenanceTask.FULL_UPGRADE) Warn else AccentButton,
                contentColor = AccentInk, disabledContainerColor = Raised, disabledContentColor = Faint)
        ) {
            Text(
                when {
                    probing -> "در حال بررسی وضعیت…"
                    task == MaintenanceTask.FULL_UPGRADE -> "تأیید و شروع آپگرید کامل"
                    else -> "تأیید و شروع آپگرید"
                },
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("لغو", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun UpdateOperationCard(
    task: MaintenanceTask,
    result: MaintenanceOperationResult?,
    running: Boolean,
    checking: Boolean,
    elapsed: Long,
    log: String,
    status: String?,
    failed: Boolean,
    startedAt: Long,
    onRetry: (() -> Unit)? = null
) {
    val phase = when {
        checking -> "در حال بررسی وضعیت تازهٔ بسته‌ها"
        running && log.isBlank() && status?.contains("قبل از شروع") == true ->
            "در حال گرفتن وضعیت تازهٔ قبل از شروع"
        else -> MaintenanceFeedback.phase(task, log).let {
            if (it.startsWith("خطا در گرفتن بسته‌ها:")) {
                "برخی مخازن پاسخ ندادند؛ جزئیات در لاگ است."
            } else {
                it
            }
        }
    }
    OperationCardShell(
        task = task, result = result, running = running, checking = checking,
        elapsed = elapsed, log = log, status = status, failed = failed,
        startedAt = startedAt, onRetry = onRetry,
        runningTitle = if (task == MaintenanceTask.PACKAGE_REFRESH) {
            "آپدیت در حال انجام"
        } else {
            "آپگرید در حال انجام"
        },
        runningSubtitle = "اگر برگردی، کار روی سرور ادامه دارد؛ از داشبورد و همین صفحه قابل پیگیری است.",
        doneSubtitle = if (task == MaintenanceTask.PACKAGE_REFRESH &&
            result?.succeeded == true
        ) {
            "فقط اطلاعات مخازن تازه شد؛ هیچ بسته‌ای نصب یا آپگرید نشد."
        } else {
            null
        },
        phaseLabel = phase,
        logCommand = when (task) {
            MaintenanceTask.PACKAGE_REFRESH -> "apt update"
            MaintenanceTask.UPDATE -> "apt upgrade"
            MaintenanceTask.UPDATE_AND_UPGRADE -> "apt update && apt upgrade"
            MaintenanceTask.FULL_UPGRADE -> "apt full-upgrade"
            else -> null
        },
        summary = { done ->
            val resultTitle = MaintenanceFeedback.updateResultTitle(task, done, log)
            val after = done.afterUpdates
            if (after != null) {
                val before = done.beforeUpdates
                // آپدیت only refreshes the list: packages that remain
                // are not installed yet and need آپگرید — say exactly
                // that instead of the old wording, which read as if
                // the update had not worked.
                val summary = when {
                    task == MaintenanceTask.PACKAGE_REFRESH && after == 0 ->
                        "فهرست تازه است و بسته‌ای برای آپگرید نیست."
                    task == MaintenanceTask.PACKAGE_REFRESH && before != null && after > before ->
                        "${PersianFormat.digits(after - before)} آپدیت تازه پیدا شد؛ در مجموع " +
                            "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند. " +
                            "آپدیت فقط فهرست را تازه کرد؛ برای نصبشان «آپگرید» را بزن."
                    task == MaintenanceTask.PACKAGE_REFRESH ->
                        "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند؛ " +
                            "آپدیت فقط فهرست را تازه کرد و چیزی نصب نشد. " +
                            "برای نصبشان «آپگرید» را بزن."
                    after == 0 && resultTitle != "سرور به‌روز است" -> "فهرست آپدیت‌ها خالی است."
                    after == 0 -> null
                    before != null && before != after ->
                        "بسته‌های نصب‌نشده: قبل ${PersianFormat.digits(before)} ← بعد ${PersianFormat.digits(after)}"
                    else -> "${PersianFormat.digits(after)} بسته هنوز نصب نشده‌اند."
                }
                summary?.let {
                    Text(
                        PersianFormat.mixed(it), color = Muted,
                        fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
            } else if (done.succeeded) {
                UpdateNotice(
                    "بررسی نتیجه انجام نشد",
                    "عملیات روی سرور تمام شد، اما وضعیت تازهٔ بسته‌ها گرفته نشد."
                )
            }
            if (done.changedPackages.isNotEmpty()) Text(
                PersianFormat.mixed(
                    "از فهرست آپدیت خارج شدند: " + done.changedPackages.joinToString("، ")
                ),
                color = Accent, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (done.newlyPendingPackages.isNotEmpty()) Text(
                PersianFormat.mixed(
                    "تازه به فهرست آپدیت اضافه شدند: " + done.newlyPendingPackages.joinToString("، ")
                ),
                color = Warn, fontSize = 12.sp, lineHeight = 17.sp
            )
            if (done.remainingPhasedPackages.isNotEmpty()) UpdateNotice(
                "بسته‌های مرحله‌ای هنوز مانده‌اند",
                "هنوز مرحله‌ای مانده‌اند و اوبونتو فعلاً نصبشان نمی‌کند: " +
                    done.remainingPhasedPackages.joinToString("، ") +
                    ". تکرار آپدیت یا آپگرید زودترشان نمی‌کند."
            )
            if (done.remainingKeptBackPackages.isNotEmpty()) UpdateNotice(
                "بسته‌های نگه‌داشته‌شده هنوز مانده‌اند",
                "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند: " +
                    done.remainingKeptBackPackages.joinToString("، ") +
                    ". آپگرید معمولی نصبشان نمی‌کند؛ گزینهٔ آپگرید کامل جدا بررسی می‌شود."
            )
        }
    )
}


/** The existing section controls, rendered inside the same sheet as maintenance. */
@Composable
private fun ServerToolSection(
    sheet: ToolSheet,
    server: ServerProfile,
    vault: CredentialVault,
    sharedUpdates: Int?,
    onUpdated: (ServerProfile) -> Unit,
    onBusyChange: (Boolean) -> Unit,
    onUpdatesChange: (Int, Long) -> Unit,
    onReportChange: (HealthReport?) -> Unit
) {
    when (sheet) {
        ToolSheet.SERVICES -> ServicesLogsSection(
            server, vault, autoLoad = true, onBusyChange = onBusyChange
        )
        ToolSheet.HEALTH -> HealthSection(
            server = server,
            vault = vault,
            onUpdated = onUpdated,
            sharedUpdates = sharedUpdates,
            onBusyChange = onBusyChange,
            onUpdatesChange = onUpdatesChange,
            onReportChange = onReportChange
        )
        ToolSheet.BACKUP -> BackupSection(
            server, vault, autoLoad = true, onBusyChange = onBusyChange
        )
        else -> Unit
    }
}

/** One server-tool row: grouped inside one card, or standalone (More). */
@Composable
private fun ToolGroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    grouped: Boolean = false,
    statusColor: Color = Muted
) {
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (grouped) Modifier
                else Modifier.clip(AppCardShape).background(Surface)
                    .border(1.dp, LineSoft, AppCardShape)
            )
            .clickable(onClickLabel = title, role = Role.Button) { onClick() }
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!grouped) {
            Icon(icon, title, tint = Accent, modifier = Modifier.size(22.dp))
        }
        if (grouped) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    title, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    PersianFormat.mixed(subtitle), color = statusColor,
                    fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text("‹", color = Muted, fontSize = 16.sp)
        } else {
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = TextPrimary, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    PersianFormat.mixed(subtitle), color = Muted,
                    fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Thin separator between grouped tool rows. */
@Composable
private fun ToolDivider() {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .height(1.dp).background(LineSoft)
    )
}

/** «بیشتر» section: settings, advanced terminal and the server list. */
@Composable
private fun MoreScreen(
    onSettings: () -> Unit,
    onTerminal: () -> Unit,
    onServers: () -> Unit
) {
    MorePage(onServers = onServers, onTerminal = onTerminal, onSettings = onSettings)
}

@Composable
private fun ResourcesSummary(server: ServerProfile) {
    // Real measured snapshot only; unknown fields stay «بررسی نشده».
    DashboardResourcesCard(
        cpuPercent = server.cpuPercent,
        cpuDetail = listOfNotNull(
            server.cpuCores?.let { "${PersianFormat.digits(it)} هسته" },
            server.loadAverage?.let {
                "بار ۱ دقیقه‌ای ${PersianFormat.isolate(PersianFormat.digits(String.format(java.util.Locale.US, "%.2f", it)))}"
            }
        ).joinToString(" · ").ifBlank { "بررسی نشده" },
        ramPercent = server.ramPercent,
        ramDetail = PersianFormat.usedOfTotal(server.ramUsedKb, server.ramTotalKb),
        diskPercent = server.diskPercent,
        diskDetail = PersianFormat.usedOfTotal(server.diskUsedKb, server.diskTotalKb)
    )
}

/**
 * Update / optimize stage: read-only precheck first, then per-task
 * confirmation naming the risk, detached background run with live log,
 * and a fresh precheck when it finishes. Nothing runs without the
 * explicit «انجام بده» tap.
 */
@Composable
private fun MaintenanceSection(
    server: ServerProfile,
    vault: CredentialVault,
    initialState: MaintenanceState? = null,
    autoLoad: Boolean = false,
    sharedUpdates: Int? = null,
    focusTask: MaintenanceTask? = null,
    focusRequest: Int = 0,
    focusStartPending: Boolean = false,
    focusVisible: Boolean = true,
    onFocusConsumed: (Int) -> Unit = {},
    onCancelFocus: () -> Unit = {},
    onRefreshTask: (() -> Unit)? = null,
    allowBackWhileBusy: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {},
    onOperationChange: (MaintenanceTask?, Boolean, Boolean?) -> Unit = { _, _, _ -> },
    onUpdatesChange: (Int, Long) -> Unit = { _, _ -> },
    onStateChange: (MaintenanceState?) -> Unit = {}
) {
    // Phase 2 (CR-01): every piece of operation state below is owned by the
    // process, not by this composition. A rotation, a window resize or a
    // split-screen rebuild therefore re-reads the live operation instead of
    // losing its progress, log and result while the server keeps working.
    val maintKey = "maint:" + server.id
    var state by rememberProcessState<MaintenanceState?>("$maintKey:state") { initialState }
    LaunchedEffect(initialState) {
        if (initialState != null && state == null) state = initialState
    }
    var probing by rememberProcessState("$maintKey:probing") {
        autoLoad && (focusTask?.needsUpdateConfirmation == true || focusTask?.needsOptimizeConfirmation == true || focusTask?.needsFirewallConfirmation == true || focusTask?.needsMirrorConfirmation == true)
    }
    var confirm by rememberProcessState<MaintenanceTask?>("$maintKey:confirm") { null }
    var running by rememberProcessState<MaintenanceTask?>("$maintKey:running") { null }
    var status by rememberProcessState<String?>("$maintKey:status") { null }
    var log by rememberProcessState("$maintKey:log") { "" }
    var failed by rememberProcessState("$maintKey:failed") { false }
    var operationTask by rememberProcessState<MaintenanceTask?>("$maintKey:operationTask") { null }
    var operationBefore by rememberProcessState<MaintenanceState?>("$maintKey:operationBefore") { null }
    var operationResult by rememberProcessState<MaintenanceOperationResult?>("$maintKey:operationResult") { null }
    var operationStartedAt by rememberProcessState("$maintKey:operationStartedAt") { 0L }
    var operationElapsed by rememberProcessState("$maintKey:operationElapsed") { 0L }
    var checkingResult by rememberProcessState("$maintKey:checkingResult") { false }
    // Two families on purpose: a read-only probe must never block a real
    // operation, and a second run must never start while one is in flight.
    val ops = rememberOperationHost("maint-run", server.id, OperationImpact.IRREVERSIBLE)
    val probes = rememberOperationHost("maint-probe", server.id, OperationImpact.READ_ONLY)
    LaunchedEffect(running, checkingResult, operationStartedAt) {
        while ((running != null || checkingResult) && operationStartedAt > 0L) {
            operationElapsed =
                ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
            delay(1_000)
        }
    }
    BackHandler(enabled = !allowBackWhileBusy && (running != null || probing) && confirm == null && operationTask == null) { /* consume while busy at the list */ }
    // System back inside the focused task page steps back without
    // ever finishing the activity: confirm -> operation view ->
    // host list. Enabled for the whole task page (the sheet host
    // sets focusTask; the other host enables it only while a
    // confirm/operation is showing), in every phase — probing,
    // confirming, running, finished — so no press can fall
    // through to the default finish. Guarded by focusVisible so
    // the keep-composed-hidden instance never swallows list-level
    // back. While running, backing out keeps the operation going
    // on the server; its card returns here when the result lands.
    BackHandler(enabled = focusVisible && (focusTask != null || confirm != null || operationTask != null)) {
        when {
            confirm != null -> {
                confirm = null
                onCancelFocus()
            }
            operationTask != null -> {
                if (!allowBackWhileBusy) {
                    operationTask = null
                    operationResult = null
                }
                onCancelFocus()
            }
            else -> onCancelFocus()
        }
    }
    LaunchedEffect(probing, running) { onBusyChange(probing || running != null) }
    LaunchedEffect(operationTask, running, checkingResult, operationResult) {
        onOperationChange(
            operationTask,
            running != null || checkingResult,
            when {
                operationResult?.unknown == true -> null
                operationTask?.isOptimizeTask == true || operationTask?.isFirewallTask == true -> when (operationResult?.optimizationOutcome) {
                    OptimizationOutcome.VERIFIED -> true
                    OptimizationOutcome.FAILED, OptimizationOutcome.UNCHANGED -> false
                    OptimizationOutcome.PENDING, OptimizationOutcome.UNVERIFIED -> null
                    null -> null
                }
                else -> operationResult?.succeeded
            }
        )
    }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    suspend fun probeNow(
        password: String,
        afterTask: Boolean = false
    ): MaintenanceState? {
        probing = true
        if (!afterTask) {
            failed = false
            status = PersianFormat.loading("در حال بررسی تازهٔ وضعیت سیستم…")
        }
        val probeStartedAt = System.currentTimeMillis() / 1000
        val result = JschSshClient().exec(server, password, MaintenanceProbe.command)
        probing = false
        return result.fold(
            { r ->
                val parsed = MaintenanceProbe.parse(r.stdout)
                state = parsed
                onStateChange(parsed)
                parsed.updatesAvailable?.let { onUpdatesChange(it, probeStartedAt) }
                if (!afterTask) status = null
                parsed
            },
            { e ->
                failed = true
                // Never keep presenting a cached count as current
                // after a failed fresh check.
                state = null
                onStateChange(null)
                status = if (focusTask?.isOptimizeTask == true || focusTask?.isFirewallTask == true) {
                    "بررسی تازهٔ وضعیت انجام نشد؛ نتیجه قطعی نیست: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                } else {
                    "بررسی تازه انجام نشد؛ شمار قبلی قطعی نیست: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                }
                null
            }
        )
    }

    fun probe(afterTask: Boolean = false) {
        val password = sshPassword()
        if (password == null) {
            probing = false
            return
        }
        if (!afterTask) {
            probing = true
            failed = false
            operationTask = null
            operationResult = null
            operationBefore = null
        }
        probes.launch("probe", "بررسی وضعیت سرور", foreground = false) {
            val fresh = probeNow(password, afterTask)
            // D3: a probe that returned a parsed state really succeeded.
            if (fresh != null) succeed() else fail("وضعیت سرور خوانده نشد")
            // R9 (2.2): a trustworthy fresh state releases the UNKNOWN lock of
            // the whole server, not just this family.
            if (fresh != null) ops.clearUnknownForServer()
        }
    }

    // Entry refreshes cached evidence. An explicit package-list refresh
    // already performs a fresh precheck in run(), so do not probe twice.
    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): after a rebuild the operation is still owned by the
        // process, so an automatic probe must not wipe its card or its status.
        if (autoLoad && running == null &&
            !(focusTask == MaintenanceTask.PACKAGE_REFRESH && focusStartPending)
        ) probe()
    }

    fun run(task: MaintenanceTask) {
        val current = state ?: if (task == MaintenanceTask.PACKAGE_REFRESH) MaintenanceState() else return
        val password = sshPassword() ?: return
        // A second tap (or a tap that races the Activity rebuild) must never
        // re-run an irreversible task.
        if (running != null) return
        running = task
        operationTask = task
        operationBefore = current
        operationResult = null
        operationStartedAt = System.currentTimeMillis()
        operationElapsed = 0
        failed = false
        log = ""
        status = PersianFormat.loading("در حال گرفتن وضعیت تازهٔ قبل از شروع…")
        // The task is detached with nohup on the server, so it cannot be
        // cancelled from here: offering a cancel button would only abandon
        // the poller and lie about the state. The user gets an honest
        // "unknown + recheck" instead, and the notification says so.
        val started = ops.launch("run:" + task.name, "اجرای ${task.label}", cancellable = false) {
            val freshBefore = probeNow(password, afterTask = true)
            if (freshBefore == null) {
                running = null
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, current, null, operationElapsed
                )
                status = "عملیات شروع نشد، چون وضعیت تازهٔ سرور گرفته نشد."
                fail("وضعیت تازهٔ سرور گرفته نشد")
                return@launch
            }
            operationBefore = freshBefore
            val freshBlocker = task.blocker(freshBefore)
            if (freshBlocker != null) {
                running = null
                if (task.optimizationHint(freshBefore) != OptimizationHint.NONE) {
                    operationTask = null
                    operationBefore = null
                    operationResult = null
                    failed = false
                    status = null
                    confirm = task
                    return@launch
                }
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, freshBefore, freshBefore, operationElapsed
                )
                status = "عملیات شروع نشد: $freshBlocker"
                fail("پیش‌نیاز عملیات برقرار نبود")
                return@launch
            }
            status = PersianFormat.loading("${task.actionLabel(freshBefore)} شروع شد؛ روی سرور در حال انجام است…")
            val launched = launchDetached(
                server, password, MaintenanceRun.launchSpec(task, freshBefore, server.port)
            )
            if (!launchConfirmed(launched)) {
                running = null
                failed = true
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                operationResult = MaintenanceFeedback.result(
                    task, false, freshBefore, null, operationElapsed
                )
                status = "شروع نشد: ${PersianFormat.isolate(launchFailureDetail(launched))}"
                fail("اجرای detached روی سرور تأیید نشد")
                return@launch
            }
            var polls = 0
            var pollFailures = 0
            var linkLost = false
            while (polls < 300) {
                delay(2_000)
                polls++
                val poll = JschSshClient().exec(server, password, MaintenanceRun.pollCommand(task))
                val progress = poll.getOrNull()
                    ?.let { MaintenanceRun.parseProgress(it.stdout) }
                if (progress == null) {
                    // Phase 2: a dropped SSH link is reported as such instead
                    // of being retried silently for ten minutes. After five
                    // consecutive failures the real state is unknown, and the
                    // user is told exactly that.
                    pollFailures++
                    if (pollFailures >= 5) {
                        linkLost = true
                        break
                    }
                    status = PersianFormat.loading(
                        "ارتباط با سرور قطع شد؛ تلاش دوباره (" +
                            PersianFormat.digits(pollFailures) + "/۵)…"
                    )
                    continue
                }
                pollFailures = 0
                log = progress.logTail.takeLast(16_000)
                operationElapsed =
                    ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        running = null
                        checkingResult = true
                        failed = false
                        status = if (task == MaintenanceTask.REBOOT) {
                            "سرور در حال ری‌استارت است؛ چند دقیقه صبر کن و بعد آمار را تازه کن."
                        } else {
                            "${task.actionLabel(current)} انجام شد؛ در حال بررسی نتیجه روی سرور…"
                        }
                        val after = if (task == MaintenanceTask.REBOOT) null
                            else probeNow(password, afterTask = true)
                        checkingResult = false
                        operationElapsed =
                            ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                        operationResult = MaintenanceFeedback.result(
                            task, true, freshBefore, after, operationElapsed
                        )
                        if (task != MaintenanceTask.REBOOT && after != null && !task.isOptimizeTask && !task.isFirewallTask) {
                            status = "${task.actionLabel(current)} با موفقیت انجام شد."
                        }
                        // D3: the detached script reported DONE (exit 0), so the
                        // operation itself succeeded even when the following
                        // verification could not re-read the server.
                        succeed()
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        running = null
                        checkingResult = true
                        failed = true
                        status = "${task.actionLabel(current)} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ در حال بررسی وضعیت تازه…"
                        val after = probeNow(password, afterTask = true)
                        checkingResult = false
                        operationElapsed =
                            ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
                        operationResult = MaintenanceFeedback.result(
                            task, false, freshBefore, after, operationElapsed,
                            progress.exitCode
                        )
                        failed = true
                        status = "${task.actionLabel(freshBefore)} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ لاگ را ببین."
                        fail(error = "کد خروج ${progress.exitCode ?: -1}")
                        return@launch
                    }
                    else -> status = PersianFormat.loading(
                        MaintenanceFeedback.phase(task, log)
                    )
                }
            }
            running = null
            failed = true
            operationElapsed =
                ((System.currentTimeMillis() - operationStartedAt) / 1000).coerceAtLeast(0)
            operationResult = MaintenanceFeedback.result(
                task, false, freshBefore, null, operationElapsed, unknown = true
            )
            status = if (linkLost) {
                "ارتباط با سرور قطع شد و وضعیت واقعی عملیات نامعلوم است؛ کار ممکن است روی سرور ادامه داشته باشد. با «بررسی دوباره» نتیجه را بگیر. لاگ: " +
                    PersianFormat.isolate(MaintenanceRun.logPath(task))
            } else {
                "نتیجه هنوز معلوم نیست؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(MaintenanceRun.logPath(task))} است."
            }
            // D3 + R9: the remote task may still be running; record UNKNOWN so
            // the family stays locked until a fresh check resolves it.
            markUnknown(status)
        }
        if (started is OperationStart.FamilyBusy) {
            running = null
            failed = true
            // R9: distinguish "another operation is running" from "the previous
            // one is unresolved" so the user gets the recovery instruction.
            status = if (started.snapshot.phase == OperationPhase.UNKNOWN) {
                "وضعیت عملیات قبلی روی این سرور نامعلوم است؛ اول «بررسی دوباره» را بزن تا وضعیت تعیین تکلیف شود."
            } else {
                "یک عملیات دیگر روی این سرور در حال اجراست؛ تا پایان آن صبر کن."
            }
        }
    }

    fun recheckOptimization(task: MaintenanceTask) {
        val previous = operationResult ?: return
        val password = sshPassword() ?: return
        checkingResult = true
        probes.launch("recheck", "بررسی دوبارهٔ نتیجه", foreground = false) {
            val after = probeNow(password, afterTask = true)
            checkingResult = false
            if (after != null) {
                // D3: a re-check that read the server is a successful operation,
                // and R9: it resolves the UNKNOWN lock of the server.
                succeed()
                ops.clearUnknownForServer()
            } else {
                fail("وضعیت تازه خوانده نشد")
            }
            if (after != null) {
                val evidence = MaintenanceFeedback.optimizationOutcome(task, true, operationBefore, after)
                val observed = evidence == OptimizationOutcome.VERIFIED || evidence == OptimizationOutcome.PENDING
                val succeeded = previous.succeeded || (previous.unknown && observed)
                operationResult = MaintenanceFeedback.result(
                    task, succeeded, operationBefore, after, operationElapsed, previous.exitCode,
                    unknown = previous.unknown && !observed
                )
                failed = !succeeded && !previous.unknown
            }
        }
    }

    // Navigation and execution are separate. Only an explicit pending
    // action starts work; viewing a running/finished result is read-only.
    var focusStarted by remember(server.id, focusTask, focusRequest) {
        mutableStateOf(false)
    }
    LaunchedEffect(focusTask, focusRequest, focusStartPending, focusVisible, state, probing, running) {
        val task = focusTask ?: return@LaunchedEffect
        if (!focusVisible) {
            if (confirm?.isUpdateTask == true || confirm?.isOptimizeTask == true || confirm?.isFirewallTask == true || confirm?.isMirrorTask == true) confirm = null
            return@LaunchedEffect
        }
        if (confirm != null && confirm != task) confirm = null
        if (!focusStartPending || focusStarted || running != null) return@LaunchedEffect
        if (task.needsUpdateConfirmation || task.needsOptimizeConfirmation || task.needsFirewallConfirmation || task.needsMirrorConfirmation) {
            if (operationResult != null) {
                operationTask = null
                operationResult = null
                operationBefore = null
                log = ""
                status = null
                failed = false
            }
            focusStarted = true
            onFocusConsumed(focusRequest)
            confirm = task
            if (!probing) probe()
        } else if (!probing && (state != null || task == MaintenanceTask.PACKAGE_REFRESH)) {
            if (operationResult != null) {
                operationTask = null
                operationResult = null
                operationBefore = null
                log = ""
                status = null
                failed = false
            }
            focusStarted = true
            onFocusConsumed(focusRequest)
            run(task)
        }
    }

    SurfaceCard(
        Modifier.fillMaxWidth(),
        contentPadding = if (focusTask == null || focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask) 0 else 10,
        plain = focusTask == null || focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(
                if (focusTask == null) 16.dp else if (focusTask.isUpdateTask || focusTask.isOptimizeTask || focusTask.isFirewallTask || focusTask.isMirrorTask) 12.dp else 6.dp
            )
        ) {
            if (focusTask?.isUpdateTask == true) {
                val confirmation = confirm
                if (confirmation != null && confirmation.isUpdateTask && operationTask == null) {
                    UpdateConfirmation(
                        task = confirmation,
                        state = state, probing = probing, failed = failed, status = status,
                        onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null && confirmation.blocker(current) == null &&
                                confirmation.updateHint(current) == UpdateTaskHint.NONE && !probing && !failed && running == null) {
                                confirm = null
                                run(confirmation)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() },
                        onRefresh = onRefreshTask
                    )
                } else if (operationTask == null && (probing || failed)) {
                    UpdateOverviewCard(UpdateOverview.from(state, null, probing, failed, false))
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent)
                    }
                }
            } else if (focusTask != null && (focusTask.isOptimizeTask || focusTask.isFirewallTask)) {
                if (confirm == focusTask && operationTask == null) {
                    OptimizationConfirmation(
                        task = focusTask, state = state, probing = probing, failed = failed,
                        status = status, onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null && focusTask.blocker(current) == null &&
                                focusTask.optimizationHint(current) == OptimizationHint.NONE && !probing && !failed && running == null) {
                                confirm = null
                                run(focusTask)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() }
                    )
                } else if (operationTask == null && (probing || failed)) {
                    OptimizationStatusCard(focusTask, state, probing, failed)
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent)
                    }
                }
            } else if (focusTask != null && focusTask.isMirrorTask) {
                if (confirm == focusTask && operationTask == null) {
                    MirrorConfirmation(
                        task = focusTask, state = state, probing = probing,
                        failed = failed, status = status,
                        onRetry = { probe() },
                        onConfirm = {
                            val current = state
                            if (current != null &&
                                focusTask.blocker(current) == null &&
                                !probing && !failed && running == null
                            ) {
                                confirm = null
                                run(focusTask)
                            }
                        },
                        onCancel = { confirm = null; onCancelFocus() }
                    )
                } else if (operationTask == null && (probing || failed)) {
                    if (probing) Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            Modifier.size(17.dp), color = Accent, strokeWidth = 2.dp
                        )
                        Text(
                            "در حال بررسی تازهٔ وضعیت سرور…",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    if (failed && !probing) TextButton(onClick = { probe() }) {
                        Text("بررسی دوباره", color = Accent, fontSize = 12.sp)
                    }
                }
            } else if (focusTask != null) {
                TextButton(
                    onClick = { probe() },
                    enabled = !probing && running == null,
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (probing) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Muted, strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("بررسی دوباره", color = Muted, fontSize = 12.sp)
                }
            } else {
                // 1.4.50: recheck is the last flat row of the
                // maintenance categories below, same place as the
                // optimize page, not a lone button at the top.
            }
            operationTask?.let { task ->
                val result = operationResult
                val isRunning = running == task || checkingResult
                val cardFailed = result != null && !result.succeeded
                if (focusTask?.isUpdateTask == true) {
                    UpdateOperationCard(
                        task = task, result = result, running = running == task,
                        checking = checkingResult, elapsed = operationElapsed, log = log,
                        status = status, failed = failed, startedAt = operationStartedAt,
                        onRetry = {
                            if (task == MaintenanceTask.PACKAGE_REFRESH) {
                                operationTask = null; operationResult = null
                                failed = false; status = null
                                run(task)
                            } else {
                                operationTask = null; operationResult = null
                                failed = false; status = null
                                confirm = task
                                probe()
                            }
                        }
                    )
                } else if (task.isMirrorTask) {
                    MirrorOperationCard(
                        task = task, result = result,
                        running = running == task, checking = checkingResult,
                        elapsed = operationElapsed, log = log, status = status,
                        failed = failed, startedAt = operationStartedAt,
                        onRetry = {
                            operationTask = null; operationResult = null
                            failed = false; status = null
                            confirm = task
                            probe()
                        }
                    )
                } else if (task.isOptimizeTask || task.isFirewallTask) {
                    OptimizationOperationCard(
                        task = task, result = result, before = operationBefore, state = state,
                        running = running == task, checking = checkingResult, elapsed = operationElapsed,
                        log = log, status = status, failed = failed, startedAt = operationStartedAt,
                        onRecheck = { recheckOptimization(task) }
                    )
                } else Column(
                    Modifier.fillMaxWidth().clip(AppCardShape)
                        .background(if (cardFailed) MrmAppColors.ErrorContainerDeep else MrmAppColors.WarningContainerDeep)
                        .border(
                            1.dp,
                            if (cardFailed) Danger else Accent,
                            AppCardShape
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when {
                                checkingResult -> "تمام شد؛ در حال بررسی نتیجه: ${task.label}"
                                isRunning -> "در حال انجام: ${task.label}"
                                result?.succeeded == true -> "انجام شد: ${task.label}"
                                else -> "ناموفق: ${task.label}"
                            },
                            color = TextPrimary, fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        PanelBadge(
                            PersianFormat.mixed(
                                "${if (isRunning) "زمان سپری‌شده" else "مدت اجرا"}: ${PersianFormat.digits(MaintenanceFeedback.elapsedLabel(operationElapsed))}"
                            ),
                            if (isRunning) Warn else if (cardFailed) Danger else Accent
                        )
                    }
                    if (isRunning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp
                            )
                            Text(
                                if (focusTask != null) {
                                    "می‌توانی برگردی؛ کار روی سرور ادامه دارد و نتیجه در همین صفحه، بالای فهرست دکمه‌ها دیده می‌شود."
                                } else {
                                    "عملیات روی سرور ادامه دارد؛ این صفحه را نبند."
                                },
                                color = Warn, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            PersianFormat.mixed(MaintenanceFeedback.phase(task, log)),
                            color = TextPrimary, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        // Progress from the real log's stage markers;
                        // tasks without markers show a moving segment.
                        // Custom RTL bar (gate bans LinearProgressIndicator).
                        val progress = when {
                            checkingResult -> 0.97f
                            else -> MaintenanceFeedback.progress(task, log)
                        }
                        Text(
                            if (progress != null)
                                "پیشرفت تقریبی: ${PersianFormat.percent((progress * 100).toInt())}"
                            else "درصد دقیق معلوم نیست؛ مرحلهٔ فعلی بالا نوشته شده است.",
                            color = Muted, fontSize = 12.sp
                        )
                        Box(
                            Modifier.fillMaxWidth().height(8.dp)
                                .clip(RoundedCornerShape(99.dp)).background(Raised)
                        ) {
                            if (progress != null) {
                                Box(
                                    Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .align(Alignment.CenterStart)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            } else if (mrmMotionEnabled()) {
                                val transition = rememberInfiniteTransition(
                                    label = "taskProgress"
                                )
                                val slide by transition.animateFloat(
                                    initialValue = 0f, targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        tween(1_100, easing = LinearEasing),
                                        RepeatMode.Restart
                                    ),
                                    label = "taskProgressSlide"
                                )
                                Box(
                                    Modifier.fillMaxWidth(0.3f).fillMaxHeight()
                                        .align(
                                            androidx.compose.ui.BiasAlignment(
                                                horizontalBias = 1f - 2f * slide,
                                                verticalBias = 0f
                                            )
                                        )
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            } else {
                                // Reduced motion: a still segment, never a loop.
                                Box(
                                    Modifier.fillMaxWidth(0.3f).fillMaxHeight()
                                        .align(Alignment.Center)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Accent)
                                )
                            }
                        }
                    }
                    if (result != null) {
                        Text(
                            PersianFormat.mixed(
                                "زمان کل: ${PersianFormat.digits(MaintenanceFeedback.elapsedLabel(operationElapsed))}"
                            ),
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    if (task in listOf(
                            MaintenanceTask.PACKAGE_REFRESH,
                            MaintenanceTask.UPDATE,
                            MaintenanceTask.UPDATE_AND_UPGRADE,
                            MaintenanceTask.FULL_UPGRADE
                        )
                    ) operationBefore?.updatesAvailable?.let { before ->
                        val after = result?.afterUpdates
                        val text = when {
                            after == 0 -> "سرور به‌روز است"
                            after != null && (before > 0 || after > 0) ->
                                "آپدیت‌های آماده: قبل ${PersianFormat.digits(before)} ← بعد ${PersianFormat.digits(after)}"
                            isRunning && before > 0 ->
                                "آپدیت‌های آماده قبل از شروع: ${PersianFormat.digits(before)}"
                            else -> null
                        }
                        if (text != null) Text(
                            PersianFormat.mixed(text),
                            color = if (after == 0) Accent else Muted, fontSize = 12.sp,
                            fontWeight = if (after == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    result?.exitCode?.let { code ->
                        Text(
                            PersianFormat.mixed("کد خروج: ${PersianFormat.digits(code)}"),
                            color = Danger, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    result?.takeIf {
                        task in listOf(
                            MaintenanceTask.PACKAGE_REFRESH,
                            MaintenanceTask.UPDATE,
                            MaintenanceTask.UPDATE_AND_UPGRADE,
                            MaintenanceTask.FULL_UPGRADE
                        )
                    }?.let { done ->
                        if (done.changedPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    (if (task == MaintenanceTask.UPDATE || task == MaintenanceTask.UPDATE_AND_UPGRADE || task == MaintenanceTask.FULL_UPGRADE)
                                        "از فهرست آپدیت خارج شدند: "
                                    else "دیگر در فهرست آماده نیستند: ") +
                                        done.changedPackages.joinToString("، ")
                                ),
                                color = Accent, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.newlyPendingPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "تازه به فهرست آپدیت اضافه شدند: " +
                                        done.newlyPendingPackages.joinToString("، ")
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.remainingPhasedPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "هنوز مرحله‌ای مانده‌اند و اوبونتو فعلاً نصبشان نمی‌کند: " +
                                        done.remainingPhasedPackages.joinToString("، ") +
                                        ". تکرار آپدیت یا آپگرید زودترشان نمی‌کند؛ صبر کن تا نوبت سرور برسد."
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.remainingKeptBackPackages.isNotEmpty()) {
                            Text(
                                PersianFormat.mixed(
                                    "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند: " +
                                        done.remainingKeptBackPackages.joinToString("، ") +
                                        ". آپگرید معمولی نصبشان نمی‌کند؛ راه امن در توضیح فهرست آپدیت‌هاست."
                                ),
                                color = Warn, fontSize = 12.sp, lineHeight = 20.sp
                            )
                        }
                        if (done.changedPackages.isEmpty() &&
                            done.newlyPendingPackages.isEmpty() &&
                            done.remainingPhasedPackages.isEmpty() &&
                            done.remainingKeptBackPackages.isEmpty() &&
                            done.afterUpdates != null &&
                            task in listOf(
                                MaintenanceTask.PACKAGE_REFRESH,
                                MaintenanceTask.UPDATE,
                                MaintenanceTask.FULL_UPGRADE
                            )
                        ) {
                            if (focusTask == null) Text(
                                "نام بستهٔ تغییریافته‌ای در بررسی قبل و بعد دیده نشد.",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                    }
                    status?.let {
                        Text(it, color = if (cardFailed) Danger else TermText, fontSize = 12.sp)
                    }
                    if (log.isNotBlank()) {
                        var logExpanded by remember(server.id, operationTask, focusRequest) {
                            mutableStateOf(focusTask != null)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "لاگ سرور", color = Muted, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = { logExpanded = !logExpanded },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp, vertical = 2.dp
                                )
                            ) {
                                Text(
                                    if (logExpanded) "جمع‌کردن لاگ" else "نمایش لاگ کامل",
                                    color = Muted, fontSize = 12.sp
                                )
                            }
                        }
                        val logScroll = rememberScrollState()
                        // Collapsed: exactly 3 whole lines (no wrap, fixed
                        // line height + padding) so no half line is cut.
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                log.lineSequence().toList()
                                    .takeLast(if (logExpanded) 80 else 3)
                                    .joinToString("\n"),
                                color = TermText, fontSize = 12.sp,
                                lineHeight = 16.sp, fontFamily = Mono,
                                softWrap = logExpanded,
                                maxLines = if (logExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                                    .then(
                                        if (logExpanded) {
                                            Modifier.heightIn(max = 220.dp)
                                                .verticalScroll(logScroll)
                                        } else {
                                            // Intrinsic height: exactly the
                                            // 3 whole lines + padding.
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TermBg)
                                    .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    } else if (isRunning) {
                        Text(
                            "منتظر اولین خروجی سرور…", color = Muted, fontSize = 12.sp
                        )
                    }
                }
            }

            if (focusTask == null) {
                // 1.4.50: one flat row language with categories,
                // like the update and optimize pages. Tasks that
                // already own a page (update/upgrade, mirror,
                // Ayeneh, BBR, time, Fail2Ban, UFW) are not repeated
                // here; only the remaining maintenance work lives
                // on this page, so nothing is duplicated and no
                // capability is lost.
                val current = state
                if (current == null) {
                    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                        UpdateUnifiedRow(
                            title = "بررسی وضعیت سرور",
                            subtitle = when {
                                probing -> "در حال بررسی وضعیت سرور…"
                                failed -> "بررسی انجام نشد؛ دوباره تلاش کن"
                                else -> "وضعیت کارهای نگهداری از سرور خوانده می‌شود"
                            },
                            icon = Icons.Default.Refresh,
                            enabled = !probing && running == null,
                            dimmed = probing || running != null,
                            onClick = { probe() }
                        )
                    }
                } else {
                    val categories = listOf(
                        "امنیت" to listOf(
                            MaintenanceTask.SSH_HARDEN,
                            MaintenanceTask.UNATTENDED
                        ),
                        "پاک‌سازی و فضا" to listOf(
                            MaintenanceTask.CLEANUP,
                            MaintenanceTask.JOURNAL,
                            MaintenanceTask.DOCKER_CLEANUP
                        ),
                        "سیستم" to listOf(
                            MaintenanceTask.SWAP,
                            MaintenanceTask.REBOOT
                        )
                    )
                    categories.forEach { (category, tasks) ->
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                category, color = TextPrimary, fontSize = 13.sp,
                                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                            )
                            SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                                tasks.forEachIndexed { index, task ->
                                    if (index > 0) HorizontalDivider(color = LineSoft)
                                    val blocker = task.blocker(current)
                                    val good = when (task) {
                                        MaintenanceTask.SSH_HARDEN ->
                                            current.mrmSshHardening == true
                                        MaintenanceTask.UNATTENDED ->
                                            current.unattendedActive == true
                                        MaintenanceTask.JOURNAL ->
                                            current.mrmJournalLimit == true
                                        MaintenanceTask.SWAP ->
                                            (current.swapTotalKb ?: 0) > 0
                                        else -> false
                                    }
                                    UpdateUnifiedRow(
                                        title = task.actionLabel(current),
                                        subtitle = when {
                                            running == task ->
                                                MaintenanceFeedback.phase(task, log)
                                            probing ->
                                                "در حال بررسی تازه؛ وضعیت قبلی: " +
                                                    task.stateLabel(current)
                                            else -> task.stateLabel(current)
                                        },
                                        icon = taskIcon(task),
                                        iconTone = if (good) SuccessGreen else null,
                                        warning = task == MaintenanceTask.REBOOT &&
                                            current.rebootRequired == true,
                                        info = task.description,
                                        enabled = blocker == null &&
                                            running == null && !probing,
                                        dimmed = blocker != null || probing ||
                                            (running != null && running != task),
                                        onClick = { confirm = task }
                                    )
                                }
                            }
                        }
                    }
                    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 0) {
                        UpdateUnifiedRow(
                            title = "بررسی دوباره وضعیت",
                            subtitle = if (probing) {
                                "در حال بررسی وضعیت کارهای نگهداری…"
                            } else "وضعیت کارهای نگهداری از سرور تازه خوانده می‌شود",
                            icon = Icons.Default.Refresh,
                            enabled = !probing && running == null,
                            dimmed = probing || running != null,
                            onClick = { probe() }
                        )
                    }
                }
            }

            if (operationTask == null && !(focusTask?.isUpdateTask == true && confirm?.isUpdateTask == true) &&
                !(focusTask?.isOptimizeTask == true && confirm?.isOptimizeTask == true) &&
                !(focusTask?.isFirewallTask == true && confirm?.isFirewallTask == true) &&
                !(focusTask?.isMirrorTask == true && confirm?.isMirrorTask == true)) {
                status?.let {
                    Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp)
                }
            }
        }
    }

    confirm?.takeIf { (focusTask?.isUpdateTask != true || !it.isUpdateTask) &&
        (focusTask?.isOptimizeTask != true || !it.isOptimizeTask) &&
        (focusTask?.isFirewallTask != true || !it.isFirewallTask) &&
        (focusTask?.isMirrorTask != true || !it.isMirrorTask) }?.let { task ->
        val current = state
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirm = null },
            title = { Text(current?.let { task.actionLabel(it) } ?: task.label, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        buildString {
                            append(task.description)
                            current?.let { task.confirmationDetails(it) }
                                ?.let { append("\n\n").append(it) }
                            append("\n\nخطر: ").append(task.risk)
                            append("\n\nبرگشت: ").append(task.reversible)
                        }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirm = null; run(task) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("انجام بده", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirm = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }
}

@Composable
private fun BackupPassphraseFields(
    passphrase: String,
    confirm: String,
    save: Boolean,
    onPassphraseChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onSaveChange: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PasswordField(
            "رمز بکاپ", passphrase,
            supporting = "حداقل ۱۲ حرف؛ برای ریستور همین رمز لازم است.",
            onChange = onPassphraseChange
        )
        PasswordField("تکرار رمز بکاپ", confirm, onChange = onConfirmChange)
        Row(
            Modifier.fillMaxWidth().toggleable(value = save, role = Role.Switch) { onSaveChange(it) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "ذخیرهٔ رمز در خزانهٔ رمزگذاری‌شدهٔ گوشی",
                color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f)
            )
            Switch(
                save, null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                    uncheckedThumbColor = Muted, uncheckedTrackColor = Raised,
                    uncheckedBorderColor = Line
                )
            )
        }
    }
}

/**
 * Backup / restore stage: read-only probe of present panels/tunnels,
 * existing archives and the schedule timer; create (optionally
 * AES-256 encrypted), chunked download/upload over SSH, destructive
 * restore behind an explicit acknowledgement (the script itself takes
 * a pre-restore safety backup and validates archive paths), delete,
 * and scheduled backups with retention. Limits (Docker volumes, live
 * DB, forgotten passphrase) are stated in the UI, not hidden.
 */
@Composable
private fun BackupSection(
    server: ServerProfile,
    vault: CredentialVault,
    autoLoad: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {}
) {
    // Phase 2 (CR-01): operation + transfer state is process-owned so a
    // rotation, resize or split-screen rebuild keeps showing the live
    // create/restore/schedule/upload/download instead of dropping it.
    val backupKey = "backup:" + server.id
    var state by rememberProcessState<BackupState?>("$backupKey:state") { null }
    var probing by rememberProcessState("$backupKey:probing") { false }
    var busyOp by rememberProcessState<BackupOp?>("$backupKey:busyOp") { null }
    var transferring by rememberProcessState("$backupKey:transferring") { false }
    var status by rememberProcessState<String?>("$backupKey:status") { null }
    var log by rememberProcessState("$backupKey:log") { "" }
    var failed by rememberProcessState("$backupKey:failed") { false }
    var scopeTargetId by rememberProcessState<String?>("$backupKey:scopeTargetId") { null }
    var encrypt by rememberProcessState("$backupKey:encrypt") { true }
    var schedulePassphraseBaseline by rememberProcessState("$backupKey:passBaseline") {
        vault.get("backup_pass_${server.id}") ?: ""
    }
    var passphrase by remember(server.id) { mutableStateOf(schedulePassphraseBaseline) }
    var passphraseConfirm by remember(server.id) { mutableStateOf("") }
    var savePassphrase by remember(server.id) { mutableStateOf(true) }
    var confirmCreate by remember(server.id) { mutableStateOf(false) }
    var confirmSchedule by remember(server.id) { mutableStateOf(false) }
    var scheduleValidationAttempted by remember(server.id) { mutableStateOf(false) }
    var restoreFile by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var restorePassphrase by remember(server.id) { mutableStateOf("") }
    var restoreAck by remember(server.id) { mutableStateOf(false) }
    var restoreError by remember(server.id) { mutableStateOf<String?>(null) }
    var transferTarget by rememberProcessState<String?>("$backupKey:transferTarget") { null }
    var deleteFile by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var scheduleChoice by rememberProcessState<BackupSchedule?>("$backupKey:scheduleChoice") { null }
    var keepChoice by rememberProcessState<Int?>("$backupKey:keepChoice") { null }
    var scheduleEncryptChoice by rememberProcessState<Boolean?>("$backupKey:scheduleEncrypt") { null }
    var pendingDownload by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var restoreTargetName by rememberProcessState<String?>("$backupKey:restoreTarget") { null }
    // Three families: a probe never blocks a real operation, an operation is
    // exclusive, and a transfer is exclusive but genuinely cancellable.
    val ops = rememberOperationHost("backup-op", server.id, OperationImpact.REVERSIBLE)
    val probes = rememberOperationHost("backup-probe", server.id, OperationImpact.READ_ONLY)
    val transfers = rememberOperationHost("backup-transfer", server.id, OperationImpact.DESTRUCTIVE)
    val context = LocalContext.current
    val busy = busyOp != null || transferring || probing
    val backupOutlinedColors = ButtonDefaults.outlinedButtonColors(
        contentColor = TextPrimary, disabledContentColor = Muted
    )
    val restoreButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Warn, disabledContentColor = Muted
    )
    val deleteButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Danger, disabledContentColor = Muted
    )
    BackHandler(enabled = busy) { /* consume while busy */ }
    LaunchedEffect(busy) { onBusyChange(busy) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    fun probe(afterOp: Boolean = false) {
        val password = sshPassword() ?: return
        probing = true
        if (!afterOp) {
            failed = false
            status = PersianFormat.loading("در حال بررسی بکاپ‌ها…")
        }
        probes.launch("probe", "بررسی بکاپ‌ها", foreground = false) {
            val result = JschSshClient().exec(server, password, BackupProbe.command)
            probing = false
            result.fold(
                { r ->
                    state = BackupProbe.parse(r.stdout)
                    if (!afterOp) status = null
                    // D3: a parsed backup state is a real success.
                    succeed()
                    // R9 (2.2): a trustworthy fresh backup state releases the
                    // UNKNOWN lock of the whole server.
                    ops.clearUnknownForServer()
                },
                { e ->
                    failed = true
                    status = "بررسی انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "بررسی بکاپ‌ها انجام نشد")
                }
            )
        }
    }

    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): never let the automatic probe overwrite a live
        // operation or transfer status after a rebuild.
        if (autoLoad && state == null && busyOp == null && !transferring) probe()
    }

    fun runOp(op: BackupOp, body: String, pass: String?, successMessage: String) {
        val password = sshPassword() ?: return
        busyOp = op
        failed = false
        log = ""
        status = PersianFormat.loading("${op.label} در پس‌زمینهٔ سرور شروع شد…")
        // Detached on the server with nohup: cancelling the poller would only
        // hide the truth, so this operation is not offered as cancellable.
        val start = ops.launch(
            "op:" + op.name,
            op.label,
            cancellable = false,
            // R9 (2.2): only a restore overwrites the live server.
            impact = if (op == BackupOp.RESTORE) OperationImpact.IRREVERSIBLE
            else OperationImpact.REVERSIBLE
        ) {
            val launched = launchDetached(
                server, password, BackupRun.launchSpec(op, body, pass)
            )
            if (!launchConfirmed(launched)) {
                busyOp = null
                failed = true
                status = "شروع نشد: ${PersianFormat.isolate(launchFailureDetail(launched))}"
                return@launch
            }
            var polls = 0
            var pollFailures = 0
            var linkLost = false
            while (polls < 200) {
                delay(3_000)
                polls++
                val poll = JschSshClient().exec(server, password, BackupRun.pollCommand(op))
                val progress = poll.getOrNull()
                    ?.let { BackupRun.parseProgress(it.stdout) }
                if (progress == null) {
                    // Phase 2: a dropped link is reported instead of being
                    // retried silently for ten minutes.
                    pollFailures++
                    if (pollFailures >= 5) {
                        linkLost = true
                        break
                    }
                    status = PersianFormat.loading(
                        "ارتباط با سرور قطع شد؛ تلاش دوباره (" +
                            PersianFormat.digits(pollFailures) + "/۵)…"
                    )
                    continue
                }
                pollFailures = 0
                log = progress.logTail.takeLast(8_000)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        busyOp = null
                        failed = false
                        status = successMessage
                        if (op == BackupOp.SCHEDULE) schedulePassphraseBaseline = pass.orEmpty()
                        // D3: the detached job reported DONE (exit 0).
                        succeed()
                        probe(afterOp = true)
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        busyOp = null
                        failed = true
                        status = "${op.label} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ لاگ پایین را ببین."
                        fail(error = "کد خروج ${progress.exitCode ?: -1}")
                        probe(afterOp = true)
                        return@launch
                    }
                    else -> status = PersianFormat.loading("${op.label} در حال انجام است…")
                }
            }
            busyOp = null
            failed = true
            status = if (linkLost) {
                "ارتباط با سرور قطع شد و وضعیت واقعی نامعلوم است؛ کار ممکن است روی سرور ادامه داشته باشد. با «بررسی دوباره» نتیجه را بگیر. لاگ: " +
                    PersianFormat.isolate(BackupRun.logPath(op))
            } else {
                "هنوز تمام نشده؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(BackupRun.logPath(op))} است."
            }
            // D3 + R9: unknown outcome keeps the irreversible family locked
            // until a fresh probe resolves it.
            markUnknown(status)
        }
        if (start is OperationStart.FamilyBusy) {
            busyOp = null
            failed = true
            status = if (start.snapshot.phase == OperationPhase.UNKNOWN) {
                "وضعیت عملیات قبلی بکاپ نامعلوم است؛ اول «بررسی دوباره» را بزن تا وضعیت تعیین تکلیف شود."
            } else {
                "یک عملیات دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
            }
        } else if (start is OperationStart.AlreadyRunning) {
            busyOp = null
            failed = true
            status = "همین عملیات از قبل در حال اجراست؛ تا پایانش صبر کن."
        }
    }

    fun rememberPassphrase() {
        if (savePassphrase && passphrase.isNotEmpty()) {
            vault.put("backup_pass_${server.id}", passphrase)
        } else if (!savePassphrase) {
            vault.remove("backup_pass_${server.id}")
        }
    }

    fun download(file: BackupFile, uri: android.net.Uri) {
        val password = sshPassword() ?: return
        transferTarget = file.name
        transferring = true
        failed = false
        status = PersianFormat.loading("دانلود بکاپ…")
        // Phase 2 (transfer correctness): the archive is streamed into a
        // private cache file first, the exact byte count is verified, and only
        // then is it copied into the document the user picked. A failed or
        // cancelled download therefore never leaves a truncated file under the
        // final name; the empty placeholder document is deleted instead.
        val temp = java.io.File(
            context.cacheDir, "mrm-download-" + java.util.UUID.randomUUID().toString()
        )
        fun abort(message: String) {
            transferring = false
            transferTarget = null
            failed = true
            status = message
            runCatching {
                android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
        val start = transfers.launch(
            "download:" + file.name,
            "دانلود بکاپ",
            onCancelled = { abort("دانلود لغو شد؛ فایل ناقص روی گوشی ذخیره نشد.") }
        ) {
            var written = 0L
            val chunks = BackupRun.chunkCount(file.sizeBytes)
            var thrown: Throwable? = null
            try {
                temp.outputStream().use { out ->
                    for (index in 0 until chunks) {
                        status = PersianFormat.loading(
                            "دانلود بکاپ… بخش ${PersianFormat.digits(index + 1)} از ${PersianFormat.digits(chunks)}"
                        )
                        update(
                            progress = (written.toFloat() / file.sizeBytes.coerceAtLeast(1L))
                                .coerceIn(0f, 1f)
                        )
                        val result = JschSshClient().exec(
                            server, password, BackupRun.downloadChunkCommand(file.name, index)
                        ).getOrThrow()
                        val bytes = android.util.Base64.decode(
                            result.stdout.trim(), android.util.Base64.DEFAULT
                        )
                        out.write(bytes)
                        written += bytes.size
                    }
                }
                check(written == file.sizeBytes) {
                    "حجم دانلود کامل نیست: $written از ${file.sizeBytes}"
                }
                context.contentResolver.openOutputStream(uri)?.use { dest ->
                    temp.inputStream().use { src -> src.copyTo(dest) }
                } ?: error("فایل مقصد باز نشد")
            } catch (cancelled: CancellationException) {
                // A cancellation is never reported as a finished download.
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                temp.delete()
            }
            val failure = thrown
            transferring = false
            transferTarget = null
            if (failure == null) {
                failed = false
                status = "بکاپ دانلود شد (${file.sizeLabel}). جایی امن نگهش دار؛ کانفیگ‌ها رمز و کلید دارند."
                // D3: byte count was verified and the copy into the picked
                // document completed.
                succeed()
            } else {
                fail(failure.message ?: "دانلود کامل نشد")
                abort("دانلود کامل نشد: ${PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)}")
            }
        }
        if (start !is OperationStart.Started) {
            temp.delete()
            transferring = false
            transferTarget = null
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val file = pendingDownload
        pendingDownload = null
        if (uri != null && file != null) download(file, uri)
    }

    fun upload(uri: android.net.Uri) {
        val password = sshPassword() ?: return
        transferTarget = "upload"
        transferring = true
        failed = false
        status = PersianFormat.loading("آپلود بکاپ…")
        val start = transfers.launch(
            "upload",
            "آپلود بکاپ",
            onCancelled = {
                transferring = false
                transferTarget = null
                failed = true
                // D4: never claim the temp file is gone unless the cleanup was
                // confirmed; a cancelled transfer may leave /tmp/<name>.part.
                status = "آپلود لغو شد؛ نسخهٔ ناقص ساخته نشد. اگر فایل موقت روی سرور مانده باشد، از مدیر فایل پاکش کن."
            }
        ) {
            var stagedName: String? = null
            var finalized = false
            var thrown: Throwable? = null
            try {
                val displayName = context.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "backup.tar.gz"
                val cal = java.util.Calendar.getInstance()
                val stamp = "%04d%02d%02d-%02d%02d%02d".format(
                    cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH), cal.get(java.util.Calendar.HOUR_OF_DAY),
                    cal.get(java.util.Calendar.MINUTE), cal.get(java.util.Calendar.SECOND)
                )
                val name = BackupNames.uploadName(displayName, stamp)
                    ?: error("فقط آرشیو tar.gz یا tar.gz.enc قبول می‌شود")
                stagedName = name
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("فایل خوانده نشد")
                check(bytes.isNotEmpty()) { "فایل خالی است" }
                check(bytes.size <= BackupRun.MAX_UPLOAD_BYTES) {
                    "آرشیو بزرگ‌تر از ۱۰۰ مگابایت با این روش آپلود نمی‌شود"
                }
                var offset = 0
                var first = true
                while (offset < bytes.size) {
                    val end = minOf(offset + BackupRun.UPLOAD_CHUNK_BYTES, bytes.size)
                    status = PersianFormat.loading(
                        "آپلود بکاپ… ${PersianFormat.digits(end * 100 / bytes.size)}٪"
                    )
                    update(progress = (end.toFloat() / bytes.size).coerceIn(0f, 1f))
                    val chunk = android.util.Base64.encodeToString(
                        bytes.copyOfRange(offset, end), android.util.Base64.NO_WRAP
                    )
                    JschSshClient().exec(
                        server, password, BackupRun.uploadChunkCommand(name, chunk, first)
                    ).getOrThrow()
                    first = false
                    offset = end
                }
                // Phase 2: verify the staged byte count on the server before
                // the archive is moved under its final name. A short transfer
                // is refused instead of being finalized as a valid backup.
                val stagedProbe = JschSshClient().exec(
                    server, password, BackupRun.tempSizeCommand(name)
                ).getOrThrow()
                val stagedSize = parseSizeLine(stagedProbe.stdout)
                check(stagedSize != null && stagedSize == bytes.size.toLong()) {
                    "حجم آپلود روی سرور کامل نیست؛ نسخهٔ ناقص ساخته نشد"
                }
                val finalizeResult = JschSshClient().exec(
                    server, password, BackupRun.finalizeUploadCommand(name)
                ).getOrThrow()
                check(finalizeResult.stdout.contains("done")) { "انتقال آرشیو به پوشهٔ بکاپ ناموفق بود" }
                finalized = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                // Runs on failure and on cancellation alike, so a half-written
                // /tmp/<name>.part can never be stranded on the server.
                val leftover = stagedName
                if (!finalized && leftover != null) {
                    withContext(NonCancellable) {
                        runCatching {
                            JschSshClient().exec(
                                server, password, BackupRun.cleanupUploadCommand(leftover)
                            )
                        }
                    }
                }
            }
            val failure = thrown
            transferring = false
            transferTarget = null
            if (failure == null) {
                failed = false
                status = "آرشیو آپلود شد: ${PersianFormat.isolate(stagedName.orEmpty())}؛ حالا در فهرست بکاپ‌هاست."
                // D3: staged size verified and the atomic rename reported done.
                succeed()
                probe(afterOp = true)
            } else {
                failed = true
                status = "آپلود کامل نشد: ${PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)}"
                fail(failure.message ?: "آپلود کامل نشد")
            }
        }
        if (start !is OperationStart.Started) {
            transferring = false
            transferTarget = null
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) upload(uri) }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                PersianFormat.mixed(
                    "آرشیو روی خود سرور در ${BackupRun.BACKUP_DIR} می‌ماند؛ دانلودش کن تا بیرون سرور هم نسخه داشته باشی."
                ),
                color = Muted, fontSize = 12.sp
            )
            OutlinedButton(
                onClick = { probe() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
            ) {
                if (probing) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (state == null) "بررسی بکاپ‌ها" else "بررسی دوباره",
                    color = LocalContentColor.current, fontWeight = FontWeight.Bold
                )
            }
            status?.takeUnless { probing }?.let { message ->
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (failed) {
                        Icon(Icons.Default.Info, null, tint = Danger, modifier = Modifier.size(18.dp))
                    } else if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Accent, strokeWidth = 2.dp)
                    }
                    Text(
                        message, color = if (failed) Danger else TermText, fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            state?.let { current ->
                val present = current.presentTargets
                val effectiveSchedule = scheduleChoice ?: current.schedule
                val effectiveKeep = keepChoice ?: current.keepCount
                val effectiveScheduleEncrypt = scheduleEncryptChoice ?: current.scheduledEncrypted
                val scheduleDirty = effectiveSchedule != current.schedule ||
                    (effectiveSchedule != BackupSchedule.OFF &&
                        (effectiveKeep != current.keepCount || effectiveScheduleEncrypt != current.scheduledEncrypted ||
                            (effectiveScheduleEncrypt && passphrase != schedulePassphraseBaseline)))
                val schedulePassphraseError = if (effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt) {
                    BackupRun.passphraseError(passphrase, passphraseConfirm)
                } else null
                val passphraseFieldsInManual = present.isNotEmpty() && encrypt
                if (present.isEmpty()) {
                    Text(
                        "پنل یا تانل شناخته‌شده‌ای روی این سرور پیدا نشد؛ چیزی برای بکاپ نیست.",
                        color = Warn, fontSize = 12.sp
                    )
                } else {
                    Text("از چه چیزی بکاپ گرفته شود؟", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = scopeTargetId == null,
                            onClick = { scopeTargetId = null },
                            label = { Text("همهٔ موارد موجود", fontSize = 12.sp) },
                            colors = chipColors()
                        )
                        for (target in present) {
                            FilterChip(
                                selected = scopeTargetId == target.id,
                                onClick = { scopeTargetId = target.id },
                                label = { Text(PersianFormat.isolate(target.label), fontSize = 12.sp) },
                                colors = chipColors()
                            )
                        }
                    }
                    val scoped = scopeTargetId?.let { BackupCatalog.byId(it) }
                    if (scoped != null) {
                        Text(
                            PersianFormat.mixed(scoped.note), color = Faint,
                            fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().toggleable(value = encrypt, role = Role.Switch) {
                            encrypt = it
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("رمزگذاری آرشیو", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                PersianFormat.mixed("AES-256؛ رمز را گم کنی آرشیو برنمی‌گردد."),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        Switch(
                            encrypt, null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                                uncheckedThumbColor = Muted, uncheckedTrackColor = Raised,
                                uncheckedBorderColor = Line
                            )
                        )
                    }
                    if (passphraseFieldsInManual) {
                        BackupPassphraseFields(
                            passphrase = passphrase, confirm = passphraseConfirm, save = savePassphrase,
                            onPassphraseChange = { passphrase = it }, onConfirmChange = { passphraseConfirm = it },
                            onSaveChange = { savePassphrase = it }
                        )
                    }
                    Text(
                        "دیتابیس داخل Volume داکر در این آرشیو نیست؛ ریستور دادهٔ فعلی را جایگزین می‌کند و قبلش بکاپ ایمنی می‌گیرد.",
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                    val createBlocker = BackupRun.blocker(current, encrypt)
                    if (createBlocker != null) {
                        Text(PersianFormat.mixed(createBlocker), color = Danger, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            if (encrypt) {
                                val error = BackupRun.passphraseError(passphrase, passphraseConfirm)
                                if (error != null) {
                                    failed = true
                                    status = error
                                    return@Button
                                }
                            }
                            confirmCreate = true
                        },
                        enabled = !busy && createBlocker == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk,
                            disabledContainerColor = Raised, disabledContentColor = Muted
                        )
                    ) {
                        if (busyOp == BackupOp.CREATE) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Icon(Icons.Default.Backup, null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ساخت بکاپ", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    PersianFormat.mixed("بکاپ‌های روی سرور (${PersianFormat.digits(current.files.size)})"),
                    color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                if (current.files.isEmpty()) {
                    Text("هنوز بکاپی روی این سرور نیست.", color = Muted, fontSize = 12.sp)
                }
                for (file in current.files) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Raised).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                PersianFormat.isolate(file.name),
                                color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, fontFamily = Mono,
                                modifier = Modifier.weight(1f),
                                maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                            if (file.encrypted) {
                                Spacer(Modifier.width(8.dp))
                                PanelBadge("رمزگذاری‌شده", Accent)
                            }
                        }
                        val dateLabel = if (file.modifiedEpochSeconds > 0) {
                            val format = java.text.SimpleDateFormat(
                                "yyyy/MM/dd HH:mm", java.util.Locale.US
                            )
                            PersianFormat.isolate(
                                PersianFormat.digits(
                                    format.format(java.util.Date(file.modifiedEpochSeconds * 1000))
                                )
                            )
                        } else "نامعلوم"
                        Text(
                            // Server timestamps are Gregorian; say so
                            // instead of letting them read as Jalali.
                            if (file.modifiedEpochSeconds > 0) {
                                "$dateLabel میلادی · ${file.sizeLabel}"
                            } else "$dateLabel · ${file.sizeLabel}",
                            color = Muted, fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    pendingDownload = file
                                    downloadLauncher.launch(file.name)
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = backupOutlinedColors
                            ) {
                                if (transferring && transferTarget == file.name) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Download, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("دانلود", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    restoreFile = file
                                    restoreAck = false
                                    restorePassphrase = passphrase
                                    restoreError = null
                                },
                                enabled = !busy && current.canElevate,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = restoreButtonColors
                            ) {
                                if (busyOp == BackupOp.RESTORE && restoreTargetName == file.name) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Restore, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("ریستور", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { deleteFile = file },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = deleteButtonColors
                            ) {
                                Icon(Icons.Default.Delete, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حذف", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!current.canElevate) {
                            Text(
                                PersianFormat.mixed("برای ریستور، دسترسی root یا sudo بدون رمز تأیید نشده است."),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        if ((busyOp == BackupOp.RESTORE && restoreTargetName == file.name) ||
                            (transferring && transferTarget == file.name)
                        ) {
                            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
                ) {
                    if (transferring && transferTarget == "upload") {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Upload, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("آپلود آرشیو از گوشی", color = LocalContentColor.current, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (transferring && transferTarget == "upload") {
                    status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                }
                Text(
                    "انتقال از SSH است؛ آپلود سقف ۱۰۰ مگابایت دارد.",
                    color = Faint, fontSize = 12.sp
                )

                Text("بکاپ خودکار", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    PersianFormat.mixed(
                        "وضعیت فعلی: ${current.schedule.label}" +
                            if (current.schedule != BackupSchedule.OFF) {
                                "، نگه‌داری ${PersianFormat.digits(current.keepCount)} نسخهٔ آخر" +
                                    if (current.scheduledEncrypted) "، رمزگذاری‌شده" else "، بدون رمز"
                            } else ""
                    ),
                    color = Muted, fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in BackupSchedule.entries) {
                        FilterChip(
                            selected = effectiveSchedule == option,
                            onClick = { scheduleChoice = option },
                            label = { Text(option.label, fontSize = 12.sp) },
                            colors = chipColors()
                        )
                    }
                }
                if (effectiveSchedule != BackupSchedule.OFF) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("نگه‌داری:", color = Muted, fontSize = 12.sp)
                        for (keep in listOf(3, 7, 14, 30)) {
                            FilterChip(
                                selected = effectiveKeep == keep,
                                onClick = { keepChoice = keep },
                                label = { Text(PersianFormat.mixed("${PersianFormat.digits(keep)} نسخه"), fontSize = 12.sp) },
                                colors = chipColors()
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = effectiveScheduleEncrypt, role = Role.Switch
                        ) { scheduleEncryptChoice = it },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("رمزگذاری بکاپ خودکار", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                PersianFormat.mixed(
                                    "رمز روی خود سرور در /etc/mrm-backup.pass با دسترسی فقط root ذخیره می‌شود؛ هرکس root این سرور شود می‌تواند بخواندش."
                                ),
                                color = Warn, fontSize = 12.sp
                            )
                        }
                        Switch(
                            effectiveScheduleEncrypt, null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                                uncheckedThumbColor = Muted, uncheckedTrackColor = Raised,
                                uncheckedBorderColor = Line
                            )
                        )
                    }
                    if (effectiveScheduleEncrypt && !passphraseFieldsInManual) {
                        BackupPassphraseFields(
                            passphrase = passphrase, confirm = passphraseConfirm, save = savePassphrase,
                            onPassphraseChange = { passphrase = it }, onConfirmChange = { passphraseConfirm = it },
                            onSaveChange = { savePassphrase = it }
                        )
                    }
                    Text(
                        "بکاپ خودکار از همهٔ پنل‌ها و تانل‌های موجود گرفته می‌شود و نسخه‌های قدیمی‌تر از سقف نگه‌داری خودکار پاک می‌شوند.",
                        color = Faint, fontSize = 12.sp
                    )
                }
                val scheduleBlocker = BackupRun.blocker(
                    current, effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt
                )
                if (scheduleBlocker != null) {
                    Text(PersianFormat.mixed(scheduleBlocker), color = Danger, fontSize = 12.sp)
                }
                if (scheduleDirty) OutlinedButton(
                    onClick = {
                        scheduleValidationAttempted = true
                        if (schedulePassphraseError != null) return@OutlinedButton
                        scheduleValidationAttempted = false
                        confirmSchedule = true
                    },
                    enabled = !busy && scheduleDirty && scheduleBlocker == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
                ) {
                    if (busyOp == BackupOp.SCHEDULE) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(Icons.Default.Schedule, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("اعمال بکاپ خودکار", color = LocalContentColor.current, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (scheduleDirty && scheduleValidationAttempted && schedulePassphraseError != null) {
                    Text(
                        "برای بکاپ خودکار رمزگذاری‌شده اول رمز بکاپ بالا را کامل کن: $schedulePassphraseError",
                        color = Danger, fontSize = 12.sp
                    )
                }
                if (busyOp == BackupOp.SCHEDULE) {
                    status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                }

            }

            if (log.isNotBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        log,
                        color = TermText, fontSize = 11.sp, lineHeight = 16.sp, fontFamily = Mono,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        }
    }

    if (confirmCreate) {
        val current = state
        val targets = if (scopeTargetId == null) {
            current?.presentTargets.orEmpty()
        } else {
            listOfNotNull(BackupCatalog.byId(scopeTargetId!!))
        }
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirmCreate = false },
            title = { Text("ساخت بکاپ", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "از ${targets.joinToString("، ") { it.label }} آرشیو گرفته می‌شود" +
                            (if (encrypt) " و با رمز تو رمزگذاری می‌شود" else " و بدون رمز ذخیره می‌شود") +
                            ". آرشیو روی خود سرور می‌ماند؛ برای امنیت واقعی دانلودش کن. دیتابیس داخل Volume داکر در آرشیو نیست."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCreate = false
                        if (encrypt) rememberPassphrase()
                        runOp(
                            BackupOp.CREATE,
                            BackupRun.createBody(targets, encrypt),
                            if (encrypt) passphrase else null,
                            "بکاپ ساخته شد و در فهرست پایین آمد."
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("بگیر", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmCreate = false }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    if (confirmSchedule) {
        val current = state
        val effectiveSchedule = scheduleChoice ?: current?.schedule ?: BackupSchedule.OFF
        val effectiveKeep = keepChoice ?: current?.keepCount ?: 7
        val effectiveScheduleEncrypt = scheduleEncryptChoice ?: current?.scheduledEncrypted ?: false
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirmSchedule = false },
            title = { Text("بکاپ خودکار", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        if (effectiveSchedule == BackupSchedule.OFF) {
                            "بکاپ خودکار خاموش و رمز ذخیره‌شده روی سرور پاک می‌شود؛ آرشیوهای موجود می‌مانند."
                        } else {
                            "بکاپ ${effectiveSchedule.label} ساعت ۰۳:۳۰ سرور از همهٔ پنل‌ها و تانل‌های موجود گرفته می‌شود و فقط ${PersianFormat.digits(effectiveKeep)} نسخهٔ آخر می‌ماند؛ قدیمی‌ترها خودکار پاک می‌شوند." +
                                if (effectiveScheduleEncrypt) {
                                    " رمز روی سرور با دسترسی فقط root ذخیره می‌شود."
                                } else {
                                    " آرشیوها بدون رمز روی سرور می‌مانند."
                                }
                        }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSchedule = false
                        if (effectiveScheduleEncrypt) rememberPassphrase()
                        runOp(
                            BackupOp.SCHEDULE,
                            BackupRun.scheduleBody(
                                effectiveSchedule, effectiveKeep, effectiveScheduleEncrypt
                            ),
                            if (effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt) {
                                passphrase
                            } else null,
                            "تنظیم بکاپ خودکار اعمال شد."
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("اعمال کن", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmSchedule = false }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    restoreFile?.let { file ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { restoreFile = null; restoreError = null },
            title = { Text("ریستور بکاپ؟", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        PersianFormat.mixed(
                            "«${file.name}» روی کانفیگ و دادهٔ فعلی سرور نوشته می‌شود و وضعیت فعلی جایگزین می‌شود. قبل از ریستور خودکار یک بکاپ ایمنی از وضعیت فعلی گرفته می‌شود. پنل و تانل لحظه‌ای قطع و دوباره روشن می‌شوند. دیتابیس داخل Volume داکر ریستور نمی‌شود. فایل کنترل یکپارچگی لازم است؛ اگر ندارد، آرشیو را دوباره از همین اپ آپلود کن."
                        ),
                        color = Warn
                    )
                    if (file.encrypted) {
                        PasswordField("رمز این بکاپ", restorePassphrase, error = restoreError) {
                            restorePassphrase = it
                            restoreError = null
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = restoreAck,
                            onCheckedChange = { restoreAck = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Accent, checkmarkColor = AccentInk,
                                uncheckedColor = Muted
                            )
                        )
                        Text(
                            "می‌دانم دادهٔ فعلی جایگزین می‌شود.",
                            color = TextPrimary, fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (file.encrypted) {
                            val error = BackupRun.passphraseError(restorePassphrase)
                            if (error != null) {
                                restoreError = error
                                return@Button
                            }
                        }
                        restoreError = null
                        restoreTargetName = file.name
                        restoreFile = null
                        runOp(
                            BackupOp.RESTORE,
                            BackupRun.restoreBody(file),
                            if (file.encrypted) restorePassphrase else null,
                            "ریستور تمام شد؛ پنل و تانل‌ها را خودت بررسی کن."
                        )
                    },
                    enabled = restoreAck,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Danger, contentColor = AccentInk,
                        disabledContainerColor = Raised, disabledContentColor = Muted
                    )
                ) { Text("ریستور کن", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { restoreFile = null; restoreError = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    deleteFile?.let { file ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { deleteFile = null },
            title = { Text("بکاپ حذف شود؟", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "«${file.name}» از روی سرور پاک می‌شود و برنمی‌گردد. اگر نسخهٔ دانلودشده نداری، اول دانلودش کن."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteFile = null
                        val password = sshPassword() ?: return@Button
                        transferring = true
                        val started = ops.launch("delete:" + file.name, "حذف بکاپ", cancellable = false) {
                            val result = JschSshClient().exec(
                                server, password, BackupRun.deleteCommand(file.name)
                            )
                            transferring = false
                            result.fold(
                                {
                                    failed = false
                                    status = "بکاپ حذف شد."
                                    // D3: the delete command exited 0.
                                    succeed()
                                    probe(afterOp = true)
                                },
                                { e ->
                                    failed = true
                                    status = "حذف انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                                    fail(e.message ?: "حذف انجام نشد")
                                }
                            )
                        }
                        blockedByServerLock(started)?.let { message ->
                            transferring = false
                            failed = true
                            status = message
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Danger, contentColor = AccentInk
                    )
                ) { Text("حذف", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteFile = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    ltr: Boolean = false,
    // Credential rows (url/username/password/key) get a 48dp copy
    // button using the sensitive-clipboard path; retyping a generated
    // password by eye is how installs get locked out.
    copyable: Boolean = false
) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, color = Muted, fontSize = 12.sp,
            modifier = Modifier.widthIn(min = 92.dp, max = 140.dp)
        )
        if (ltr) {
            // Kernel/OS/panel strings are Latin: force LTR so bidi cannot
            // turn 6.8.0-147-generic into generic-6.8.0-147, and let long
            // values wrap. Persian values (uptime, SSH state, last-checked)
            // must NOT go through this: forcing LTR reversed the uptime
            // phrase on the phone («روز و ۱۵ ساعت ۱۶»).
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    value, color = TextPrimary, fontSize = 13.sp, fontFamily = Mono,
                    softWrap = true, textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                value, color = TextPrimary, fontSize = 13.sp,
                softWrap = true, textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        if (copyable) {
            IconButton(
                onClick = { copySensitive(context, value) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Default.ContentCopy, "کپی $label",
                    tint = Muted, modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun taskIcon(task: MaintenanceTask): ImageVector = when (task) {
    MaintenanceTask.PACKAGE_REFRESH -> Icons.Default.Sync
    MaintenanceTask.UPDATE -> Icons.Default.SystemUpdate
    MaintenanceTask.UPDATE_AND_UPGRADE -> Icons.Default.Upgrade
    MaintenanceTask.FULL_UPGRADE -> Icons.Default.RocketLaunch
    MaintenanceTask.APT_MIRROR -> Icons.Default.CompareArrows
    MaintenanceTask.APT_MIRROR_RESTORE -> Icons.Default.SettingsBackupRestore
    MaintenanceTask.AYENEH -> Icons.Default.TravelExplore
    MaintenanceTask.REBOOT -> Icons.Default.RestartAlt
    MaintenanceTask.CLEANUP -> Icons.Default.CleaningServices
    MaintenanceTask.BBR -> Icons.Default.Speed
    MaintenanceTask.SWAP -> Icons.Default.Memory
    MaintenanceTask.FAIL2BAN -> Icons.Default.Shield
    MaintenanceTask.UFW -> Icons.Default.Security
    MaintenanceTask.UFW_RULE_ALLOW -> Icons.Default.LockOpen
    MaintenanceTask.UFW_RULE_DENY -> Icons.Default.Block
    MaintenanceTask.UFW_RULE_DELETE -> Icons.Default.Delete
    MaintenanceTask.SSH_RATE_LIMIT -> Icons.Default.Speed
    MaintenanceTask.FAIL2BAN_RECIDIVE -> Icons.Default.History
    MaintenanceTask.FAIL2BAN_UNBAN -> Icons.Default.LockOpen
    MaintenanceTask.FAIL2BAN_IGNORE_IP -> Icons.Default.VerifiedUser
    MaintenanceTask.SSH_LOGIN_ALERT -> Icons.Default.NotificationsActive
    MaintenanceTask.SSH_LOGIN_ALERT_TEST -> Icons.Default.Send
    MaintenanceTask.SSH_HARDEN -> Icons.Default.Lock
    MaintenanceTask.UNATTENDED -> Icons.Default.AutoMode
    MaintenanceTask.TIME_SYNC -> Icons.Default.Schedule
    MaintenanceTask.JOURNAL -> Icons.Default.Article
    MaintenanceTask.DOCKER_CLEANUP -> Icons.Default.DeleteSweep
    MaintenanceTask.DNS_SHECAN, MaintenanceTask.DNS_403,
    MaintenanceTask.DNS_ELECTRO, MaintenanceTask.DNS_RADAR,
    MaintenanceTask.DNS_BOGZAR, MaintenanceTask.DNS_CLOUDFLARE,
    MaintenanceTask.DNS_GOOGLE, MaintenanceTask.DNS_QUAD9,
    MaintenanceTask.DNS_CUSTOM -> Icons.Default.Dns
    MaintenanceTask.DNS_SPEED_TEST -> Icons.Default.Speed
    MaintenanceTask.DNS_RESTORE -> Icons.Default.History
    MaintenanceTask.NET_PROFILE -> Icons.Default.Router
    MaintenanceTask.NOFILE_LIMIT -> Icons.Default.FolderOpen
    MaintenanceTask.ZRAM -> Icons.Default.Compress
    MaintenanceTask.SERVER_HEALTH_REPORT -> Icons.Default.MonitorHeart
    MaintenanceTask.DISK_ANALYSIS -> Icons.Default.PieChart
    MaintenanceTask.DEEP_CLEANUP -> Icons.Default.DeleteSweep
    MaintenanceTask.DOCKER_LOG_LIMIT -> Icons.Default.Article
    MaintenanceTask.CONNTRACK -> Icons.Default.Hub
    MaintenanceTask.MONITORING -> Icons.Default.Insights
    MaintenanceTask.TELEGRAM_ALERTS -> Icons.Default.NotificationsActive
    MaintenanceTask.TELEGRAM_ALERT_TEST -> Icons.Default.Send
    MaintenanceTask.EARLYOOM -> Icons.Default.Bolt
    MaintenanceTask.NETWORK_DIAGNOSTICS -> Icons.Default.NetworkCheck
    MaintenanceTask.RPS -> Icons.Default.AccountTree
    MaintenanceTask.MSS_CLAMP -> Icons.Default.AltRoute
    MaintenanceTask.QDISC_FQ_CODEL,
    MaintenanceTask.QDISC_CAKE -> Icons.Default.Queue
    MaintenanceTask.QDISC_RESTORE -> Icons.Default.History
}

/**
 * Services + logs as graphical controls. Listing and logs are read-only;
 * start/restart/stop always confirm first and SSH stop is hard-blocked
 * in the model so the user cannot cut this app's own access.
 */
@Composable
private fun ServicesLogsSection(
    server: ServerProfile,
    vault: CredentialVault,
    autoLoad: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {}
) {
    // Phase 2 (CR-01): service actions and log reads outlive the composition.
    val servicesKey = "services:" + server.id
    var services by rememberProcessState<List<ServiceUnit>?>("$servicesKey:list") { null }
    var loading by rememberProcessState("$servicesKey:loading") { false }
    var busyOperation by rememberProcessState<Pair<String, ServiceAction>?>("$servicesKey:busyOperation") { null }
    var logBusyUnit by rememberProcessState<String?>("$servicesKey:logBusyUnit") { null }
    val busyUnit = busyOperation?.first
    val busyAction = busyOperation?.second
    val actionsBusy = busyUnit != null || logBusyUnit != null
    var query by remember(server.id) { mutableStateOf("") }
    var filter by remember(server.id) { mutableStateOf("all") }
    var confirm by remember(server.id) { mutableStateOf<Pair<ServiceUnit, ServiceAction>?>(null) }
    var logTitle by rememberProcessState<String?>("$servicesKey:logTitle") { null }
    var logText by rememberProcessState("$servicesKey:logText") { "" }
    var logTarget by remember(server.id) { mutableStateOf<ServiceUnit?>(null) }
    var logFailed by rememberProcessState("$servicesKey:logFailed") { false }
    var actionSuccess by rememberProcessState<String?>("$servicesKey:actionSuccess") { null }
    var status by rememberProcessState<String?>("$servicesKey:status") { null }
    var failed by rememberProcessState("$servicesKey:failed") { false }
    val serviceButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = TextPrimary, disabledContentColor = Muted
    )
    val stopButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Danger, disabledContentColor = Muted
    )
    val ops = rememberOperationHost("services", server.id, OperationImpact.REVERSIBLE)
    val reads = rememberOperationHost("services-read", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = loading || actionsBusy) { /* consume while busy */ }
    LaunchedEffect(loading, actionsBusy) { onBusyChange(loading || actionsBusy) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun password(): String? = vault.get(server.id).also {
        if (it == null) { failed = true; status = "رمز این سرور روی گوشی پیدا نشد." }
    }

    fun load(preserveActionFeedback: Boolean = false) {
        if (!preserveActionFeedback) actionSuccess = null
        val pass = password() ?: return
        loading = true; failed = false
        reads.launch("load", "خواندن فهرست سرویس‌ها", foreground = false) {
            val result = JschSshClient().exec(server, pass, GraphicalActions.servicesCommand)
            loading = false
            result.fold(
                { r ->
                    if (r.exitCode != 0) {
                        failed = true
                        fail(error = "کد خروج ${r.exitCode}")
                        val detail = r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) }
                        status = "سرویس‌ها گرفته نشد (${PersianFormat.exitCode(r.exitCode)})" +
                            if (detail.isNotBlank()) ": ${PersianFormat.isolate(detail)}" else ""
                        return@fold
                    }
                    services = GraphicalActions.parseServices(r.stdout)
                    // D3: the list command exited 0 and was parsed.
                    succeed()
                    status = if (services.isNullOrEmpty()) {
                        "سرویسی پیدا نشد؛ شاید این سرور systemd ندارد."
                    } else null
                },
                { e ->
                    failed = true
                    status = "سرویس‌ها گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "فهرست سرویس‌ها گرفته نشد")
                }
            )
        }
    }

    LaunchedEffect(server.id) {
        if (autoLoad && services == null && !actionsBusy) load()
    }

    fun showLog(unit: ServiceUnit?, retry: Boolean = false) {
        logTarget = unit
        if (!retry) {
            logTitle = null
            logFailed = false
        }
        logText = ""
        actionSuccess = null
        fun reportFailure(message: String) {
            failed = true
            status = message
            logTitle = unit?.name ?: "لاگ کل سیستم"
            logText = message
            logFailed = true
        }
        val pass = password()
        if (pass == null) {
            logBusyUnit = null
            reportFailure(status ?: "رمز این سرور روی گوشی پیدا نشد.")
            return
        }
        logBusyUnit = unit?.name ?: "system"
        failed = false
        status = null
        reads.launch("log", "خواندن لاگ سرویس", foreground = false) {
            val result = JschSshClient().exec(server, pass, GraphicalActions.logCommand(unit?.name))
            logBusyUnit = null
            result.fold(
                { r ->
                    if (r.exitCode != 0) {
                        val detail = r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) }
                        reportFailure(
                            "لاگ گرفته نشد (${PersianFormat.exitCode(r.exitCode)})" +
                                if (detail.isNotBlank()) ": ${PersianFormat.isolate(detail)}" else ""
                        )
                        fail(error = "کد خروج ${r.exitCode}")
                        return@fold
                    }
                    logTitle = unit?.name ?: "لاگ کل سیستم"
                    logText = (r.stdout.ifBlank { r.stderr }).takeLast(16_000)
                        .ifBlank { "لاگی برای نمایش نیست." }
                    logFailed = false
                    succeed()
                },
                { e ->
                    val message = "لاگ گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    reportFailure(message)
                    fail(e.message ?: "لاگ سرویس گرفته نشد")
                }
            )
        }
    }

    fun act(unit: ServiceUnit, action: ServiceAction) {
        actionSuccess = null
        val pass = password() ?: return
        busyOperation = unit.name to action; failed = false
        status = PersianFormat.loading("${action.label} ${unit.name}…")
        val started = ops.launch("act", "${action.label} ${unit.name}") {
            val result = JschSshClient().exec(
                server, pass, GraphicalActions.actionCommand(unit.name, action)
            )
            busyOperation = null
            result.fold(
                { r ->
                    if (r.exitCode == 0) {
                        actionSuccess = "${action.label} ${PersianFormat.isolate(unit.name)} انجام شد."
                        // D3: the service command exited 0.
                        succeed()
                        status = null
                        load(preserveActionFeedback = true)
                    } else {
                        failed = true
                        status = "انجام نشد (کد خروج ${PersianFormat.digits(r.exitCode)}): " +
                            PersianFormat.isolate(r.stderr.trim().take(300).ifBlank { r.stdout.trim().take(300) })
                        fail(error = "کد خروج ${r.exitCode}")
                    }
                },
                { e ->
                    failed = true
                    status = "انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "عملیات سرویس انجام نشد")
                }
            )
        }
        blockedByServerLock(started)?.let { message ->
            busyOperation = null
            failed = true
            status = message
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Apps, null, tint = Accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("روشن، خاموش و ری‌استارت سرویس‌ها با دکمه؛ بدون دستور.", color = Muted, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { load() }, enabled = !loading && !actionsBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk,
                        disabledContainerColor = Raised, disabledContentColor = Muted
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (services == null) "نمایش سرویس‌ها" else "تازه‌سازی سرویس‌ها", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showLog(null) }, enabled = !loading && !actionsBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = serviceButtonColors
                ) {
                    if (logBusyUnit == "system") {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Article, null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("لاگ کل سیستم", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
            }
            if (logBusyUnit != null) {
                Text(
                    PersianFormat.loading("در حال گرفتن لاگ…"),
                    color = LivingMuted, fontSize = 12.sp
                )
            }
            actionSuccess?.let { Text(it, color = TermText, fontSize = 12.sp) }
            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }

            services?.let { all ->
                val failedCount = all.count { it.isFailed }
                val runningCount = all.count { it.isRunning }
                Text(
                    PersianFormat.mixed("${PersianFormat.digits(all.size)} سرویس · ${PersianFormat.digits(runningCount)} در حال اجرا"),
                    color = if (failedCount > 0) Warn else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("جستجوی سرویس") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو", tint = Muted)
                            }
                        }
                    }
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("all" to "همه", "running" to "در حال اجرا", "failed" to "خراب", "stopped" to "متوقف")
                        .forEach { (id, label) ->
                            FilterChip(
                                selected = filter == id, onClick = { filter = id },
                                label = { Text(label, fontSize = 12.sp) }, colors = chipColors()
                            )
                        }
                }
                val visible = all.filter { unit ->
                    (query.isBlank() || unit.name.contains(query, true) ||
                        unit.description.contains(query, true)) &&
                        when (filter) {
                            "running" -> unit.isRunning
                            "failed" -> unit.isFailed
                            "stopped" -> !unit.isRunning && !unit.isFailed
                            else -> true
                        }
                }
                if (visible.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (all.isEmpty()) "سرویسی برای نمایش نیست."
                            else if (query.isNotBlank()) "سرویسی با این جستجو و فیلتر پیدا نشد."
                            else "سرویسی با این فیلتر نیست.",
                            color = Muted, fontSize = 12.sp
                        )
                        if (all.isNotEmpty() && (query.isNotBlank() || filter != "all")) {
                            TextButton(onClick = { query = ""; filter = "all" }) {
                                Text("نمایش همهٔ سرویس‌ها", color = Accent)
                            }
                        }
                    }
                }
                visible.take(40).forEach { unit ->
                    val color = when {
                        unit.isFailed -> Danger
                        unit.isRunning -> Accent
                        else -> Faint
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised)
                            .border(1.dp, LineSoft, RoundedCornerShape(12.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    PersianFormat.isolate(unit.name), color = TextPrimary,
                                    fontSize = 13.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold, fontFamily = Mono,
                                    softWrap = true
                                )
                                if (unit.description.isNotBlank()) {
                                    Text(
                                        PersianFormat.mixed(unit.description),
                                        color = Faint, fontSize = 12.sp,
                                        lineHeight = 16.sp, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            PanelBadge(unit.stateLabel, color)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val unitAction = if (busyUnit == unit.name) busyAction else null
                            val actionPadding = PaddingValues(horizontal = 4.dp)
                            val stopBlocked = GraphicalActions.isHardBlocked(unit.name, ServiceAction.STOP)
                            val startContentColor = if (actionsBusy) Muted else Accent
                            val stopContentColor = if (actionsBusy || stopBlocked) Muted else Danger
                            if (!unit.isRunning) {
                                OutlinedButton(
                                    onClick = { confirm = unit to ServiceAction.START },
                                    enabled = !actionsBusy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = actionPadding, colors = serviceButtonColors
                                ) {
                                    if (unitAction == ServiceAction.START) {
                                        CircularProgressIndicator(Modifier.size(15.dp), color = startContentColor, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.PlayArrow, "روشن کردن", tint = startContentColor, modifier = Modifier.size(18.dp))
                                    }
                                    Text("روشن", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { confirm = unit to ServiceAction.RESTART },
                                enabled = !actionsBusy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = actionPadding, colors = serviceButtonColors
                            ) {
                                if (unitAction == ServiceAction.RESTART) {
                                    CircularProgressIndicator(Modifier.size(15.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.RestartAlt, "ری‌استارت", tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                                }
                                Text("ری‌استارت", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (unit.isRunning) {
                                OutlinedButton(
                                    onClick = { confirm = unit to ServiceAction.STOP },
                                    enabled = !actionsBusy && !stopBlocked,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = actionPadding, colors = stopButtonColors
                                ) {
                                    if (unitAction == ServiceAction.STOP) {
                                        CircularProgressIndicator(Modifier.size(15.dp), color = stopContentColor, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Stop, "خاموش کردن", tint = stopContentColor, modifier = Modifier.size(18.dp))
                                    }
                                    Text("خاموش", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { showLog(unit) }, enabled = !actionsBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = actionPadding,
                                colors = serviceButtonColors
                            ) {
                                if (logBusyUnit == unit.name) {
                                    CircularProgressIndicator(Modifier.size(15.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Article, "لاگ", tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                                }
                                Text("لاگ", color = LocalContentColor.current, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (unit.isRunning) {
                            GraphicalActions.protectedReason(unit.name, ServiceAction.STOP)?.let { reason ->
                                Text(reason, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }
                if (visible.size > 40) {
                    Text(
                        PersianFormat.mixed("۴۰ سرویس اول نشان داده شد؛ برای بقیه جستجو کن."),
                        color = Faint, fontSize = 12.sp
                    )
                }
            }

        }
    }

    fun closeLog() {
        if (logBusyUnit != null) return
        logTitle = null
        logText = ""
        logFailed = false
        logTarget = null
    }

    logTitle?.let { title ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = TermText,
            onDismissRequest = { closeLog() },
            title = {
                Text(
                    PersianFormat.mixed("لاگ: $title"),
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                when {
                    logBusyUnit != null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = LivingBright, strokeWidth = 2.dp)
                        Text(PersianFormat.loading("در حال گرفتن لاگ…"), color = LivingMuted, fontSize = 12.sp)
                    }
                    logFailed -> Text(
                        logText, color = Danger, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    else -> CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            logText, color = TermText, fontSize = 11.sp, fontFamily = Mono, lineHeight = 16.sp,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                                .clip(AppCardShape).background(TermBg)
                                .border(1.dp, LineSoft, AppCardShape)
                                .verticalScroll(rememberScrollState()).padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                if (logFailed) {
                    TextButton(onClick = { showLog(logTarget, retry = true) }, enabled = logBusyUnit == null) {
                        Text("تلاش دوباره", color = if (logBusyUnit == null) Accent else Muted, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(onClick = { closeLog() }) { Text("بستن لاگ", color = Accent) }
                }
            },
            dismissButton = if (logFailed) {
                {
                    TextButton(onClick = { closeLog() }, enabled = logBusyUnit == null) {
                        Text("بستن لاگ", color = if (logBusyUnit == null) Muted else Faint)
                    }
                }
            } else null
        )
    }

    confirm?.let { (unit, action) ->
        val warning = GraphicalActions.protectedReason(unit.name, action)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirm = null },
            title = { Text("${action.label} سرویس", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "${unit.name} ${action.label} شود؟" +
                            (warning?.let { "\n\n⚠ $it" } ?: "") +
                            if (action == ServiceAction.STOP) "\n\nتا وقتی دوباره روشنش نکنی، کارش متوقف می‌ماند." else ""
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirm = null; act(unit, action) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == ServiceAction.STOP) Danger else Accent,
                        contentColor = if (action == ServiceAction.STOP) Bg else AccentInk
                    )
                ) { Text("انجام بده", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirm = null }) { Text("لغو", color = TextPrimary) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FileManagerScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onBackHome: () -> Unit
) {
    val context = LocalContext.current
    // Phase 2 (CR-01): listing, mutation and transfer families are separate so
    // a refresh is never blocked by a transfer, and every launch survives an
    // Activity rebuild instead of dying with the composition.
    val reads = rememberOperationHost("files-read", server.id, OperationImpact.READ_ONLY)
    val mutations = rememberOperationHost("files-op", server.id, OperationImpact.DESTRUCTIVE)
    val transfers = rememberOperationHost("files-transfer", server.id, OperationImpact.DESTRUCTIVE)
    val filesKey = "files:" + server.id
    var path by rememberSaveable(server.id) { mutableStateOf("~") }
    var listing by rememberProcessState<RemoteListing?>("$filesKey:listing") { null }
    var loading by rememberProcessState("$filesKey:loading") { false }
    var busyLabel by rememberProcessState<String?>("$filesKey:busyLabel") { null }
    var status by rememberProcessState<String?>("$filesKey:status") { null }
    var failed by rememberProcessState("$filesKey:failed") { false }
    var loadFailure by rememberProcessState<Pair<String, String>?>("$filesKey:loadFailure") { null }
    var selected by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var clipboardPath by rememberProcessState<String?>("$filesKey:clipPath") { null }
    var clipboardName by rememberProcessState<String?>("$filesKey:clipName") { null }
    var clipboardMove by rememberProcessState("$filesKey:clipMove") { false }
    var search by remember(server.id) { mutableStateOf("") }
    var sortMode by remember(server.id) { mutableStateOf("name") }
    var showHidden by remember(server.id) { mutableStateOf(true) }
    var renderLimit by remember(server.id, path, search, sortMode, showHidden) {
        mutableStateOf(200)
    }
    var showMkdir by remember(server.id) { mutableStateOf(false) }
    var newFolderName by remember(server.id) { mutableStateOf("") }
    var renameEntry by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var renameText by remember(server.id) { mutableStateOf("") }
    var deleteEntry by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var properties by rememberProcessState<RemoteProperties?>("$filesKey:properties") { null }
    var propertiesLoading by rememberProcessState("$filesKey:propertiesLoading") { false }
    var pasteConflict by remember(server.id) { mutableStateOf(false) }
    var pendingDownload by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var pendingUploadUri by remember(server.id) { mutableStateOf<android.net.Uri?>(null) }
    var pendingUploadName by remember(server.id) { mutableStateOf<String?>(null) }
    var pendingUploadSize by remember(server.id) { mutableStateOf<Long?>(null) }
    var uploadConflict by remember(server.id) { mutableStateOf(false) }
    var transferLabel by rememberProcessState<String?>("$filesKey:transferLabel") { null }
    var transferDone by rememberProcessState("$filesKey:transferDone") { 0L }
    var transferTotal by rememberProcessState<Long?>("$filesKey:transferTotal") { null }
    // Read from the transfer's IO thread and from the notification action,
    // so it must be process state, not composition state.
    var cancelTransfer by rememberProcessState("$filesKey:cancelTransfer") { false }
    val busy = loading || busyLabel != null || transferLabel != null || propertiesLoading

    fun password(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    fun load(target: String, preserveStatus: Boolean = false) {
        loadFailure = null
        val pass = password() ?: return
        loading = true
        selected = null
        if (!preserveStatus) {
            failed = false
            status = null
        }
        reads.launch("load", "باز کردن پوشه", foreground = false) {
            val direct = JschSshClient().exec(
                server, pass, FileManager.listCommand(target, useSudo = false)
            )
            var parsed = direct.getOrNull()
                ?.takeIf { it.exitCode == 0 }
                ?.let { FileManager.parseListing(it.stdout, privileged = false) }
            var lastError = direct.exceptionOrNull()?.message
                ?: direct.getOrNull()?.stderr?.trim()
            if (parsed == null) {
                val privileged = JschSshClient().exec(
                    server, pass, FileManager.listCommand(target, useSudo = true)
                )
                parsed = privileged.getOrNull()
                    ?.takeIf { it.exitCode == 0 }
                    ?.let { FileManager.parseListing(it.stdout, privileged = true) }
                if (parsed == null) {
                    lastError = privileged.exceptionOrNull()?.message
                        ?: privileged.getOrNull()?.stderr?.trim()
                        ?: lastError
                }
            }
            loading = false
            if (parsed != null) {
                val previousPath = listing?.path
                if (previousPath != null &&
                    FileManager.normalizePath(previousPath) != FileManager.normalizePath(parsed.path)
                ) search = ""
                listing = parsed
                path = parsed.path
                // D3: the directory listing was really read.
                succeed()
                if (!preserveStatus) status = null
            } else {
                val message = "پوشه باز نشد؛ شاید وجود ندارد یا اجازهٔ خواندنش را نداری." +
                    " مسیر: ${PersianFormat.isolate(target)}" +
                    (lastError?.takeIf { it.isNotBlank() }
                        ?.let { " جزئیات: ${PersianFormat.isolate(it.take(240))}" } ?: "")
                failed = true
                status = message
                loadFailure = target to message
                fail(lastError ?: "پوشه باز نشد")
            }
        }
    }

    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): a rebuild must not reset the status of a running
        // transfer; the listing itself is process-scoped.
        if (transferLabel == null && busyLabel == null) load(path)
    }

    fun entryPath(entry: RemoteEntry): String =
        FileManager.joinExistingPath(listing?.path ?: path, entry.name)
            ?: ((listing?.path ?: path).trimEnd('/') + "/" + entry.name)

    fun useSudoForWrite(): Boolean {
        val current = listing ?: return false
        return current.privileged ||
            (!current.currentWritable && current.sudoAvailable)
    }

    fun runOperation(
        label: String,
        command: String,
        success: String,
        timeoutMs: Long = 30_000,
        onSuccess: () -> Unit = {}
    ) {
        val pass = password() ?: return
        busyLabel = label
        failed = false
        status = PersianFormat.loading("$label…")
        val started = mutations.launch("op", label) {
            val result = JschSshClient().exec(server, pass, command, timeoutMs)
            busyLabel = null
            result.fold(
                { r ->
                    if (r.exitCode == 0) {
                        failed = false
                        status = success
                        // D3: the operation command itself exited 0.
                        succeed()
                        onSuccess()
                        load(listing?.path ?: path, preserveStatus = true)
                    } else {
                        failed = true
                        fail(error = "کد خروج ${r.exitCode}")
                        status = when (r.exitCode) {
                            17 -> "انجام نشد؛ فایل یا پوشه‌ای با همین نام از قبل هست."
                            18 -> "انجام نشد؛ پوشه را نمی‌شود داخل خودش کپی یا جابه‌جا کرد."
                            19 -> "انجام نشد؛ مقصد همان جای فعلی است."
                            20 -> "انجام نشد؛ فایل یا پوشه پیدا نشد."
                            else -> "انجام نشد (کد خروج ${PersianFormat.digits(r.exitCode)}): " +
                                PersianFormat.isolate(
                                    r.stderr.trim().take(300)
                                        .ifBlank { r.stdout.trim().take(300) }
                                )
                        }
                    }
                },
                { e ->
                    failed = true
                    fail(e.message ?: "انجام نشد")
                    status = "انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                }
            )
        }
        blockedByServerLock(started)?.let { message ->
            busyLabel = null
            failed = true
            status = message
        }
    }

    fun paste(conflict: FileConflictMode) {
        val source = clipboardPath ?: return
        val name = clipboardName ?: return
        val destination = listing?.path ?: path
        val sameDirectory = FileManager.parentPath(source) == destination
        if (clipboardMove && sameDirectory) {
            status = "این مورد همین‌جاست؛ جابه‌جایی لازم نیست."
            clipboardPath = null
            clipboardName = null
            return
        }
        val mode = if (!clipboardMove && sameDirectory) {
            FileConflictMode.KEEP_BOTH
        } else conflict
        runOperation(
            if (clipboardMove) "جابه‌جایی $name" else "کپی $name",
            FileManager.copyMoveCommand(
                source, destination, clipboardMove, mode, useSudoForWrite()
            ),
            if (clipboardMove) "«$name» جابه‌جا شد." else "«$name» کپی شد.",
            timeoutMs = 15 * 60_000,
            onSuccess = {
                if (clipboardMove) {
                    clipboardPath = null
                    clipboardName = null
                }
            }
        )
    }

    fun requestPaste() {
        val name = clipboardName ?: return
        val source = clipboardPath ?: return
        val destination = listing?.path ?: path
        val sameDirectory = FileManager.parentPath(source) == destination
        if (!sameDirectory && listing?.entries?.any { it.name == name } == true) {
            pasteConflict = true
        } else {
            paste(FileConflictMode.FAIL)
        }
    }

    fun showProperties(entry: RemoteEntry) {
        val pass = password() ?: return
        selected = null
        propertiesLoading = true
        failed = false
        reads.launch("properties", "خواندن مشخصات فایل", foreground = false) {
            val target = entryPath(entry)
            var result = JschSshClient().exec(
                server, pass, FileManager.propertiesCommand(target, useSudo = false)
            )
            var parsed = result.getOrNull()
                ?.takeIf { it.exitCode == 0 }
                ?.let { FileManager.parseProperties(it.stdout) }
            if (parsed == null && listing?.sudoAvailable == true) {
                result = JschSshClient().exec(
                    server, pass, FileManager.propertiesCommand(target, useSudo = true)
                )
                parsed = result.getOrNull()
                    ?.takeIf { it.exitCode == 0 }
                    ?.let { FileManager.parseProperties(it.stdout) }
            }
            propertiesLoading = false
            if (parsed != null) {
                properties = parsed
                // D3: metadata was read successfully.
                succeed()
            } else {
                failed = true
                status = "مشخصات گرفته نشد؛ فایل شاید حذف شده یا اجازه‌اش را نداری."
                fail("مشخصات فایل خوانده نشد")
            }
        }
    }

    fun download(entry: RemoteEntry, uri: android.net.Uri) {
        val pass = password() ?: return
        val source = entryPath(entry)
        val useChunk = listing?.privileged == true ||
            (!entry.readable && listing?.sudoAvailable == true)
        cancelTransfer = false
        transferLabel = "دانلود ${entry.name}"
        transferDone = 0L
        transferTotal = entry.sizeBytes
        failed = false
        status = null
        // Phase 2 (transfer correctness): a download is written to a private
        // cache file first, the byte count is verified, and only then is it
        // copied into the document the user picked. A failed or cancelled
        // download never leaves a truncated file under the final name — the
        // half-written destination document is deleted instead.
        val temp = java.io.File(context.cacheDir, "mrm-download-" + UUID.randomUUID().toString())
        fun abortDownload(message: String) {
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = message
            runCatching {
                android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
        val start = transfers.launch(
            "download:" + entry.name,
            "دانلود ${entry.name}",
            onCancelled = { abortDownload("دانلود لغو شد؛ فایل ناقص روی گوشی ذخیره نشد.") }
        ) {
            val session = this
            var thrown: Throwable? = null
            try {
                val written = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    temp.outputStream().use { output ->
                        if (useChunk) {
                            var written = 0L
                            val chunks = if (entry.sizeBytes == 0L) 0 else
                                ((entry.sizeBytes + FileManager.DOWNLOAD_CHUNK_BYTES - 1) /
                                    FileManager.DOWNLOAD_CHUNK_BYTES).toInt()
                            for (index in 0 until chunks) {
                                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
                                val result = JschSshClient().exec(
                                    server, pass,
                                    FileManager.downloadChunkCommand(source, index, useSudo = true)
                                ).getOrThrow()
                                check(result.exitCode == 0) { "خواندن فایل از سرور ناموفق بود" }
                                val bytes = android.util.Base64.decode(
                                    result.stdout.trim(), android.util.Base64.DEFAULT
                                )
                                output.write(bytes)
                                written += bytes.size
                                transferDone = written
                            }
                            written
                        } else {
                            JschSshClient().downloadFile(
                                server, pass, source, output,
                                onProgress = { transferDone = it },
                                isCancelled = { cancelTransfer || session.isCancelled }
                            ).getOrThrow()
                        }
                    } ?: error("فایل موقت روی گوشی ساخته نشد")
                }
                if (entry.kind != RemoteEntryKind.SYMLINK && written != entry.sizeBytes) {
                    error("حجم دانلود کامل نیست؛ فایل روی سرور شاید هم‌زمان تغییر کرده باشد")
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        temp.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("فایل مقصد روی گوشی باز نشد")
                }
            } catch (cancelled: CancellationException) {
                // A cancellation is never shown as a finished download.
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                temp.delete()
            }
            val failure = thrown
            val wasCancelled = cancelTransfer || session.isCancelled
            transferLabel = null
            cancelTransfer = false
            if (failure == null) {
                failed = false
                status = "«${entry.name}» دانلود شد (${PersianFormat.bytes(entry.sizeBytes)})."
                // D3: size verified and the copy into the picked document done.
                succeed()
            } else if (wasCancelled) {
                // D2/D3: a real cancel is CANCELLED, not a failure.
                finishAs(OperationPhase.CANCELLED, detail = "انتقال لغو شد")
                abortDownload("دانلود لغو شد؛ فایل ناقص روی گوشی ذخیره نشد.")
            } else {
                fail(failure.message ?: "دانلود کامل نشد")
                abortDownload(
                    "دانلود کامل نشد: " +
                        PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                )
            }
        }
        if (start !is OperationStart.Started) {
            temp.delete()
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val entry = pendingDownload
        pendingDownload = null
        if (uri != null && entry != null) download(entry, uri)
    }

    fun upload(uri: android.net.Uri, name: String, size: Long?, conflict: FileConflictMode) {
        val pass = password() ?: return
        val destination = listing?.path ?: path
        val useSudo = useSudoForWrite()
        if (useSudo && size != null && size > FileManager.MAX_PRIVILEGED_UPLOAD_BYTES) {
            failed = true
            status = "این پوشه فقط با sudo قابل نوشتن است و آپلود چنین فایل بزرگی از این مسیر امن نیست؛ اول پوشهٔ قابل نوشتن انتخاب کن."
            return
        }
        val tempName = ".mrm-upload-${UUID.randomUUID()}"
        val tempPath = FileManager.joinPath(destination, tempName) ?: return
        cancelTransfer = false
        transferLabel = "آپلود $name"
        transferDone = 0L
        transferTotal = size
        failed = false
        status = null
        val start = transfers.launch(
            "upload",
            "آپلود $name",
            onCancelled = {
                transferLabel = null
                cancelTransfer = false
                failed = true
                // D4: the confirmed-cleanup claim only belongs to the failure
                // path, which knows tempRemoved; a cancel may leave the temp file.
                status = "آپلود لغو شد؛ نسخهٔ ناقص ساخته نشد. اگر فایل موقت روی سرور مانده باشد، از مدیر فایل پاکش کن."
            }
        ) {
            val session = this
            var uploadedBytes = 0L
            var finalized = false
            var tempRemoved = false
            var thrown: Throwable? = null
            try {
                uploadedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        if (useSudo) {
                            var total = 0L
                            var first = true
                            val readBuffer = ByteArray(FileManager.UPLOAD_CHUNK_BYTES)
                            var reading = true
                            while (reading) {
                                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
                                var filled = 0
                                while (filled < readBuffer.size) {
                                    val read = input.read(
                                        readBuffer, filled, readBuffer.size - filled
                                    )
                                    if (read < 0) break
                                    filled += read
                                }
                                if (filled == 0) {
                                    if (first) {
                                        val result = JschSshClient().exec(
                                            server, pass,
                                            FileManager.uploadChunkCommand(
                                                tempPath, "", true, true
                                            )
                                        ).getOrThrow()
                                        check(result.exitCode == 0) {
                                            "ساخت فایل موقت روی سرور ناموفق بود"
                                        }
                                    }
                                    reading = false
                                    break
                                }
                                check(
                                    total + filled <=
                                        FileManager.MAX_PRIVILEGED_UPLOAD_BYTES
                                ) {
                                    "فایل برای آپلود با sudo بیش از حد بزرگ است"
                                }
                                val chunk = android.util.Base64.encodeToString(
                                    readBuffer.copyOf(filled),
                                    android.util.Base64.NO_WRAP
                                )
                                val result = JschSshClient().exec(
                                    server, pass,
                                    FileManager.uploadChunkCommand(
                                        tempPath, chunk, first, true
                                    )
                                ).getOrThrow()
                                check(result.exitCode == 0) {
                                    "نوشتن فایل روی سرور ناموفق بود"
                                }
                                first = false
                                total += filled
                                transferDone = total
                                if (filled < readBuffer.size) reading = false
                            }
                            total
                        } else {
                            JschSshClient().uploadFile(
                                server, pass, tempPath, input,
                                onProgress = { transferDone = it },
                                isCancelled = { cancelTransfer || session.isCancelled }
                            ).getOrThrow()
                        }
                    } ?: error("فایل روی گوشی خوانده نشد")
                }
                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
                check(uploadedBytes > 0L) { "فایلی برای آپلود خوانده نشد" }
                // Phase 2: the staged byte count is verified before the temp
                // file is renamed, so a short transfer can never become a
                // truncated file under the final name.
                val staged = JschSshClient().exec(
                    server, pass, FileManager.tempSizeCommand(tempPath, useSudo)
                ).getOrThrow()
                val remoteSize = parseSizeLine(staged.stdout)
                check(remoteSize != null && remoteSize == uploadedBytes) {
                    "حجم فایل روی سرور با فایل اصلی یکی نیست؛ نسخهٔ ناقص ساخته نشد"
                }
                val finalizedResult = JschSshClient().exec(
                    server, pass,
                    FileManager.finalizeUploadCommand(tempPath, destination, name, conflict, useSudo)
                ).getOrThrow()
                check(finalizedResult.exitCode == 0) {
                    if (finalizedResult.exitCode == 17) {
                        "فایلی با همین نام از قبل هست"
                    } else {
                        "قرار دادن فایل در پوشهٔ مقصد ناموفق بود"
                    }
                }
                finalized = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                if (finalized) {
                    tempRemoved = true
                } else {
                    // Also runs when cancelled, so a half-written temp file is
                    // never stranded on the server.
                    withContext(NonCancellable) {
                        // exec already returns Result<SshResult>: unwrap the
                        // runCatching layer and the Result layer separately,
                        // otherwise the inner Result has no exitCode.
                        tempRemoved = runCatching {
                            JschSshClient().exec(
                                server, pass, FileManager.removeTempCommand(tempPath, useSudo)
                            )
                        }.getOrNull()?.getOrNull()?.exitCode == 0
                    }
                }
            }
            val failure = thrown
            val wasCancelled = cancelTransfer || session.isCancelled
            transferLabel = null
            cancelTransfer = false
            if (failure == null) {
                failed = false
                status = "«$name» آپلود شد."
                // D3: staged size verified on the server and the atomic rename
                // succeeded.
                succeed()
                load(destination, preserveStatus = true)
            } else {
                failed = true
                if (wasCancelled) {
                    // D2/D3: a real cancel is CANCELLED, not a failure.
                    finishAs(OperationPhase.CANCELLED, detail = "انتقال لغو شد")
                } else {
                    fail(failure.message ?: "آپلود کامل نشد")
                }
                status = when {
                    wasCancelled && tempRemoved ->
                        "آپلود لغو شد و فایل موقت از سرور پاک شد."
                    wasCancelled ->
                        "آپلود لغو شد؛ فایل موقت روی سرور ماند و باید دستی پاک شود."
                    else -> "آپلود کامل نشد: " +
                        PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                }
            }
        }
        if (start !is OperationStart.Started) {
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        var displayName: String? = null
        var displaySize: Long? = null
        context.contentResolver.query(
            uri,
            arrayOf(
                android.provider.OpenableColumns.DISPLAY_NAME,
                android.provider.OpenableColumns.SIZE
            ),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                displayName = cursor.getString(0)
                if (!cursor.isNull(1)) displaySize = cursor.getLong(1)
            }
        }
        val name = displayName?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "uploaded-file"
        val validation = FileManager.validateName(name)
        if (validation != null) {
            failed = true
            status = "نام فایل برای سرور معتبر نیست: $validation"
            return@rememberLauncherForActivityResult
        }
        pendingUploadUri = uri
        pendingUploadName = name
        pendingUploadSize = displaySize
        if (listing?.entries?.any { it.name == name } == true) {
            uploadConflict = true
        } else {
            upload(uri, name, displaySize, FileConflictMode.FAIL)
            pendingUploadUri = null
            pendingUploadName = null
            pendingUploadSize = null
        }
    }

    BackHandler(enabled = selected != null || busy) {
        if (selected != null && !busy) selected = null
    }
    val parentForBack = listing?.path?.let { FileManager.parentPath(it) }
    BackHandler(enabled = selected == null && !busy && listing != null) {
        if (parentForBack != null) load(parentForBack) else onBackHome()
    }

    val currentListing = listing
    val retryLoadTarget = loadFailure?.takeIf { failed && status == it.second }?.first
    val visibleEntries = remember(currentListing, search, sortMode, showHidden) {
        val filtered = currentListing?.entries.orEmpty().filter { entry ->
            (showHidden || !entry.name.startsWith(".")) &&
                (search.isBlank() || entry.name.contains(search, ignoreCase = true))
        }
        when (sortMode) {
            "size" -> filtered.sortedWith(
                compareBy<RemoteEntry> { if (it.isDirectory) 0 else 1 }
                    .thenByDescending { it.sizeBytes }
            )
            "date" -> filtered.sortedWith(
                compareBy<RemoteEntry> { if (it.isDirectory) 0 else 1 }
                    .thenByDescending { it.modifiedEpochSeconds }
            )
            else -> filtered
        }
    }
    val renderedEntries = visibleEntries.take(renderLimit)
    val folders = renderedEntries.filter { it.isDirectory }
    val files = renderedEntries.filterNot { it.isDirectory }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(
                    start = MrmSpacing.Md, end = MrmSpacing.Md,
                    top = MrmSpacing.Xs, bottom = 176.dp
                ),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            FilesHeader(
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
                }
            )

            FileDiskBar(
                diskPercent = currentListing?.diskPercent,
                diskLabel = currentListing?.let { current ->
                    if (current.diskAvailableKb != null) {
                        "فضای آزاد: " +
                            PersianFormat.kibibytes(current.diskAvailableKb)
                    } else {
                        null
                    }
                }
            )

            FileSearchBar(
                value = search,
                onValueChange = { search = it },
                enabled = !busy
            )
            FileSortRow(
                sortMode = sortMode,
                onSort = { sortMode = it },
                showHidden = showHidden,
                onToggleHidden = { showHidden = !showHidden },
                enabled = !busy
            )

            val crumbs = FileManager.breadcrumbs(
                currentListing?.path ?: path,
                currentListing?.homePath ?: "~"
            )
            FileBreadcrumb(
                countLabel = currentListing?.let {
                    val folderCount = visibleEntries.count { entry ->
                        entry.isDirectory
                    }
                    val fileCount = visibleEntries.size - folderCount
                    "${PersianFormat.digits(folderCount)} پوشه · " +
                        "${PersianFormat.digits(fileCount)} فایل"
                },
                crumbs = crumbs,
                showRoot = crumbs.none { it.second == "/" },
                canGoBack = parentForBack != null,
                enabled = !busy,
                onCrumb = { load(it) },
                onRoot = { load("/") },
                onBack = { parentForBack?.let { load(it) } }
            )

            if (clipboardPath != null) {
                FileClipboardBar(
                    name = clipboardName.orEmpty(),
                    move = clipboardMove,
                    enabled = !busy,
                    onPaste = { requestPaste() },
                    onCancel = {
                        clipboardPath = null
                        clipboardName = null
                    }
                )
            }

            transferLabel?.let { label ->
                FileTransferCard(
                    label = label,
                    doneBytes = transferDone,
                    totalBytes = transferTotal,
                    onCancel = {
                        // D2: same mechanism as the notification action — the
                        // cooperative flag stops the blocking JSch loop at once,
                        // and OperationCenter.cancel really cancels the job and
                        // records CANCELLED instead of a late success.
                        cancelTransfer = true
                        transfers.cancelRunning()
                    }
                )
            }

            status?.let { message ->
                if (failed && retryLoadTarget != null && currentListing == null) {
                    ErrorState(
                        title = "پوشه باز نشد",
                        message = message,
                        onRetry = { load(retryLoadTarget) }
                    )
                } else {
                    PremiumCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                            Text(
                                message,
                                color = if (failed) MrmColors.Error
                                else MrmColors.Success,
                                style = MaterialTheme.typography.bodyMedium,
                                softWrap = true
                            )
                            retryLoadTarget?.let { target ->
                                TextButton(
                                    onClick = { load(target) },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        "تلاش دوباره",
                                        color = MrmColors.Primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (propertiesLoading) {
                LoadingState(PersianFormat.loading("در حال گرفتن مشخصات…"))
            }
            if (loading && currentListing != null) {
                PremiumCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                        LoadingState(
                            PersianFormat.loading("در حال تازه‌سازی فهرست…")
                        )
                        Text(
                            "فهرست قبلی تا پایان بررسی نمایش داده می‌شود.",
                            color = MrmColors.SecondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = true
                        )
                    }
                }
            }

            when {
                loading && currentListing == null -> {
                    LoadingState(PersianFormat.loading("در حال باز کردن پوشه…"))
                }
                currentListing == null -> {
                    FilesEmptyState(
                        title = "فایل‌ها هنوز باز نشده‌اند",
                        message = "پوشهٔ خانه را باز کن تا فایل‌های سرور دیده شوند.",
                        actionText = if (retryLoadTarget != "~") {
                            "باز کردن پوشهٔ خانه"
                        } else {
                            null
                        },
                        onAction = if (retryLoadTarget != "~") {
                            { load("~") }
                        } else {
                            null
                        }
                    )
                }
                visibleEntries.isEmpty() -> {
                    val hiddenOnly = search.isBlank() && !showHidden &&
                        currentListing.entries.isNotEmpty() &&
                        currentListing.entries.all { it.name.startsWith(".") }
                    FilesEmptyState(
                        title = when {
                            search.isNotBlank() -> "چیزی با این جستجو پیدا نشد"
                            hiddenOnly -> "فقط فایل‌های مخفی در فهرست فعلی هستند"
                            else -> "این پوشه خالی است"
                        },
                        message = when {
                            search.isNotBlank() ->
                                "نام دیگری را جستجو کن یا جستجو را پاک کن."
                            hiddenOnly ->
                                "برای دیدنشان نمایش فایل‌های مخفی را روشن کن."
                            else ->
                                "با «ایجاد جدید» پوشه بساز یا فایل آپلود کن."
                        },
                        actionText = when {
                            search.isNotEmpty() -> "پاک کردن جستجو"
                            hiddenOnly -> "نمایش فایل‌های مخفی"
                            else -> null
                        },
                        onAction = when {
                            search.isNotEmpty() -> ({ search = "" })
                            hiddenOnly -> ({ showHidden = true })
                            else -> null
                        }
                    )
                }
                else -> {
                    if (folders.isNotEmpty()) {
                        FilesSectionHeader("پوشه‌ها")
                        folders.forEach { entry ->
                            FileEntryCard(
                                entry = entry,
                                selected = selected?.name == entry.name &&
                                    selected?.kind == entry.kind,
                                enabled = !busy,
                                onClick = { load(entryPath(entry)) },
                                onLongClick = { selected = entry },
                                onMenu = { selected = entry }
                            )
                        }
                    }
                    if (files.isNotEmpty()) {
                        FilesSectionHeader("فایل‌ها")
                        files.forEach { entry ->
                            FileEntryCard(
                                entry = entry,
                                selected = selected?.name == entry.name &&
                                    selected?.kind == entry.kind,
                                enabled = !busy,
                                onClick = {
                                    if (entry.kind == RemoteEntryKind.SYMLINK) {
                                        load(entryPath(entry))
                                    } else {
                                        selected = entry
                                    }
                                },
                                onLongClick = { selected = entry },
                                onMenu = { selected = entry }
                            )
                        }
                    }
                    if (visibleEntries.size > renderedEntries.size) {
                        SecondaryButton(
                            text = "نمایش بیشتر (${PersianFormat.digits(renderedEntries.size)} از ${PersianFormat.digits(visibleEntries.size)})",
                            onClick = { renderLimit += 200 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (currentListing.truncated) {
                        Text(
                            "فقط ${PersianFormat.digits(FileManager.MAX_ENTRIES)} مورد اول گرفته شد؛ جستجو هم فقط روی همین‌هاست. برای بقیه وارد زیرپوشه شو.",
                            color = MrmColors.Warning,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = true
                        )
                    }
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(
                    start = MrmSpacing.Md, end = MrmSpacing.Md,
                    bottom = MrmSpacing.Sm
                )
        ) {
            val entry = selected
            FileActionBar(
                selectedName = entry?.name,
                canDownload = entry != null &&
                    (entry.kind == RemoteEntryKind.FILE ||
                        entry.kind == RemoteEntryKind.SYMLINK),
                enabled = !busy && currentListing != null,
                onNewFolder = { newFolderName = ""; showMkdir = true },
                onUpload = { uploadLauncher.launch(arrayOf("*/*")) },
                onRefresh = {
                    load(retryLoadTarget ?: currentListing?.path ?: path)
                },
                onCopy = {
                    if (entry != null) {
                        clipboardPath = entryPath(entry)
                        clipboardName = entry.name
                        clipboardMove = false
                        selected = null
                        status = "«${entry.name}» برای کپی انتخاب شد؛ به پوشهٔ مقصد برو و چسباندن را بزن."
                        failed = false
                    }
                },
                onMove = {
                    if (entry != null) {
                        clipboardPath = entryPath(entry)
                        clipboardName = entry.name
                        clipboardMove = true
                        selected = null
                        status = "«${entry.name}» برای جابه‌جایی انتخاب شد؛ به پوشهٔ مقصد برو و چسباندن را بزن."
                        failed = false
                    }
                },
                onRename = {
                    if (entry != null) {
                        renameEntry = entry
                        renameText = entry.name
                        selected = null
                    }
                },
                onDownload = {
                    if (entry != null) {
                        pendingDownload = entry
                        selected = null
                        downloadLauncher.launch(entry.name)
                    }
                },
                onProperties = {
                    if (entry != null) showProperties(entry)
                },
                onDelete = {
                    if (entry != null) {
                        deleteEntry = entry
                        selected = null
                    }
                },
                onClearSelection = { selected = null }
            )
        }
    }

    if (showMkdir) {
        val validation = FileManager.validateName(newFolderName)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { showMkdir = false },
            title = { Text("پوشهٔ تازه", fontWeight = FontWeight.Bold) },
            text = {
                Field(
                    label = "نام پوشه",
                    value = newFolderName,
                    error = if (newFolderName.isEmpty()) null else validation,
                    imeAction = ImeAction.Done,
                    onChange = { newFolderName = it }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newFolderName
                        showMkdir = false
                        runOperation(
                            "ساخت پوشهٔ $name",
                            FileManager.mkdirCommand(
                                listing?.path ?: path, name, useSudoForWrite()
                            ),
                            "پوشهٔ «$name» ساخته شد."
                        )
                    },
                    enabled = validation == null && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("بساز", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMkdir = false }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    renameEntry?.let { entry ->
        val validation = FileManager.validateName(renameText)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { renameEntry = null },
            title = { Text("تغییر نام", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(PersianFormat.mixed("نام تازه برای ${entry.name}"))
                    Field(
                        label = "نام تازه",
                        value = renameText,
                        error = if (renameText.isEmpty()) null else validation,
                        imeAction = ImeAction.Done,
                        onChange = { renameText = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newName = renameText
                        renameEntry = null
                        runOperation(
                            "تغییر نام ${entry.name}",
                            FileManager.renameCommand(
                                entryPath(entry), newName, useSudoForWrite()
                            ),
                            "نام به «$newName» تغییر کرد."
                        )
                    },
                    enabled = validation == null && renameText != entry.name && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("تغییر بده", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameEntry = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    deleteEntry?.let { entry ->
        ConfirmationDialog(
            title = "حذف شود؟",
            message = PersianFormat.mixed(
                "«${entry.name}» از ${entryPath(entry)} حذف می‌شود." +
                    if (entry.isDirectory) {
                        "\n\nاین پوشه و همهٔ داخلش پاک می‌شود و برگشتی ندارد."
                    } else {
                        "\n\nاین کار برگشتی ندارد."
                    }
            ),
            confirmText = "حذف کن",
            destructive = true,
            onDismiss = { deleteEntry = null },
            onConfirm = {
                if (!busy) {
                    deleteEntry = null
                    runOperation(
                        "حذف ${entry.name}",
                        FileManager.deleteCommand(entryPath(entry), useSudoForWrite()),
                        "«${entry.name}» حذف شد.",
                        timeoutMs = 15 * 60_000
                    )
                }
            }
        )
    }

    if (pasteConflict) {
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { pasteConflict = false },
            title = { Text("هم‌نام وجود دارد", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "در این پوشه موردی با نام ${clipboardName.orEmpty()} هست. جایگزینی آن را کامل و برگشت‌ناپذیر پاک می‌کند. چه کار کنم؟"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pasteConflict = false
                        paste(FileConflictMode.KEEP_BOTH)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("هر دو را نگه دار", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { pasteConflict = false }) {
                        Text("لغو", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            pasteConflict = false
                            paste(FileConflictMode.REPLACE)
                        }
                    ) { Text("جایگزین کن", color = Danger) }
                }
            }
        )
    }

    if (uploadConflict) {
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = {
                uploadConflict = false
                pendingUploadUri = null
                pendingUploadName = null
                pendingUploadSize = null
            },
            title = { Text("هم‌نام وجود دارد", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "در این پوشه فایلی با نام ${pendingUploadName.orEmpty()} هست. جایگزینی آن را برگشت‌ناپذیر پاک می‌کند و مجوزش را نگه می‌دارد. چه کار کنم؟"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingUploadUri
                        val name = pendingUploadName
                        val size = pendingUploadSize
                        uploadConflict = false
                        pendingUploadUri = null
                        pendingUploadName = null
                        pendingUploadSize = null
                        if (uri != null && name != null) {
                            upload(uri, name, size, FileConflictMode.KEEP_BOTH)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("هر دو را نگه دار", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            uploadConflict = false
                            pendingUploadUri = null
                            pendingUploadName = null
                            pendingUploadSize = null
                        }
                    ) { Text("لغو", color = TextPrimary) }
                    OutlinedButton(
                        onClick = {
                            val uri = pendingUploadUri
                            val name = pendingUploadName
                            val size = pendingUploadSize
                            uploadConflict = false
                            pendingUploadUri = null
                            pendingUploadName = null
                            pendingUploadSize = null
                            if (uri != null && name != null) {
                                upload(uri, name, size, FileConflictMode.REPLACE)
                            }
                        }
                    ) { Text("جایگزین کن", color = Danger) }
                }
            }
        )
    }

    properties?.let { item ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { properties = null },
            title = {
                Text(
                    PersianFormat.mixed("مشخصات ${FileManager.baseName(item.path)}"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    Modifier.heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    DetailRow("مسیر", item.path, ltr = true, copyable = true)
                    DetailRow("نوع", item.kindLabel)
                    DetailRow(
                        "حجم",
                        PersianFormat.bytes(item.directorySizeBytes ?: item.sizeBytes)
                    )
                    if (item.directorySizeBytes != null && item.sizeBytes != null) {
                        DetailRow("حجم خود پوشه", PersianFormat.bytes(item.sizeBytes))
                    }
                    DetailRow("مجوز", "${item.modeOctal} · ${item.modeSymbolic}", ltr = true)
                    DetailRow("مالک", item.owner, ltr = true)
                    DetailRow("گروه", item.group, ltr = true)
                    DetailRow(
                        "تغییر (میلادی)",
                        PersianFormat.fileDate(item.modifiedEpochSeconds)
                    )
                    DetailRow(
                        "دسترسی (میلادی)",
                        PersianFormat.fileDate(item.accessedEpochSeconds)
                    )
                    DetailRow(
                        "تغییر وضعیت (میلادی)",
                        PersianFormat.fileDate(item.changedEpochSeconds)
                    )
                    item.symlinkTarget?.let {
                        DetailRow("هدف پیوند", it, ltr = true, copyable = true)
                    }
                    DetailRow("inode", item.inode, ltr = true)
                    DetailRow(
                        "پیوندها",
                        item.links?.let { PersianFormat.digits(it) } ?: "نامشخص"
                    )
                    item.filesystem?.let { DetailRow("فایل‌سیستم", it, ltr = true) }
                    if (item.diskTotalKb != null && item.diskAvailableKb != null) {
                        DetailRow(
                            "فضای آزاد دیسک",
                            "${PersianFormat.kibibytes(item.diskAvailableKb)} از " +
                                PersianFormat.kibibytes(item.diskTotalKb)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { properties = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("بستن", color = AccentInk, fontWeight = FontWeight.Bold) }
            }
        )
    }
}

@Composable
private fun TerminalScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onBack: () -> Unit,
    backDescription: String = "برگشت به سرور"
) {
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
        blockedByServerLock(started)?.let { message ->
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

/** Graphical catalog tile: icon in a tinted rounded square, green
 *  when installed. Panels and tunnels share it so both catalogs read
 *  as apps, not plain text rows. */
@Composable
private fun CatalogTile(icon: ImageVector, installed: Boolean) {
    Box(
        Modifier.size(44.dp).clip(AppCardShape)
            .background(if (installed) AccentSoft else Raised)
            .border(
                1.dp, if (installed) Accent else Line,
                AppCardShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, null,
            tint = if (installed) Accent else Muted,
            modifier = Modifier.size(23.dp)
        )
    }
}

private fun panelIcon(id: String): ImageVector = when (id) {
    "pasarguard" -> Icons.Default.Dashboard
    "3x-ui", "tx-ui" -> Icons.Default.Apps
    "s-ui" -> Icons.Default.Shield
    "rebecca", "marzban", "marzneshin" -> Icons.Default.Hub
    "hiddify" -> Icons.Default.Security
    "remnawave" -> Icons.Default.SwapHoriz
    "outline" -> Icons.Default.Lock
    "wg-easy" -> Icons.Default.Terminal
    "netbird" -> Icons.Default.Storage
    else -> Icons.Default.Dashboard
}

private fun tunnelIcon(category: TunnelCategory): ImageVector = when (category) {
    TunnelCategory.REVERSE -> Icons.Default.SwapHoriz
    TunnelCategory.VPN -> Icons.Default.Shield
    TunnelCategory.PROXY -> Icons.Default.Hub
    TunnelCategory.OVERLAY -> Icons.Default.Apps
}

@Composable
private fun CatalogSearch(
    query: String,
    label: String,
    emptyMessage: String,
    hasResults: Boolean,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, "پاک کردن جستجو", tint = Muted)
                }
            }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors(),
        shape = AppControlShape
    )
    if (query.isNotBlank() && !hasResults) {
        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 16) {
            Text(emptyMessage, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton(onClick = { onQueryChange("") }) {
                Text("پاک کردن جستجو", color = Accent)
            }
        }
    }
}

@Composable
private fun PanelsScreen(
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

/** Short catalog type per panel, from its real description. */
private fun panelTypeLabel(id: String): String = when (id) {
    "pasarguard" -> "پنل فروش با نود جدا و چند هسته"
    "3x-ui" -> "پنل سبک Xray روی همان سرور"
    "s-ui" -> "پنل sing-box"
    "rebecca" -> "پنل هم‌خانوادهٔ PasarGuard"
    "marzban" -> "پنل قدیمی، بدون نگهداری فعال"
    "hiddify" -> "مدیر ضدسانسور همه‌کاره، فقط سرور خالی"
    "remnawave" -> "پنل داکری با ریورس‌پروکسی Caddy"
    "marzneshin" -> "پنل داکری با نود هم‌نشین"
    "tx-ui" -> "فورک فعال 3x-ui"
    "outline" -> "سرور Shadowsocks، بدون پنل وب"
    "wg-easy" -> "پنل وب WireGuard و AmneziaWG"
    "netbird" -> "VPN مش WireGuard با داشبورد"
    else -> "پنل مدیریت سرور"
}

/** Small status pill shared by panels, services, backups and maintenance. */
@Composable
private fun PanelBadge(label: String, color: Color) {
    Text(
        label,
        color = color,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Bold,
        softWrap = true,
        maxLines = Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .widthIn(max = 144.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Raised)
            .border(1.dp, LineSoft, RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
private fun PanelDetail(
    panel: PanelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    detected: Boolean,
    onStartWizard: () -> Unit
) {
    // Phase 2 (CR-01): the precheck result survives a rebuild.
    val detailKey = "panel-detail:" + server.id + ":" + panel.id
    var checking by rememberProcessState("$detailKey:checking") { false }
    var precheck by rememberProcessState<PanelPrecheck?>("$detailKey:precheck") { null }
    var error by rememberProcessState<String?>("$detailKey:error") { null }
    var copied by remember(panel.id) { mutableStateOf(false) }
    var showCommand by remember(panel.id) { mutableStateOf(false) }
    val ops = rememberOperationHost("panel-precheck", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = checking) { /* consume while busy */ }
    val clipboard = LocalClipboardManager.current

    fun runPrecheck() {
        if (checking) return
        val password = vault.get(server.id)
        if (password == null) {
            error = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        checking = true
        error = null
        ops.launch("precheck", "پیش‌بررسی پنل", foreground = false) {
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

    // Installed PasarGuard: real management actions instead of the
    // install precheck / official command block.
    if (panel.id == "pasarguard" && detected) {
        PasarGuardManageActions(server = server, vault = vault)
        return
    }
    if (detected) {
        Text(
            PersianFormat.mixed("${panel.name} روی این سرور نصب است؛ نصب دوباره انجام نمی‌شود."),
            color = Accent, fontSize = 12.sp
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (panel.availability == PanelAvailability.MANAGE_ONLY) {
            Text(
                PersianFormat.mixed(
                    if (detected) "این پنل روی سرور هست. نصب تازه‌اش را انجام نمی‌دهیم؛ برای ادامه، مهاجرت به PasarGuard مسیر درست است."
                    else "نصب تازهٔ این پنل را انجام نمی‌دهیم؛ پروژه‌اش نگهداری نمی‌شود. PasarGuard جایگزین زنده‌اش است."
                ),
                color = Warn, fontSize = 12.sp
            )
        }
        SecondaryButton(
            text = if (checking) PersianFormat.loading("در حال پیش‌بررسی…")
            else "پیش‌بررسی سرور",
            onClick = { runPrecheck() },
            enabled = !checking,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { message ->
            ErrorState(
                title = "پیش‌بررسی انجام نشد",
                message = message,
                onRetry = { runPrecheck() }
            )
        }
        precheck?.let { PrecheckResult(panel, it) }

        panel.officialCommand?.let { command ->
            // The raw command is reference material, not the main action:
            // keep it collapsed so it cannot eat half the screen, and cap
            // its height with its own scroll when shown.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable { showCommand = !showCommand },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "دستور رسمی نصب", color = Muted,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (showCommand) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    if (showCommand) "پنهان کردن دستور" else "نمایش دستور",
                    tint = Muted, modifier = Modifier.size(20.dp)
                )
            }
            if (showCommand) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        command,
                        color = TermText, fontSize = 12.sp, lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
                SecondaryButton(
                    text = if (copied) "کپی شد" else "کپی دستور",
                    onClick = {
                        clipboard.setText(AnnotatedString(command))
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (panel.availability == PanelAvailability.FULL_INSTALL) {
            if (!detected) {
                PrimaryButton(
                    text = PersianFormat.mixed("شروع نصب ${panel.name}"),
                    onClick = onStartWizard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (panel.availability == PanelAvailability.PREVIEW_ONLY) {
            Text(
                "نصب خودکار این پنل هنوز داخل اپ نیست؛ فعلاً پیش‌بررسی و دستور رسمی را داری و می‌توانی در ترمینال اجراش کنی.",
                color = Faint, fontSize = 12.sp
            )
        }
    }
}

/**
 * Installed-PasarGuard management: restart / logs / update / backup via
 * the official `pasarguard` script over SSH. Restart, update and backup
 * ask first, then run detached on the server with a polled log (they can
 * outlast one SSH exec); logs are read directly, bounded and tailed.
 */
@Composable
private fun PasarGuardManageActions(server: ServerProfile, vault: CredentialVault) {
    // Phase 2 (CR-01): manage actions are detached on the server; their
    // progress must survive an Activity rebuild.
    val manageKey = "pg-manage:" + server.id
    var confirm by remember(server.id) { mutableStateOf<PasarGuardAction?>(null) }
    var running by rememberProcessState<PasarGuardAction?>("$manageKey:running") { null }
    var status by rememberProcessState<String?>("$manageKey:status") { null }
    var log by rememberProcessState("$manageKey:log") { "" }
    var failed by rememberProcessState("$manageKey:failed") { false }
    val ops = rememberOperationHost("pg-manage", server.id, OperationImpact.REVERSIBLE)
    BackHandler(enabled = running != null) { /* consume while busy */ }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    fun runLogs() {
        val password = sshPassword() ?: return
        running = PasarGuardAction.LOGS
        failed = false
        status = PersianFormat.loading("در حال گرفتن لاگ…")
        log = ""
        ops.launch(
            "logs", "خواندن لاگ پنل", cancellable = false,
            // Read-only: reading the log stays possible while an action runs.
            exclusive = false, impact = OperationImpact.READ_ONLY
        ) {
            val result = JschSshClient().exec(server, password, PasarGuardAction.LOGS.command)
            running = null
            result.fold(
                { r ->
                    log = (r.stdout + r.stderr).trim().takeLast(8_000)
                    failed = log.isBlank()
                    status = if (log.isBlank()) "لاگی برنگشت؛ شاید سرویس پنل بالا نیست."
                    else "آخرین لاگ پنل:"
                    // D3: reading the log worked; an empty log is a real answer,
                    // not a transport failure.
                    succeed()
                },
                { e ->
                    failed = true
                    status = "لاگ گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                    fail(e.message ?: "لاگ پنل گرفته نشد")
                }
            )
        }
    }

    fun runDetached(action: PasarGuardAction) {
        val password = sshPassword() ?: return
        running = action
        failed = false
        status = "${action.label} در پس‌زمینهٔ سرور شروع شد…"
        log = ""
        val started = ops.launch(
            "action:" + action.name,
            action.label,
            cancellable = false,
            // R9 (2.2): an upgrade is not undoable; a restart or backup is.
            impact = if (action == PasarGuardAction.UPDATE) OperationImpact.IRREVERSIBLE
            else OperationImpact.REVERSIBLE
        ) {
            val launched = launchDetached(server, password, PasarGuardManage.launchSpec(action))
            if (!launchConfirmed(launched)) {
                running = null
                failed = true
                status = "شروع نشد: ${PersianFormat.isolate(launchFailureDetail(launched))}"
                fail("اجرای detached روی سرور تأیید نشد")
                return@launch
            }
            // Poll the on-server log until done/failed; closing the app
            // does not kill the action (it is detached with nohup).
            var polls = 0
            while (polls < 200) {
                delay(3_000)
                polls++
                val poll = JschSshClient().exec(server, password, PasarGuardManage.pollCommand(action))
                val progress = poll.getOrNull()
                    ?.let { PasarGuardManage.parseProgress(it.stdout) } ?: continue
                log = progress.logTail.takeLast(8_000)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        running = null
                        failed = false
                        // D3: the detached action reported DONE (exit 0).
                        succeed()
                        status = when (action) {
                            PasarGuardAction.BACKUP ->
                                "بکاپ گرفته شد؛ فایلش روی سرور در ${PersianFormat.isolate("/var/lib/pasarguard/backups/")} است."
                            PasarGuardAction.RESTART -> "پنل ری‌استارت شد."
                            PasarGuardAction.UPDATE -> "آپدیت پنل تمام شد."
                            PasarGuardAction.LOGS -> status
                        }
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        running = null
                        failed = true
                        status = "${action.label} ناموفق بود (کد خروج ${PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))})؛ لاگ پایین را ببین."
                        fail(error = "کد خروج ${progress.exitCode ?: -1}")
                        return@launch
                    }
                    else -> status = PersianFormat.loading("${action.label} در حال انجام است…")
                }
            }
            running = null
            failed = true
            status = "هنوز تمام نشده؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(PasarGuardManage.logPath(action))} است."
            // D3: the poll window ended without a terminal state.
            markUnknown(status)
        }
        blockedByServerLock(started)?.let { message ->
            running = null
            failed = true
            status = message
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            PersianFormat.mixed("PasarGuard روی این سرور نصب است؛ از اینجا مدیریتش کن."),
            color = Accent, fontSize = 12.sp
        )
        for (row in PasarGuardAction.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (action in row) {
                    SecondaryButton(
                        text = if (running == action)
                            PersianFormat.loading(action.label) else action.label,
                        onClick = {
                            if (action.needsConfirmation) confirm = action else runLogs()
                        },
                        enabled = running == null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        status?.let {
            Text(
                it,
                color = if (failed) Danger else TermText,
                fontSize = 12.sp
            )
        }
        if (log.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    log,
                    color = TermText, fontSize = 12.sp, lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }

    confirm?.let { action ->
        ConfirmationDialog(
            title = action.label,
            message = PersianFormat.mixed(action.confirmText),
            confirmText = "انجام بده",
            onConfirm = { confirm = null; runDetached(action) },
            onDismiss = { confirm = null }
        )
    }
}

@Composable
private fun PrecheckResult(panel: PanelInfo, precheck: PanelPrecheck) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DetailRow("سیستم‌عامل", precheck.osName ?: "نامعلوم", ltr = true)
        DetailRow("معماری", precheck.arch ?: "نامعلوم", ltr = true)
        DetailRow(
            "دسترسی",
            when {
                precheck.isRoot == true -> "root"
                precheck.passwordlessSudo == true -> "sudo بدون رمز"
                else -> "بدون دسترسی نصب"
            }
        )
        DetailRow("داکر", precheck.dockerVersion ?: "نصب نیست", ltr = true)
        DetailRow("رم", PersianFormat.gib(precheck.ramTotalKb))
        DetailRow("فضای آزاد دیسک", PersianFormat.gib(precheck.diskFreeKb))
        DetailRow(
            "پنل‌های موجود",
            if (precheck.existingPanels.isEmpty()) "هیچ‌کدام" else precheck.existingPanels.joinToString("، "),
            ltr = precheck.existingPanels.isNotEmpty()
        )
        panel.panelPort?.let { port ->
            DetailRow(
                "پورت پنل",
                if (port in precheck.listeningPorts) "اشغال است" else "آزاد است"
            )
        }
        precheck.blockers(panel).forEach {
            Text(PersianFormat.mixed("✕ $it"), color = Danger, fontSize = 12.sp)
        }
        precheck.warnings(panel).forEach {
            Text(PersianFormat.mixed("⚠ $it"), color = Warn, fontSize = 12.sp)
        }
        if (precheck.blockers(panel).isEmpty()) {
            Text("✓ پیش‌بررسی انجام شد؛ مانعی برای نصب نیست.", color = Accent, fontSize = 12.sp)
        }
    }
}

private enum class WizardStep { PRECHECK, FORM, CONFIRM, INSTALLING, RESULT }

/**
 * A detached launch is only real when the synchronous setup chain
 * succeeded and echoed its marker; an SSH success with a failed setup
 * (symlink refusal, mkdir/chmod failure) must not enter polling.
 */
/**
 * Run one detached launch: the command carries no secret; credentials
 * or the backup passphrase ride on stdin (spec.stdin) so they never
 * appear in the remote process list. Marker/exit-code confirmation and
 * bounded polling stay with the callers, unchanged.
 */
private suspend fun launchDetached(
    server: ServerProfile, password: String, spec: LaunchSpec
): Result<SshResult> =
    JschSshClient().execWithStdin(server, password, spec.command, spec.stdin)

private fun launchConfirmed(result: Result<SshResult>): Boolean =
    result.getOrNull()?.let { it.exitCode == 0 && it.stdout.contains("launched") } == true

private fun launchFailureDetail(result: Result<SshResult>): String =
    result.exceptionOrNull()?.message
        ?: result.getOrNull()?.let { r ->
            (r.stderr.ifBlank { r.stdout }).trim().take(300)
                .ifBlank { "کد خروج ${PersianFormat.isolate(PersianFormat.digits(r.exitCode))}" }
        }
        ?: "خطای SSH"

/**
 * Bounded install polling: at most [maxPolls] polls (5s apart, so the
 * default is one hour) and at most [maxFailures] consecutive failed
 * polls. Returns the terminal progress, or null when it gave up — the
 * install itself keeps running detached on the server either way.
 * [pollOnce] returns null on a failed poll.
 */
private suspend fun pollBounded(
    maxPolls: Int = 720,
    maxFailures: Int = 5,
    pollOnce: suspend () -> PasarGuardInstall.InstallProgress?,
    onProgress: (PasarGuardInstall.InstallProgress) -> Unit
): PasarGuardInstall.InstallProgress? {
    var polls = 0
    var failures = 0
    while (polls < maxPolls) {
        delay(5_000)
        polls++
        val parsed = pollOnce()
        if (parsed == null) {
            failures++
            if (failures >= maxFailures) return null
            continue
        }
        failures = 0
        onProgress(parsed)
        if (parsed.state == PasarGuardInstall.InstallState.DONE ||
            parsed.state == PasarGuardInstall.InstallState.FAILED
        ) return parsed
    }
    return null
}

/** Wizard step that survives process death (name string in the bundle). */
@Composable
private fun rememberWizardStep(vararg keys: Any?): MutableState<WizardStep> {
    val saved = rememberSaveable(*keys) { mutableStateOf(WizardStep.PRECHECK.name) }
    val state = remember(*keys) {
        mutableStateOf(
            runCatching { WizardStep.valueOf(saved.value) }
                .getOrDefault(WizardStep.PRECHECK)
                // Polling does not resume after process death; landing
                // back on CONFIRM beats a dead INSTALLING spinner.
                .let { if (it == WizardStep.INSTALLING) WizardStep.CONFIRM else it }
        )
    }
    // Write through synchronously so resetting to PRECHECK on a normal
    // close is saved before disposal; reopening a wizard must start at
    // PRECHECK, only process death restores the step.
    return remember(*keys) {
        object : MutableState<WizardStep> {
            override var value: WizardStep
                get() = state.value
                set(newValue) {
                    state.value = newValue
                    saved.value = newValue.name
                }
            override fun component1(): WizardStep = value
            override fun component2(): (WizardStep) -> Unit = { value = it }
        }
    }
}

@Composable
private fun WizardFailureRecovery(onEdit: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "تنظیمات فعلی حفظ می‌شوند؛ این دکمه نصب را دوباره شروع نمی‌کند.",
            color = Muted, fontSize = 12.sp
        )
        OutlinedButton(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = AppControlShape
        ) {
            Text("بازگشت به تنظیمات", color = TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PasarGuardWizard(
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

@Composable
private fun ThreeXUiWizard(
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


/**
 * Generic full install wizard for every catalog panel besides
 * PasarGuard/3x-ui (which keep their dedicated wizards). Form fields
 * follow GenericPanelInstall's per-panel requirements; the install
 * itself runs detached on the server with a polled log, then health
 * and credential handover are shown and vault-stored.
 */
@Composable
private fun GenericPanelWizard(
    panel: PanelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit,
    onInstalled: (ServerProfile) -> Unit
) {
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
        errors["port"] = "پورت فقط عدد باشد؛ بین ۱۰۲۴ تا ۶۵۵۳۵."
    }
    if (GenericPanelInstall.needsSecondaryPort(panel) &&
        secondaryPortText.trim().toIntOrNull() == null
    ) {
        errors["secondaryPort"] = "پورت دوم فقط عدد باشد؛ بین ۱۰۲۴ تا ۶۵۵۳۵."
    }
    // Chosen ports must be free, checked against the precheck snapshot.
    val chosenPorts = buildList {
        if (GenericPanelInstall.needsPort(panel)) add(options.port)
        if (GenericPanelInstall.needsSecondaryPort(panel)) add(options.secondaryPort)
    }
    val portBlocker = precheck?.let { result ->
        chosenPorts.firstOrNull { it in result.listeningPorts }
            ?.let { "پورت ${PersianFormat.isolate(it.toString())} روی سرور اشغال است؛ پورت دیگری انتخاب کن." }
    }
    fun fieldError(key: String) = if (submitted) errors[key] else null

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            error = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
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
            "finish", "بررسی وضعیت نصب", foreground = false,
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
                error = "اطلاعات پنل روی گوشی ذخیره نشد؛ اگر لینک یا کلید محرمانه نمایش داده شد، همین‌جا کپی و امن نگهش دار."
            }
            if (health != null) succeed() else markUnknown("وضعیت نصب از سرور خوانده نشد")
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
        val started = ops.launch("install", "نصب پنل " + panel.name, cancellable = false) {
            val launched = launchDetached(
                server, password,
                GenericPanelInstall.launchSpec(panel, options, server.host)
            )
            if (!launchConfirmed(launched)) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    launchFailureDetail(launched)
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
                    fail("نصب روی سرور ناموفق بود")
                    step = WizardStep.RESULT
                }
                else -> {
                    // D3 + R9: no terminal state inside the poll window; the
                    // install may still be running, so record UNKNOWN.
                    markUnknown("نتیجهٔ نصب هنوز معلوم نیست")
                    error = "وضعیت نصب دیگر از سرور گرفته نشد یا انتظار بیش از حد طول کشید؛ نصب روی سرور ادامه دارد. لاگ کامل روی سرور در " +
                        PersianFormat.isolate(GenericPanelInstall.logPath(panel)) + " است."
                    progress = progress.copy(
                        state = PasarGuardInstall.InstallState.FAILED
                    )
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
            title = PersianFormat.mixed("نصب ${panel.name}"),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed("گام ۱ از ۳: پیش‌بررسی سرور")
                WizardStep.FORM -> PersianFormat.mixed("گام ۲ از ۳: تنظیمات نصب")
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
                        CircularProgressIndicator(
                            Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp
                        )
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
                    if (GenericPanelInstall.needsDomain(panel) ||
                        GenericPanelInstall.optionalDomain(panel)
                    ) {
                        Field(
                            label = if (GenericPanelInstall.needsDomain(panel)) {
                                "دامنهٔ پنل"
                            } else {
                                "دامنهٔ پنل (اختیاری)"
                            },
                            value = domain,
                            placeholder = "مثلاً panel.example.com",
                            supporting = when {
                                GenericPanelInstall.needsDomain(panel) ->
                                    "رکورد دامنه باید به همین سرور اشاره کند تا گواهی SSL گرفته شود."
                                panel.id == "wg-easy" ->
                                    "با دامنه، ریورس‌پروکسی HTTPS را خودت وصل کن؛ بدون دامنه، رابط وب فقط با تونل SSH باز می‌شود."
                                panel.id == "outline" ->
                                    "خالی بماند، نشانی سرور استفاده می‌شود."
                                else -> "با دامنه، داشبورد با SSL باز می‌شود."
                            },
                            error = fieldError("domain"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { domain = it }
                    }
                    if (GenericPanelInstall.needsEmail(panel)) {
                        Field(
                            label = if (GenericPanelInstall.emailRequired(panel)) {
                                "ایمیل گواهی SSL"
                            } else {
                                "ایمیل گواهی SSL (اختیاری)"
                            },
                            value = email,
                            placeholder = "مثلاً admin@example.com",
                            supporting = if (panel.id == "rebecca") {
                                "با ایمیل و دامنه، گواهی SSL خودکار گرفته می‌شود؛ بدون آن داشبورد فقط با تونل SSH باز می‌شود."
                            } else {
                                "برای گواهی Let's Encrypt استفاده می‌شود."
                            },
                            error = fieldError("email"),
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, ltr = true
                        ) { email = it }
                    }
                    if (GenericPanelInstall.needsPort(panel)) {
                        Field(
                            label = GenericPanelInstall.portLabel(panel), value = portText,
                            placeholder = "مثلاً 2053",
                            supporting = "پورت تصادفی امن‌تر است؛ اگر اشغال باشد جلوتر نمی‌رویم.",
                            error = fieldError("port") ?: if (submitted) portBlocker else null,
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { portText = it.filter(Char::isDigit).take(5) }
                    }
                    if (GenericPanelInstall.needsSecondaryPort(panel)) {
                        Field(
                            label = GenericPanelInstall.secondaryPortLabel(panel),
                            value = secondaryPortText,
                            placeholder = "مثلاً 2096",
                            error = fieldError("secondaryPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { secondaryPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (GenericPanelInstall.needsPath(panel)) {
                        Field(
                            label = "مسیر مخفی پنل", value = path,
                            placeholder = "مثلاً aB3xY9kLmN2p",
                            supporting = "نشانی پنل همین مسیر را دارد؛ طولانی و تصادفی نگهش دار.",
                            error = fieldError("path"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { path = it }
                    }
                    if (GenericPanelInstall.needsCredentials(panel)) {
                        Field(
                            label = "نام کاربری مدیر پنل", value = adminUsername,
                            placeholder = "مثلاً admin",
                            error = fieldError("adminUsername"),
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
                    ) { Text("ادامه", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            WizardStep.CONFIRM -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow("سرور", server.name, ltr = true)
                    DetailRow("نشانی", server.host, ltr = true)
                    if (options.domain.isNotBlank()) {
                        DetailRow("دامنه", options.domain, ltr = true)
                    }
                    if (options.email.isNotBlank()) {
                        DetailRow("ایمیل", options.email, ltr = true)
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
                        DetailRow("مسیر مخفی", "/${options.normalizedPath}/", ltr = true)
                    }
                    if (GenericPanelInstall.needsCredentials(panel)) {
                        DetailRow("مدیر پنل", options.adminUsername, ltr = true)
                        DetailRow("رمز مدیر", "••••••••")
                    }
                    DetailRow(
                        "نشانی پنل",
                        GenericPanelInstall.dashboardUrl(panel, options, server.host),
                        ltr = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        PersianFormat.mixed(
                            "روش رسمی نصب ${panel.name} روی سرور اجرا می‌شود. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند. چند دقیقه طول می‌کشد."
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
                            "شروع نصب", color = AccentInk,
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
                            "نصب در پس‌زمینهٔ سرور در حال انجام است؛ هر چند ثانیه وضعیت را می‌گیریم.",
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
                            "✓ نصب تمام شد", color = Accent,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        health?.let { h ->
                            DetailRow(
                                "فایل‌های پنل",
                                if (h.filesPresent) "هست" else "پیدا نشد"
                            )
                            if (h.containers.isNotEmpty()) {
                                DetailRow(
                                    "کانتینرها", h.containers.joinToString("، "),
                                    ltr = true
                                )
                            } else {
                                DetailRow(
                                    "سرویس پنل",
                                    if (h.serviceActive) "فعال است" else "فعال نیست"
                                )
                            }
                            DetailRow(
                                "داشبورد",
                                if (h.dashboardReachable) "پاسخ می‌دهد"
                                else "هنوز پاسخ نمی‌دهد"
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "اطلاعات تحویل", color = Muted,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp
                        )
                        DetailRow(
                            "نشانی پنل",
                            GenericPanelInstall.dashboardUrl(panel, options, server.host, health?.scheme),
                            ltr = true, copyable = true
                        )
                        if (GenericPanelInstall.needsCredentials(panel)) {
                            DetailRow("نام کاربری", options.adminUsername, ltr = true, copyable = true)
                            DetailRow("رمز", options.adminPassword, ltr = true, copyable = true)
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
                            "اطلاعات تحویل رمزگذاری‌شده روی گوشی ذخیره شد.",
                            color = Faint, fontSize = 12.sp
                        )
                    } else {
                        Text(
                            "✕ نصب کامل نشد", color = Danger,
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
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(GenericPanelInstall.logPath(panel))} است.",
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
                            "بستن", color = AccentInk,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TunnelsScreen(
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

@Composable
private fun TunnelManageActions(
    tunnel: TunnelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    unit: String = TunnelInstall.unitName(tunnel)
) {
    // Phase 2 (CR-01): manage actions survive an Activity rebuild.
    val tunnelKey = "tunnel-manage:" + server.id + ":" + tunnel.id
    var confirm by remember(server.id, tunnel.id) {
        mutableStateOf<TunnelInstall.ManageAction?>(null)
    }
    var running by rememberProcessState<TunnelInstall.ManageAction?>("$tunnelKey:running") { null }
    var output by rememberProcessState("$tunnelKey:output") { "" }
    var failed by rememberProcessState("$tunnelKey:failed") { false }
    val ops = rememberOperationHost("tunnel-manage", server.id, OperationImpact.REVERSIBLE)
    BackHandler(enabled = running != null) { /* consume while busy */ }

    fun run(action: TunnelInstall.ManageAction) {
        val password = vault.get(server.id)
        if (password == null) {
            failed = true
            output = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        running = action
        failed = false
        val started = ops.launch("action:" + action.name, "مدیریت تانل", cancellable = false) {
            val result = JschSshClient().exec(
                server, password, TunnelInstall.manageCommand(tunnel, action, unit)
            )
            running = null
            result.fold(
                { exec ->
                    output = (exec.stdout + exec.stderr).trim()
                        .ifBlank { "انجام شد." }
                    failed = exec.exitCode != 0
                    // D3: the manage command ran; its exit code is the verdict.
                    if (exec.exitCode == 0) succeed() else fail(error = "کد خروج ${exec.exitCode}")
                },
                {
                    failed = true
                    output = "انجام نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                        (it.message ?: it.javaClass.simpleName)
                    fail(it.message ?: "مدیریت تانل انجام نشد")
                }
            )
        }
        blockedByServerLock(started)?.let { message ->
            running = null
            failed = true
            output = message
        }
    }

    confirm?.let { action ->
        ConfirmationDialog(
            title = PersianFormat.mixed("${action.label} ${tunnel.name}"),
            message = if (action == TunnelInstall.ManageAction.STOP) {
                "سرویس تانل متوقف و غیرفعال می‌شود؛ کانفیگ روی سرور می‌ماند و با پیکربندی دوباره برمی‌گردد."
            } else {
                "سرویس تانل ری‌استارت می‌شود و اتصال‌های فعلی چند لحظه قطع می‌شوند."
            },
            confirmText = action.label,
            onConfirm = { confirm = null; run(action) },
            onDismiss = { confirm = null },
            dismissText = "انصراف",
            destructive = action == TunnelInstall.ManageAction.STOP
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TunnelInstall.ManageAction.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    SecondaryButton(
                        text = if (running == action) {
                            PersianFormat.loading(action.label)
                        } else {
                            action.label
                        },
                        onClick = {
                            if (action.needsConfirmation) confirm = action else run(action)
                        },
                        enabled = running == null,
                        destructive = action == TunnelInstall.ManageAction.STOP,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (output.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    output.takeLast(3_000),
                    color = if (failed) Danger else TermText,
                    fontSize = 11.sp, fontFamily = Mono,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TermBg)
                        .border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }
}

private fun randomSecret(): String =
    (UUID.randomUUID().toString() + UUID.randomUUID().toString()).replace("-", "")

@Composable
private fun TunnelWizard(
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
            error = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
        }
    }

    fun runPrecheck() {
        if (checking) return
        val password = sshPassword() ?: return
        checking = true
        error = null
        ops.launch(
            "precheck", "پیش‌بررسی نصب تانل", foreground = false,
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
                    error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                        (it.message ?: it.javaClass.simpleName)
                    fail(it.message ?: "پیش‌بررسی تانل انجام نشد")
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
            "finish", "بررسی وضعیت نصب تانل", foreground = false,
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
            if (health != null) succeed() else markUnknown("وضعیت نصب تانل خوانده نشد")
            if (saved) {
                JschSshClient().exec(
                    server, password, TunnelInstall.deleteHandoverCommand(tunnel)
                )
            } else {
                error = "اطلاعات تانل روی گوشی ذخیره نشد؛ فایل تحویل برای امنیت روی سرور نگه داشته شد. آن را همین‌جا کپی کن."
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
        val started = ops.launch("install", "نصب تانل " + tunnel.name, cancellable = false) {
            val launched = launchDetached(
                server, password,
                TunnelInstall.launchSpec(tunnel, options, server.host)
            )
            if (!launchConfirmed(launched)) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    launchFailureDetail(launched)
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
                    fail("نصب روی سرور ناموفق بود")
                    step = WizardStep.RESULT
                }
                else -> {
                    // D3 + R9: no terminal state inside the poll window; the
                    // install may still be running, so record UNKNOWN.
                    markUnknown("نتیجهٔ نصب هنوز معلوم نیست")
                    error = "وضعیت نصب دیگر از سرور گرفته نشد یا انتظار بیش از حد طول کشید؛ نصب روی سرور ادامه دارد. لاگ کامل روی سرور در " +
                        PersianFormat.isolate(TunnelInstall.logPath(tunnel)) + " است."
                    progress = progress.copy(
                        state = PasarGuardInstall.InstallState.FAILED
                    )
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
            title = PersianFormat.mixed("نصب ${tunnel.name}"),
            subtitle = when (step) {
                WizardStep.PRECHECK -> PersianFormat.mixed("گام ۱ از ۳: پیش‌بررسی سرور")
                WizardStep.FORM -> PersianFormat.mixed("گام ۲ از ۳: تنظیمات تانل")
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
                        CircularProgressIndicator(
                            Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            PersianFormat.loading("در حال پیش‌بررسی…"),
                            color = TextPrimary, fontSize = 13.sp
                        )
                    }
                }
                precheck?.let { result ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DetailRow(
                            "سیستم‌عامل",
                            result.osName ?: "خوانده نشد", ltr = true
                        )
                        DetailRow("معماری", result.arch ?: "خوانده نشد", ltr = true)
                        DetailRow(
                            "دسترسی نصب",
                            if (result.canElevate) "root یا sudo بدون رمز" else "ندارد"
                        )
                        DetailRow(
                            "سرویس systemd",
                            if (result.systemdAvailable == true) "هست" else "پیدا نشد"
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
                    val roleOptions = TunnelSetup.roles(tunnel)
                    if (roleOptions.size > 1) {
                        Text("نقش این سرور", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            label = "نشانی سرور مقابل", value = remoteHost,
                            placeholder = "مثلاً server.example.com",
                            error = fieldError("remoteHost"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { remoteHost = it }
                        // bore's control port is fixed; asking for it
                        // was a dead field (model: needsRemotePort).
                        if (TunnelSetup.needsRemotePort(tunnel, role)) {
                            Field(
                                label = "پورت سرور مقابل", value = remotePortText,
                                placeholder = "مثلاً 443",
                                error = fieldError("remotePort"),
                                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                            ) { remotePortText = it.filter(Char::isDigit).take(5) }
                        }
                    }
                    if (TunnelSetup.needsPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.portLabel(tunnel, role), value = portText,
                            placeholder = "مثلاً 443",
                            supporting = "اگر اشغال باشد در پیش‌بررسی جلوتر نمی‌رویم؛ در فایروال ارائه‌دهنده هم باید باز باشد.",
                            error = fieldError("port"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { portText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsSecondaryPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.secondaryLabel(tunnel),
                            value = secondaryPortText,
                            placeholder = "مثلاً 443",
                            supporting = "کاربر نهایی به همین پورت روی سرور ورودی وصل می‌شود.",
                            error = fieldError("secondaryPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { secondaryPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsLocalPort(tunnel, role)) {
                        Field(
                            label = TunnelSetup.localLabel(tunnel, role),
                            value = localPortText,
                            placeholder = "مثلاً 443",
                            error = fieldError("localPort"),
                            keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, ltr = true
                        ) { localPortText = it.filter(Char::isDigit).take(5) }
                    }
                    if (TunnelSetup.needsDomain(tunnel, role)) {
                        Field(
                            label = TunnelSetup.domainLabel(tunnel), value = domain,
                            placeholder = "مثلاً vpn.example.com",
                            supporting = when (tunnel.id) {
                                "hysteria2" -> "با دامنه و رکورد درست، گواهی واقعی گرفته می‌شود؛ خالی یعنی گواهی خودامضا با پین."
                                "tuic" -> "فقط نام SNI است؛ گواهی خودامضا ساخته می‌شود."
                                "tailscale" -> "همین نام در کنسول Tailscale دیده می‌شود."
                                else -> "سایت واقعی پشت این دامنه برای Reality استفاده می‌شود."
                            },
                            error = fieldError("domain"),
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, ltr = true
                        ) { domain = it }
                    }
                    if (TunnelSetup.needsEmail(tunnel) && domain.isNotBlank()) {
                        Field(
                            label = "ایمیل گواهی SSL", value = email,
                            placeholder = "مثلاً admin@example.com",
                            error = fieldError("email"),
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, ltr = true
                        ) { email = it }
                    }
                    if (TunnelSetup.needsUsername(tunnel, role)) {
                        Field(
                            label = TunnelSetup.usernameLabel(tunnel), value = username,
                            placeholder = "مثلاً mrm",
                            error = fieldError("username"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { username = it }
                    }
                    if (TunnelSetup.needsExtra(tunnel, role)) {
                        Field(
                            label = TunnelSetup.extraLabel(tunnel, role), value = extra,
                            placeholder = "از اطلاعات تحویل سمت مقابل",
                            error = fieldError("extra"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { extra = it }
                    }
                    if (TunnelSetup.needsPath(tunnel, role)) {
                        Field(
                            label = if (role == TunnelRole.RELAY) {
                                "شناسهٔ کوتاه Reality خروجی"
                            } else {
                                "شناسهٔ کوتاه Reality"
                            },
                            value = path,
                            placeholder = "مثلاً a1b2c3d4",
                            error = fieldError("path"),
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, ltr = true
                        ) { path = it }
                    }
                    if (TunnelSetup.needsSecret(tunnel, role)) {
                        PasswordField(
                            label = TunnelSetup.secretLabel(tunnel, role), value = secret,
                            supporting = "رمزگذاری‌شده روی گوشی ذخیره می‌شود و در لاگ نصب نمی‌آید.",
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
                                    "خروجی اینترنت (Exit Node)",
                                    color = TextPrimary, fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "تأیید نهایی در کنسول سرویس با خودت است.",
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
                    ) { Text("ادامه", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            WizardStep.CONFIRM -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow("سرور", server.name, ltr = true)
                    DetailRow("نشانی", server.host, ltr = true)
                    DetailRow(
                        "نقش",
                        TunnelSetup.roles(tunnel).firstOrNull { it.first == role }?.second
                            ?: role.name
                    )
                    if (TunnelSetup.needsRemote(tunnel, role)) {
                        DetailRow(
                            "سرور مقابل",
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
                            "${tunnel.name} ${tunnel.version} با روش رسمی روی سرور نصب و سرویس systemd آن فعال می‌شود. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند."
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
                            "شروع نصب", color = AccentInk,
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
                            "نصب در پس‌زمینهٔ سرور در حال انجام است؛ هر چند ثانیه وضعیت را می‌گیریم.",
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
                            "✓ نصب تمام شد", color = Accent,
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        health?.let { h ->
                            DetailRow(
                                "سرویس",
                                if (h.serviceActive) "فعال است" else "فعال نیست"
                            )
                            DetailRow(
                                "پورت شنود",
                                if (h.listening) "باز است" else "هنوز دیده نمی‌شود"
                            )
                            DetailRow("نام سرویس", h.unit, ltr = true)
                        }
                        Text(
                            "فعال بودن سرویس یعنی نصب انجام شده؛ اثبات نهایی تونل، اتصال کلاینت یا سمت مقابل است.",
                            color = Faint, fontSize = 12.sp
                        )
                        handover?.let { text ->
                            Text(
                                "اطلاعات تحویل سمت مقابل",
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
                                    if (copied) "کپی شد" else "کپی اطلاعات تحویل",
                                    color = TextPrimary, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            PersianFormat.mixed(TunnelSetup.resultNote(tunnel, role)),
                            color = Warn, fontSize = 12.sp
                        )
                        Text(
                            "اطلاعات تحویل رمزگذاری‌شده روی گوشی ذخیره و از سرور پاک شد.",
                            color = Faint, fontSize = 12.sp
                        )
                    } else {
                        Text(
                            "✕ نصب کامل نشد", color = Danger,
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
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(TunnelInstall.logPath(tunnel))} است.",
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
                            "بستن", color = AccentInk,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Intelligence / alerts stage: real health score and diagnosis for this
 * server from the read-only probe, with history. Background checks and
 * thresholds live in Settings; manual checks here also refresh the
 * alert fingerprints so the worker does not re-notify the same problem.
 */
@Composable
private fun HealthSection(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    sharedUpdates: Int? = null,
    onBusyChange: (Boolean) -> Unit = {},
    onUpdatesChange: (Int, Long) -> Unit = { _, _ -> },
    onReportChange: (HealthReport?) -> Unit = {}
) {
    var report by remember(server.id) {
        mutableStateOf(HealthLatestCodec.decode(vault.get(HealthKeys.latest(server.id))))
    }
    var history by remember(server.id) {
        mutableStateOf(HealthHistoryCodec.decode(vault.get(HealthKeys.history(server.id))))
    }
    // Phase 2 (CR-01): a health check survives an Activity rebuild.
    val healthKey = "health:" + server.id
    var snapshot by rememberProcessState<HealthSnapshot?>("$healthKey:snapshot") { null }
    var checking by rememberProcessState("$healthKey:checking") { false }
    var status by rememberProcessState<String?>("$healthKey:status") { null }
    var failed by rememberProcessState("$healthKey:failed") { false }
    val ops = rememberOperationHost("health", server.id, OperationImpact.READ_ONLY)
    BackHandler(enabled = checking) { /* consume while busy */ }
    LaunchedEffect(checking) { onBusyChange(checking) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun check() {
        val password = vault.get(server.id)
        if (password == null) {
            failed = true
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
            return
        }
        checking = true
        failed = false
        status = PersianFormat.loading("در حال بررسی سلامت سرور…")
        ops.launch("check", "بررسی سلامت سرور", foreground = false) {
            val settings = HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
            val now = System.currentTimeMillis() / 1000
            val started = System.nanoTime()
            val result = JschSshClient().exec(server, password, HealthProbe.command)
            checking = false
            val (snap, rep) = result.fold(
                { r ->
                    val latency = ((System.nanoTime() - started) / 1_000_000 - 700)
                        .coerceAtLeast(0).toInt()
                    val s = HealthProbe.parse(r.stdout, latency)
                    s to HealthDiagnosis.evaluate(s, settings, now)
                },
                { e -> null to HealthDiagnosis.unreachable(e.message, now) }
            )
            snapshot = snap
            report = rep
            onReportChange(rep)
            // Publish to the one shared count home/maintenance read,
            // timestamped by when this check started.
            snap?.updatesAvailable?.let { onUpdatesChange(it, now) }
            history = HealthHistoryCodec.append(
                history, HealthHistoryCodec.recordOf(rep, snap)
            )
            vault.put(HealthKeys.history(server.id), HealthHistoryCodec.encode(history))
            vault.put(HealthKeys.latest(server.id), HealthLatestCodec.encode(rep))
            vault.put(
                HealthKeys.alerts(server.id),
                rep.issues.filter { it.severity != HealthSeverity.INFO }
                    .joinToString(",") { it.fingerprint }
            )
            status = null
            // D3: a parsed snapshot is the real success condition; an
            // unreachable server is a real failure.
            if (snap != null) {
                succeed()
                // R9 (2.2): the health probe reads real server state, so it is a
                // valid recovery path for an UNKNOWN destructive operation.
                ops.clearUnknownForServer()
            } else {
                fail("سرور برای بررسی سلامت پاسخ نداد")
            }
            if (snap != null) {
                onUpdated(
                    server.withStats(snap.stats, checkedNowLabel()).copy(
                        status = if (rep.issues.any { it.severity == HealthSeverity.CRITICAL }) {
                            ServerStatus.WARNING
                        } else ServerStatus.ONLINE
                    )
                )
            } else {
                failed = true
                onUpdated(server.copy(status = ServerStatus.OFFLINE, lastCheckedLabel = checkedNowLabel()))
            }
        }
    }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "مشکل‌های واقعی همین سرور؛ چیزی که گزارش نشود حدس زده نمی‌شود و پوشش بررسی کمتر می‌شود.",
                color = Muted, fontSize = 12.sp
            )
            OutlinedButton(
                onClick = { check() },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (checking) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = TextPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (report == null) "بررسی سلامت" else "بررسی دوبارهٔ سلامت",
                    color = TextPrimary, fontWeight = FontWeight.Bold
                )
            }
            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }

            val displayReport = report?.let { stored ->
                sharedUpdates?.let { count ->
                    HealthDiagnosis.withUpdateCount(
                        stored, count,
                        HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS))
                    )
                } ?: stored
            }
            displayReport?.let { rep ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rep.summary, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    val stale = System.currentTimeMillis() / 1000 -
                        rep.checkedAtEpochSeconds > 86_400
                    Text(
                        (if (stale) "این بررسی قدیمی است؛ برای وضعیت فعلی دوباره بررسی کن. " else "") +
                            "پوشش بررسی: ${PersianFormat.percent(rep.coveragePercent)}",
                        color = if (stale) Warn else Muted, fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                if (rep.issues.isEmpty()) {
                    Text("مشکلی پیدا نشد.", color = Accent, fontSize = 13.sp)
                }
                for (issue in rep.issues) {
                    val color = when (issue.severity) {
                        HealthSeverity.CRITICAL -> Danger
                        HealthSeverity.WARNING -> Warn
                        HealthSeverity.INFO -> Muted
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Raised).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                PersianFormat.mixed(issue.title), color = TextPrimary,
                                fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            PanelBadge(
                                when (issue.severity) {
                                    HealthSeverity.CRITICAL -> "جدی"
                                    HealthSeverity.WARNING -> "هشدار"
                                    HealthSeverity.INFO -> "نکته"
                                },
                                color
                            )
                        }
                        Text(PersianFormat.mixed(issue.detail), color = Muted, fontSize = 12.sp)
                        Text(
                            PersianFormat.mixed("راه‌حل: ${issue.recommendation}"),
                            color = color, fontSize = 12.sp
                        )
                    }
                }
            }

            snapshot?.let { snap ->
                DetailRow("سیستم‌عامل", snap.stats.osName ?: "بررسی نشده", ltr = true)
                DetailRow("کرنل", snap.stats.kernel ?: "بررسی نشده", ltr = true)
                DetailRow(
                    "پنل",
                    snap.stats.panel ?: if (snap.stats.panelChecked) "پیدا نشد" else "بررسی نشده",
                    ltr = snap.stats.panel != null
                )
                DetailRow("زمان پاسخ SSH (تقریبی)", PersianFormat.latency(snap.stats.latencyMs))
                val services = snap.panelServices + snap.tunnelServices
                if (services.isNotEmpty()) {
                    Text("وضعیت سرویس‌ها", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    for (service in services) {
                        DetailRow(
                            "${service.kind}: ${service.name}",
                            if (service.state == "active") "فعال" else service.state,
                            ltr = service.state != "active"
                        )
                    }
                }
                (sharedUpdates ?: snap.updatesAvailable)?.let {
                    DetailRow(
                        if (sharedUpdates != null &&
                            sharedUpdates != snap.updatesAvailable
                        ) "بسته در فهرست آپدیت (آخرین شمار مشترک)" else "بسته در فهرست آپدیت",
                        PersianFormat.isolate(PersianFormat.digits(it))
                    )
                }
                if (snap.backupChecked) {
                    val newest = snap.newestBackupEpochSeconds
                    val serverNow = snap.serverEpochSeconds ?: (System.currentTimeMillis() / 1000)
                    DetailRow(
                        "آخرین بکاپ",
                        if (newest == null) "پیدا نشد" else {
                            val days = ((serverNow - newest) / 86_400).toInt()
                            if (days <= 0) "امروز" else PersianFormat.mixed("${PersianFormat.digits(days)} روز پیش")
                        }
                    )
                }
            }

            if (history.isNotEmpty()) {
                Text("تاریخچهٔ سلامت", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                for (record in history.takeLast(5).reversed()) {
                    val cal = java.util.Calendar.getInstance().apply {
                        timeInMillis = record.epochSeconds * 1000
                    }
                    DetailRow(
                        PersianFormat.checkedAt(
                            cal.get(java.util.Calendar.HOUR_OF_DAY),
                            cal.get(java.util.Calendar.MINUTE)
                        ).removePrefix("آخرین بررسی "),
                        PersianFormat.mixed(
                            "${PersianFormat.digits(record.issueCount)} مشکل"
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    servers: List<ServerProfile>,
    vault: CredentialVault,
    security: SecuritySettings,
    onSecurityChange: (SecuritySettings) -> Boolean,
    onBack: () -> Unit
) {
    BackHandler(enabled = true) { onBack() }
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var settings by remember {
        mutableStateOf(HealthSettingsCodec.decode(vault.get(HealthKeys.SETTINGS)))
    }
    var status by remember { mutableStateOf<String?>(null) }
    fun notificationsAllowed(): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    var notificationPermissionDenied by remember {
        mutableStateOf(settings.enabled && !notificationsAllowed())
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPermissionDenied = !granted
        status = if (granted) "اجازهٔ نوتیفیکیشن داده شد." else null
    }
    DisposableEffect(activity, settings.enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val denied = settings.enabled && !notificationsAllowed()
                if (notificationPermissionDenied && !denied && settings.enabled) {
                    status = "اجازهٔ نوتیفیکیشن داده شد."
                }
                notificationPermissionDenied = denied
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    fun openNotificationSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        )
        for (intent in intents) {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        status = "تنظیمات اعلان باز نشد؛ از تنظیمات اندروید، بخش اپ‌ها، اعلان‌های MRM Server را روشن کن."
    }

    fun save(updated: HealthSettings) {
        settings = updated.sanitized()
        vault.put(HealthKeys.SETTINGS, HealthSettingsCodec.encode(settings))
        HealthScheduler.apply(context, settings)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(title = "تنظیمات", onBack = onBack, backDescription = "برگشت به بیشتر")

        SecuritySection(security, onSecurityChange)

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("هشدارهای سلامت", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "اپ در پس‌زمینه سرورها را با SSH بررسی می‌کند و برای مشکل تازه نوتیفیکیشن می‌فرستد؛ همان مشکل دوباره هشدار نمی‌دهد و وقتی رفع شد خبر می‌دهد.",
                    color = Muted, fontSize = 12.sp
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = settings.enabled, role = Role.Switch
                    ) { enabled ->
                        save(settings.copy(enabled = enabled))
                        if (enabled && android.os.Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(
                                android.Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                        status = if (enabled) {
                            "بررسی پس‌زمینه روشن شد؛ اولین بررسی در بازهٔ بعدی انجام می‌شود."
                        } else "بررسی پس‌زمینه خاموش شد."
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("بررسی پس‌زمینه", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                        )
                    )
                }
                if (settings.enabled && notificationPermissionDenied) {
                    Text(
                        "بدون اجازهٔ نوتیفیکیشن، هشدارها فقط داخل اپ دیده می‌شوند.",
                        color = Warn, fontSize = 12.sp
                    )
                    OutlinedButton(
                        onClick = { openNotificationSettings() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Default.Notifications, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("باز کردن تنظیمات اعلان", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                Text("هر چند دقیقه بررسی شود؟", color = Muted, fontSize = 12.sp)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (minutes in listOf(15, 30, 60, 180)) {
                        FilterChip(
                            selected = settings.intervalMinutes == minutes,
                            onClick = { save(settings.copy(intervalMinutes = minutes)) },
                            label = {
                                Text(
                                    PersianFormat.mixed(
                                        if (minutes < 60) "${PersianFormat.digits(minutes)} دقیقه"
                                        else "${PersianFormat.digits(minutes / 60)} ساعت"
                                    )
                                )
                            },
                            colors = chipColors()
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = settings.notifyRecovery, role = Role.Switch
                    ) { save(settings.copy(notifyRecovery = it)) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("خبر سالم شدن", color = TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.notifyRecovery,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Raised
                        )
                    )
                }
                OutlinedButton(
                    onClick = {
                        HealthScheduler.checkNow(context)
                        status = "بررسی همهٔ سرورها در صف قرار گرفت؛ نتیجه در جزئیات هر سرور و تاریخچه دیده می‌شود."
                    },
                    enabled = servers.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextPrimary, disabledContentColor = Muted
                    )
                ) {
                    Text("بررسی همهٔ سرورها همین حالا", color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                }
                if (servers.isEmpty()) {
                    Text("اول یک سرور اضافه کن تا بررسی همهٔ سرورها در دسترس باشد.", color = Muted, fontSize = 12.sp)
                }
                status?.let { Text(it, color = TermText, fontSize = 12.sp) }
                Text(
                    PersianFormat.mixed(
                        "محدودیت صادقانهٔ اندروید: کمترین بازه ۱۵ دقیقه است و سیستم‌عامل، مخصوصاً مدیریت باتری سامسونگ، ممکن است بررسی را دیرتر انجام دهد. اگر گوشی خاموش یا بی‌اینترنت باشد بررسی‌ای انجام نمی‌شود؛ عامل جداگانه‌ای روی سرور نصب نمی‌شود."
                    ),
                    color = Warn, fontSize = 12.sp
                )
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("آستانه‌های هشدار", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                ThresholdRow(
                    "پردازنده", PersianFormat.percent(settings.cpuWarnPercent),
                    canDecrease = settings.cpuWarnPercent > 50, canIncrease = settings.cpuWarnPercent < 99
                ) { delta ->
                    save(settings.copy(cpuWarnPercent = settings.cpuWarnPercent + delta * 5))
                }
                ThresholdRow(
                    "رم", PersianFormat.percent(settings.ramWarnPercent),
                    canDecrease = settings.ramWarnPercent > 50, canIncrease = settings.ramWarnPercent < 99
                ) { delta ->
                    save(settings.copy(ramWarnPercent = settings.ramWarnPercent + delta * 5))
                }
                ThresholdRow(
                    "دیسک", PersianFormat.percent(settings.diskWarnPercent),
                    canDecrease = settings.diskWarnPercent > 50, canIncrease = settings.diskWarnPercent < 99
                ) { delta ->
                    save(settings.copy(diskWarnPercent = settings.diskWarnPercent + delta * 5))
                }
                ThresholdRow(
                    "سن بکاپ",
                    PersianFormat.mixed("${PersianFormat.digits(settings.backupMaxAgeDays)} روز"),
                    canDecrease = settings.backupMaxAgeDays > 1, canIncrease = settings.backupMaxAgeDays < 90
                ) { delta ->
                    save(settings.copy(backupMaxAgeDays = settings.backupMaxAgeDays + delta))
                }
                ThresholdRow(
                    "بسته در فهرست آپدیت",
                    PersianFormat.isolate(PersianFormat.digits(settings.updatesWarnCount)),
                    canDecrease = settings.updatesWarnCount > 1, canIncrease = settings.updatesWarnCount < 500
                ) { delta ->
                    save(settings.copy(updatesWarnCount = settings.updatesWarnCount + delta * 5))
                }
                Text(
                    PersianFormat.mixed(
                        "محدوده‌ها: پردازنده، رم و دیسک ۵۰ تا ۹۹٪؛ سن بکاپ ۱ تا ۹۰ روز؛ بسته‌های آپدیت ۱ تا ۵۰۰."
                    ),
                    color = Faint, fontSize = 12.sp
                )
                Text(
                    PersianFormat.mixed(
                        "رسیدن به آستانه هشدار است و ۱۰ درصد بالاتر از آن مشکل جدی حساب می‌شود."
                    ),
                    color = Faint, fontSize = 12.sp
                )
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("دربارهٔ اپ", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val versionName = remember {
                    runCatching {
                        context.packageManager
                            .getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "نامعلوم"
                }
                DetailRow("نسخه", versionName, ltr = true)
                DetailRow("فونت", "وزیرمتن · OFL 1.1")
            }
        }

        SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("تاریخچهٔ بررسی‌ها", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (servers.isEmpty()) {
                    Text("هنوز سروری اضافه نشده است.", color = Muted, fontSize = 12.sp)
                }
                for (server in servers) {
                    val records = HealthHistoryCodec.decode(
                        vault.get(HealthKeys.history(server.id))
                    )
                    val storedLatest = HealthLatestCodec.decode(
                        vault.get(HealthKeys.latest(server.id))
                    )
                    val latest = storedLatest?.let { report ->
                        UpdateCountCodec.decode(
                            vault.get(UpdateCountKeys.vaultId(server.id))
                        )?.count?.let { count ->
                            HealthDiagnosis.withUpdateCount(report, count, settings)
                        } ?: report
                    }
                    DetailRow(
                        server.name,
                        if (latest == null) "بررسی نشده" else
                            PersianFormat.mixed(
                                "${PersianFormat.digits(latest.issues.count { it.severity != HealthSeverity.INFO })} مشکل · ${PersianFormat.digits(records.size)} بررسی"
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun ThresholdRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDelta: (Int) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        IconButton(
            onClick = { onDelta(-1) }, enabled = canDecrease,
            modifier = Modifier.size(48.dp).clip(AppControlShape)
                .background(if (canDecrease) Raised else Surface)
        ) { Icon(Icons.Default.Remove, "کم کردن $label", tint = if (canDecrease) TextPrimary else Muted) }
        Text(
            value, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            fontFamily = Mono, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center
        )
        IconButton(
            onClick = { onDelta(1) }, enabled = canIncrease,
            modifier = Modifier.size(48.dp).clip(AppControlShape)
                .background(if (canIncrease) Raised else Surface)
        ) { Icon(Icons.Default.Add, "زیاد کردن $label", tint = if (canIncrease) TextPrimary else Muted) }
    }
}


/**
 * Copy secrets (tunnel handover keys/tokens) marked sensitive so Android
 * 13+ hides them from the clipboard preview; user-initiated copy only.
 */
private fun copySensitive(context: android.content.Context, text: String) {
    val manager = context.getSystemService(
        android.content.ClipboardManager::class.java
    )
    val clip = android.content.ClipData.newPlainText("mrm-handover", text)
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    manager.setPrimaryClip(clip)
}

// ------------------------------------------------------------ app lock

/**
 * Security settings exist but cannot be decrypted or are invalid (keystore
 * key lost or data damaged). Fail closed: no PIN can be verified, so there is
 * deliberately no unlock path here — recovery is clearing the app
 * data in Android settings and adding the servers again.
 */
@Composable
private fun CorruptSecurityLockScreen() {
    val context = LocalContext.current
    var settingsError by remember { mutableStateOf<String?>(null) }
    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        if (context !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            settingsError = "تنظیمات برنامه باز نشد؛ از تنظیمات اندروید، بخش «برنامه‌ها»، " +
                "MRM Server را پیدا کن و وارد «فضای ذخیره‌سازی» شو."
        }
    }
    Column(
        Modifier.fillMaxSize().background(AppBackground).statusBarsPadding()
            .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Decorative next to the title: null so TalkBack does not read «قفل» twice.
        Icon(
            Icons.Default.Lock, null, tint = Danger,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.semantics { heading() }) {
            AppHeaderTitle("تنظیمات امنیت خوانده نشد", centered = true)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "تنظیمات قفل اپ روی گوشی هست ولی رمزگشایی یا اعتبارسنجی نمی‌شود؛ برای امنیت، اپ قفل می‌ماند و بدون PIN باز نمی‌شود.",
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 440.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "بازیابی: ۱) دکمه زیر را بزن تا تنظیمات برنامه باز شود. " +
                "۲) از بخش «فضای ذخیره‌سازی»، گزینه «پاک کردن داده» را بزن. " +
                "۳) بعد سرورها را دوباره اضافه کن. پاک‌کردن داده، سرورها و رمزهای " +
                "ذخیره‌شده روی گوشی را حذف می‌کند؛ خود سرورها و پنل‌هایشان دست نمی‌خورند.",
            color = Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 440.dp)
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { openAppSettings() },
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(min = 48.dp),
            shape = AppControlShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
        ) {
            Icon(Icons.Default.Settings, null, tint = TextPrimary,
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("باز کردن تنظیمات برنامه", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        settingsError?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it, color = Danger, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 440.dp)
            )
        }
    }
}

@Composable
private fun LockScreen(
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
    var nowSeconds by remember { mutableStateOf(System.currentTimeMillis() / 1000) }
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
            pinError = "تنظیمات امنیتی ذخیره نشد و اپ قفل می‌ماند. فضای گوشی را بررسی کن و دوباره تلاش کن."
        }
    }
    fun tryPin() {
        val now = System.currentTimeMillis() / 1000
        if (PinLock.isLockedOut(security, now)) return
        // The Done key can fire below the minimum length; that is an
        // incomplete entry, not a wrong PIN, and must not spend an attempt.
        if (pin.length !in PinLock.MIN_LENGTH..PinLock.MAX_LENGTH) {
            pinError = "PIN باید چهار تا هشت رقم باشد."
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
                    "PIN اشتباه بود؛ ${PersianFormat.digits(wait.toInt())} ثانیه صبر کن و دوباره تلاش کن."
                )
                failed >= 3 -> PersianFormat.mixed(
                    "PIN اشتباه است؛ دوباره تلاش کن. بعد از " +
                        "${PersianFormat.digits(5)} تلاش اشتباه، ورود مدتی بسته می‌شود."
                )
                else -> PersianFormat.mixed("PIN اشتباه است؛ دوباره تلاش کن.")
            }
            if (!saved) pinError += " ذخیرهٔ محدودیت تلاش ناموفق بود."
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
            title = { Text("بازیابی PIN", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    "تنها راه بازیابی، پاک‌کردن داده‌های این اپ از تنظیمات اندروید است. " +
                        "با این کار سرورها و رمزهای ذخیره‌شده روی گوشی حذف می‌شوند و باید " +
                        "سرورها را دوباره اضافه کنی؛ خود سرورها دست نمی‌خورند. " +
                        "راه دیگری برای دورزدن PIN وجود ندارد.",
                    fontSize = 13.sp, lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgottenPin = false }) {
                    Text("فهمیدم", color = Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
            AppHeaderTitle(PersianFormat.mixed("MRM Server قفل است"), centered = true)
        }
        Text(
            "برای دیدن سرورها و رمزها PIN را وارد کن.",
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
                    pinError ?: PersianFormat.mixed("PIN چهار تا هشت رقمی است."),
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
                        contentDescription =
                            "به‌خاطر تلاش‌های اشتباه، ورود با PIN و اثر انگشت موقتاً بسته است."
                        liveRegion = LiveRegionMode.Polite
                    }
                ) {
                    Text(
                        PersianFormat.mixed(
                            "به‌خاطر تلاش‌های اشتباه، ورود با PIN و اثر انگشت موقتاً بسته است؛ " +
                                "${PersianFormat.digits((security.lockedUntilEpochSeconds - nowSeconds).coerceAtLeast(1).toInt())} ثانیه دیگر تلاش کن."
                        ),
                        color = Warn, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                }
                biometricError != null -> Text(
                    biometricError.orEmpty(), color = Danger, fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                security.biometricEnabled && !biometricAvailable -> Text(
                    "اثر انگشت روی این گوشی در دسترس نیست؛ با PIN وارد شو.",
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
            Text("باز کردن", fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
                Text("باز کردن با اثر انگشت", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { showForgottenPin = true },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(
                "PIN را فراموش کرده‌ام", color = Accent,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SecuritySection(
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
    var nowSeconds by remember { mutableStateOf(System.currentTimeMillis() / 1000) }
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

@Composable
private fun PinField(
    label: String,
    value: String,
    supporting: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(PinLock.MAX_LENGTH)) },
        label = { Text(PersianFormat.mixed(label)) },
        supportingText = (error ?: supporting)?.let { { Text(PersianFormat.mixed(it)) } },
        isError = error != null,
        enabled = enabled,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = imeAction
        ),
        keyboardActions = if (onDone != null) {
            KeyboardActions(onDone = { onDone?.invoke() })
        } else KeyboardActions.Default,
        colors = fieldColors(),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    )
}
