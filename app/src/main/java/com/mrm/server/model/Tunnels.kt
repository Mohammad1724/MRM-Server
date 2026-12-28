package com.mrm.server.model

/**
 * Tunnels stage (2026-12-22). Three different categories live here and
 * the UI labels them honestly instead of calling everything a VPN:
 * reverse tunnels (public entry -> connector behind NAT), VPNs
 * (WireGuard family, tunnel IP + routing) and proxy cores (client
 * connects, traffic exits here or chains onward), plus overlays
 * (Tailscale/ZeroTier/Nebula) and Cloudflare Tunnel.
 *
 * Versions pinned from official releases checked 2026-12-22.
 * Backhaul (v0.7.2, 2025-09), Rathole (v0.5.0, 2023-10) and bore
 * (v0.6.0, 2025-06) are stale upstream; their descriptions say so.
 * TUIC has no official implementation; it runs through sing-box.
 * BackPack (AminMGMT, v2.1.0) and Kariz (Erfan-XRay, v2.9.1) added
 * 2026-12-22 at the user's ask; both young, actively released
 * Iran<->abroad reverse tunnels. Kariz is source-available, not
 * open source; its official installer also tunes sysctl (BBR).
 * Skipped deliberately: localtunnel (dormant), Pinggy (hosted,
 * temporary), SoftEther (split stable/developer, heavy), Pangolin
 * (whole platform, not a one-button tunnel), ocserv (distro packages
 * lag upstream badly).
 */
enum class TunnelCategory(val label: String) {
    REVERSE("تونل معکوس"),
    VPN("VPN"),
    PROXY("هستهٔ پروکسی"),
    OVERLAY("شبکهٔ پوششی")
}

data class TunnelInfo(
    val id: String,
    val name: String,
    val description: String,
    val category: TunnelCategory,
    val version: String,
    val defaultPort: Int,
    /** "tcp", "udp" or "both" for the main listen port. */
    val portProtocol: String
)

