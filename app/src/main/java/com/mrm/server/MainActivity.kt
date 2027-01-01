package com.mrm.server

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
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
import com.mrm.server.ui.designsystem.mrmContentWidth
import com.mrm.server.ui.files.FileManagerScreen
import com.mrm.server.ui.terminal.TerminalScreen
import com.mrm.server.ui.tunnels.TunnelsScreen
import com.mrm.server.ui.panels.GenericPanelWizard
import com.mrm.server.ui.update.UpdateConfirmation
import com.mrm.server.ui.update.UpdateOperationCard
import com.mrm.server.ui.update.UpdateActions
import com.mrm.server.ui.panels.PasarGuardManageActions
import com.mrm.server.ui.panels.PanelDetail
import com.mrm.server.ui.firewall.Fail2banBannedMenu
import com.mrm.server.ui.firewall.TelegramAlertMenu
import com.mrm.server.ui.firewall.SshLoginAlertMenu
import com.mrm.server.ui.firewall.Fail2banIgnoreMenu
import com.mrm.server.ui.firewall.FirewallActions
import com.mrm.server.ui.firewall.UfwRulesMenu
import com.mrm.server.ui.servers.AddServerScreen
import com.mrm.server.ui.update.OperationCardShell
import com.mrm.server.ui.update.UpdateOverviewCard
import com.mrm.server.ui.optimize.OptimizationOperationCard
import com.mrm.server.ui.optimize.OptimizationActions
import com.mrm.server.ui.lock.LockScreen
import com.mrm.server.ui.health.HealthSection
import com.mrm.server.ui.security.SecuritySection
import com.mrm.server.ui.services.ServicesLogsSection
import com.mrm.server.ui.tunnels.TunnelWizard
import com.mrm.server.ui.panels.ThreeXUiWizard
import com.mrm.server.ui.panels.PasarGuardWizard
import com.mrm.server.ui.panels.PanelsScreen
import com.mrm.server.ui.maintenance.MaintenanceSection
import com.mrm.server.ui.backup.BackupSection

import com.mrm.server.ui.detail.ServerDetailScreen
import com.mrm.server.ui.settings.SettingsScreen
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
internal val Bg = MrmAppColors.Background
internal val Surface = MrmAppColors.Surface
internal val Raised = MrmAppColors.Raised
internal val Line = MrmAppColors.Border
internal val LineSoft = MrmAppColors.BorderSoft
internal val TextPrimary = MrmAppColors.TextStrong
internal val Muted = MrmAppColors.TextMuted
internal val Faint = MrmAppColors.TextQuiet
internal val Accent = MrmAppColors.Accent
internal val AccentInk = MrmAppColors.OnAccent
internal val AccentSoft = MrmAppColors.AccentContainer
internal val Warn = MrmAppColors.Warning
internal val Danger = MrmAppColors.Error
internal val DangerLine = MrmAppColors.ErrorBorder
internal val AccentButton = MrmAppColors.Accent
internal val SuccessGreen = MrmAppColors.Success
internal val TermText = MrmAppColors.TerminalText
internal val TermBg = MrmAppColors.TerminalBackground
internal val Mono = FontFamily.Monospace
private val LivingBg = MrmAppColors.Background
private val LivingSurface = MrmAppColors.Surface
internal val LivingRaised = MrmAppColors.CardRaised
internal val LivingLine = MrmAppColors.CardBorder
internal val LivingMuted = MrmAppColors.CardTextMuted
internal val LivingBright = MrmAppColors.Accent
private val AppBackgroundTop = MrmAppColors.GradientTop
private val AppBackgroundBottom = MrmAppColors.GradientBottom
internal val AppBackground = Brush.verticalGradient(
    listOf(AppBackgroundTop, AppBackgroundBottom)
)
internal val AppControlShape = MrmAppShapes.Control
internal val AppCardShape = MrmAppShapes.Card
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
// Lint would rather see R.font.vazirmatn_regular and friends, but those ids only
// exist after tools/fetch_vazirmatn.py has generated the ttf files — they are
// gitignored, so a fresh checkout has no font resources and `R.font.*` would not
// compile at all. The name lookup is what keeps local builds working, so the rule
// is waived here with the reason written down.
@SuppressLint("DiscouragedApi")
internal fun vazirmatnFamily(context: Context): FontFamily = vazirmatnFamily { name ->
    context.resources.getIdentifier(name, "font", context.packageName)
}

/**
 * The rule itself, separated from resource lookup so it can be tested without an
 * Android device: every weight must resolve, and one missing weight falls back to
 * the system family as a whole, because a family assembled from two faces mixes
 * their metrics mid-sentence.
 */
