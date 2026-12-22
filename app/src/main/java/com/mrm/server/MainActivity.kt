package com.mrm.server

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.*
import com.mrm.server.security.CredentialVault
import com.mrm.server.ssh.JschSshClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val DeepPurple = Color(0xFF120826)
private val Violet = Color(0xFF7C3AED)
private val NeonBlue = Color(0xFF38BDF8)
private val Glass = Color(0x33FFFFFF)
private val GlassBorder = Color(0x55C4B5FD)
private const val PROFILE_STORE_ID = "server_profiles_v1"

enum class Screen { SERVERS, ADD, EDIT, DETAIL, TERMINAL, PANELS, TUNNELS, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = CredentialVault(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = DeepPurple)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MrmServerApp(vault)
                }
            }
        }
    }
}

@Composable
fun MrmServerApp(vault: CredentialVault) {
    var screen by remember { mutableStateOf(Screen.SERVERS) }
    // Persistent list: profiles (including proxy credentials) are stored
    // only as CredentialVault ciphertext; SSH passwords stay per-server
    // vault entries. No sample servers are ever seeded.
    var servers by remember {
        mutableStateOf(ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID)))
    }
    var selected by remember { mutableStateOf<ServerProfile?>(null) }
    fun persist(updated: List<ServerProfile>) {
        servers = updated
        vault.put(PROFILE_STORE_ID, ServerProfileCodec.encode(updated))
    }
    fun upsert(profile: ServerProfile) {
        persist(if (servers.any { it.id == profile.id }) {
            servers.map { if (it.id == profile.id) profile else it }
        } else servers + profile)
        selected = profile
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B0B3B), DeepPurple, Color(0xFF070313))))) {
        CosmicBackground()
        // Keep every screen title below the phone status bar.
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.SERVERS -> ServersScreen(servers, onAdd = { screen = Screen.ADD }) {
                        selected = it; screen = Screen.DETAIL
                    }
                    Screen.ADD -> AddServerScreen(
                        vault = vault,
                        onBack = { screen = Screen.SERVERS }
                    ) { profile -> upsert(profile); screen = Screen.DETAIL }
                    Screen.EDIT -> selected?.let { current ->
                        AddServerScreen(
                            vault = vault,
                            initial = current,
                            onBack = { screen = Screen.DETAIL }
                        ) { profile -> upsert(profile); screen = Screen.DETAIL }
                    } ?: EmptyServersScreen { screen = Screen.ADD }
                    Screen.DETAIL -> selected?.let { current ->
                        ServerDetailScreen(
                            server = current,
                            vault = vault,
                            onUpdated = { updated -> upsert(updated) },
                            onBack = { screen = Screen.SERVERS },
                            onEdit = { screen = Screen.EDIT },
                            onDelete = {
                                vault.remove(current.id)
                                persist(servers.filterNot { it.id == current.id })
                                selected = null
                                screen = Screen.SERVERS
                            },
                            onTerminal = { screen = Screen.TERMINAL }
                        )
                    } ?: EmptyServersScreen { screen = Screen.ADD }
                    Screen.TERMINAL -> selected?.let { TerminalScreen(it, vault) { screen = Screen.DETAIL } }
                        ?: EmptyServersScreen { screen = Screen.ADD }
                    Screen.PANELS -> PanelsScreen(
                        servers = servers,
                        initialServer = selected,
                        vault = vault,
                        onSelectServer = { selected = it },
                        onAddServer = { screen = Screen.ADD },
                        onServerUpdated = { upsert(it) }
                    )
                    Screen.TUNNELS -> PlaceholderScreen("تانل‌ها", "Backhaul، Rathole، FRP و GOST در مرحلهٔ تانل‌ها می‌آیند.")
                    Screen.SETTINGS -> PlaceholderScreen("تنظیمات", "قفل اثر انگشت، بکاپ رمزگذاری‌شده و هشدارها.")
                }
            }
            // User direction: horizontal bottom glass dock ONLY. It hides
            // on the add-server form and whenever the keyboard is open, so
            // it never covers fields or the submit button.
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (screen != Screen.ADD && screen != Screen.EDIT && !imeVisible) {
                HorizontalDock(screen) { screen = it }
            }
        }
    }
}

@Composable
private fun CosmicBackground() {
    Canvas(Modifier.fillMaxSize()) {
        // Glossy orbs + stars, echoing the approved purple-glass reference.
        drawCircle(Brush.radialGradient(listOf(Color(0xFFA78BFA), Color(0xFF4C1D95), Color.Transparent)), radius = size.minDimension * .42f, center = Offset(size.width * .82f, size.height * .12f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF60A5FA), Color.Transparent)), radius = size.minDimension * .34f, center = Offset(size.width * .08f, size.height * .86f))
        repeat(70) { i ->
            drawCircle(Color.White.copy(alpha = .25f + (i % 5) * .1f), radius = 1.6f, center = Offset((i * 137 % 1000) / 1000f * size.width, (i * 251 % 1000) / 1000f * size.height))
        }
    }
}

