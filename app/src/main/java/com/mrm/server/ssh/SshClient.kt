package com.mrm.server.ssh

import com.mrm.server.model.HostKeyChangedException
import com.mrm.server.model.HostKeyVerdict
import com.mrm.server.model.HostKeys
import com.mrm.server.model.ProxyType
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStats
import com.mrm.server.model.ServerStatsParser
import com.mrm.server.model.ServerStatsProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.ProxyHTTP
import com.jcraft.jsch.ProxySOCKS5
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import java.io.ByteArrayOutputStream

data class SshResult(val exitCode: Int, val stdout: String, val stderr: String)

/** SSH boundary: UI/recipes depend only on this, never on a concrete library. */
interface SshClient {
 suspend fun testConnection(profile: ServerProfile, password: String): Result<String>
 suspend fun exec(profile: ServerProfile, password: String, command: String): Result<SshResult>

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
 @Volatile var provider: ((serverId: String) -> String?)? = null
 @Volatile var learner: ((serverId: String, fingerprint: String, algorithm: String?) -> Unit)? = null

 fun register(
  provider: (String) -> String?,
  learner: (String, String, String?) -> Unit
 ) {
  this.provider = provider
  this.learner = learner
 }
}

/**
 * JSch implementation with TOFU host-key pinning: first use records the
 * fingerprint, a matching key connects, a changed key aborts before the
 * password is ever sent and surfaces [HostKeyChangedException]. Blind
 * trust (StrictHostKeyChecking=no) is gone.
 */
class JschSshClient : SshClient {
 private fun openSession(profile: ServerProfile, password: String): Session {
  val jsch = JSch()
  var changed: HostKeyChangedException? = null
  jsch.hostKeyRepository = object : HostKeyRepository {
   override fun check(host: String?, key: ByteArray?): Int {
    if (key == null || key.isEmpty()) return HostKeyRepository.CHANGED
    val presented = HostKeys.fingerprint(key)
    val pinned = HostKeyPins.provider?.invoke(profile.id)
    return when (HostKeys.verdict(pinned, presented)) {
     HostKeyVerdict.FIRST_USE -> {
      // Trust on first use: record now, enforce from the next connect.
      HostKeyPins.learner?.invoke(profile.id, presented, HostKeys.algorithm(key))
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
   changed?.let { throw it }
   throw e
  }
  return session
 }

 override suspend fun testConnection(profile: ServerProfile, password: String): Result<String> =
  exec(profile, password, "uname -srm").map { it.stdout.trim() }

 override suspend fun exec(profile: ServerProfile, password: String, command: String): Result<SshResult> =
  withContext(Dispatchers.IO) {
   runCatching {
    val session = openSession(profile, password)
    try {
     val channel = session.openChannel("exec") as ChannelExec
     channel.setCommand(command)
     val out = ByteArrayOutputStream(); val err = ByteArrayOutputStream()
     channel.outputStream = out; channel.setErrStream(err)
     channel.connect(15_000)
     val deadline = System.currentTimeMillis() + 30_000
     while (!channel.isClosed) {
      check(System.currentTimeMillis() < deadline) { "پاسخ سرور بیش از حد طول کشید" }
      Thread.sleep(50)
     }
     SshResult(channel.exitStatus, out.toString("UTF-8"), err.toString("UTF-8"))
    } finally { session.disconnect() }
   }
  }
}