object TunnelCatalog {
    val all: List<TunnelInfo> = listOf(
        TunnelInfo(
            "frp", "FRP",
            "تونل معکوس بالغ و فعال؛ سرور روی ورودی عمومی، کلاینت روی سرور مقصد. توکن و TLS داخلی دارد.",
            TunnelCategory.REVERSE, "v0.72.1", 7000, "tcp"
        ),
        TunnelInfo(
            "backpack", "BackPack",
            "تونل معکوس ایران و خارج با ترنسپورت‌های زیاد؛ اینجا TCP با احراز سخت‌گیرانه نصب می‌شود؛ ترنسپورت TCP رمزنگاری ندارد و ترافیک داخلی باید خودش رمزنگاری‌شده باشد.",
            TunnelCategory.REVERSE, "v2.1.0", 8443, "tcp"
        ),
        TunnelInfo(
            "kariz", "Kariz",
            "تونل معکوس رمزنگاری‌شدهٔ ایران و خارج با tcpmux و پروفایل متعادل؛ نصب‌کنندهٔ رسمی‌اش تنظیمات شبکهٔ سیستم (BBR) را هم بهینه می‌کند. سورسش در دسترس است ولی متن‌باز نیست (v2.9.1).",
            TunnelCategory.REVERSE, "v2.9.1", 3080, "tcp"
        ),
        TunnelInfo(
            "backhaul", "Backhaul",
            "تونل معکوس محبوب در ایران با tcpmux؛ آخرین نسخه‌اش v0.7.2 در سپتامبر ۲۰۲۵ است و مدتی است آپدیت نشده. ترنسپورت پیش‌فرض رمزنگاری ندارد و فقط توکن دارد.",
            TunnelCategory.REVERSE, "v0.7.2", 3080, "tcp"
        ),
        TunnelInfo(
            "rathole", "Rathole",
            "تونل معکوس سبک با رمزنگاری Noise و توکن اجباری؛ نسخهٔ پایدارش v0.5.0 از اکتبر ۲۰۲۳ است و انتشار تازه‌ای ندارد.",
            TunnelCategory.REVERSE, "v0.5.0", 2333, "tcp"
        ),
        TunnelInfo(
            "gost", "GOST",
            "رلهٔ فوروارد و پروکسی؛ تونل معکوس نیست. فوروارد خامش احراز هویت و رمزنگاری ندارد؛ حالت زنجیره‌ای با GOST سمت مقابل کار می‌کند.",
            TunnelCategory.PROXY, "v3.3.3", 443, "both"
        ),
        TunnelInfo(
            "chisel", "Chisel",
            "تونل روی HTTP و WebSocket با رمزنگاری SSH داخلی و پین‌کردن اثر انگشت سرور؛ برای عبور از فایروال‌های سخت.",
            TunnelCategory.REVERSE, "v1.13.1", 8443, "tcp"
        ),
        TunnelInfo(
            "wstunnel", "wstunnel",
            "تونل TCP و UDP داخل WebSocket؛ احراز هویتش مسیر مخفی است و بدون محدودیت مقصد، پروکسی باز می‌شود؛ اینجا همیشه محدود و با مسیر مخفی نصب می‌شود.",
            TunnelCategory.REVERSE, "v11.1.0", 443, "tcp"
        ),
        TunnelInfo(
            "bore", "bore",
            "تونل معکوس TCP خیلی ساده و موقت؛ TLS ندارد و آخرین نسخه‌اش v0.6.0 در ژوئن ۲۰۲۵ است. فقط برای سرویس‌های رمزنگاری‌شده مثل SSH.",
            TunnelCategory.REVERSE, "v0.6.0", 7835, "tcp"
        ),
        TunnelInfo(
            "wireguard", "WireGuard",
            "VPN واقعی و سریع با کلید عمومی؛ فقط UDP است و روی بعضی شبکه‌های موبایل ایران مسدود یا کند می‌شود. یک کلاینت آماده تحویل داده می‌شود.",
            TunnelCategory.VPN, "tools 1.0.20260223", 51820, "udp"
        ),
        TunnelInfo(
            "amneziawg", "AmneziaWG",
            "WireGuard با مبهم‌سازی ضد DPI، پروفایل سازگار ۲٫۰؛ ماژول کرنل DKMS از PPA رسمی روی اوبونتو و دبیان نصب می‌شود و کلاینتش باید AmneziaWG باشد.",
            TunnelCategory.VPN, "protocol 2.0 profile", 39814, "udp"
        ),
        TunnelInfo(
            "hysteria2", "Hysteria2",
            "پروکسی QUIC روی UDP با ماسک HTTP/3؛ با دامنه گواهی واقعی می‌گیرد، بدون دامنه گواهی خودامضا و پین تحویل داده می‌شود.",
            TunnelCategory.PROXY, "v2.14.1", 443, "udp"
        ),
        TunnelInfo(
            "tuic", "TUIC",
            "پروکسی QUIC نسخهٔ ۵ از راه sing-box، چون پیاده‌سازی رسمی ندارد؛ گواهی خودامضاست و کلاینت باید insecure را بپذیرد.",
            TunnelCategory.PROXY, "v5 via sing-box 1.14.10", 443, "udp"
        ),
        TunnelInfo(
            "xray", "Xray",
            "هستهٔ Xray با VLESS و Reality؛ یا خروجی مستقیم، یا ورودی زنجیره‌ای که ترافیک را به خروجی Xray دیگری می‌فرستد. جدا از هستهٔ پنل‌ها نصب می‌شود.",
            TunnelCategory.PROXY, "v26.11.9", 443, "tcp"
        ),
        TunnelInfo(
            "sing-box", "sing-box",
            "هستهٔ sing-box با VLESS و Reality؛ خروجی مستقیم یا ورودی زنجیره‌ای به خروجی دیگر. جدا از هستهٔ پنل‌ها نصب می‌شود.",
            TunnelCategory.PROXY, "1.14.10", 443, "tcp"
        ),
        TunnelInfo(
            "shadowsocks", "Shadowsocks",
            "سرور Shadowsocks با رمزنگاری AEAD-2022 روی TCP و UDP؛ بدون پلاگین روی بعضی شبکه‌ها راحت شناسایی می‌شود.",
            TunnelCategory.PROXY, "1.25.0", 8388, "both"
        ),
        TunnelInfo(
            "cloudflare", "Cloudflare Tunnel",
            "تونل معکوس به لبهٔ Cloudflare بدون پورت ورودی؛ حساب و دامنهٔ Cloudflare و توکن تونل لازم دارد و مسیرها در داشبورد Cloudflare تنظیم می‌شوند.",
            TunnelCategory.REVERSE, "2026.12.2", 0, "tcp"
        ),
        TunnelInfo(
            "tailscale", "Tailscale",
            "VPN مش WireGuard با هماهنگی Tailscale؛ کلید احراز لازم دارد و خروجی‌کردن سرور به تأیید در کنسول Tailscale هم نیاز دارد.",
            TunnelCategory.OVERLAY, InstallerSources.TAILSCALE_VERSION, 0, "udp"
        ),
        TunnelInfo(
            "zerotier", "ZeroTier",
            "شبکهٔ پوششی لایهٔ ۲؛ شناسهٔ شبکه لازم دارد و عضو تازه باید در Central تأیید شود. خروجی‌کردن به مسیر پیش‌فرض در Central هم نیاز دارد.",
            TunnelCategory.OVERLAY, "1.16.2", 9993, "udp"
        ),
        TunnelInfo(
            "nebula", "Nebula",
            "شبکهٔ مش خودمیزبان با PKI خودش؛ اینجا فانوس دریایی و یک میزبان آماده ساخته می‌شود. کلید CA روی همین سرور می‌ماند و باید از آن بکاپ بگیری.",
            TunnelCategory.OVERLAY, "v1.12.0", 4242, "udp"
        )
    )

