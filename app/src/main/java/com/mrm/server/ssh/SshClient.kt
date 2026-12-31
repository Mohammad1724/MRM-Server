package com.mrm.server.ssh

import com.mrm.server.model.HostKeyChangedException
import com.mrm.server.model.HostKeyVerdict
import com.mrm.server.model.HostKeys
import com.mrm.server.model.ProxyType
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStats
import com.mrm.server.model.ServerStatsParser
import com.mrm.server.model.ServerStatsProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.ProxyHTTP
import com.jcraft.jsch.ProxySOCKS5
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpProgressMonitor
import com.jcraft.jsch.UserInfo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

data class SshResult(val exitCode: Int, val stdout: String, val stderr: String)

/** SSH boundary: UI/recipes depend only on this, never on a concrete library. */
interface SshClient {
 suspend fun testConnection(profile: ServerProfile, password: String): Result<String>
 suspend fun exec(
  profile: ServerProfile,
  password: String,
  command: String,
  timeoutMs: Long = 30_000
 ): Result<SshResult>

 /**
  * Exec with bytes delivered on the channel's stdin instead of inside
  * the command string, so a secret payload never appears in the remote
  * process list / shell history. Default keeps non-JSch implementers
  * compiling: empty stdin delegates to [exec], anything else fails
  * loudly instead of silently dropping the payload.
  */
 suspend fun execWithStdin(
  profile: ServerProfile, password: String, command: String, stdin: ByteArray
 ): Result<SshResult> =
  if (stdin.isEmpty()) exec(profile, password, command)
  else Result.failure(
   UnsupportedOperationException("execWithStdin is not supported by this SSH client")
  )

 /**
  * Stream one remote file to [output] over SFTP (one session, real
  * progress, cancellable). The caller owns and closes [output].
  * Returns the transferred byte count.
  */
 suspend fun downloadFile(
  profile: ServerProfile,
  password: String,
  remotePath: String,
  output: OutputStream,
  onProgress: (Long) -> Unit = {},
  isCancelled: () -> Boolean = { false }
 ): Result<Long> = Result.failure(
  UnsupportedOperationException("downloadFile is not supported by this SSH client")
 )

 /**
  * Stream [input] to [remotePath] over SFTP. The caller owns and closes
  * [input]. Returns the transferred byte count.
  */
 suspend fun uploadFile(
  profile: ServerProfile,
  password: String,
  remotePath: String,
  input: InputStream,
  onProgress: (Long) -> Unit = {},
  isCancelled: () -> Boolean = { false }
 ): Result<Long> = Result.failure(
  UnsupportedOperationException("uploadFile is not supported by this SSH client")
 )

 /**
  * Log in once and collect the read-only stats snapshot. Latency is the
  * measured SSH round trip for that exec, minus the probe's own CPU
  * sampling sleep, so the number stays honest.
  */
 suspend fun fetchStats(profile: ServerProfile, password: String): Result<ServerStats> {
  val started = System.nanoTime()
  return exec(profile, password, ServerStatsProbe.command).mapCatching { result ->
   val elapsedMs = (System.nanoTime() - started) / 1_000_000
   val latency = (elapsedMs - ServerStatsProbe.CPU_SAMPLE_MS).coerceAtLeast(0).toInt()
   val stats = ServerStatsParser.parse(result.stdout, latency)
   // A login that produced no recognisable output is not a success.
   check(stats.osName != null || stats.uptimeSeconds != null || stats.cpuPercent != null) {
    "سرور پاسخ داد ولی آمار قابل خواندن نبود"
   }
   stats
  }
 }
}

/**
 * Host-key pin store wiring. The activity and the health worker register
 * vault-backed provider/learner once; every SSH connection then verifies
 * against the pin. Keeping pins in separate vault entries (not inside the
 * profile list) means existing servers migrate with zero format change:
 * the first connection after this update records the key (TOFU), every
 * later one must match it.
 */
