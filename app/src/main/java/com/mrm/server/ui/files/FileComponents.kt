package com.mrm.server.ui.files

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mrm.server.R
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.RemoteEntry
import com.mrm.server.model.RemoteEntryKind
import com.mrm.server.ui.designsystem.EmptyState
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmIconSizes
import com.mrm.server.ui.designsystem.MrmShapes
import com.mrm.server.ui.designsystem.MrmSpacing
import com.mrm.server.ui.designsystem.MrmStatus
import com.mrm.server.ui.designsystem.MrmTheme
import com.mrm.server.ui.designsystem.PremiumCard
import com.mrm.server.ui.designsystem.PrimaryButton
import com.mrm.server.ui.designsystem.ProgressIndicator
import com.mrm.server.ui.designsystem.SectionHeader
import com.mrm.server.ui.designsystem.StatusBadge
import com.mrm.server.ui.designsystem.IconButton as MrmIconButton

/**
 * Files presentation (phase 5, 1.4.22) built only from the phase-1
 * Design System, inspired by the user's visual reference (deep
 * navy surfaces, neon-orange accent (1.4.27), typed file icon tiles, search +
 * sort row, breadcrumb bar, per-entry cards, bottom action bar) but
 * adapted to the app's real structure and dock — never a literal copy.
 * These composables receive already-known listing values plus
 * callbacks from FileManagerScreen; they hold no SSH/SFTP, transfer or
 * navigation logic and invent no data: a folder's item count is not
 * known from the listing probe, so it is never shown.
 */

/**
 * Compact top of the files page (1.4.24, user-approved mockup): one
 * header row carries the title, the server name and its IP/address
 * (explicitly requested) plus the honest connection badge, so the
 * server name is said once and the listing starts higher. The status
 * comes from the saved profile's last real check.
 */
@Composable
fun FilesHeader(
    serverName: String,
    hostLabel: String,
    statusLabel: String,
    status: MrmStatus
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                .background(MrmColors.Primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Folder, contentDescription = null,
                tint = MrmColors.OnPrimary, modifier = Modifier.size(28.dp)
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
        ) {
            Text(
                stringResource(R.string.files_header_title),
                style = MaterialTheme.typography.titleLarge,
                color = MrmColors.PrimaryText, softWrap = true
            )
            Text(
                PersianFormat.mixed(
                    serverName + " · " + PersianFormat.isolate(hostLabel)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MrmColors.SecondaryText,
                fontFamily = FontFamily.Monospace, softWrap = true
            )
        }
        StatusBadge(statusLabel, status)
    }
}

/**
 * Thin disk strip under the header (1.4.24): real percent + free
 * space from the listing probe in one row over a slim bar; omitted
 * entirely when the probe reported no disk figures. The current
 * path lives only in the breadcrumb below, never repeated here.
 */
@Composable
fun FileDiskBar(diskPercent: Int?, diskLabel: String?) {
    val context = LocalContext.current
    if (diskPercent == null && diskLabel == null) return
    PremiumCard(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = MrmSpacing.Sm, vertical = MrmSpacing.Xs
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) {
                Text(
                    diskPercent?.let {
                        stringResource(R.string.files_disk_full, PersianFormat.percent(it))
                    } ?: stringResource(R.string.files_disk_unknown),
                    style = MaterialTheme.typography.labelLarge,
                    color = MrmColors.PrimaryText, softWrap = true,
                    modifier = Modifier.weight(1f)
                )
                if (diskLabel != null) {
                    Text(
                        diskLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MrmColors.SecondaryText, softWrap = true
                    )
                }
            }
            if (diskPercent != null) {
                LinearProgressIndicator(
                    progress = { diskPercent.coerceIn(0, 100) / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .semantics {
                            contentDescription =
                                context.getString(R.string.files_disk_full, PersianFormat.percent(diskPercent))
                        },
                    color = if (diskPercent >= 90) {
                        MrmColors.Warning
                    } else {
                        MrmColors.Primary
                    },
                    trackColor = MrmColors.ElevatedSurface
                )
            }
        }
    }
}

