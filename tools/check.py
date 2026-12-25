#!/usr/bin/env python3
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parent.parent
errors = []
main = (root/"app/src/main/java/com/mrm/server/MainActivity.kt").read_text()
if "VerticalDock" in main:
    errors.append("vertical dock found; user direction is horizontal bottom dock only")
if "HorizontalDock" not in main:
    errors.append("horizontal bottom dock missing")
# Removed by user direction 2026-12-21: greeting + fleet health are useless.
for banned in ("صبح بخیر", "سلامت ناوگان", "HealthRing", "FleetSummary"):
    if banned in main:
        errors.append(f"removed UI reintroduced: {banned}")
# Honest data: no sample servers / invented metrics in the UI layer.
for banned in ("203.0.113", "198.51.100", "192.0.2", "HealthRing(92", "up 456 days"):
    if banned in main:
        errors.append(f"fake sample data in UI: {banned}")
if "ServerProfileCodec.decode(vault.get(PROFILE_STORE_ID))" not in main:
    errors.append("server list must load from encrypted persistent storage")
if "vault.put(PROFILE_STORE_ID, ServerProfileCodec.encode(updated))" not in main:
    errors.append("server list changes must persist encrypted")
# Persian digits / latency direction.
if '"$it ms"' in main or " ms\"" in main:
    errors.append("Latin 'ms' latency label; use PersianFormat.latency")
if "PersianFormat.latency" not in main:
    errors.append("latency must go through PersianFormat.latency")
if "LinearProgressIndicator(" in main:
    errors.append("use the RTL-correct custom ResourceBar, not LinearProgressIndicator")
# Home/servers defects fixed 2026-12-21 from the on-phone screenshot:
# title must clear the status bar, no duplicate add or disabled quick
# actions on the servers screen, white text on violet buttons, and the
# Design 1 (2026-12-22): home is the living core and files replace
# terminal in the dock; the server list is only a picker from home.
if "statusBarsPadding()" not in main:
    errors.append("root content must apply statusBarsPadding() so titles clear the status bar")
if "Screen.HOME" not in main or "Icons.Default.Home" not in main:
    errors.append("living-core home destination missing from dock")
dock = main.split("private fun HorizontalDock", 1)[1].split("private fun SurfaceCard", 1)[0]
dock_labels = re.findall(r'Triple\(Screen\.\w+, Icons\.Default\.\w+, "([^"]+)"\)', dock)
if dock_labels != ["خانه", "فایل‌ها", "پنل‌ها", "تانل‌ها", "تنظیمات"]:
    errors.append(f"dock must be home/files/panels/tunnels/settings only, got {dock_labels}")
if "Triple(Screen.TERMINAL" in dock:
    errors.append("terminal must stay out of the dock (advanced-only inside home)")
servers_screen = main.split("private fun ServersScreen", 1)[1].split("private fun EmptyServersCard", 1)[0]
for banned in ("QuickAction", "سرور تازه", "به‌زودی"):
    if banned in servers_screen:
        errors.append(f"servers screen must not contain duplicate/disabled action: {banned}")
if "contentAlignment = Alignment.Center" not in servers_screen:
    errors.append("empty state must be centred instead of leaving a blank lower half")
empty_card = main.split("private fun EmptyServersCard", 1)[1].split("private fun EmptyServersScreen", 1)[0]
if "height(72.dp)" not in empty_card or "height(104.dp)" in empty_card:
    errors.append("empty-state card must stay compact (72dp icon-tile area)")
if "contentColor = AccentInk" not in empty_card or 'Text("افزودن سرور", color = AccentInk' not in empty_card:
    errors.append("add-server button text must be AccentInk on the green accent")
# Add-server form defects fixed 2026-12-21 from the on-phone screenshot:
# no TAP hero eating the screen, a back button, examples, password
# show/hide, proxy fields only when enabled, dock hidden on the form /
# keyboard, and inline per-field validation messages.
add_screen = main.split("private fun AddServerScreen", 1)[1].split("private fun fieldColors", 1)[0]
if '"TAP"' in add_screen or "height(170.dp)" in add_screen:
    errors.append("add-server TAP hero card must stay removed/compact")
for required in ("BackHandler", 'Icons.Default.ArrowForward', '"برگشت"',
                 "VisibilityOff", '"نمایش رمز"', '"پنهان کردن رمز"',
                 "validateFields", "isError", "imePadding()",
                 "مثلاً فرانکفورت", "مثلاً server.example.com"):
    if required not in main:
        errors.append(f"add-server form missing: {required}")
if "if (useProxy)" not in add_screen or "نشانی پروکسی" not in add_screen:
    errors.append("proxy fields must appear when the proxy switch is enabled")
if "screen != Screen.ADD && screen != Screen.EDIT && !imeVisible" not in main:
    errors.append("dock must hide on the add-server form and while keyboard is open")
# Real stats (2026-12-21): after SSH login the dashboard must show measured
# CPU/RAM/disk/latency/uptime/OS + panel detection, with refresh, and no
# coming-soon action clutter until those actions are implemented.
if "به‌زودی" in main:
    errors.append("coming-soon clutter must stay removed until implemented")
detail = main.split("private fun ServerDetailScreen", 1)[1].split("private fun TerminalScreen", 1)[0]
for required in ("fetchStats", "تازه‌سازی آمار", "HomeActionCard", "panelLabel"):
    if required not in detail and required not in main:
        errors.append(f"server detail missing real-stats element: {required}")
for banned in ("QuickAction", "نصب پنل تازه"):
    if banned in detail:
        errors.append(f"server detail must not contain unimplemented clutter: {banned}")
stats_src = (root/"app/src/main/java/com/mrm/server/model/ServerStats.kt").read_text()
for required in ("/proc/stat", "/proc/meminfo", "/proc/uptime", "os-release",
                 "PasarGuard", "Marzban", "3x-ui", "panel_checked"):
    if required not in stats_src:
        errors.append(f"stats probe missing: {required}")
for banned in ("pgrep", "systemctl restart", "rm -", "sed -i"):
    if banned in stats_src:
        errors.append(f"stats probe must stay read-only / false-positive-free: {banned}")
manifest = (root/"app/src/main/AndroidManifest.xml").read_text()
if 'android:allowBackup="false"' not in manifest:
    errors.append("allowBackup must be false")
# Stable signing must stay secret-driven: no keystore/password in the repo.
gradle = (root/"app/build.gradle.kts").read_text()
if "ANDROID_KEYSTORE_PATH" not in gradle:
    errors.append("stable signing config (env-driven) missing")
for p in root.rglob("*"):
    if p.suffix in (".jks", ".keystore", ".p12") and ".git" not in p.parts:
        errors.append(f"keystore file must never be committed: {p.relative_to(root)}")
needle = 'StrictHostKeyChecking", "no"'
for p in root.rglob("*.kt"):
    t = p.read_text()
    if needle in t and "TODO(stage2)" not in t:
        errors.append(f"{p}: host-key bypass without pinning TODO")

