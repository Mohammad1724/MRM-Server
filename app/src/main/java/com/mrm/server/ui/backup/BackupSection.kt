package com.mrm.server.ui.backup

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
import com.mrm.server.launchDetached
import com.mrm.server.Accent
import com.mrm.server.AccentInk
import com.mrm.server.BackupPassphraseFields
import com.mrm.server.Button
import com.mrm.server.Danger
import com.mrm.server.Faint
import com.mrm.server.Line
import com.mrm.server.LineSoft
import com.mrm.server.Mono
import com.mrm.server.Muted
import com.mrm.server.OutlinedButton
import com.mrm.server.PanelBadge
import com.mrm.server.PasswordField
import com.mrm.server.R
import com.mrm.server.Raised
import com.mrm.server.Surface
import com.mrm.server.SurfaceCard
import com.mrm.server.TermBg
import com.mrm.server.TermText
import com.mrm.server.TextPrimary
import com.mrm.server.Warn
import com.mrm.server.blockedByServerLock
import com.mrm.server.chipColors
import com.mrm.server.health.HealthScheduler
import com.mrm.server.launchConfirmed
import com.mrm.server.launchFailureDetail
import com.mrm.server.model.*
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
import com.mrm.server.ui.more.MorePage
import com.mrm.server.ui.panels.PanelCard
import com.mrm.server.ui.panels.PanelFilter
import com.mrm.server.ui.panels.PanelFilterRow
import com.mrm.server.ui.panels.PanelMetaLine
import com.mrm.server.ui.panels.PanelServerCard
import com.mrm.server.ui.panels.PanelsEmptyState
import com.mrm.server.ui.panels.PanelsHeader
import com.mrm.server.ui.settings.SettingsScreen
import com.mrm.server.ui.terminal.TerminalScreen
import com.mrm.server.ui.tunnels.TunnelCard
import com.mrm.server.ui.tunnels.TunnelFilter
import com.mrm.server.ui.tunnels.TunnelFilterRow
import com.mrm.server.ui.tunnels.TunnelMetaLine
import com.mrm.server.ui.tunnels.TunnelServerCard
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

/**
 * Backup / restore stage: read-only probe of present panels/tunnels,
 * existing archives and the schedule timer; create (optionally
 * AES-256 encrypted), chunked download/upload over SSH, destructive
 * restore behind an explicit acknowledgement (the script itself takes
 * a pre-restore safety backup and validates archive paths), delete,
 * and scheduled backups with retention. Limits (Docker volumes, live
 * DB, forgotten passphrase) are stated in the UI, not hidden.
 */
