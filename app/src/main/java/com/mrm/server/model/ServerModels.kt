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
 val panelChecked: Boolean = false,
 val osName: String? = null,
 val kernel: String? = null,
 val uptimeSeconds: Long? = null,
 val cpuCores: Int? = null,
 val loadAverage: Double? = null,
 val ramUsedKb: Long? = null,
 val ramTotalKb: Long? = null,
 val diskUsedKb: Long? = null,
 val diskTotalKb: Long? = null,
 val lastCheckedLabel: String = "بررسی نشده"
) {
 /** Merge a fresh SSH snapshot; unknown fields never erase known ones. */
 fun withStats(stats: ServerStats, checkedLabel: String): ServerProfile = copy(
  status = ServerStatus.ONLINE,
  cpuPercent = stats.cpuPercent ?: cpuPercent,
  ramPercent = stats.ramPercent ?: ramPercent,
  diskPercent = stats.diskPercent ?: diskPercent,
  latencyMs = stats.latencyMs ?: latencyMs,
  panel = if (stats.panelChecked) stats.panel else panel,
  panelChecked = panelChecked || stats.panelChecked,
  osName = stats.osName ?: osName,
  kernel = stats.kernel ?: kernel,
  uptimeSeconds = stats.uptimeSeconds ?: uptimeSeconds,
  cpuCores = stats.cpuCores ?: cpuCores,
  loadAverage = stats.loadAverage ?: loadAverage,
  ramUsedKb = stats.ramUsedKb ?: ramUsedKb,
  ramTotalKb = stats.ramTotalKb ?: ramTotalKb,
  diskUsedKb = stats.diskUsedKb ?: diskUsedKb,
  diskTotalKb = stats.diskTotalKb ?: diskTotalKb,
  lastCheckedLabel = checkedLabel
 )

 val panelLabel: String
  get() = panel ?: if (panelChecked) "پنلی پیدا نشد" else "پنل بررسی نشده"
}

/**
 * The active server for tabs that need one (terminal/detail). A persisted
 * list must never look empty just because nothing was tapped yet: fall
 * back to the first saved server, and only return null when the list is
 * truly empty.
 */
fun List<ServerProfile>.resolveSelected(selectedId: String?): ServerProfile? =
 firstOrNull { it.id == selectedId } ?: firstOrNull()

object ServerValidation {
 // Keys are stable field ids the form maps to inline error messages.
 fun validateFields(
  name: String,
  host: String,
  portText: String,
  username: String,
  password: String,
  proxy: ProxyConfig,
  proxyPortText: String = proxy.port.toString()
 ): Map<String, String> {
  val errors = linkedMapOf<String, String>()
  if (name.isBlank()) errors["name"] = "نام سرور را وارد کن؛ مثلاً فرانکفورت"
  val cleanHost = host.trim()
  when {
   cleanHost.isBlank() -> errors["host"] = "نشانی IP یا دامنهٔ سرور را وارد کن"
   cleanHost.contains("://") || cleanHost.contains('/') ->
    errors["host"] = "فقط IP یا دامنه را بنویس؛ بدون http و بدون مسیر"
   // Strict charset: the host is interpolated into dashboard URLs and
   // server-side config, so shell/URL metacharacters never get in.
   !isValidHost(cleanHost) ->
    errors["host"] = "نشانی سرور فقط حرف انگلیسی، عدد، نقطه و خط تیره باشد؛ مثل server.example.com یا IP"
  }
  val port = portText.trim().toIntOrNull()
  if (port == null || port !in 1..65535) {
   errors["port"] = "پورت SSH باید عددی بین ${PersianFormat.isolate("۱")} تا ${PersianFormat.isolate("۶۵۵۳۵")} باشد؛ معمولاً ${PersianFormat.isolate("۲۲")}"
  }
  when {
   username.isBlank() -> errors["username"] = "نام کاربری SSH را وارد کن؛ معمولاً root"
   username.trim().any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' || it == '@') } ->
    errors["username"] = "نام کاربری فقط حرف انگلیسی، عدد، نقطه، خط تیره و زیرخط باشد"
  }
  if (password.isEmpty()) errors["password"] = "رمز عبور SSH را وارد کن"
  if (proxy.enabled) {
   val cleanProxyHost = proxy.host.trim()
   when {
    cleanProxyHost.isBlank() -> errors["proxyHost"] = "نشانی پروکسی را وارد کن"
    cleanProxyHost.contains("://") || cleanProxyHost.contains('/') ->
     errors["proxyHost"] = "فقط IP یا دامنهٔ پروکسی را بنویس؛ بدون http و بدون مسیر"
    !isValidHost(cleanProxyHost) ->
     errors["proxyHost"] = "نشانی پروکسی فقط حرف انگلیسی، عدد، نقطه و خط تیره باشد"
   }
   val proxyPort = proxyPortText.trim().toIntOrNull()
   if (proxyPort == null || proxyPort !in 1..65535) {
    errors["proxyPort"] = "پورت پروکسی باید عددی بین ${PersianFormat.isolate("۱")} تا ${PersianFormat.isolate("۶۵۵۳۵")} باشد"
   }
   if (proxy.username.isNotBlank() && proxy.password.isEmpty()) {
    errors["proxyPassword"] = "برای نام کاربری پروکسی، رمزش را هم وارد کن"
   }
  }
  return errors
 }

 fun validate(name: String, host: String, portText: String, username: String, proxy: ProxyConfig): List<String> =
  validateFields(name, host, portText, username, password = "x", proxy = proxy).values.toList()
}