    fun byId(id: String): TunnelInfo? = all.firstOrNull { it.id == id }
}

enum class TunnelRole { SERVER, CLIENT, FORWARD, SOCKS, RELAY_SERVER, RELAY, EXIT, LIGHTHOUSE, JOIN }

data class TunnelOptions(
    val role: TunnelRole = TunnelRole.SERVER,
    val port: Int = 0,
    val secondaryPort: Int = 443,
    val remoteHost: String = "",
    val remotePort: Int = 0,
    val localPort: Int = 443,
    val domain: String = "",
    val email: String = "",
    val username: String = "",
    val secret: String = "",
    val extra: String = "",
    val path: String = "",
    val exitNode: Boolean = false
)

object TunnelSetup {
    fun roles(tunnel: TunnelInfo): List<Pair<TunnelRole, String>> = when (tunnel.id) {
        "frp", "backpack", "kariz", "backhaul", "rathole", "chisel", "wstunnel", "bore" -> listOf(
            TunnelRole.SERVER to "سرور ورودی عمومی",
            TunnelRole.CLIENT to "کلاینت روی سرور مقصد"
        )
        "gost" -> listOf(
            TunnelRole.FORWARD to "فوروارد مستقیم",
            TunnelRole.SOCKS to "پروکسی SOCKS5",
            TunnelRole.RELAY_SERVER to "سرور رلهٔ زنجیره",
            TunnelRole.RELAY to "ورودی زنجیره‌ای"
        )
        "xray", "sing-box" -> listOf(
            TunnelRole.EXIT to "خروجی مستقیم",
            TunnelRole.RELAY to "ورودی زنجیره‌ای"
        )
        "nebula" -> listOf(TunnelRole.LIGHTHOUSE to "فانوس دریایی")
        "tailscale", "zerotier" -> listOf(TunnelRole.JOIN to "عضویت در شبکه")
        "cloudflare" -> listOf(TunnelRole.CLIENT to "اتصال با توکن")
        else -> listOf(TunnelRole.EXIT to "سرور خروجی")
    }

    fun defaultRole(tunnel: TunnelInfo): TunnelRole = roles(tunnel).first().first

    /**
     * Public service port offered by default. It must never equal the
     * control port: wstunnel listens on 443 itself, so its public port
     * defaults to 8443 instead of colliding with the usual 443.
     */
    fun defaultSecondaryPort(tunnel: TunnelInfo): Int =
        if (tunnel.defaultPort == 443) 8443 else 443

    fun needsPort(tunnel: TunnelInfo, role: TunnelRole): Boolean = when (tunnel.id) {
        "cloudflare", "tailscale" -> false
        "zerotier" -> false
        else -> role != TunnelRole.CLIENT || tunnel.id == "bore"
    }

    fun needsSecondaryPort(tunnel: TunnelInfo, role: TunnelRole): Boolean =
        tunnel.id in setOf("frp", "backpack", "kariz", "backhaul", "rathole", "chisel", "wstunnel", "bore") &&
            role in setOf(TunnelRole.SERVER, TunnelRole.CLIENT)

    fun needsLocalPort(tunnel: TunnelInfo, role: TunnelRole): Boolean = when {
        // Both sides of a reverse tunnel need the service port: the
        // server handover embeds it as the client's localPort.
        tunnel.id in setOf("frp", "backpack", "kariz", "backhaul", "rathole", "chisel", "wstunnel", "bore") &&
            role in setOf(TunnelRole.SERVER, TunnelRole.CLIENT) -> true
        tunnel.id == "gost" && role == TunnelRole.RELAY -> true
        else -> false
    }

    /** Remote host field. bore's client also needs the host, but its
     *  control port is fixed, so [needsRemotePort] is false for it. */
    fun needsRemote(tunnel: TunnelInfo, role: TunnelRole): Boolean = when {
        tunnel.id in setOf("frp", "backpack", "kariz", "backhaul", "rathole", "chisel", "wstunnel", "bore") &&
            role == TunnelRole.CLIENT -> true
        tunnel.id == "gost" && role in setOf(TunnelRole.FORWARD, TunnelRole.RELAY) -> true
        tunnel.id in setOf("xray", "sing-box") && role == TunnelRole.RELAY -> true
        else -> false
    }

    fun needsRemotePort(tunnel: TunnelInfo, role: TunnelRole): Boolean =
        needsRemote(tunnel, role) && tunnel.id != "bore"

    fun needsSecret(tunnel: TunnelInfo, role: TunnelRole): Boolean = when (tunnel.id) {
        "wireguard", "amneziawg", "shadowsocks", "nebula", "zerotier" -> false
        "xray", "sing-box" -> role == TunnelRole.RELAY
        // GOST raw forward has no auth at all; asking for a secret
        // there was a dead field that implied protection.
        "gost" -> role != TunnelRole.FORWARD
        else -> true
    }