@Composable
private fun HorizontalDock(current: Screen, onSelect: (Screen) -> Unit) {
    // One destination per job: the server list is the home screen, so a
    // separate «خانه» item would only duplicate «سرورها».
    val items = listOf(
        Triple(Screen.SERVERS, Icons.Default.Storage, "سرورها"),
        Triple(Screen.PANELS, Icons.Default.Dashboard, "پنل‌ها"),
        Triple(Screen.TUNNELS, Icons.Default.Hub, "تانل‌ها"),
        Triple(Screen.TERMINAL, Icons.Default.Terminal, "ترمینال"),
        Triple(Screen.SETTINGS, Icons.Default.Settings, "تنظیمات")
    )
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth()
            .clip(RoundedCornerShape(32.dp)).background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(32.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        items.forEach { (screen, icon, label) ->
            val active = current == screen ||
                (screen == Screen.SERVERS && current in listOf(Screen.ADD, Screen.EDIT, Screen.DETAIL))
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                    .background(if (active) Color.White else Color.Transparent)
                    .clickable { onSelect(screen) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(icon, label, tint = if (active) Violet else Color.White, modifier = Modifier.size(22.dp))
                Text(label, color = if (active) Violet else Color.White, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: Int = 12,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Glass).border(1.dp, GlassBorder, RoundedCornerShape(20.dp)).padding(contentPadding.dp),
        content = content
    )
}

@Composable
private fun ServersScreen(servers: List<ServerProfile>, onAdd: () -> Unit, onOpen: (ServerProfile) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "سرورها",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            // The empty state already has the one add button; only show
            // this compact add action once the list has servers.
            if (servers.isNotEmpty()) {
                IconButton(
                    onClick = onAdd,
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(Violet)
                ) {
                    Icon(Icons.Default.Add, "افزودن سرور", tint = Color.White)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(servers, key = { it.id }) { server ->
                    GlassCard(Modifier.fillMaxWidth().clickable { onOpen(server) }, contentPadding = 12) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(server.status)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(server.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(server.panelLabel, color = Color(0xFFC4B5FD), fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(PersianFormat.latency(server.latencyMs), color = Color.White, fontSize = 12.sp)
                                Text(server.lastCheckedLabel, color = Color(0xFFA5B4FC), fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniMetric("پردازنده", PersianFormat.percent(server.cpuPercent), Modifier.weight(1f))
                            MiniMetric("رم", PersianFormat.percent(server.ramPercent), Modifier.weight(1f))
                            MiniMetric("دیسک", PersianFormat.percent(server.diskPercent), Modifier.weight(1f))
                        }
                        if (server.diskPercent != null) {
                            Spacer(Modifier.height(6.dp))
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
        modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .07f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, color = Color(0xFFC4B5FD), fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyServersCard(onAdd: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 14) {
        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(64.dp)) {
                listOf(.48f, .35f).forEachIndexed { i, r ->
                    drawCircle(Color(0xFFA78BFA).copy(alpha = .3f + i * .25f), radius = size.minDimension * r, style = Stroke(3f))
                }
                drawCircle(Brush.radialGradient(listOf(Color.White, Violet, Color(0xFF2E1065))), radius = size.minDimension * .15f)
            }
        }
        Text("اولین سرورت را اضافه کن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "نشانی و رمز سرور را بده؛ اتصال را همان‌جا تست می‌کنیم.",
            color = Color(0xFFDDD6FE), fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
        ) { Text("افزودن سرور", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun EmptyServersScreen(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("سرورها", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        EmptyServersCard(onAdd)
    }
}

@Composable
private fun StatusDot(status: ServerStatus) {
    val color = when (status) {
        ServerStatus.ONLINE -> Color(0xFF34D399)
        ServerStatus.WARNING -> Color(0xFFFBBF24)
        ServerStatus.OFFLINE -> Color(0xFFF87171)
        ServerStatus.UNKNOWN -> Color.Gray
    }
    Box(Modifier.size(12.dp).clip(CircleShape).background(color))
}

@Composable
private fun ResourceBar(label: String, percent: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = Color(0xFFDDD6FE), fontSize = 12.sp)
                Text(PersianFormat.percent(percent), color = Color.White, fontSize = 12.sp)
            }
        }
        // Custom bar instead of LinearProgressIndicator: in this RTL layout
        // Alignment.CenterStart is the right edge, so the fill grows from
        // the right (start) towards the left, matching reading direction.
        Box(
            Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = .15f))
        ) {
            Box(
                Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (percent >= 90) Color(0xFFF87171) else NeonBlue)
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
    var password by remember(initial?.id) {
        mutableStateOf(initial?.let { vault.get(it.id) } ?: "")
    }
    var useProxy by remember(initial?.id) { mutableStateOf(initial?.proxy?.enabled == true) }
    var proxyType by remember(initial?.id) {
        mutableStateOf(initial?.proxy?.type?.takeIf { it != ProxyType.NONE } ?: ProxyType.SOCKS5)
    }
    var proxyHost by remember(initial?.id) { mutableStateOf(initial?.proxy?.host ?: "") }
    var proxyPort by remember(initial?.id) { mutableStateOf((initial?.proxy?.port ?: 1080).toString()) }
    var proxyUsername by remember(initial?.id) { mutableStateOf(initial?.proxy?.username ?: "") }
    var proxyPassword by remember(initial?.id) { mutableStateOf(initial?.proxy?.password ?: "") }
    var submitted by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var connectionError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun currentProxy() = ProxyConfig(
        type = if (useProxy) proxyType else ProxyType.NONE,
        host = proxyHost.trim(),
        port = proxyPort.trim().toIntOrNull() ?: 0,
        username = proxyUsername.trim(),
        password = proxyPassword
    )
    val errors = ServerValidation.validateFields(
        name, host, port, username, password, currentProxy(), proxyPort
    )
    fun error(key: String) = if (submitted) errors[key] else null

    fun save(status: ServerStatus, label: String, stats: ServerStats? = null) {
        val identityChanged = initial != null &&
            (initial.host != host.trim() || initial.port != port.trim().toInt() ||
                initial.username != username.trim() || initial.proxy != currentProxy())
        val base = ServerProfile(
            initial?.id ?: UUID.randomUUID().toString(), name.trim(), host.trim(),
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
        vault.put(profile.id, password)
        onSaved(profile)
    }

    BackHandler(enabled = !testing) { onBack() }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                enabled = !testing,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                // RTL: back points right, towards the start edge.
                Icon(Icons.Default.ArrowForward, "برگشت", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (initial == null) "افزودن سرور" else "ویرایش سرور", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (initial == null) "IP و رمز را بده؛ اتصال را همان‌جا تست می‌کنیم." else "تغییرها بعد از تست اتصال ذخیره می‌شوند.",
                    color = Color(0xFFC4B5FD), fontSize = 12.sp
                )
            }
            // Small orb keeps the approved identity without the old
            // screen-eating TAP hero card.
            Canvas(Modifier.size(40.dp)) {
                drawCircle(Color(0xFFA78BFA).copy(alpha = .45f), radius = size.minDimension * .48f, style = Stroke(2.5f))
                drawCircle(Brush.radialGradient(listOf(Color.White, Violet, Color(0xFF2E1065))), radius = size.minDimension * .22f)
            }
        }

        Field(
            label = "نام سرور", value = name, placeholder = "مثلاً فرانکفورت",
            error = error("name"), imeAction = ImeAction.Next
        ) { name = it; connectionError = null }
        Field(
            label = "نشانی IP یا دامنه", value = host,
            placeholder = "مثلاً server.example.com",
            supporting = "بدون http و بدون مسیر",
            error = error("host"), keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next
        ) { host = it; connectionError = null }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(
                label = "پورت SSH", value = port, placeholder = "22",
                supporting = "معمولاً ${PersianFormat.isolate("۲۲")}", error = error("port"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next
            ) { port = it.filter(Char::isDigit).take(5); connectionError = null }
            Field(
                label = "نام کاربری", value = username, placeholder = "root",
                supporting = "معمولاً root", error = error("username"),
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next
            ) { username = it; connectionError = null }
        }
        PasswordField(
            label = "رمز عبور SSH", value = password,
            supporting = "فقط رمزگذاری‌شده روی همین گوشی می‌ماند",
            error = error("password"), imeAction = ImeAction.Done
        ) { password = it; connectionError = null }

        GlassCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("اتصال از طریق پروکسی", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "فقط وقتی اتصال مستقیم به سرور نمی‌رسد",
                        color = Color(0xFFC4B5FD), fontSize = 12.sp
                    )
                }
                Switch(useProxy, { useProxy = it; connectionError = null })
            }
            if (useProxy) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        proxyType == ProxyType.SOCKS5,
                        { proxyType = ProxyType.SOCKS5; connectionError = null },
                        { Text("SOCKS5") }
                    )
                    FilterChip(
                        proxyType == ProxyType.HTTP,
                        { proxyType = ProxyType.HTTP; connectionError = null },
                        { Text("HTTP") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(
                        label = "نشانی پروکسی", value = proxyHost,
                        placeholder = "مثلاً 127.0.0.1", error = error("proxyHost"),
                        modifier = Modifier.weight(2f),
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next
                    ) { proxyHost = it; connectionError = null }
                    Field(
                        label = "پورت پروکسی", value = proxyPort, placeholder = "1080",
                        error = error("proxyPort"), modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next
                    ) { proxyPort = it.filter(Char::isDigit).take(5); connectionError = null }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(
                        label = "نام کاربری پروکسی (اختیاری)", value = proxyUsername,
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next
                    ) { proxyUsername = it; connectionError = null }
                    PasswordField(
                        label = "رمز پروکسی (اختیاری)", value = proxyPassword,
                        error = error("proxyPassword"), modifier = Modifier.weight(1f),
                        imeAction = ImeAction.Done
                    ) { proxyPassword = it; connectionError = null }
                }
            }
        }

        if (submitted && errors.isNotEmpty()) {
            Text(
                "چند فیلد ناقص یا اشتباه است؛ زیر هر فیلد نوشتم چه چیزی را اصلاح کنی.",
                color = Color(0xFFFCA5A5), fontSize = 13.sp
            )
        }
        connectionError?.let {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = 12) {
                Text("اتصال برقرار نشد", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                Text(it, color = Color(0xFFDDD6FE), fontSize = 13.sp)
                Text(
                    "نشانی، پورت، رمز و پروکسی را بررسی کن و دوباره بزن؛ یا سرور را بدون تست ذخیره کن.",
                    color = Color(0xFFC4B5FD), fontSize = 12.sp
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
                        "test", name.trim(), host.trim(), port.trim().toInt(),
                        username.trim(), currentProxy()
                    )
                    scope.launch {
                        // One login both proves the credentials and fills
                        // the dashboard with real stats + panel detection.
                        val result = JschSshClient().fetchStats(profile, password)
                        testing = false
                        result.fold(
                            { save(ServerStatus.ONLINE, checkedNowLabel(), it) },
                            {
                                connectionError =
                                    "سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                                    (it.message ?: it.javaClass.simpleName)
                            }
                        )
                    }
                }
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Violet, contentColor = Color.White,
                disabledContainerColor = Violet.copy(alpha = .65f),
                disabledContentColor = Color.White
            )
        ) {
            if (testing) {
                CircularProgressIndicator(
                    Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(PersianFormat.loading("در حال اتصال و گرفتن آمار…"), color = Color.White, fontWeight = FontWeight.Bold)
            } else {
                Text(
                    if (connectionError == null) "اتصال و شناسایی خودکار" else "تلاش دوباره",
                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold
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
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("ذخیره بدون تست", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
    focusedBorderColor = Violet, unfocusedBorderColor = GlassBorder,
    focusedLabelColor = Color(0xFFC4B5FD), unfocusedLabelColor = Color(0xFFA5B4FC),
    focusedPlaceholderColor = Color.White.copy(alpha = .38f),
    unfocusedPlaceholderColor = Color.White.copy(alpha = .38f),
    focusedSupportingTextColor = Color(0xFFA5B4FC),
    unfocusedSupportingTextColor = Color(0xFFA5B4FC),
    errorTextColor = Color.White,
    errorBorderColor = Color(0xFFF87171),
    errorLabelColor = Color(0xFFFCA5A5),
    errorSupportingTextColor = Color(0xFFFCA5A5),
    errorCursorColor = Color(0xFFF87171),
    cursorColor = NeonBlue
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
        singleLine = true,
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
        singleLine = true,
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
                    tint = Color(0xFFC4B5FD)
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

@Composable
private fun ServerDetailScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onUpdated: (ServerProfile) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTerminal: () -> Unit
) {
    var confirmDelete by remember(server.id) { mutableStateOf(false) }
    BackHandler { onBack() }
    var refreshing by remember(server.id) { mutableStateOf(false) }
    var refreshError by remember(server.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        if (refreshing) return
        val password = vault.get(server.id)
        if (password == null) {
            refreshError = "رمز این سرور روی گوشی پیدا نشد؛ سرور را دوباره اضافه کن."
            return
        }
        refreshing = true
        refreshError = null
        scope.launch {
            val result = JschSshClient().fetchStats(server, password)
            refreshing = false
            result.fold(
                { onUpdated(server.withStats(it, checkedNowLabel())) },
                {
                    refreshError = "آمار تازه گرفته نشد؛ سرور پاسخ نداد یا ورود رد شد. " +
                        "جزئیات فنی: " + (it.message ?: it.javaClass.simpleName)
                }
            )
        }
    }

    // A server saved without the connection test has no stats yet; fetch
    // them once when its page opens instead of showing «—» forever.
    LaunchedEffect(server.id) {
        if (server.cpuPercent == null && server.osName == null) refresh()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) { Icon(Icons.Default.ArrowForward, "برگشت به سرورها", tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            StatusDot(server.status); Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(server.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "\u200F${PersianFormat.isolate(server.host)} · ${server.panelLabel}",
                    color = Color(0xFFC4B5FD), fontSize = 12.sp
                )
                Text(server.lastCheckedLabel, color = Color(0xFFA5B4FC), fontSize = 11.sp)
            }
            IconButton(
                onClick = { refresh() },
                enabled = !refreshing,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                if (refreshing) {
                    CircularProgressIndicator(
                        Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Refresh, "تازه‌سازی آمار", tint = Color.White)
                }
            }
        }

        refreshError?.let {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = 10) {
                Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp)
            }
        }

        // Compact bento tiles: real numbers only, unknown stays «—».
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                "پردازنده", server.cpuPercent,
                PersianFormat.cores(server.cpuCores),
                Modifier.weight(1f)
            )
            StatTile(
                "رم", server.ramPercent,
                PersianFormat.usedOfTotal(server.ramUsedKb, server.ramTotalKb),
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                "دیسک", server.diskPercent,
                PersianFormat.usedOfTotal(server.diskUsedKb, server.diskTotalKb),
                Modifier.weight(1f)
            )
            GlassCard(Modifier.weight(1f), contentPadding = 10) {
                Text("تأخیر SSH", color = Color(0xFFC4B5FD), fontSize = 11.sp)
                Text(
                    PersianFormat.latencyNumber(server.latencyMs),
                    color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold
                )
                Text("میلی‌ثانیه", color = Color(0xFFA5B4FC), fontSize = 11.sp)
            }
        }

        GlassCard(Modifier.fillMaxWidth(), contentPadding = 10) {
            DetailRow("سیستم‌عامل", server.osName ?: "بررسی نشده", ltr = true)
            DetailRow("کرنل", server.kernel ?: "بررسی نشده", ltr = true)
            DetailRow("آپتایم", PersianFormat.uptime(server.uptimeSeconds))
            DetailRow("پنل", server.panelLabel.removePrefix("پنل "), ltr = true)
            DetailRow("SSH", if (server.status == ServerStatus.ONLINE) "متصل" else server.lastCheckedLabel)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f).height(46.dp)) {
                Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ویرایش", color = Color.White, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f).height(46.dp)) {
                Icon(Icons.Default.Delete, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("حذف سرور", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
            }
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("سرور حذف شود؟") },
                text = { Text("«${PersianFormat.isolate(server.name)}» و رمز ذخیره‌شده‌اش از این گوشی حذف می‌شوند. خود سرور و پنلش دست نمی‌خورند.") },
                confirmButton = {
                    TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFF87171)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
                }
            )
        }

        // Only actions that actually work are shown; update / optimize /
        // backup / install return when they are implemented, not as
        // as coming-soon clutter.
        Button(
            onClick = onTerminal,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Violet, contentColor = Color.White
            )
        ) {
            Icon(Icons.Default.Terminal, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("ترمینال", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, ltr: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFC4B5FD), fontSize = 12.sp, modifier = Modifier.width(92.dp))
        if (ltr) {
            // Kernel/OS/panel strings are Latin: force LTR so bidi cannot
            // turn 6.8.0-147-generic into generic-6.8.0-147, and let long
            // values wrap. Persian values (uptime, SSH state, last-checked)
            // must NOT go through this: forcing LTR reversed the uptime
            // phrase on the phone («روز و ۱۵ ساعت ۱۶»).
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    value, color = Color.White, fontSize = 13.sp,
                    softWrap = true, textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                value, color = Color.White, fontSize = 13.sp,
                softWrap = true, textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(label: String, percent: Int?, detail: String?, modifier: Modifier) {
    GlassCard(modifier, contentPadding = 10) {
        Text(label, color = Color(0xFFC4B5FD), fontSize = 11.sp)
        Text(
            PersianFormat.percent(percent),
            color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold
        )
        if (percent != null) ResourceBar("", percent)
        Text(
            detail ?: "بررسی نشده",
            color = Color(0xFFA5B4FC), fontSize = 11.sp
        )
    }
}

@Composable
private fun TerminalScreen(server: ServerProfile, vault: CredentialVault, onBack: () -> Unit) {
    var command by remember(server.id) { mutableStateOf("") }
    // Terminal output is LTR; Persian notices must render in their own
    // RTL paragraph. Mixing them into the LTR output reversed the intro
    // sentence and the exit-code line on the phone.
    var output by remember(server.id) { mutableStateOf("") }
    var notice by remember(server.id) {
        mutableStateOf<String?>("دستور را بنویس و اجرا کن. هر دستور یک اتصال SSH جدا می‌گیرد؛ برنامه‌های تعاملی و دستورهای طولانی اینجا پشتیبانی نمی‌شوند.")
    }
    var running by remember(server.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = !running) { onBack() }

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
        scope.launch {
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
                },
                { e ->
                    output = "$ $cmd"
                    notice = "اجرا نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                }
            )
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack, enabled = !running,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) { Icon(Icons.Default.ArrowForward, "برگشت به سرور", tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ترمینال ${PersianFormat.isolate(server.name)}", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    "اجرای واقعی دستور با ${PersianFormat.isolate("SSH")}؛ با احتیاط، مخصوصاً با کاربر ${PersianFormat.isolate("root")}",
                    color = Color(0xFFFCA5A5), fontSize = 11.sp
                )
            }
        }
        GlassCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 10) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (output.isNotEmpty()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            output,
                            color = Color(0xFFA7F3D0), fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                notice?.let {
                    Text(it, color = Color(0xFFA7F3D0), fontSize = 12.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("uptime", "df -h /", "free -h", "systemctl --failed").forEach { preset ->
                FilterChip(
                    selected = false, enabled = !running,
                    onClick = { command = preset; run(preset) },
                    // Isolate: in the RTL chip the trailing "/" of
                    // "df -h /" is neutral and jumped to the left.
                    label = { Text(PersianFormat.isolate(preset), fontSize = 11.sp) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = command, onValueChange = { command = it },
                    label = { Text("دستور") }, placeholder = { Text("uname -a") },
                    modifier = Modifier.weight(1f), colors = fieldColors(), singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done
                    )
                )
            }
            Button(
                onClick = { run(command) }, enabled = !running && command.isNotBlank(),
                modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
            ) {
                if (running) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("اجرا", color = Color.White, fontWeight = FontWeight.Bold)
                }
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("پنل‌ها", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (server == null) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = 14) {
                Text("اول یک سرور اضافه کن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "پنل روی سرور نصب می‌شود؛ بدون سرور چیزی برای نصب نیست.",
                    color = Color(0xFFDDD6FE), fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onAddServer,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                ) { Text("افزودن سرور", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            return@Column
        }
        if (servers.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                servers.forEach { candidate ->
                    FilterChip(
                        selected = candidate.id == server.id,
                        onClick = {
                            serverId = candidate.id
                            onSelectServer(candidate)
                            openPanelId = null
                            wizardPanelId = null
                        },
                        label = { Text(PersianFormat.isolate(candidate.name), fontSize = 12.sp) }
                    )
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth(), contentPadding = 12) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(server.status)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(server.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "\u200F${PersianFormat.isolate(server.host)} · ${server.panelLabel}",
                        color = Color(0xFFC4B5FD), fontSize = 12.sp
                    )
                }
                Text(server.lastCheckedLabel, color = Color(0xFFA5B4FC), fontSize = 11.sp)
            }
        }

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
        }

        PanelCatalog.all.forEach { panel ->
            val detected = server.panel?.equals(panel.name, ignoreCase = true) == true
            val open = openPanelId == panel.id
            GlassCard(
                Modifier.fillMaxWidth().clickable {
                    openPanelId = if (open) null else panel.id
                },
                contentPadding = 10
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        PersianFormat.isolate(panel.name),
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (detected) {
                        Text(
                            "نصب است", color = Color(0xFF34D399),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                    } else if (!open) {
                        Text(
                            panel.availabilityLabel, color = Color(0xFFA5B4FC), fontSize = 11.sp
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        if (open) "بستن" else "باز کردن",
                        tint = Color(0xFFC4B5FD), modifier = Modifier.size(22.dp)
                    )
                }
                if (open) {
                    // Description only when expanded, with Latin/digit
                    // tokens isolated (۸۰۰۰ / ۲۰۹۵ / ۲۲٫۰۴ reversed raw).
                    Text(
                        PersianFormat.mixed(panel.description),
                        color = Color(0xFFDDD6FE), fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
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

@Composable
private fun PanelDetail(
    panel: PanelInfo,
    server: ServerProfile,
    vault: CredentialVault,
    detected: Boolean,
    onStartWizard: () -> Unit
) {
    var checking by remember(server.id, panel.id) { mutableStateOf(false) }
    var precheck by remember(server.id, panel.id) { mutableStateOf<PanelPrecheck?>(null) }
    var error by remember(server.id, panel.id) { mutableStateOf<String?>(null) }
    var copied by remember(panel.id) { mutableStateOf(false) }
    var showCommand by remember(panel.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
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
        scope.launch {
            val result = JschSshClient().exec(server, password, PanelPrecheckProbe.command)
            checking = false
            result.fold(
                { precheck = PanelPrecheckProbe.parse(it.stdout) },
                { error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                    (it.message ?: it.javaClass.simpleName) }
            )
        }
    }

    // Installed PasarGuard: real management actions instead of the
    // install precheck / official command block.
    if (panel.id == "pasarguard" && detected) {
        PasarGuardManageActions(server = server, vault = vault)
        return
    }
    if (panel.id == "3x-ui" && detected) {
        Text(
            PersianFormat.mixed("3x-ui روی این سرور نصب است؛ نصب دوباره انجام نمی‌شود."),
            color = Color(0xFF34D399), fontSize = 12.sp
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
                color = Color(0xFFFBBF24), fontSize = 12.sp
            )
        }
        OutlinedButton(
            onClick = { runPrecheck() },
            enabled = !checking,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            if (checking) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(PersianFormat.loading("در حال پیش‌بررسی…"), color = Color.White, fontWeight = FontWeight.Bold)
            } else {
                Text("پیش‌بررسی سرور", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        error?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp) }
        precheck?.let { PrecheckResult(panel, it) }

        panel.officialCommand?.let { command ->
            // The raw command is reference material, not the main action:
            // keep it collapsed so it cannot eat half the screen, and cap
            // its height with its own scroll when shown.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp)
                    .clickable { showCommand = !showCommand },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "دستور رسمی نصب", color = Color(0xFFC4B5FD),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (showCommand) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    if (showCommand) "پنهان کردن دستور" else "نمایش دستور",
                    tint = Color(0xFFC4B5FD), modifier = Modifier.size(20.dp)
                )
            }
            if (showCommand) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        command,
                        color = Color(0xFFA7F3D0), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = .35f))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(command))
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(
                        if (copied) "کپی شد" else "کپی دستور",
                        color = Color.White, fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (panel.availability == PanelAvailability.FULL_INSTALL) {
            if (!detected) {
                Button(
                    onClick = onStartWizard,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                ) {
                    Text(PersianFormat.mixed("شروع نصب ${panel.name}"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        } else if (panel.availability == PanelAvailability.PREVIEW_ONLY) {
            Text(
                "نصب خودکار این پنل هنوز داخل اپ نیست؛ فعلاً پیش‌بررسی و دستور رسمی را داری و می‌توانی در ترمینال اجراش کنی.",
                color = Color(0xFFA5B4FC), fontSize = 12.sp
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
    var confirm by remember(server.id) { mutableStateOf<PasarGuardAction?>(null) }
    var running by remember(server.id) { mutableStateOf<PasarGuardAction?>(null) }
    var status by remember(server.id) { mutableStateOf<String?>(null) }
    var log by remember(server.id) { mutableStateOf("") }
    var failed by remember(server.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
        scope.launch {
            val result = JschSshClient().exec(server, password, PasarGuardAction.LOGS.command)
            running = null
            result.fold(
                { r ->
                    log = (r.stdout + r.stderr).trim().takeLast(8_000)
                    failed = log.isBlank()
                    status = if (log.isBlank()) "لاگی برنگشت؛ شاید سرویس پنل بالا نیست."
                    else "آخرین لاگ پنل:"
                },
                { e ->
                    failed = true
                    status = "لاگ گرفته نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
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
        scope.launch {
            val launched = JschSshClient().exec(server, password, PasarGuardManage.launchCommand(action))
            if (launched.isFailure) {
                running = null
                failed = true
                status = "شروع نشد: ${PersianFormat.isolate(launched.exceptionOrNull()?.message ?: "خطای SSH")}"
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
                        return@launch
                    }
                    else -> status = PersianFormat.loading("${action.label} در حال انجام است…")
                }
            }
            running = null
            failed = true
            status = "هنوز تمام نشده؛ کار روی سرور ادامه دارد و لاگش در ${PersianFormat.isolate(PasarGuardManage.logPath(action))} است."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            PersianFormat.mixed("PasarGuard روی این سرور نصب است؛ از اینجا مدیریتش کن."),
            color = Color(0xFF34D399), fontSize = 12.sp
        )
        for (row in PasarGuardAction.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (action in row) {
                    OutlinedButton(
                        onClick = {
                            if (action.needsConfirmation) confirm = action else runLogs()
                        },
                        enabled = running == null,
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        if (running == action) {
                            CircularProgressIndicator(
                                Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(action.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
        status?.let {
            Text(
                it,
                color = if (failed) Color(0xFFFCA5A5) else Color(0xFFA7F3D0),
                fontSize = 12.sp
            )
        }
        if (log.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    log,
                    color = Color(0xFFA7F3D0), fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = .35f))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                )
            }
        }
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(action.label, fontWeight = FontWeight.Bold) },
            text = { Text(PersianFormat.mixed(action.confirmText)) },
            confirmButton = {
                Button(
                    onClick = { confirm = null; runDetached(action) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Violet, contentColor = Color.White
                    )
                ) { Text("انجام بده", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirm = null }) {
                    Text("لغو", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun PrecheckResult(panel: PanelInfo, precheck: PanelPrecheck) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
            Text(PersianFormat.mixed("✕ $it"), color = Color(0xFFFCA5A5), fontSize = 12.sp)
        }
        precheck.warnings(panel).forEach {
            Text(PersianFormat.mixed("⚠ $it"), color = Color(0xFFFBBF24), fontSize = 12.sp)
        }
        if (precheck.blockers(panel).isEmpty()) {
            Text("✓ پیش‌بررسی رد شد؛ مانعی برای نصب نیست.", color = Color(0xFF34D399), fontSize = 12.sp)
        }
    }
}

private enum class WizardStep { PRECHECK, FORM, CONFIRM, INSTALLING, RESULT }

@Composable
private fun PasarGuardWizard(
    server: ServerProfile,
    vault: CredentialVault,
    onClose: () -> Unit,
    onInstalled: (ServerProfile) -> Unit
) {
    val panel = PanelCatalog.byId("pasarguard")!!
    var step by remember(server.id) { mutableStateOf(WizardStep.PRECHECK) }
    var precheck by remember(server.id) { mutableStateOf<PanelPrecheck?>(null) }
    var checking by remember(server.id) { mutableStateOf(false) }
    var domain by remember(server.id) { mutableStateOf("") }
    var database by remember(server.id) { mutableStateOf(PasarGuardDatabase.TIMESCALEDB) }
    var adminUsername by remember(server.id) { mutableStateOf("") }
    var adminPassword by remember(server.id) { mutableStateOf("") }
    var confirmPassword by remember(server.id) { mutableStateOf("") }
    var submitted by remember(server.id) { mutableStateOf(false) }
    var error by remember(server.id) { mutableStateOf<String?>(null) }
    var progress by remember(server.id) {
        mutableStateOf(PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.NOT_STARTED, null, ""))
    }
    var health by remember(server.id) { mutableStateOf<PasarGuardInstall.Health?>(null) }
    var tempKey by remember(server.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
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
        scope.launch {
            val result = JschSshClient().exec(server, password, PanelPrecheckProbe.command)
            checking = false
            result.fold(
                { precheck = PanelPrecheckProbe.parse(it.stdout) },
                { error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                    (it.message ?: it.javaClass.simpleName) }
            )
        }
    }

    LaunchedEffect(server.id) { runPrecheck() }
    BackHandler(enabled = step != WizardStep.INSTALLING) {
        when (step) {
            WizardStep.PRECHECK -> onClose()
            WizardStep.FORM -> step = WizardStep.PRECHECK
            WizardStep.CONFIRM -> step = WizardStep.FORM
            WizardStep.RESULT -> onClose()
            WizardStep.INSTALLING -> Unit
        }
    }

    fun finishChecks(password: String) {
        scope.launch {
            JschSshClient().exec(server, password, PasarGuardInstall.healthCommand)
                .onSuccess { health = PasarGuardInstall.parseHealth(it.stdout) }
            // One-time owner setup key (valid 5 minutes). The admin
            // password itself never leaves the phone vault.
            JschSshClient().exec(server, password, "pasarguard cli generate-temp-key 2>/dev/null || sudo pasarguard cli generate-temp-key 2>/dev/null")
                .onSuccess { r ->
                    tempKey = r.stdout.lineSequence().map { it.trim() }
                        .lastOrNull { it.length >= 16 && it.none(Char::isWhitespace) }
                }
            onInstalled(server.copy(panel = "PasarGuard", panelChecked = true))
            step = WizardStep.RESULT
        }
    }

    fun startInstall() {
        val password = sshPassword() ?: return
        error = null
        // Encrypted handover: admin credentials live only in the vault.
        vault.put("panel_admin_${server.id}", "${options.adminUsername}\n${options.adminPassword}")
        step = WizardStep.INSTALLING
        progress = PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.RUNNING, null, "")
        scope.launch {
            val launched = JschSshClient().exec(server, password, PasarGuardInstall.launchCommand(options))
            if (launched.isFailure) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    (launched.exceptionOrNull()?.message ?: "")
                step = WizardStep.CONFIRM
                return@launch
            }
            // Poll the background install; closing the app does not kill it.
            while (true) {
                delay(5_000)
                val poll = JschSshClient().exec(server, password, PasarGuardInstall.pollCommand)
                val parsed = poll.getOrNull()?.let { PasarGuardInstall.parseProgress(it.stdout) }
                if (parsed != null) progress = parsed
                when (parsed?.state) {
                    PasarGuardInstall.InstallState.DONE -> { finishChecks(password); break }
                    PasarGuardInstall.InstallState.FAILED -> { step = WizardStep.RESULT; break }
                    else -> Unit
                }
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth(), contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    when (step) {
                        WizardStep.PRECHECK, WizardStep.RESULT -> onClose()
                        WizardStep.FORM -> step = WizardStep.PRECHECK
                        WizardStep.CONFIRM -> step = WizardStep.FORM
                        WizardStep.INSTALLING -> Unit
                    }
                },
                enabled = step != WizardStep.INSTALLING,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) { Icon(Icons.Default.ArrowForward, "برگشت", tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("نصب PasarGuard", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    when (step) {
                        WizardStep.PRECHECK -> "گام ۱ از ۳: پیش‌بررسی سرور"
                        WizardStep.FORM -> "گام ۲ از ۳: دامنه و مدیر پنل"
                        WizardStep.CONFIRM -> "گام ۳ از ۳: تأیید نهایی"
                        WizardStep.INSTALLING -> PersianFormat.loading("در حال نصب روی سرور…")
                        WizardStep.RESULT -> "نتیجهٔ نصب"
                    },
                    color = Color(0xFFC4B5FD), fontSize = 12.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        error?.let {
            Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }

        when (step) {
            WizardStep.PRECHECK -> {
                if (checking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(PersianFormat.loading("در حال پیش‌بررسی…"), color = Color.White, fontSize = 13.sp)
                    }
                }
                precheck?.let { result ->
                    PrecheckResult(panel, result)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { step = WizardStep.FORM },
                        enabled = result.blockers(panel).isEmpty(),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Violet, contentColor = Color.White,
                            disabledContainerColor = Violet.copy(alpha = .45f),
                            disabledContentColor = Color.White
                        )
                    ) { Text("ادامه", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (!checking && precheck == null) {
                    OutlinedButton(
                        onClick = { runPrecheck() },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("تلاش دوباره", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            WizardStep.FORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(
                        label = "دامنهٔ پنل (اختیاری)", value = domain,
                        placeholder = "مثلاً panel.example.com",
                        supporting = "با دامنه، گواهی SSL خودکار گرفته می‌شود. بدون دامنه، داشبورد فقط با تونل SSH باز می‌شود.",
                        error = fieldError("domain"),
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next
                    ) { domain = it }
                    Text("پایگاه داده", color = Color(0xFFC4B5FD), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PasarGuardDatabase.entries.forEach { db ->
                            FilterChip(
                                selected = database == db,
                                onClick = { database = db },
                                label = { Text(db.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Field(
                        label = "نام کاربری مدیر پنل", value = adminUsername,
                        placeholder = "مثلاً admin", error = fieldError("adminUsername"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next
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
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("ادامه", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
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
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "نصب‌کنندهٔ رسمی PasarGuard روی سرور اجرا می‌شود و داکر و پنل را نصب می‌کند. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند. چند دقیقه طول می‌کشد.",
                        color = Color(0xFFFBBF24), fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { startInstall() },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("شروع نصب", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
            WizardStep.INSTALLING -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "نصب در پس‌زمینهٔ سرور در حال انجام است؛ هر چند ثانیه وضعیت را می‌گیریم.",
                            color = Color.White, fontSize = 13.sp
                        )
                    }
                    if (progress.logTail.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                progress.logTail.takeLast(3_000),
                                color = Color(0xFFA7F3D0), fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = .35f))
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }
            WizardStep.RESULT -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress.state == PasarGuardInstall.InstallState.DONE) {
                        Text("✓ نصب تمام شد", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        health?.let { h ->
                            DetailRow("فایل‌های پنل", if (h.filesPresent) "هست" else "پیدا نشد")
                            DetailRow("داشبورد", if (h.dashboardReachable) "پاسخ می‌دهد" else "هنوز پاسخ نمی‌دهد")
                            if (h.containers.isNotEmpty()) {
                                DetailRow("کانتینرها", h.containers.joinToString("، "), ltr = true)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("اطلاعات ورود مدیر", color = Color(0xFFC4B5FD), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        DetailRow("نشانی داشبورد", PasarGuardInstall.dashboardUrl(options, server.host), ltr = true)
                        DetailRow("نام کاربری", options.adminUsername, ltr = true)
                        DetailRow("رمز", options.adminPassword, ltr = true)
                        tempKey?.let { key ->
                            DetailRow("کلید ساخت مالک", key, ltr = true)
                            Text(
                                "در صفحهٔ ورود داشبورد «Owner access» و بعد «Create owner» را بزن و این کلید یک‌بارمصرف را با نام کاربری و رمز بالا وارد کن. کلید فقط ۵ دقیقه اعتبار دارد.",
                                color = Color(0xFFFBBF24), fontSize = 12.sp
                            )
                        } ?: Text(
                            "کلید ساخت مالک گرفته نشد؛ در ترمینال سرور دستور pasarguard cli generate-temp-key را اجرا کن و با همان نام کاربری و رمز، مالک را بساز.",
                            color = Color(0xFFFBBF24), fontSize = 12.sp
                        )
                        Text(
                            "نام کاربری و رمز مدیر رمزگذاری‌شده روی گوشی ذخیره شد.",
                            color = Color(0xFFA5B4FC), fontSize = 12.sp
                        )
                    } else {
                        Text("✕ نصب کامل نشد", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        progress.exitCode?.let {
                            Text(PersianFormat.exitCode(it), color = Color(0xFFDDD6FE), fontSize = 12.sp)
                        }
                        if (progress.logTail.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    progress.logTail.takeLast(3_000),
                                    color = Color(0xFFFCA5A5), fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = .35f))
                                        .padding(10.dp)
                                )
                            }
                        }
                        Text(
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(PasarGuardInstall.LOG_PATH)} است.",
                            color = Color(0xFFA5B4FC), fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("بستن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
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
    var step by remember(server.id) { mutableStateOf(WizardStep.PRECHECK) }
    var precheck by remember(server.id) { mutableStateOf<PanelPrecheck?>(null) }
    var checking by remember(server.id) { mutableStateOf(false) }
    // Random port + secret path by default: a predictable panel address
    // is found by scanners within a day.
    var portText by remember(server.id) { mutableStateOf((10000..60000).random().toString()) }
    var webBasePath by remember(server.id) {
        mutableStateOf((1..14).map { "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".random() }.joinToString(""))
    }
    var adminUsername by remember(server.id) { mutableStateOf("") }
    var adminPassword by remember(server.id) { mutableStateOf("") }
    var confirmPassword by remember(server.id) { mutableStateOf("") }
    var submitted by remember(server.id) { mutableStateOf(false) }
    var error by remember(server.id) { mutableStateOf<String?>(null) }
    var progress by remember(server.id) {
        mutableStateOf(PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.NOT_STARTED, null, ""))
    }
    var health by remember(server.id) { mutableStateOf<ThreeXUiInstall.Health?>(null) }
    val scope = rememberCoroutineScope()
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
        scope.launch {
            val result = JschSshClient().exec(server, password, PanelPrecheckProbe.command)
            checking = false
            result.fold(
                { precheck = PanelPrecheckProbe.parse(it.stdout) },
                { error = "پیش‌بررسی انجام نشد؛ سرور پاسخ نداد یا ورود رد شد. جزئیات فنی: " +
                    (it.message ?: it.javaClass.simpleName) }
            )
        }
    }

    LaunchedEffect(server.id) { runPrecheck() }
    BackHandler(enabled = step != WizardStep.INSTALLING) {
        when (step) {
            WizardStep.PRECHECK -> onClose()
            WizardStep.FORM -> step = WizardStep.PRECHECK
            WizardStep.CONFIRM -> step = WizardStep.FORM
            WizardStep.RESULT -> onClose()
            WizardStep.INSTALLING -> Unit
        }
    }

    fun finishChecks(password: String) {
        scope.launch {
            JschSshClient().exec(server, password, ThreeXUiInstall.healthCommand(options))
                .onSuccess { health = ThreeXUiInstall.parseHealth(it.stdout) }
            onInstalled(server.copy(panel = "3x-ui", panelChecked = true))
            step = WizardStep.RESULT
        }
    }

    fun startInstall() {
        val password = sshPassword() ?: return
        error = null
        // Encrypted handover: chosen credentials live in the phone vault
        // (AES-GCM); on the server they only exist in a 0600 file that
        // the install script deletes via trap.
        vault.put(
            "panel_admin_3x-ui_${server.id}",
            "${options.adminUsername}\n${options.adminPassword}\n${options.port}\n${options.normalizedPath}"
        )
        step = WizardStep.INSTALLING
        progress = PasarGuardInstall.InstallProgress(PasarGuardInstall.InstallState.RUNNING, null, "")
        scope.launch {
            val launched = JschSshClient().exec(server, password, ThreeXUiInstall.launchCommand(options))
            if (launched.isFailure) {
                error = "نصب شروع نشد؛ سرور پاسخ نداد. جزئیات فنی: " +
                    (launched.exceptionOrNull()?.message ?: "")
                step = WizardStep.CONFIRM
                return@launch
            }
            // Poll the background install; closing the app does not kill it.
            while (true) {
                delay(5_000)
                val poll = JschSshClient().exec(server, password, ThreeXUiInstall.pollCommand)
                val parsed = poll.getOrNull()?.let { ThreeXUiInstall.parseProgress(it.stdout) }
                if (parsed != null) progress = parsed
                when (parsed?.state) {
                    PasarGuardInstall.InstallState.DONE -> { finishChecks(password); break }
                    PasarGuardInstall.InstallState.FAILED -> { step = WizardStep.RESULT; break }
                    else -> Unit
                }
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth(), contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    when (step) {
                        WizardStep.PRECHECK, WizardStep.RESULT -> onClose()
                        WizardStep.FORM -> step = WizardStep.PRECHECK
                        WizardStep.CONFIRM -> step = WizardStep.FORM
                        WizardStep.INSTALLING -> Unit
                    }
                },
                enabled = step != WizardStep.INSTALLING,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Glass)
                    .border(1.dp, GlassBorder, CircleShape)
            ) { Icon(Icons.Default.ArrowForward, "برگشت", tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    PersianFormat.mixed("نصب 3x-ui"),
                    color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    when (step) {
                        WizardStep.PRECHECK -> "گام ۱ از ۳: پیش‌بررسی سرور"
                        WizardStep.FORM -> "گام ۲ از ۳: پورت، مسیر مخفی و مدیر پنل"
                        WizardStep.CONFIRM -> "گام ۳ از ۳: تأیید نهایی"
                        WizardStep.INSTALLING -> PersianFormat.loading("در حال نصب روی سرور…")
                        WizardStep.RESULT -> "نتیجهٔ نصب"
                    },
                    color = Color(0xFFC4B5FD), fontSize = 12.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        error?.let {
            Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }

        when (step) {
            WizardStep.PRECHECK -> {
                if (checking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            PersianFormat.loading("در حال پیش‌بررسی…"),
                            color = Color.White, fontSize = 13.sp
                        )
                    }
                }
                precheck?.let { result ->
                    PrecheckResult(panel, result)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { step = WizardStep.FORM },
                        enabled = result.blockers(panel).isEmpty(),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Violet, contentColor = Color.White,
                            disabledContainerColor = Violet.copy(alpha = .45f),
                            disabledContentColor = Color.White
                        )
                    ) { Text("ادامه", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (!checking && precheck == null) {
                    OutlinedButton(
                        onClick = { runPrecheck() },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("تلاش دوباره", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            WizardStep.FORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(
                        label = "پورت پنل", value = portText,
                        placeholder = "مثلاً 2053",
                        supporting = "پورت تصادفی امن‌تر است؛ اگر اشغال باشد جلوتر نمی‌رویم.",
                        error = fieldError("port") ?: if (submitted) portBlocker else null,
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next
                    ) { portText = it.filter(Char::isDigit).take(5) }
                    Field(
                        label = "مسیر مخفی پنل", value = webBasePath,
                        placeholder = "مثلاً aB3xY9kLmN2p",
                        supporting = "نشانی پنل همین مسیر را دارد؛ طولانی و تصادفی نگهش دار.",
                        error = fieldError("webBasePath"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next
                    ) { webBasePath = it }
                    Field(
                        label = "نام کاربری مدیر پنل", value = adminUsername,
                        placeholder = "مثلاً admin", error = fieldError("adminUsername"),
                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next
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
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("ادامه", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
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
                    Spacer(Modifier.height(6.dp))
                    Text(
                        PersianFormat.mixed("نصب‌کنندهٔ رسمی 3x-ui روی سرور اجرا می‌شود و سرویس x-ui را نصب می‌کند. نصب در پس‌زمینهٔ سرور ادامه پیدا می‌کند؛ بستن اپ آن را قطع نمی‌کند. چند دقیقه طول می‌کشد."),
                        color = Color(0xFFFBBF24), fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { startInstall() },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("شروع نصب", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
            WizardStep.INSTALLING -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "نصب در پس‌زمینهٔ سرور در حال انجام است؛ هر چند ثانیه وضعیت را می‌گیریم.",
                            color = Color.White, fontSize = 13.sp
                        )
                    }
                    if (progress.logTail.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                progress.logTail.takeLast(3_000),
                                color = Color(0xFFA7F3D0), fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = .35f))
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }
            WizardStep.RESULT -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress.state == PasarGuardInstall.InstallState.DONE) {
                        Text("✓ نصب تمام شد", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        health?.let { h ->
                            DetailRow("فایل‌های پنل", if (h.filesPresent) "هست" else "پیدا نشد")
                            DetailRow(
                                "سرویس پنل",
                                if (h.serviceActive) "فعال است" else "فعال نیست"
                            )
                            DetailRow("داشبورد", if (h.dashboardReachable) "پاسخ می‌دهد" else "هنوز پاسخ نمی‌دهد")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("اطلاعات ورود مدیر", color = Color(0xFFC4B5FD), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        DetailRow(
                            "نشانی پنل",
                            ThreeXUiInstall.dashboardUrl(options, server.host), ltr = true
                        )
                        DetailRow("نام کاربری", options.adminUsername, ltr = true)
                        DetailRow("رمز", options.adminPassword, ltr = true)
                        Text(
                            "نام کاربری، رمز، پورت و مسیر مخفی رمزگذاری‌شده روی گوشی ذخیره شد. پنل فعلاً روی HTTP است؛ برای امنیت، داخل پنل گواهی SSL بگیر و ورود دومرحله‌ای را روشن کن.",
                            color = Color(0xFFFBBF24), fontSize = 12.sp
                        )
                    } else {
                        Text("✕ نصب کامل نشد", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        progress.exitCode?.let {
                            Text(PersianFormat.exitCode(it), color = Color(0xFFDDD6FE), fontSize = 12.sp)
                        }
                        if (progress.logTail.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    progress.logTail.takeLast(3_000),
                                    color = Color(0xFFFCA5A5), fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = .35f))
                                        .padding(10.dp)
                                )
                            }
                        }
                        Text(
                            "لاگ کامل روی سرور در ${PersianFormat.isolate(ThreeXUiInstall.LOG_PATH)} است.",
                            color = Color(0xFFA5B4FC), fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
                    ) { Text("بستن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        GlassCard(Modifier.fillMaxWidth()) { Text(body, color = Color(0xFFDDD6FE)) }
    }
}
