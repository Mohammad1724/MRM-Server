package com.mrm.server.ui.files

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
import androidx.compose.ui.res.stringResource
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
import com.mrm.server.AccentInk
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.DetailRow
import com.mrm.server.Field
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.Surface
import com.mrm.server.TextButton
import com.mrm.server.TextPrimary
import com.mrm.server.blockedByServerLock
import com.mrm.server.health.HealthScheduler
import com.mrm.server.R
import com.mrm.server.model.*
import com.mrm.server.model.FileConflictMode
import com.mrm.server.model.FileManager
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.RemoteEntry
import com.mrm.server.model.RemoteEntryKind
import com.mrm.server.model.RemoteListing
import com.mrm.server.model.RemoteProperties
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStatus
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
import com.mrm.server.ui.more.MorePage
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
// the composable body is byte-identical, only visibility moved from
// private (file) to internal (module). The import list is the one it
// was written against (unused entries are warnings only).

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun FileManagerScreen(
    server: ServerProfile,
    vault: CredentialVault,
    onBackHome: () -> Unit
) {
    val context = LocalContext.current
    // Phase 2 (CR-01): listing, mutation and transfer families are separate so
    // a refresh is never blocked by a transfer, and every launch survives an
    // Activity rebuild instead of dying with the composition.
    val reads = rememberOperationHost("files-read", server.id, OperationImpact.READ_ONLY)
    val mutations = rememberOperationHost("files-op", server.id, OperationImpact.DESTRUCTIVE)
    val transfers = rememberOperationHost("files-transfer", server.id, OperationImpact.DESTRUCTIVE)
    val filesKey = "files:" + server.id
    var path by rememberSaveable(server.id) { mutableStateOf("~") }
    var listing by rememberProcessState<RemoteListing?>("$filesKey:listing") { null }
    var loading by rememberProcessState("$filesKey:loading") { false }
    var busyLabel by rememberProcessState<String?>("$filesKey:busyLabel") { null }
    var status by rememberProcessState<String?>("$filesKey:status") { null }
    var failed by rememberProcessState("$filesKey:failed") { false }
    var loadFailure by rememberProcessState<Pair<String, String>?>("$filesKey:loadFailure") { null }
    var selected by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var clipboardPath by rememberProcessState<String?>("$filesKey:clipPath") { null }
    var clipboardName by rememberProcessState<String?>("$filesKey:clipName") { null }
    var clipboardMove by rememberProcessState("$filesKey:clipMove") { false }
    var search by remember(server.id) { mutableStateOf("") }
    var sortMode by remember(server.id) { mutableStateOf("name") }
    var showHidden by remember(server.id) { mutableStateOf(true) }
    var renderLimit by remember(server.id, path, search, sortMode, showHidden) {
        mutableIntStateOf(200)
    }
    var showMkdir by remember(server.id) { mutableStateOf(false) }
    var newFolderName by remember(server.id) { mutableStateOf("") }
    var renameEntry by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var renameText by remember(server.id) { mutableStateOf("") }
    var deleteEntry by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var properties by rememberProcessState<RemoteProperties?>("$filesKey:properties") { null }
    var propertiesLoading by rememberProcessState("$filesKey:propertiesLoading") { false }
    var pasteConflict by remember(server.id) { mutableStateOf(false) }
    var pendingDownload by remember(server.id) { mutableStateOf<RemoteEntry?>(null) }
    var pendingUploadUri by remember(server.id) { mutableStateOf<android.net.Uri?>(null) }
    var pendingUploadName by remember(server.id) { mutableStateOf<String?>(null) }
    var pendingUploadSize by remember(server.id) { mutableStateOf<Long?>(null) }
    var uploadConflict by remember(server.id) { mutableStateOf(false) }
    var transferLabel by rememberProcessState<String?>("$filesKey:transferLabel") { null }
    var transferDone by rememberProcessState("$filesKey:transferDone") { 0L }
    var transferTotal by rememberProcessState<Long?>("$filesKey:transferTotal") { null }
    // Read from the transfer's IO thread and from the notification action,
    // so it must be process state, not composition state.
    var cancelTransfer by rememberProcessState("$filesKey:cancelTransfer") { false }
    val busy = loading || busyLabel != null || transferLabel != null || propertiesLoading

    fun password(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = context.getString(R.string.common_vault_password_missing)
        }
    }

    fun load(target: String, preserveStatus: Boolean = false) {
        loadFailure = null
        val pass = password() ?: return
        loading = true
        selected = null
        if (!preserveStatus) {
            failed = false
            status = null
        }
        reads.launch("load", context.getString(R.string.files_op_open_folder), foreground = false) {
            val direct = JschSshClient().exec(
                server, pass, FileManager.listCommand(target, useSudo = false)
            )
            var parsed = direct.getOrNull()
                ?.takeIf { it.exitCode == 0 }
                ?.let { FileManager.parseListing(it.stdout, privileged = false) }
            var lastError = direct.exceptionOrNull()?.message
                ?: direct.getOrNull()?.stderr?.trim()
            if (parsed == null) {
                val privileged = JschSshClient().exec(
                    server, pass, FileManager.listCommand(target, useSudo = true)
                )
                parsed = privileged.getOrNull()
                    ?.takeIf { it.exitCode == 0 }
                    ?.let { FileManager.parseListing(it.stdout, privileged = true) }
                if (parsed == null) {
                    lastError = privileged.exceptionOrNull()?.message
                        ?: privileged.getOrNull()?.stderr?.trim()
                        ?: lastError
                }
            }
            loading = false
            if (parsed != null) {
                val previousPath = listing?.path
                if (previousPath != null &&
                    FileManager.normalizePath(previousPath) != FileManager.normalizePath(parsed.path)
                ) search = ""
                listing = parsed
                path = parsed.path
                // D3: the directory listing was really read.
                succeed()
                if (!preserveStatus) status = null
            } else {
                val message = context.getString(
                    R.string.files_open_failed_full,
                    PersianFormat.isolate(target)
                ) + (lastError?.takeIf { it.isNotBlank() }
                    ?.let {
                        " " + context.getString(
                            R.string.files_open_failed_detail,
                            PersianFormat.isolate(it.take(240))
                        )
                    } ?: "")
                failed = true
                status = message
                loadFailure = target to message
                fail(lastError ?: context.getString(R.string.files_open_failed_short))
            }
        }
    }

    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): a rebuild must not reset the status of a running
        // transfer; the listing itself is process-scoped.
        if (transferLabel == null && busyLabel == null) load(path)
    }

    fun entryPath(entry: RemoteEntry): String =
        FileManager.joinExistingPath(listing?.path ?: path, entry.name)
            ?: ((listing?.path ?: path).trimEnd('/') + "/" + entry.name)

    fun useSudoForWrite(): Boolean {
        val current = listing ?: return false
        return current.privileged ||
            (!current.currentWritable && current.sudoAvailable)
    }

    fun runOperation(
        label: String,
        command: String,
        success: String,
        timeoutMs: Long = 30_000,
        onSuccess: () -> Unit = {}
    ) {
        val pass = password() ?: return
        busyLabel = label
        failed = false
        status = PersianFormat.loading("$label…")
        val started = mutations.launch("op", label) {
            val result = JschSshClient().exec(server, pass, command, timeoutMs)
            busyLabel = null
            result.fold(
                { r ->
                    if (r.exitCode == 0) {
                        failed = false
                        status = success
                        // D3: the operation command itself exited 0.
                        succeed()
                        onSuccess()
                        load(listing?.path ?: path, preserveStatus = true)
                    } else {
                        failed = true
                        //noinspection StringFormatMatches
                        fail(error = context.getString(R.string.files_exit_code, r.exitCode))
                        status = when (r.exitCode) {
                            17 -> context.getString(R.string.files_err_exists)
                            18 -> context.getString(R.string.files_err_self)
                            19 -> context.getString(R.string.files_err_same)
                            20 -> context.getString(R.string.files_err_missing)
                            else -> context.getString(
                                R.string.files_action_failed_detail,
                                PersianFormat.digits(r.exitCode),
                                PersianFormat.isolate(
                                    r.stderr.trim().take(300)
                                        .ifBlank { r.stdout.trim().take(300) }
                                )
                            )
                        }
                    }
                },
                { e ->
                    failed = true
                    fail(e.message ?: context.getString(R.string.files_action_failed_short))
                    status = context.getString(
                        R.string.files_action_failed_status,
                        PersianFormat.isolate(e.message ?: e.javaClass.simpleName)
                    )
                }
            )
        }
        blockedByServerLock(context, started)?.let { message ->
            busyLabel = null
            failed = true
            status = message
        }
    }

    fun paste(conflict: FileConflictMode) {
        val source = clipboardPath ?: return
        val name = clipboardName ?: return
        val destination = listing?.path ?: path
        val sameDirectory = FileManager.parentPath(source) == destination
        if (clipboardMove && sameDirectory) {
            status = context.getString(R.string.files_already_there)
            clipboardPath = null
            clipboardName = null
            return
        }
        val mode = if (!clipboardMove && sameDirectory) {
            FileConflictMode.KEEP_BOTH
        } else conflict
        runOperation(
            if (clipboardMove) context.getString(R.string.files_move_named, name)
                    else context.getString(R.string.files_copy_named, name),
            FileManager.copyMoveCommand(
                source, destination, clipboardMove, mode, useSudoForWrite()
            ),
            if (clipboardMove) context.getString(R.string.files_moved_named, name)
                    else context.getString(R.string.files_copied_named, name),
            timeoutMs = 15 * 60_000,
            onSuccess = {
                if (clipboardMove) {
                    clipboardPath = null
                    clipboardName = null
                }
            }
        )
    }

    fun requestPaste() {
        val name = clipboardName ?: return
        val source = clipboardPath ?: return
        val destination = listing?.path ?: path
        val sameDirectory = FileManager.parentPath(source) == destination
        if (!sameDirectory && listing?.entries?.any { it.name == name } == true) {
            pasteConflict = true
        } else {
            paste(FileConflictMode.FAIL)
        }
    }

    fun showProperties(entry: RemoteEntry) {
        val pass = password() ?: return
        selected = null
        propertiesLoading = true
        failed = false
        reads.launch("properties", context.getString(R.string.files_op_properties), foreground = false) {
            val target = entryPath(entry)
            var result = JschSshClient().exec(
                server, pass, FileManager.propertiesCommand(target, useSudo = false)
            )
            var parsed = result.getOrNull()
                ?.takeIf { it.exitCode == 0 }
                ?.let { FileManager.parseProperties(it.stdout) }
            if (parsed == null && listing?.sudoAvailable == true) {
                result = JschSshClient().exec(
                    server, pass, FileManager.propertiesCommand(target, useSudo = true)
                )
                parsed = result.getOrNull()
                    ?.takeIf { it.exitCode == 0 }
                    ?.let { FileManager.parseProperties(it.stdout) }
            }
            propertiesLoading = false
            if (parsed != null) {
                properties = parsed
                // D3: metadata was read successfully.
                succeed()
            } else {
                failed = true
                status = context.getString(R.string.files_properties_failed)
                fail(context.getString(R.string.files_properties_not_read))
            }
        }
    }

    fun download(entry: RemoteEntry, uri: android.net.Uri) {
        val pass = password() ?: return
        val source = entryPath(entry)
        val useChunk = listing?.privileged == true ||
            (!entry.readable && listing?.sudoAvailable == true)
        cancelTransfer = false
        transferLabel = context.getString(R.string.files_download_named, entry.name)
        transferDone = 0L
        transferTotal = entry.sizeBytes
        failed = false
        status = null
        // Phase 2 (transfer correctness): a download is written to a private
        // cache file first, the byte count is verified, and only then is it
        // copied into the document the user picked. A failed or cancelled
        // download never leaves a truncated file under the final name — the
        // half-written destination document is deleted instead.
        val temp = java.io.File(context.cacheDir, "mrm-download-" + UUID.randomUUID().toString())
        fun abortDownload(message: String) {
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = message
            runCatching {
                android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
        val start = transfers.launch(
            "download:" + entry.name,
            context.getString(R.string.files_download_named, entry.name),
            onCancelled = { abortDownload(context.getString(R.string.files_download_cancelled)) }
        ) {
            val session = this
            var thrown: Throwable? = null
            try {
                val written = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    temp.outputStream().use { output ->
                        if (useChunk) {
                            var written = 0L
                            val chunks = if (entry.sizeBytes == 0L) 0 else
                                ((entry.sizeBytes + FileManager.DOWNLOAD_CHUNK_BYTES - 1) /
                                    FileManager.DOWNLOAD_CHUNK_BYTES).toInt()
                            for (index in 0 until chunks) {
                                check(!cancelTransfer && !session.isCancelled) { context.getString(R.string.files_transfer_cancelled) }
                                val result = JschSshClient().exec(
                                    server, pass,
                                    FileManager.downloadChunkCommand(source, index, useSudo = true)
                                ).getOrThrow()
                                check(result.exitCode == 0) { context.getString(R.string.files_read_failed) }
                                val bytes = android.util.Base64.decode(
                                    result.stdout.trim(), android.util.Base64.DEFAULT
                                )
                                output.write(bytes)
                                written += bytes.size
                                transferDone = written
                            }
                            written
                        } else {
                            JschSshClient().downloadFile(
                                server, pass, source, output,
                                onProgress = { transferDone = it },
                                isCancelled = { cancelTransfer || session.isCancelled }
                            ).getOrThrow()
                        }
                    } ?: error(context.getString(R.string.files_temp_local_failed))
                }
                if (entry.kind != RemoteEntryKind.SYMLINK && written != entry.sizeBytes) {
                    error(context.getString(R.string.files_download_size_mismatch))
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        temp.inputStream().use { input -> input.copyTo(output) }
                    } ?: error(context.getString(R.string.files_dest_open_failed))
                }
            } catch (cancelled: CancellationException) {
                // A cancellation is never shown as a finished download.
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                temp.delete()
            }
            val failure = thrown
            val wasCancelled = cancelTransfer || session.isCancelled
            transferLabel = null
            cancelTransfer = false
            if (failure == null) {
                failed = false
                status = context.getString(
                R.string.files_downloaded,
                entry.name, PersianFormat.bytes(entry.sizeBytes)
            )
                // D3: size verified and the copy into the picked document done.
                succeed()
            } else if (wasCancelled) {
                // D2/D3: a real cancel is CANCELLED, not a failure.
                finishAs(OperationPhase.CANCELLED, detail = context.getString(R.string.files_transfer_cancelled))
                abortDownload(context.getString(R.string.files_download_cancelled))
            } else {
                fail(failure.message ?: context.getString(R.string.files_download_failed))
                abortDownload(
                    context.getString(
                        R.string.files_download_failed_detail,
                        PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                    )
                )
            }
        }
        if (start !is OperationStart.Started) {
            temp.delete()
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(context, start)
                ?: context.getString(R.string.files_transfer_busy)
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val entry = pendingDownload
        pendingDownload = null
        if (uri != null && entry != null) download(entry, uri)
    }

    fun upload(uri: android.net.Uri, name: String, size: Long?, conflict: FileConflictMode) {
        val pass = password() ?: return
        val destination = listing?.path ?: path
        val useSudo = useSudoForWrite()
        if (useSudo && size != null && size > FileManager.MAX_PRIVILEGED_UPLOAD_BYTES) {
            failed = true
            status = context.getString(R.string.files_sudo_readonly_upload)
            return
        }
        val tempName = ".mrm-upload-${UUID.randomUUID()}"
        val tempPath = FileManager.joinPath(destination, tempName) ?: return
        cancelTransfer = false
        transferLabel = context.getString(R.string.files_upload_named, name)
        transferDone = 0L
        transferTotal = size
        failed = false
        status = null
        val start = transfers.launch(
            "upload",
            context.getString(R.string.files_upload_named, name),
            onCancelled = {
                transferLabel = null
                cancelTransfer = false
                failed = true
                // D4: the confirmed-cleanup claim only belongs to the failure
                // path, which knows tempRemoved; a cancel may leave the temp file.
                status = context.getString(R.string.files_upload_cancelled_hint)
            }
        ) {
            val session = this
            var uploadedBytes = 0L
            var finalized = false
            var tempRemoved = false
            var thrown: Throwable? = null
            try {
                uploadedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        if (useSudo) {
                            var total = 0L
                            var first = true
                            val readBuffer = ByteArray(FileManager.UPLOAD_CHUNK_BYTES)
                            var reading = true
                            while (reading) {
                                check(!cancelTransfer && !session.isCancelled) { context.getString(R.string.files_transfer_cancelled) }
                                var filled = 0
                                while (filled < readBuffer.size) {
                                    val read = input.read(
                                        readBuffer, filled, readBuffer.size - filled
                                    )
                                    if (read < 0) break
                                    filled += read
                                }
                                if (filled == 0) {
                                    if (first) {
                                        val result = JschSshClient().exec(
                                            server, pass,
                                            FileManager.uploadChunkCommand(
                                                tempPath, "", true, true
                                            )
                                        ).getOrThrow()
                                        check(result.exitCode == 0) {
                                            context.getString(R.string.files_upload_temp_failed)
                                        }
                                    }
                                    reading = false
                                    break
                                }
                                check(
                                    total + filled <=
                                        FileManager.MAX_PRIVILEGED_UPLOAD_BYTES
                                ) {
                                    context.getString(R.string.files_upload_sudo_too_big)
                                }
                                val chunk = android.util.Base64.encodeToString(
                                    readBuffer.copyOf(filled),
                                    android.util.Base64.NO_WRAP
                                )
                                val result = JschSshClient().exec(
                                    server, pass,
                                    FileManager.uploadChunkCommand(
                                        tempPath, chunk, first, true
                                    )
                                ).getOrThrow()
                                check(result.exitCode == 0) {
                                    context.getString(R.string.files_upload_write_failed)
                                }
                                first = false
                                total += filled
                                transferDone = total
                                if (filled < readBuffer.size) reading = false
                            }
                            total
                        } else {
                            JschSshClient().uploadFile(
                                server, pass, tempPath, input,
                                onProgress = { transferDone = it },
                                isCancelled = { cancelTransfer || session.isCancelled }
                            ).getOrThrow()
                        }
                    } ?: error(context.getString(R.string.files_local_read_failed))
                }
                check(!cancelTransfer && !session.isCancelled) { context.getString(R.string.files_transfer_cancelled) }
                check(uploadedBytes > 0L) { context.getString(R.string.files_upload_empty) }
                // Phase 2: the staged byte count is verified before the temp
                // file is renamed, so a short transfer can never become a
                // truncated file under the final name.
                val staged = JschSshClient().exec(
                    server, pass, FileManager.tempSizeCommand(tempPath, useSudo)
                ).getOrThrow()
                val remoteSize = parseSizeLine(staged.stdout)
                check(remoteSize != null && remoteSize == uploadedBytes) {
                    context.getString(R.string.files_upload_size_mismatch)
                }
                val finalizedResult = JschSshClient().exec(
                    server, pass,
                    FileManager.finalizeUploadCommand(tempPath, destination, name, conflict, useSudo)
                ).getOrThrow()
                check(finalizedResult.exitCode == 0) {
                    if (finalizedResult.exitCode == 17) {
                        context.getString(R.string.files_upload_name_exists)
                    } else {
                        context.getString(R.string.files_upload_move_failed)
                    }
                }
                finalized = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                if (finalized) {
                    tempRemoved = true
                } else {
                    // Also runs when cancelled, so a half-written temp file is
                    // never stranded on the server.
                    withContext(NonCancellable) {
                        // exec already returns Result<SshResult>: unwrap the
                        // runCatching layer and the Result layer separately,
                        // otherwise the inner Result has no exitCode.
                        tempRemoved = runCatching {
                            JschSshClient().exec(
                                server, pass, FileManager.removeTempCommand(tempPath, useSudo)
                            )
                        }.getOrNull()?.getOrNull()?.exitCode == 0
                    }
                }
            }
            val failure = thrown
            val wasCancelled = cancelTransfer || session.isCancelled
            transferLabel = null
            cancelTransfer = false
            if (failure == null) {
                failed = false
                status = context.getString(R.string.files_uploaded, name)
                // D3: staged size verified on the server and the atomic rename
                // succeeded.
                succeed()
                load(destination, preserveStatus = true)
            } else {
                failed = true
                if (wasCancelled) {
                    // D2/D3: a real cancel is CANCELLED, not a failure.
                    finishAs(OperationPhase.CANCELLED, detail = context.getString(R.string.files_transfer_cancelled))
                } else {
                    fail(failure.message ?: context.getString(R.string.files_upload_failed))
                }
                status = when {
                    wasCancelled && tempRemoved ->
                        context.getString(R.string.files_upload_cancelled_cleaned)
                    wasCancelled ->
                        context.getString(R.string.files_upload_cancelled_leftover)
                    else -> context.getString(
                            R.string.files_upload_failed_detail,
                            PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                        )
                }
            }
        }
        if (start !is OperationStart.Started) {
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(context, start)
                ?: context.getString(R.string.files_transfer_busy)
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        var displayName: String? = null
        var displaySize: Long? = null
        context.contentResolver.query(
            uri,
            arrayOf(
                android.provider.OpenableColumns.DISPLAY_NAME,
                android.provider.OpenableColumns.SIZE
            ),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                displayName = cursor.getString(0)
                if (!cursor.isNull(1)) displaySize = cursor.getLong(1)
            }
        }
        val name = displayName?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "uploaded-file"
        val validation = FileManager.validateName(name)
        if (validation != null) {
            failed = true
            status = context.getString(R.string.files_invalid_name, validation)
            return@rememberLauncherForActivityResult
        }
        pendingUploadUri = uri
        pendingUploadName = name
        pendingUploadSize = displaySize
        if (listing?.entries?.any { it.name == name } == true) {
            uploadConflict = true
        } else {
            upload(uri, name, displaySize, FileConflictMode.FAIL)
            pendingUploadUri = null
            pendingUploadName = null
            pendingUploadSize = null
        }
    }

    BackHandler(enabled = selected != null || busy) {
        if (selected != null && !busy) selected = null
    }
    val parentForBack = listing?.path?.let { FileManager.parentPath(it) }
    BackHandler(enabled = selected == null && !busy && listing != null) {
        if (parentForBack != null) load(parentForBack) else onBackHome()
    }

    val currentListing = listing
    val retryLoadTarget = loadFailure?.takeIf { failed && status == it.second }?.first
    val visibleEntries = remember(currentListing, search, sortMode, showHidden) {
        val filtered = currentListing?.entries.orEmpty().filter { entry ->
            (showHidden || !entry.name.startsWith(".")) &&
                (search.isBlank() || entry.name.contains(search, ignoreCase = true))
        }
        when (sortMode) {
            "size" -> filtered.sortedWith(
                compareBy<RemoteEntry> { if (it.isDirectory) 0 else 1 }
                    .thenByDescending { it.sizeBytes }
            )
            "date" -> filtered.sortedWith(
                compareBy<RemoteEntry> { if (it.isDirectory) 0 else 1 }
                    .thenByDescending { it.modifiedEpochSeconds }
            )
            else -> filtered
        }
    }
    val renderedEntries = visibleEntries.take(renderLimit)
    val folders = renderedEntries.filter { it.isDirectory }
    val files = renderedEntries.filterNot { it.isDirectory }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(
                    start = MrmSpacing.Md, end = MrmSpacing.Md,
                    top = MrmSpacing.Xs, bottom = 176.dp
                ),
            verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xs)
        ) {
            FilesHeader(
                serverName = server.name,
                hostLabel = "${server.host}:${server.port}",
                statusLabel = when (server.status) {
                    ServerStatus.ONLINE -> stringResource(R.string.files_status_online)
                    ServerStatus.WARNING -> stringResource(R.string.files_status_warning)
                    ServerStatus.OFFLINE -> stringResource(R.string.files_status_offline)
                    ServerStatus.UNKNOWN -> stringResource(R.string.files_status_unknown)
                },
                status = when (server.status) {
                    ServerStatus.ONLINE -> MrmStatus.Success
                    ServerStatus.WARNING -> MrmStatus.Warning
                    ServerStatus.OFFLINE -> MrmStatus.Error
                    ServerStatus.UNKNOWN -> MrmStatus.Neutral
                }
            )

            FileDiskBar(
                diskPercent = currentListing?.diskPercent,
                diskLabel = currentListing?.let { current ->
                    if (current.diskAvailableKb != null) {
                        context.getString(
                            R.string.files_disk_free,
                            PersianFormat.kibibytes(current.diskAvailableKb)
                        )
                    } else {
                        null
                    }
                }
            )

            FileSearchBar(
                value = search,
                onValueChange = { search = it },
                enabled = !busy
            )
            FileSortRow(
                sortMode = sortMode,
                onSort = { sortMode = it },
                showHidden = showHidden,
                onToggleHidden = { showHidden = !showHidden },
                enabled = !busy
            )

            val crumbs = FileManager.breadcrumbs(
                currentListing?.path ?: path,
                currentListing?.homePath ?: "~"
            )
            FileBreadcrumb(
                countLabel = currentListing?.let {
                    val folderCount = visibleEntries.count { entry ->
                        entry.isDirectory
                    }
                    val fileCount = visibleEntries.size - folderCount
                    context.getString(
                        R.string.files_count_summary,
                        PersianFormat.digits(folderCount), PersianFormat.digits(fileCount)
                    )
                },
                crumbs = crumbs,
                showRoot = crumbs.none { it.second == "/" },
                canGoBack = parentForBack != null,
                enabled = !busy,
                onCrumb = { load(it) },
                onRoot = { load("/") },
                onBack = { parentForBack?.let { load(it) } }
            )

            if (clipboardPath != null) {
                FileClipboardBar(
                    name = clipboardName.orEmpty(),
                    move = clipboardMove,
                    enabled = !busy,
                    onPaste = { requestPaste() },
                    onCancel = {
                        clipboardPath = null
                        clipboardName = null
                    }
                )
            }

            transferLabel?.let { label ->
                FileTransferCard(
                    label = label,
                    doneBytes = transferDone,
                    totalBytes = transferTotal,
                    onCancel = {
                        // D2: same mechanism as the notification action — the
                        // cooperative flag stops the blocking JSch loop at once,
                        // and OperationCenter.cancel really cancels the job and
                        // records CANCELLED instead of a late success.
                        cancelTransfer = true
                        transfers.cancelRunning()
                    }
                )
            }

            status?.let { message ->
                if (failed && retryLoadTarget != null && currentListing == null) {
                    ErrorState(
                        title = stringResource(R.string.files_load_failed_title),
                        message = message,
                        onRetry = { load(retryLoadTarget) }
                    )
                } else {
                    PremiumCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                            Text(
                                message,
                                color = if (failed) MrmColors.Error
                                else MrmColors.Success,
                                style = MaterialTheme.typography.bodyMedium,
                                softWrap = true
                            )
                            retryLoadTarget?.let { target ->
                                TextButton(
                                    onClick = { load(target) },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        stringResource(R.string.files_retry),
                                        color = MrmColors.Primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (propertiesLoading) {
                LoadingState(PersianFormat.loading(stringResource(R.string.files_loading_properties)))
            }
            if (loading && currentListing != null) {
                PremiumCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                        LoadingState(
                            PersianFormat.loading(stringResource(R.string.files_refreshing))
                        )
                        Text(
                            stringResource(R.string.files_refreshing_hint),
                            color = MrmColors.SecondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = true
                        )
                    }
                }
            }

            when {
                loading && currentListing == null -> {
                    LoadingState(PersianFormat.loading(stringResource(R.string.files_opening_folder)))
                }
                currentListing == null -> {
                    FilesEmptyState(
                        title = stringResource(R.string.files_not_opened_title),
                        message = stringResource(R.string.files_not_opened_message),
                        actionText = if (retryLoadTarget != "~") {
                            stringResource(R.string.files_open_home)
                        } else {
                            null
                        },
                        onAction = if (retryLoadTarget != "~") {
                            { load("~") }
                        } else {
                            null
                        }
                    )
                }
                visibleEntries.isEmpty() -> {
                    val hiddenOnly = search.isBlank() && !showHidden &&
                        currentListing.entries.isNotEmpty() &&
                        currentListing.entries.all { it.name.startsWith(".") }
                    FilesEmptyState(
                        title = when {
                            search.isNotBlank() -> stringResource(R.string.files_empty_search)
                            hiddenOnly -> stringResource(R.string.files_empty_hidden)
                            else -> stringResource(R.string.files_empty_folder)
                        },
                        message = when {
                            search.isNotBlank() ->
                                stringResource(R.string.files_empty_search_hint)
                            hiddenOnly ->
                                stringResource(R.string.files_empty_hidden_hint)
                            else ->
                                stringResource(R.string.files_empty_folder_hint)
                        },
                        actionText = when {
                            search.isNotEmpty() -> stringResource(R.string.files_clear_search)
                            hiddenOnly -> stringResource(R.string.files_show_hidden_desc)
                            else -> null
                        },
                        onAction = when {
                            search.isNotEmpty() -> ({ search = "" })
                            hiddenOnly -> ({ showHidden = true })
                            else -> null
                        }
                    )
                }
                else -> {
                    if (folders.isNotEmpty()) {
                        FilesSectionHeader(stringResource(R.string.files_section_folders))
                        folders.forEach { entry ->
                            FileEntryCard(
                                entry = entry,
                                selected = selected?.name == entry.name &&
                                    selected?.kind == entry.kind,
                                enabled = !busy,
                                onClick = { load(entryPath(entry)) },
                                onLongClick = { selected = entry },
                                onMenu = { selected = entry }
                            )
                        }
                    }
                    if (files.isNotEmpty()) {
                        FilesSectionHeader(stringResource(R.string.files_section_files))
                        files.forEach { entry ->
                            FileEntryCard(
                                entry = entry,
                                selected = selected?.name == entry.name &&
                                    selected?.kind == entry.kind,
                                enabled = !busy,
                                onClick = {
                                    if (entry.kind == RemoteEntryKind.SYMLINK) {
                                        load(entryPath(entry))
                                    } else {
                                        selected = entry
                                    }
                                },
                                onLongClick = { selected = entry },
                                onMenu = { selected = entry }
                            )
                        }
                    }
                    if (visibleEntries.size > renderedEntries.size) {
                        SecondaryButton(
                            text = stringResource(
                            R.string.files_show_more,
                            PersianFormat.digits(renderedEntries.size),
                            PersianFormat.digits(visibleEntries.size)
                        ),
                            onClick = { renderLimit += 200 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (currentListing.truncated) {
                        Text(
                            stringResource(
                                R.string.files_truncated_warning,
                                PersianFormat.digits(FileManager.MAX_ENTRIES)
                            ),
                            color = MrmColors.Warning,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = true
                        )
                    }
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(
                    start = MrmSpacing.Md, end = MrmSpacing.Md,
                    bottom = MrmSpacing.Sm
                )
        ) {
            val entry = selected
            FileActionBar(
                selectedName = entry?.name,
                canDownload = entry != null &&
                    (entry.kind == RemoteEntryKind.FILE ||
                        entry.kind == RemoteEntryKind.SYMLINK),
                enabled = !busy && currentListing != null,
                onNewFolder = { newFolderName = ""; showMkdir = true },
                onUpload = { uploadLauncher.launch(arrayOf("*/*")) },
                onRefresh = {
                    load(retryLoadTarget ?: currentListing?.path ?: path)
                },
                onCopy = {
                    if (entry != null) {
                        clipboardPath = entryPath(entry)
                        clipboardName = entry.name
                        clipboardMove = false
                        selected = null
                        status = context.getString(R.string.files_copy_selected_hint, entry.name)
                        failed = false
                    }
                },
                onMove = {
                    if (entry != null) {
                        clipboardPath = entryPath(entry)
                        clipboardName = entry.name
                        clipboardMove = true
                        selected = null
                        status = context.getString(R.string.files_move_selected_hint, entry.name)
                        failed = false
                    }
                },
                onRename = {
                    if (entry != null) {
                        renameEntry = entry
                        renameText = entry.name
                        selected = null
                    }
                },
                onDownload = {
                    if (entry != null) {
                        pendingDownload = entry
                        selected = null
                        downloadLauncher.launch(entry.name)
                    }
                },
                onProperties = {
                    if (entry != null) showProperties(entry)
                },
                onDelete = {
                    if (entry != null) {
                        deleteEntry = entry
                        selected = null
                    }
                },
                onClearSelection = { selected = null }
            )
        }
    }

    if (showMkdir) {
        val validation = FileManager.validateName(newFolderName)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { showMkdir = false },
            title = { Text(stringResource(R.string.files_new_folder), fontWeight = FontWeight.Bold) },
            text = {
                Field(
                    label = stringResource(R.string.files_folder_name_label),
                    value = newFolderName,
                    error = if (newFolderName.isEmpty()) null else validation,
                    imeAction = ImeAction.Done,
                    onChange = { newFolderName = it }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newFolderName
                        showMkdir = false
                        runOperation(
                            context.getString(R.string.files_making_folder, name),
                            FileManager.mkdirCommand(
                                listing?.path ?: path, name, useSudoForWrite()
                            ),
                            context.getString(R.string.files_folder_created, name)
                        )
                    },
                    enabled = validation == null && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.files_make), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMkdir = false }) {
                    Text(stringResource(R.string.files_cancel), color = TextPrimary)
                }
            }
        )
    }

    renameEntry?.let { entry ->
        val validation = FileManager.validateName(renameText)
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { renameEntry = null },
            title = { Text(stringResource(R.string.files_action_rename), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(PersianFormat.mixed(stringResource(R.string.files_rename_prompt, entry.name)))
                    Field(
                        label = stringResource(R.string.files_new_name_label),
                        value = renameText,
                        error = if (renameText.isEmpty()) null else validation,
                        imeAction = ImeAction.Done,
                        onChange = { renameText = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newName = renameText
                        renameEntry = null
                        runOperation(
                            context.getString(R.string.files_renaming, entry.name),
                            FileManager.renameCommand(
                                entryPath(entry), newName, useSudoForWrite()
                            ),
                            context.getString(R.string.files_renamed, newName)
                        )
                    },
                    enabled = validation == null && renameText != entry.name && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.files_rename_confirm), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameEntry = null }) {
                    Text(stringResource(R.string.files_cancel), color = TextPrimary)
                }
            }
        )
    }

    deleteEntry?.let { entry ->
        ConfirmationDialog(
            title = stringResource(R.string.files_delete_title),
            message = PersianFormat.mixed(
                stringResource(R.string.files_delete_message, entry.name, entryPath(entry)) +
                    if (entry.isDirectory) stringResource(R.string.files_delete_dir_suffix)
                    else stringResource(R.string.files_delete_suffix)
            ),
            confirmText = stringResource(R.string.files_delete_confirm),
            destructive = true,
            onDismiss = { deleteEntry = null },
            onConfirm = {
                if (!busy) {
                    deleteEntry = null
                    runOperation(
                        context.getString(R.string.files_deleting, entry.name),
                        FileManager.deleteCommand(entryPath(entry), useSudoForWrite()),
                        context.getString(R.string.files_deleted, entry.name),
                        timeoutMs = 15 * 60_000
                    )
                }
            }
        )
    }

    if (pasteConflict) {
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { pasteConflict = false },
            title = { Text(stringResource(R.string.files_conflict_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.files_conflict_paste_message, clipboardName.orEmpty())
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pasteConflict = false
                        paste(FileConflictMode.KEEP_BOTH)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.files_keep_both), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { pasteConflict = false }) {
                        Text(stringResource(R.string.files_cancel), color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            pasteConflict = false
                            paste(FileConflictMode.REPLACE)
                        }
                    ) { Text(stringResource(R.string.files_replace), color = Danger) }
                }
            }
        )
    }

    if (uploadConflict) {
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = {
                uploadConflict = false
                pendingUploadUri = null
                pendingUploadName = null
                pendingUploadSize = null
            },
            title = { Text(stringResource(R.string.files_conflict_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.files_conflict_upload_message, pendingUploadName.orEmpty())
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingUploadUri
                        val name = pendingUploadName
                        val size = pendingUploadSize
                        uploadConflict = false
                        pendingUploadUri = null
                        pendingUploadName = null
                        pendingUploadSize = null
                        if (uri != null && name != null) {
                            upload(uri, name, size, FileConflictMode.KEEP_BOTH)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.files_keep_both), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            uploadConflict = false
                            pendingUploadUri = null
                            pendingUploadName = null
                            pendingUploadSize = null
                        }
                    ) { Text(stringResource(R.string.files_cancel), color = TextPrimary) }
                    OutlinedButton(
                        onClick = {
                            val uri = pendingUploadUri
                            val name = pendingUploadName
                            val size = pendingUploadSize
                            uploadConflict = false
                            pendingUploadUri = null
                            pendingUploadName = null
                            pendingUploadSize = null
                            if (uri != null && name != null) {
                                upload(uri, name, size, FileConflictMode.REPLACE)
                            }
                        }
                    ) { Text(stringResource(R.string.files_replace), color = Danger) }
                }
            }
        )
    }

    properties?.let { item ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary,
            textContentColor = Muted,
            onDismissRequest = { properties = null },
            title = {
                Text(
                    PersianFormat.mixed(stringResource(R.string.files_properties_of, FileManager.baseName(item.path))),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    Modifier.heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    DetailRow(stringResource(R.string.files_detail_path), item.path, ltr = true, copyable = true)
                    DetailRow(stringResource(R.string.files_detail_type), item.kindLabel)
                    DetailRow(
                        stringResource(R.string.files_detail_size),
                        PersianFormat.bytes(item.directorySizeBytes ?: item.sizeBytes)
                    )
                    if (item.directorySizeBytes != null && item.sizeBytes != null) {
                        DetailRow(stringResource(R.string.files_detail_folder_size), PersianFormat.bytes(item.sizeBytes))
                    }
                    DetailRow(stringResource(R.string.files_detail_mode), "${item.modeOctal} · ${item.modeSymbolic}", ltr = true)
                    DetailRow(stringResource(R.string.files_detail_owner), item.owner, ltr = true)
                    DetailRow(stringResource(R.string.files_detail_group), item.group, ltr = true)
                    DetailRow(
                        stringResource(R.string.files_detail_modified),
                        PersianFormat.fileDate(item.modifiedEpochSeconds)
                    )
                    DetailRow(
                        stringResource(R.string.files_detail_accessed),
                        PersianFormat.fileDate(item.accessedEpochSeconds)
                    )
                    DetailRow(
                        stringResource(R.string.files_detail_changed),
                        PersianFormat.fileDate(item.changedEpochSeconds)
                    )
                    item.symlinkTarget?.let {
                        DetailRow(stringResource(R.string.files_detail_symlink_target), it, ltr = true, copyable = true)
                    }
                    DetailRow("inode", item.inode, ltr = true)
                    DetailRow(
                        stringResource(R.string.files_detail_links),
                        item.links?.let { PersianFormat.digits(it) } ?: stringResource(R.string.files_detail_unknown)
                    )
                    item.filesystem?.let { DetailRow(stringResource(R.string.files_detail_filesystem), it, ltr = true) }
                    if (item.diskTotalKb != null && item.diskAvailableKb != null) {
                        DetailRow(
                            stringResource(R.string.files_detail_disk_free),
                            stringResource(
                                R.string.files_detail_disk_free_value,
                                PersianFormat.kibibytes(item.diskAvailableKb),
                                PersianFormat.kibibytes(item.diskTotalKb)
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { properties = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.files_close), color = AccentInk, fontWeight = FontWeight.Bold) }
            }
        )
    }
}