@Composable
internal fun BackupSection(
    server: ServerProfile,
    vault: CredentialVault,
    autoLoad: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {}
) {
    // Phase 2 (CR-01): operation + transfer state is process-owned so a
    // rotation, resize or split-screen rebuild keeps showing the live
    // create/restore/schedule/upload/download instead of dropping it.
    val backupKey = "backup:" + server.id
    var state by rememberProcessState<BackupState?>("$backupKey:state") { null }
    var probing by rememberProcessState("$backupKey:probing") { false }
    var busyOp by rememberProcessState<BackupOp?>("$backupKey:busyOp") { null }
    var transferring by rememberProcessState("$backupKey:transferring") { false }
    var status by rememberProcessState<String?>("$backupKey:status") { null }
    var log by rememberProcessState("$backupKey:log") { "" }
    var failed by rememberProcessState("$backupKey:failed") { false }
    var scopeTargetId by rememberProcessState<String?>("$backupKey:scopeTargetId") { null }
    var encrypt by rememberProcessState("$backupKey:encrypt") { true }
    var schedulePassphraseBaseline by rememberProcessState("$backupKey:passBaseline") {
        vault.get("backup_pass_${server.id}") ?: ""
    }
    var passphrase by remember(server.id) { mutableStateOf(schedulePassphraseBaseline) }
    var passphraseConfirm by remember(server.id) { mutableStateOf("") }
    var savePassphrase by remember(server.id) { mutableStateOf(true) }
    var confirmCreate by remember(server.id) { mutableStateOf(false) }
    var confirmSchedule by remember(server.id) { mutableStateOf(false) }
    var scheduleValidationAttempted by remember(server.id) { mutableStateOf(false) }
    var restoreFile by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var restorePassphrase by remember(server.id) { mutableStateOf("") }
    var restoreAck by remember(server.id) { mutableStateOf(false) }
    var restoreError by remember(server.id) { mutableStateOf<String?>(null) }
    var transferTarget by rememberProcessState<String?>("$backupKey:transferTarget") { null }
    var deleteFile by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var scheduleChoice by rememberProcessState<BackupSchedule?>("$backupKey:scheduleChoice") { null }
    var keepChoice by rememberProcessState<Int?>("$backupKey:keepChoice") { null }
    var scheduleEncryptChoice by rememberProcessState<Boolean?>("$backupKey:scheduleEncrypt") { null }
    var pendingDownload by remember(server.id) { mutableStateOf<BackupFile?>(null) }
    var restoreTargetName by rememberProcessState<String?>("$backupKey:restoreTarget") { null }
    // Three families: a probe never blocks a real operation, an operation is
    // exclusive, and a transfer is exclusive but genuinely cancellable.
    val ops = rememberOperationHost("backup-op", server.id, OperationImpact.REVERSIBLE)
    val probes = rememberOperationHost("backup-probe", server.id, OperationImpact.READ_ONLY)
    val transfers = rememberOperationHost("backup-transfer", server.id, OperationImpact.DESTRUCTIVE)
    val context = LocalContext.current
    val busy = busyOp != null || transferring || probing
    val backupOutlinedColors = ButtonDefaults.outlinedButtonColors(
        contentColor = TextPrimary, disabledContentColor = Muted
    )
    val restoreButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Warn, disabledContentColor = Muted
    )
    val deleteButtonColors = ButtonDefaults.outlinedButtonColors(
        contentColor = Danger, disabledContentColor = Muted
    )
    BackHandler(enabled = busy) { /* consume while busy */ }
    LaunchedEffect(busy) { onBusyChange(busy) }
    DisposableEffect(Unit) { onDispose { onBusyChange(false) } }

    fun sshPassword(): String? = vault.get(server.id).also {
        if (it == null) {
            failed = true
            status = context.getString(R.string.common_vault_password_missing)
        }
    }

    fun probe(afterOp: Boolean = false) {
        val password = sshPassword() ?: return
        probing = true
        if (!afterOp) {
            failed = false
            status = PersianFormat.loading(context.getString(R.string.backup_loading_probe))
        }
        probes.launch("probe", context.getString(R.string.backup_op_probe), foreground = false) {
            val result = JschSshClient().exec(server, password, BackupProbe.command)
            probing = false
            result.fold(
                { r ->
                    state = BackupProbe.parse(r.stdout)
                    if (!afterOp) status = null
                    // D3: a parsed backup state is a real success.
                    succeed()
                    // R9 (2.2): a trustworthy fresh backup state releases the
                    // UNKNOWN lock of the whole server.
                    ops.clearUnknownForServer()
                },
                { e ->
                    failed = true
                    status = context.getString(R.string.backup_probe_failed_detail, PersianFormat.isolate(e.message ?: e.javaClass.simpleName))
                    fail(e.message ?: context.getString(R.string.backup_probe_failed))
                }
            )
        }
    }

    LaunchedEffect(server.id) {
        // Phase 2 (CR-01): never let the automatic probe overwrite a live
        // operation or transfer status after a rebuild.
        if (autoLoad && state == null && busyOp == null && !transferring) probe()
    }

    fun runOp(op: BackupOp, body: String, pass: String?, successMessage: String) {
        val password = sshPassword() ?: return
        busyOp = op
        failed = false
        log = ""
        status = PersianFormat.loading(context.getString(R.string.backup_op_started, op.label))
        // Detached on the server with nohup: cancelling the poller would only
        // hide the truth, so this operation is not offered as cancellable.
        val start = ops.launch(
            "op:" + op.name,
            op.label,
            cancellable = false,
            // R9 (2.2): only a restore overwrites the live server.
            impact = if (op == BackupOp.RESTORE) OperationImpact.IRREVERSIBLE
            else OperationImpact.REVERSIBLE
        ) {
            val launched = launchDetached(
                server, password, BackupRun.launchSpec(op, body, pass)
            )
            if (!launchConfirmed(launched)) {
                busyOp = null
                failed = true
                status = context.getString(R.string.backup_start_failed, PersianFormat.isolate(launchFailureDetail(context, launched)))
                return@launch
            }
            var polls = 0
            var pollFailures = 0
            var linkLost = false
            while (polls < 200) {
                delay(3_000)
                polls++
                val poll = JschSshClient().exec(server, password, BackupRun.pollCommand(op))
                val progress = poll.getOrNull()
                    ?.let { BackupRun.parseProgress(it.stdout) }
                if (progress == null) {
                    // Phase 2: a dropped link is reported instead of being
                    // retried silently for ten minutes.
                    pollFailures++
                    if (pollFailures >= 5) {
                        linkLost = true
                        break
                    }
                    status = PersianFormat.loading(
                        context.getString(
                            R.string.backup_reconnecting,
                            PersianFormat.digits(pollFailures)
                        )
                    )
                    continue
                }
                pollFailures = 0
                log = progress.logTail.takeLast(8_000)
                when (progress.state) {
                    PasarGuardInstall.InstallState.DONE -> {
                        busyOp = null
                        failed = false
                        status = successMessage
                        if (op == BackupOp.SCHEDULE) schedulePassphraseBaseline = pass.orEmpty()
                        // D3: the detached job reported DONE (exit 0).
                        succeed()
                        probe(afterOp = true)
                        return@launch
                    }
                    PasarGuardInstall.InstallState.FAILED -> {
                        busyOp = null
                        failed = true
                        status = context.getString(
                            R.string.backup_op_failed_code,
                            op.label,
                            PersianFormat.isolate(PersianFormat.digits(progress.exitCode ?: -1))
                        )
                        //noinspection StringFormatMatches
                        fail(error = context.getString(R.string.files_exit_code, progress.exitCode ?: -1))
                        probe(afterOp = true)
                        return@launch
                    }
                    else -> status = PersianFormat.loading(context.getString(R.string.backup_op_running, op.label))
                }
            }
            busyOp = null
            failed = true
            status = if (linkLost) {
                context.getString(
                    R.string.backup_unknown_link_lost,
                    PersianFormat.isolate(BackupRun.logPath(op))
                ) +
                    PersianFormat.isolate(BackupRun.logPath(op))
            } else {
                context.getString(R.string.backup_not_finished, PersianFormat.isolate(BackupRun.logPath(op)))
            }
            // D3 + R9: unknown outcome keeps the irreversible family locked
            // until a fresh probe resolves it.
            markUnknown(status)
        }
        if (start is OperationStart.FamilyBusy) {
            busyOp = null
            failed = true
            status = if (start.snapshot.phase == OperationPhase.UNKNOWN) {
                context.getString(R.string.backup_previous_unknown)
            } else {
                context.getString(R.string.files_transfer_busy)
            }
        } else if (start is OperationStart.AlreadyRunning) {
            busyOp = null
            failed = true
            status = context.getString(R.string.backup_same_running)
        }
    }

    fun rememberPassphrase() {
        if (savePassphrase && passphrase.isNotEmpty()) {
            vault.put("backup_pass_${server.id}", passphrase)
        } else if (!savePassphrase) {
            vault.remove("backup_pass_${server.id}")
        }
    }

    fun download(file: BackupFile, uri: android.net.Uri) {
        val password = sshPassword() ?: return
        transferTarget = file.name
        transferring = true
        failed = false
        status = PersianFormat.loading(context.getString(R.string.backup_loading_download))
        // Phase 2 (transfer correctness): the archive is streamed into a
        // private cache file first, the exact byte count is verified, and only
        // then is it copied into the document the user picked. A failed or
        // cancelled download therefore never leaves a truncated file under the
        // final name; the empty placeholder document is deleted instead.
        val temp = java.io.File(
            context.cacheDir, "mrm-download-" + java.util.UUID.randomUUID().toString()
        )
        fun abort(message: String) {
            transferring = false
            transferTarget = null
            failed = true
            status = message
            runCatching {
                android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
        val start = transfers.launch(
            "download:" + file.name,
            context.getString(R.string.backup_op_download),
            onCancelled = { abort(context.getString(R.string.files_download_cancelled)) }
        ) {
            var written = 0L
            val chunks = BackupRun.chunkCount(file.sizeBytes)
            var thrown: Throwable? = null
            try {
                temp.outputStream().use { out ->
                    for (index in 0 until chunks) {
                        status = PersianFormat.loading(
                            context.getString(
                    R.string.backup_download_chunk,
                    PersianFormat.digits(index + 1), PersianFormat.digits(chunks)
                )
                        )
                        update(
                            progress = (written.toFloat() / file.sizeBytes.coerceAtLeast(1L))
                                .coerceIn(0f, 1f)
                        )
                        val result = JschSshClient().exec(
                            server, password, BackupRun.downloadChunkCommand(file.name, index)
                        ).getOrThrow()
                        val bytes = android.util.Base64.decode(
                            result.stdout.trim(), android.util.Base64.DEFAULT
                        )
                        out.write(bytes)
                        written += bytes.size
                    }
                }
                check(written == file.sizeBytes) {
                    //noinspection StringFormatMatches
                    context.getString(
                        R.string.backup_download_size_mismatch,
                        written, file.sizeBytes
                    )
                }
                context.contentResolver.openOutputStream(uri)?.use { dest ->
                    temp.inputStream().use { src -> src.copyTo(dest) }
                } ?: error(context.getString(R.string.files_dest_open_failed))
            } catch (cancelled: CancellationException) {
                // A cancellation is never reported as a finished download.
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                temp.delete()
            }
            val failure = thrown
            transferring = false
            transferTarget = null
            if (failure == null) {
                failed = false
                status = context.getString(R.string.backup_downloaded, file.sizeLabel)
                // D3: byte count was verified and the copy into the picked
                // document completed.
                succeed()
            } else {
                fail(failure.message ?: context.getString(R.string.files_download_failed))
                abort(context.getString(
                    R.string.files_download_failed_detail,
                    PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                ))
            }
        }
        if (start !is OperationStart.Started) {
            temp.delete()
            transferring = false
            transferTarget = null
            failed = true
            status = blockedByServerLock(context, start)
                ?: context.getString(R.string.files_transfer_busy)
        }
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val file = pendingDownload
        pendingDownload = null
        if (uri != null && file != null) download(file, uri)
    }

    fun upload(uri: android.net.Uri) {
        val password = sshPassword() ?: return
        transferTarget = "upload"
        transferring = true
        failed = false
        status = PersianFormat.loading(context.getString(R.string.backup_loading_upload))
        val start = transfers.launch(
            "upload",
            context.getString(R.string.backup_op_upload),
            onCancelled = {
                transferring = false
                transferTarget = null
                failed = true
                // D4: never claim the temp file is gone unless the cleanup was
                // confirmed; a cancelled transfer may leave /tmp/<name>.part.
                status = context.getString(R.string.files_upload_cancelled_hint)
            }
        ) {
            var stagedName: String? = null
            var finalized = false
            var thrown: Throwable? = null
            try {
                val displayName = context.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "backup.tar.gz"
                val cal = java.util.Calendar.getInstance()
                val stamp = "%04d%02d%02d-%02d%02d%02d".format(
                    cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH), cal.get(java.util.Calendar.HOUR_OF_DAY),
                    cal.get(java.util.Calendar.MINUTE), cal.get(java.util.Calendar.SECOND)
                )
                val name = BackupNames.uploadName(displayName, stamp)
                    ?: error(context.getString(R.string.backup_upload_archive_only))
                stagedName = name
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error(context.getString(R.string.backup_upload_read_failed))
                check(bytes.isNotEmpty()) { context.getString(R.string.backup_upload_empty_file) }
                check(bytes.size <= BackupRun.MAX_UPLOAD_BYTES) {
                    context.getString(R.string.backup_upload_too_big)
                }
                var offset = 0
                var first = true
                while (offset < bytes.size) {
                    val end = minOf(offset + BackupRun.UPLOAD_CHUNK_BYTES, bytes.size)
                    status = PersianFormat.loading(
                        context.getString(R.string.backup_upload_progress, PersianFormat.digits(end * 100 / bytes.size))
                    )
                    update(progress = (end.toFloat() / bytes.size).coerceIn(0f, 1f))
                    val chunk = android.util.Base64.encodeToString(
                        bytes.copyOfRange(offset, end), android.util.Base64.NO_WRAP
                    )
                    JschSshClient().exec(
                        server, password, BackupRun.uploadChunkCommand(name, chunk, first)
                    ).getOrThrow()
                    first = false
                    offset = end
                }
                // Phase 2: verify the staged byte count on the server before
                // the archive is moved under its final name. A short transfer
                // is refused instead of being finalized as a valid backup.
                val stagedProbe = JschSshClient().exec(
                    server, password, BackupRun.tempSizeCommand(name)
                ).getOrThrow()
                val stagedSize = parseSizeLine(stagedProbe.stdout)
                check(stagedSize != null && stagedSize == bytes.size.toLong()) {
                    context.getString(R.string.backup_upload_size_mismatch)
                }
                val finalizeResult = JschSshClient().exec(
                    server, password, BackupRun.finalizeUploadCommand(name)
                ).getOrThrow()
                check(finalizeResult.stdout.contains("done")) { context.getString(R.string.backup_upload_move_failed) }
                finalized = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                thrown = failure
            } finally {
                // Runs on failure and on cancellation alike, so a half-written
                // /tmp/<name>.part can never be stranded on the server.
                val leftover = stagedName
                if (!finalized && leftover != null) {
                    withContext(NonCancellable) {
                        runCatching {
                            JschSshClient().exec(
                                server, password, BackupRun.cleanupUploadCommand(leftover)
                            )
                        }
                    }
                }
            }
            val failure = thrown
            transferring = false
            transferTarget = null
            if (failure == null) {
                failed = false
                status = context.getString(R.string.backup_uploaded, PersianFormat.isolate(stagedName.orEmpty()))
                // D3: staged size verified and the atomic rename reported done.
                succeed()
                probe(afterOp = true)
            } else {
                failed = true
                status = context.getString(
                    R.string.backup_upload_failed_detail,
                    PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                )
                fail(failure.message ?: context.getString(R.string.files_upload_failed))
            }
        }
        if (start !is OperationStart.Started) {
            transferring = false
            transferTarget = null
            failed = true
            status = blockedByServerLock(context, start)
                ?: context.getString(R.string.files_transfer_busy)
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) upload(uri) }

    SurfaceCard(Modifier.fillMaxWidth(), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                PersianFormat.mixed(
                    stringResource(R.string.backup_archive_stays, BackupRun.BACKUP_DIR)
                ),
                color = Muted, fontSize = 12.sp
            )
            OutlinedButton(
                onClick = { probe() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
            ) {
                if (probing) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (state == null) stringResource(R.string.backup_refresh)
                else stringResource(R.string.backup_refresh_again),
                    color = LocalContentColor.current, fontWeight = FontWeight.Bold
                )
            }
            status?.takeUnless { probing }?.let { message ->
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (failed) {
                        Icon(Icons.Default.Info, null, tint = Danger, modifier = Modifier.size(18.dp))
                    } else if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Accent, strokeWidth = 2.dp)
                    }
                    Text(
                        message, color = if (failed) Danger else TermText, fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            state?.let { current ->
                val present = current.presentTargets
                val effectiveSchedule = scheduleChoice ?: current.schedule
                val effectiveKeep = keepChoice ?: current.keepCount
                val effectiveScheduleEncrypt = scheduleEncryptChoice ?: current.scheduledEncrypted
                val scheduleDirty = effectiveSchedule != current.schedule ||
                    (effectiveSchedule != BackupSchedule.OFF &&
                        (effectiveKeep != current.keepCount || effectiveScheduleEncrypt != current.scheduledEncrypted ||
                            (effectiveScheduleEncrypt && passphrase != schedulePassphraseBaseline)))
                val schedulePassphraseError = if (effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt) {
                    BackupRun.passphraseError(passphrase, passphraseConfirm)
                } else null
                val passphraseFieldsInManual = present.isNotEmpty() && encrypt
                if (present.isEmpty()) {
                    Text(
                        stringResource(R.string.backup_no_targets),
                        color = Warn, fontSize = 12.sp
                    )
                } else {
                    Text(stringResource(R.string.backup_pick_targets), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = scopeTargetId == null,
                            onClick = { scopeTargetId = null },
                            label = { Text(stringResource(R.string.backup_all_items), fontSize = 12.sp) },
                            colors = chipColors()
                        )
                        for (target in present) {
                            FilterChip(
                                selected = scopeTargetId == target.id,
                                onClick = { scopeTargetId = target.id },
                                label = { Text(PersianFormat.isolate(target.label), fontSize = 12.sp) },
                                colors = chipColors()
                            )
                        }
                    }
                    val scoped = scopeTargetId?.let { BackupCatalog.byId(it) }
                    if (scoped != null) {
                        Text(
                            PersianFormat.mixed(scoped.note), color = Faint,
                            fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().toggleable(value = encrypt, role = Role.Switch) {
                            encrypt = it
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.backup_encrypt_title), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                PersianFormat.mixed(stringResource(R.string.backup_encrypt_hint)),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        Switch(
                            encrypt, null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                                uncheckedThumbColor = Muted, uncheckedTrackColor = Raised,
                                uncheckedBorderColor = Line
                            )
                        )
                    }
                    if (passphraseFieldsInManual) {
                        BackupPassphraseFields(
                            passphrase = passphrase, confirm = passphraseConfirm, save = savePassphrase,
                            onPassphraseChange = { passphrase = it }, onConfirmChange = { passphraseConfirm = it },
                            onSaveChange = { savePassphrase = it }
                        )
                    }
                    Text(
                        stringResource(R.string.backup_db_volume_warning),
                        color = Warn, fontSize = 12.sp, lineHeight = 17.sp
                    )
                    val createBlocker = BackupRun.blocker(current, encrypt)
                    if (createBlocker != null) {
                        Text(PersianFormat.mixed(createBlocker), color = Danger, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            if (encrypt) {
                                val error = BackupRun.passphraseError(passphrase, passphraseConfirm)
                                if (error != null) {
                                    failed = true
                                    status = error
                                    return@Button
                                }
                            }
                            confirmCreate = true
                        },
                        enabled = !busy && createBlocker == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent, contentColor = AccentInk,
                            disabledContainerColor = Raised, disabledContentColor = Muted
                        )
                    ) {
                        if (busyOp == BackupOp.CREATE) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Icon(Icons.Default.Backup, null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.backup_create), color = LocalContentColor.current, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    PersianFormat.mixed(stringResource(R.string.backup_list_title, PersianFormat.digits(current.files.size))),
                    color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                if (current.files.isEmpty()) {
                    Text(stringResource(R.string.backup_empty), color = Muted, fontSize = 12.sp)
                }
                for (file in current.files) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Raised).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                PersianFormat.isolate(file.name),
                                color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, fontFamily = Mono,
                                modifier = Modifier.weight(1f),
                                maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                            if (file.encrypted) {
                                Spacer(Modifier.width(8.dp))
                                PanelBadge(stringResource(R.string.backup_encrypted_badge), Accent)
                            }
                        }
                        val dateLabel = if (file.modifiedEpochSeconds > 0) {
                            val format = java.text.SimpleDateFormat(
                                "yyyy/MM/dd HH:mm", java.util.Locale.US
                            )
                            PersianFormat.isolate(
                                PersianFormat.digits(
                                    format.format(java.util.Date(file.modifiedEpochSeconds * 1000))
                                )
                            )
                        } else stringResource(R.string.backup_unknown)
                        Text(
                            // Server timestamps are Gregorian; say so
                            // instead of letting them read as Jalali.
                            if (file.modifiedEpochSeconds > 0) {
                                stringResource(R.string.backup_file_meta, dateLabel, file.sizeLabel)
                            } else "$dateLabel · ${file.sizeLabel}",
                            color = Muted, fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    pendingDownload = file
                                    downloadLauncher.launch(file.name)
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = backupOutlinedColors
                            ) {
                                if (transferring && transferTarget == file.name) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Download, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.backup_download),
                                    color = LocalContentColor.current, fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    restoreFile = file
                                    restoreAck = false
                                    restorePassphrase = passphrase
                                    restoreError = null
                                },
                                enabled = !busy && current.canElevate,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = restoreButtonColors
                            ) {
                                if (busyOp == BackupOp.RESTORE && restoreTargetName == file.name) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Restore, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.backup_restore),
                                    color = LocalContentColor.current, fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = { deleteFile = file },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), colors = deleteButtonColors
                            ) {
                                Icon(Icons.Default.Delete, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.backup_delete),
                                    color = LocalContentColor.current, fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (!current.canElevate) {
                            Text(
                                PersianFormat.mixed(stringResource(R.string.backup_restore_needs_root)),
                                color = Muted, fontSize = 12.sp
                            )
                        }
                        if ((busyOp == BackupOp.RESTORE && restoreTargetName == file.name) ||
                            (transferring && transferTarget == file.name)
                        ) {
                            status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
                ) {
                    if (transferring && transferTarget == "upload") {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Upload, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_upload_from_phone), color = LocalContentColor.current, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (transferring && transferTarget == "upload") {
                    status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                }
                Text(
                    stringResource(R.string.backup_upload_limit),
                    color = Faint, fontSize = 12.sp
                )

                Text(stringResource(R.string.backup_schedule_title), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    PersianFormat.mixed(
                        stringResource(
                            if (current.schedule != BackupSchedule.OFF) R.string.backup_schedule_summary_on
                            else R.string.backup_schedule_summary_off,
                            current.schedule.label,
                            PersianFormat.digits(current.keepCount)
                        ) + if (current.schedule != BackupSchedule.OFF) {
                            if (current.scheduledEncrypted) {
                                stringResource(R.string.backup_schedule_summary_encrypted)
                            } else {
                                stringResource(R.string.backup_schedule_summary_plain)
                            }
                        } else ""
                    ),
                    color = Muted, fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in BackupSchedule.entries) {
                        FilterChip(
                            selected = effectiveSchedule == option,
                            onClick = { scheduleChoice = option },
                            label = { Text(option.label, fontSize = 12.sp) },
                            colors = chipColors()
                        )
                    }
                }
                if (effectiveSchedule != BackupSchedule.OFF) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.backup_keep_label), color = Muted, fontSize = 12.sp)
                        for (keep in listOf(3, 7, 14, 30)) {
                            FilterChip(
                                selected = effectiveKeep == keep,
                                onClick = { keepChoice = keep },
                                label = { Text(PersianFormat.mixed(stringResource(R.string.backup_keep_count, PersianFormat.digits(keep))), fontSize = 12.sp) },
                                colors = chipColors()
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = effectiveScheduleEncrypt, role = Role.Switch
                        ) { scheduleEncryptChoice = it },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.backup_schedule_encrypt_title), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                PersianFormat.mixed(
                                    stringResource(R.string.backup_schedule_pass_hint)
                                ),
                                color = Warn, fontSize = 12.sp
                            )
                        }
                        Switch(
                            effectiveScheduleEncrypt, null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentInk, checkedTrackColor = Accent,
                                uncheckedThumbColor = Muted, uncheckedTrackColor = Raised,
                                uncheckedBorderColor = Line
                            )
                        )
                    }
                    if (effectiveScheduleEncrypt && !passphraseFieldsInManual) {
                        BackupPassphraseFields(
                            passphrase = passphrase, confirm = passphraseConfirm, save = savePassphrase,
                            onPassphraseChange = { passphrase = it }, onConfirmChange = { passphraseConfirm = it },
                            onSaveChange = { savePassphrase = it }
                        )
                    }
                    Text(
                        stringResource(R.string.backup_schedule_body),
                        color = Faint, fontSize = 12.sp
                    )
                }
                val scheduleBlocker = BackupRun.blocker(
                    current, effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt
                )
                if (scheduleBlocker != null) {
                    Text(PersianFormat.mixed(scheduleBlocker), color = Danger, fontSize = 12.sp)
                }
                if (scheduleDirty) OutlinedButton(
                    onClick = {
                        scheduleValidationAttempted = true
                        if (schedulePassphraseError != null) return@OutlinedButton
                        scheduleValidationAttempted = false
                        confirmSchedule = true
                    },
                    enabled = !busy && scheduleDirty && scheduleBlocker == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = backupOutlinedColors
                ) {
                    if (busyOp == BackupOp.SCHEDULE) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(Icons.Default.Schedule, null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_apply_schedule), color = LocalContentColor.current, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (scheduleDirty && scheduleValidationAttempted && schedulePassphraseError != null) {
                    Text(
                        stringResource(R.string.backup_schedule_pass_incomplete, schedulePassphraseError),
                        color = Danger, fontSize = 12.sp
                    )
                }
                if (busyOp == BackupOp.SCHEDULE) {
                    status?.let { Text(it, color = if (failed) Danger else TermText, fontSize = 12.sp) }
                }

            }

            if (log.isNotBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        log,
                        color = TermText, fontSize = 11.sp, lineHeight = 16.sp, fontFamily = Mono,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TermBg).border(1.dp, LineSoft, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        }
    }

    if (confirmCreate) {
        val current = state
        val targets = if (scopeTargetId == null) {
            current?.presentTargets.orEmpty()
        } else {
            listOfNotNull(BackupCatalog.byId(scopeTargetId!!))
        }
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirmCreate = false },
            title = { Text(stringResource(R.string.backup_create), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        stringResource(
                            R.string.backup_confirm_body,
                            targets.joinToString(stringResource(R.string.panel_list_separator)) { it.label },
                            if (encrypt) " " + stringResource(R.string.backup_confirm_encrypted)
                            else " " + stringResource(R.string.backup_confirm_plain)
                        )
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCreate = false
                        if (encrypt) rememberPassphrase()
                        runOp(
                            BackupOp.CREATE,
                            BackupRun.createBody(targets, encrypt),
                            if (encrypt) passphrase else null,
                            context.getString(R.string.backup_created)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.backup_create_confirm), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmCreate = false }) {
                    Text(stringResource(R.string.backup_cancel), color = TextPrimary)
                }
            }
        )
    }

    if (confirmSchedule) {
        val current = state
        val effectiveSchedule = scheduleChoice ?: current?.schedule ?: BackupSchedule.OFF
        val effectiveKeep = keepChoice ?: current?.keepCount ?: 7
        val effectiveScheduleEncrypt = scheduleEncryptChoice ?: current?.scheduledEncrypted ?: false
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { confirmSchedule = false },
            title = { Text(stringResource(R.string.backup_schedule_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        if (effectiveSchedule == BackupSchedule.OFF) {
                            stringResource(R.string.backup_schedule_off_warning)
                        } else {
                            stringResource(
                                R.string.backup_schedule_on,
                                effectiveSchedule.label,
                                PersianFormat.digits(effectiveKeep)
                            ) + if (effectiveScheduleEncrypt) {
                                " " + stringResource(R.string.backup_schedule_pass_on)
                            } else {
                                " " + stringResource(R.string.backup_schedule_pass_off)
                            }
                        }
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSchedule = false
                        if (effectiveScheduleEncrypt) rememberPassphrase()
                        runOp(
                            BackupOp.SCHEDULE,
                            BackupRun.scheduleBody(
                                effectiveSchedule, effectiveKeep, effectiveScheduleEncrypt
                            ),
                            if (effectiveSchedule != BackupSchedule.OFF && effectiveScheduleEncrypt) {
                                passphrase
                            } else null,
                            context.getString(R.string.backup_schedule_applied)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.backup_apply_confirm), color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmSchedule = false }) {
                    Text(stringResource(R.string.backup_cancel), color = TextPrimary)
                }
            }
        )
    }

    restoreFile?.let { file ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { restoreFile = null; restoreError = null },
            title = { Text(stringResource(R.string.backup_restore_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        PersianFormat.mixed(
                            stringResource(R.string.backup_restore_body, file.name)
                        ),
                        color = Warn
                    )
                    if (file.encrypted) {
                        PasswordField(stringResource(R.string.backup_restore_pass_label), restorePassphrase, error = restoreError) {
                            restorePassphrase = it
                            restoreError = null
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = restoreAck,
                            onCheckedChange = { restoreAck = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Accent, checkmarkColor = AccentInk,
                                uncheckedColor = Muted
                            )
                        )
                        Text(
                            stringResource(R.string.backup_restore_ack),
                            color = TextPrimary, fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (file.encrypted) {
                            val error = BackupRun.passphraseError(restorePassphrase)
                            if (error != null) {
                                restoreError = error
                                return@Button
                            }
                        }
                        restoreError = null
                        restoreTargetName = file.name
                        restoreFile = null
                        runOp(
                            BackupOp.RESTORE,
                            BackupRun.restoreBody(file),
                            if (file.encrypted) restorePassphrase else null,
                            context.getString(R.string.backup_restored)
                        )
                    },
                    enabled = restoreAck,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Danger, contentColor = AccentInk,
                        disabledContainerColor = Raised, disabledContentColor = Muted
                    )
                ) { Text(stringResource(R.string.backup_restore_confirm), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { restoreFile = null; restoreError = null }) {
                    Text(stringResource(R.string.backup_cancel), color = TextPrimary)
                }
            }
        )
    }

    deleteFile?.let { file ->
        AlertDialog(
            containerColor = Surface, titleContentColor = TextPrimary, textContentColor = Muted,
            onDismissRequest = { deleteFile = null },
            title = { Text(stringResource(R.string.backup_delete_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        stringResource(R.string.backup_delete_body, file.name)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteFile = null
                        val password = sshPassword() ?: return@Button
                        transferring = true
                        val started = ops.launch("delete:" + file.name, context.getString(R.string.backup_op_delete), cancellable = false) {
                            val result = JschSshClient().exec(
                                server, password, BackupRun.deleteCommand(file.name)
                            )
                            transferring = false
                            result.fold(
                                {
                                    failed = false
                                    status = context.getString(R.string.backup_deleted)
                                    // D3: the delete command exited 0.
                                    succeed()
                                    probe(afterOp = true)
                                },
                                { e ->
                                    failed = true
                                    status = context.getString(
                        R.string.backup_delete_failed_detail,
                        PersianFormat.isolate(e.message ?: e.javaClass.simpleName)
                    )
                                    fail(e.message ?: context.getString(R.string.backup_delete_failed))
                                }
                            )
                        }
                        blockedByServerLock(context, started)?.let { message ->
                            transferring = false
                            failed = true
                            status = message
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Danger, contentColor = AccentInk
                    )
                ) { Text(stringResource(R.string.backup_delete), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteFile = null }) {
                    Text(stringResource(R.string.backup_cancel), color = TextPrimary)
                }
            }
        )
    }
}
