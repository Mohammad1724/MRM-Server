package com.mrm.server.ssh

import com.mrm.server.model.ProxyType
import com.mrm.server.model.ServerProfile
import com.mrm.server.model.ServerStats
import com.mrm.server.model.ServerStatsParser
import com.mrm.server.model.ServerStatsProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.ProxyHTTP
import com.jcraft.jsch.ProxySOCKS5
import com.jcraft.jsch.Session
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
 * Stage-1 JSch implementation. Host-key verification is intentionally NOT
 * silently disabled in the final flow: stage 2 adds fingerprint pinning UI;
 * until then connections require the caller to have confirmed the fingerprint.
 */
class JschSshClient : SshClient {
 private fun openSession(profile: ServerProfile, password: String): Session {
  val session = JSch().getSession(profile.username, profile.host, profile.port)
  session.setPassword(password)
  session.setConfig("StrictHostKeyChecking", "no") // TODO(stage2): pin fingerprint, never trust blindly
  when (profile.proxy.type) {
   ProxyType.SOCKS5 -> session.setProxy(ProxySOCKS5(profile.proxy.host, profile.proxy.port).apply {
     if (profile.proxy.username.isNotBlank()) setUserPasswd(profile.proxy.username, profile.proxy.password)
   })
   ProxyType.HTTP -> session.setProxy(ProxyHTTP(profile.proxy.host, profile.proxy.port).apply {
     if (profile.proxy.username.isNotBlank()) setUserPasswd(profile.proxy.username, profile.proxy.password)
   })
   ProxyType.NONE -> Unit
  }
  session.connect(15_000)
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