# Persistence / edit / delete / terminal / bidi fixes (2026-12-22).
for required in ("Screen.EDIT", '"ویرایش سرور"', '"حذف سرور"', "vault.remove(current.id)",
                 "JschSshClient().exec(server, password, cmd)", "LayoutDirection.Ltr"):
    if required not in main:
        errors.append(f"missing persistence/edit/terminal element: {required}")
if "هنوز به SSH زنده وصل نشده" in main:
    errors.append("terminal must run real SSH commands, not a placeholder")
fmt = (root/"app/src/main/java/com/mrm/server/model/PersianFormat.kt").read_text()
if "·" not in fmt or "٫" in fmt:
    errors.append("decimal separator must be the middle dot, not the comma-looking glyph")
# Bidi numeric defects (2026-12-22 on-phone): decimal tokens reversed in
# RTL (1.4 GiB showed 4.1), percent/latency flipped, uptime phrase
# reversed by the LTR-forced DetailRow. Numeric tokens must be
# LRI…PDI-isolated and only Latin detail values may force LTR.
for required in (r"\u2066", r"\u2069", r"\u200F", "fun isolate", "fun usedOfTotal"):
    if required not in fmt:
        errors.append(f"PersianFormat bidi isolate missing: {required}")
if "PersianFormat.uptime(server.uptimeSeconds)" not in main:
    errors.append("home uptime must stay a small PersianFormat.uptime line")
if 'DetailRow("کرنل", snap.stats.kernel ?: "بررسی نشده", ltr = true)' not in main:
    errors.append("kernel DetailRow must force LTR")
if "PersianFormat.latency" not in main or "تأخیر" not in main:
    errors.append("latency must go through isolated PersianFormat helpers")
# Terminal bidi (2026-12-22 screenshots): Persian intro/exit inside the
# LTR output reversed; "df -h /" chip slash jumped left.
for required in ("PersianFormat.exitCode", "زمان روشن بودن", "var notice"):
    if required not in main:
        errors.append(f"terminal bidi fix missing: {required}")
if "[کد خروج:" in main:
    errors.append("exit code must not use neutral brackets inside LTR output")

# Panels stage (2026-12-22): real catalog + PasarGuard wizard, honest
# availability for the rest, admin password never in the install script.
panels_src = (root/"app/src/main/java/com/mrm/server/model/Panels.kt").read_text()
for name in ("PasarGuard", "3x-ui", "S-UI", "Rebecca", "Marzban", "Hiddify", "Remnawave", "Marzneshin", "TX-UI", "Outline", "wg-easy", "NetBird"):
    if name not in panels_src:
        errors.append(f"panel catalog missing: {name}")
for required in ("FULL_INSTALL", "PREVIEW_ONLY", "MANAGE_ONLY",
                 "PasarGuard/scripts/raw/1b3ed087b91508c9cc9c1517b7b3974d40bcc401/pasarguard.sh",
                 "nohup", "pasarguard-install.log", "generate-temp-key"):
    if required not in panels_src and required not in main:
        errors.append(f"panels stage missing: {required}")
if "adminPassword" in panels_src.split("fun installScript")[1].split("fun launchSpec")[0]:
    errors.append("admin password must never enter the server install script")
for required in ("PanelsScreen", "PasarGuardWizard", "PanelPrecheckProbe.command",
                 "panel_admin_", "PasarGuardInstall.launchSpec",
                 "PasarGuardInstall.pollCommand", "دستور رسمی نصب"):
    if required not in main:
        errors.append(f"panels UI missing: {required}")
if 'PlaceholderScreen("نصب پنل‌ها"' in main:
    errors.append("panels placeholder must be replaced by the real tab")

# Panels defects from phone (2026-12-22): tall cards, reversed numbers
# in descriptions, huge command block; installed PasarGuard needs real
# management actions instead of install precheck/command.
if "PersianFormat.mixed(panel.description)" not in main:
    errors.append("panel descriptions must isolate Latin/digit tokens via PersianFormat.mixed")
if "fun mixed" not in fmt:
    errors.append("PersianFormat.mixed missing")
panels_screen = main.split("private fun PanelsScreen", 1)[1].split("private fun PanelDetail", 1)[0]
if panels_screen.count("panel.description") != 1:
    errors.append("description must render once, only in the expanded accordion body")
if "ExpandMore" not in panels_screen or "openPanelId" not in panels_screen:
    errors.append("panels must be a compact one-expanded accordion with chevrons")
if "showCommand" not in main or "heightIn(max = 110.dp)" not in main:
    errors.append("official command block must stay collapsed and height-capped")
for required in ("PasarGuardManageActions", "PasarGuardAction.entries.chunked(2)",
                 "PasarGuardManage.launchSpec", "PasarGuardManage.pollCommand",
                 "needsConfirmation", "AlertDialog"):
    if required not in main:
        errors.append(f"installed PasarGuard management missing: {required}")
for required in ("sudo -n pasarguard restart", "sudo -n pasarguard update",
                 "sudo -n pasarguard backup", "pasarguard logs", "nohup"):
    if required not in panels_src:
        errors.append(f"PasarGuard manage command missing: {required}")


# 3x-ui full wizard + minor bidi/alignment defects (2026-12-22 phone):
# SSL sentence must not end with a Latin token, loading lines go through
# PersianFormat.loading, precheck DetailRow values align to one edge.
for required in ("ThreeXUiWizard", "ThreeXUiInstall.launchSpec",
                 "ThreeXUiInstall.pollCommand", "panel_admin_3x-ui_",
                 "PersianFormat.loading", "textAlign = TextAlign.End",
                 "textAlign = TextAlign.Start"):
    if required not in main:
        errors.append(f"3x-ui wizard / bidi alignment missing: {required}")
for required in ("object ThreeXUiInstall", "XUI_NONINTERACTIVE=1",
                 "MHSanaei/3x-ui/7907d5ef12152af6db006ef94f537a0f99586512/install.sh",
                 "x-ui setting", "trap finish EXIT", "chmod 600"):
    if required not in panels_src and required not in main:
        errors.append(f"3x-ui install missing: {required}")
if "با SSL." in panels_src:
    errors.append("panel description must not end with Latin SSL token (bidi line drop)")
if "fun loading" not in fmt:
    errors.append("PersianFormat.loading missing")
threex = panels_src.split("object ThreeXUiInstall")[1].split("object PasarGuardManage")[0]
if "adminPassword" in threex.split("fun installScript")[1].split("fun launchSpec")[0]:
    errors.append("3x-ui admin password must never enter the install script")

# Design 1 superseded the flat redesign for home/files on 2026-12-22:
# deep-green gradients and the living orb are approved there, but the
# rejected purple/glass language must not return.
for banned in ("0xFF7C3AED", "0xFFA78BFA", "0xFF38BDF8", "GlassCard",
               "CosmicBackground", "DeepPurple", "Violet"):
    if banned in main:
        errors.append(f"pre-redesign purple/glass element returned: {banned}")
