package com.mrm.server

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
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

enum class Screen { HOME, ADD, DETAIL, TERMINAL, PANELS, TUNNELS, SETTINGS }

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
    var screen by remember { mutableStateOf(Screen.HOME) }
    var servers by remember {
        mutableStateOf(
            listOf(
                ServerProfile("fra", "فرانکفورت", "203.0.113.10", status = ServerStatus.ONLINE, cpuPercent = 34, ramPercent = 58, diskPercent = 41, latencyMs = 82, panel = "PasarGuard", lastCheckedLabel = "۲ دقیقه پیش"),
                ServerProfile("teh", "تهران", "198.51.100.20", status = ServerStatus.ONLINE, cpuPercent = 22, ramPercent = 44, diskPercent = 63, latencyMs = 18, panel = null, lastCheckedLabel = "۲ دقیقه پیش"),
                ServerProfile("ams", "هلند", "192.0.2.30", status = ServerStatus.WARNING, cpuPercent = 71, ramPercent = 80, diskPercent = 92, latencyMs = 96, panel = "3x-ui", lastCheckedLabel = "۵ دقیقه پیش"),
                ServerProfile("ist", "استانبول", "192.0.2.40", status = ServerStatus.OFFLINE, lastCheckedLabel = "۱۸ دقیقه پیش پاسخ نداد")
            )
        )
    }
    var selected by remember { mutableStateOf(servers.first()) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B0B3B), DeepPurple, Color(0xFF070313))))) {
        CosmicBackground()
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.HOME -> HomeScreen(servers, onAdd = { screen = Screen.ADD }) {
                        selected = it; screen = Screen.DETAIL
                    }
                    Screen.ADD -> AddServerScreen(vault) { profile ->
                        servers = servers + profile; selected = profile; screen = Screen.DETAIL
                    }
                    Screen.DETAIL -> ServerDetailScreen(selected) { screen = Screen.TERMINAL }
                    Screen.TERMINAL -> TerminalScreen(selected)
                    Screen.PANELS -> PlaceholderScreen("نصب پنل‌ها", "PasarGuard، 3x-ui، S-UI، Rebecca و Hiddify در مرحلهٔ پنل‌ها می‌آیند.")
                    Screen.TUNNELS -> PlaceholderScreen("تانل‌ها", "Backhaul، Rathole، FRP و GOST در مرحلهٔ تانل‌ها می‌آیند.")
                    Screen.SETTINGS -> PlaceholderScreen("تنظیمات", "قفل اثر انگشت، بکاپ رمزگذاری‌شده و هشدارها.")
                }
            }
            // User direction: horizontal bottom glass dock ONLY.
            HorizontalDock(screen) { screen = it }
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
    val items = listOf(
        Triple(Screen.HOME, Icons.Default.Home, "خانه"),
        Triple(Screen.DETAIL, Icons.Default.Storage, "سرورها"),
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
            val active = current == screen || (screen == Screen.DETAIL && current == Screen.ADD)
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
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(Glass).border(1.dp, GlassBorder, RoundedCornerShape(24.dp)).padding(16.dp),
        content = content
    )
}

