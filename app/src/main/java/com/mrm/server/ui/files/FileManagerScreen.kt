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
        mutableStateOf(200)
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
            status = "رمز این سرور روی گوشی پیدا نشد؛ سرور را ویرایش و رمز را دوباره وارد کن."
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
        reads.launch("load", "باز کردن پوشه", foreground = false) {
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
                val message = "پوشه باز نشد؛ شاید وجود ندارد یا اجازهٔ خواندنش را نداری." +
                    " مسیر: ${PersianFormat.isolate(target)}" +
                    (lastError?.takeIf { it.isNotBlank() }
                        ?.let { " جزئیات: ${PersianFormat.isolate(it.take(240))}" } ?: "")
                failed = true
                status = message
                loadFailure = target to message
                fail(lastError ?: "پوشه باز نشد")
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
                        fail(error = "کد خروج ${r.exitCode}")
                        status = when (r.exitCode) {
                            17 -> "انجام نشد؛ فایل یا پوشه‌ای با همین نام از قبل هست."
                            18 -> "انجام نشد؛ پوشه را نمی‌شود داخل خودش کپی یا جابه‌جا کرد."
                            19 -> "انجام نشد؛ مقصد همان جای فعلی است."
                            20 -> "انجام نشد؛ فایل یا پوشه پیدا نشد."
                            else -> "انجام نشد (کد خروج ${PersianFormat.digits(r.exitCode)}): " +
                                PersianFormat.isolate(
                                    r.stderr.trim().take(300)
                                        .ifBlank { r.stdout.trim().take(300) }
                                )
                        }
                    }
                },
                { e ->
                    failed = true
                    fail(e.message ?: "انجام نشد")
                    status = "انجام نشد: ${PersianFormat.isolate(e.message ?: e.javaClass.simpleName)}"
                }
            )
        }
        blockedByServerLock(started)?.let { message ->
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
            status = "این مورد همین‌جاست؛ جابه‌جایی لازم نیست."
            clipboardPath = null
            clipboardName = null
            return
        }
        val mode = if (!clipboardMove && sameDirectory) {
            FileConflictMode.KEEP_BOTH
        } else conflict
        runOperation(
            if (clipboardMove) "جابه‌جایی $name" else "کپی $name",
            FileManager.copyMoveCommand(
                source, destination, clipboardMove, mode, useSudoForWrite()
            ),
            if (clipboardMove) "«$name» جابه‌جا شد." else "«$name» کپی شد.",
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
        reads.launch("properties", "خواندن مشخصات فایل", foreground = false) {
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
                status = "مشخصات گرفته نشد؛ فایل شاید حذف شده یا اجازه‌اش را نداری."
                fail("مشخصات فایل خوانده نشد")
            }
        }
    }

    fun download(entry: RemoteEntry, uri: android.net.Uri) {
        val pass = password() ?: return
        val source = entryPath(entry)
        val useChunk = listing?.privileged == true ||
            (!entry.readable && listing?.sudoAvailable == true)
        cancelTransfer = false
        transferLabel = "دانلود ${entry.name}"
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
            "دانلود ${entry.name}",
            onCancelled = { abortDownload("دانلود لغو شد؛ فایل ناقص روی گوشی ذخیره نشد.") }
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
                                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
                                val result = JschSshClient().exec(
                                    server, pass,
                                    FileManager.downloadChunkCommand(source, index, useSudo = true)
                                ).getOrThrow()
                                check(result.exitCode == 0) { "خواندن فایل از سرور ناموفق بود" }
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
                    } ?: error("فایل موقت روی گوشی ساخته نشد")
                }
                if (entry.kind != RemoteEntryKind.SYMLINK && written != entry.sizeBytes) {
                    error("حجم دانلود کامل نیست؛ فایل روی سرور شاید هم‌زمان تغییر کرده باشد")
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        temp.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("فایل مقصد روی گوشی باز نشد")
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
                status = "«${entry.name}» دانلود شد (${PersianFormat.bytes(entry.sizeBytes)})."
                // D3: size verified and the copy into the picked document done.
                succeed()
            } else if (wasCancelled) {
                // D2/D3: a real cancel is CANCELLED, not a failure.
                finishAs(OperationPhase.CANCELLED, detail = "انتقال لغو شد")
                abortDownload("دانلود لغو شد؛ فایل ناقص روی گوشی ذخیره نشد.")
            } else {
                fail(failure.message ?: "دانلود کامل نشد")
                abortDownload(
                    "دانلود کامل نشد: " +
                        PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                )
            }
        }
        if (start !is OperationStart.Started) {
            temp.delete()
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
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
            status = "این پوشه فقط با sudo قابل نوشتن است و آپلود چنین فایل بزرگی از این مسیر امن نیست؛ اول پوشهٔ قابل نوشتن انتخاب کن."
            return
        }
        val tempName = ".mrm-upload-${UUID.randomUUID()}"
        val tempPath = FileManager.joinPath(destination, tempName) ?: return
        cancelTransfer = false
        transferLabel = "آپلود $name"
        transferDone = 0L
        transferTotal = size
        failed = false
        status = null
        val start = transfers.launch(
            "upload",
            "آپلود $name",
            onCancelled = {
                transferLabel = null
                cancelTransfer = false
                failed = true
                // D4: the confirmed-cleanup claim only belongs to the failure
                // path, which knows tempRemoved; a cancel may leave the temp file.
                status = "آپلود لغو شد؛ نسخهٔ ناقص ساخته نشد. اگر فایل موقت روی سرور مانده باشد، از مدیر فایل پاکش کن."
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
                                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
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
                                            "ساخت فایل موقت روی سرور ناموفق بود"
                                        }
                                    }
                                    reading = false
                                    break
                                }
                                check(
                                    total + filled <=
                                        FileManager.MAX_PRIVILEGED_UPLOAD_BYTES
                                ) {
                                    "فایل برای آپلود با sudo بیش از حد بزرگ است"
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
                                    "نوشتن فایل روی سرور ناموفق بود"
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
                    } ?: error("فایل روی گوشی خوانده نشد")
                }
                check(!cancelTransfer && !session.isCancelled) { "انتقال لغو شد" }
                check(uploadedBytes > 0L) { "فایلی برای آپلود خوانده نشد" }
                // Phase 2: the staged byte count is verified before the temp
                // file is renamed, so a short transfer can never become a
                // truncated file under the final name.
                val staged = JschSshClient().exec(
                    server, pass, FileManager.tempSizeCommand(tempPath, useSudo)
                ).getOrThrow()
                val remoteSize = parseSizeLine(staged.stdout)
                check(remoteSize != null && remoteSize == uploadedBytes) {
                    "حجم فایل روی سرور با فایل اصلی یکی نیست؛ نسخهٔ ناقص ساخته نشد"
                }
                val finalizedResult = JschSshClient().exec(
                    server, pass,
                    FileManager.finalizeUploadCommand(tempPath, destination, name, conflict, useSudo)
                ).getOrThrow()
                check(finalizedResult.exitCode == 0) {
                    if (finalizedResult.exitCode == 17) {
                        "فایلی با همین نام از قبل هست"
                    } else {
                        "قرار دادن فایل در پوشهٔ مقصد ناموفق بود"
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
                status = "«$name» آپلود شد."
                // D3: staged size verified on the server and the atomic rename
                // succeeded.
                succeed()
                load(destination, preserveStatus = true)
            } else {
                failed = true
                if (wasCancelled) {
                    // D2/D3: a real cancel is CANCELLED, not a failure.
                    finishAs(OperationPhase.CANCELLED, detail = "انتقال لغو شد")
                } else {
                    fail(failure.message ?: "آپلود کامل نشد")
                }
                status = when {
                    wasCancelled && tempRemoved ->
                        "آپلود لغو شد و فایل موقت از سرور پاک شد."
                    wasCancelled ->
                        "آپلود لغو شد؛ فایل موقت روی سرور ماند و باید دستی پاک شود."
                    else -> "آپلود کامل نشد: " +
                        PersianFormat.isolate(failure.message ?: failure.javaClass.simpleName)
                }
            }
        }
        if (start !is OperationStart.Started) {
            transferLabel = null
            cancelTransfer = false
            failed = true
            status = blockedByServerLock(start)
                ?: "یک انتقال دیگر روی این سرور در حال اجراست؛ تا پایانش صبر کن."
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
            status = "نام فایل برای سرور معتبر نیست: $validation"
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
                    ServerStatus.ONLINE -> "آنلاین"
                    ServerStatus.WARNING -> "هشدار"
                    ServerStatus.OFFLINE -> "آفلاین"
                    ServerStatus.UNKNOWN -> "بررسی نشده"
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
                        "فضای آزاد: " +
                            PersianFormat.kibibytes(current.diskAvailableKb)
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
                    "${PersianFormat.digits(folderCount)} پوشه · " +
                        "${PersianFormat.digits(fileCount)} فایل"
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
                        title = "پوشه باز نشد",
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
                                        "تلاش دوباره",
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
                LoadingState(PersianFormat.loading("در حال گرفتن مشخصات…"))
            }
            if (loading && currentListing != null) {
                PremiumCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(MrmSpacing.Xxs)) {
                        LoadingState(
                            PersianFormat.loading("در حال تازه‌سازی فهرست…")
                        )
                        Text(
                            "فهرست قبلی تا پایان بررسی نمایش داده می‌شود.",
                            color = MrmColors.SecondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = true
                        )
                    }
                }
            }

            when {
                loading && currentListing == null -> {
                    LoadingState(PersianFormat.loading("در حال باز کردن پوشه…"))
                }
                currentListing == null -> {
                    FilesEmptyState(
                        title = "فایل‌ها هنوز باز نشده‌اند",
                        message = "پوشهٔ خانه را باز کن تا فایل‌های سرور دیده شوند.",
                        actionText = if (retryLoadTarget != "~") {
                            "باز کردن پوشهٔ خانه"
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
                            search.isNotBlank() -> "چیزی با این جستجو پیدا نشد"
                            hiddenOnly -> "فقط فایل‌های مخفی در فهرست فعلی هستند"
                            else -> "این پوشه خالی است"
                        },
                        message = when {
                            search.isNotBlank() ->
                                "نام دیگری را جستجو کن یا جستجو را پاک کن."
                            hiddenOnly ->
                                "برای دیدنشان نمایش فایل‌های مخفی را روشن کن."
                            else ->
                                "با «ایجاد جدید» پوشه بساز یا فایل آپلود کن."
                        },
                        actionText = when {
                            search.isNotEmpty() -> "پاک کردن جستجو"
                            hiddenOnly -> "نمایش فایل‌های مخفی"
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
                        FilesSectionHeader("پوشه‌ها")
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
                        FilesSectionHeader("فایل‌ها")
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
                            text = "نمایش بیشتر (${PersianFormat.digits(renderedEntries.size)} از ${PersianFormat.digits(visibleEntries.size)})",
                            onClick = { renderLimit += 200 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (currentListing.truncated) {
                        Text(
                            "فقط ${PersianFormat.digits(FileManager.MAX_ENTRIES)} مورد اول گرفته شد؛ جستجو هم فقط روی همین‌هاست. برای بقیه وارد زیرپوشه شو.",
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
                        status = "«${entry.name}» برای کپی انتخاب شد؛ به پوشهٔ مقصد برو و چسباندن را بزن."
                        failed = false
                    }
                },
                onMove = {
                    if (entry != null) {
                        clipboardPath = entryPath(entry)
                        clipboardName = entry.name
                        clipboardMove = true
                        selected = null
                        status = "«${entry.name}» برای جابه‌جایی انتخاب شد؛ به پوشهٔ مقصد برو و چسباندن را بزن."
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
            title = { Text("پوشهٔ تازه", fontWeight = FontWeight.Bold) },
            text = {
                Field(
                    label = "نام پوشه",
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
                            "ساخت پوشهٔ $name",
                            FileManager.mkdirCommand(
                                listing?.path ?: path, name, useSudoForWrite()
                            ),
                            "پوشهٔ «$name» ساخته شد."
                        )
                    },
                    enabled = validation == null && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("بساز", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMkdir = false }) {
                    Text("لغو", color = TextPrimary)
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
            title = { Text("تغییر نام", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(PersianFormat.mixed("نام تازه برای ${entry.name}"))
                    Field(
                        label = "نام تازه",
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
                            "تغییر نام ${entry.name}",
                            FileManager.renameCommand(
                                entryPath(entry), newName, useSudoForWrite()
                            ),
                            "نام به «$newName» تغییر کرد."
                        )
                    },
                    enabled = validation == null && renameText != entry.name && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent, contentColor = AccentInk
                    )
                ) { Text("تغییر بده", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameEntry = null }) {
                    Text("لغو", color = TextPrimary)
                }
            }
        )
    }

    deleteEntry?.let { entry ->
        ConfirmationDialog(
            title = "حذف شود؟",
            message = PersianFormat.mixed(
                "«${entry.name}» از ${entryPath(entry)} حذف می‌شود." +
                    if (entry.isDirectory) {
                        "\n\nاین پوشه و همهٔ داخلش پاک می‌شود و برگشتی ندارد."
                    } else {
                        "\n\nاین کار برگشتی ندارد."
                    }
            ),
            confirmText = "حذف کن",
            destructive = true,
            onDismiss = { deleteEntry = null },
            onConfirm = {
                if (!busy) {
                    deleteEntry = null
                    runOperation(
                        "حذف ${entry.name}",
                        FileManager.deleteCommand(entryPath(entry), useSudoForWrite()),
                        "«${entry.name}» حذف شد.",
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
            title = { Text("هم‌نام وجود دارد", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "در این پوشه موردی با نام ${clipboardName.orEmpty()} هست. جایگزینی آن را کامل و برگشت‌ناپذیر پاک می‌کند. چه کار کنم؟"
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
                ) { Text("هر دو را نگه دار", color = AccentInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { pasteConflict = false }) {
                        Text("لغو", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            pasteConflict = false
                            paste(FileConflictMode.REPLACE)
                        }
                    ) { Text("جایگزین کن", color = Danger) }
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
            title = { Text("هم‌نام وجود دارد", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    PersianFormat.mixed(
                        "در این پوشه فایلی با نام ${pendingUploadName.orEmpty()} هست. جایگزینی آن را برگشت‌ناپذیر پاک می‌کند و مجوزش را نگه می‌دارد. چه کار کنم؟"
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
                ) { Text("هر دو را نگه دار", color = AccentInk, fontWeight = FontWeight.Bold) }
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
                    ) { Text("لغو", color = TextPrimary) }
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
                    ) { Text("جایگزین کن", color = Danger) }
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
                    PersianFormat.mixed("مشخصات ${FileManager.baseName(item.path)}"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    Modifier.heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    DetailRow("مسیر", item.path, ltr = true, copyable = true)
                    DetailRow("نوع", item.kindLabel)
                    DetailRow(
                        "حجم",
                        PersianFormat.bytes(item.directorySizeBytes ?: item.sizeBytes)
                    )
                    if (item.directorySizeBytes != null && item.sizeBytes != null) {
                        DetailRow("حجم خود پوشه", PersianFormat.bytes(item.sizeBytes))
                    }
                    DetailRow("مجوز", "${item.modeOctal} · ${item.modeSymbolic}", ltr = true)
                    DetailRow("مالک", item.owner, ltr = true)
                    DetailRow("گروه", item.group, ltr = true)
                    DetailRow(
                        "تغییر (میلادی)",
                        PersianFormat.fileDate(item.modifiedEpochSeconds)
                    )
                    DetailRow(
                        "دسترسی (میلادی)",
                        PersianFormat.fileDate(item.accessedEpochSeconds)
                    )
                    DetailRow(
                        "تغییر وضعیت (میلادی)",
                        PersianFormat.fileDate(item.changedEpochSeconds)
                    )
                    item.symlinkTarget?.let {
                        DetailRow("هدف پیوند", it, ltr = true, copyable = true)
                    }
                    DetailRow("inode", item.inode, ltr = true)
                    DetailRow(
                        "پیوندها",
                        item.links?.let { PersianFormat.digits(it) } ?: "نامشخص"
                    )
                    item.filesystem?.let { DetailRow("فایل‌سیستم", it, ltr = true) }
                    if (item.diskTotalKb != null && item.diskAvailableKb != null) {
                        DetailRow(
                            "فضای آزاد دیسک",
                            "${PersianFormat.kibibytes(item.diskAvailableKb)} از " +
                                PersianFormat.kibibytes(item.diskTotalKb)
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
                ) { Text("بستن", color = AccentInk, fontWeight = FontWeight.Bold) }
            }
        )
    }
}