    fun secretLabel(tunnel: TunnelInfo, role: TunnelRole): String = when (tunnel.id) {
        "cloudflare" -> "توکن تونل Cloudflare"
        "tailscale" -> "کلید احراز Tailscale"
        "xray", "sing-box" -> "کلید عمومی Reality خروجی"
        "wstunnel" -> "مسیر مخفی"
        "hysteria2", "tuic", "gost", "chisel" -> "رمز"
        else -> "توکن مشترک"
    }

    fun needsUsername(tunnel: TunnelInfo, role: TunnelRole): Boolean =
        (tunnel.id == "gost" && role != TunnelRole.FORWARD) ||
            tunnel.id == "chisel" ||
            (tunnel.id in setOf("xray", "sing-box") && role == TunnelRole.RELAY)

    fun usernameLabel(tunnel: TunnelInfo): String =
        if (tunnel.id in setOf("xray", "sing-box")) "UUID ورودی تازه" else "نام کاربری"

    fun needsExtra(tunnel: TunnelInfo, role: TunnelRole): Boolean = when (tunnel.id) {
        "rathole" -> role == TunnelRole.CLIENT
        "chisel" -> role == TunnelRole.CLIENT
        "tuic" -> true
        "xray", "sing-box" -> true
        "zerotier" -> true
        else -> false
    }

    fun extraLabel(tunnel: TunnelInfo, role: TunnelRole): String = when (tunnel.id) {
        "rathole" -> "کلید عمومی Noise سرور"
        "chisel" -> "اثر انگشت سرور"
        "zerotier" -> "شناسهٔ شبکهٔ ZeroTier"
        "xray", "sing-box" ->
            if (role == TunnelRole.RELAY) "UUID خروجی" else "UUID کاربر"
        else -> "UUID کاربر"
    }

    fun needsDomain(tunnel: TunnelInfo, role: TunnelRole): Boolean =
        tunnel.id in setOf("hysteria2", "tuic", "xray", "sing-box", "tailscale")

    fun domainLabel(tunnel: TunnelInfo): String = when (tunnel.id) {
        "tailscale" -> "نام این سرور در Tailscale"
        "xray", "sing-box" -> "دامنهٔ SNI برای Reality"
        "tuic" -> "دامنهٔ SNI (اختیاری)"
        else -> "دامنه (اختیاری، برای گواهی واقعی)"
    }

    fun needsEmail(tunnel: TunnelInfo): Boolean = tunnel.id == "hysteria2"

    fun needsPath(tunnel: TunnelInfo, role: TunnelRole): Boolean =
        tunnel.id in setOf("xray", "sing-box")

    fun portLabel(tunnel: TunnelInfo, role: TunnelRole): String = when {
        tunnel.id == "bore" -> "پورت کنترل"
        tunnel.id in setOf("frp", "backpack", "kariz", "backhaul", "rathole") -> "پورت کنترل تونل"
        tunnel.id == "gost" -> "پورت شنود"
        tunnel.id in setOf("wireguard", "amneziawg") -> "پورت UDP"
        tunnel.id in setOf("hysteria2", "tuic") -> "پورت UDP"
        else -> "پورت شنود"
    }

    fun secondaryLabel(tunnel: TunnelInfo): String = "پورت عمومی سرویس"

    fun localLabel(tunnel: TunnelInfo, role: TunnelRole): String = when {
        role == TunnelRole.SERVER -> "پورت سرویس روی سرور مقصد"
        tunnel.id == "gost" -> "پورت سرویس روی خروجی"
        else -> "پورت سرویس محلی"
    }

