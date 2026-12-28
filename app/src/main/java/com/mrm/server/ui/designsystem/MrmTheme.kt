package com.mrm.server.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em

/**
 * Design System theme entry point. Phase 1 only defines it (and the
 * preview below); existing pages keep their current wiring until the
 * phase that restyles them, so nothing on screen changes yet.
 */
@Composable
fun MrmTheme(
    fontFamily: FontFamily = FontFamily.SansSerif,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = mrmColorScheme(),
        typography = mrmTypography(fontFamily),
        shapes = MrmShapes.Material
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = fontFamily,
                    letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                    lineHeight = 1.5.em
                )
            ) { content() }
        }
    }
}

@Preview(name = "MRM Design System", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MrmDesignSystemPreview() {
    MrmTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MrmColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(MrmSpacing.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.SectionGap)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                Text(
                    "MRM Server",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MrmColors.PrimaryText
                )
                Text(
                    "سیستم طراحی پریمیوم — فاز ۱",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MrmColors.SecondaryText
                )
            }

            SectionHeader(
                title = "وضعیت سرور",
                subtitle = "آخرین بررسی ذخیره شده",
                actionText = "تازه‌سازی",
                onAction = {}
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
            ) {
                MetricCard(
                    label = "پردازنده",
                    value = "۱۰٪",
                    detail = "۴ هسته",
                    status = MrmStatus.Success,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "رم",
                    value = "۱۶٪",
                    detail = "۱٫۲ از ۷٫۷ گیگ",
                    status = MrmStatus.Success,
                    modifier = Modifier.weight(1f)
                )
            }

            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
                    ) {
                        StatusBadge("آنلاین", MrmStatus.Success)
                        StatusBadge("آپدیت آماده است", MrmStatus.Warning)
                        StatusBadge("در حال بررسی", MrmStatus.Running)
                    }
                    ProgressIndicator(label = "پیشرفت تقریبی: ۴۰٪", progress = 0.4f)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
                    ) {
                        PrimaryButton("آپگرید بسته‌ها", onClick = {}, modifier = Modifier.weight(1f))
                        SecondaryButton("آپدیت", onClick = {}, modifier = Modifier.weight(1f))
                    }
                    Row {
                        IconButton(
                            Icons.Default.Refresh,
                            contentDescription = "تازه‌سازی آمار",
                            onClick = {}
                        )
                        IconButton(
                            Icons.Default.Settings,
                            contentDescription = "تنظیمات",
                            onClick = {}
                        )
                    }
                }
            }

            ErrorState(
                title = "عملیات ناموفق بود",
                message = "علت: اتصال به سرور قطع شد. دوباره تلاش کن.",
                onRetry = {}
            )

            EmptyState(
                title = "سروری نیست",
                message = "اولین سرورت را اضافه کن تا وضعیتش اینجا دیده شود.",
                actionText = "افزودن سرور",
                onAction = {}
            )

            LoadingState(message = "در حال بررسی وضعیت سرور…")
        }
    }
}