@Composable
fun FileSearchBar(value: String, onValueChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        placeholder = { Text(stringResource(R.string.files_search_placeholder)) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = MrmColors.SecondaryText)
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                MrmIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = stringResource(R.string.files_clear_search),
                    onClick = { onValueChange("") },
                    tint = MrmColors.SecondaryText
                )
            }
        } else null,
        singleLine = true,
        shape = MrmShapes.Control,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MrmColors.Surface,
            unfocusedContainerColor = MrmColors.Surface,
            disabledContainerColor = MrmColors.Surface,
            focusedBorderColor = MrmColors.Primary,
            unfocusedBorderColor = MrmColors.Border,
            focusedPlaceholderColor = MrmColors.SecondaryText,
            unfocusedPlaceholderColor = MrmColors.SecondaryText,
            focusedTextColor = MrmColors.PrimaryText,
            unfocusedTextColor = MrmColors.PrimaryText
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    )
}

/** Real sort modes (name/size/date) plus the hidden-files filter. */
@Composable
fun FileSortRow(
    sortMode: String,
    onSort: (String) -> Unit,
    showHidden: Boolean,
    onToggleHidden: () -> Unit,
    enabled: Boolean
) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
    ) {
        Icon(
            Icons.Default.Sort, contentDescription = stringResource(R.string.files_sort_desc),
            tint = MrmColors.SecondaryText,
            modifier = Modifier.size(MrmIconSizes.Medium)
        )
            listOf(
                "name" to stringResource(R.string.files_sort_name),
                "size" to stringResource(R.string.files_sort_size),
                "date" to stringResource(R.string.files_sort_date)
            ).forEach { (id, label) ->
                FilterChip(
                    selected = sortMode == id,
                    onClick = { onSort(id) },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                        .semantics {
                            contentDescription = context.getString(R.string.files_sort_by, label)
                            selected = sortMode == id
                        },
                    label = { Text(label, softWrap = true) },
                    colors = fileChipColors()
                )
            }
            FilterChip(
                selected = showHidden,
                onClick = onToggleHidden,
                enabled = enabled,
                modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                    .semantics {
                        contentDescription = context.getString(R.string.files_show_hidden_desc)
                        selected = showHidden
                    },
                leadingIcon = {
                    Icon(
                        if (showHidden) Icons.Default.Visibility
                        else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(MrmIconSizes.Small)
                    )
                },
                label = { Text(stringResource(R.string.files_hidden_chip), softWrap = true) },
                colors = fileChipColors()
            )
    }
}

@Composable
private fun fileChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MrmColors.Surface,
    labelColor = MrmColors.SecondaryText,
    iconColor = MrmColors.SecondaryText,
    selectedContainerColor = MrmColors.ElevatedSurface,
    selectedLabelColor = MrmColors.PrimaryText,
    selectedLeadingIconColor = MrmColors.PrimaryText,
    disabledContainerColor = MrmColors.Surface,
    disabledLabelColor = MrmColors.DisabledContent
)

/**
 * Breadcrumb bar: back to the parent (when there is one), then the
 * real path segments; the current segment is highlighted and every
 * segment is a 48dp target that loads that folder.
 */