    fun resultNote(tunnel: TunnelInfo, role: TunnelRole): String = when (tunnel.id) {
        "frp", "backpack", "kariz", "backhaul", "rathole", "chisel", "wstunnel", "bore" ->
            if (role == TunnelRole.SERVER) {
                "حالا همین اپ را روی سرور مقصد باز کن و نقش کلاینت را با اطلاعات تحویل پایین نصب کن؛ تا کلاینت وصل نشود پورت عمومی جواب نمی‌دهد."
            } else {
                "کلاینت به سرور ورودی وصل می‌شود؛ اگر وصل نشد، لاگ سرویس و باز بودن پورت کنترل در فایروال ارائه‌دهنده را بررسی کن."
            }
        "gost" -> when (role) {
            TunnelRole.FORWARD -> "فوروارد خام احراز هویت ندارد؛ هر کسی به این پورت برسد به مقصد می‌رسد. فقط برای سرویس رمزنگاری‌شده استفاده کن."
            TunnelRole.SOCKS -> "پروکسی SOCKS5 با نام کاربری و رمز محافظت می‌شود، ولی ترنسپورتش رمزنگاری ندارد."
            TunnelRole.RELAY_SERVER -> "حالا روی سرور ورودی، GOST را با نقش ورودی زنجیره‌ای و همین نام کاربری و رمز نصب کن."
            else -> "ترافیک از راه رلهٔ GOST خروجی می‌رود؛ اگر خروجی قطع شود این ورودی هم قطع است و مسیر مستقیم جایگزین ندارد."
        }
        "wireguard" -> "کانفیگ کلاینت پایین را در اپ WireGuard وارد کن. این کانفیگ IPv4 است؛ اگر شبکه‌ات IPv6 دارد ممکن است بیرون تونل نشت کند."
        "amneziawg" -> "کانفیگ کلاینت پایین را در اپ AmneziaWG وارد کن؛ اپ WireGuard معمولی وصل نمی‌شود. بعد از آپدیت کرنل، ماژول DKMS باید دوباره ساخته شود."
        "hysteria2" -> "لینک پایین را در کلاینت Hysteria2 یا sing-box وارد کن. پورت UDP باید در فایروال ارائه‌دهنده هم باز باشد."
        "tuic" -> "کانفیگ پایین برای sing-box است و گواهی خودامضا دارد؛ برای تولید، گواهی واقعی دامنه را جایگزین کن."
        "xray", "sing-box" ->
            if (role == TunnelRole.RELAY) {
                "لینک ورودی پایین را به کاربر بده؛ ترافیکش از خروجی زنجیره می‌رود و اگر خروجی قطع شود، مستقیم نمی‌رود."
            } else {
                "لینک پایین را در کلاینت وارد کن؛ Reality به دامنه و گواهی نیاز ندارد ولی SNI باید همان بماند."
            }
        "shadowsocks" -> "لینک و کانفیگ پایین را در کلاینت Shadowsocks وارد کن؛ پورت باید TCP و UDP در فایروال ارائه‌دهنده باز باشد."
        "cloudflare" -> "مسیرهای عمومی را در داشبورد Cloudflare برای همین تونل تنظیم کن؛ بدون مسیر، تونل وصل است ولی سایتی باز نمی‌شود."
        "tailscale" -> "اگر خروجی را روشن کرده‌ای، در کنسول Tailscale هم باید Exit Node این سرور را تأیید کنی."
        "zerotier" -> "عضو تازه را در ZeroTier Central تأیید کن؛ برای خروجی، مسیر پیش‌فرض را هم همان‌جا تنظیم کن."
        "nebula" -> "بستهٔ میزبان پایین را روی دستگاه دوم بگذار. از کلید CA روی سرور بکاپ بگیر؛ گم شود همهٔ گواهی‌ها باید دوباره صادر شوند."
        else -> "اطلاعات تحویل رمزگذاری‌شده روی گوشی ذخیره شد."
    }

    private fun hostOk(host: String): Boolean = isValidHost(host)

    private fun domainOk(domain: String): Boolean = isValidDomain(domain)

    private fun uuidOk(value: String): Boolean =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            .matches(value.trim())