@Composable
private fun HomeScreen(servers: List<ServerProfile>, onAdd: () -> Unit, onOpen: (ServerProfile) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("صبح بخیر، محمدرضا!", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("همهٔ سرورهایت اینجاست", color = Color(0xFFC4B5FD))
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HealthRing(92)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("سلامت ناوگان", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("۳ سالم · ۱ هشدار · آخرین چک ۲ دقیقه پیش", color = Color(0xFFDDD6FE))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction(Icons.Default.Add, "سرور تازه", Modifier.weight(1f), onAdd)
                QuickAction(Icons.Default.Update, "آپدیت", Modifier.weight(1f)) {}
                QuickAction(Icons.Default.Speed, "اپتیمایز", Modifier.weight(1f)) {}
                QuickAction(Icons.Default.Backup, "بکاپ", Modifier.weight(1f)) {}
            }
        }
        items(servers) { server ->
            GlassCard(Modifier.fillMaxWidth().clickable { onOpen(server) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(server.status)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(server.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(server.panel ?: "بدون پنل", color = Color(0xFFC4B5FD), fontSize = 12.sp)
                    }
                    Text(server.latencyMs?.let { "$it ms" } ?: "—", color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                Text(server.lastCheckedLabel, color = Color(0xFFA5B4FC), fontSize = 12.sp)
                if (server.diskPercent != null) {
                    Spacer(Modifier.height(8.dp))
                    ResourceBar("دیسک", server.diskPercent)
                }
            }
        }
    }
}

@Composable
private fun HealthRing(percent: Int) {
    Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color.White.copy(alpha = .15f), -90f, 360f, false, style = Stroke(10f, cap = StrokeCap.Round))
            drawArc(Brush.linearGradient(listOf(NeonBlue, Violet)), -90f, 360f * percent / 100f, false, style = Stroke(10f, cap = StrokeCap.Round))
        }
        Text("$percent٪", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Glass).border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
            .clickable { onClick() }.padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = Color.White)
        Text(label, color = Color.White, fontSize = 11.sp)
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
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFDDD6FE), fontSize = 12.sp)
            Text("$percent٪", color = Color.White, fontSize = 12.sp)
        }
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
            color = if (percent >= 90) Color(0xFFF87171) else NeonBlue,
            trackColor = Color.White.copy(alpha = .15f)
        )
    }
}