for required in ("Color(0xFF060A08)", "Color(0xFF0E1A13)", "Color(0xFF263B2F)",
                 "Color(0xFF65E6A8)", "AppBackground", "AccentInk", "SurfaceCard", "chipColors()"):
    if required not in main:
        errors.append(f"redesign token/component missing: {required}")
# Unified Living palette (audit 2026-12-25 phase 1, user-approved
# direction): the old neutral-dark page colours must not creep back
# as one-off hardcoded page/card backgrounds.
for banned in ("Color(0xFF0E0F12)", "Color(0xFF141519)", "Color(0xFF24262E)",
               "Color(0xFF3ECF8E)", "Color(0xFF0D1117)", "Color(0xFF151B22)"):
    if banned in main:
        errors.append(f"pre-unification neutral colour returned: {banned}")
# Phase 2 UX (audit 2026-12-25): one global Snackbar host for
# cross-screen outcomes, an explanation while a section task locks
# the back button, and search over the panel/tunnel catalogs (the
# services/files tabs already had search; these two did not).
for required in ("SnackbarHost(", "showAppMessage", "جستجو در پنل‌ها",
                 "جستجو در تانل‌ها", "visiblePanels", "visibleTunnels",
                 "stateDescription"):
    if required not in main:
        errors.append(f"phase-2 UX element missing: {required}")
# Phase 2 leftovers (audit X6/X7): wizard/server form text fields
# survive process death via rememberSaveable (passwords deliberately
# stay plain remember), and no raw exception class/message text may
# reach the user — failures go through simpleConnectionError.
security_src = (root/"app/src/main/java/com/mrm/server/model/Security.kt").read_text()
if "fun simpleConnectionError" not in security_src:
    errors.append("simpleConnectionError must live in the model layer")
if "javaClass.simpleName" in main:
    errors.append("raw exception class names must not reach the user")
for required in ("var domain by rememberSaveable(server.id)",
                 "var portText by rememberSaveable(server.id, tunnel.id)"):
    if required not in main:
        errors.append(f"form field must survive process death: {required}")

# All-panels stage (2026-12-22): every catalog panel has a full wizard.
for required in ("object GenericPanelInstall", "GenericPanelWizard",
                 "panel_admin_${panel.id}_", "run_until_healthy",
                 "alireza0/s-ui/48eb34cf1e529e361fdc5e9dd8133bf1d4bcb0d1", "rebecca-binary.sh",
                 "i.hiddify.com/v14.2.0", "remnawave/backend",
                 "marzneshin/marzneshin/raw/d3b25e23c4977c63eacc6aca591e0cdf0c2bcd68/script.sh",
                 "Incognito-Coder/tx-ui", "OutlineFoundation/outline-apps",
                 "ghcr.io/wg-easy/wg-easy:15.5.0", "netbirdio/netbird"):
    if required not in panels_src and required not in main:
        errors.append(f"all-panels wizard missing: {required}")
generic = panels_src.split("object GenericPanelInstall")[1].split("object PasarGuardManage")[0]

# Phase 3 security (audit S1): panel installers are pinned to exact
# commits/releases and SHA-256-verified on the server before running
# as root. Unpinned branch/latest script URLs must not return.
# Hiddify keeps its version-pinned bootstrap URL (it clones the repo
# at that version; no single file to hash) and wg-easy pins its
# Docker image tag in the generated compose file.
for banned in ("/master/", "raw/main/", "refs/heads/main", "releases/latest/",
               "https://get.docker.com", "i.hiddify.com/release)"):
    if banned in panels_src:
        errors.append(f"unpinned panel installer URL returned: {banned}")
for pinned_hash in (
        "8125699258ba272b1fce5915c0f18f593fe1734a9961f2fad3579af3a8969743",
        "0f8de91ccfd4e09654fbd181face977dff5b2fb5185aa3703d9dfd8752b49d5f",
        "dd006096233be273514f476fcc804b17c158d9133de5192f86a61c80415abcdb",
        "91c79baabd4bed622fed28a401c3273511703707ddd380d8444b4d34f2096e2f",
        "1bc6f669a54e98a648100f2ffd6995ea76341afe9b94499b1d61957133eda45d",
        "76ee1771184397120eacb437212226359a78a78cc6105061dbf3792fcfeb8199",
        "bffefedd474a6257d13fce12ecaa1167a90a20e0ae9971d55f3dd9fbddf34f3f",
        "e7f91bf141723f64bfffa228ce6f43b221fe0ac22ce08434d2c5225b36124b7b",
        "4adf89892b2806521f36ea20cf985d04695314d6a5a7b2112253db90dee28b11",
        "4f9ca29cbb19c389a1cd6c10e378259dd2ec6bab8e7e06b78851207c2395b8a5",
        "45be9ce2071db59a50321994607bcb22280425572d0b6c7fb68f8878cbcbb2b7",
        "77f623a9f23857ebc45a50e37696fc406e3a60bda4ef17399444f792ecf8895d"):
    if pinned_hash not in panels_src:
        errors.append(f"pinned installer hash missing: {pinned_hash[:12]}")
if panels_src.count("sha256sum -c") < 12:
    errors.append("every pinned installer must have a sha256sum -c check")

if "adminPassword" in generic.split("fun installScript")[1].split("fun launchSpec")[0]:
    errors.append("generic admin password must never enter the install script")

# Tunnels stage (2026-12-22): full catalog + wizards, pinned official
# sources, secrets never in the install script, honest stale notes.
tunnels_src = (root/"app/src/main/java/com/mrm/server/model/Tunnels.kt").read_text()
tunnel_install_src = (root/"app/src/main/java/com/mrm/server/model/TunnelInstall.kt").read_text()
for name in ("FRP", "BackPack", "Kariz", "Backhaul", "Rathole", "GOST", "Chisel", "wstunnel", "bore",
             "WireGuard", "AmneziaWG", "Hysteria2", "TUIC", "Xray", "sing-box",
             "Shadowsocks", "Cloudflare Tunnel", "Tailscale", "ZeroTier", "Nebula"):
    if name not in tunnels_src:
        errors.append(f"tunnel catalog missing: {name}")
for required in ("TunnelsScreen", "TunnelWizard", "TunnelManageActions",
                 "TunnelPrecheckProbe.command", "TunnelInstall.launchSpec",
                 "TunnelInstall.pollCommand", "tunnel_${tunnel.id}_",
                 "deleteHandoverCommand"):
    if required not in main:
        errors.append(f"tunnels UI missing: {required}")
if 'PlaceholderScreen("تانل‌ها"' in main:
    errors.append("tunnels placeholder must be replaced by the real tab")