    fun validate(tunnel: TunnelInfo, options: TunnelOptions): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val role = options.role
        if (roles(tunnel).none { it.first == role }) {
            errors["role"] = "نقش انتخاب‌شده برای این تانل نیست."
        }
        if (needsPort(tunnel, role) && options.port !in 1..65535) {
            errors["port"] = "پورت عددی بین ۱ تا ۶۵۵۳۵ باشد."
        }
        if (tunnel.id == "bore" && options.port != 7835) {
            errors["port"] = "پورت کنترل bore ثابت و ۷۸۳۵ است."
        }
        if (needsSecondaryPort(tunnel, role) && options.secondaryPort !in 1..65535) {
            errors["secondaryPort"] = "پورت عمومی عددی بین ۱ تا ۶۵۵۳۵ باشد."
        }
        if (needsSecondaryPort(tunnel, role) && role == TunnelRole.SERVER &&
            options.secondaryPort == options.port
        ) {
            errors["secondaryPort"] = "پورت عمومی نباید با پورت کنترل یکی باشد."
        }
        if (needsLocalPort(tunnel, role) && options.localPort !in 1..65535) {
            errors["localPort"] = "پورت سرویس عددی بین ۱ تا ۶۵۵۳۵ باشد."
        }
        if (needsRemote(tunnel, role)) {
            if (!hostOk(options.remoteHost.trim())) {
                errors["remoteHost"] = "نشانی سرور مقابل را مثل server.example.com یا IP بنویس؛ بدون https و مسیر."
            }
            if (needsRemotePort(tunnel, role) && options.remotePort !in 1..65535) {
                errors["remotePort"] = "پورت سرور مقابل عددی بین ۱ تا ۶۵۵۳۵ باشد."
            }
        }
        if (needsSecret(tunnel, role)) {
            val secret = options.secret.trim()
            when (tunnel.id) {
                "cloudflare" ->
                    if (secret.length < 20 ||
                        secret.any { !(it.isLetterOrDigit() || it in "._~+/=-") }
                    ) {
                        errors["secret"] = "توکن تونل Cloudflare را کامل و بدون فاصله وارد کن."
                    }
                "tailscale" ->
                    if (!secret.startsWith("tskey-") ||
                        secret.any { !(it.isLetterOrDigit() || it == '-') }
                    ) {
                        errors["secret"] = "کلید احراز Tailscale با tskey- شروع می‌شود و فقط حرف، عدد و خط تیره دارد."
                    }
                "xray", "sing-box" ->
                    if (secret.length < 32 ||
                        secret.any { !(it.isLetterOrDigit() || it in "-_+/=") }
                    ) {
                        errors["secret"] = "کلید عمومی Reality خروجی را کامل و بدون فاصله وارد کن."
                    }
                "wstunnel" -> {
                    if (secret.length < 16) {
                        errors["secret"] = "مسیر مخفی حداقل ۱۶ حرف باشد؛ تصادفی آماده گذاشته‌ایم."
                    }
                    if (secret.any { !(it.isLetterOrDigit() || it in "._~-") }) {
                        errors["secret"] = "مسیر مخفی فقط حرف انگلیسی، عدد و . _ ~ - باشد."
                    }
                }
                else -> {
                    if (secret.length < 16) {
                        errors["secret"] = "${secretLabel(tunnel, role)} حداقل ۱۶ حرف باشد؛ تصادفی آماده گذاشته‌ایم."
                    }
                    if (secret.any {
                            it == '\'' || it == '"' || it == '\\' || it == '$' ||
                                it == '`' || it.isWhitespace()
                        }
                    ) {
                        errors["secret"] = "رمز نباید فاصله یا نویسه‌های ' \" \\ $ ` داشته باشد."
                    }
                }
            }
        }
        if (needsUsername(tunnel, role)) {
            val user = options.username.trim()
            if (tunnel.id in setOf("xray", "sing-box")) {
                if (!uuidOk(user)) errors["username"] = "UUID ورودی معتبر وارد کن."
            } else if (user.isBlank() ||
                user.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') }
            ) {
                errors["username"] = "نام کاربری فقط حرف انگلیسی، عدد، نقطه، خط تیره و زیرخط باشد."
            }
        }
        if (needsExtra(tunnel, role)) {
            val extra = options.extra.trim()
            when (tunnel.id) {
                "zerotier" ->
                    if (!Regex("^[0-9a-fA-F]{16}$").matches(extra)) {
                        errors["extra"] = "شناسهٔ شبکهٔ ZeroTier شانزده نویسهٔ هگز است."
                    }
                "rathole", "chisel" ->
                    if (extra.length < 20 ||
                        extra.any { !(it.isLetterOrDigit() || it in "+/=_-") }
                    ) {
                        errors["extra"] = "${extraLabel(tunnel, role)} را کامل و بدون فاصله وارد کن."
                    }
                else ->
                    if (!uuidOk(extra)) errors["extra"] = "UUID معتبر وارد کن."
            }
        }
        if (needsDomain(tunnel, role)) {
            val domain = options.domain.trim()
            when (tunnel.id) {
                "tailscale" ->
                    if (domain.isBlank() ||
                        domain.any { !(it.isLetterOrDigit() || it == '-') }
                    ) {
                        errors["domain"] = "نام سرور در Tailscale فقط حرف انگلیسی، عدد و خط تیره باشد."
                    }
                "xray", "sing-box" ->
                    if (!domainOk(domain)) {
                        errors["domain"] = "دامنهٔ SNI را مثل www.cloudflare.com بنویس."
                    }
                else ->
                    if (domain.isNotEmpty() && !domainOk(domain)) {
                        errors["domain"] = "دامنه را مثل vpn.example.com بنویس؛ بدون https و مسیر."
                    }
            }
        }
        if (needsEmail(tunnel) && options.domain.isNotBlank()) {
            if (!isValidEmail(options.email.trim())) {
                errors["email"] = "برای گواهی واقعی Hysteria2 ایمیل معتبر لازم است."
            }
        }
        if (needsPath(tunnel, role)) {
            val path = options.path.trim()
            if (path.length !in 2..16 ||
                path.any { !(it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F') } ||
                path.length % 2 != 0
            ) {
                errors["path"] = "شناسهٔ کوتاه Reality هگز زوج و حداکثر ۱۶ نویسه باشد."
            }
        }
        return errors
    }

    /** Ports this setup will listen on, for the precheck collision test. */
    fun listenPorts(
        tunnel: TunnelInfo,
        options: TunnelOptions
    ): List<Pair<Int, String>> {
        val out = mutableListOf<Pair<Int, String>>()
        if (needsPort(tunnel, options.role) &&
            !(tunnel.id == "bore" && options.role == TunnelRole.CLIENT)
        ) {
            // GOST listens TCP+UDP only in raw-forward mode; its other
            // roles are TCP-only despite the catalog "both".
            val proto = if (tunnel.id == "gost" && options.role != TunnelRole.FORWARD) {
                "tcp"
            } else {
                tunnel.portProtocol
            }
            out += options.port to proto
        }
        if (needsSecondaryPort(tunnel, options.role) &&
            options.role == TunnelRole.SERVER
        ) {
            out += options.secondaryPort to "tcp"
        }
        return out.distinct()
    }
}

/** Read-only tunnel precheck snapshot; null = the server did not report it. */
data class TunnelPrecheck(
    val osName: String? = null,
    val arch: String? = null,
    val isRoot: Boolean? = null,
    val passwordlessSudo: Boolean? = null,
    val curlAvailable: Boolean? = null,
    val systemdAvailable: Boolean? = null,
    val aptAvailable: Boolean? = null,
    val tunAvailable: Boolean? = null,
    val tcpPorts: Set<Int> = emptySet(),
    val udpPorts: Set<Int> = emptySet(),
    val installedUnits: Set<String> = emptySet()
) {
    val canElevate: Boolean get() = isRoot == true || passwordlessSudo == true

    fun blockers(tunnel: TunnelInfo, options: TunnelOptions): List<String> {
        val out = mutableListOf<String>()
        if (!canElevate) {
            out += "کاربر SSH نه root است و نه sudo بدون رمز دارد؛ نصب ممکن نیست."
        }
        if (curlAvailable == false) out += "curl روی سرور نیست و دانلود رسمی به آن نیاز دارد."
        if (systemdAvailable == false) {
            out += "systemd روی سرور پیدا نشد؛ سرویس تانل بدون آن ماندگار نمی‌شود."
        }
        val supportedArch = setOf("x86_64", "amd64", "aarch64", "arm64")
        val archExempt = tunnel.id in setOf("wireguard", "amneziawg", "tailscale", "zerotier")
        if (!archExempt && arch == null) {
            out += "معماری سرور خوانده نشد؛ دانلود باینری رسمی این تانل به معماری شناخته‌شده نیاز دارد."
        } else if (!archExempt && arch != null && arch.lowercase() !in supportedArch) {
            out += "معماری سرور (${PersianFormat.isolate(arch)}) برای این تانل پشتیبانی نمی‌شود."
        }
        if (tunnel.id == "amneziawg") {
            val os = osName.orEmpty()
            if (aptAvailable != true ||
                !(os.contains("Ubuntu") || os.contains("Debian"))
            ) {
                out += "AmneziaWG اینجا فقط روی اوبونتو و دبیان با PPA رسمی نصب می‌شود؛ سیستم این سرور ${PersianFormat.isolate(os.ifBlank { "نامعلوم" })} است."
            }
        }
        if (tunnel.id in setOf("wireguard", "amneziawg") && tunAvailable == false) {
            out += "دستگاه TUN روی سرور نیست؛ VPN روی این سرور بالا نمی‌آید."
        }
        TunnelSetup.listenPorts(tunnel, options).forEach { (port, proto) ->
            val occupied = when (proto) {
                "udp" -> port in udpPorts
                "both" -> port in tcpPorts || port in udpPorts
                else -> port in tcpPorts
            }
            val ownUnit = TunnelInstall.unitName(tunnel) in installedUnits
            if (occupied && !ownUnit) {
                out += "پورت ${PersianFormat.isolate(port.toString())} همین حالا اشغال است؛ پورت دیگری انتخاب کن."
            }
        }
        return out
    }

    fun warnings(tunnel: TunnelInfo, options: TunnelOptions): List<String> {
        val out = mutableListOf<String>()
        if (TunnelInstall.isInstalled(tunnel, installedUnits)) {
            out += if (TunnelInstall.unitName(tunnel) in installedUnits) {
                "${tunnel.name} همین حالا با MRM روی این سرور هست؛ ادامه یعنی پیکربندی دوباره و ری‌استارت سرویس. از کانفیگ قبلی روی سرور بکاپ گرفته می‌شود."
            } else {
                "${tunnel.name} همین حالا روی این سرور هست (بیرون از MRM نصب شده)؛ ادامه یعنی نصب دوباره کنار آن و ممکن است تانل در حال کار قطع شود."
            }
        }
        when (tunnel.id) {
            "backpack" -> out += "ترنسپورت TCP در BackPack رمزنگاری ندارد؛ احراز سخت‌گیرانه توکن را روی سیم نمی‌فرستد ولی ترافیک داخلی باید خودش رمزنگاری‌شده باشد. برای ترنسپورت‌های دیگر از منوی خود BackPack روی سرور استفاده کن."
            "kariz" -> out += "نصب‌کنندهٔ رسمی Kariz تنظیمات شبکهٔ سیستم (BBR و بافرها) را هم تغییر می‌دهد؛ برگرداندنش با kariz-manager tune off است."
            "backhaul" -> out += "Backhaul از سپتامبر ۲۰۲۵ آپدیت نشده و ترنسپورت tcpmux رمزنگاری ندارد؛ فقط وقتی امن است که ترافیک داخلی خودش رمزنگاری‌شده باشد."
            "rathole" -> out += "نسخهٔ پایدار Rathole از اکتبر ۲۰۲۳ است؛ رمزنگاری Noise دارد ولی اصلاحات تازه‌اش منتشر نشده‌اند."
            "bore" -> out += "bore رمزنگاری ندارد؛ فقط سرویس رمزنگاری‌شده مثل SSH را از آن رد کن."
            "gost" -> if (options.role == TunnelRole.FORWARD) {
                out += "فوروارد خام GOST احراز هویت ندارد و هر کسی به پورت برسد به مقصد می‌رسد."
            }
            "wstunnel" -> out += "گواهی داخلی wstunnel خودامضاست؛ امنیت واقعی از مسیر مخفی، محدودیت مقصد و رمزنگاری ترافیک داخلی می‌آید."
            "tuic" -> out += "گواهی TUIC خودامضاست و کلاینت باید insecure را بپذیرد."
            "cloudflare" -> out += "توکن تونل مثل رمز کامل است؛ رمزگذاری‌شده روی گوشی ذخیره می‌شود و در لاگ نمی‌آید."
            "tailscale", "zerotier" -> out += "تأیید نهایی در کنسول سرویس با خودت است؛ اپ نمی‌تواند آن مرحله را انجام دهد."
        }
        if (TunnelSetup.listenPorts(tunnel, options).isNotEmpty()) {
            out += "پورت‌ها باید در فایروال ارائه‌دهندهٔ سرور هم باز باشند؛ از SSH نمی‌شود آن را تغییر داد."
        }
        return out
    }
}

object TunnelPrecheckProbe {
    // Read-only: os/arch, elevation, tools, listening sockets and the
    // All real systemd service units present, so tunnels installed
    // outside MRM (BackPack's own units) are detected too. Writes nothing.
    val command: String = """
        LC_ALL=C; export LC_ALL
        os_name=""
        if [ -r /etc/os-release ]; then
          os_name=${'$'}(sed -n 's/^PRETTY_NAME=//p' /etc/os-release | head -n 1 | tr -d '"')
        fi
        printf 'os=%s\n' "${'$'}os_name"
        printf 'arch=%s\n' "${'$'}(uname -m 2>/dev/null)"
        printf 'uid=%s\n' "${'$'}(id -u 2>/dev/null)"
        if sudo -n true 2>/dev/null; then echo 'sudo=1'; else echo 'sudo=0'; fi
        if command -v curl >/dev/null 2>&1; then echo 'curl=1'; else echo 'curl=0'; fi
        if command -v systemctl >/dev/null 2>&1; then echo 'systemd=1'; else echo 'systemd=0'; fi
        if command -v apt-get >/dev/null 2>&1; then echo 'apt=1'; else echo 'apt=0'; fi
        if [ -e /dev/net/tun ]; then echo 'tun=1'; else echo 'tun=0'; fi
        printf 'tcp_ports=%s\n' "${'$'}(ss -tlnH 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | sort -un | tr '\n' ',')"
        printf 'udp_ports=%s\n' "${'$'}(ss -ulnH 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | sort -un | tr '\n' ',')"
        units=${'$'}({ systemctl list-unit-files --type=service --no-legend --no-pager 2>/dev/null | awk '{print ${'$'}1}'; systemctl list-units --all --type=service --no-legend --no-pager 2>/dev/null | awk '{print ${'$'}1}'; } | grep '\.service${'$'}' | sort -u | tr '\n' ' ')
        printf 'units=%s\n' "${'$'}units"
    """.trimIndent()

    fun parse(output: String): TunnelPrecheck {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] =
                line.substring(sep + 1).trim()
        }
        fun bool(key: String) = when (values[key]) {
            "1" -> true; "0" -> false; else -> null
        }
        fun ports(key: String) = values[key].orEmpty().split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..65535 }.toSet()
        return TunnelPrecheck(
            osName = values["os"]?.takeIf { it.isNotBlank() },
            arch = values["arch"]?.takeIf { it.isNotBlank() },
            isRoot = values["uid"]?.toIntOrNull()?.let { it == 0 },
            passwordlessSudo = bool("sudo"),
            curlAvailable = bool("curl"),
            systemdAvailable = bool("systemd"),
            aptAvailable = bool("apt"),
            tunAvailable = bool("tun"),
            tcpPorts = ports("tcp_ports"),
            udpPorts = ports("udp_ports"),
            installedUnits = values["units"].orEmpty().split(' ')
                .map { it.trim() }.filter { it.isNotBlank() }.toSet()
        )
    }
}
