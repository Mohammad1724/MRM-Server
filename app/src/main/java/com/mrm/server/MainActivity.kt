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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.*
import com.mrm.server.security.CredentialVault
import com.mrm.server.ssh.JschSshClient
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
                    Screen.PANELS -> PlaceholderScreen("نصب پنل‌ها", "PasarGuard، 3x-ui، S-UI، Rebecca و Hiddify در مرحلهٔ پنل‌ها می‌آیند.")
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
                Text("در حال اتصال و گرفتن آمار…", color = Color.White, fontWeight = FontWeight.Bold)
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
                    softWrap = true, modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                value, color = Color.White, fontSize = 13.sp,
                softWrap = true, modifier = Modifier.weight(1f)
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
        notice = "در حال اجرا…"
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
private fun PlaceholderScreen(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        GlassCard(Modifier.fillMaxWidth()) { Text(body, color = Color(0xFFDDD6FE)) }
    }
}