object HostKeyPins {
 internal class Store(
  private val provider: (String) -> String?,
  private val learner: (String, String, String?) -> Boolean
 ) {
  fun lookup(serverId: String): String? = try {
   val pin = provider(serverId)
   if (pin != null && pin.isBlank()) throw HostKeyPinStorageException(READ_ERROR)
   pin
  } catch (e: HostKeyPinStorageException) {
   throw e
  } catch (e: Exception) {
   throw HostKeyPinStorageException(READ_ERROR, e)
  }

  fun commit(serverId: String, fingerprint: String, algorithm: String?) {
   val saved = try { learner(serverId, fingerprint, algorithm) } catch (e: Exception) {
    throw HostKeyPinStorageException(WRITE_ERROR, e)
   }
   if (!saved) throw HostKeyPinStorageException(WRITE_ERROR)
  }
 }

 @Volatile private var registered: Store? = null

 fun register(
  provider: (String) -> String?,
  learner: (String, String, String?) -> Boolean
 ) {
  // Publish provider + learner together: a concurrent worker/activity
  // registration must never leave a connection with half a store.
  registered = Store(provider, learner)
 }

 internal fun current(store: Store? = registered): Store =
  store ?: throw HostKeyPinStorageException(UNAVAILABLE_ERROR)

 private const val UNAVAILABLE_ERROR = "ذخیرهٔ کلیدهای SSH آماده نیست؛ اتصال برای امنیت قطع شد"
 private const val READ_ERROR = "کلید SSH سرور خوانده نشد؛ اتصال برای امنیت قطع شد"
 private const val WRITE_ERROR = "اثر انگشت کلید سرور ذخیره نشد؛ اتصال برای امنیت قطع شد"
}

class HostKeyPinStorageException(message: String, cause: Throwable? = null) :
 IllegalStateException(message, cause)

/**
 * JSch implementation with TOFU host-key pinning: first use records the
 * fingerprint, a matching key connects, a changed key aborts before the
 * password is ever sent and surfaces [HostKeyChangedException]. Blind
 * trust (StrictHostKeyChecking=no) is gone.
 */