for required in ("fatedier/frp/releases/download/v0.72.1", "frp_sha256_checksums.txt",
                 "AminMGMT/BackPack/releases/download/v2.1.0",
                 "Erfan-XRay/Kariz/1687cd88d038fec925878a9d6ad17bac86392d5d/scripts/kariz.sh",
                 "Musixal/Backhaul/releases/download/v0.7.2", "rathole-org/rathole v0.5.0",
                 "go-gost/gost/releases/download/v3.3.3",
                 "jpillora/chisel/releases/download/v1.13.1",
                 "erebe/wstunnel/releases/download/v11.1.0",
                 "ppa:amnezia/ppa", "--version v2.14.1",
                 "SagerNet/sing-box/releases/download/v1.14.10",
                 "XTLS/Xray-core/releases/download/v26.11.9",
                 "cloudflare/cloudflared/releases/download/2026.12.2",
                 "slackhq/nebula/releases/download/v1.12.0",
                 "web_port = 0", "--restrict-to", "trap finish EXIT",
                 "/usr/local/lib/mrm-tunnels/", "mrm-tunnel-"):
    if required not in tunnel_install_src:
        errors.append(f"tunnel install missing: {required}")

# Phase 3b tunnels (audit S1 follow-up): versioned release binaries
# are pinned to the SHA-256 digests GitHub publishes for those exact
# assets and verified on the server before unpacking; the Kariz and
# Hysteria2 install scripts are pinned by commit like the panels.
# Rathole v0.5.0 assets carry no digest/sums (tag-pinned only) and
# the Tailscale/ZeroTier vendor scripts have no hashable public
# source; both are documented in TunnelInstall.kt.
for pinned_hash in (
        "2cd1ea94ad059d457d52a74a5346fa7807ed196187405e834f5547df20ee4394",
        "3e871c34999cc25a20078fe3ccd3e58c6bdd339abe7a07320c5431cb08f0ce2d",
        "40085b14211e496b8f54888d17414544af3ee45e5bf95bef5dcbb858af7c7a38",
        "fb133132e818f73be0c9fbb93f8b51ad445232b843ff5cf47868e35410acc4cc",
        "57bf95c2eabeddb1152d2e94ac42f4310883ce0fb909ee2a57bd53503b2dabbc",
        "9a424c97ff16fc3f682e8314c418790d2b5bf3136e008edbb6cd402ea00999f6",
        "f4c1255dc892a7014c0ad6e5f1c3573108f7bea4403f04f21873406ab58aa666",
        "4c704c92df6eeea8a3b08d0de4fd3c44343095a20136b3b6cf334f98d2f174ab",
        "7bf37f8e577d702eecf8c479d56a8aef14f75a34e46d0c91f5072dca47be4c61",
        "6b820301588e7ba20929d9305a687cd8a960ba6fd087dcdf4c9616d2c995bc6b",
        "512edf4e7bb64fc133522220123514868fae75b5bae4124b53e396787276aa23",
        "148895f957a68be39e2b65d28c5f2065b9c58c4a0cfd48c560b2b3267f398464",
        "735c69efe07748af75f29ab5cb6c75b233980cc8591cb8439b037e2d1d1d00ef",
        "93eb704158172adbc85b44670a3dc547db43efd4613a99400e84fdc079de7578",
        "b651f7e1d9966ee2c1b1ee1bf8b52c72771824d3065dce96bbc8bcc19ed95f82",
        "64ed6858982a7f5eb85d88b811089063bd4f17561f4c8f44e0f1dc8e6f6430be",
        "758796d8fdea3c095a6899865e50a7a80b99d12d63a6e0e881ac14dcb1da51c2",
        "4dcab96c353485a9b7f3919c2762f2875560553469460c821a696b6f16e2d947",
        "44bf6ae565cf7e5391ca49e8c5f9e3b825755c385eacf79a1f0d28a0b7d3fe51",
        "1279bdde8ccaa0e8c0f90276a295cb471a1d10b5a5308d68d3ed519803df503a",
        "e484d1e3acba77169b773f31a5bfb34192d4b660f44a094a658a2522cd2270f7",
        "ffc4515f3617420b243758cf36ed6a63208d7dba76b2ec3e90d1f476a9742951",
        "874f817fcf3e6d7681ec715a1c13c686c6eaae936524d102639b38364f3966ae",
        "9c3b7fd2df1b7fd12cd80bb3b57d9de98a0fb526921669c3ac40587b88be3009",
        "b18379f0e8254a7cfae145bda085e7494c2cdb5a9b12d0b233b222e454008b57",
        "7eff77a205445d5a2f846b57433369e465bb767e5c228d2f3785012a6a5f3fc5"):
    if pinned_hash not in tunnel_install_src:
        errors.append(f"tunnel pinned hash missing: {pinned_hash[:12]}")
if "get.hy2.sh" in tunnel_install_src:
    errors.append("hysteria installer must come pinned from the apernet/hysteria repo")
if tunnel_install_src.count("sha256sum -c") < 16:
    errors.append("every pinned tunnel download must have a sha256sum -c check")

if "MRM_SECRET='" in tunnel_install_src.split("fun credentialsFile")[0]:
    errors.append("tunnel secret must only travel in the credentials file")


# Update/optimize stage (2026-12-22): precheck first, confirm with risk,
# detached background run; SSH hardening must never lock out password
# login and UFW must allow SSH before enabling.
maint_src = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for name in ("PACKAGE_REFRESH", "UPDATE", "REBOOT", "CLEANUP", "BBR", "SWAP", "FAIL2BAN", "UFW",
             "SSH_HARDEN", "UNATTENDED", "TIME_SYNC", "JOURNAL", "DOCKER_CLEANUP"):
    if name not in maint_src:
        errors.append(f"maintenance task missing: {name}")
for required in ("MaintenanceSection", "MaintenanceProbe.command",
                 "MaintenanceRun.launchSpec", "MaintenanceRun.pollCommand",
                 "کارهای گرافیکی سرور", "بررسی وضعیت و آماده‌سازی دکمه‌ها"):
    if required not in main:
        errors.append(f"maintenance UI missing: {required}")
for banned in ("PasswordAuthentication no", "PermitRootLogin no",
               "docker system prune -a", "--volumes", "dist-upgrade"):
    if banned in maint_src:
        errors.append(f"maintenance safety rule broken: {banned}")
if maint_src.index("ufw allow $sshPort/tcp") > maint_src.index("ufw --force enable"):
    errors.append("UFW must allow the SSH port before enabling")
probe = maint_src.split("object MaintenanceProbe")[1].split("object MaintenanceRun")[0]
for banned in ("apt-get update", "systemctl restart", "ufw enable", "sysctl -w"):
    if banned in probe:
        errors.append(f"maintenance probe must stay read-only: {banned}")


# Backup / restore stage (2026-12-22): probe first, confirm destructive
# restore, pre-restore safety backup, archive path validation, encrypted
# archives, scheduled backups with retention. Passphrase never inline.
backup_src = (root/"app/src/main/java/com/mrm/server/model/Backup.kt").read_text()
for required in ("BackupSection", "BackupProbe.command", "BackupRun.launchSpec",
                 "BackupRun.pollCommand", "BackupRun.createBody",
                 "BackupRun.restoreBody", "BackupRun.scheduleBody",
                 "بکاپ و ریستور", "بررسی بکاپ‌ها", "می‌دانم دادهٔ فعلی جایگزین می‌شود"):
    if required not in main:
        errors.append(f"backup UI missing: {required}")
