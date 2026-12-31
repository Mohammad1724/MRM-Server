package com.mrm.server.ui.optimize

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
import com.mrm.server.AccentSoft
import com.mrm.server.Danger
import com.mrm.server.LineSoft
import com.mrm.server.LivingLine
import com.mrm.server.LivingRaised
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OptimizationStatusCard
import com.mrm.server.OutlinedButton
import com.mrm.server.PanelBadge
import com.mrm.server.Raised
import com.mrm.server.SuccessGreen
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.UpdateNotice
import com.mrm.server.Warn
import com.mrm.server.health.HealthScheduler
import com.mrm.server.model.*
import com.mrm.server.model.MaintenanceFeedback
import com.mrm.server.model.MaintenanceOperationResult
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.OptimizationOutcome
import com.mrm.server.model.PersianFormat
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
import com.mrm.server.ui.optimize.OptimizationActions
import com.mrm.server.ui.optimize.OptimizationOperationCard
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
internal fun OptimizationOperationCard(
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