internal fun vazirmatnFamily(fontResId: (String) -> Int): FontFamily {
    val weights = listOf(
        "vazirmatn_regular" to FontWeight.Normal,
        "vazirmatn_medium" to FontWeight.Medium,
        "vazirmatn_semibold" to FontWeight.SemiBold,
        "vazirmatn_bold" to FontWeight.Bold
    )
    val fonts = weights.map { (name, weight) ->
        val id = fontResId(name)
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
internal fun secureRandomPort(): Int = 10000 + secureRandom.nextInt(50001)
internal fun secureRandomPath(length: Int = 14): String {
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
    val context = LocalContext.current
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
            Modifier.mrmContentWidth()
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
                        backDescription = if (moreOrigin) context.getString(R.string.common_back_to_more) else context.getString(R.string.common_back_to_home)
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
                    } ?: EmptyServersScreen(context.getString(R.string.nav_home)) { screen = Screen.ADD }
                    Screen.FILES -> servers.resolveSelected(selected?.id)?.let {
                        FileManagerScreen(it, vault) { screen = Screen.HOME }
                    } ?: EmptyServersScreen(context.getString(R.string.nav_files)) { screen = Screen.ADD }
                    Screen.HEALTH -> servers.resolveSelected(selected?.id)?.let { current ->
                        HealthPage(
                            server = current,
                            vault = vault,
                            onUpdated = { updated -> upsert(updated) },
                            backEnabled = !sectionBusy,
                            onBusyChange = { sectionBusy = it },
                            onBack = { screen = Screen.HOME }
                        )
                    } ?: EmptyServersScreen(context.getString(R.string.nav_health)) { screen = Screen.ADD }
                    Screen.SERVICES -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = context.getString(R.string.screen_services_title),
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
                    } ?: EmptyServersScreen(context.getString(R.string.nav_services)) { screen = Screen.ADD }
                    Screen.MAINTENANCE -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = context.getString(R.string.screen_maintenance_title),
                            subtitle = context.getString(R.string.screen_maintenance_subtitle),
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
                    } ?: EmptyServersScreen(context.getString(R.string.nav_server_tasks)) { screen = Screen.ADD }
                    Screen.BACKUP -> servers.resolveSelected(selected?.id)?.let { current ->
                        ServerSectionPage(
                            title = context.getString(R.string.screen_backup_title),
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
                    } ?: EmptyServersScreen(context.getString(R.string.nav_backup)) { screen = Screen.ADD }
                    Screen.TERMINAL -> servers.resolveSelected(selected?.id)?.let {
                        TerminalScreen(
                            it, vault, onBack = { backFromNested() },
                            backDescription = if (moreOrigin) context.getString(R.string.common_back_to_more) else context.getString(R.string.common_back_to_server)
                        )
                    } ?: EmptyServersScreen(context.getString(R.string.nav_terminal)) { screen = Screen.ADD }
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
internal fun blockedByServerLock(context: Context, start: OperationStart): String? {
    if (start !is OperationStart.FamilyBusy) return null
    val prior = start.snapshot
    val title = PersianFormat.isolate(prior.title)
    return if (prior.phase == OperationPhase.UNKNOWN)
        context.getString(R.string.operation_lock_unknown_state, title)
    else context.getString(R.string.operation_lock_busy, title)
}

@Composable
private fun HorizontalDock(
    current: Screen,
    enabled: Boolean = true,
    onSelect: (Screen) -> Unit
) {
    val context = LocalContext.current
    // Section dock (stage 1, 1.4.0): server tools, panels, tunnels,
    // files, more. Settings/terminal/servers live under «بیشتر».
    val items = listOf(
        Triple(Screen.HOME, Icons.Default.Speed, context.getString(R.string.dock_tools)),
        Triple(Screen.PANELS, Icons.Default.Dashboard, context.getString(R.string.dock_panels)),
        Triple(Screen.TUNNELS, Icons.Default.Hub, context.getString(R.string.dock_tunnels)),
        Triple(Screen.FILES, Icons.Default.Folder, context.getString(R.string.dock_files)),
        Triple(Screen.MORE, Icons.Default.Apps, context.getString(R.string.dock_more))
    )
    Box(
        Modifier.fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
    ) {
        Row(
            Modifier.mrmContentWidth()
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
internal fun Button(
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
internal fun OutlinedButton(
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
internal fun TextButton(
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
internal fun SurfaceCard(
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
internal fun AppHeaderTitle(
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
internal fun AppPageHeader(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = LivingMuted,
    icon: ImageVector? = null,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    backDescription: String? = null,
    compact: Boolean = false,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val context = LocalContext.current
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
                    Icons.Default.ArrowForward, backDescription ?: context.getString(R.string.common_back),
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
    backDescription: String? = null,
    onOpen: (ServerProfile) -> Unit
) {
    val context = LocalContext.current
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppPageHeader(
            title = context.getString(R.string.servers_title),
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
                        Icon(Icons.Default.Add, context.getString(R.string.servers_add), tint = AccentInk)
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
                    MiniMetric(context.getString(R.string.servers_title), PersianFormat.isolate(PersianFormat.digits(servers.size)), Modifier.weight(1f))
                    MiniMetric(context.getString(R.string.metric_online), PersianFormat.isolate(PersianFormat.digits(online)), Modifier.weight(1f))
                    MiniMetric(context.getString(R.string.metric_panels), PersianFormat.isolate(PersianFormat.digits(panels)), Modifier.weight(1f))
                    MiniMetric(context.getString(R.string.metric_warnings), PersianFormat.isolate(PersianFormat.digits(warnings)), Modifier.weight(1f))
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
                                    serverStatusLabel(context, server.status), color = serverStatusColor(server.status),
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
                            MiniMetric(context.getString(R.string.metric_cpu), PersianFormat.percent(server.cpuPercent), Modifier.weight(1f))
                            MiniMetric(context.getString(R.string.metric_ram), PersianFormat.percent(server.ramPercent), Modifier.weight(1f))
                            MiniMetric(context.getString(R.string.metric_disk), PersianFormat.percent(server.diskPercent), Modifier.weight(1f))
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
    val context = LocalContext.current
    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 16) {
        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Raised)
                    .border(1.dp, Line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Storage, null, tint = Accent, modifier = Modifier.size(24.dp)) }
        }
        Text(
            context.getString(R.string.empty_first_server), color = TextPrimary,
            fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp
        )
        Text(
            context.getString(R.string.empty_first_server_body),
            color = Muted, fontSize = 13.sp, lineHeight = 21.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk)
        ) { Text(context.getString(R.string.servers_add), color = AccentInk, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun EmptyServersScreen(title: String? = null, onAdd: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Title must match the tapped tab: the terminal tab used to show
        // «سرورها» over the empty card, which read as the servers tab
        // having lost the saved server.
        AppPageHeader(title = title ?: context.getString(R.string.servers_title))
        EmptyServersCard(onAdd)
    }
}

internal fun serverStatusLabel(context: Context, status: ServerStatus): String = when (status) {
    ServerStatus.ONLINE -> context.getString(R.string.server_status_online)
    ServerStatus.WARNING -> context.getString(R.string.server_status_warning)
    ServerStatus.OFFLINE -> context.getString(R.string.server_status_offline)
    ServerStatus.UNKNOWN -> context.getString(R.string.server_status_unknown)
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
internal fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Surface, labelColor = Muted, iconColor = Muted,
    selectedContainerColor = AccentSoft, selectedLabelColor = Accent,
    selectedLeadingIconColor = Accent,
    disabledContainerColor = Surface, disabledLabelColor = Faint,
    disabledLeadingIconColor = Faint,
    disabledSelectedContainerColor = Raised
)

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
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

// Lint wants a plain `Modifier` default so a caller can opt out of any built-in
// size. This is the app's own single-line form field: nearly every call site
// wants the full row, and the few that do not (AddServerScreen passes
// `Modifier.weight(1f)`) already supply their own modifier. Switching the
// default to `Modifier` would resize every other call site, so the style rule
// is waived here with the reason written down.
@SuppressLint("ModifierParameter")
@Composable
internal fun Field(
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

// Same reasoning as Field above: full row by default, and a caller that needs
// something else (a weighted slot, say) passes its own modifier.
@SuppressLint("ModifierParameter")
@Composable
internal fun PasswordField(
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
    val context = LocalContext.current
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
                    contentDescription = if (visible) context.getString(R.string.password_hide) else context.getString(R.string.password_show),
                    tint = Muted
                )
            }
        }
    )
}

/** «آخرین بررسی ۱۴:۵۵» in Persian digits, from the phone clock. */
internal fun checkedNowLabel(): String {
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
    val context = LocalContext.current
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
                backDescription = context.getString(R.string.common_back_to_home)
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
    val context = LocalContext.current
    var sharedUpdates by remember(server.id) {
        mutableStateOf(
            UpdateCountCodec.decode(
                vault.get(UpdateCountKeys.vaultId(server.id))
            )?.count
        )
    }
    ServerSectionPage(
        title = context.getString(R.string.screen_health_title),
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

/** All grouped server tools open as full-screen pages (1.4.41). */
internal enum class ToolSheet {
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

/**
 * Optimize stage 2 (1.4.54) sections in the same flat row
 * language as stage 1: one section header, one card, hairline
 * dividers, real status inside each action row, small «!» help
 * beside every title and no chevron on anything that is not a
 * menu. Nothing here looks tappable that is not.
 */
@Composable
internal fun OptimizeSection(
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
internal fun OptimizeTaskRow(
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
    val context = LocalContext.current
    UpdateUnifiedRow(
        title = state?.let { task.actionLabel(it) } ?: task.label,
        subtitle = when {
            checking -> context.getString(R.string.common_checking_status)
            failed -> context.getString(R.string.common_failed_retry)
            state == null -> context.getString(R.string.common_status_unchecked)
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
 * Qdisc choice (stage 2): one expandable row; current queue is
 * the main row's subtitle, fq_codel and CAKE are their own
 * action rows and restore appears only when a backup exists.
 */
@Composable
internal fun QdiscMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = context.getString(R.string.opt_qdisc_row_title),
            subtitle = when {
                checking -> context.getString(R.string.opt_qdisc_loading)
                failed -> context.getString(R.string.common_failed_retry)
                state == null -> context.getString(R.string.common_status_unchecked)
                state.qdiscKind != null -> context.getString(R.string.opt_qdisc_current, state.qdiscKind.orEmpty()) +
                    if (state.mrmQdiscApplied == true) context.getString(R.string.opt_qdisc_applied_suffix) else ""
                state.defaultQdisc != null -> context.getString(R.string.opt_qdisc_default, state.defaultQdisc.orEmpty())
                else -> context.getString(R.string.opt_qdisc_unknown)
            },
            icon = Icons.Default.Queue,
            iconTone = if (state?.mrmQdiscApplied == true) {
                SuccessGreen
            } else null,
            warning = state?.mrmBbrApplied == true,
            info = context.getString(R.string.opt_qdisc_info),
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            HorizontalDivider(color = LineSoft)
            UpdateUnifiedRow(
                title = context.getString(R.string.opt_qdisc_fq_title),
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
                title = context.getString(R.string.opt_qdisc_cake_title),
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
                    title = context.getString(R.string.opt_qdisc_restore_title),
                    subtitle = context.getString(R.string.opt_qdisc_restore_subtitle),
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
internal fun DnsMenu(
    state: MaintenanceState?,
    checking: Boolean,
    failed: Boolean,
    dimmed: Boolean,
    onTask: (MaintenanceTask) -> Unit
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var customText by rememberSaveable { mutableStateOf("") }
    val customServers = DnsProviders.parseCustom(customText)
    val currentTask = state?.let { DnsProviders.matchingTask(it.dnsServers) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = context.getString(R.string.opt_dns_row_title),
            subtitle = when {
                checking -> context.getString(R.string.opt_dns_loading)
                failed -> context.getString(R.string.common_failed_retry)
                state == null -> context.getString(R.string.common_status_unchecked)
                state.dnsServers.isEmpty() -> context.getString(R.string.opt_dns_unknown)
                else -> context.getString(R.string.opt_dns_current, DnsProviders.currentLabel(state))
            },
            icon = Icons.Default.Dns,
            iconTone = if (state?.mrmDnsApplied == true) SuccessGreen else null,
            info = context.getString(R.string.opt_dns_info),
            expanded = expanded,
            dimmed = dimmed
        ) { expanded = !expanded }
        if (expanded) {
            DnsProviders.providers.forEach { (task, servers) ->
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = DnsProviders.labelFor(task),
                    subtitle = servers.joinToString(" " + context.getString(R.string.common_and_separator) + " ") +
                        if (task == currentTask) context.getString(R.string.opt_dns_current_suffix) else "",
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
                title = context.getString(R.string.opt_dns_speed_title),
                subtitle = context.getString(R.string.opt_dns_speed_subtitle),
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
                    label = context.getString(R.string.opt_dns_custom_label),
                    value = customText,
                    placeholder = "1.1.1.1 1.0.0.1",
                    supporting = context.getString(R.string.opt_dns_custom_supporting),
                    error = if (customText.isNotBlank() && customServers.isEmpty()) {
                        context.getString(R.string.opt_dns_custom_invalid)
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
                    Text(context.getString(R.string.opt_dns_custom_apply), color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
            if (state?.mrmDnsBackup == true) {
                HorizontalDivider(color = LineSoft)
                UpdateUnifiedRow(
                    title = context.getString(R.string.opt_dns_restore_title),
                    subtitle = context.getString(R.string.opt_dns_restore_subtitle),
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
internal fun OptimizationStatusCard(
    task: MaintenanceTask, state: MaintenanceState?, checking: Boolean, failed: Boolean
) {
    val context = LocalContext.current
    // Compact status for confirmation/result only; the optimize
    // list itself carries status inside its action rows (1.4.49).
    val title = when {
        task == MaintenanceTask.BBR -> "BBR"
        task == MaintenanceTask.TIME_SYNC -> context.getString(R.string.opt_time_sync_title)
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
        checking -> context.getString(R.string.common_checking_status)
        failed -> context.getString(R.string.update_probe_failed)
        state == null -> context.getString(R.string.common_status_unchecked)
        task == MaintenanceTask.BBR -> buildString {
            append(task.stateLabel(state))
            state.defaultQdisc?.let { append(context.getString(R.string.opt_bbr_qdisc_suffix, it)) }
            if (state.bbrActive == true && state.mrmBbrApplied == false) {
                append(context.getString(R.string.opt_bbr_manual_suffix))
            }
            if (state.mrmBbrApplied == true && state.bbrBackupPresent == false) {
                append(context.getString(R.string.opt_bbr_backup_missing_suffix))
            }
        }
        task == MaintenanceTask.TIME_SYNC -> buildString {
            append(task.stateLabel(state))
            val clock = PersianFormat.serverClock(
                state.serverClockEpochSeconds, state.timezone
            )
            clock?.let { append(context.getString(R.string.opt_time_clock_suffix, it)) }
            if (clock != null) {
                append(context.getString(R.string.opt_time_timezone_suffix, state.timezone ?: "UTC"))
                PersianFormat.timezoneDifferenceNote(state.timezone)?.let {
                    append(context.getString(R.string.opt_time_note_suffix, it))
                }
                        } else state.timezone?.let { append(context.getString(R.string.opt_time_timezone_suffix, it)) }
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
internal fun OptimizationConfirmation(
    task: MaintenanceTask, state: MaintenanceState?, probing: Boolean, failed: Boolean, status: String?,
    onRetry: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit
) {
    val context = LocalContext.current
    val hint = task.optimizationHint(state)
    val blocker = state?.let { task.blocker(it) }
    if (!probing && !failed && hint != OptimizationHint.NONE) {
        val (title, detail, tone) = when (hint) {
            OptimizationHint.BBR_EXTERNAL -> Triple(context.getString(R.string.opt_hint_bbr_external_title), blocker ?: context.getString(R.string.opt_hint_manual_untouched), SuccessGreen)
            OptimizationHint.BBR_UNSUPPORTED -> Triple(context.getString(R.string.opt_hint_bbr_unsupported_title), blocker ?: context.getString(R.string.opt_hint_network_untouched), Warn)
            OptimizationHint.BBR_UNSAFE -> Triple(context.getString(R.string.opt_hint_bbr_unsafe_title), blocker ?: context.getString(R.string.opt_hint_bbr_unsafe_detail), Danger)
            OptimizationHint.TIME_SYNCED -> Triple(
                context.getString(R.string.opt_hint_time_synced_title),
                if (state?.ntpEnabled == true) context.getString(R.string.opt_hint_time_synced_ntp)
                else context.getString(R.string.opt_hint_time_synced_plain),
                SuccessGreen
            )
            OptimizationHint.TIME_UNSUPPORTED -> Triple(context.getString(R.string.opt_hint_time_tooling_missing), blocker ?: context.getString(R.string.opt_hint_time_untouched), Warn)
            OptimizationHint.DNS_ALREADY -> Triple(
                context.getString(R.string.opt_hint_dns_already, DnsProviders.labelFor(task)),
                context.getString(R.string.opt_hint_dns_already_detail),
                SuccessGreen
            )
            OptimizationHint.ZRAM_EXTERNAL -> Triple(context.getString(R.string.opt_hint_zram_external_title), blocker ?: context.getString(R.string.opt_hint_manual_untouched), SuccessGreen)
            OptimizationHint.ZRAM_UNSUPPORTED -> Triple(context.getString(R.string.opt_hint_zram_unsupported_title), blocker ?: context.getString(R.string.opt_hint_nothing_changes), Warn)
            OptimizationHint.EARLYOOM_EXTERNAL -> Triple(context.getString(R.string.opt_hint_earlyoom_external_title), blocker ?: context.getString(R.string.opt_hint_manual_untouched), SuccessGreen)
            OptimizationHint.QDISC_ALREADY -> Triple(context.getString(R.string.opt_hint_qdisc_already_title), context.getString(R.string.opt_hint_qdisc_already_detail), SuccessGreen)
            OptimizationHint.RPS_SINGLE_CORE -> Triple(context.getString(R.string.opt_hint_single_core_title), blocker ?: context.getString(R.string.opt_hint_single_core_detail), Warn)
            OptimizationHint.RECIDIVE_EXTERNAL -> Triple(context.getString(R.string.opt_hint_recidive_external_title), blocker ?: context.getString(R.string.opt_hint_manual_untouched), SuccessGreen)
            OptimizationHint.NONE -> Triple("", "", Muted)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OptimizationStatusCard(task, state, false, false)
            if (tone == SuccessGreen || tone == Danger) {
                Text(PersianFormat.mixed(title), color = tone, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(PersianFormat.mixed(detail), color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                if (tone == SuccessGreen) Text(context.getString(R.string.opt_no_change_done), color = Muted, fontSize = 12.sp)
            } else UpdateNotice(title, detail)
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(context.getString(R.string.opt_back), color = TextPrimary, fontWeight = FontWeight.Bold)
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
                    task == MaintenanceTask.BBR && state?.mrmBbrApplied == true -> context.getString(R.string.opt_confirm_title_bbr_remove)
                    task.isDnsTask && task != MaintenanceTask.DNS_SPEED_TEST -> context.getString(R.string.opt_confirm_title_dns_swap)
                    task == MaintenanceTask.DNS_SPEED_TEST -> context.getString(R.string.opt_confirm_title_dns_speed)
                    task.isFirewallTask -> context.getString(R.string.opt_confirm_title_firewall)
                    else -> context.getString(R.string.opt_confirm_title_generic)
                }),
                    color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(context.getString(R.string.opt_nothing_changed_yet), color = Muted, fontSize = 12.sp)
            }
        }
        Text(task.description, color = TextPrimary, fontSize = 13.sp, lineHeight = 20.sp)
        if (probing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
            Text(context.getString(R.string.opt_fresh_check_loading), color = Muted, fontSize = 12.sp)
        } else if (failed || state == null) {
                        UpdateNotice(context.getString(R.string.opt_fresh_failed_title), status ?: context.getString(R.string.opt_fresh_failed_detail))
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text(context.getString(R.string.common_retry), color = TextPrimary)
            }
        } else {
            OptimizationStatusCard(task, state, false, false)
            task.confirmationDetails(state)?.let { Text(PersianFormat.mixed(it), color = Muted, fontSize = 12.sp, lineHeight = 19.sp) }
                        blocker?.let { UpdateNotice(context.getString(R.string.opt_blocked_title), it) }
        }
                UpdateNotice(context.getString(R.string.opt_risk_title), task.risk)
        Text(task.reversible, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        Button(
            onClick = onConfirm, enabled = state != null && blocker == null && !probing && !failed,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk,
                disabledContainerColor = Raised, disabledContentColor = Muted)
        ) {
            Text(when {
                task == MaintenanceTask.BBR && state?.mrmBbrApplied == true ->
                    context.getString(R.string.opt_confirm_bbr_remove)
                task == MaintenanceTask.BBR -> context.getString(R.string.opt_confirm_bbr_enable)
                task == MaintenanceTask.TIME_SYNC -> context.getString(R.string.opt_confirm_ntp_enable)
                task == MaintenanceTask.DNS_SPEED_TEST -> context.getString(R.string.opt_confirm_dns_speed)
                task == MaintenanceTask.DNS_RESTORE -> context.getString(R.string.opt_confirm_dns_restore)
                task.isDnsTask -> context.getString(R.string.opt_confirm_dns_swap)
                state != null -> context.getString(R.string.opt_confirm_with_action, task.actionLabel(state))
                else -> context.getString(R.string.opt_confirm_execute)
            }, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text(context.getString(R.string.opt_cancel_back), color = TextPrimary)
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
internal fun UpdateDetailsCard(
    state: MaintenanceState?,
    serverOsName: String?,
    kernel: String?
) {
    val context = LocalContext.current
    // Collapsed by default, below the history: reference info,
    // not part of the operations flow (user asked why it was
    // always on screen). One tap expands it.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = context.getString(R.string.update_details_title),
            subtitle = context.getString(R.string.update_details_subtitle),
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
        if (osName != null) UpdateDetailRow(context.getString(R.string.update_row_os), osName, latinValue = true)
        if (kernel != null) UpdateDetailRow(context.getString(R.string.update_row_kernel), kernel, latinValue = true)
        state?.packageManager?.let { UpdateDetailRow(context.getString(R.string.update_row_package_manager), it) }
        state?.updateCacheEpochSeconds?.let { epoch ->
            PersianFormat.checkedAtEpoch(epoch)
                                ?.removePrefix(PersianFormat.CHECKED_LABEL_PREFIX)?.let { whenLabel ->
                    UpdateDetailRow(context.getString(R.string.update_row_cache_refresh), whenLabel)
                }
        }
        when (state?.rebootRequired) {
            true -> UpdateDetailRow(
                                context.getString(R.string.update_row_reboot), context.getString(R.string.update_reboot_yes), Warn
            )
                        false -> UpdateDetailRow(context.getString(R.string.update_row_reboot), context.getString(R.string.update_no), Muted)
            null -> Unit
        }
        when (state?.unattendedActive) {
                        true -> UpdateDetailRow(context.getString(R.string.update_row_unattended), context.getString(R.string.update_active), Accent)
                        false -> UpdateDetailRow(context.getString(R.string.update_row_unattended), context.getString(R.string.update_inactive), Warn)
            null -> Unit
        }
        state?.diskFreeKb?.let {
                        UpdateDetailRow(context.getString(R.string.update_row_disk_free), PersianFormat.gib(it))
        }
        if ((state?.phasedUpdates ?: 0) > 0) UpdateDetailRow(
            context.getString(R.string.update_row_phased),
            context.getString(R.string.update_phased_value, PersianFormat.digits(state?.phasedUpdates ?: 0)),
            Warn
        )
        if ((state?.keptBackUpdates ?: 0) > 0) UpdateDetailRow(
            context.getString(R.string.update_row_kept_back),
            context.getString(R.string.update_kept_value, PersianFormat.digits(state?.keptBackUpdates ?: 0)),
            Warn
        )
        if ((state?.phasedUpdates ?: 0) > 0) Text(
            context.getString(R.string.update_phased_why),
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp
        )
        if ((state?.keptBackUpdates ?: 0) > 0) Text(
            context.getString(R.string.update_kept_why),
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
                context.getString(R.string.update_sources_title), color = Muted, fontSize = 13.sp,
                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold
            )
            sources.take(4).forEach { (suite, count) ->
                UpdateDetailRow(
                    PersianFormat.latinPhrase(suite),
                    context.getString(R.string.update_source_count, PersianFormat.digits(count))
                )
            }
            if (sources.size > 4) Text(
                PersianFormat.mixed(
                    context.getString(R.string.update_more_sources, PersianFormat.digits(sources.size - 4))
                ),
                color = Faint, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        if (state == null && osName == null && kernel == null) Text(
            context.getString(R.string.update_details_unprobed),
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp
        )
        }
        }
    }
}

@Composable
internal fun UpdateHistoryCard(history: List<OperationHistoryRecord>) {
    val context = LocalContext.current
    // Last on the page and collapsed by default: past results are
    // reference, not the next action. One row, same as the others.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = context.getString(R.string.update_history_title),
            subtitle = if (history.isEmpty()) {
                context.getString(R.string.update_history_empty)
            } else context.getString(R.string.update_history_count, PersianFormat.digits(history.size)),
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
                context.getString(R.string.update_history_empty_body),
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp
            )
        } else {
            history.take(5).forEach { record ->
                val (outcome, tone) = when (record.succeeded) {
                                        true -> context.getString(R.string.update_outcome_done) to Accent
                                        false -> context.getString(R.string.update_outcome_failed) to Danger
                                        null -> context.getString(R.string.update_outcome_unknown) to Warn
                }
                val whenLabel = PersianFormat.checkedAtEpoch(
                    record.finishedAtEpochSeconds
                                )?.removePrefix(PersianFormat.CHECKED_LABEL_PREFIX)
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
internal fun UpdateUnifiedRow(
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
    val context = LocalContext.current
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
                                        stateDescription = if (expanded) context.getString(R.string.common_expanded_state) else context.getString(R.string.common_collapsed_state)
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
                                        InfoBadge(open = infoOpen, label = context.getString(R.string.common_info_badge_label, title)) {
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
            // The visible glyph is only «!», so the badge needs a real name: the
            // click label alone is announced only from the actions menu, which
            // leaves a screen-reader user with an unnamed control.
            .semantics { contentDescription = label }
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
internal fun MirrorMenu(
    state: MaintenanceState?,
    checking: Boolean,
    dimmed: Boolean = false,
    onMirror: () -> Unit,
    onMirrorRestore: () -> Unit,
    onAyeneh: () -> Unit
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val dnf = state?.packageManager == "dnf"
    Column(Modifier.fillMaxWidth()) {
        UpdateUnifiedRow(
            title = context.getString(R.string.mirror_title),
                        subtitle = if (dnf) context.getString(R.string.mirror_subtitle_ayeneh) else context.getString(R.string.mirror_subtitle_apt),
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
                    title = context.getString(R.string.mirror_apt_title),
                    value = context.getString(R.string.mirror_apt_absent_dnf),
                    info = context.getString(R.string.mirror_apt_absent_dnf_info)
                )
                HorizontalDivider(color = LineSoft)
            } else {
                if (state?.aptMirrorBackup == true) {
                    val whenLabel = state.aptMirrorBackupEpochSeconds?.let { epoch ->
                                                PersianFormat.checkedAtEpoch(epoch)?.removePrefix(PersianFormat.CHECKED_LABEL_PREFIX)
                    }
                    MirrorStatusRow(
                        title = context.getString(R.string.mirror_backup_title),
                                                value = if (whenLabel != null) context.getString(R.string.mirror_backup_present_when, whenLabel) else context.getString(R.string.mirror_backup_present),
                        valueTone = Accent
                    )
                    HorizontalDivider(color = LineSoft)
                }
                UpdateUnifiedRow(
                    title = context.getString(R.string.mirror_speed_title),
                    subtitle = context.getString(
                        R.string.mirror_current,
                        state?.aptMirror?.let { PersianFormat.latinPhrase(it) }
                            ?: if (checking) context.getString(R.string.mirror_loading)
                            else context.getString(R.string.mirror_not_read)
                    ),
                    info = context.getString(R.string.mirror_speed_info),
                    icon = Icons.Default.Speed,
                    dimmed = dimmed,
                    showChevron = false,
                    onClick = onMirror
                )
                if (state?.aptMirrorBackup == true) {
                    HorizontalDivider(color = LineSoft)
                    UpdateUnifiedRow(
                        title = context.getString(R.string.mirror_restore_title),
                        subtitle = "",
                        info = context.getString(R.string.mirror_restore_info),
                        icon = Icons.Default.History,
                        dimmed = dimmed,
                        onClick = onMirrorRestore
                    )
                }
                HorizontalDivider(color = LineSoft)
            }
            UpdateUnifiedRow(
                                title = if (state?.ayenehInstalled == true) context.getString(R.string.mirror_ayeneh_test_title) else context.getString(R.string.mirror_ayeneh_install_title),
                subtitle = context.getString(
                    R.string.mirror_ayeneh_prefix,
                    when (state?.ayenehInstalled) {
                        true -> context.getString(R.string.mirror_ayeneh_installed)
                        false -> context.getString(R.string.mirror_ayeneh_not_installed)
                        null -> context.getString(R.string.mirror_ayeneh_unchecked)
                    }
                ),
                info = context.getString(
                    R.string.mirror_ayeneh_info,
                    when {
                        state?.ayenehInstalled == true ->
                            context.getString(R.string.mirror_ayeneh_why_installed)
                        state?.gitAvailable == true && state.cargoAvailable == true ->
                            context.getString(R.string.mirror_ayeneh_why_build)
                        state?.ayenehInstalled == false ->
                            context.getString(R.string.mirror_ayeneh_why_missing)
                        else -> context.getString(R.string.mirror_ayeneh_why_check)
                    }
                ),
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
    val context = LocalContext.current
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
                        if (info != null) InfoBadge(open = infoOpen, label = context.getString(R.string.common_info_badge_label, title)) { infoOpen = !infoOpen }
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
internal fun MirrorConfirmation(
    task: MaintenanceTask,
    state: MaintenanceState?,
    probing: Boolean,
    failed: Boolean,
    status: String?,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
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
                    context.getString(R.string.opt_nothing_changed_yet),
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
                context.getString(R.string.opt_fresh_check_loading),
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.weight(1f)
            )
        } else if (failed || state == null) {
            UpdateNotice(
                context.getString(R.string.mirror_fresh_failed_title),
                status ?: context.getString(R.string.opt_fresh_failed_detail)
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    context.getString(R.string.common_retry), color = Accent, fontSize = 13.sp,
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
                        if (blocker != null) UpdateNotice(context.getString(R.string.opt_blocked_title), blocker)
        }
                UpdateNotice(context.getString(R.string.opt_risk_title), task.risk)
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
                    probing -> context.getString(R.string.common_checking_status)
                    task == MaintenanceTask.APT_MIRROR ->
                        context.getString(R.string.mirror_confirm_speed)
                    task == MaintenanceTask.APT_MIRROR_RESTORE ->
                        context.getString(R.string.mirror_confirm_restore)
                    state?.ayenehInstalled == true -> context.getString(R.string.mirror_confirm_ayeneh_speed)
                    else -> context.getString(R.string.mirror_confirm_ayeneh_install)
                },
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(context.getString(R.string.common_cancel), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun MirrorOperationCard(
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
    val context = LocalContext.current
    OperationCardShell(
        task = task, result = result, running = running, checking = checking,
        elapsed = elapsed, log = log, status = status, failed = failed,
        startedAt = startedAt, onRetry = onRetry,
        runningTitle = when (task) {
            MaintenanceTask.APT_MIRROR -> context.getString(R.string.mirror_running_speed)
            MaintenanceTask.APT_MIRROR_RESTORE -> context.getString(R.string.mirror_running_restore)
            else -> context.getString(R.string.mirror_running_ayeneh)
        },
        runningSubtitle = context.getString(R.string.mirror_running_subtitle),
        doneSubtitle = null,
        phaseLabel = if (checking) {
            context.getString(R.string.mirror_phase_fresh)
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
                    context.getString(R.string.mirror_summary_unchanged)
                log.contains("mirror done") ->
                    context.getString(R.string.mirror_summary_done)
                log.contains("mirror restored") ->
                    context.getString(R.string.mirror_summary_restored)
                log.contains("mirror rollback done") ->
                    context.getString(R.string.mirror_summary_rollback)
                log.contains("benchmark complete") ->
                    context.getString(R.string.mirror_summary_benchmark)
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

/** Indeterminate running bar: no invented percentage. */
@Composable
internal fun UpdateRunningBar() {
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
internal fun UpdateMetrics(overview: UpdateOverview) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UpdateMetric(context.getString(R.string.update_metric_installable), overview.installable?.let { PersianFormat.isolate(PersianFormat.digits(it)) } ?: "—")
        UpdateMetric(context.getString(R.string.update_metric_security), overview.security?.let { PersianFormat.isolate(PersianFormat.digits(it)) } ?: "—")
        UpdateMetric(context.getString(R.string.update_metric_download), overview.downloadBytes?.let { PersianFormat.bytes(it) } ?: "—")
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
internal fun UpdateNotice(title: String, detail: String) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MrmAppColors.WarningContainer)
            .border(1.dp, MrmAppColors.WarningLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Warning, context.getString(R.string.common_warning), tint = Warn,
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
internal fun UpdateUnavailableCard(
    title: String, detail: String, tone: Color, onBack: () -> Unit, onRefresh: (() -> Unit)? = null
) {
    val context = LocalContext.current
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
            Text(context.getString(R.string.update_button), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        } else OutlinedButton(
            onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(
                context.getString(R.string.update_back_to_actions), color = TextPrimary, fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** The existing section controls, rendered inside the same sheet as maintenance. */
@Composable
internal fun ServerToolSection(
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
internal fun ResourcesSummary(server: ServerProfile) {
    val context = LocalContext.current
    // Real measured snapshot only; unknown fields stay «بررسی نشده».
    DashboardResourcesCard(
        cpuPercent = server.cpuPercent,
        cpuDetail = listOfNotNull(
            server.cpuCores?.let { context.getString(R.string.resources_cpu_cores, PersianFormat.digits(it)) },
            server.loadAverage?.let {
                context.getString(R.string.resources_load1, PersianFormat.isolate(PersianFormat.digits(String.format(java.util.Locale.US, "%.2f", it))))
            }
        ).joinToString(" · ").ifBlank { context.getString(R.string.resources_unchecked) },
        ramPercent = server.ramPercent,
        ramDetail = PersianFormat.usedOfTotal(server.ramUsedKb, server.ramTotalKb),
        diskPercent = server.diskPercent,
        diskDetail = PersianFormat.usedOfTotal(server.diskUsedKb, server.diskTotalKb)
    )
}

@Composable
internal fun BackupPassphraseFields(
    passphrase: String,
    confirm: String,
    save: Boolean,
    onPassphraseChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onSaveChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PasswordField(
            context.getString(R.string.backup_pass_label), passphrase,
            supporting = context.getString(R.string.backup_pass_supporting),
            onChange = onPassphraseChange
        )
        PasswordField(context.getString(R.string.backup_pass_confirm), confirm, onChange = onConfirmChange)
        Row(
            Modifier.fillMaxWidth().toggleable(value = save, role = Role.Switch) { onSaveChange(it) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                context.getString(R.string.backup_pass_store),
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

@Composable
internal fun DetailRow(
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
                    Icons.Default.ContentCopy, context.getString(R.string.detail_copy_action, label),
                    tint = Muted, modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun taskIcon(task: MaintenanceTask): ImageVector = when (task) {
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

internal fun panelIcon(id: String): ImageVector = when (id) {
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

internal fun tunnelIcon(category: TunnelCategory): ImageVector = when (category) {
    TunnelCategory.REVERSE -> Icons.Default.SwapHoriz
    TunnelCategory.VPN -> Icons.Default.Shield
    TunnelCategory.PROXY -> Icons.Default.Hub
    TunnelCategory.OVERLAY -> Icons.Default.Apps
}

@Composable
internal fun CatalogSearch(
    query: String,
    label: String,
    emptyMessage: String,
    hasResults: Boolean,
    onQueryChange: (String) -> Unit
) {
    val context = LocalContext.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, context.getString(R.string.catalog_clear_search), tint = Muted)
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
                Text(context.getString(R.string.catalog_clear_search), color = Accent)
            }
        }
    }
}

/** Short catalog type per panel, from its real description. */
internal fun panelTypeLabel(context: Context, id: String): String = when (id) {
        "pasarguard" -> context.getString(R.string.panel_type_pasarguard)
        "3x-ui" -> context.getString(R.string.panel_type_threexui)
        "s-ui" -> context.getString(R.string.panel_type_sui)
        "rebecca" -> context.getString(R.string.panel_type_rebecca)
        "marzban" -> context.getString(R.string.panel_type_marzban)
        "hiddify" -> context.getString(R.string.panel_type_hiddify)
        "remnawave" -> context.getString(R.string.panel_type_remnawave)
        "marzneshin" -> context.getString(R.string.panel_type_marzneshin)
        "tx-ui" -> context.getString(R.string.panel_type_txui)
        "outline" -> context.getString(R.string.panel_type_outline)
        "wg-easy" -> context.getString(R.string.panel_type_wgeasy)
        "netbird" -> context.getString(R.string.panel_type_netbird)
        else -> context.getString(R.string.panel_type_generic)
}

/** Small status pill shared by panels, services, backups and maintenance. */
@Composable
internal fun PanelBadge(label: String, color: Color) {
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
internal fun PrecheckResult(panel: PanelInfo, precheck: PanelPrecheck) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DetailRow(context.getString(R.string.precheck_os), precheck.osName ?: context.getString(R.string.precheck_unknown), ltr = true)
        DetailRow(context.getString(R.string.precheck_arch), precheck.arch ?: context.getString(R.string.precheck_unknown), ltr = true)
        DetailRow(
            context.getString(R.string.precheck_access),
            when {
                precheck.isRoot == true -> "root"
                precheck.passwordlessSudo == true -> context.getString(R.string.precheck_sudo_nopass)
                else -> context.getString(R.string.precheck_no_install_access)
            }
        )
        DetailRow(context.getString(R.string.precheck_docker), precheck.dockerVersion ?: context.getString(R.string.precheck_docker_absent), ltr = true)
        DetailRow(context.getString(R.string.precheck_ram), PersianFormat.gib(precheck.ramTotalKb))
        DetailRow(context.getString(R.string.precheck_disk_free), PersianFormat.gib(precheck.diskFreeKb))
        DetailRow(
            context.getString(R.string.precheck_panels),
            if (precheck.existingPanels.isEmpty()) context.getString(R.string.precheck_none) else precheck.existingPanels.joinToString(context.getString(R.string.panel_list_separator)),
            ltr = precheck.existingPanels.isNotEmpty()
        )
        panel.panelPort?.let { port ->
            DetailRow(
                context.getString(R.string.precheck_port),
                if (port in precheck.listeningPorts) context.getString(R.string.precheck_port_busy) else context.getString(R.string.precheck_port_free)
            )
        }
        precheck.blockers(panel).forEach {
            Text(PersianFormat.mixed("✕ $it"), color = Danger, fontSize = 12.sp)
        }
        precheck.warnings(panel).forEach {
            Text(PersianFormat.mixed("⚠ $it"), color = Warn, fontSize = 12.sp)
        }
        if (precheck.blockers(panel).isEmpty()) {
            Text(context.getString(R.string.precheck_ok), color = Accent, fontSize = 12.sp)
        }
    }
}

internal enum class WizardStep { PRECHECK, FORM, CONFIRM, INSTALLING, RESULT }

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
internal suspend fun launchDetached(
    server: ServerProfile, password: String, spec: LaunchSpec
): Result<SshResult> =
    JschSshClient().execWithStdin(server, password, spec.command, spec.stdin)

internal fun launchConfirmed(result: Result<SshResult>): Boolean =
    result.getOrNull()?.let { it.exitCode == 0 && it.stdout.contains("launched") } == true

internal fun launchFailureDetail(context: Context, result: Result<SshResult>): String =
    result.exceptionOrNull()?.message
        ?: result.getOrNull()?.let { r ->
            (r.stderr.ifBlank { r.stdout }).trim().take(300).ifBlank {
                context.getString(
                    R.string.launch_exit_code,
                    PersianFormat.isolate(PersianFormat.digits(r.exitCode))
                )
            }
        }
        ?: context.getString(R.string.launch_ssh_error)

/**
 * Bounded install polling: at most [maxPolls] polls (5s apart, so the
 * default is one hour) and at most [maxFailures] consecutive failed
 * polls. Returns the terminal progress, or null when it gave up — the
 * install itself keeps running detached on the server either way.
 * [pollOnce] returns null on a failed poll.
 */
internal suspend fun pollBounded(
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
internal fun rememberWizardStep(vararg keys: Any?): MutableState<WizardStep> {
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
internal fun WizardFailureRecovery(onEdit: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            context.getString(R.string.wizard_fail_settings_kept),
            color = Muted, fontSize = 12.sp
        )
        OutlinedButton(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = AppControlShape
        ) {
            Text(context.getString(R.string.wizard_back_to_settings), color = TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun TunnelManageActions(
    tunnel: TunnelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    unit: String = TunnelInstall.unitName(tunnel)
) {
    val context = LocalContext.current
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
            output = context.getString(R.string.tunnel_manage_vault_missing)
            return
        }
        running = action
        failed = false
        val started = ops.launch("action:" + action.name, context.getString(R.string.tunnel_manage_op), cancellable = false) {
            val result = JschSshClient().exec(
                server, password, TunnelInstall.manageCommand(tunnel, action, unit)
            )
            running = null
            result.fold(
                { exec ->
                    output = (exec.stdout + exec.stderr).trim()
                        .ifBlank { context.getString(R.string.tunnel_manage_done) }
                    failed = exec.exitCode != 0
                    // D3: the manage command ran; its exit code is the verdict.
                    //noinspection StringFormatMatches
                    if (exec.exitCode == 0) succeed() else fail(error = context.getString(R.string.files_exit_code, exec.exitCode))
                },
                {
                    failed = true
                    output = context.getString(
                        R.string.tunnel_manage_no_reply,
                        it.message ?: it.javaClass.simpleName
                    )
                    fail(it.message ?: context.getString(R.string.tunnel_manage_failed))
                }
            )
        }
        blockedByServerLock(context, started)?.let { message ->
            running = null
            failed = true
            output = message
        }
    }

    confirm?.let { action ->
        ConfirmationDialog(
            title = PersianFormat.mixed("${action.label} ${tunnel.name}"),
            message = if (action == TunnelInstall.ManageAction.STOP) {
                context.getString(R.string.tunnel_stop_confirm)
            } else {
                context.getString(R.string.tunnel_restart_confirm)
            },
            confirmText = action.label,
            onConfirm = { confirm = null; run(action) },
            onDismiss = { confirm = null },
            dismissText = context.getString(R.string.common_dismiss),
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

internal fun randomSecret(): String =
    (UUID.randomUUID().toString() + UUID.randomUUID().toString()).replace("-", "")

@Composable
internal fun ThresholdRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDelta: (Int) -> Unit
) {
    val context = LocalContext.current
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
        ) { Icon(Icons.Default.Remove, context.getString(R.string.threshold_decrease, label), tint = if (canDecrease) TextPrimary else Muted) }
        Text(
            value, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            fontFamily = Mono, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center
        )
        IconButton(
            onClick = { onDelta(1) }, enabled = canIncrease,
            modifier = Modifier.size(48.dp).clip(AppControlShape)
                .background(if (canIncrease) Raised else Surface)
        ) { Icon(Icons.Default.Add, context.getString(R.string.threshold_increase, label), tint = if (canIncrease) TextPrimary else Muted) }
    }
}

/**
 * Copy secrets (tunnel handover keys/tokens) marked sensitive so Android
 * 13+ hides them from the clipboard preview; user-initiated copy only.
 */
internal fun copySensitive(context: android.content.Context, text: String) {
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
            "package:${context.packageName}".toUri()
        )
        if (context !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            settingsError = context.getString(R.string.security_open_settings_failed)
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
            AppHeaderTitle(context.getString(R.string.security_unreadable_title), centered = true)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            context.getString(R.string.security_unreadable_body),
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 440.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            context.getString(R.string.security_recovery_steps),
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
            Text(context.getString(R.string.security_open_settings), fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
internal fun PinField(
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