for required in ("openssl enc -aes-256-cbc -pbkdf2 -iter 200000",
                 "mrm-backup-prerestore-", "entry outside allowed paths",
                 "sha256sum -c", "mrm-backup.timer", "Persistent=true",
                 "/var/backups/mrm", "trap finish EXIT",
                 "Docker volumes were not restored"):
    if required not in backup_src:
        errors.append(f"backup safety rule broken: {required}")
if backup_src.index("mrm-backup-prerestore-") > backup_src.index("tar -xzf"):
    errors.append("restore must take the safety backup before extracting")
probe = backup_src.split("object BackupProbe")[1].split("object BackupNames")[0]
for banned in ("mkdir", "rm -", "tar -c", "systemctl enable", "openssl enc", "chmod"):
    if banned in probe:
        errors.append(f"backup probe must stay read-only: {banned}")

# Intelligence / alerts stage (2026-12-22): real-data health score,
# diagnosis, thresholds, WorkManager background checks, deduped
# notifications, history; honest Android background limits in the UI.
health_src = (root/"app/src/main/java/com/mrm/server/model/Health.kt").read_text()
worker_src = (root/"app/src/main/java/com/mrm/server/health/HealthWorker.kt").read_text()
for required in ("HealthSection", "SettingsScreen", "سلامت و تشخیص",
                 "هشدارهای سلامت", "آستانه‌های هشدار", "تاریخچهٔ سلامت",
                 "HealthScheduler.apply", "HealthScheduler.checkNow",
                 "POST_NOTIFICATIONS"):
    if required not in main:
        errors.append(f"health UI missing: {required}")
if 'PlaceholderScreen("تنظیمات"' in main:
    errors.append("settings placeholder must be replaced by real alert settings")
for required in ("object HealthProbe", "object HealthDiagnosis",
                 "failedServices", "newestBackupEpochSeconds",
                 "panel-down", "tunnel-down", "backup-old",
                 "coveragePercent", "fun newIssues", "fun recovered"):
    if required not in health_src:
        errors.append(f"health model missing: {required}")
probe = health_src.split("object HealthProbe")[1].split("object HealthDiagnosis")[0]
for banned in ("systemctl restart", "systemctl start", "apt-get update", "rm -", "mkdir"):
    if banned in probe:
        errors.append(f"health probe must stay read-only: {banned}")
for required in ("CoroutineWorker", "PeriodicWorkRequestBuilder",
                 "ExistingPeriodicWorkPolicy.UPDATE", "NetworkType.CONNECTED",
                 "NotificationChannel", "newIssues", "recovered"):
    if required not in worker_src:
        errors.append(f"health worker missing: {required}")
if "work-runtime-ktx" not in gradle:
    errors.append("WorkManager dependency missing")
if "POST_NOTIFICATIONS" not in manifest:
    errors.append("notification permission missing from manifest")
if "۱۵ دقیقه" not in main or "مدیریت باتری سامسونگ" not in main:
    errors.append("honest Android background limits must be stated in settings")


# Phone defect 2026-12-22: terminal tab showed the empty «add first
# server» card titled «سرورها» while tunnels/settings still showed the
# saved server. Root cause: selection started null and only the terminal
# required it. Selection must resolve to a persisted server, and the
# empty-state title must match the tapped tab.
for required in ("servers.resolveSelected(savedSelectedId)",
                 "updated.resolveSelected(selected?.id)",
                 'EmptyServersScreen("ترمینال")',
                 "title: String = \"سرورها\""):
    if required not in main:
        errors.append(f"selection/terminal empty-state fix missing: {required}")
if "mutableStateOf<ServerProfile?>(null)" in main:
    errors.append("selection must not start null when servers are persisted")


# Security stage (0.9.0): TOFU host-key pinning, app lock, FLAG_SECURE.
ssh_src = (root/"app/src/main/java/com/mrm/server/ssh/SshClient.kt").read_text()
if 'StrictHostKeyChecking", "no"' in ssh_src:
    errors.append("blind host-key trust must stay removed")
for required in ('StrictHostKeyChecking", "yes"', "HostKeyRepository",
                 "HostKeyVerdict.CHANGED", "HostKeyChangedException",
                 "HostKeyPins.learner"):
    if required not in ssh_src:
        errors.append(f"host-key pinning missing: {required}")
security_src = (root/"app/src/main/java/com/mrm/server/model/Security.kt").read_text()
for required in ("PBKDF2WithHmacSHA256", "lockoutSeconds", "shouldAutoLock",
                 "effectiveLockEnabled"):
    if required not in security_src:
        errors.append(f"security model missing: {required}")
for required in ("LockScreen", "SecuritySection", "FLAG_SECURE",
                 "BiometricUnlock.prompt", "پاک کردن پین کلید",
                 "HostKeys.vaultId(current.id)"):
    if required not in main:
        errors.append(f"security UI missing: {required}")
if "USE_BIOMETRIC" not in manifest:
    errors.append("biometric permission missing from manifest")
if "androidx.biometric:biometric" not in gradle:
    errors.append("biometric dependency missing")
if 'allowBackup="false"' not in manifest:
    errors.append("allowBackup must stay false")
# Secrets audit: the vault is the only SharedPreferences in the app.
import glob as _glob
for _f in _glob.glob(str(root/"app/src/main/java/**/*.kt"), recursive=True):
    _src = pathlib.Path(_f).read_text()
    if "getSharedPreferences" in _src and "CredentialVault" not in _f:
        errors.append(f"plaintext preferences outside vault: {_f}")
    if "MODE_WORLD" in _src:
        errors.append(f"world-readable storage: {_f}")

# 1.0 hardening pass (model layer): launch honesty, quoting, exact
# UFW state, jail.d drop-in, 00- sshd drop-in + sshd -T verify,
# backup prune exclusions / temp+rename publish / entry-type check,
# health archive-name filter + subject fingerprints, codec tolerance.
model_src = ""
import glob as _glob2
for _f in sorted(_glob2.glob(str(root/"app/src/main/java/com/mrm/server/model/*.kt"))):
    model_src += pathlib.Path(_f).read_text()
for required in ("fun shellQuote", "fun detachedLaunch", "trap finish EXIT",
                 "mktemp -d /tmp/.mrm-tunnel.XXXXXX",
                 "mktemp -d /tmp/.mrm-panel.XXXXXX",
                 '"Status: active"*', "ufw default deny incoming",
                 "jail.d/mrm-sshd.local", "00-mrm-hardening.conf",
                 "sshd -T", "grep -v 'mrm-backup-prerestore-'",
                 "grep -v 'mrm-backup-upload-'", "--no-same-owner",
                 "--no-same-permissions", "unsafe entry type",
                 "mrm-backup-*.tar.gz.enc", "val subject",
                 "MIN_PASSPHRASE_LENGTH = 12", "isValidEmail",
                 "isValidHost", "yaml_dq", "json_dq",
                 "3x-ui/TX-UI", "listening_${port}_$p"):
    if required not in model_src:
        errors.append(f"1.0 hardening missing: {required}")
