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

enum class Screen { SERVERS, ADD, DETAIL, TERMINAL, PANELS, TUNNELS, SETTINGS }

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
    // Honest start: no sample servers or invented health data. The list only
    // contains servers the user actually added in this session (persistence
    // is a later stage), and unknown metrics stay labelled as unchecked.
    var servers by remember { mutableStateOf<List<ServerProfile>>(emptyList()) }
    var selected by remember { mutableStateOf<ServerProfile?>(null) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B0B3B), DeepPurple, Color(0xFF070313))))) {
        CosmicBackground()
        // Keep every screen title below the phone status bar.
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.SERVERS -> ServersScreen(servers, onAdd = { screen = Screen.ADD }) {
                        selected = it; screen = Screen.DETAIL
                    }
                    Screen.ADD -> AddServerScreen(vault) { profile ->
                        servers = servers + profile; selected = profile; screen = Screen.DETAIL
                    }
                    Screen.DETAIL -> selected?.let { ServerDetailScreen(it) { screen = Screen.TERMINAL } }
                        ?: EmptyServersScreen { screen = Screen.ADD }
                    Screen.TERMINAL -> selected?.let { TerminalScreen(it) }
                        ?: EmptyServersScreen { screen = Screen.ADD }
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
                (screen == Screen.SERVERS && (current == Screen.ADD || current == Screen.DETAIL))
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
                                Text(server.panel ?: "پنل بررسی نشده", color = Color(0xFFC4B5FD), fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(PersianFormat.latency(server.latencyMs), color = Color.White, fontSize = 12.sp)
                                Text(server.lastCheckedLabel, color = Color(0xFFA5B4FC), fontSize = 11.sp)
                            }
                        }
                        if (server.diskPercent != null) {
                            Spacer(Modifier.height(8.dp))
                            ResourceBar("دیسک", server.diskPercent)
                        }
                    }
                }
            }
        }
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
private fun QuickAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val content = if (enabled) Color.White else Color.White.copy(alpha = .45f)
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Glass).border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onClick() }.padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, label, tint = content, modifier = Modifier.size(21.dp))
        Text(label, color = content, fontSize = 11.sp)
        if (!enabled) Text("به‌زودی", color = content, fontSize = 9.sp)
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
                        // Only the connection test is known at this point;
                        // metrics/panel stay unknown until a real check runs.
                        val saved = result.fold(
                            { profile.copy(status = ServerStatus.ONLINE, lastCheckedLabel = "تست اتصال موفق بود") },
                            { profile.copy(status = ServerStatus.UNKNOWN, lastCheckedLabel = "تست اتصال ناموفق بود") }
                        )
                        onSaved(saved)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
        ) { Text("اتصال و شناسایی خودکار", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(server.status); Spacer(Modifier.width(10.dp))
            Column {
                Text(server.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("${server.host} · ${server.panel ?: "پنل بررسی نشده"}", color = Color(0xFFC4B5FD), fontSize = 13.sp)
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
                Text(server.latencyMs?.let { PersianFormat.digits(it) } ?: "—", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("میلی‌ثانیه", color = Color(0xFFA5B4FC), fontSize = 12.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("سرویس‌ها", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            // Nothing here is claimed until a real check has run on the server.
            listOf(
                "SSH" to server.lastCheckedLabel,
                "پنل" to (server.panel ?: "بررسی نشده"),
                "تانل" to "بررسی نشده"
            ).forEach { (name, state) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HelpOutline, null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(name, color = Color.White, modifier = Modifier.weight(1f))
                    Text(state, color = Color(0xFFC4B5FD), fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction(Icons.Default.Update, "آپدیت", Modifier.weight(1f), enabled = false) {}
            QuickAction(Icons.Default.Speed, "اپتیمایز", Modifier.weight(1f), enabled = false) {}
            QuickAction(Icons.Default.Backup, "بکاپ", Modifier.weight(1f), enabled = false) {}
            QuickAction(Icons.Default.Terminal, "ترمینال", Modifier.weight(1f), onClick = onTerminal)
        }
        Button(
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Violet,
                contentColor = Color.White,
                disabledContainerColor = Violet.copy(alpha = .55f),
                disabledContentColor = Color.White.copy(alpha = .75f)
            )
        ) {
            Text("نصب پنل تازه (به‌زودی)", color = Color.White.copy(alpha = .75f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun StatTile(label: String, percent: Int?, modifier: Modifier) {
    GlassCard(modifier) {
        Text(label, color = Color(0xFFC4B5FD), fontSize = 12.sp)
        Text(PersianFormat.percent(percent), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        if (percent != null) ResourceBar("", percent)
        else Text("بررسی نشده", color = Color(0xFFA5B4FC), fontSize = 11.sp)
    }
}

@Composable
private fun TerminalScreen(server: ServerProfile) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ترمینال ${server.name}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            GlassCard(Modifier.fillMaxWidth().weight(1f)) {
                Text(
                    "\$ —",
                    color = Color(0xFFA7F3D0), fontSize = 13.sp
                )
            }
        }
        Text("هنوز به SSH زنده وصل نشده؛ خروجی نمونه نمایش داده نمی‌شود. ترمینال کامل در ادامهٔ مرحلهٔ ۱ می‌آید.", color = Color(0xFFA5B4FC), fontSize = 12.sp)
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