@Composable
fun FileBreadcrumb(
    countLabel: String?,
    crumbs: List<Pair<String, String>>,
    showRoot: Boolean,
    canGoBack: Boolean,
    enabled: Boolean,
    onCrumb: (String) -> Unit,
    onRoot: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    PremiumCard(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = MrmSpacing.Xs, vertical = MrmSpacing.Xxs
        )
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            if (canGoBack) {
                Box(
                    Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MrmColors.ElevatedSurface)
                        .clickable(enabled = enabled, role = Role.Button) { onBack() }
                        .padding(horizontal = MrmSpacing.Sm)
                        .semantics { contentDescription = context.getString(R.string.files_parent_desc) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.files_parent),
                        style = MaterialTheme.typography.labelLarge,
                        color = MrmColors.PrimaryText, softWrap = true
                    )
                }
            }
            // Path order is LTR (root → current) even inside the RTL
            // page, so «where am I» reads in one direction.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
                ) {
                    Icon(
                        Icons.Default.Home, contentDescription = stringResource(R.string.files_home_desc),
                        tint = MrmColors.Primary,
                        modifier = Modifier.size(MrmIconSizes.Medium)
                    )
                    crumbs.forEachIndexed { index, (label, target) ->
                        val isCurrent = index == crumbs.lastIndex
                        Text(
                            "/",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MrmColors.SecondaryText
                        )
                        Box(
                            Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isCurrent) MrmColors.PrimaryContainer
                                    else Color.Transparent
                                )
                                .clickable(
                                    enabled = enabled && !isCurrent,
                                    role = Role.Button
                                ) { onCrumb(target) }
                                .padding(horizontal = MrmSpacing.Sm)
                                .semantics {
                                    contentDescription =
                                        if (isCurrent) {
                                            context.getString(R.string.files_current_folder, label)
                                        } else {
                                            context.getString(R.string.files_go_to, label)
                                        }
                                    selected = isCurrent
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                PersianFormat.mixed(label),
                                style = if (isCurrent) {
                                    MaterialTheme.typography.labelLarge
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = if (isCurrent) MrmColors.Success
                                else MrmColors.SecondaryText,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (showRoot) {
                        Text(
                            "/",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MrmColors.SecondaryText
                        )
                        Box(
                            Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    enabled = enabled, role = Role.Button
                                ) { onRoot() }
                                .padding(horizontal = MrmSpacing.Sm)
                                .semantics {
                                    contentDescription = context.getString(R.string.files_root_desc)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                stringResource(R.string.files_root),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MrmColors.SecondaryText, maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (countLabel != null) {
                Text(
                    countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MrmColors.SecondaryText, softWrap = true
                )
            }
        }
    }
}

private fun fileKindLabel(context: Context, entry: RemoteEntry): String = when {
    entry.isDirectory -> context.getString(R.string.files_kind_folder)
    entry.kind == RemoteEntryKind.SYMLINK -> context.getString(R.string.files_kind_symlink)
    entry.extension in setOf("zip", "tar", "gz", "xz", "bz2", "7z", "rar") ->
        context.getString(R.string.files_kind_archive)
    entry.extension in setOf("jpg", "jpeg", "png", "gif", "webp", "svg") -> context.getString(R.string.files_kind_image)
    entry.extension in setOf("mp4", "mkv", "mov", "avi", "webm") -> context.getString(R.string.files_kind_video)
    entry.extension in setOf("mp3", "wav", "ogg", "flac") -> context.getString(R.string.files_kind_audio)
    entry.extension in setOf("json", "yml", "yaml", "toml", "ini", "conf", "env") ->
        context.getString(R.string.files_kind_config)
    entry.extension in setOf("sh", "py", "kt", "js", "ts", "php", "rb", "go") ->
        context.getString(R.string.files_kind_code)
    entry.extension in setOf("log", "txt", "md") -> context.getString(R.string.files_kind_text)
    entry.extension == "pdf" -> "PDF"
    entry.extension in setOf("db", "sqlite", "sqlite3") -> context.getString(R.string.files_kind_database)
    entry.extension.isNotEmpty() ->
        PersianFormat.mixed(context.getString(R.string.files_kind_extension, entry.extension.uppercase()))
    else -> context.getString(R.string.files_kind_file)
}

private fun fileEntryIcon(entry: RemoteEntry): ImageVector = when {
    entry.isDirectory -> Icons.Default.Folder
    entry.kind == RemoteEntryKind.SYMLINK -> Icons.Default.Link
    entry.extension in setOf("jpg", "jpeg", "png", "gif", "webp", "svg") ->
        Icons.Default.Image
    entry.extension in setOf("mp4", "mkv", "mov", "avi", "webm") ->
        Icons.Default.Movie
    entry.extension in setOf("mp3", "wav", "ogg", "flac") ->
        Icons.Default.AudioFile
    entry.extension in setOf("zip", "tar", "gz", "xz", "bz2", "7z", "rar") ->
        Icons.Default.Archive
    entry.extension in setOf("json", "yml", "yaml", "toml", "ini", "conf", "env") ->
        Icons.Default.Settings
    entry.extension in setOf("sh", "py", "kt", "js", "ts", "php", "rb", "go") ->
        Icons.Default.Code
    entry.extension in setOf("log", "txt", "md") -> Icons.Default.Article
    entry.extension == "pdf" -> Icons.Default.PictureAsPdf
    entry.extension in setOf("db", "sqlite", "sqlite3") -> Icons.Default.Storage
    else -> Icons.Default.InsertDriveFile
}

/** Token-only type tints (reference-inspired, no new palette colours). */
private fun fileIconColors(entry: RemoteEntry): Pair<Color, Color> = when {
    entry.isDirectory -> MrmColors.Warning to MrmColors.Background
    entry.kind == RemoteEntryKind.SYMLINK ->
        MrmColors.ElevatedSurface to MrmColors.SecondaryText
    entry.extension in setOf("zip", "tar", "gz", "xz", "bz2", "7z", "rar") ->
        MrmColors.Warning to MrmColors.Background
    entry.extension == "pdf" -> MrmColors.Error to MrmColors.PrimaryText
    entry.extension in setOf(
        "jpg", "jpeg", "png", "gif", "webp", "svg",
        "json", "yml", "yaml", "toml", "ini", "conf", "env",
        "sh", "py", "kt", "js", "ts", "php", "rb", "go"
    ) -> MrmColors.Primary to MrmColors.OnPrimary
    else -> MrmColors.ElevatedSurface to MrmColors.SecondaryText
}

/**
 * One file/folder card. Folder item counts are not reported by the
 * listing probe, so folders show kind + modified date only; files
 * show kind + real size + modified date.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileEntryCard(
    entry: RemoteEntry,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenu: () -> Unit
) {
    val context = LocalContext.current
    val (tileColor, iconTint) = fileIconColors(entry)
    val kindLabel = fileKindLabel(context, entry)
    Row(
        Modifier.fillMaxWidth()
            .clip(MrmShapes.Card)
            .background(if (selected) MrmColors.ElevatedSurface else MrmColors.Surface)
            .border(
                1.dp,
                if (selected) MrmColors.Primary else MrmColors.BorderSoft,
                MrmShapes.Card
            )
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = MrmSpacing.Sm, vertical = MrmSpacing.Xs)
            .semantics {
                contentDescription =
                    "$kindLabel ${entry.name}" +
                        if (selected) context.getString(R.string.files_a11y_selected_suffix) else ""
                stateDescription = if (selected) context.getString(R.string.files_a11y_selected)
                    else context.getString(R.string.files_a11y_unselected)
                this.selected = selected
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                .background(tileColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fileEntryIcon(entry), contentDescription = null,
                tint = iconTint, modifier = Modifier.size(28.dp)
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)
        ) {
            Text(
                PersianFormat.mixed(entry.name),
                style = MaterialTheme.typography.titleSmall,
                color = MrmColors.PrimaryText,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                PersianFormat.mixed(
                    if (entry.isDirectory ||
                        entry.kind == RemoteEntryKind.SYMLINK
                    ) {
                        "$kindLabel · " +
                            PersianFormat.fileListMeta(entry.modifiedEpochSeconds)
                    } else {
                        "$kindLabel · ${PersianFormat.bytes(entry.sizeBytes)} · " +
                            PersianFormat.fileListMeta(entry.modifiedEpochSeconds)
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MrmColors.SecondaryText, softWrap = true
            )
        }
        MrmIconButton(
            icon = Icons.Default.MoreVert,
            contentDescription = context.getString(R.string.files_actions_desc, kindLabel, entry.name),
            onClick = onMenu,
            enabled = enabled,
            tint = MrmColors.SecondaryText
        )
    }
}

@Composable
private fun FileActionTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    primary: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val content = when {
        !enabled -> MrmColors.DisabledContent
        primary -> MrmColors.OnPrimary
        destructive -> MrmColors.Error
        else -> MrmColors.PrimaryText
    }
    Column(
        Modifier.widthIn(min = if (primary) 116.dp else 64.dp).heightIn(min = 60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    primary && enabled -> MrmColors.Primary
                    primary -> MrmColors.DisabledContainer
                    destructive && enabled -> MrmColors.ErrorContainer
                    else -> MrmColors.ElevatedSurface
                }
            )
            .border(
                1.dp,
                if (primary) Color.Transparent else MrmColors.BorderSoft,
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, role = Role.Button) { onClick() }
            .padding(horizontal = MrmSpacing.Sm, vertical = MrmSpacing.Xs)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon, contentDescription = null, tint = content,
            modifier = Modifier.size(MrmIconSizes.Medium)
        )
        Spacer(Modifier.height(MrmSpacing.Xxs))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = content, softWrap = true, textAlign = TextAlign.Center
        )
    }
}

/**
 * Bottom action bar (the app's own dock stays below it). With a
 * selection it carries copy/move/rename/download/properties/delete;
 * without one it carries create-new (folder/upload), refresh. Delete
 * itself still goes through the existing irreversible confirmation.
 */
@Composable
fun FileActionBar(
    selectedName: String?,
    canDownload: Boolean,
    enabled: Boolean,
    onNewFolder: () -> Unit,
    onUpload: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDownload: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit,
    onClearSelection: () -> Unit
) {
    var createMenuOpen by remember { mutableStateOf(false) }
    PremiumCard(
        Modifier.fillMaxWidth(),
        elevated = true,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(MrmSpacing.Sm)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
            if (selectedName != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
                ) {
                    Text(
                        PersianFormat.mixed(stringResource(R.string.files_selected, selectedName)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MrmColors.PrimaryText, softWrap = true,
                        modifier = Modifier.weight(1f)
                    )
                    MrmIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = stringResource(R.string.files_clear_selection_desc),
                        onClick = onClearSelection,
                        enabled = enabled,
                        tint = MrmColors.SecondaryText
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) {
                Box {
                    FileActionTile(
                        icon = Icons.Default.KeyboardArrowDown,
                        label = stringResource(R.string.files_new_action),
                        enabled = enabled,
                        primary = true
                    ) { createMenuOpen = true }
                    DropdownMenu(
                        expanded = createMenuOpen,
                        onDismissRequest = { createMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_new_folder)) },
                            leadingIcon = {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                            },
                            onClick = {
                                createMenuOpen = false
                                onNewFolder()
                            },
                            modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_upload_file)) },
                            leadingIcon = {
                                Icon(Icons.Default.Upload, contentDescription = null)
                            },
                            onClick = {
                                createMenuOpen = false
                                onUpload()
                            },
                            modifier = Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                        )
                    }
                }
                if (selectedName != null) {
                    FileActionTile(
                        Icons.Default.ContentCopy, stringResource(R.string.files_action_copy), enabled, onClick = onCopy
                    )
                    FileActionTile(
                        Icons.Default.DriveFileMove, stringResource(R.string.files_action_move), enabled, onClick = onMove
                    )
                    FileActionTile(
                        Icons.Default.DriveFileRenameOutline, stringResource(R.string.files_action_rename), enabled,
                        onClick = onRename
                    )
                    if (canDownload) {
                        FileActionTile(
                            Icons.Default.Download, stringResource(R.string.files_action_download), enabled,
                            onClick = onDownload
                        )
                    }
                    FileActionTile(
                        Icons.Default.Info, stringResource(R.string.files_action_properties), enabled, onClick = onProperties
                    )
                    FileActionTile(
                        Icons.Default.Delete, stringResource(R.string.files_action_delete), enabled,
                        destructive = true, onClick = onDelete
                    )
                } else {
                    FileActionTile(
                        Icons.Default.Upload, stringResource(R.string.files_action_upload), enabled, onClick = onUpload
                    )
                    FileActionTile(
                        Icons.Default.CreateNewFolder, stringResource(R.string.files_new_folder), enabled,
                        onClick = onNewFolder
                    )
                    FileActionTile(
                        Icons.Default.Refresh, stringResource(R.string.files_action_refresh), enabled, onClick = onRefresh
                    )
                }
            }
        }
    }
}