for banned in ("case \"$ufw_status\" in *active*)",
               "> /etc/fail2ban/jail.local",
               "99-mrm-hardening.conf >",
               "2>&1 & echo launched",
               "dashboardReachable = http.isNotBlank()"):
    if banned in model_src:
        errors.append(f"1.0 hardening regression: {banned}")

# 1.0 hardening pass (UI/SSH/vault/worker): TOFU pin commits only after
# auth, bounded SSH output, stdin exec, vault commit + corrupt-vs-missing
# fail-closed, worker merge/dedupe honesty, edge-to-edge padding,
# bounded polling with launch marker, SecureRandom secrets, app icon.
ssh_src2 = (root/"app/src/main/java/com/mrm/server/ssh/SshClient.kt").read_text()
if ssh_src2.index("session.connect(15_000)") > ssh_src2.index("HostKeyPins.learner?.invoke"):
    errors.append("TOFU pin must commit only after successful auth")
for required in ("BoundedOutputStream", "MAX_OUTPUT_BYTES",
                 "PreferredAuthentications", "password,keyboard-interactive",
                 "execWithStdin", "setInputStream"):
    if required not in ssh_src2:
        errors.append(f"SSH hardening missing: {required}")
vault_src = (root/"app/src/main/java/com/mrm/server/security/CredentialVault.kt").read_text()
for required in ("sealed interface VaultRead", "fun readState", "fun exists",
                 "fun purgeServerSecrets", ".commit()"):
    if required not in vault_src:
        errors.append(f"vault hardening missing: {required}")
if ".apply()" in vault_src:
    errors.append("vault writes must commit(), not apply()")
worker_src2 = (root/"app/src/main/java/com/mrm/server/health/HealthWorker.kt").read_text()
for required in ('inputData.getBoolean("manual", false)', "notify(serverId, NOTIFICATION_ID",
                 '"CORRUPT"', "val merged = fresh.map"):
    if required not in worker_src2:
        errors.append(f"health worker hardening missing: {required}")
for required in ("navigationBarsPadding()", "CorruptSecurityLockScreen",
                 "launchConfirmed", "pollBounded", "secureRandomPort",
                 "rememberSaveable", "vault.purgeServerSecrets(current.id)",
                 "Color(0xFF7E9688)", "private val TermBg",
                 'DetailRow("نسخه", versionName, ltr = true)',
                 "TunnelSetup.needsRemotePort(tunnel, role)"):
    if required not in main:
        errors.append(f"UI hardening missing: {required}")
if ".random()" in main:
    errors.append("secret path/port generation must use SecureRandom")
if "while (true)" in main:
    errors.append("install polling must be bounded (pollBounded)")
if main.count("Color(0xFF0A0B0D)") != 1:
    errors.append("terminal background must go through the TermBg token")
if "پیش‌بررسی رد شد" in main or "حداقل ۸ حرف" in main:
    errors.append("stale copy: precheck wording / 8-char passphrase")
if 'android:icon="@mipmap/ic_launcher"' not in manifest:
    errors.append("launcher icon missing from manifest")
if "@style/Theme.MrmServer" not in manifest:
    errors.append("dark theme missing from manifest")


# 1.0 final pass: secrets via stdin (never in the SSH exec command,
# where they would show in remote ps argv), release build, workflow.
if "launchCommand" in main or "launchCommand" in model_src:
    errors.append("launchCommand must stay replaced by launchSpec (command + stdin)")
for required in ("class LaunchSpec", "fun stdinSecretFile",
                 "install -m 600 /dev/stdin", "</dev/null & } && echo launched"):
    if required not in model_src:
        errors.append(f"stdin launch spec missing: {required}")
for banned in ("encodeToString(credentialsFile", "encodeToString(passphrase",
               "$credentials' | base64", "$pass' | base64"):
    if banned in model_src:
        errors.append(f"credential/passphrase base64 back in launch command: {banned}")
for required in ("launchDetached", "execWithStdin(server, password, spec.command, spec.stdin)"):
    if required not in main:
        errors.append(f"UI must launch via execWithStdin: {required}")
if "versionCode=30" not in gradle or 'versionName="1.3.2"' not in gradle:
    errors.append("1.3.2 version (versionCode 30, versionName 1.3.2) missing")
for required in ("isDebuggable = false", "isMinifyEnabled = false",
                 "isShrinkResources = false"):
    if required not in gradle:
        errors.append(f"release build type missing: {required}")
workflow = (root/".github/workflows/build-apk.yml").read_text()
for required in ("python3 tools/check.py", "assembleRelease",
                 "MRM-Server-release-APK", "app/build/outputs/apk/release",
                 "github.event_name != 'pull_request'"):
    if required not in workflow:
        errors.append(f"release workflow missing: {required}")
if "assembleDebug" in workflow or "MRM-Server-debug-APK" in workflow:
    errors.append("workflow must build the release APK, not debug")
gitignore = (root/".gitignore").read_text()
for required in ("*.jks", "*.pem", "*.keystore"):
    if required not in gitignore:
        errors.append(f".gitignore missing {required}")
# 1.0.1 Vazirmatn + visual polish: pinned official archive fetched in
# CI with SHA-256 (binaries are never committed), runtime system-font
# fallback for local builds without generated resources, one type
# scale with zero letter-spacing, dock/chip/field consistency.
fetch_font = (root/"tools/fetch_vazirmatn.py").read_text()
for required in (
    "rastikerdar/vazirmatn/releases/download/",
    "v33.003/vazirmatn-v33.003.zip",
    "0a9afd41967e6f57096a56a181a23f81a2b999b62f1f2a4e4b26736580854fdb",
    "ARCHIVE_SIZE = 13_047_191",
    "Vazirmatn-Regular.ttf", "Vazirmatn-Medium.ttf",
    "Vazirmatn-SemiBold.ttf", "Vazirmatn-Bold.ttf",
    "SIL OPEN FONT LICENSE", "unsafe path in Vazirmatn archive",
):
    if required not in fetch_font:
        errors.append(f"Vazirmatn fetch script missing: {required}")
if "python3 tools/fetch_vazirmatn.py" not in workflow:
    errors.append("workflow must fetch Vazirmatn before building")
if workflow.index("tools/fetch_vazirmatn.py") > workflow.index("assembleRelease"):
    errors.append("Vazirmatn fetch must run before assembleRelease")
for required in ("app/src/main/res/font/vazirmatn_*.ttf",
                 "app/src/main/assets/licenses/Vazirmatn-OFL.txt"):
    if required not in gitignore:
        errors.append(f"generated Vazirmatn file must stay gitignored: {required}")
for required in ("fun vazirmatnFamily", "FontFamily.SansSerif",
                 "vazirmatn_regular", "vazirmatn_semibold",
                 "fun appTypography", "letterSpacing = 0.sp",
                 "ProvideTextStyle(", "AccentSoft",
                 "selectedContainerColor = AccentSoft",
                 "shape = RoundedCornerShape(10.dp)",
                 "وزیرمتن · OFL 1.1"):
    if required not in main:
        errors.append(f"Vazirmatn/polish UI missing: {required}")