class JschSshClient : SshClient {
 private fun openSession(profile: ServerProfile, password: String): Session {
  // Snapshot once per session; missing registration must never become TOFU.
  val pinStore = HostKeyPins.current()
  val jsch = JSch()
  var changed: HostKeyChangedException? = null
  var pinFailure: Exception? = null
  // TOFU staging: a first-use fingerprint is only remembered here and
  // committed through the learner AFTER authentication succeeds, so a
  // failed login (or a MITM that cannot complete auth) never pins a key.
  var stagedFingerprint: String? = null
  var stagedAlgorithm: String? = null
  jsch.hostKeyRepository = object : HostKeyRepository {
   override fun check(host: String?, key: ByteArray?): Int {
    if (key == null || key.isEmpty()) return HostKeyRepository.CHANGED
    val presented = HostKeys.fingerprint(key)
    val pinned = try { pinStore.lookup(profile.id) } catch (e: Exception) {
     pinFailure = e
     return HostKeyRepository.CHANGED
    }
    return when (HostKeys.verdict(pinned, presented)) {
     HostKeyVerdict.FIRST_USE -> {
      stagedFingerprint = presented
      stagedAlgorithm = HostKeys.algorithm(key)
      HostKeyRepository.OK
     }
     HostKeyVerdict.MATCH -> HostKeyRepository.OK
     HostKeyVerdict.CHANGED -> {
      changed = HostKeyChangedException(profile.name, pinned.orEmpty(), presented)
      HostKeyRepository.CHANGED
     }
    }
   }
   override fun add(hostkey: HostKey?, ui: UserInfo?) = Unit
   override fun remove(host: String?, type: String?) = Unit
   override fun remove(host: String?, type: String?, key: ByteArray?) = Unit
   override fun getHostKey(): Array<HostKey> = emptyArray()
   override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
   override fun getKnownHostsRepositoryID(): String = "mrm-hostkey-pins"
  }
  val session = jsch.getSession(profile.username, profile.host, profile.port)
  session.setPassword(password)
  session.setConfig("StrictHostKeyChecking", "yes")
  // Password auth only: never offer publickey/agent methods we do not
  // manage, and keep keyboard-interactive for servers that wrap PAM.
  session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
  when (profile.proxy.type) {
   ProxyType.SOCKS5 -> session.setProxy(ProxySOCKS5(profile.proxy.host, profile.proxy.port).apply {
     if (profile.proxy.username.isNotBlank()) setUserPasswd(profile.proxy.username, profile.proxy.password)
   })
   ProxyType.HTTP -> session.setProxy(ProxyHTTP(profile.proxy.host, profile.proxy.port).apply {
     if (profile.proxy.username.isNotBlank()) setUserPasswd(profile.proxy.username, profile.proxy.password)
   })
   ProxyType.NONE -> Unit
  }
  try {
   session.connect(15_000)
  } catch (e: Exception) {
   // Replace JSch's terse "HostKey has been changed" with the full
   // warning, including both fingerprints and the recovery path.
   pinFailure?.let { throw it }
   changed?.let { throw it }
   throw e
  }
  (pinFailure ?: changed)?.let { failure ->
   runCatching { session.disconnect() }
   throw failure
  }
  // Authentication succeeded: only now commit a first-use pin. A false
  // commit or a missing store must never silently leave SSH unpinned.
  stagedFingerprint?.let { fingerprint ->
   try {
    pinStore.commit(profile.id, fingerprint, stagedAlgorithm)
   } catch (e: Exception) {
    runCatching { session.disconnect() }
    throw e
   }
  }
  return session
 }

 override suspend fun testConnection(profile: ServerProfile, password: String): Result<String> =
  exec(profile, password, "uname -srm").map { it.stdout.trim() }

 override suspend fun exec(
  profile: ServerProfile,
  password: String,
  command: String,
  timeoutMs: Long
 ): Result<SshResult> =
  execInternal(profile, password, command, stdin = null, timeoutMs = timeoutMs)

 override suspend fun execWithStdin(
  profile: ServerProfile, password: String, command: String, stdin: ByteArray
 ): Result<SshResult> = execInternal(profile, password, command, stdin, timeoutMs = 30_000)

 override suspend fun downloadFile(
  profile: ServerProfile,
  password: String,
  remotePath: String,
  output: OutputStream,
  onProgress: (Long) -> Unit,
  isCancelled: () -> Boolean
 ): Result<Long> = withContext(Dispatchers.IO) {
  try {
   val opened = openSession(profile, password)
   try {
    opened.timeout = 60_000
    val channel = opened.openChannel("sftp") as ChannelSftp
    channel.connect(15_000)
    try {
     var transferred = 0L
     channel.get(remotePath, output, object : SftpProgressMonitor {
      override fun init(op: Int, src: String?, dest: String?, max: Long) = Unit
      override fun count(count: Long): Boolean {
       transferred += count
       onProgress(transferred)
       return !isCancelled()
      }
      override fun end() = Unit
     })
     output.flush()
     if (isCancelled()) error("انتقال لغو شد")
     Result.success(transferred)
    } finally { channel.disconnect() }
   } finally { runCatching { opened.disconnect() } }
  } catch (cancelled: CancellationException) {
   // Phase 2 (M-05/CR-01): a cancellation is neither a normal failure
   // nor a success. Rethrow so structured concurrency keeps working;
   // the finally blocks above already closed the channel and session.
   throw cancelled
  } catch (failure: Throwable) {
   Result.failure(failure)
  }
 }