@Composable
fun FileClipboardBar(
    name: String,
    move: Boolean,
    enabled: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    PremiumCard(Modifier.fillMaxWidth(), elevated = true) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            Icon(
                if (move) Icons.Default.ContentCut else Icons.Default.ContentCopy,
                contentDescription = null, tint = MrmColors.Primary,
                modifier = Modifier.size(MrmIconSizes.Medium)
            )
            Text(
                PersianFormat.mixed(
                    if (move) stringResource(R.string.files_clipboard_move, name)
                    else stringResource(R.string.files_clipboard_copy, name)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MrmColors.PrimaryText, softWrap = true,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(stringResource(R.string.files_paste), onPaste, enabled = enabled)
            MrmIconButton(
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.files_clear_selection_desc),
                onClick = onCancel,
                enabled = enabled,
                tint = MrmColors.SecondaryText
            )
        }
    }
}

@Composable
fun FileTransferCard(
    label: String,
    doneBytes: Long,
    totalBytes: Long?,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    PremiumCard(Modifier.fillMaxWidth(), elevated = true) {
        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
            ) {
                Text(
                    PersianFormat.mixed(label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MrmColors.PrimaryText, softWrap = true,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier.heightIn(min = MrmSpacing.MinTouchTarget)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(role = Role.Button) { onCancel() }
                        .padding(horizontal = MrmSpacing.Sm)
                        .semantics { contentDescription = context.getString(R.string.files_cancel_move_desc) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.files_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = MrmColors.Error
                    )
                }
            }
            ProgressIndicator(
                label = if (totalBytes != null && totalBytes > 0) {
                    stringResource(R.string.files_progress_of, PersianFormat.bytes(doneBytes), PersianFormat.bytes(totalBytes))
                } else {
                    PersianFormat.bytes(doneBytes)
                },
                progress = if (totalBytes != null && totalBytes > 0) {
                    (doneBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
            )
        }
    }
}

@Composable
fun FilesSectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MrmColors.PrimaryText, softWrap = true,
        modifier = Modifier.fillMaxWidth().padding(top = MrmSpacing.Xxs)
    )
}

