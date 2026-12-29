package com.mrm.server.ui.update

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.MaintenanceFeedback
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmShapes
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Creative log view (user-picked mockup 3): progress radar +
 * stage row + live stats. Every number comes from the real log via
 * [MaintenanceFeedback.radar]; unknown values render as «—», the
 * sweep only animates while running, and the raw log stays folded
 * below this card in the caller.
 */
@Composable
fun UpdateRadarCard(
    radar: MaintenanceFeedback.Radar,
    running: Boolean,
    phaseLabel: String,
    elapsedLabel: String,
    failed: Boolean
) {
    Column(
        Modifier.fillMaxWidth().clip(MrmShapes.Card).background(MrmColors.Surface)
            .border(1.dp, MrmColors.BorderSoft, MrmShapes.Card).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("رادار پیشرفت", color = MrmColors.PrimaryText, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(PersianFormat.mixed(phaseLabel), color = MrmColors.SecondaryText, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Text(
                if (radar.progress != null) "پیشرفت تقریبی" else "درصد معلوم نیست",
                color = MrmColors.QuietText, fontSize = 12.sp
            )
        }
        RadarDial(radar, running, failed)
        Text("مرحله‌ها", color = MrmColors.PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        // apt update often finishes between two log polls, so one
        // snapshot can carry every stage at once. The stages are
        // real log evidence; only their reveal steps one by one
        // instead of all ticking in the same frame. A card first
        // shown already finished shows the final state at once.
        val targetIndex = radar.stages.indexOfLast {
            it.state != MaintenanceFeedback.RadarStageState.PENDING
        }
        var shownIndex by remember { mutableIntStateOf(if (running) -1 else targetIndex) }
        LaunchedEffect(targetIndex) {
            if (shownIndex > targetIndex) shownIndex = targetIndex
            while (shownIndex < targetIndex) {
                if (shownIndex >= 0) delay(380)
                shownIndex++
            }
        }
        val shownStages = radar.stages.mapIndexed { index, stage ->
            stage.copy(
                state = when {
                    index < shownIndex -> MaintenanceFeedback.RadarStageState.DONE
                    index == shownIndex && shownIndex < targetIndex ->
                        MaintenanceFeedback.RadarStageState.CURRENT
                    index == shownIndex -> stage.state
                    else -> MaintenanceFeedback.RadarStageState.PENDING
                }
            )
        }
        StagesRow(shownStages)
        Row(
            Modifier.fillMaxWidth().clip(MrmShapes.Card).background(MrmColors.ElevatedSurface)
                .border(1.dp, MrmColors.BorderSoft, MrmShapes.Card).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadarStat(
                radar.sourceCount?.let { PersianFormat.digits(it) } ?: "—", "منبع پاسخ‌داده",
                Modifier.weight(1f), accent = true
            )
            StatDivider()
            RadarStat(
                radar.fetchedLabel?.let { PersianFormat.mixed(it) } ?: "—", "دریافت‌شده",
                Modifier.weight(1f)
            )
            StatDivider()
            RadarStat(PersianFormat.digits(elapsedLabel), "زمان", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).height(34.dp).background(MrmColors.BorderSoft))
}

@Composable
private fun RadarStat(value: String, label: String, modifier: Modifier, accent: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            value,
            color = if (accent) MrmColors.Primary else MrmColors.PrimaryText,
            fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(label, color = MrmColors.SecondaryText, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RadarDial(radar: MaintenanceFeedback.Radar, running: Boolean, failed: Boolean) {
    // Respect the system animator scale (reduce-motion): a static
    // arm and instant progress when animations are off.
    val context = LocalContext.current
    val animatorScale = remember {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        )
    }
    val sweep = if (running && animatorScale > 0f) {
        val transition = rememberInfiniteTransition(label = "radarSweep")
        val angle by transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2_600, easing = LinearEasing), RepeatMode.Restart),
            label = "radarSweepAngle"
        )
        angle
    } else -90f
    val animatedProgress by animateFloatAsState(
        targetValue = radar.progress ?: 0f,
        animationSpec = tween(if (animatorScale > 0f) 600 else 0),
        label = "radarProgress"
    )
    val percentLabel = radar.progress?.let {
        PersianFormat.percent((animatedProgress * 100).toInt())
    } ?: "—"
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(144.dp)
            .semantics { contentDescription = "رادار پیشرفت آپدیت، $percentLabel" },
        contentAlignment = Alignment.Center
    ) {
        val dial = minOf(maxWidth, 144.dp)
        Box(Modifier.size(dial), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 4f
                // Concentric radar rings + cross lines.
                listOf(1f, 0.76f, 0.52f, 0.3f).forEach { fraction ->
                    drawCircle(
                        color = MrmColors.BorderSoft,
                        radius = radius * fraction,
                        center = center,
                        style = Stroke(width = 1.2f)
                    )
                }
                drawLine(MrmColors.BorderSoft, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.2f)
                drawLine(MrmColors.BorderSoft, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1.2f)
                // Sweep wedge trailing the scan arm (running only).
                if (running) {
                    for (step in 0..24) {
                        val alpha = 0.30f * (1f - step / 24f)
                        drawArc(
                            color = MrmColors.Primary.copy(alpha = alpha),
                            startAngle = sweep - step * 2.2f,
                            sweepAngle = 2.2f,
                            useCenter = true,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f)
                        )
                    }
                    val rad = Math.toRadians(sweep.toDouble())
                    drawLine(
                        MrmColors.Primary, center,
                        Offset(center.x + radius * cos(rad).toFloat(), center.y + radius * sin(rad).toFloat()),
                        strokeWidth = 2.4f, cap = StrokeCap.Round
                    )
                }
                // Progress arc from real log markers only.
                radar.progress?.let {
                    drawArc(
                        color = if (failed) MrmColors.Error else MrmColors.Primary,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }
                // Real suite/component dots from apt source lines.
                radar.suites.forEachIndexed { index, _ ->
                    val angle = Math.toRadians(-50.0 + index * 62.0)
                    val orbit = radius * (0.62f + (index % 3) * 0.13f)
                    val dot = Offset(
                        center.x + orbit * cos(angle).toFloat(),
                        center.y + orbit * sin(angle).toFloat()
                    )
                    drawCircle(MrmColors.Primary.copy(alpha = 0.25f), radius = 11f, center = dot)
                    drawCircle(MrmColors.Warning, radius = 4.5f, center = dot)
                }
            }
            // Suite labels beside their dots (real names only).
            radar.suites.forEachIndexed { index, suite ->
                val angle = Math.toRadians(-50.0 + index * 62.0)
                val orbitFraction = 0.62f + (index % 3) * 0.13f
                var x = (dial.value / 2f) * orbitFraction * cos(angle).toFloat()
                var y = (dial.value / 2f) * orbitFraction * sin(angle).toFloat()
                // Keep the label clear of the 56dp center disc: a far
                // suite label used to hide half behind it, and long
                // names reach further inward than their anchor — so
                // the clear radius grows with the label length.
                val fromCenter = Math.hypot(x.toDouble(), y.toDouble()).toFloat()
                val clearRadius = 33f + suite.length * 3.2f
                if (fromCenter < clearRadius) {
                    val scale = clearRadius / fromCenter.coerceAtLeast(1f)
                    x *= scale
                    y *= scale
                }
                // Keep the label inside the dial instead of letting
                // far-side suites spill out of the card.
                val half = dial.value / 2f
                val clampedX = (x + 8f).coerceIn(-half + 4f, half - 56f)
                val clampedY = y.coerceIn(-half + 4f, half - 20f)
                Text(
                    PersianFormat.isolate(suite),
                    color = MrmColors.SecondaryText, fontSize = 12.sp,
                    modifier = Modifier.offset(x = clampedX.dp, y = clampedY.dp)
                )
            }
            Column(
                Modifier.size(56.dp).clip(CircleShape).background(MrmColors.Background)
                    .border(1.5.dp, if (failed) MrmColors.Error else MrmColors.Primary, CircleShape),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(percentLabel, color = MrmColors.PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("اسکن", color = MrmColors.SecondaryText, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StagesRow(stages: List<MaintenanceFeedback.RadarStage>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        stages.forEachIndexed { index, stage ->
            if (index > 0) {
                Box(
                    Modifier.weight(1f).padding(top = 17.dp).height(2.dp)
                        .background(
                            if (stage.state == MaintenanceFeedback.RadarStageState.PENDING)
                                MrmColors.BorderSoft else MrmColors.Primary
                        )
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val border = when (stage.state) {
                    MaintenanceFeedback.RadarStageState.DONE -> MrmColors.Primary
                    MaintenanceFeedback.RadarStageState.CURRENT -> MrmColors.Primary
                    MaintenanceFeedback.RadarStageState.FAILED -> MrmColors.Error
                    MaintenanceFeedback.RadarStageState.PENDING -> MrmColors.Border
                }
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(MrmColors.ElevatedSurface)
                        .border(1.5.dp, border, CircleShape)
                        .semantics { contentDescription = "مرحلهٔ ${stage.label}" },
                    contentAlignment = Alignment.Center
                ) {
                    when (stage.state) {
                        MaintenanceFeedback.RadarStageState.DONE ->
                            Icon(Icons.Default.Check, "تمام شد", tint = MrmColors.Primary, modifier = Modifier.size(18.dp))
                        MaintenanceFeedback.RadarStageState.CURRENT ->
                            CircularProgressIndicator(Modifier.size(18.dp), color = MrmColors.Primary, strokeWidth = 2.dp)
                        MaintenanceFeedback.RadarStageState.FAILED ->
                            Icon(Icons.Default.Warning, "خطا", tint = MrmColors.Error, modifier = Modifier.size(18.dp))
                        MaintenanceFeedback.RadarStageState.PENDING ->
                            Text(PersianFormat.digits(index + 1), color = MrmColors.SecondaryText, fontSize = 12.sp)
                    }
                }
                Text(
                    stage.label,
                    color = if (stage.state == MaintenanceFeedback.RadarStageState.PENDING)
                        MrmColors.SecondaryText else MrmColors.PrimaryText,
                    fontSize = 12.sp,
                    fontWeight = if (stage.state == MaintenanceFeedback.RadarStageState.CURRENT)
                        FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