 override suspend fun uploadFile(
  profile: ServerProfile,
  password: String,
  remotePath: String,
  input: InputStream,
  onProgress: (Long) -> Unit,
  isCancelled: () -> Boolean
 ): Result<Long> = withContext(Dispatchers.IO) {
  try {
   val opened = openSession(profile, password)
   try {
    opened.timeout = 60_000
    val channel = opened.openChannel("sftp") as ChannelSftp
    channel.connect(15_000)
    try {
     var transferred = 0L
     channel.put(input, remotePath, object : SftpProgressMonitor {
      override fun init(op: Int, src: String?, dest: String?, max: Long) = Unit
      override fun count(count: Long): Boolean {
       transferred += count
       onProgress(transferred)
       return !isCancelled()
      }
      override fun end() = Unit
     }, ChannelSftp.OVERWRITE)
     if (isCancelled()) error("انتقال لغو شد")
     Result.success(transferred)
    } finally { channel.disconnect() }
   } finally { runCatching { opened.disconnect() } }
  } catch (cancelled: CancellationException) {
   throw cancelled
  } catch (failure: Throwable) {
   Result.failure(failure)
  }
 }

 private suspend fun execInternal(
  profile: ServerProfile,
  password: String,
  command: String,
  stdin: ByteArray?,
  timeoutMs: Long
 ): Result<SshResult> =
  withContext(Dispatchers.IO) {
   try {
    val opened = openSession(profile, password)
    try {
     val channel = opened.openChannel("exec") as ChannelExec
     channel.setCommand(command)
     if (stdin != null) channel.setInputStream(ByteArrayInputStream(stdin))
     val out = BoundedOutputStream(MAX_OUTPUT_BYTES)
     val err = BoundedOutputStream(MAX_OUTPUT_BYTES)
     channel.outputStream = out; channel.setErrStream(err)
     channel.connect(15_000)
     try {
      val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(1_000)
      while (!channel.isClosed) {
       check(System.currentTimeMillis() < deadline) { "پاسخ سرور بیش از حد طول کشید" }
       // Phase 2: delay() is a cancellation point, so cancelling the
       // operation (or losing the screen) aborts this wait instead of
       // pinning an IO thread on Thread.sleep for the whole timeout.
       delay(POLL_INTERVAL_MS)
      }
      Result.success(SshResult(channel.exitStatus, out.text(), err.text()))
     } finally { channel.disconnect() }
    } finally { runCatching { opened.disconnect() } }
   } catch (cancelled: CancellationException) {
    throw cancelled
   } catch (failure: Throwable) {
    Result.failure(failure)
   }
  }

 companion object {
  /** Per-stream cap: a chatty/hostile server must not OOM the phone. */
  private const val MAX_OUTPUT_BYTES = 2 * 1024 * 1024

  /** Poll cadence while an exec channel is open; short enough to feel live. */
  private const val POLL_INTERVAL_MS = 50L
 }
}

/**
 * OutputStream that keeps at most [limit] bytes and counts the rest,
 * appending a truncation marker when anything was dropped. JSch writes
 * from its own threads, so every write is synchronised.
 */
private class BoundedOutputStream(private val limit: Int) : OutputStream() {
 private val buffer = ByteArrayOutputStream()
 private var dropped = 0L

 @Synchronized
 override fun write(b: Int) {
  if (buffer.size() < limit) buffer.write(b) else dropped++
 }

 @Synchronized
 override fun write(b: ByteArray, off: Int, len: Int) {
  val room = limit - buffer.size()
  when {
   room >= len -> buffer.write(b, off, len)
   room > 0 -> {
    buffer.write(b, off, room)
    dropped += (len - room).toLong()
   }
   else -> dropped += len.toLong()
  }
 }

 @Synchronized
 fun text(): String {
  val body = buffer.toString("UTF-8")
  return if (dropped > 0) {
   body + "\n[... خروجی بریده شد؛ سقف ۲ مگابایت ...]"
  } else body
 }
}
