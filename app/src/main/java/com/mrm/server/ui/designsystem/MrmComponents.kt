package com.mrm.server.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.IconButton as MaterialIconButton

/**
 * Base components of the MRM Design System (phase 1). Pages are not
 * restyled yet; later phases consume these instead of hand-rolling
 * cards, buttons and states per screen.
 *
 * Accessibility baseline for every component: touch target at least
 * 48dp, Persian content descriptions, status shown with icon + label
 * (never colour alone), text wraps so large system fonts do not clip,
 * and layout uses start/end so RTL stays correct.
 */

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(MrmCardStyles.Padding),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MrmCardStyles.Shape,
        color = if (elevated) MrmColors.ElevatedSurface else MrmColors.Surface,
        contentColor = MrmColors.PrimaryText,
        border = BorderStroke(MrmCardStyles.BorderWidth, MrmColors.BorderSoft),
        shadowElevation = MrmCardStyles.Elevation
    ) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = MrmButtonStyles.Height),
        enabled = enabled && !loading,
        shape = MrmButtonStyles.Shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MrmColors.Primary,
            contentColor = MrmColors.OnPrimary,
            disabledContainerColor = MrmColors.DisabledContainer,
            disabledContentColor = MrmColors.DisabledContent
        ),
        contentPadding = PaddingValues(horizontal = MrmButtonStyles.HorizontalPadding)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(MrmIconSizes.Small)
                    .semantics { contentDescription = "در حال انجام" },
                color = MrmColors.OnPrimary,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.size(MrmSpacing.Xs))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(MrmIconSizes.Medium))
            Spacer(Modifier.size(MrmSpacing.Xs))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, softWrap = true)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    destructive: Boolean = false
) {
    val content = if (destructive) MrmColors.Error else MrmColors.PrimaryText
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MrmButtonStyles.Height),
        enabled = enabled,
        shape = MrmButtonStyles.Shape,
        border = BorderStroke(
            MrmCardStyles.BorderWidth,
            if (enabled) MrmColors.Border else MrmColors.BorderSoft
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = content,
            disabledContentColor = MrmColors.DisabledContent
        ),
        contentPadding = PaddingValues(horizontal = MrmButtonStyles.HorizontalPadding)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(MrmIconSizes.Medium))
            Spacer(Modifier.size(MrmSpacing.Xs))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, softWrap = true)
    }
}

/** Icon-only action; [contentDescription] is mandatory and Persian. */
@Composable
fun IconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MrmColors.PrimaryText
) {
    MaterialIconButton(
        onClick = onClick,
        modifier = modifier.size(MrmIconSizes.TouchTarget),
        enabled = enabled
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(MrmIconSizes.Medium),
            tint = if (enabled) tint else MrmColors.DisabledContent
        )
    }
}

/** Status chip: icon + label, so meaning never depends on colour alone. */
@Composable
fun StatusBadge(
    text: String,
    status: MrmStatus,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    compact: Boolean = false
) {
    val resolvedIcon = icon ?: when (status) {
        MrmStatus.Success -> Icons.Default.CheckCircle
        MrmStatus.Warning -> Icons.Default.Warning
        MrmStatus.Error -> Icons.Default.Error
        MrmStatus.Neutral, MrmStatus.Running -> Icons.Default.Info
    }
    Surface(
        modifier = modifier.semantics { contentDescription = "وضعیت: $text" },
        shape = MrmShapes.Chip,
        color = MrmStatusIndicators.container(status),
        contentColor = MrmStatusIndicators.color(status)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = if (compact) 24.dp else 32.dp)
                .padding(
                    horizontal = if (compact) MrmSpacing.Xs else MrmSpacing.Sm,
                    vertical = if (compact) 2.dp else MrmSpacing.Xxs
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else MrmSpacing.Xxs)
        ) {
            if (status == MrmStatus.Running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(if (compact) 12.dp else 14.dp),
                    color = MrmStatusIndicators.color(status),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    resolvedIcon,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 14.dp else MrmIconSizes.Small)
                )
            }
            Text(
                text,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                softWrap = true,
                modifier = Modifier.widthIn(max = 200.dp)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MrmColors.PrimaryText,
                softWrap = true
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MrmColors.SecondaryText,
                    softWrap = true
                )
            }
        }
        if (actionText != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
            ) {
                Text(actionText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** One measured value with its label; numbers stay monospace and honest. */
@Composable
fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    status: MrmStatus? = null
) {
    PremiumCard(modifier = modifier) {
        Column(
            modifier = Modifier.semantics {
                contentDescription = buildString {
                    append(label); append(": "); append(value)
                    if (detail != null) { append("، "); append(detail) }
                }
            },
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
            ) {
                if (status != null) {
                    Box(
                        Modifier.size(8.dp)
                            .background(MrmStatusIndicators.color(status), MrmShapes.Chip)
                    )
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MrmColors.SecondaryText,
                    softWrap = true
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = MrmColors.PrimaryText,
                softWrap = true
            )
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MrmColors.SecondaryText,
                    softWrap = true
                )
            }
        }
    }
}

/**
 * Determinate when [progress] is known (0f..1f), indeterminate otherwise.
 * The label always says what is happening; a bare bar is never shown.
 */
@Composable
fun ProgressIndicator(
    label: String,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MrmColors.SecondaryText,
            softWrap = true
        )
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MrmColors.Primary,
                trackColor = MrmColors.ElevatedSurface
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MrmColors.Primary,
                trackColor = MrmColors.ElevatedSurface
            )
        }
    }
}

@Composable
fun LoadingState(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(MrmSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        CircularProgressIndicator(
            color = MrmColors.Primary,
            modifier = Modifier.semantics { contentDescription = message }
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MrmColors.SecondaryText,
            textAlign = TextAlign.Center,
            softWrap = true
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(MrmSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(MrmIconSizes.Large),
            tint = MrmColors.SecondaryText
        )
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MrmColors.PrimaryText,
            textAlign = TextAlign.Center,
            softWrap = true
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MrmColors.SecondaryText,
            textAlign = TextAlign.Center,
            softWrap = true
        )
        if (actionText != null && onAction != null) {
            PrimaryButton(actionText, onAction)
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    retryText: String? = "تلاش دوباره",
    onRetry: (() -> Unit)? = null
) {
    PremiumCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = "هشدار",
                    modifier = Modifier.size(MrmIconSizes.Medium),
                    tint = MrmColors.Error
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MrmColors.PrimaryText,
                    softWrap = true
                )
            }
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MrmColors.SecondaryText,
                softWrap = true
            )
            if (retryText != null && onRetry != null) {
                SecondaryButton(retryText, onRetry)
            }
        }
    }
}

/**
 * Confirmation for consequential actions. Destructive confirmations are
 * red and labelled with the action itself, never a bare «بله».
 */
@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "لغو",
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MrmShapes.Dialog,
        containerColor = MrmColors.ElevatedSurface,
        titleContentColor = MrmColors.PrimaryText,
        textContentColor = MrmColors.SecondaryText,
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = "هشدار",
                tint = if (destructive) MrmColors.Error else MrmColors.Warning
            )
        },
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, softWrap = true)
        },
        text = {
            Text(message, style = MaterialTheme.typography.bodyMedium, softWrap = true)
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
            ) {
                Text(
                    confirmText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (destructive) MrmColors.Error else MrmColors.Primary
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
            ) {
                Text(
                    dismissText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MrmColors.SecondaryText
                )
            }
        }
    )
}