if "FontFamily.Monospace" not in main:
    errors.append("terminal/numbers must stay monospace")
# LocalTextStyle/ProvideTextStyle live in material3, not ui.platform;
# the wrong explicit import is unresolved and breaks compilation even
# though the material3 wildcard already provides both symbols.
if "androidx.compose.ui.platform.LocalTextStyle" in main:
    errors.append("LocalTextStyle is in androidx.compose.material3, "
                  "not androidx.compose.ui.platform")
if "import androidx.compose.material3.*" not in main:
    errors.append("material3 wildcard import missing "
                  "(provides LocalTextStyle/ProvideTextStyle)")

# 1.1.0 graphical OS-like actions: Persian gauges/uptime, separate
# package-refresh vs upgrade buttons, services/logs controls with SSH
# stop hard-blocked, terminal demoted to advanced with Persian presets.
graphical = (root/"app/src/main/java/com/mrm/server/model/GraphicalActions.kt").read_text()
for required in ("fun parseServices", "fun actionCommand", "fun logCommand",
                 "isHardBlocked", "ssh.service", "list-units", "journalctl -u"):
    if required not in graphical:
        errors.append(f"graphical actions model missing: {required}")
for required in ("fun HomeActionCard", "fun HomeTile", "fun ServicesLogsSection",
                 "الان این کار رو بکن", "سرویس‌ها و لاگ‌ها",
                 "کارهای گرافیکی سرور", "ترمینال پیشرفته",
                 "زمان روشن بودن", "فضای دیسک", "وضعیت رم"):
    if required not in main:
        errors.append(f"graphical UI missing: {required}")
maint = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("PACKAGE_REFRESH", "تازه‌کردن فهرست بسته‌ها", "آپگرید سرور",
                 "UPDATE_ALL", "آپدیت همه‌چیز",
                 "package lists refreshed; nothing installed"):
    if required not in maint:
        errors.append(f"update/upgrade split missing: {required}")
if 'listOf("uptime", "df -h /", "free -h"' in main:
    errors.append("terminal presets must be Persian-labelled, not raw commands")

# Graphical file manager: full file operations, SFTP streaming with
# progress/cancel and sudo chunk fallback for system files. (The 1.2.0
# living-core home was replaced by the action-first home in 1.3.0.)
for required in ("fun HomeActionCard", "fun HomeTile", "fun ResourcesSummary",
                 "updatesAvailable", "آپدیت آماده است",
                 "fun FileManagerScreen", "فایل‌های سرور", "فضای ذخیره‌سازی",
                 "چسباندن", "پوشهٔ تازه", "مخفی‌ها",
                 "ModalBottomSheet", "combinedClickable",
                 "CreateDocument", "OpenDocument",
                 "downloadFile", "uploadFile", "cancelTransfer"):
    if required not in main:
        errors.append(f"living-core/file-manager UI missing: {required}")
for label in ("فایل‌ها", "پنل‌ها", "تانل‌ها", "بکاپ", "سرویس‌ها", "مشکل‌ها"):
    if f'"{label}"' not in main:
        errors.append(f"home tile missing: {label}")
files_src = (root/"app/src/main/java/com/mrm/server/model/FileManager.kt").read_text()
for required in ("object FileManager", "fun listCommand", "fun parseListing",
                 "fun propertiesCommand", "fun parseProperties",
                 "fun mkdirCommand", "fun renameCommand", "fun deleteCommand",
                 "fun copyMoveCommand", "fun finalizeUploadCommand",
                 "fun downloadChunkCommand", "fun uploadChunkCommand",
                 "MAX_ENTRIES = 2_000", "protected path cannot be deleted",
                 "shellQuote", "sudo -n /bin/bash -c", "joinExistingPath", "isProtectedPath"):
    if required not in files_src:
        errors.append(f"file-manager model missing: {required}")
ssh_src3 = (root/"app/src/main/java/com/mrm/server/ssh/SshClient.kt").read_text()
for required in ("ChannelSftp", "SftpProgressMonitor", "downloadFile",
                 "uploadFile", "ChannelSftp.OVERWRITE"):
    if required not in ssh_src3:
        errors.append(f"SFTP streaming missing: {required}")
if "fun uptime" not in fmt or "fun bytes" not in fmt:
    errors.append("PersianFormat home/file helpers missing")
# latestHealth stays delegated mutable state (it was reassigned by
# the old stacked HealthSection; a plain val broke compilation).
if "var latestHealth by remember(server.id)" not in main:
    errors.append("latestHealth must be mutable delegated state")
if "val latestHealth = remember" in main:
    errors.append("latestHealth is reassigned by HealthSection; "
                  "it cannot be a val")

# Home declutter (phone screenshot 2026-12-23): health, services,
# maintenance and backup are separate pages opened from home tiles.
# One shared pending-update count feeds home/health/maintenance/
# worker, and delete moved into the overflow menu, muted.
home = main.split("private fun ServerDetailScreen", 1)[1].split(
    "private fun HomeActionCard", 1)[0]
for banned in ("HealthSection(", "ServicesLogsSection(", "MaintenanceSection(",
               "BackupSection(", "scrollToSection", "sectionOffsets",
               'DetailRow("سیستم‌عامل"', 'Text("حذف سرور", color = Danger'):
    if banned in home:
        errors.append(f"home must stay decluttered, found: {banned}")
for required in ("HomeActionCard(", "HomeTile(", "ResourcesSummary(server)",
                 "sharedUpdates?.count", "onMaintenance", "DropdownMenu(",
                 "Icons.Default.MoreVert", 'Text("حذف سرور", color = Muted)'):
    if required not in home:
        errors.append(f"decluttered home missing: {required}")
for required in ("Screen.HEALTH", "Screen.SERVICES", "Screen.MAINTENANCE",
                 "Screen.BACKUP", "fun ServerSectionPage",
                 "autoLoad = true,\n                                onBusyChange = { sectionBusy = it }",
                 "onBusyChange = { sectionBusy = it }",
                 "autoLoad = true,", "spring(dampingRatio = 0.55f"):
    if required not in main:
        errors.append(f"section-page navigation missing: {required}")
health_src2 = (root/"app/src/main/java/com/mrm/server/model/Health.kt").read_text()
for required in ("object UpdateCountKeys", "object UpdateCountCodec",
                 "data class UpdateCountSnapshot", "fun withUpdateCount",
                 "fun updatesIssue"):
    if required not in health_src2:
        errors.append(f"shared update count model missing: {required}")
for required in ("UpdateCountCodec.decode(vault.get(UpdateCountKeys.vaultId(server.id)))",
                 "UpdateCountCodec.newer(",
                 "HealthDiagnosis.withUpdateCount(",
                 "snap?.updatesAvailable?.let { onUpdatesChange(it, now) }",
                 "vault.remove(UpdateCountKeys.vaultId(current.id))"):
    if required not in main:
        errors.append(f"shared update count UI wiring missing: {required}")