@Composable
fun FilesEmptyState(
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    PremiumCard(Modifier.fillMaxWidth()) {
        EmptyState(
            title = title,
            message = message,
            icon = Icons.Default.FolderOpen,
            actionText = actionText,
            onAction = onAction
        )
    }
}

@Preview(name = "MRM Files", showBackground = true, backgroundColor = 0xFF060B18)
@Composable
private fun FilesPreview() {
    // Sample values live only in this preview; the real screen is fed
    // by the server's real directory listing probe.
    MrmTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                Modifier.fillMaxSize().background(MrmColors.Background)
                    .verticalScroll(rememberScrollState())
                    .padding(MrmSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(MrmSpacing.Sm)
            ) {
                FilesHeader(
                    serverName = stringResource(R.string.files_preview_server),
                    hostLabel = "example.com:22",
                    statusLabel = stringResource(R.string.files_preview_online),
                    status = MrmStatus.Success
                )
                FileDiskBar(
                    diskPercent = 30,
                    diskLabel = stringResource(R.string.files_preview_disk)
                )
                FileSearchBar(value = "", onValueChange = {}, enabled = true)
                FileSortRow(
                    sortMode = "name", onSort = {},
                    showHidden = true, onToggleHidden = {}, enabled = true
                )
                FileBreadcrumb(
                    countLabel = stringResource(R.string.files_preview_count),
                    crumbs = listOf(stringResource(R.string.files_preview_home) to "~", "root" to "/root"),
                    showRoot = false, canGoBack = true, enabled = true,
                    onCrumb = {}, onRoot = {}, onBack = {}
                )
                StatusBadge(stringResource(R.string.files_preview_badge), MrmStatus.Neutral)
                listOf(
                    RemoteEntry(
                        "configs", RemoteEntryKind.DIRECTORY, 4096, 1766000000,
                        "755", "root", "root", 0, 0, true, true, true
                    ),
                    RemoteEntry(
                        "server-config.json", RemoteEntryKind.FILE, 2355, 1766000000,
                        "644", "root", "root", 0, 0, true, true, false
                    ),
                    RemoteEntry(
                        "backup.zip", RemoteEntryKind.FILE, 25900000, 1766000000,
                        "644", "root", "root", 0, 0, true, true, false
                    ),
                    RemoteEntry(
                        "logo.png", RemoteEntryKind.FILE, 131072, 1766000000,
                        "644", "root", "root", 0, 0, true, true, false
                    )
                ).forEachIndexed { index, entry ->
                    FileEntryCard(
                        entry = entry,
                        selected = index == 1,
                        enabled = true,
                        onClick = {}, onLongClick = {}, onMenu = {}
                    )
                }
                FileActionBar(
                    selectedName = "server-config.json",
                    canDownload = true,
                    enabled = true,
                    onNewFolder = {}, onUpload = {}, onRefresh = {},
                    onCopy = {}, onMove = {}, onRename = {},
                    onDownload = {}, onProperties = {}, onDelete = {},
                    onClearSelection = {}
                )
            }
        }
    }
}