@Composable
private fun AddServerScreen(vault: CredentialVault, onSaved: (ServerProfile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("root") }
    var password by remember { mutableStateOf("") }
    var useProxy by remember { mutableStateOf(false) }
    var proxyType by remember { mutableStateOf(ProxyType.SOCKS5) }
    var proxyHost by remember { mutableStateOf("") }
    var proxyPort by remember { mutableStateOf("1080") }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("افزودن سرور", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        // Large glass card with concentric orb + TAP, from the approved reference.
        GlassCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(150.dp)) {
                    listOf(.48f, .36f, .24f).forEachIndexed { i, r ->
                        drawCircle(Color(0xFFA78BFA).copy(alpha = .25f + i * .2f), radius = size.minDimension * r, style = Stroke(3f))
                    }
                    drawCircle(Brush.radialGradient(listOf(Color.White, Violet, Color(0xFF2E1065))), radius = size.minDimension * .16f)
                }
                Text("TAP", color = Color.White, modifier = Modifier.align(Alignment.BottomCenter))
            }
            Text("اطلاعات سرور", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Field("نام سرور", name) { name = it }
        Field("نشانی IP یا دامنه", host) { host = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field("پورت SSH", port, Modifier.weight(1f)) { port = it }
            Field("نام کاربری", username, Modifier.weight(1f)) { username = it }
        }
        OutlinedTextField(
            password, { password = it }, label = { Text("رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(), colors = fieldColors()
        )
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("اتصال از طریق پروکسی", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("وقتی اتصال مستقیم به سرور نمی‌رسد", color = Color(0xFFC4B5FD), fontSize = 12.sp)
                }
                Switch(useProxy, { useProxy = it })
            }
            if (useProxy) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(proxyType == ProxyType.SOCKS5, { proxyType = ProxyType.SOCKS5 }, { Text("SOCKS5") })
                    FilterChip(proxyType == ProxyType.HTTP, { proxyType = ProxyType.HTTP }, { Text("HTTP") })
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("نشانی پروکسی", proxyHost, Modifier.weight(2f)) { proxyHost = it }
                    Field("پورت", proxyPort, Modifier.weight(1f)) { proxyPort = it }
                }
            }
        }
        message?.let { Text(it, color = Color(0xFFFCA5A5)) }
        Button(
            onClick = {
                val proxy = ProxyConfig(
                    if (useProxy) proxyType else ProxyType.NONE,
                    proxyHost, proxyPort.toIntOrNull() ?: 0
                )
                val errors = ServerValidation.validate(name, host, port, username, proxy)
                if (errors.isNotEmpty()) {
                    message = errors.first()
                } else {
                    val profile = ServerProfile(UUID.randomUUID().toString(), name.trim(), host.trim(), port.toInt(), username.trim(), proxy)
                    if (password.isNotEmpty()) vault.put(profile.id, password)
                    message = "در حال تست اتصال…"
                    scope.launch {
                        val result = JschSshClient().testConnection(profile, password)
                        message = result.fold(
                            { "اتصال برقرار شد: $it" },
                            { "اتصال ناموفق بود؛ سرور ذخیره شد تا بعداً دوباره تست کنی." }
                        )
                        onSaved(profile)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Violet)
        ) { Text("اتصال و شناسایی خودکار", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Text("رمز فقط رمزگذاری‌شده روی همین گوشی می‌ماند.", color = Color(0xFFA5B4FC), fontSize = 12.sp)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
    focusedBorderColor = Violet, unfocusedBorderColor = GlassBorder,
    focusedLabelColor = Color(0xFFC4B5FD), unfocusedLabelColor = Color(0xFFA5B4FC),
    cursorColor = NeonBlue
)

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = modifier, colors = fieldColors(), singleLine = true)
}

@Composable
private fun ServerDetailScreen(server: ServerProfile, onTerminal: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(server.status); Spacer(Modifier.width(10.dp))
            Column {
                Text(server.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("${server.host} · ${server.panel ?: "بدون پنل"}", color = Color(0xFFC4B5FD))
            }
        }
        // Bento tiles with big numbers, per the approved design language.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("پردازنده", server.cpuPercent, Modifier.weight(1f))
            StatTile("رم", server.ramPercent, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("دیسک", server.diskPercent, Modifier.weight(1f))
            GlassCard(Modifier.weight(1f)) {
                Text("تأخیر", color = Color(0xFFC4B5FD), fontSize = 12.sp)
                Text(server.latencyMs?.let { "$it" } ?: "—", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("میلی‌ثانیه", color = Color(0xFFA5B4FC), fontSize = 12.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("سرویس‌ها", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(8.dp))
            listOf("SSH", server.panel ?: "پنل نصب نشده", "تانل تهران ↔ فرانکفورت").forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp)); Text(it, color = Color.White)
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction(Icons.Default.Update, "آپدیت", Modifier.weight(1f)) {}
            QuickAction(Icons.Default.Speed, "اپتیمایز", Modifier.weight(1f)) {}
            QuickAction(Icons.Default.Backup, "بکاپ", Modifier.weight(1f)) {}
            QuickAction(Icons.Default.Terminal, "ترمینال", Modifier.weight(1f), onTerminal)
        }
        Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
            Text("نصب پنل تازه", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun StatTile(label: String, percent: Int?, modifier: Modifier) {
    GlassCard(modifier) {
        Text(label, color = Color(0xFFC4B5FD), fontSize = 12.sp)
        Text(percent?.let { "$it٪" } ?: "—", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        if (percent != null) ResourceBar("", percent)
    }
}

@Composable
private fun TerminalScreen(server: ServerProfile) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ترمینال ${server.name}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            GlassCard(Modifier.fillMaxWidth().weight(1f)) {
                Text(
                    "root@${server.name.lowercase()}:~# uptime\n 11:34:01 up 456 days, load average: 0.42\nroot@${server.name.lowercase()}:~# ▊",
                    color = Color(0xFFA7F3D0), fontSize = 13.sp
                )
            }
        }
        Text("ترمینال کامل در ادامهٔ مرحلهٔ ۱ به SSH زنده وصل می‌شود.", color = Color(0xFFA5B4FC), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Ctrl", "Tab", "↑", "↓", "Esc").forEach {
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Glass).border(1.dp, GlassBorder, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(it, color = Color.White)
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