worker_src3 = (root/"app/src/main/java/com/mrm/server/health/HealthWorker.kt").read_text()
if "UpdateCountKeys.vaultId(server.id)" not in worker_src3:
    errors.append("background worker must write the shared update count")

# Audit fixes: busy section pages lock visible navigation, maintenance
# reads the shared count, endpoint edits clear health, stale probes
# cannot overwrite fresher counts.
for required in ("var sectionBusy", "backEnabled = !sectionBusy",
                 "enabled = !sectionBusy", "onBusyChange",
                 "sharedUpdates = UpdateCountCodec.decode(",
                 "آخرین شمار مشترک", "آخرین شمار ثبت‌شده",
                 "vault.remove(HealthKeys.latest(profile.id))",
                 "UpdateCountCodec.newer("):
    if required not in main:
        errors.append(f"1.2.1 audit fix missing: {required}")
if "fun newer(" not in health_src2:
    errors.append("shared count must reject stale-probe overwrites")
if "current.host != server.host" not in worker_src3:
    errors.append("worker must re-validate endpoint identity before persisting")

# 1.2.2 screenshot round (2026-12-24): online not clipped, metric
# order, sort chips fit, file rows date-only, graphical catalogs.
for required in ("● آنلاین", "fun CatalogTile", "panelIcon(panel.id)",
                 "tunnelIcon(tunnel.category)", "روی این سرور فعال است",
                 "روی این سرور نصب است", "fileListMeta("):
    if required not in main:
        errors.append(f"1.2.2 screenshot fix missing: {required}")
if "مرتب‌سازی: $label" in main:
    errors.append("sort chips must use short labels so they cannot clip")
if "entry.owner} · ${entry.modeOctal}" in main:
    errors.append("file rows must not show owner uid/mode as pseudo-size")

# 1.3.0 action-first home (approved third mockup 2026-12-24): no orb,
# no pulse, no uptime hero, no health score on home; real pending
# package evidence (security count, download size, top names, reboot)
# from the read-only apt probe, six status tiles, resources summary.
for banned in ("fun LivingCore", "fun CoreNode", "fun ServerPulse",
               "fun LivingStat", "نبض سرور", "healthScore"):
    if banned in main:
        errors.append(f"action-first home must not contain: {banned}")
for required in ("الان این کار رو بکن", "دیدن فهرست آپدیت‌ها", "بعداً",
                 "منابع سرور", "همه‌چیز سبک و عادیه", "فهرست آپدیت‌ها",
                 "امنیتی بودن آپدیت‌ها از سرور مشخص نشد",
                 "حجم بسته‌ها از سرور مشخص نشد",
                 "نام بسته‌ها از سرور گرفته نشد"):
    if required not in main:
        errors.append(f"1.3.0 action-first home missing: {required}")
maint13 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("data class PendingUpdate", "updatePackages",
                 "securityUpdates", "updateDownloadBytes",
                 "apt list --upgradable", "apt-cache show",
                 "update_package=", "failed_services=",
                 "tunnel_units=", "backup_epoch="):
    if required not in maint13:
        errors.append(f"1.3.0 update-detail probe missing: {required}")
for banned in ("apt-get update", "apt-get install", "apt-get upgrade"):
    probe13 = maint13.split("object MaintenanceProbe", 1)[1].split(
        "object MaintenanceRun", 1)[0]
    if banned in probe13:
        errors.append(f"maintenance probe must stay read-only: {banned}")

# 1.3.1 maintenance feedback: prominent running card, live phase/log,
# elapsed, before/after counts and package diff; entry always re-probes
# so a cached count cannot sit beside the fresh home count.
for required in ("در حال انجام:", "لاگ زندهٔ سرور", "آپدیت‌های آماده: قبل",
                 "از فهرست آپدیت خارج شدند", "تازه به فهرست آپدیت اضافه شدند",
                 "if (autoLoad) probe()", "probeNow(password, afterTask = true)",
                 "MaintenanceFeedback.phase(task, log)"):
    if required not in main:
        errors.append(f"1.3.1 maintenance feedback UI missing: {required}")
maint131 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("data class MaintenanceOperationResult", "object MaintenanceFeedback",
                 "fun phase(", "fun result(", "tail -n 160"):
    if required not in maint131:
        errors.append(f"1.3.1 maintenance feedback model missing: {required}")
maint_ui = main.split("private fun MaintenanceSection", 1)[1].split(
    "private fun BackupSection", 1)[0]
if "if (autoLoad && state == null) probe()" in maint_ui:
    errors.append("maintenance entry must always re-probe, not trust cache")

# 1.3.2 phased/kept-back updates: read-only apt simulations separate
# installable, Ubuntu-phased and kept-back packages; full-upgrade is a
# separate explicit-warning action and is blocked when its simulation
# removes packages or when only phased packages remain.
for required in ("آپدیت فعلاً نگه داشته شده", "رفتن به آپدیت همه‌چیز",
                 "الان با آپگرید معمولی نصب می‌شوند",
                 "مرحله‌ای اوبونتو؛ فعلاً نصب نمی‌شوند",
                 "نگه‌داشته‌شده؛ وابستگی تازه می‌خواهند",
                 "چرا مرحله‌ای‌ها می‌مانند؟",
                 "چرا نگه‌داشته‌شده‌ها می‌مانند؟",
                 "هنوز مرحله‌ای مانده‌اند",
                 "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند"):
    if required not in main:
        errors.append(f"1.3.2 phased/kept-back UI missing: {required}")
maint132 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("enum class UpdateDisposition", "FULL_UPGRADE",
                 "apt-get -s -o Debug::NoLocking=true upgrade",
                 "apt-get -s -o Debug::NoLocking=true full-upgrade",
                 "deferred due to phasing", "packages have been kept back",
                 "update_deferred=", "full_removed_package=",
                 "هشدار صریح", "مرحله‌بندی اوبونتو را دور نمی‌زند",
                 "simulation now removes or downgrades packages; refusing",
                 "UPDATE_ALL", "ordinary upgrade stage",
                 "full-upgrade stage skipped"):
    if required not in maint132:
        errors.append(f"1.3.2 phased/kept-back model missing: {required}")
probe132 = maint132.split("object MaintenanceProbe", 1)[1].split(
    "object MaintenanceRun", 1)[0]
for banned in ("apt-get update", "apt-get install", "apt-get -y"):
    if banned in probe132:
        errors.append(f"1.3.2 probe simulation must stay read-only: {banned}")

# Warn-only: signing/keystore.enc is bot-committed on remote main and
# may be absent in a local checkout; that must not fail local gates.
if not (root/"signing/keystore.enc").exists():
    print("warning: signing/keystore.enc absent in this checkout "
          "(present on remote main; CI decrypts it)", file=sys.stderr)

print("\n".join(errors) if errors else "gates OK")
sys.exit(1 if errors else 0)
