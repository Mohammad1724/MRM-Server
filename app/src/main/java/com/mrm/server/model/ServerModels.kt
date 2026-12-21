package com.mrm.server.model

enum class ProxyType { NONE, SOCKS5, HTTP }
enum class ServerStatus { ONLINE, WARNING, OFFLINE, UNKNOWN }

data class ProxyConfig(
 val type: ProxyType = ProxyType.NONE,
 val host: String = "",
 val port: Int = 1080,
 val username: String = "",
 val password: String = ""
) {
 val enabled get() = type != ProxyType.NONE
}

data class ServerProfile(
 val id: String,
 val name: String,
 val host: String,
 val port: Int = 22,
 val username: String = "root",
 val proxy: ProxyConfig = ProxyConfig(),
 val status: ServerStatus = ServerStatus.UNKNOWN,
 val cpuPercent: Int? = null,
 val ramPercent: Int? = null,
 val diskPercent: Int? = null,
 val latencyMs: Int? = null,
 val panel: String? = null,
 val lastCheckedLabel: String = "بررسی نشده"
)

object ServerValidation {
 fun validate(name: String, host: String, portText: String, username: String, proxy: ProxyConfig): List<String> {
  val errors = mutableListOf<String>()
  if (name.isBlank()) errors += "نام سرور را وارد کن"
  if (host.isBlank() || host.any { it.isWhitespace() }) errors += "نشانی سرور درست نیست"
  val port = portText.toIntOrNull()
  if (port == null || port !in 1..65535) errors += "پورت باید بین ۱ تا ۶۵۵۳۵ باشد"
  if (username.isBlank()) errors += "نام کاربری را وارد کن"
  if (proxy.enabled) {
   if (proxy.host.isBlank()) errors += "نشانی پروکسی را وارد کن"
   if (proxy.port !in 1..65535) errors += "پورت پروکسی درست نیست"
  }
  return errors
 }
}
