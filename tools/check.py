#!/usr/bin/env python3
import pathlib, re, shutil, subprocess, sys, tempfile, textwrap
root = pathlib.Path(__file__).resolve().parent.parent
errors = []
main = (root/"app/src/main/java/com/mrm/server/MainActivity.kt").read_text()

# Screens extracted out of MainActivity in phase F, in extraction order.
EXTRACTED_SCREENS = (
    "app/src/main/java/com/mrm/server/ui/files/FileManagerScreen.kt",
    "app/src/main/java/com/mrm/server/ui/terminal/TerminalScreen.kt",
    "app/src/main/java/com/mrm/server/ui/settings/SettingsScreen.kt",
    "app/src/main/java/com/mrm/server/ui/tunnels/TunnelsScreen.kt",
    "app/src/main/java/com/mrm/server/ui/detail/ServerDetailScreen.kt",
    "app/src/main/java/com/mrm/server/ui/backup/BackupSection.kt",
    "app/src/main/java/com/mrm/server/ui/maintenance/MaintenanceSection.kt",
    "app/src/main/java/com/mrm/server/ui/panels/PanelsScreen.kt",
    "app/src/main/java/com/mrm/server/ui/panels/PasarGuardWizard.kt",
    "app/src/main/java/com/mrm/server/ui/panels/ThreeXUiWizard.kt",
    "app/src/main/java/com/mrm/server/ui/panels/GenericPanelWizard.kt",
    "app/src/main/java/com/mrm/server/ui/tunnels/TunnelWizard.kt",
    "app/src/main/java/com/mrm/server/ui/services/ServicesLogsSection.kt",
    "app/src/main/java/com/mrm/server/ui/security/SecuritySection.kt",
    "app/src/main/java/com/mrm/server/ui/health/HealthSection.kt",
    "app/src/main/java/com/mrm/server/ui/lock/LockScreen.kt",
    "app/src/main/java/com/mrm/server/ui/optimize/OptimizationActions.kt",
    "app/src/main/java/com/mrm/server/ui/optimize/OptimizationOperationCard.kt",
    "app/src/main/java/com/mrm/server/ui/update/UpdateOverviewCard.kt",
    "app/src/main/java/com/mrm/server/ui/update/OperationCardShell.kt",
    "app/src/main/java/com/mrm/server/ui/servers/AddServerScreen.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/UfwRulesMenu.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/FirewallActions.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/Fail2banIgnoreMenu.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/Fail2banBannedMenu.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/SshLoginAlertMenu.kt",
    "app/src/main/java/com/mrm/server/ui/firewall/TelegramAlertMenu.kt",
    "app/src/main/java/com/mrm/server/ui/panels/PanelDetail.kt",
    "app/src/main/java/com/mrm/server/ui/panels/PasarGuardManageActions.kt",
    "app/src/main/java/com/mrm/server/ui/update/UpdateActions.kt",
    "app/src/main/java/com/mrm/server/ui/update/UpdateOperationCard.kt",
    "app/src/main/java/com/mrm/server/ui/update/UpdateConfirmation.kt",
)
extracted_source = "\n".join(
    (root/path).read_text() for path in EXTRACTED_SCREENS if (root/path).exists())
ui_source = main + "\n" + extracted_source

# Phase G: user-facing Persian text lives in res/values/strings.xml. Presence gates
# read it too, so moving a string out of Kotlin is never mistaken for deleting it.
strings_xml = root/"app/src/main/res/values/strings.xml"
strings_source = strings_xml.read_text() if strings_xml.exists() else ""
# Every .kt under ui/ is part of the UI corpus, not only the files that phase F
# extracted: a component file that nobody listed is still on screen, and a text
# gate that cannot see it is a gate that passes by accident.
_ui_files_source = "\n".join(
    (root/path).read_text()
    for path in sorted((root/"app/src/main/java/com/mrm/server/ui").rglob("*.kt")))
ui_source = main + "\n" + extracted_source + "\n" + _ui_files_source + "\n" + strings_source

# "required in ui_source" means: this feature exists somewhere in the UI. The
# screens live in MainActivity plus the extracted files, so a presence gate must
# follow the code instead of pinning it to one file. Ban gates still read `main`
# where the rule is about MainActivity itself.
# Phase F slices functions by "fun NAME(" instead of "private fun NAME(": the
# extracted screens widened a few shared helpers to internal, and the corpus now
# spans several files, so a visibility keyword would be a false requirement.

def ui_function(name):
    match = re.search(rf'^(?:private|internal) fun {re.escape(name)}\b.*?(?=^(?:private|internal) fun |\Z)',
                      ui_source, re.MULTILINE | re.DOTALL)
    return match.group(0) if match else ""

def ui_present(name):
    return bool(ui_function(name))

dash_dir = root/"app/src/main/java/com/mrm/server/ui/dashboard"
dash_src = "".join(f.read_text() for f in sorted(dash_dir.glob("*.kt"))) if dash_dir.exists() else ""

tokens_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"/"MrmTokens.kt").read_text()


def object_body(source, name):
    """Text of `object <name> { ... }` so role names shared by two objects
    (MrmColors.Error vs MrmAppColors.Error) can never shadow each other."""
    start = source.index(f"object {name} {{")
    depth = 0
    for index in range(start, len(source)):
        char = source[index]
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return source[start:index]
    return ""


APP_COLORS = object_body(tokens_src, "MrmAppColors")
ROLE_COLORS = object_body(tokens_src, "MrmColors")
APP_SHAPES = object_body(tokens_src, "MrmAppShapes")


def app_color(name):
    """Resolve a MainActivity palette entry to its 0xFFrrggbb value.

    Phase A moved every literal into MrmTokens (MrmAppColors), so a value is now
    an alias -> token -> MrmColors role chain. Following the chain keeps the
    contrast gates meaningful instead of silently returning None.
    """
    match = re.search(
        rf'(?:private|internal) val {name}\s*=\s*(?:MrmAppColors\.(\w+)|Color\((0xFF[0-9A-Fa-f]{{6}})\))',
        main)
    if not match:
        return None
    if match.group(2):
        return match.group(2)
    token_match = re.search(
        rf'\bval {match.group(1)}\s*=\s*(?:MrmColors\.(\w+)|Color\((0xFF[0-9A-Fa-f]{{6}})\))',
        APP_COLORS)
    if not token_match:
        return None
    if token_match.group(2):
        return token_match.group(2)
    role_match = re.search(
        rf'\bval {token_match.group(1)}\s*=\s*Color\((0xFF[0-9A-Fa-f]{{6}})\)', ROLE_COLORS)
    return role_match.group(1) if role_match else None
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
if "Screen.HOME" not in main or "R.string.dock_tools" not in main:
    errors.append("server-tools destination missing from dock")
dock = ui_source.split("fun HorizontalDock", 1)[1].split("fun SurfaceCard", 1)[0]
dock_labels = re.findall(r'Triple\(Screen\.\w+, Icons\.Default\.\w+, context\.getString\(R\.string\.(\w+)\)\)', dock)
if dock_labels != ["dock_tools", "dock_panels", "dock_tunnels", "dock_files", "dock_more"]:
    errors.append(f"dock must be tools/panels/tunnels/files/more only, got {dock_labels}")
if "Triple(Screen.TERMINAL" in dock:
    errors.append("terminal must stay out of the dock (advanced-only inside home)")
servers_screen = ui_source.split("fun ServersScreen", 1)[1].split("fun EmptyServersCard", 1)[0]
for banned in ("QuickAction", "سرور تازه", "به‌زودی"):
    if banned in servers_screen:
        errors.append(f"servers screen must not contain duplicate/disabled action: {banned}")
if "contentAlignment = Alignment.Center" not in servers_screen:
    errors.append("empty state must be centred instead of leaving a blank lower half")
empty_card = ui_source.split("fun EmptyServersCard", 1)[1].split("fun EmptyServersScreen", 1)[0]
if "height(72.dp)" not in empty_card or "height(104.dp)" in empty_card:
    errors.append("empty-state card must stay compact (72dp icon-tile area)")
if "contentColor = AccentInk" not in empty_card or "Text(context.getString(R.string.servers_add), color = AccentInk" not in empty_card:
    errors.append("add-server button text must be AccentInk on the green accent")
# Add-server form defects fixed 2026-12-21 from the on-phone screenshot:
# no TAP hero eating the screen, a back button, examples, password
# show/hide, proxy fields only when enabled, dock hidden on the form /
# keyboard, and inline per-field validation messages.
add_screen = ui_source.split("fun AddServerScreen", 1)[1].split("fun fieldColors", 1)[0]
if '"TAP"' in add_screen or "height(170.dp)" in add_screen:
    errors.append("add-server TAP hero card must stay removed/compact")
for required in ("BackHandler", 'Icons.Default.ArrowForward', "R.string.common_back",
                 "VisibilityOff", "R.string.password_show", "R.string.password_hide",
                 "validateFields", "isError", "imePadding()",
                 "مثلاً فرانکفورت", "مثلاً server.example.com"):
    if required not in ui_source:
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
detail = ui_function("ServerDetailScreen")
for required in ("fetchStats", "تازه‌سازی آمار", "DashboardResourceBar", "panelLabel"):
    if required not in detail and required not in main and required not in dash_src:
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
    if required not in ui_source:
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
# 1.4.5 task view inside the same drawer: buttons open the task view
# in-sheet with back to the button list; only explicit start requests
# execute, package refresh is direct, installs confirm, and firewall asks.
for required in ("fun openTask", "fun backFromTaskPage", "دیدن روند",
                 "MaintenanceFeedback.progress",
                 "BackHandler(enabled = sheetVisible)"):
    if required not in ui_source:
        errors.append(f"1.4.5 in-drawer task element missing: {required}")
# 1.4.3 unified header: name + online/OS only, no uptime line.
if '"ابزارها"' not in dash_src or "fun DashboardToolsCard" not in dash_src:
    errors.append("1.4.3 unified tools card missing")
if 'DetailRow("کرنل", snap.stats.kernel ?: "بررسی نشده", ltr = true)' not in ui_source:
    errors.append("kernel DetailRow must force LTR")
if "PersianFormat.latency" not in ui_source or "زمان پاسخ SSH (تقریبی)" not in ui_source:
    errors.append("latency must go through isolated PersianFormat helpers")
# Terminal bidi (2026-12-22 screenshots): Persian intro/exit inside the
# LTR output reversed; "df -h /" chip slash jumped left.
for required in ("PersianFormat.exitCode", "زمان روشن بودن", "var notice"):
    if required not in ui_source:
        errors.append(f"terminal bidi fix missing: {required}")
if "[کد خروج:" in main:
    errors.append("exit code must not use neutral brackets inside LTR output")

# Panels stage (2026-12-22): real catalog + PasarGuard wizard, honest
# availability for the rest, admin password never in the install script.
panels_src = (root/"app/src/main/java/com/mrm/server/model/Panels.kt").read_text()
installer_src = (root/"app/src/main/java/com/mrm/server/model/InstallerSources.kt").read_text()
for name in ("PasarGuard", "3x-ui", "S-UI", "Rebecca", "Marzban", "Hiddify", "Remnawave", "Marzneshin", "TX-UI", "Outline", "wg-easy", "NetBird"):
    if name not in panels_src:
        errors.append(f"panel catalog missing: {name}")
for required in ("FULL_INSTALL", "PREVIEW_ONLY", "MANAGE_ONLY",
                 "InstallerSources.PASARGUARD_URL", "download_checked",
                 "nohup", "pasarguard-install.log", "generate-temp-key"):
    if required not in panels_src and required not in ui_source:
        errors.append(f"panels stage missing: {required}")
if "adminPassword" in panels_src.split("fun installScript")[1].split("fun launchSpec")[0]:
    errors.append("admin password must never enter the server install script")
for required in ("PanelsScreen", "PasarGuardWizard", "PanelPrecheckProbe.command",
                 "panel_admin_", "PasarGuardInstall.launchSpec",
                 "PasarGuardInstall.pollCommand", "دستور رسمی نصب"):
    if required not in ui_source:
        errors.append(f"panels UI missing: {required}")
if 'PlaceholderScreen("نصب پنل‌ها"' in main:
    errors.append("panels placeholder must be replaced by the real tab")

panels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/panels"
panels_ui_src = ""
for panels_file in sorted(panels_ui_dir.glob("*.kt")):
    panels_ui_src += panels_file.read_text()
# Panels defects from phone (2026-12-22): tall cards, reversed numbers
# in descriptions, huge command block; installed PasarGuard needs real
# management actions instead of install precheck/command.
if "PersianFormat.mixed(panel.description)" not in ui_source:
    errors.append("panel descriptions must isolate Latin/digit tokens via PersianFormat.mixed")
if "fun mixed" not in fmt:
    errors.append("PersianFormat.mixed missing")
panels_screen = ui_function("PanelsScreen")
if panels_screen.count("PersianFormat.mixed(panel.description)") != 1:
    errors.append("description must render once, only in the expanded accordion body")
if "ExpandMore" not in panels_screen + panels_ui_src or "openPanelId" not in panels_screen:
    errors.append("panels must be a compact one-expanded accordion with chevrons")
if "showCommand" not in ui_source or "heightIn(max = 110.dp)" not in ui_source:
    errors.append("official command block must stay collapsed and height-capped")
for required in ("PasarGuardManageActions", "PasarGuardAction.entries.chunked(2)",
                 "PasarGuardManage.launchSpec", "PasarGuardManage.pollCommand",
                 "needsConfirmation", "AlertDialog"):
    if required not in ui_source:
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
    if required not in ui_source:
        errors.append(f"3x-ui wizard / bidi alignment missing: {required}")
for required in ("object ThreeXUiInstall", "XUI_NONINTERACTIVE=1",
                 "InstallerSources.THREE_X_UI_URL", "download_checked",
                 "x-ui setting", "trap finish EXIT", "chmod 600"):
    if required not in panels_src and required not in ui_source:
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
for required in ("MrmAppColors.Background", "MrmAppColors.Surface", "MrmAppColors.CardBorder",
                 "MrmAppColors.Accent", "AccentInk", "SurfaceCard", "chipColors()"):
    if required not in ui_source:
        errors.append(f"redesign token/component missing: {required}")

# All-panels stage (2026-12-22): every catalog panel has a full wizard.
for required in ("object GenericPanelInstall", "GenericPanelWizard",
                 "panel_admin_${panel.id}_", "run_until_healthy",
                 "InstallerSources.S_UI_URL", "InstallerSources.REBECCA_URL",
                 "InstallerSources.HIDDIFY_INSTALLER_URL", "InstallerSources.HIDDIFY_UTILS_URL",
                 "InstallerSources.REMNAWAVE_COMPOSE_URL", "InstallerSources.MARZNESHIN_URL",
                 "InstallerSources.TX_UI_URL", "InstallerSources.OUTLINE_URL",
                 "ghcr.io/wg-easy/wg-easy:15.5.0", "InstallerSources.NETBIRD_URL"):
    if required not in panels_src and required not in ui_source:
        errors.append(f"all-panels wizard missing: {required}")
generic = panels_src.split("object GenericPanelInstall")[1].split("object PasarGuardManage")[0]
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
    if required not in ui_source:
        errors.append(f"tunnels UI missing: {required}")
if 'PlaceholderScreen("تانل‌ها"' in main:
    errors.append("tunnels placeholder must be replaced by the real tab")
for required in ("fatedier/frp/releases/download/v0.72.1", "frp_sha256_checksums.txt",
                 "AminMGMT/BackPack/releases/download/v2.1.0",
                 "InstallerSources.KARIZ_URL", "InstallerSources.KARIZ_SHA256",
                 "InstallerSources.BACKHAUL_AMD64_URL", "InstallerSources.RATHOLE_AMD64_ASSET",
                 "InstallerSources.GOST_AMD64_URL", "InstallerSources.CHISEL_AMD64_URL",
                 "InstallerSources.WSTUNNEL_AMD64_URL", "InstallerSources.BORE_AMD64_URL",
                 "ppa:amnezia/ppa", "--version v2.14.1",
                 "InstallerSources.SING_BOX_AMD64_URL", "InstallerSources.XRAY_AMD64_URL",
                 "InstallerSources.CLOUDFLARE_AMD64_URL", "InstallerSources.CLOUDFLARE_ARM64_URL",
                 "InstallerSources.NEBULA_AMD64_URL",
                 "web_port = 0", "--restrict-to", "trap finish EXIT",
                 "/usr/local/lib/mrm-tunnels/", "mrm-tunnel-"):
    if required not in tunnel_install_src:
        errors.append(f"tunnel install missing: {required}")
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
                 "نگهداری سرور", "بررسی وضعیت سرور"):
    if required not in ui_source:
        errors.append(f"maintenance UI missing: {required}")
for banned in ("PasswordAuthentication no", "PermitRootLogin no",
               "docker system prune -a", "--volumes", "dist-upgrade"):
    if banned in maint_src:
        errors.append(f"maintenance safety rule broken: {banned}")
if maint_src.index("ufw allow $effectiveSshPort/tcp") > maint_src.index("ufw --force enable"):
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
    if required not in ui_source:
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
    if required not in ui_source:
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
if "۱۵ دقیقه" not in ui_source or "مدیریت باتری سامسونگ" not in ui_source:
    errors.append("honest Android background limits must be stated in settings")


# Phone defect 2026-12-22: terminal tab showed the empty «add first
# server» card titled «سرورها» while tunnels/settings still showed the
# saved server. Root cause: selection started null and only the terminal
# required it. Selection must resolve to a persisted server, and the
# empty-state title must match the tapped tab.
for required in ("servers.resolveSelected(savedSelectedId)",
                 "updated.resolveSelected(selected?.id)",
                 "EmptyServersScreen(context.getString(R.string.nav_terminal))",
                 "title: String? = null"):
    if required not in ui_source:
        errors.append(f"selection/terminal empty-state fix missing: {required}")
if "mutableStateOf<ServerProfile?>(null)" in main:
    errors.append("selection must not start null when servers are persisted")


# Security stage (0.9.0): TOFU host-key pinning, app lock, FLAG_SECURE.
ssh_src = (root/"app/src/main/java/com/mrm/server/ssh/SshClient.kt").read_text()
if 'StrictHostKeyChecking", "no"' in ssh_src:
    errors.append("blind host-key trust must stay removed")
for required in ('StrictHostKeyChecking", "yes"', "HostKeyRepository",
                 "HostKeyVerdict.CHANGED", "HostKeyChangedException",
                 "HostKeyPins.current()", "pinStore.lookup", "pinStore.commit"):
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
    if required not in ui_source:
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
                 "grep -v 'mrm-backup-upload-'", "--same-owner", "--same-permissions",
                 "--same-permissions", "unsafe entry type",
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
if ssh_src2.index("session.connect(15_000)") > ssh_src2.index("pinStore.commit("):
    errors.append("TOFU pin must commit only after successful auth")
for required in ("learner: (String, String, String?) -> Boolean", "if (!saved)",
                 "HostKeyPinStorageException", "pin != null && pin.isBlank()",
                 "runCatching { session.disconnect() }"):
    if required not in ssh_src2:
        errors.append(f"SSH pin storage fail-closed missing: {required}")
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
                 "MrmAppColors.TextQuiet", "val TermBg = MrmAppColors.TerminalBackground",
                 'DetailRow(stringResource(R.string.settings_version), versionName, ltr = true)',
                 "TunnelSetup.needsRemotePort(tunnel, role)"):
    if required not in ui_source:
        errors.append(f"UI hardening missing: {required}")
if ".random()" in main:
    errors.append("secret path/port generation must use SecureRandom")
# No while(true) loops: install polling stays bounded
# (pollBounded) and the drawer writes no manual gesture loop.
if "while (true)" in main or "awaitFirstDown" in main:
    errors.append("install polling must be bounded (pollBounded)")
if app_color("TermBg") != "0xFF04070F":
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
    if required not in ui_source:
        errors.append(f"UI must launch via execWithStdin: {required}")
if "versionCode=90" not in gradle or 'versionName="1.4.59"' not in gradle:
    errors.append("1.4.59 version (versionCode 90, versionName 1.4.59) missing")
# 1.4.58: Fail2banIgnoreMenu must not dereference nullable
# MaintenanceState after isNullOrEmpty() on a safe-call chain
# (no smart cast) — that broke compilation at MainActivity:3785.
if "state?.mrmFail2banIgnoreIps.isNullOrEmpty()" in main:
    errors.append("1.4.58 nullable state deref after isNullOrEmpty returned")
if "val ignoreIps = state?.mrmFail2banIgnoreIps.orEmpty()" not in ui_source:
    errors.append("1.4.58 ignoreIps local missing")
# 1.4.57: the single-quote Char literal in ipList must stay
# '\'' — the doubled-backslash form broke compilation at
# Maintenance.kt:2703 and cascaded to 2711 and EOF (6513).
if r"'\\''" in maint_src:
    errors.append("1.4.57 invalid single-quote Char literal returned")
if r"'\''" not in maint_src:
    errors.append("1.4.57 single-quote Char literal missing")
# 1.4.55: MSS clamp apply script must stay readable in the
# generated script (heredoc), not hidden as base64 — the
# stage-2 test asserts the literal --clamp-mss-to-pmtu rule.
if "encodeToString(mssApplyScript" in model_src:
    errors.append("1.4.55 MSS apply script hidden as base64 again")
if "cat > /usr/local/lib/mrm/mss-clamp.sh <<'MRM_MSS_EOF'" not in model_src:
    errors.append("1.4.55 MSS heredoc missing")
# 1.4.56: firewall stage 1 — unified flat rows like optimize,
# UFW rule manager with SSH/panel guard, Fail2Ban recidive +
# banned/unban/ignoreip, SSH rate limit and successful-login
# Telegram alert. Docker UFW bypass closing and IP whitelisting
# are deliberately not built in this stage.
for required in ("fun FirewallActions(", "fun UfwRulesMenu(",
                 "fun Fail2banBannedMenu(",
                 "fun Fail2banIgnoreMenu(",
                 "fun SshLoginAlertMenu(",
                 "قانون‌های فایروال، مسدودی ورود و هشدار SSH",
                 "مدیر قانون‌های UFW", "IPهای مسدود", "معافیت IP خودت",
                 "هشدار تلگرام ورود موفق SSH", "بررسی دوباره وضعیت"):
    if required not in ui_source:
        errors.append(f"1.4.56 firewall page element missing: {required}")
for required in ("UFW_RULE_ALLOW", "UFW_RULE_DENY", "UFW_RULE_DELETE",
                 "SSH_RATE_LIMIT", "FAIL2BAN_RECIDIVE", "FAIL2BAN_UNBAN",
                 "FAIL2BAN_IGNORE_IP", "SSH_LOGIN_ALERT",
                 "protectedFirewallPorts", "ufw insert 1 limit",
                 "mrm-recidive.local", "mrm-ignore.local",
                 "ssh-login-alert.sh", "Accepted (password|publickey",
                 "isFirewallTask", "needsFirewallConfirmation"):
    if required not in model_src:
        errors.append(f"1.4.56 firewall model element missing: {required}")
for banned in ("DOCKER-USER", "ufw-docker", "allow from"):
    if banned in model_src:
        errors.append(f"1.4.56 stage-2 firewall feature built early: {banned}")
firewall_src = ui_source.split("fun FirewallActions(", 1)[1].split(
    "fun TelegramAlertMenu(", 1)[0]
if "SheetTaskButton" in firewall_src:
    errors.append("1.4.56 giant firewall task button returned")
firewall_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", firewall_src)}
if firewall_sizes and min(firewall_sizes) < 12:
    errors.append(f"1.4.56 firewall font under 12sp: {sorted(firewall_sizes)}")
# 1.4.38: update drawer per phone screenshots — the package
# list is not shown in the drawer, operations run in workflow
# order (آپدیت first, then آپگرید), and the difference between
# ordinary and full upgrade is spelled out in the subtitles
# and confirmation. Operations/logic untouched.
drawer_1438 = ui_function("UpdateActions")
if drawer_1438.index('title = "آپدیت"') > drawer_1438.index('title = "آپگرید بسته‌ها"'):
    errors.append("1.4.38 آپدیت must come before آپگرید in the drawer")
for required in ("قدم اول؛ فقط فهرست بسته‌ها تازه می‌شود",
                 "قدم دوم؛ نسخه‌های تازهٔ بسته‌های آماده نصب می‌شود",
                 "مثل آپگرید معمولی، ولی وابستگی تازه هم نصب می‌کند",
                 "فرقش با آپگرید معمولی",
                 "آن کار آپگرید کامل است"):
    if required not in ui_source:
        errors.append(f"1.4.38 upgrade-difference wording missing: {required}")
# 1.4.37: creative log view (mockup 3) — progress radar + CI
# pipeline + live stats from the real log only; unknown stays
# null/«—», raw log folded, >=12sp, operations/SSH untouched.
radar_src = (root/"app/src/main/java/com/mrm/server/ui/update"
             /"UpdateRadar.kt").read_text()
for required in ("fun UpdateRadarCard(", "رادار پیشرفت",
                 "مرحله‌ها", "منبع پاسخ‌داده", "دریافت‌شده",
                 "پیشرفت تقریبی", "درصد معلوم نیست"):
    if required not in radar_src:
        errors.append(f"1.4.37 radar element missing: {required}")
radar_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", radar_src)}
if not radar_sizes or min(radar_sizes) < 12:
    errors.append(f"1.4.37 radar font under 12sp: {sorted(radar_sizes)}")
for required in ("fun radar(task: MaintenanceTask", "sourceCount",
                 "fetchedLabel", "RadarStageState"):
    if required not in model_src:
        errors.append(f"1.4.37 radar parser missing: {required}")
for required in ("UpdateRadarCard(", 'Text("خروجی دستور"'):
    if required not in ui_source:
        errors.append(f"1.4.37 main wiring missing: {required}")
# 1.4.39: three radar defects from the phone — plain «مرحله‌ها»
# title, task-ordered stages from the real log revealed one by
# one (apt update finishes between log polls, so one snapshot
# carries every stage), and result wording that remaining
# packages are not installed yet and need آپگرید.
if "خط لوله" in radar_src or "خط لوله" in main:
    errors.append("1.4.39 pipeline wording back")
for required in ("delay(380)", "animateFloatAsState", "shownStages"):
    if required not in radar_src:
        errors.append(f"1.4.39 gradual stage reveal missing: {required}")
for required in ('listOf("شروع", "مخزن‌ها", "دریافت", "خواندن", "پایان")',
                 'listOf("شروع", "بررسی", "دریافت", "نصب", "پایان")',
                 "stillPending"):
    if required not in model_src:
        errors.append(f"1.4.39 stage order missing: {required}")
for required in ("بسته هنوز نصب نشده‌اند",
                 "آپدیت فقط فهرست را تازه کرد",
                 "برای نصبشان «آپگرید» را بزن",
                 "key(task, startedAt)"):
    if required not in ui_source:
        errors.append(f"1.4.39 result wording missing: {required}")
if "آپدیت در فهرست است" in main or "آپدیت هنوز در فهرست است" in main:
    errors.append("1.4.39 confusing list wording back")
# 1.4.40: raw-log mockup 1 — live terminal over the untouched
# log: line numbers, live badge, Hit/Get/size syntax colours,
# important-line highlight, auto-scroll + jump to end, copy and
# search; no font under 12sp, operations untouched.
rawlog_src = (root/"app/src/main/java/com/mrm/server/ui/update"
              /"RawLogTerminal.kt").read_text()
for required in ("fun RawLogTerminal(", "زنده", "پرش به آخر",
                 "اسکرول خودکار", "کپی لاگ", "جستجو در لاگ",
                 "hitPattern", "getPattern", "sizePattern",
                 "animateScrollToItem", "clipboard.setText(AnnotatedString(log))"):
    if required not in rawlog_src:
        errors.append(f"1.4.40 raw-log terminal element missing: {required}")
rawlog_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", rawlog_src)}
if not rawlog_sizes or min(rawlog_sizes) < 12:
    errors.append(f"1.4.40 raw-log font under 12sp: {sorted(rawlog_sizes)}")
if "command = logCommand" not in ui_source:
    errors.append("1.4.40 raw-log terminal wiring missing")
# 1.4.45: unified update page from the approved mockup — one
# row language (72dp rows, 44dp icon tiles, dashboard type scale, 18dp
# radius), the running operation inside the status card, and
# apt mirror + Ayeneh as one «میرور» menu with two sections.
# No text under 12sp anywhere on the page.
# Concept-1 redesign (2026-12-29): «آپدیت و آپگرید» operations are
# flat dashboard-style rows (bare icon, hairline dividers) under a
# slim radius-14 status strip — big 18dp/72dp/44dp cards must not return.
upd_row_seg = ui_source.split("fun UpdateUnifiedRow(", 1)[1].split(
    "fun InfoBadge(", 1)[0]
if "heightIn(min = 56.dp)" not in upd_row_seg or "Modifier.size(22.dp)" not in upd_row_seg:
    errors.append("update row must stay a flat 56dp row with a bare 22dp icon")
if "RoundedCornerShape(18.dp)" in upd_row_seg or "Modifier.size(44.dp)" in upd_row_seg or "containerColor" in upd_row_seg:
    errors.append("update row must not regress to a big card (18dp radius / 44dp tile)")
upd_overview_seg = (root/"app/src/main/java/com/mrm/server/ui/update/UpdateOverviewCard.kt").read_text()
if "RoundedCornerShape(14.dp)" not in upd_overview_seg or "fontSize = 20.sp" in upd_overview_seg:
    errors.append("update overview must stay a slim radius-14 strip (dashboard scale)")
if "chipCount" not in upd_overview_seg:
    errors.append("update overview count chip missing (Concept-1 status strip)")
upd_details_seg = ui_source.split("fun UpdateDetailsCard(", 1)[1].split(
    "fun UpdateHistoryCard(", 1)[0]
if "RoundedCornerShape(18.dp)" in upd_details_seg:
    errors.append("update details must stay flat (no 18dp card chrome)")
if "else -> Accent" not in upd_row_seg or "else -> Muted" in upd_row_seg:
    errors.append("update row icons must use the Accent tint like dashboard tools")
confirm_seg = ui_function("MirrorConfirmation")
if "RoundedCornerShape(18.dp)" in confirm_seg:
    errors.append("update confirmation cards must stay radius 14 (no 18dp regression)")
radar_text = (root / "app/src/main/java/com/mrm/server/ui/update/UpdateRadar.kt").read_text(encoding="utf-8")
if "PersianFormat.isolate(suite)" in radar_text:
    errors.append("radar suite labels were removed at user request (crowded the dial)")
if "PersianFormat.digits(elapsedLabel)" not in radar_text:
    errors.append("radar elapsed stat must use Persian digits")
if "PersianFormat.percent" not in radar_text:
    errors.append("radar center percent must stay PersianFormat.percent (Persian digits)")
if "height(144.dp)" not in radar_text or "176.dp" in radar_text:
    errors.append("radar dial must stay compact (144dp, user feedback)")
term_text = (root / "app/src/main/java/com/mrm/server/ui/update" / "RawLogTerminal.kt").read_text(encoding="utf-8")
if "0xFFFF5F57" in term_text or "0xFFFEBC2E" in term_text:
    errors.append("terminal traffic-light dots must stay removed")
if "heightIn(min = 40.dp)" not in term_text or "heightIn(min = 44.dp)" in term_text or "heightIn(min = 48.dp)" in term_text:
    errors.append("terminal controls must stay compact (40dp, user feedback)")
if "NestedScrollConnection" not in term_text or "DragInteraction.Start" not in term_text or "firstVisibleItemIndex" not in term_text or "!listState.canScrollForward" not in term_text or "PointerEventPass.Initial" in term_text:
    errors.append("log scroll must stay isolated from the page scroller")
if ".border(1.dp, MrmAppColors.WarningLine, RoundedCornerShape(14.dp)).padding(12.dp)" not in ui_source:
    errors.append("update confirmation must match the operation shell chrome")
if "enabled = !nothingToInstall" in main:
    errors.append("upgrade row must never dead-tap (no disabled row)")
if "enabled = state?.aptMirror != null" in main or "enabled = state?.ayenehInstalled != null" in main:
    errors.append("mirror actions must never dead-tap")
if "بررسی دوباره وضعیت بسته‌ها" in main:
    errors.append("recheck row was removed at user request (chevron/noise)")
if "focusTask != null || confirm != null || operationTask != null" not in ui_source:
    errors.append("maintenance system-back stepping missing")
shell_seg = ui_function("OperationCardShell")
if ".background(LivingRaised)" not in shell_seg or "Modifier.size(42.dp)" in shell_seg:
    errors.append("operation shell must keep its card border (no icon tile)")
if "clip(MrmShapes.Card).background(MrmColors.Surface)" not in radar_text or "clip(MrmShapes.Card).background(MrmColors.ElevatedSurface)" not in radar_text:
    errors.append("radar card must keep its card border")
update_1445 = ui_function("UpdateActions")
update_area = "".join(ui_function(n) for n in
                      ("UpdateActions", "MirrorMenu", "UpdateUnavailableCard"))
if update_area.count("title = context.getString(R.string.mirror_title)") != 1:
    errors.append("1.4.45: mirror must be exactly one menu row")
update_sizes_1445 = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", update_1445)}
if not update_sizes_1445 or min(update_sizes_1445) < 12:
    errors.append(f"1.4.45 update page font under 12sp: {sorted(update_sizes_1445)}")
# 1.4.46: mirror facts are not buttons — no chevron on status rows,
# framed value, uniform dividers; details/history outside «عملیات».
mirror_status_seg = ui_source.split("fun MirrorStatusRow(", 1)[1].split(
    "fun MirrorConfirmation(", 1)[0]
if "ChevronLeft" in mirror_status_seg or "clickable" in mirror_status_seg:
    errors.append("1.4.46: mirror status row must have no chevron/tap (only «!» help)")
if ".background(Raised).border(1.dp, LineSoft, RoundedCornerShape(10.dp))" not in mirror_status_seg:
    errors.append("1.4.46: mirror status value must sit in a framed inset box")
if "جزئیات و سابقه" not in update_1445:
    errors.append("1.4.46: details/history must be a separate section from operations")
# 1.4.47: current apt mirror and Ayeneh status live inside their
# action rows as subtitles; the separate fact rows and the long
# Ayeneh name are gone, the «!» help badge stays.
mirror_menu_seg = ui_source.split("fun MirrorMenu(", 1)[1].split(
    "fun MirrorStatusRow(", 1)[0]
if 'title = "میرور فعلی apt"' in mirror_menu_seg or \
        "آینه برای pip" in mirror_menu_seg:
    errors.append("1.4.47: separate mirror/Ayeneh fact rows are back")
for required in ("R.string.mirror_current", "R.string.mirror_ayeneh_prefix",
                 "PersianFormat.latinPhrase(it)", "info = "):
    if required not in mirror_menu_seg:
        errors.append(f"1.4.47 mirror subtitle/help missing: {required}")
if "آینه برای pip و npm و Gradle و Maven" in main or \
        "آینه برای pip و npm و Gradle و Maven" in model_src:
    errors.append("1.4.47: long Ayeneh name is back")
# 1.4.48: no chevron on the mirror-speed / Ayeneh action rows;
# the «!» help badge is much smaller and sits beside the title.
if mirror_menu_seg.count("showChevron = false") != 2:
    errors.append("1.4.48: exactly the two mirror action rows must hide the chevron")
if "showChevron: Boolean = true" not in upd_row_seg or \
        "if (showChevron)" not in upd_row_seg:
    errors.append("1.4.48: update row chevron must be opt-out, default on")
info_badge_seg = ui_source.split("fun InfoBadge(", 1)[1].split(
    "fun MirrorMenu(", 1)[0]
if "Modifier.size(24.dp)" not in info_badge_seg or \
        "Modifier.size(14.dp)" not in info_badge_seg or \
        "Modifier.size(48.dp)" in info_badge_seg or \
        "Modifier.size(22.dp)" in info_badge_seg:
    errors.append("1.4.48: «!» help badge must stay compact (24dp target, 14dp ring)")
if upd_row_seg.index("InfoBadge(") > upd_row_seg.index("if (subtitle.isNotEmpty())"):
    errors.append("1.4.48: «!» help badge must sit beside the title, above the subtitle")
# 1.4.49: optimize page in the update page's flat row language —
# status said once inside its action row, no half-empty status
# cards, no orange primary block, small «!» help beside titles,
# good status green, real server clock, recheck always present,
# all-tools row at the bottom. No text under 12sp on the page.
opt_seg_1449 = ui_function("OptimizationActions")
# The optimize page owns its menus even when they are separate functions (and, since
# phase F, separate files), so presence and ban gates read the whole area.
optimize_area = "".join(ui_function(n) for n in
                        ("OptimizationActions", "DnsMenu", "TelegramAlertMenu", "QdiscMenu"))
for required in ("UpdateUnifiedRow(", "SuccessGreen", "info = ",
                 "PersianFormat.serverClock", "ساعت سرور",
                 "بررسی دوباره وضعیت", "operationTask"):
    if required not in optimize_area:
        errors.append(f"1.4.49 unified optimize element missing: {required}")
if opt_seg_1449.count("UpdateUnifiedRow(") < 3:
    errors.append("1.4.49: optimize actions must be unified rows")
if opt_seg_1449.count("info = ") < 6:
    errors.append("1.4.49/1.4.52: every optimize row must carry «!» help")
# 1.4.52: optimize stage 1 — DNS switcher (Shecan/403/Electro/
# Radar/Bogzar/Cloudflare/Google/Quad9/custom, speed test,
# restore), VPN network profile, nofile ceiling, zram. Real
# status in each row, every change reversible, same flat rows.
for required in ("DnsMenu(", "R.string.opt_dns_row_title", "R.string.opt_dns_speed_title",
                 "R.string.opt_dns_restore_title", "R.string.opt_dns_custom_label",
                 "MaintenanceTask.NET_PROFILE", "MaintenanceTask.NOFILE_LIMIT",
                 "MaintenanceTask.ZRAM"):
    if required not in optimize_area:
        errors.append(f"1.4.52 optimize stage-1 element missing: {required}")
for required in ("object DnsProviders", "178.22.122.100", "10.202.10.202",
                 "78.157.42.100", "10.202.10.10", "185.55.226.26",
                 "1.1.1.1", "8.8.8.8", "9.9.9.9", "dns-original",
                 "dns test failed; rolling back", "dns speed test complete",
                 "99-mrm-netprofile.conf", "67108864",
                 "99-mrm-nofile.conf", "1048576", "mrm-zram.service",
                 "swapon -p 100", "dns_servers=", "zram_active=",
                 "mrm_netprofile=", "mrm_nofile=", "mrm_zram="):
    if required not in model_src:
        errors.append(f"1.4.52 optimize stage-1 model element missing: {required}")
# 1.4.53: three red MaintenanceTest fixes — the DNS speed test is
# not exempt from the elevation blocker (its detached script
# self-elevates), DNS script generation fails closed instead of
# throwing on an empty custom address, no recursive delete on an
# absolute path, and the speed script names every resolver it
# measures exactly as its log lines start.
for banned in ("if (this == DNS_SPEED_TEST) return null",
               'require(servers.isNotEmpty())',
               "rm -rf /var/backups/mrm/dns-original"):
    if banned in model_src:
        errors.append(f"1.4.53 red-test cause is back: {banned}")
for required in ("dns speed shecan 178.22.122.100",
                 "dns speed quad9 9.9.9.9",
                 "no DNS servers configured"):
    if required not in model_src:
        errors.append(f"1.4.53 fix element missing: {required}")
# 1.4.54: optimize stage 2 complete, no XanMod — health report,
# disk analysis + deep cleanup with preview, Docker log cap,
# conntrack, monitoring + vnStat, Telegram alerts with test and
# anti-spam, earlyoom + swappiness, network diagnostics, RPS,
# MSS clamp and fq_codel/CAKE choice. Real status in each row,
# every change reversible, token only via stdin.
for required in ("OptimizeSection(", "سلامت و دیسک", "پایش و هشدار",
                 "حافظه و اتصال", "شبکهٔ پیشرفته",
                 "MaintenanceTask.SERVER_HEALTH_REPORT",
                 "MaintenanceTask.DISK_ANALYSIS",
                 "MaintenanceTask.DEEP_CLEANUP",
                 "MaintenanceTask.DOCKER_LOG_LIMIT",
                 "MaintenanceTask.CONNTRACK",
                 "MaintenanceTask.MONITORING",
                 "TelegramAlertMenu(", "MaintenanceTask.EARLYOOM",
                 "MaintenanceTask.NETWORK_DIAGNOSTICS",
                 "MaintenanceTask.RPS", "MaintenanceTask.MSS_CLAMP",
                 "QdiscMenu(", "توکن ربات تلگرام", "فرستادن پیام تست"):
    if required not in optimize_area:
        errors.append(f"1.4.54 optimize stage-2 element missing: {required}")
for required in ("health report complete", "disk-preview.env",
                 "deep cleanup complete", "docker log cap enabled",
                 "max-size", "conntrack ceiling enabled",
                 "mrm-monitor.timer", "vnstat", "telegram-alert.sh",
                 "21600", "earlyoom enabled", "vm.swappiness",
                 "network diagnostics complete", "mrm-rps.service",
                 "MRM_MSS", "qdisc enabled", "fq_codel", "cake",
                 "object TelegramAlertConfig", "consumeStdin",
                 "exclusiveStdinSecretFile(",
                 "cert_nearest_days=", "oom_kills_7d=",
                 "disk_preview_total_kb=", "conntrack_max=",
                 "traffic_month_bytes=", "mrm_telegram=",
                 "earlyoom_active=", "default_interface=",
                 "rps_mask=", "mrm_mss=", "qdisc_kind="):
    if required not in model_src:
        errors.append(f"1.4.54 optimize stage-2 model element missing: {required}")
for banned in ("XanMod", "xanmod", "docker system prune --volumes",
               "volume prune"):
    if banned in optimize_area:
        errors.append(f"1.4.54 banned optimize element back: {banned}")
if "primary =" in optimize_area or "UpdateActionButton(" in optimize_area:
    errors.append("1.4.49: orange primary optimization button is back")
opt_sizes_1449 = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", opt_seg_1449)}
if not opt_sizes_1449 or min(opt_sizes_1449) < 12:
    errors.append(f"1.4.49 optimize page font under 12sp: {sorted(opt_sizes_1449)}")
maint_src_1449 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("serverClockEpochSeconds", "server_epoch=", "date +%s"):
    if required not in maint_src_1449:
        errors.append(f"1.4.49 server clock probe missing: {required}")
fmt_src_1449 = (root/"app/src/main/java/com/mrm/server/model/PersianFormat.kt").read_text()
if "fun serverClock" not in fmt_src_1449:
    errors.append("1.4.49 server clock formatter missing")
# 1.4.50: maintenance page in the same flat categorized row
# language; no duplicate all-tools button, no repeated update /
# mirror / BBR / time / firewall tiles, no fake red warnings,
# journal size and mirror address render whole, help opens only
# on tap, distinct icons, server-clock timezone explained.
if "همهٔ ابزارهای نگهداری سرور" in main or "onAllTools" in main:
    errors.append("1.4.50: duplicate all-tools button is back")
if "کارهای گرافیکی سرور" in main:
    errors.append("1.4.50: old maintenance page title is back")
maint_seg_1450 = ui_function("MaintenanceSection")
for required in ('"امنیت"', '"پاک‌سازی و فضا"', '"سیستم"',
                 "MaintenanceTask.SSH_HARDEN", "MaintenanceTask.UNATTENDED",
                 "MaintenanceTask.CLEANUP", "MaintenanceTask.JOURNAL",
                 "MaintenanceTask.DOCKER_CLEANUP", "MaintenanceTask.SWAP",
                 "MaintenanceTask.REBOOT", "بررسی دوباره وضعیت",
                 "info = task.description"):
    if required not in maint_seg_1450:
        errors.append(f"1.4.50 maintenance element missing: {required}")
for banned in ("chunked(2)", "MaintenanceTask.entries",
               '"فهرست آپدیت‌ها"', "color = if (blocker != null) Danger"):
    if banned in maint_seg_1450:
        errors.append(f"1.4.50 maintenance duplicate/red tile back: {banned}")
maint_sizes_1450 = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", maint_seg_1450)}
if maint_sizes_1450 and min(maint_sizes_1450) < 12:
    errors.append(f"1.4.50 maintenance font under 12sp: {sorted(maint_sizes_1450)}")
if main.count("rememberSaveable(title) { mutableStateOf(false) }") != 2:
    errors.append("1.4.50: «!» help must start closed per row title")
for required in ("Icons.Default.CompareArrows", "Icons.Default.TravelExplore",
                 "Icons.Default.Memory", "Icons.Default.RocketLaunch",
                 "Icons.Default.SettingsBackupRestore",
                 "PersianFormat.timezoneDifferenceNote"):
    if required not in ui_source:
        errors.append(f"1.4.50 distinct icon / timezone note missing: {required}")
fmt_src_1450 = (root/"app/src/main/java/com/mrm/server/model/PersianFormat.kt").read_text()
for required in ("fun journalUsageLabel", "fun timezoneDifferenceNote"):
    if required not in fmt_src_1450:
        errors.append(f"1.4.50 formatter missing: {required}")
if "PersianFormat.journalUsageLabel" not in maint_src_1449:
    errors.append("1.4.50: journal size must use the Persian formatter")
if "PersianFormat.latinPhrase(it)" not in maint_src_1449:
    errors.append("1.4.50: apt mirror address must render as one Latin phrase")
# 1.4.35: screenshot defects — percent beside its label on the
# same RTL side the bar fills from, cores/load on the CPU row in
# the same detail slot as RAM/disk, compact one-line health
# subtitle with integrated date+time, per-tool checking labels
# instead of five identical ones, quieter kernel line, soft
# orange tool icons. Navy/orange kept, operations untouched.
for required in ("DashboardResourceBar(\"پردازنده\", cpuPercent, cpuDetail)",
                 "iconTint = MrmColors.Primary.copy(alpha = 0.82f)"):
    if required not in dash_src:
        errors.append(f"1.4.35 dashboard element missing: {required}")
bar_src_1435 = dash_src.split("fun DashboardResourceBar", 1)[1].split(
    "fun DashboardResourcesCard", 1)[0]
if bar_src_1435.index("PersianFormat.percent(percent)") > bar_src_1435.index(
        "PersianFormat.mixed(detail)"):
    errors.append("1.4.35 percent must sit beside the label, before detail")
for required in ("fun checkingStatus(specific: String)",
                 'checkingStatus("شمارش آپدیت‌ها…")',
                 'checkingStatus("بررسی BBR و ساعت…")',
                 'checkingStatus("بررسی فایروال و Fail2Ban…")',
                 'checkingStatus("بررسی سرویس‌ها…")',
                 'checkingStatus("بررسی بکاپ‌ها…")',
                 "fun compactCheckedAt(epochSeconds: Long)",
                 "بررسی قدیمی $whenLabel"):
    if required not in ui_source:
        errors.append(f"1.4.35 main element missing: {required}")
tokens_1435 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
               /"MrmTokens.kt").read_text()
if "val QuietText = Color(0xFF93A5C4)" not in tokens_1435:
    errors.append("1.4.35 QuietText token missing")
# 1.4.34: dashboard font weight/size only — four clear levels:
# uptime 20sp Bold alone, server name 15sp SemiBold, section
# titles/percents 13sp SemiBold, stat values/meter labels/tool
# titles 13sp Medium, everything else 12sp Normal, >=12sp.
dash_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src)}
if dash_sizes != {12.0, 13.0, 15.0, 20.0}:
    errors.append(f"1.4.34 dashboard font sizes must be 12/13/15/20 only: {sorted(dash_sizes)}")
if dash_src.count("FontWeight.Bold") != 1:
    errors.append("1.4.34 only the uptime may be Bold on the dashboard")
if dash_src.count("FontWeight.Medium") != 2:
    errors.append("1.4.34 stat values and meter labels must be Medium")
for required in ("Type scale (1.4.34)", "fontSize = 20.sp",
                 "fontSize = 15.sp", "fontSize = 13.sp"):
    if required not in dash_src:
        errors.append(f"1.4.34 type element missing: {required}")
row_src_1433 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("if (compact) 13.sp else 15.sp",
                 "if (compact) 18.sp else 22.sp",
                 "if (compact) FontWeight.Medium else FontWeight.Bold",
                 "tint = MrmColors.SecondaryText"):
    if required not in row_src_1433:
        errors.append(f"1.4.33 compact tool-row element missing: {required}")
# 1.4.32 stage 1: three ugly vertical resource blocks replaced by
# slim horizontal snapshot meters (label/detail/percent over a 6dp
# track, real measured data only, unknown stays empty).
# Stage 2: one dashboard type hierarchy (16 Bold name, 20 Bold hero,
# 13 SemiBold section/stat/meter labels, 14 Bold percent, 12 Normal
# secondary at full strength, compact tool titles SemiBold), >=12sp.
for required in ("height(6.dp)", "RoundedCornerShape(3.dp)",
                 "Alignment.CenterStart", "fontSize = 13.sp",
                 "height(6.dp)"):
    if required not in dash_src:
        errors.append(f"1.4.32 meter/type element missing: {required}")
for banned in ("height(92.dp)", "width(28.dp)",
               "SecondaryText.copy(alpha = 0.72f)",
               "SecondaryText.copy(alpha = 0.82f)"):
    if banned in dash_src:
        errors.append(f"1.4.32 old block/dimmed text back: {banned}")
row_src_1432 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
if "if (compact) FontWeight.Medium else FontWeight.Bold" not in row_src_1432:
    errors.append("1.4.32 compact tool title weight missing")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src):
    if float(small) < 12:
        errors.append(f"1.4.32 dashboard font under 12sp: {small}sp")
# 1.4.31: all three screenshot-review rounds fixed stage by stage:
# duplicate CPU percent gone, quiet aligned resources header, bars
# narrower/shorter with aligned columns, health subtitle wraps,
# calmer kernel line, hero stats hierarchy + full-height dividers,
# uniform 8dp sections, header one group same-direction address,
# ram/disk label-first order, softer tool icons, readable arrow,
# dock radius/active harmonised, firewall subtitle de-duplicated,
# backup not-found non-warning, readable subtitles, clearer card
# border, better online-badge contrast. Navy/orange kept.
for required in ('"مصرف لحظه‌ای منابع"',
                 "IntrinsicSize.Min", "fillMaxHeight().padding(vertical = 3.dp)",
                 "PersianFormat.isolate(hostLabel)",
                 "PersianFormat.mixed(detail)"):
    if required not in dash_src:
        errors.append(f"1.4.31 dashboard element missing: {required}")
if dash_src.count("PersianFormat.percent(cpuPercent)") != 0:
    errors.append("1.4.31 duplicate CPU percent back in resources header")
row_src_1431 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("maxLines = if (compact) 2 else Int.MAX_VALUE",
                 "tint = MrmColors.SecondaryText"):
    if required not in row_src_1431:
        errors.append(f"1.4.31 row element missing: {required}")
for required in ('"بکاپی پیدا نشد" to Warn', "نصب است؛ فعال نیست",
                 "usedOfTotal(server.ramUsedKb",
                 "usedOfTotal(server.diskUsedKb",
                 "RoundedCornerShape(14.dp))",
                 "enabled -> MrmAppColors.Raised"):
    if required not in ui_source:
        errors.append(f"1.4.31 main element missing: {required}")
tokens_1431 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
               /"MrmTokens.kt").read_text()
for required in ("0xFF2E4470", "0xFFB9C6DE", "0xFF241503"):
    if required not in tokens_1431:
        errors.append(f"1.4.31 token missing: {required}")
# 1.4.30: circled areas shrunk again (online badge, hero stats +
# kernel line, resources top row, whole tools section); text already
# at the 12sp floor got tighter line height / lighter weight and a
# smaller badge/row instead of going under 12sp.
for required in ('"مصرف لحظه‌ای منابع"', "fontSize = 13.sp",
                 '"ابزارها"', "lineHeight = 16.sp"):
    if required not in dash_src:
        errors.append(f"1.4.30 circled-area element missing: {required}")
for banned in ("fontSize = 22.sp", "fontSize = 14.sp"):
    if banned in dash_src:
        errors.append(f"1.4.30 oversized circled-area element back: {banned}")
# 1.4.29: dashboard top shrunk again after the phone screenshot
# («آنلاین ... خیلی بزرگه»، «۳ روز و ۲ ساعت خیلی خیلی بزرگه»):
# compact online badge, much smaller uptime hero, smaller header and
# stats, OS name never ellipsised, nothing under 12sp, navy/orange
# and operations untouched.
for required in ("fontSize = 15.sp", "lineHeight = 20.sp",
                 "StatusBadge(statusLabel, status, compact = true)",
                 "fontSize = 20.sp", "lineHeight = 26.sp",
                 "valueMaxLines = 2", "Modifier.weight(1.35f)"):
    if required not in dash_src:
        errors.append(f"1.4.29 compact dashboard-top element missing: {required}")
for banned in ("fontSize = 28.sp", "lineHeight = 38.sp"):
    if banned in dash_src:
        errors.append(f"1.4.29 oversized dashboard-top element back: {banned}")
comp_src_1429 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                 /"MrmComponents.kt").read_text()
for required in ("compact: Boolean = false",
                 "if (compact) 20.dp else 32.dp",
                 "if (compact) 12.dp else MrmIconSizes.Small",
                 "typography.labelSmall"):
    if required not in comp_src_1429:
        errors.append(f"1.4.29 compact badge element missing: {required}")
# 1.4.28: dashboard compacted after the phone screenshot («بازم همه
# چیز بزرگه»): smaller header/hero/resources/tools/dock, readable
# fonts (nothing under 12sp), touch targets stay at least 48dp,
# navy + neon orange kept, operations/SSH untouched.
for required in ("compact = true",
                 "maxLines = 1"):
    if required not in dash_src:
        errors.append(f"1.4.28 compact dashboard element missing: {required}")
for banned in ("fontSize = 40.sp", "fontSize = 32.sp", "height(168.dp)"):
    if banned in dash_src:
        errors.append(f"1.4.28 oversized dashboard element back: {banned}")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src):
    if float(small) < 12:
        errors.append(f"1.4.28 dashboard font under 12sp: {small}sp")
row_src_1428 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("val CompactHeight = 48.dp", "compact: Boolean = false"):
    if required not in row_src_1428:
        errors.append(f"1.4.28 compact row element missing: {required}")
for required in ("if (compact) 13.sp else 15.sp",
                 "if (compact) 16.sp else 20.sp",
                 "val CompactIconSize = 18.dp"):
    if required not in row_src_1428:
        errors.append(f"1.4.30 compact tool-row element missing: {required}")
dock_src = ui_source.split("fun HorizontalDock", 1)[1].split(
    "fun SurfaceCard", 1)[0]
for required in ("heightIn(min = 48.dp)", "Modifier.size(20.dp)"):
    if required not in dock_src:
        errors.append(f"1.4.28 compact dock element missing: {required}")
# 1.4.27: user-approved dashboard mockup 3 (hero uptime, three stats,
# snapshot resource bars from measured data only — no invented CPU
# history) and the whole app recoloured dark navy + neon orange
# instead of emerald on graphite, through the design tokens and the
# legacy palette alike. Warning stays yellow, error red, and status
# always pairs icon + label.
tokens_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
              /"MrmTokens.kt").read_text()
for required in ("0xFF060B18", "0xFF0D1730", "0xFF14213F", "0xFFFF9A3C",
                 "0xFF2E4470", "0xFFB9C6DE"):
    if required not in tokens_src:
        errors.append(f"1.4.27 navy/orange token missing: {required}")
for banned in ("0xFF20B982", "0xFF28C98B", "0xFF0E2E21", "0xFF0B0D0F",
               "0xFF14171A", "DashboardResourceRing", "DashboardStatusCard"):
    if banned in main or banned in dash_src or banned in tokens_src:
        errors.append(f"1.4.27 old green/ring element back: {banned}")
for required in ("fun DashboardHero", "fun DashboardResourceBar",
                 "زمان روشن بودن سرور", "مصرف لحظه‌ای",
                 "hostLabel: String", "نشانی سرور"):
    if required not in dash_src:
        errors.append(f"1.4.27 dashboard element missing: {required}")
for required in ("DashboardHero(", 'hostLabel = "${server.host}:${server.port}"'):
    if required not in ui_source:
        errors.append(f"1.4.27 dashboard wiring missing: {required}")
# 1.4.26: unified list rows for panels, tunnels and dashboard tools
# via shared MrmListRow/MrmListCard/MrmRowDivider/InstallBadge:
# 56dp row, 16dp padding, 22dp icon, 15sp bold title, 13sp subtitle,
# zero gap + 1dp #262C31 divider, parent card 14dp #14171A, uniform
# install badge, and no font under 12sp in the three sections.
row_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
           /"MrmListRow.kt").read_text()
for required in ("fun MrmListRow", "fun MrmListCard", "fun MrmRowDivider",
                 "fun InstallBadge", "val Height = 56.dp",
                 "val HorizontalPadding = 16.dp", "val IconSize = 22.dp",
                 "val DividerThickness = 1.dp", "MrmColors.Border",
                 "MrmColors.PrimaryContainer", "MrmColors.Primary",
                 "MrmColors.ElevatedSurface", "MrmColors.SecondaryText",
                 "else 15.sp", "else 13.sp", "fontSize = 12.sp",
                 "FontWeight.Bold", "else MrmRowStyles.Height"):
    if required not in row_src:
        errors.append(f"1.4.26 shared row element missing: {required}")
for section_dir in ("panels", "tunnels", "dashboard"):
    section_src = ""
    for section_file in sorted(
            (root/"app/src/main/java/com/mrm/server/ui"/section_dir).glob("*.kt")):
        section_src += section_file.read_text()
    for required in ("MrmListRow(", "MrmListCard", "MrmRowDivider"):
        if required not in section_src:
            errors.append(
                f"1.4.26 {section_dir} must use shared row: {required}")
    for line in section_src.splitlines():
        # mono/terminal text keeps 11sp: the user endorsed that exception in
        # phase B, and a command line rendered at 12sp wraps into noise.
        if "Mono" in line:
            continue
        for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", line):
            if float(small) < 12:
                errors.append(
                    f"1.4.26 {section_dir} font under 12sp: {small}sp")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", row_src):
    if float(small) < 12:
        errors.append(f"1.4.26 shared row font under 12sp: {small}sp")
for required in ("showDivider = panelIndex != visiblePanels.lastIndex",
                 "showDivider = tunnelIndex != visibleTunnels.lastIndex",
                 "MrmListCard {"):
    if required not in ui_source:
        errors.append(f"1.4.26 row wiring missing: {required}")
# 1.4.25: «بیشتر» rebuilt on the user's design system in ui/more:
# three flat 14dp group cards 24dp apart, 56dp rows, 22dp icons,
# 15sp bold title / 13sp secondary subtitle, #262C31 border,
# faint emerald ripple, no text under 12sp, navigation unchanged.
more_ui_dir = root/"app/src/main/java/com/mrm/server/ui/more"
more_ui_src = ""
for more_file in sorted(more_ui_dir.glob("*.kt")):
    more_ui_src += more_file.read_text()
for required in ("fun MorePage", "fun MoreGroup", "fun MoreRow", "@Preview",
                 "MrmColors.Background", "MrmColors.Surface", "MrmColors.Border",
                 "MrmColors.Primary", "MrmColors.SecondaryText",
                 "MrmShapes.Card", "MrmSpacing.SectionGap",
                 "MrmIconSizes.Medium", "heightIn(min = 56.dp)",
                 "fontSize = 20.sp", "fontSize = 15.sp", "fontSize = 13.sp",
                 "ripple(color = MrmColors.Primary",
                 "سرورها", "انتخاب، افزودن و ویرایش سرورها",
                 "ترمینال پیشرفته", "اجرای دستور روی سرور انتخاب‌شده",
                 "تنظیمات", "قفل اپ، هشدارها و تنظیمات"):
    if required not in more_ui_src:
        errors.append(f"1.4.25 more element missing: {required}")
if "MorePage(onServers = onServers" not in main:
    errors.append("1.4.25 more wiring missing: MorePage")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "fontSize = 11.sp", "fontSize = 10.sp"):
    if banned in more_ui_src:
        errors.append(f"1.4.25 more must stay flat/readable, found: {banned}")
# 1.4.24 compact files top (user-approved mockup): header+server
# card merged into one row (name once, IP/address shown per explicit
# user request, status badge), thin disk strip, path only in the
# breadcrumb, counts once as folders/files in the breadcrumb row.
# 1.4.23 premium files polish on the 1.4.22 phase-5 page:
# compact cards, bright type tiles, neutral sort chips (emerald only
# for the primary action), LTR breadcrumb order, hidden-name bidi.
# 1.4.22 Design System phase 5: files page rebuilt from phase-1
# tokens/components in ui/files (reference-inspired, not copied; the
# app dock stays), honest listing data only (no invented folder item
# counts), search/sort/hidden filter, breadcrumb, bottom action bar
# with irreversible delete confirmation, SSH/SFTP/operations unchanged.
files_ui_dir = root/"app/src/main/java/com/mrm/server/ui/files"
files_ui_src = ""
for files_file in sorted(files_ui_dir.glob("*.kt")):
    files_ui_src += files_file.read_text()
for required in ("fun FilesHeader", "fun FileDiskBar", "fun FileSearchBar",
                 "fun FileSortRow", "fun FileBreadcrumb", "fun FileEntryCard",
                 "fun FileActionBar", "fun FileClipboardBar",
                 "fun FileTransferCard", "fun FilesEmptyState", "@Preview",
                 "PremiumCard", "PrimaryButton", "StatusBadge",
                 "SectionHeader", "EmptyState", "ProgressIndicator",
                 "MrmColors.Background", "MinTouchTarget",
                 "R.string.files_header_title", "R.string.files_new_action",
                 "R.string.files_hidden_chip", "R.string.files_preview_disk",
                 "PersianFormat.mixed(entry.name)",
                 "PersianFormat.fileListMeta(entry.modifiedEpochSeconds)",
                 "fileEntryIcon(entry), contentDescription = null"):
    if required not in files_ui_src:
        errors.append(f"1.4.22 files element missing: {required}")
for required in ("FilesHeader(", "FileDiskBar(", "FileSearchBar(",
                 "FileSortRow(", "FileBreadcrumb(", "FileEntryCard(",
                 "FileActionBar(", "FileClipboardBar(", "FileTransferCard(",
                 "FilesEmptyState(", "LoadingState(", "ErrorState(",
                 "ConfirmationDialog(", "برگشتی ندارد",
                 "uploadLauncher.launch(arrayOf(\"*/*\"))",
                 "downloadLauncher.launch(entry.name)"):
    if required not in ui_source:
        errors.append(f"1.4.22 files wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2", "192.168.1.100",
               "مورد در پوشه", "مسیر فعلی", "سرور مقصد",
               "مورد در این پوشه"):
    if banned in files_ui_src:
        errors.append(f"1.4.22 files must stay flat/honest, found: {banned}")
for required in ("hostLabel = \"${server.host}:${server.port}\"",
                 "countLabel = currentListing?.let",
                 "پوشه · ", "FileDiskBar("):
    if required not in ui_source:
        errors.append(f"1.4.24 compact files top wiring missing: {required}")
# 1.4.21: tunnels installed outside MRM (BackPack's own units) are
# detected from the real unit list; manage actions use that unit.
for required in ("fun detectedUnits", "fun isInstalled", "fun primaryUnit",
                 "backpack", "list-unit-files --type=service"):
    if required not in model_src:
        errors.append(f"1.4.21 external tunnel detection missing: {required}")
# 1.4.20 Design System phase 4: tunnels page rebuilt from phase-1
# tokens/components in ui/tunnels, honest install states (the probe
# only reports existing units, never Running/Stopped/Failed),
# search+filter, wizard/manage behaviour unchanged, other pages
# untouched.
tunnels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/tunnels"
tunnels_ui_src = ""
for tunnels_file in sorted(tunnels_ui_dir.glob("*.kt")):
    tunnels_ui_src += tunnels_file.read_text()
for required in ("enum class TunnelFilter", "fun TunnelsHeader",
                 "fun TunnelServerCard", "fun TunnelFilterRow",
                 "fun TunnelCard", "fun TunnelMetaLine",
                 "fun TunnelsEmptyState", "@Preview", "PremiumCard",
                 "StatusBadge", "EmptyState",
                 "MrmColors.Background", "MinTouchTarget",
                 "نصب است", "نصب نیست", "بررسی نشده",
                 "بدون پورت ورودی"):
    if required not in tunnels_ui_src:
        errors.append(f"1.4.20 tunnels element missing: {required}")
for required in ("TunnelsHeader(", "TunnelServerCard(", "TunnelFilterRow(",
                 "TunnelCard(", "TunnelMetaLine(", "TunnelsEmptyState(",
                 "TunnelFilter.INSTALLED", "TunnelFilter.INSTALLABLE",
                 "precheck == null", "LoadingState(", "ErrorState("):
    if required not in ui_source:
        errors.append(f"1.4.20 tunnels wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2",
               "در حال اجرا است", "متوقف است", "ناموفق است"):
    if banned in tunnels_ui_src:
        errors.append(f"1.4.20 tunnels must stay flat/honest, found: {banned}")
# 1.4.19 Design System phase 3: panels page rebuilt from phase-1
# tokens/components in ui/panels, honest install states, search+filter,
# wizard/precheck/manage behaviour unchanged, other pages untouched.
panels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/panels"
panels_ui_src = ""
for panels_file in sorted(panels_ui_dir.glob("*.kt")):
    panels_ui_src += panels_file.read_text()
for required in ("enum class PanelFilter", "fun PanelsHeader",
                 "fun PanelServerCard", "fun PanelFilterRow",
                 "fun PanelCard", "fun PanelMetaLine",
                 "fun PanelsEmptyState", "@Preview", "PremiumCard",
                 "StatusBadge", "SectionHeader", "EmptyState",
                 "MrmColors.Background", "MinTouchTarget",
                 "نصب است", "نصب نیست", "بررسی نشده"):
    if required not in panels_ui_src:
        errors.append(f"1.4.19 panels element missing: {required}")
for required in ("PanelsHeader(", "PanelServerCard(", "PanelFilterRow(",
                 "PanelCard(", "PanelMetaLine(", "PanelsEmptyState(",
                 "PanelFilter.INSTALLED", "PanelFilter.INSTALLABLE",
                 "server.panelChecked", "panelTypeLabel(LocalContext.current, panel.id)",
                 "ConfirmationDialog(", "ErrorState("):
    if required not in ui_source:
        errors.append(f"1.4.19 panels wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2"):
    if banned in panels_ui_src:
        errors.append(f"1.4.19 panels must stay flat/honest, found: {banned}")
# 1.4.18 screenshot round: bidi Latin tokens stay whole, no health
# score, no ring explanation, one online/backup/up-to-date message,
# upgrade not primary when nothing to install, stale health labelled.
for banned in ("امتیاز سلامت", "امتیاز ${", "درصد پردازنده میانگین",
               "۰ آپدیت · در حال بررسی", "تغییری برای اعمال نیست"):
    if banned in main:
        errors.append(f"1.4.18 banned wording back: {banned}")
for required in ("بررسی قدیمی است", "nothingToInstall",
                 "کاری لازم نیست",
                 "takeUnless { probing }", "if (scheduleDirty) OutlinedButton"):
    if required not in ui_source:
        errors.append(f"1.4.18 fix missing: {required}")
# 1.4.17 pre-phase-3 dashboard fixes: slim header (name + status only,
# address/OS only in the status card), honest SSH response-time label
# (not ping), CPU percent vs 1-minute load distinguished, health row
# with real severity counts/check time/coverage, update vs upgrade
# wording explicit, Fail2Ban spelling locked everywhere.
for required in ("زمان پاسخ SSH (تقریبی)", "بار ۱ دقیقه‌ای",
                 "مشکل جدی", "پوشش بررسی",
                 "آپدیت یعنی تازه‌کردن فهرست بسته‌ها",
                 "این آپگرید است، نه آپدیت"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.17 dashboard fix missing: {required}")
# (1.4.27 mockup 3 superseded the slim-header rule: the address
# lives in the header now, once, and not in the hero.)
for banned in ("Ban2Fail", "تأخیر اتصال"):
    if banned in main or banned in dash_src:
        errors.append(f"1.4.17 banned wording back: {banned}")
# 1.4.16 Design System phase 2: dashboard rebuilt from phase-1 tokens/
# components in ui/dashboard, real data only, same sheet behaviour,
# other pages untouched.
for required in ("fun DashboardHeader", "fun DashboardHero",
                 "fun DashboardResourcesCard", "fun DashboardResourceBar",
                 "fun DashboardToolsCard", "data class DashboardTool",
                 "@Preview", "MrmColors.Background", "PremiumCard",
                 "StatusBadge", "LoadingState", "ErrorState",
                 "زمان روشن بودن سرور", "نشانی سرور", "آخرین آمار",
                 "مصرف لحظه‌ای"):
    if required not in dash_src:
        errors.append(f"1.4.16 dashboard element missing: {required}")
for required in ("DashboardHeader(", "DashboardHero(", "DashboardToolsCard(",
                 "ResourcesSummary(server)", "MrmTheme(",
                 "openToolSheet(ToolSheet.UPDATE)", "openToolSheet(ToolSheet.OPTIMIZE)",
                 "openToolSheet(ToolSheet.FIREWALL)", "openToolSheet(ToolSheet.SERVICES)",
                 "openToolSheet(ToolSheet.HEALTH)", "openToolSheet(ToolSheet.BACKUP)"):
    if required not in ui_source:
        errors.append(f"1.4.16 dashboard wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2"):
    if banned in dash_src:
        errors.append(f"1.4.16 dashboard must stay flat/honest, found: {banned}")
# 1.4.15 Design System phase 1: tokens + base components + preview in
# ui/designsystem, exact approved palette, no page restyle yet.
ds_dir = root/"app/src/main/java/com/mrm/server/ui/designsystem"
ds_src = ""
for ds_file in sorted(ds_dir.glob("*.kt")):
    ds_src += ds_file.read_text()
for required in ("0xFF060B18", "0xFF0D1730", "0xFF14213F", "0xFFFF9A3C",
                 "0xFFFFC65C", "0xFFE45D66", "0xFFF4F5F6",
                 "0xFFB9C6DE", "object MrmColors", "object MrmSpacing",
                 "object MrmShapes", "object MrmElevation",
                 "object MrmIconSizes", "object MrmButtonStyles",
                 "object MrmCardStyles", "object MrmInputStyles",
                 "MrmStatusIndicators", "fun mrmTypography",
                 "fun PremiumCard", "fun PrimaryButton", "fun SecondaryButton",
                 "fun IconButton", "fun StatusBadge", "fun SectionHeader",
                 "fun MetricCard", "fun ProgressIndicator", "fun LoadingState",
                 "fun EmptyState", "fun ErrorState", "fun ConfirmationDialog",
                 "fun MrmTheme", "@Preview", "MinTouchTarget = 48.dp"):
    if required not in ds_src:
        errors.append(f"1.4.15 design system element missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass"):
    if banned in ds_src:
        errors.append(f"1.4.15 design system must stay flat, found: {banned}")
# 1.4.14 UX/accessibility pass on the ten screenshots: percent sign
# locked after digits, OS name one LTR phrase, one-line ring detail,
# confirm disabled+labelled while probing, risk stated once, equal
# bottom buttons, retry+cause on update failure, zero updates never
# a warning, upgrade is the primary action, warning triangle icons,
# elapsed/progress labelled, one labelled back path, panel chip is
# status text, proportional ring arc, cores folded into the label.
for required in ("usedOfTotal", "latinPhrase", "نصب است",
                 "در حال بررسی وضعیت…", "قبل از شروع بدان",
                 "تلاش دوباره", "علت: $status", "پیشرفت تقریبی",
                 "زمان سپری‌شده", "مدت اجرا", "Icons.Default.Warning",
                 "برگشت به فهرست دکمه‌ها", "animated.coerceAtLeast(0.02f)",
                 "سرور به‌روز است · آخرین بررسی ذخیره شده",
                 "heightIn(min = 52.dp)"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.14 UX element missing: {required}")
for banned in ("هنوز هیچ بسته‌ای نصب نشده است", "تأیید آپگرید کامل\"" ):
    if banned in main:
        errors.append(f"1.4.14 UX duplicate back in UI: {banned}")
# 1.4.13 UX/accessibility pass on the server-tools screenshot:
# sheet content keeps safe bottom padding so the primary action is
# never clipped by the gesture bar; resource details wrap fully
# (no ellipsis); the OS name keeps LTS on its own line group via
# non-breaking spaces; an up-to-date server shows no zero metrics;
# percent reads «۳۰٪»; muted/accent contrast raised; rings expose
# a Persian contentDescription.
for required in (".navigationBarsPadding()",
                 "bottom = 24.dp",
                 "overview.kind != UpdateOverviewKind.UP_TO_DATE",
                 "latinPhrase",
                 "contentDescription = buildString",
                 "MrmAppColors.TextMuted", "MrmAppColors.CardTextMuted"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.13 UX element missing: {required}")
# 1.4.41: the drawer is gone. Every dashboard tool opens its
# own full-screen page with a back step; the dock hides while
# it is open, back goes task view -> button list -> dashboard,
# and back returns one step at a time. Same content and
# wiring as the sheet, no drag/dismiss gestures at all.
for required in ("onToolPageChange", "toolPageOpen",
                 "LaunchedEffect(sheetVisible) { onToolPageChange(sheetVisible) }",
                 "برگشت به داشبورد",
                 "if (sheetVisible || sheetTask != null || sheetSectionBusy) toolSheet?.let",
                 "BackHandler(enabled = sheetVisible)"):
    if required not in ui_source:
        errors.append(f"1.4.41 full-screen tool page element missing: {required}")
for banned in ("ModalBottomSheet", "rememberModalBottomSheetState",
               "ToolDrawerOverlay", "detectVerticalDragGestures",
               "sheetGesturesEnabled", "shouldDismissOnClickOutside",
               "shouldDismissOnBackPress", "ModalBottomSheetProperties",
               "drawerCloseRequest"):
    if banned in main:
        errors.append(f"1.4.41: drawer/sheet API is back: {banned}")
# 1.4.42: back always works while an operation runs — closing
# only hides the page, the section stays composed hidden so
# polling/log/result continue in background, and the dashboard
# row tracks it. The update page also gained real details,
# package sources, a read-only recheck and recorded history.
for required in ("fun closeToolSheet", "clearAndSetSemantics",
                 "dashboardOpStatus", "در حال انجام: $label… برای دیدن روند بزن",
                 "UpdateDetailsCard(", "UpdateHistoryCard(",
                 "جزئیات سرور و بسته‌ها", "منابع بسته‌های منتظر",
                 "بررسی دوباره", "تاریخچهٔ آخرین عملیات",
                 "OperationHistoryCodec.append",
                 "focusVisible = sheetVisible && taskPageVisible"):
    if required not in ui_source:
        errors.append(f"1.4.42 back/background or update-page element missing: {required}")
if "if (sheetOpRunning || sheetSectionBusy || !sheetVisible) return" in main:
    errors.append("1.4.42: back is blocked again while an operation runs")
for required in ("data class OperationHistoryRecord",
                 "object OperationHistoryCodec", "MAX_RECORDS"):
    if required not in model_src:
        errors.append(f"1.4.42 operation history model missing: {required}")
# 1.4.43: mirror switching on the update page — current apt
# mirror from the real sources, speed test, switch with backup
# and automatic rollback, restore, and Ayeneh for
# pip/npm/Gradle/Maven built only from the pinned source.
for required in ("MirrorMenu(", "MirrorConfirmation(", "MirrorOperationCard(",
                 "تعویض میرور", "میرور فعلی: ",
                 "تست سرعت و انتخاب بهترین میرور", "برگشت به میرور قبلی",
                 "آینهٔ ابزار توسعه",
                 "openTask(MaintenanceTask.APT_MIRROR, start = true)",
                 "openTask(MaintenanceTask.AYENEH, start = true)"):
    if required not in ui_source:
        errors.append(f"1.4.43 mirror page element missing: {required}")
for required in ("APT_MIRROR", "APT_MIRROR_RESTORE", "AYENEH",
                 "apt_mirror=", "ayeneh_installed=", "mirror candidate",
                 "mirror best=", "mirror backup=", "mirror rollback done",
                 "mirror restored", "apt-mirror-latest",
                 "ayeneh benchmark", "building from pinned source",
                 "InstallerSources.AYENEH_REF", "cargo", "--locked"):
    if required not in model_src:
        errors.append(f"1.4.43 mirror model/script missing: {required}")
if "ayeneh/releases" in model_src or "ayeneh-cli run" not in model_src:
    errors.append("1.4.43: Ayeneh must run from pinned source, never latest binary")
# 1.4.44: the generated mirror/restore/ayeneh scripts are covered
# by the bash -n syntax test, not only asserted as text.
test_src = (root / "app/src/test/java/com/mrm/server/MaintenanceTest.kt").read_text(encoding="utf-8")
for required in ("MaintenanceTask.APT_MIRROR, rootState()",
                 "MaintenanceTask.APT_MIRROR_RESTORE, rootState()",
                 "MaintenanceTask.AYENEH, rootState()"):
    if required not in test_src:
        errors.append(f"1.4.44 mirror bash-syntax test missing: {required}")
detail = ui_function("ServerDetailScreen")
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
    if required not in ui_source:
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
# 1.4.5 task view inside the same drawer: buttons open the task view
# in-sheet with back to the button list; only explicit start requests
# execute, package refresh is direct, installs confirm, and firewall asks.
for required in ("fun openTask", "fun backFromTaskPage", "دیدن روند",
                 "MaintenanceFeedback.progress",
                 "BackHandler(enabled = sheetVisible)"):
    if required not in ui_source:
        errors.append(f"1.4.5 in-drawer task element missing: {required}")
# 1.4.3 unified header: name + online/OS only, no uptime line.
if '"ابزارها"' not in dash_src or "fun DashboardToolsCard" not in dash_src:
    errors.append("1.4.3 unified tools card missing")
if 'DetailRow("کرنل", snap.stats.kernel ?: "بررسی نشده", ltr = true)' not in ui_source:
    errors.append("kernel DetailRow must force LTR")
if "PersianFormat.latency" not in ui_source or "زمان پاسخ SSH (تقریبی)" not in ui_source:
    errors.append("latency must go through isolated PersianFormat helpers")
# Terminal bidi (2026-12-22 screenshots): Persian intro/exit inside the
# LTR output reversed; "df -h /" chip slash jumped left.
for required in ("PersianFormat.exitCode", "زمان روشن بودن", "var notice"):
    if required not in ui_source:
        errors.append(f"terminal bidi fix missing: {required}")
if "[کد خروج:" in main:
    errors.append("exit code must not use neutral brackets inside LTR output")

# Panels stage (2026-12-22): real catalog + PasarGuard wizard, honest
# availability for the rest, admin password never in the install script.
panels_src = (root/"app/src/main/java/com/mrm/server/model/Panels.kt").read_text()
installer_src = (root/"app/src/main/java/com/mrm/server/model/InstallerSources.kt").read_text()
for name in ("PasarGuard", "3x-ui", "S-UI", "Rebecca", "Marzban", "Hiddify", "Remnawave", "Marzneshin", "TX-UI", "Outline", "wg-easy", "NetBird"):
    if name not in panels_src:
        errors.append(f"panel catalog missing: {name}")
for required in ("FULL_INSTALL", "PREVIEW_ONLY", "MANAGE_ONLY",
                 "InstallerSources.PASARGUARD_URL", "download_checked",
                 "nohup", "pasarguard-install.log", "generate-temp-key"):
    if required not in panels_src and required not in ui_source:
        errors.append(f"panels stage missing: {required}")
if "adminPassword" in panels_src.split("fun installScript")[1].split("fun launchSpec")[0]:
    errors.append("admin password must never enter the server install script")
for required in ("PanelsScreen", "PasarGuardWizard", "PanelPrecheckProbe.command",
                 "panel_admin_", "PasarGuardInstall.launchSpec",
                 "PasarGuardInstall.pollCommand", "دستور رسمی نصب"):
    if required not in ui_source:
        errors.append(f"panels UI missing: {required}")
if 'PlaceholderScreen("نصب پنل‌ها"' in main:
    errors.append("panels placeholder must be replaced by the real tab")

panels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/panels"
panels_ui_src = ""
for panels_file in sorted(panels_ui_dir.glob("*.kt")):
    panels_ui_src += panels_file.read_text()
# Panels defects from phone (2026-12-22): tall cards, reversed numbers
# in descriptions, huge command block; installed PasarGuard needs real
# management actions instead of install precheck/command.
if "PersianFormat.mixed(panel.description)" not in ui_source:
    errors.append("panel descriptions must isolate Latin/digit tokens via PersianFormat.mixed")
if "fun mixed" not in fmt:
    errors.append("PersianFormat.mixed missing")
panels_screen = ui_function("PanelsScreen")
if panels_screen.count("PersianFormat.mixed(panel.description)") != 1:
    errors.append("description must render once, only in the expanded accordion body")
if "ExpandMore" not in panels_screen + panels_ui_src or "openPanelId" not in panels_screen:
    errors.append("panels must be a compact one-expanded accordion with chevrons")
if "showCommand" not in ui_source or "heightIn(max = 110.dp)" not in ui_source:
    errors.append("official command block must stay collapsed and height-capped")
for required in ("PasarGuardManageActions", "PasarGuardAction.entries.chunked(2)",
                 "PasarGuardManage.launchSpec", "PasarGuardManage.pollCommand",
                 "needsConfirmation", "AlertDialog"):
    if required not in ui_source:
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
    if required not in ui_source:
        errors.append(f"3x-ui wizard / bidi alignment missing: {required}")
for required in ("object ThreeXUiInstall", "XUI_NONINTERACTIVE=1",
                 "InstallerSources.THREE_X_UI_URL", "download_checked",
                 "x-ui setting", "trap finish EXIT", "chmod 600"):
    if required not in panels_src and required not in ui_source:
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
for required in ("MrmAppColors.Background", "MrmAppColors.Surface", "MrmAppColors.CardBorder",
                 "MrmAppColors.Accent", "AccentInk", "SurfaceCard", "chipColors()"):
    if required not in ui_source:
        errors.append(f"redesign token/component missing: {required}")

# All-panels stage (2026-12-22): every catalog panel has a full wizard.
for required in ("object GenericPanelInstall", "GenericPanelWizard",
                 "panel_admin_${panel.id}_", "run_until_healthy",
                 "InstallerSources.S_UI_URL", "InstallerSources.REBECCA_URL",
                 "InstallerSources.HIDDIFY_INSTALLER_URL", "InstallerSources.HIDDIFY_UTILS_URL",
                 "InstallerSources.REMNAWAVE_COMPOSE_URL", "InstallerSources.MARZNESHIN_URL",
                 "InstallerSources.TX_UI_URL", "InstallerSources.OUTLINE_URL",
                 "ghcr.io/wg-easy/wg-easy:15.5.0", "InstallerSources.NETBIRD_URL"):
    if required not in panels_src and required not in ui_source:
        errors.append(f"all-panels wizard missing: {required}")
generic = panels_src.split("object GenericPanelInstall")[1].split("object PasarGuardManage")[0]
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
    if required not in ui_source:
        errors.append(f"tunnels UI missing: {required}")
if 'PlaceholderScreen("تانل‌ها"' in main:
    errors.append("tunnels placeholder must be replaced by the real tab")
for required in ("fatedier/frp/releases/download/v0.72.1", "frp_sha256_checksums.txt",
                 "AminMGMT/BackPack/releases/download/v2.1.0",
                 "InstallerSources.KARIZ_URL", "InstallerSources.KARIZ_SHA256",
                 "InstallerSources.BACKHAUL_AMD64_URL", "InstallerSources.RATHOLE_AMD64_ASSET",
                 "InstallerSources.GOST_AMD64_URL", "InstallerSources.CHISEL_AMD64_URL",
                 "InstallerSources.WSTUNNEL_AMD64_URL", "InstallerSources.BORE_AMD64_URL",
                 "ppa:amnezia/ppa", "--version v2.14.1",
                 "InstallerSources.SING_BOX_AMD64_URL", "InstallerSources.XRAY_AMD64_URL",
                 "InstallerSources.CLOUDFLARE_AMD64_URL", "InstallerSources.CLOUDFLARE_ARM64_URL",
                 "InstallerSources.NEBULA_AMD64_URL",
                 "web_port = 0", "--restrict-to", "trap finish EXIT",
                 "/usr/local/lib/mrm-tunnels/", "mrm-tunnel-"):
    if required not in tunnel_install_src:
        errors.append(f"tunnel install missing: {required}")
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
                 "نگهداری سرور", "بررسی وضعیت سرور"):
    if required not in ui_source:
        errors.append(f"maintenance UI missing: {required}")
for banned in ("PasswordAuthentication no", "PermitRootLogin no",
               "docker system prune -a", "--volumes", "dist-upgrade"):
    if banned in maint_src:
        errors.append(f"maintenance safety rule broken: {banned}")
if maint_src.index("ufw allow $effectiveSshPort/tcp") > maint_src.index("ufw --force enable"):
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
    if required not in ui_source:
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
    if required not in ui_source:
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
if "۱۵ دقیقه" not in ui_source or "مدیریت باتری سامسونگ" not in ui_source:
    errors.append("honest Android background limits must be stated in settings")


# Phone defect 2026-12-22: terminal tab showed the empty «add first
# server» card titled «سرورها» while tunnels/settings still showed the
# saved server. Root cause: selection started null and only the terminal
# required it. Selection must resolve to a persisted server, and the
# empty-state title must match the tapped tab.
for required in ("servers.resolveSelected(savedSelectedId)",
                 "updated.resolveSelected(selected?.id)",
                 "EmptyServersScreen(context.getString(R.string.nav_terminal))",
                 "title: String? = null"):
    if required not in ui_source:
        errors.append(f"selection/terminal empty-state fix missing: {required}")
if "mutableStateOf<ServerProfile?>(null)" in main:
    errors.append("selection must not start null when servers are persisted")


# Security stage (0.9.0): TOFU host-key pinning, app lock, FLAG_SECURE.
ssh_src = (root/"app/src/main/java/com/mrm/server/ssh/SshClient.kt").read_text()
if 'StrictHostKeyChecking", "no"' in ssh_src:
    errors.append("blind host-key trust must stay removed")
for required in ('StrictHostKeyChecking", "yes"', "HostKeyRepository",
                 "HostKeyVerdict.CHANGED", "HostKeyChangedException",
                 "HostKeyPins.current()", "pinStore.lookup", "pinStore.commit"):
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
    if required not in ui_source:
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
                 "grep -v 'mrm-backup-upload-'", "--same-owner", "--same-permissions",
                 "--same-permissions", "unsafe entry type",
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
if ssh_src2.index("session.connect(15_000)") > ssh_src2.index("pinStore.commit("):
    errors.append("TOFU pin must commit only after successful auth")
for required in ("learner: (String, String, String?) -> Boolean", "if (!saved)",
                 "HostKeyPinStorageException", "pin != null && pin.isBlank()",
                 "runCatching { session.disconnect() }"):
    if required not in ssh_src2:
        errors.append(f"SSH pin storage fail-closed missing: {required}")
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
                 "MrmAppColors.TextQuiet", "val TermBg = MrmAppColors.TerminalBackground",
                 'DetailRow(stringResource(R.string.settings_version), versionName, ltr = true)',
                 "TunnelSetup.needsRemotePort(tunnel, role)"):
    if required not in ui_source:
        errors.append(f"UI hardening missing: {required}")
if ".random()" in main:
    errors.append("secret path/port generation must use SecureRandom")
# No while(true) loops: install polling stays bounded
# (pollBounded) and the drawer writes no manual gesture loop.
if "while (true)" in main or "awaitFirstDown" in main:
    errors.append("install polling must be bounded (pollBounded)")
if app_color("TermBg") != "0xFF04070F":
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
    if required not in ui_source:
        errors.append(f"UI must launch via execWithStdin: {required}")
if "versionCode=90" not in gradle or 'versionName="1.4.59"' not in gradle:
    errors.append("1.4.59 version (versionCode 90, versionName 1.4.59) missing")
# 1.4.58: Fail2banIgnoreMenu must not dereference nullable
# MaintenanceState after isNullOrEmpty() on a safe-call chain
# (no smart cast) — that broke compilation at MainActivity:3785.
if "state?.mrmFail2banIgnoreIps.isNullOrEmpty()" in main:
    errors.append("1.4.58 nullable state deref after isNullOrEmpty returned")
if "val ignoreIps = state?.mrmFail2banIgnoreIps.orEmpty()" not in ui_source:
    errors.append("1.4.58 ignoreIps local missing")
# 1.4.57: the single-quote Char literal in ipList must stay
# '\'' — the doubled-backslash form broke compilation at
# Maintenance.kt:2703 and cascaded to 2711 and EOF (6513).
if r"'\\''" in maint_src:
    errors.append("1.4.57 invalid single-quote Char literal returned")
if r"'\''" not in maint_src:
    errors.append("1.4.57 single-quote Char literal missing")
# 1.4.55: MSS clamp apply script must stay readable in the
# generated script (heredoc), not hidden as base64 — the
# stage-2 test asserts the literal --clamp-mss-to-pmtu rule.
if "encodeToString(mssApplyScript" in model_src:
    errors.append("1.4.55 MSS apply script hidden as base64 again")
if "cat > /usr/local/lib/mrm/mss-clamp.sh <<'MRM_MSS_EOF'" not in model_src:
    errors.append("1.4.55 MSS heredoc missing")
# 1.4.56: firewall stage 1 — unified flat rows like optimize,
# UFW rule manager with SSH/panel guard, Fail2Ban recidive +
# banned/unban/ignoreip, SSH rate limit and successful-login
# Telegram alert. Docker UFW bypass closing and IP whitelisting
# are deliberately not built in this stage.
for required in ("fun FirewallActions(", "fun UfwRulesMenu(",
                 "fun Fail2banBannedMenu(",
                 "fun Fail2banIgnoreMenu(",
                 "fun SshLoginAlertMenu(",
                 "قانون‌های فایروال، مسدودی ورود و هشدار SSH",
                 "مدیر قانون‌های UFW", "IPهای مسدود", "معافیت IP خودت",
                 "هشدار تلگرام ورود موفق SSH", "بررسی دوباره وضعیت"):
    if required not in ui_source:
        errors.append(f"1.4.56 firewall page element missing: {required}")
for required in ("UFW_RULE_ALLOW", "UFW_RULE_DENY", "UFW_RULE_DELETE",
                 "SSH_RATE_LIMIT", "FAIL2BAN_RECIDIVE", "FAIL2BAN_UNBAN",
                 "FAIL2BAN_IGNORE_IP", "SSH_LOGIN_ALERT",
                 "protectedFirewallPorts", "ufw insert 1 limit",
                 "mrm-recidive.local", "mrm-ignore.local",
                 "ssh-login-alert.sh", "Accepted (password|publickey",
                 "isFirewallTask", "needsFirewallConfirmation"):
    if required not in model_src:
        errors.append(f"1.4.56 firewall model element missing: {required}")
for banned in ("DOCKER-USER", "ufw-docker", "allow from"):
    if banned in model_src:
        errors.append(f"1.4.56 stage-2 firewall feature built early: {banned}")
firewall_src = ui_source.split("fun FirewallActions(", 1)[1].split(
    "fun TelegramAlertMenu(", 1)[0]
if "SheetTaskButton" in firewall_src:
    errors.append("1.4.56 giant firewall task button returned")
firewall_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", firewall_src)}
if firewall_sizes and min(firewall_sizes) < 12:
    errors.append(f"1.4.56 firewall font under 12sp: {sorted(firewall_sizes)}")
# 1.4.38: update drawer per phone screenshots — the package
# list is not shown in the drawer, operations run in workflow
# order (آپدیت first, then آپگرید), and the difference between
# ordinary and full upgrade is spelled out in the subtitles
# and confirmation. Operations/logic untouched.
drawer_1438 = ui_function("UpdateActions")
if drawer_1438.index('title = "آپدیت"') > drawer_1438.index('title = "آپگرید بسته‌ها"'):
    errors.append("1.4.38 آپدیت must come before آپگرید in the drawer")
for required in ("قدم اول؛ فقط فهرست بسته‌ها تازه می‌شود",
                 "قدم دوم؛ نسخه‌های تازهٔ بسته‌های آماده نصب می‌شود",
                 "مثل آپگرید معمولی، ولی وابستگی تازه هم نصب می‌کند",
                 "فرقش با آپگرید معمولی",
                 "آن کار آپگرید کامل است"):
    if required not in ui_source:
        errors.append(f"1.4.38 upgrade-difference wording missing: {required}")
# 1.4.37: creative log view (mockup 3) — progress radar + CI
# pipeline + live stats from the real log only; unknown stays
# null/«—», raw log folded, >=12sp, operations/SSH untouched.
radar_src = (root/"app/src/main/java/com/mrm/server/ui/update"
             /"UpdateRadar.kt").read_text()
for required in ("fun UpdateRadarCard(", "رادار پیشرفت",
                 "مرحله‌ها", "منبع پاسخ‌داده", "دریافت‌شده",
                 "پیشرفت تقریبی", "درصد معلوم نیست"):
    if required not in radar_src:
        errors.append(f"1.4.37 radar element missing: {required}")
radar_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", radar_src)}
if not radar_sizes or min(radar_sizes) < 12:
    errors.append(f"1.4.37 radar font under 12sp: {sorted(radar_sizes)}")
for required in ("fun radar(task: MaintenanceTask", "sourceCount",
                 "fetchedLabel", "RadarStageState"):
    if required not in model_src:
        errors.append(f"1.4.37 radar parser missing: {required}")
for required in ("UpdateRadarCard(", 'Text("خروجی دستور"'):
    if required not in ui_source:
        errors.append(f"1.4.37 main wiring missing: {required}")
# 1.4.39: three radar defects from the phone — plain «مرحله‌ها»
# title, task-ordered stages from the real log revealed one by
# one (apt update finishes between log polls, so one snapshot
# carries every stage), and result wording that remaining
# packages are not installed yet and need آپگرید.
if "خط لوله" in radar_src or "خط لوله" in main:
    errors.append("1.4.39 pipeline wording back")
for required in ("delay(380)", "animateFloatAsState", "shownStages"):
    if required not in radar_src:
        errors.append(f"1.4.39 gradual stage reveal missing: {required}")
for required in ('listOf("شروع", "مخزن‌ها", "دریافت", "خواندن", "پایان")',
                 'listOf("شروع", "بررسی", "دریافت", "نصب", "پایان")',
                 "stillPending"):
    if required not in model_src:
        errors.append(f"1.4.39 stage order missing: {required}")
for required in ("بسته هنوز نصب نشده‌اند",
                 "آپدیت فقط فهرست را تازه کرد",
                 "برای نصبشان «آپگرید» را بزن",
                 "key(task, startedAt)"):
    if required not in ui_source:
        errors.append(f"1.4.39 result wording missing: {required}")
if "آپدیت در فهرست است" in main or "آپدیت هنوز در فهرست است" in main:
    errors.append("1.4.39 confusing list wording back")
# 1.4.40: raw-log mockup 1 — live terminal over the untouched
# log: line numbers, live badge, Hit/Get/size syntax colours,
# important-line highlight, auto-scroll + jump to end, copy and
# search; no font under 12sp, operations untouched.
rawlog_src = (root/"app/src/main/java/com/mrm/server/ui/update"
              /"RawLogTerminal.kt").read_text()
for required in ("fun RawLogTerminal(", "زنده", "پرش به آخر",
                 "اسکرول خودکار", "کپی لاگ", "جستجو در لاگ",
                 "hitPattern", "getPattern", "sizePattern",
                 "animateScrollToItem", "clipboard.setText(AnnotatedString(log))"):
    if required not in rawlog_src:
        errors.append(f"1.4.40 raw-log terminal element missing: {required}")
rawlog_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", rawlog_src)}
if not rawlog_sizes or min(rawlog_sizes) < 12:
    errors.append(f"1.4.40 raw-log font under 12sp: {sorted(rawlog_sizes)}")
if "command = logCommand" not in ui_source:
    errors.append("1.4.40 raw-log terminal wiring missing")
# 1.4.45: unified update page from the approved mockup — one
# row language (72dp rows, 44dp icon tiles, dashboard type scale, 18dp
# radius), the running operation inside the status card, and
# apt mirror + Ayeneh as one «میرور» menu with two sections.
# No text under 12sp anywhere on the page.
update_1445 = ui_function("UpdateActions")
update_area = "".join(ui_function(n) for n in
                      ("UpdateActions", "MirrorMenu", "UpdateUnavailableCard"))
if update_area.count("title = context.getString(R.string.mirror_title)") != 1:
    errors.append("1.4.45: mirror must be exactly one menu row")
update_sizes_1445 = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", update_1445)}
if not update_sizes_1445 or min(update_sizes_1445) < 12:
    errors.append(f"1.4.45 update page font under 12sp: {sorted(update_sizes_1445)}")
# 1.4.46: mirror facts are not buttons — no chevron on status rows,
# framed value, uniform dividers; details/history outside «عملیات».
mirror_status_seg = ui_source.split("fun MirrorStatusRow(", 1)[1].split(
    "fun MirrorConfirmation(", 1)[0]
if "ChevronLeft" in mirror_status_seg or "clickable" in mirror_status_seg:
    errors.append("1.4.46: mirror status row must have no chevron/tap (only «!» help)")
if ".background(Raised).border(1.dp, LineSoft, RoundedCornerShape(10.dp))" not in mirror_status_seg:
    errors.append("1.4.46: mirror status value must sit in a framed inset box")
if "جزئیات و سابقه" not in update_1445:
    errors.append("1.4.46: details/history must be a separate section from operations")
# 1.4.35: screenshot defects — percent beside its label on the
# same RTL side the bar fills from, cores/load on the CPU row in
# the same detail slot as RAM/disk, compact one-line health
# subtitle with integrated date+time, per-tool checking labels
# instead of five identical ones, quieter kernel line, soft
# orange tool icons. Navy/orange kept, operations untouched.
for required in ("DashboardResourceBar(\"پردازنده\", cpuPercent, cpuDetail)",
                 "iconTint = MrmColors.Primary.copy(alpha = 0.82f)"):
    if required not in dash_src:
        errors.append(f"1.4.35 dashboard element missing: {required}")
bar_src_1435 = dash_src.split("fun DashboardResourceBar", 1)[1].split(
    "fun DashboardResourcesCard", 1)[0]
if bar_src_1435.index("PersianFormat.percent(percent)") > bar_src_1435.index(
        "PersianFormat.mixed(detail)"):
    errors.append("1.4.35 percent must sit beside the label, before detail")
for required in ("fun checkingStatus(specific: String)",
                 'checkingStatus("شمارش آپدیت‌ها…")',
                 'checkingStatus("بررسی BBR و ساعت…")',
                 'checkingStatus("بررسی فایروال و Fail2Ban…")',
                 'checkingStatus("بررسی سرویس‌ها…")',
                 'checkingStatus("بررسی بکاپ‌ها…")',
                 "fun compactCheckedAt(epochSeconds: Long)",
                 "بررسی قدیمی $whenLabel"):
    if required not in ui_source:
        errors.append(f"1.4.35 main element missing: {required}")
tokens_1435 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
               /"MrmTokens.kt").read_text()
if "val QuietText = Color(0xFF93A5C4)" not in tokens_1435:
    errors.append("1.4.35 QuietText token missing")
# 1.4.34: dashboard font weight/size only — four clear levels:
# uptime 20sp Bold alone, server name 15sp SemiBold, section
# titles/percents 13sp SemiBold, stat values/meter labels/tool
# titles 13sp Medium, everything else 12sp Normal, >=12sp.
dash_sizes = {float(x) for x in re.findall(
    r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src)}
if dash_sizes != {12.0, 13.0, 15.0, 20.0}:
    errors.append(f"1.4.34 dashboard font sizes must be 12/13/15/20 only: {sorted(dash_sizes)}")
if dash_src.count("FontWeight.Bold") != 1:
    errors.append("1.4.34 only the uptime may be Bold on the dashboard")
if dash_src.count("FontWeight.Medium") != 2:
    errors.append("1.4.34 stat values and meter labels must be Medium")
for required in ("Type scale (1.4.34)", "fontSize = 20.sp",
                 "fontSize = 15.sp", "fontSize = 13.sp"):
    if required not in dash_src:
        errors.append(f"1.4.34 type element missing: {required}")
row_src_1433 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("if (compact) 13.sp else 15.sp",
                 "if (compact) 18.sp else 22.sp",
                 "if (compact) FontWeight.Medium else FontWeight.Bold",
                 "tint = MrmColors.SecondaryText"):
    if required not in row_src_1433:
        errors.append(f"1.4.33 compact tool-row element missing: {required}")
# 1.4.32 stage 1: three ugly vertical resource blocks replaced by
# slim horizontal snapshot meters (label/detail/percent over a 6dp
# track, real measured data only, unknown stays empty).
# Stage 2: one dashboard type hierarchy (16 Bold name, 20 Bold hero,
# 13 SemiBold section/stat/meter labels, 14 Bold percent, 12 Normal
# secondary at full strength, compact tool titles SemiBold), >=12sp.
for required in ("height(6.dp)", "RoundedCornerShape(3.dp)",
                 "Alignment.CenterStart", "fontSize = 13.sp",
                 "height(6.dp)"):
    if required not in dash_src:
        errors.append(f"1.4.32 meter/type element missing: {required}")
for banned in ("height(92.dp)", "width(28.dp)",
               "SecondaryText.copy(alpha = 0.72f)",
               "SecondaryText.copy(alpha = 0.82f)"):
    if banned in dash_src:
        errors.append(f"1.4.32 old block/dimmed text back: {banned}")
row_src_1432 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
if "if (compact) FontWeight.Medium else FontWeight.Bold" not in row_src_1432:
    errors.append("1.4.32 compact tool title weight missing")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src):
    if float(small) < 12:
        errors.append(f"1.4.32 dashboard font under 12sp: {small}sp")
# 1.4.31: all three screenshot-review rounds fixed stage by stage:
# duplicate CPU percent gone, quiet aligned resources header, bars
# narrower/shorter with aligned columns, health subtitle wraps,
# calmer kernel line, hero stats hierarchy + full-height dividers,
# uniform 8dp sections, header one group same-direction address,
# ram/disk label-first order, softer tool icons, readable arrow,
# dock radius/active harmonised, firewall subtitle de-duplicated,
# backup not-found non-warning, readable subtitles, clearer card
# border, better online-badge contrast. Navy/orange kept.
for required in ('"مصرف لحظه‌ای منابع"',
                 "IntrinsicSize.Min", "fillMaxHeight().padding(vertical = 3.dp)",
                 "PersianFormat.isolate(hostLabel)",
                 "PersianFormat.mixed(detail)"):
    if required not in dash_src:
        errors.append(f"1.4.31 dashboard element missing: {required}")
if dash_src.count("PersianFormat.percent(cpuPercent)") != 0:
    errors.append("1.4.31 duplicate CPU percent back in resources header")
row_src_1431 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("maxLines = if (compact) 2 else Int.MAX_VALUE",
                 "tint = MrmColors.SecondaryText"):
    if required not in row_src_1431:
        errors.append(f"1.4.31 row element missing: {required}")
for required in ('"بکاپی پیدا نشد" to Warn', "نصب است؛ فعال نیست",
                 "usedOfTotal(server.ramUsedKb",
                 "usedOfTotal(server.diskUsedKb",
                 "RoundedCornerShape(14.dp))",
                 "enabled -> MrmAppColors.Raised"):
    if required not in ui_source:
        errors.append(f"1.4.31 main element missing: {required}")
tokens_1431 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
               /"MrmTokens.kt").read_text()
for required in ("0xFF2E4470", "0xFFB9C6DE", "0xFF241503"):
    if required not in tokens_1431:
        errors.append(f"1.4.31 token missing: {required}")
# 1.4.30: circled areas shrunk again (online badge, hero stats +
# kernel line, resources top row, whole tools section); text already
# at the 12sp floor got tighter line height / lighter weight and a
# smaller badge/row instead of going under 12sp.
for required in ('"مصرف لحظه‌ای منابع"', "fontSize = 13.sp",
                 '"ابزارها"', "lineHeight = 16.sp"):
    if required not in dash_src:
        errors.append(f"1.4.30 circled-area element missing: {required}")
for banned in ("fontSize = 22.sp", "fontSize = 14.sp"):
    if banned in dash_src:
        errors.append(f"1.4.30 oversized circled-area element back: {banned}")
# 1.4.29: dashboard top shrunk again after the phone screenshot
# («آنلاین ... خیلی بزرگه»، «۳ روز و ۲ ساعت خیلی خیلی بزرگه»):
# compact online badge, much smaller uptime hero, smaller header and
# stats, OS name never ellipsised, nothing under 12sp, navy/orange
# and operations untouched.
for required in ("fontSize = 15.sp", "lineHeight = 20.sp",
                 "StatusBadge(statusLabel, status, compact = true)",
                 "fontSize = 20.sp", "lineHeight = 26.sp",
                 "valueMaxLines = 2", "Modifier.weight(1.35f)"):
    if required not in dash_src:
        errors.append(f"1.4.29 compact dashboard-top element missing: {required}")
for banned in ("fontSize = 28.sp", "lineHeight = 38.sp"):
    if banned in dash_src:
        errors.append(f"1.4.29 oversized dashboard-top element back: {banned}")
comp_src_1429 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                 /"MrmComponents.kt").read_text()
for required in ("compact: Boolean = false",
                 "if (compact) 20.dp else 32.dp",
                 "if (compact) 12.dp else MrmIconSizes.Small",
                 "typography.labelSmall"):
    if required not in comp_src_1429:
        errors.append(f"1.4.29 compact badge element missing: {required}")
# 1.4.28: dashboard compacted after the phone screenshot («بازم همه
# چیز بزرگه»): smaller header/hero/resources/tools/dock, readable
# fonts (nothing under 12sp), touch targets stay at least 48dp,
# navy + neon orange kept, operations/SSH untouched.
for required in ("compact = true",
                 "maxLines = 1"):
    if required not in dash_src:
        errors.append(f"1.4.28 compact dashboard element missing: {required}")
for banned in ("fontSize = 40.sp", "fontSize = 32.sp", "height(168.dp)"):
    if banned in dash_src:
        errors.append(f"1.4.28 oversized dashboard element back: {banned}")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", dash_src):
    if float(small) < 12:
        errors.append(f"1.4.28 dashboard font under 12sp: {small}sp")
row_src_1428 = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
                /"MrmListRow.kt").read_text()
for required in ("val CompactHeight = 48.dp", "compact: Boolean = false"):
    if required not in row_src_1428:
        errors.append(f"1.4.28 compact row element missing: {required}")
for required in ("if (compact) 13.sp else 15.sp",
                 "if (compact) 16.sp else 20.sp",
                 "val CompactIconSize = 18.dp"):
    if required not in row_src_1428:
        errors.append(f"1.4.30 compact tool-row element missing: {required}")
dock_src = ui_source.split("fun HorizontalDock", 1)[1].split(
    "fun SurfaceCard", 1)[0]
for required in ("heightIn(min = 48.dp)", "Modifier.size(20.dp)"):
    if required not in dock_src:
        errors.append(f"1.4.28 compact dock element missing: {required}")
# 1.4.27: user-approved dashboard mockup 3 (hero uptime, three stats,
# snapshot resource bars from measured data only — no invented CPU
# history) and the whole app recoloured dark navy + neon orange
# instead of emerald on graphite, through the design tokens and the
# legacy palette alike. Warning stays yellow, error red, and status
# always pairs icon + label.
tokens_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
              /"MrmTokens.kt").read_text()
for required in ("0xFF060B18", "0xFF0D1730", "0xFF14213F", "0xFFFF9A3C",
                 "0xFF2E4470", "0xFFB9C6DE"):
    if required not in tokens_src:
        errors.append(f"1.4.27 navy/orange token missing: {required}")
for banned in ("0xFF20B982", "0xFF28C98B", "0xFF0E2E21", "0xFF0B0D0F",
               "0xFF14171A", "DashboardResourceRing", "DashboardStatusCard"):
    if banned in main or banned in dash_src or banned in tokens_src:
        errors.append(f"1.4.27 old green/ring element back: {banned}")
for required in ("fun DashboardHero", "fun DashboardResourceBar",
                 "زمان روشن بودن سرور", "مصرف لحظه‌ای",
                 "hostLabel: String", "نشانی سرور"):
    if required not in dash_src:
        errors.append(f"1.4.27 dashboard element missing: {required}")
for required in ("DashboardHero(", 'hostLabel = "${server.host}:${server.port}"'):
    if required not in ui_source:
        errors.append(f"1.4.27 dashboard wiring missing: {required}")
# 1.4.26: unified list rows for panels, tunnels and dashboard tools
# via shared MrmListRow/MrmListCard/MrmRowDivider/InstallBadge:
# 56dp row, 16dp padding, 22dp icon, 15sp bold title, 13sp subtitle,
# zero gap + 1dp #262C31 divider, parent card 14dp #14171A, uniform
# install badge, and no font under 12sp in the three sections.
row_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
           /"MrmListRow.kt").read_text()
for required in ("fun MrmListRow", "fun MrmListCard", "fun MrmRowDivider",
                 "fun InstallBadge", "val Height = 56.dp",
                 "val HorizontalPadding = 16.dp", "val IconSize = 22.dp",
                 "val DividerThickness = 1.dp", "MrmColors.Border",
                 "MrmColors.PrimaryContainer", "MrmColors.Primary",
                 "MrmColors.ElevatedSurface", "MrmColors.SecondaryText",
                 "else 15.sp", "else 13.sp", "fontSize = 12.sp",
                 "FontWeight.Bold", "else MrmRowStyles.Height"):
    if required not in row_src:
        errors.append(f"1.4.26 shared row element missing: {required}")
for section_dir in ("panels", "tunnels", "dashboard"):
    section_src = ""
    for section_file in sorted(
            (root/"app/src/main/java/com/mrm/server/ui"/section_dir).glob("*.kt")):
        section_src += section_file.read_text()
    for required in ("MrmListRow(", "MrmListCard", "MrmRowDivider"):
        if required not in section_src:
            errors.append(
                f"1.4.26 {section_dir} must use shared row: {required}")
    for line in section_src.splitlines():
        # mono/terminal text keeps 11sp: the user endorsed that exception in
        # phase B, and a command line rendered at 12sp wraps into noise.
        if "Mono" in line:
            continue
        for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", line):
            if float(small) < 12:
                errors.append(
                    f"1.4.26 {section_dir} font under 12sp: {small}sp")
for small in re.findall(r"fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp", row_src):
    if float(small) < 12:
        errors.append(f"1.4.26 shared row font under 12sp: {small}sp")
for required in ("showDivider = panelIndex != visiblePanels.lastIndex",
                 "showDivider = tunnelIndex != visibleTunnels.lastIndex",
                 "MrmListCard {"):
    if required not in ui_source:
        errors.append(f"1.4.26 row wiring missing: {required}")
# 1.4.25: «بیشتر» rebuilt on the user's design system in ui/more:
# three flat 14dp group cards 24dp apart, 56dp rows, 22dp icons,
# 15sp bold title / 13sp secondary subtitle, #262C31 border,
# faint emerald ripple, no text under 12sp, navigation unchanged.
more_ui_dir = root/"app/src/main/java/com/mrm/server/ui/more"
more_ui_src = ""
for more_file in sorted(more_ui_dir.glob("*.kt")):
    more_ui_src += more_file.read_text()
for required in ("fun MorePage", "fun MoreGroup", "fun MoreRow", "@Preview",
                 "MrmColors.Background", "MrmColors.Surface", "MrmColors.Border",
                 "MrmColors.Primary", "MrmColors.SecondaryText",
                 "MrmShapes.Card", "MrmSpacing.SectionGap",
                 "MrmIconSizes.Medium", "heightIn(min = 56.dp)",
                 "fontSize = 20.sp", "fontSize = 15.sp", "fontSize = 13.sp",
                 "ripple(color = MrmColors.Primary",
                 "سرورها", "انتخاب، افزودن و ویرایش سرورها",
                 "ترمینال پیشرفته", "اجرای دستور روی سرور انتخاب‌شده",
                 "تنظیمات", "قفل اپ، هشدارها و تنظیمات"):
    if required not in more_ui_src:
        errors.append(f"1.4.25 more element missing: {required}")
if "MorePage(onServers = onServers" not in main:
    errors.append("1.4.25 more wiring missing: MorePage")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "fontSize = 11.sp", "fontSize = 10.sp"):
    if banned in more_ui_src:
        errors.append(f"1.4.25 more must stay flat/readable, found: {banned}")
# 1.4.24 compact files top (user-approved mockup): header+server
# card merged into one row (name once, IP/address shown per explicit
# user request, status badge), thin disk strip, path only in the
# breadcrumb, counts once as folders/files in the breadcrumb row.
# 1.4.23 premium files polish on the 1.4.22 phase-5 page:
# compact cards, bright type tiles, neutral sort chips (emerald only
# for the primary action), LTR breadcrumb order, hidden-name bidi.
# 1.4.22 Design System phase 5: files page rebuilt from phase-1
# tokens/components in ui/files (reference-inspired, not copied; the
# app dock stays), honest listing data only (no invented folder item
# counts), search/sort/hidden filter, breadcrumb, bottom action bar
# with irreversible delete confirmation, SSH/SFTP/operations unchanged.
files_ui_dir = root/"app/src/main/java/com/mrm/server/ui/files"
files_ui_src = ""
for files_file in sorted(files_ui_dir.glob("*.kt")):
    files_ui_src += files_file.read_text()
for required in ("fun FilesHeader", "fun FileDiskBar", "fun FileSearchBar",
                 "fun FileSortRow", "fun FileBreadcrumb", "fun FileEntryCard",
                 "fun FileActionBar", "fun FileClipboardBar",
                 "fun FileTransferCard", "fun FilesEmptyState", "@Preview",
                 "PremiumCard", "PrimaryButton", "StatusBadge",
                 "SectionHeader", "EmptyState", "ProgressIndicator",
                 "MrmColors.Background", "MinTouchTarget",
                 "R.string.files_header_title", "R.string.files_new_action",
                 "R.string.files_hidden_chip", "R.string.files_preview_disk",
                 "PersianFormat.mixed(entry.name)",
                 "PersianFormat.fileListMeta(entry.modifiedEpochSeconds)",
                 "fileEntryIcon(entry), contentDescription = null"):
    if required not in files_ui_src:
        errors.append(f"1.4.22 files element missing: {required}")
for required in ("FilesHeader(", "FileDiskBar(", "FileSearchBar(",
                 "FileSortRow(", "FileBreadcrumb(", "FileEntryCard(",
                 "FileActionBar(", "FileClipboardBar(", "FileTransferCard(",
                 "FilesEmptyState(", "LoadingState(", "ErrorState(",
                 "ConfirmationDialog(", "برگشتی ندارد",
                 "uploadLauncher.launch(arrayOf(\"*/*\"))",
                 "downloadLauncher.launch(entry.name)"):
    if required not in ui_source:
        errors.append(f"1.4.22 files wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2", "192.168.1.100",
               "مورد در پوشه", "مسیر فعلی", "سرور مقصد",
               "مورد در این پوشه"):
    if banned in files_ui_src:
        errors.append(f"1.4.22 files must stay flat/honest, found: {banned}")
for required in ("hostLabel = \"${server.host}:${server.port}\"",
                 "countLabel = currentListing?.let",
                 "پوشه · ", "FileDiskBar("):
    if required not in ui_source:
        errors.append(f"1.4.24 compact files top wiring missing: {required}")
# 1.4.21: tunnels installed outside MRM (BackPack's own units) are
# detected from the real unit list; manage actions use that unit.
for required in ("fun detectedUnits", "fun isInstalled", "fun primaryUnit",
                 "backpack", "list-unit-files --type=service"):
    if required not in model_src:
        errors.append(f"1.4.21 external tunnel detection missing: {required}")
# 1.4.20 Design System phase 4: tunnels page rebuilt from phase-1
# tokens/components in ui/tunnels, honest install states (the probe
# only reports existing units, never Running/Stopped/Failed),
# search+filter, wizard/manage behaviour unchanged, other pages
# untouched.
tunnels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/tunnels"
tunnels_ui_src = ""
for tunnels_file in sorted(tunnels_ui_dir.glob("*.kt")):
    tunnels_ui_src += tunnels_file.read_text()
for required in ("enum class TunnelFilter", "fun TunnelsHeader",
                 "fun TunnelServerCard", "fun TunnelFilterRow",
                 "fun TunnelCard", "fun TunnelMetaLine",
                 "fun TunnelsEmptyState", "@Preview", "PremiumCard",
                 "StatusBadge", "EmptyState",
                 "MrmColors.Background", "MinTouchTarget",
                 "نصب است", "نصب نیست", "بررسی نشده",
                 "بدون پورت ورودی"):
    if required not in tunnels_ui_src:
        errors.append(f"1.4.20 tunnels element missing: {required}")
for required in ("TunnelsHeader(", "TunnelServerCard(", "TunnelFilterRow(",
                 "TunnelCard(", "TunnelMetaLine(", "TunnelsEmptyState(",
                 "TunnelFilter.INSTALLED", "TunnelFilter.INSTALLABLE",
                 "precheck == null", "LoadingState(", "ErrorState("):
    if required not in ui_source:
        errors.append(f"1.4.20 tunnels wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2",
               "در حال اجرا است", "متوقف است", "ناموفق است"):
    if banned in tunnels_ui_src:
        errors.append(f"1.4.20 tunnels must stay flat/honest, found: {banned}")
# 1.4.19 Design System phase 3: panels page rebuilt from phase-1
# tokens/components in ui/panels, honest install states, search+filter,
# wizard/precheck/manage behaviour unchanged, other pages untouched.
panels_ui_dir = root/"app/src/main/java/com/mrm/server/ui/panels"
panels_ui_src = ""
for panels_file in sorted(panels_ui_dir.glob("*.kt")):
    panels_ui_src += panels_file.read_text()
for required in ("enum class PanelFilter", "fun PanelsHeader",
                 "fun PanelServerCard", "fun PanelFilterRow",
                 "fun PanelCard", "fun PanelMetaLine",
                 "fun PanelsEmptyState", "@Preview", "PremiumCard",
                 "StatusBadge", "SectionHeader", "EmptyState",
                 "MrmColors.Background", "MinTouchTarget",
                 "نصب است", "نصب نیست", "بررسی نشده"):
    if required not in panels_ui_src:
        errors.append(f"1.4.19 panels element missing: {required}")
for required in ("PanelsHeader(", "PanelServerCard(", "PanelFilterRow(",
                 "PanelCard(", "PanelMetaLine(", "PanelsEmptyState(",
                 "PanelFilter.INSTALLED", "PanelFilter.INSTALLABLE",
                 "server.panelChecked", "panelTypeLabel(LocalContext.current, panel.id)",
                 "ConfirmationDialog(", "ErrorState("):
    if required not in ui_source:
        errors.append(f"1.4.19 panels wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2"):
    if banned in panels_ui_src:
        errors.append(f"1.4.19 panels must stay flat/honest, found: {banned}")
# 1.4.18 screenshot round: bidi Latin tokens stay whole, no health
# score, no ring explanation, one online/backup/up-to-date message,
# upgrade not primary when nothing to install, stale health labelled.
for banned in ("امتیاز سلامت", "امتیاز ${", "درصد پردازنده میانگین",
               "۰ آپدیت · در حال بررسی", "تغییری برای اعمال نیست"):
    if banned in main:
        errors.append(f"1.4.18 banned wording back: {banned}")
for required in ("بررسی قدیمی است", "nothingToInstall",
                 "کاری لازم نیست",
                 "takeUnless { probing }", "if (scheduleDirty) OutlinedButton"):
    if required not in ui_source:
        errors.append(f"1.4.18 fix missing: {required}")
# 1.4.17 pre-phase-3 dashboard fixes: slim header (name + status only,
# address/OS only in the status card), honest SSH response-time label
# (not ping), CPU percent vs 1-minute load distinguished, health row
# with real severity counts/check time/coverage, update vs upgrade
# wording explicit, Fail2Ban spelling locked everywhere.
for required in ("زمان پاسخ SSH (تقریبی)", "بار ۱ دقیقه‌ای",
                 "مشکل جدی", "پوشش بررسی",
                 "آپدیت یعنی تازه‌کردن فهرست بسته‌ها",
                 "این آپگرید است، نه آپدیت"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.17 dashboard fix missing: {required}")
# (1.4.27 mockup 3 superseded the slim-header rule: the address
# lives in the header now, once, and not in the hero.)
for banned in ("Ban2Fail", "تأخیر اتصال"):
    if banned in main or banned in dash_src:
        errors.append(f"1.4.17 banned wording back: {banned}")
# 1.4.16 Design System phase 2: dashboard rebuilt from phase-1 tokens/
# components in ui/dashboard, real data only, same sheet behaviour,
# other pages untouched.
for required in ("fun DashboardHeader", "fun DashboardHero",
                 "fun DashboardResourcesCard", "fun DashboardResourceBar",
                 "fun DashboardToolsCard", "data class DashboardTool",
                 "@Preview", "MrmColors.Background", "PremiumCard",
                 "StatusBadge", "LoadingState", "ErrorState",
                 "زمان روشن بودن سرور", "نشانی سرور", "آخرین آمار",
                 "مصرف لحظه‌ای"):
    if required not in dash_src:
        errors.append(f"1.4.16 dashboard element missing: {required}")
for required in ("DashboardHeader(", "DashboardHero(", "DashboardToolsCard(",
                 "ResourcesSummary(server)", "MrmTheme(",
                 "openToolSheet(ToolSheet.UPDATE)", "openToolSheet(ToolSheet.OPTIMIZE)",
                 "openToolSheet(ToolSheet.FIREWALL)", "openToolSheet(ToolSheet.SERVICES)",
                 "openToolSheet(ToolSheet.HEALTH)", "openToolSheet(ToolSheet.BACKUP)"):
    if required not in ui_source:
        errors.append(f"1.4.16 dashboard wiring missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass",
               "203.0.113", "198.51.100", "192.0.2"):
    if banned in dash_src:
        errors.append(f"1.4.16 dashboard must stay flat/honest, found: {banned}")
# 1.4.15 Design System phase 1: tokens + base components + preview in
# ui/designsystem, exact approved palette, no page restyle yet.
ds_dir = root/"app/src/main/java/com/mrm/server/ui/designsystem"
ds_src = ""
for ds_file in sorted(ds_dir.glob("*.kt")):
    ds_src += ds_file.read_text()
for required in ("0xFF060B18", "0xFF0D1730", "0xFF14213F", "0xFFFF9A3C",
                 "0xFFFFC65C", "0xFFE45D66", "0xFFF4F5F6",
                 "0xFFB9C6DE", "object MrmColors", "object MrmSpacing",
                 "object MrmShapes", "object MrmElevation",
                 "object MrmIconSizes", "object MrmButtonStyles",
                 "object MrmCardStyles", "object MrmInputStyles",
                 "MrmStatusIndicators", "fun mrmTypography",
                 "fun PremiumCard", "fun PrimaryButton", "fun SecondaryButton",
                 "fun IconButton", "fun StatusBadge", "fun SectionHeader",
                 "fun MetricCard", "fun ProgressIndicator", "fun LoadingState",
                 "fun EmptyState", "fun ErrorState", "fun ConfirmationDialog",
                 "fun MrmTheme", "@Preview", "MinTouchTarget = 48.dp"):
    if required not in ds_src:
        errors.append(f"1.4.15 design system element missing: {required}")
for banned in ("Brush.verticalGradient", "Brush.radialGradient", "Glass"):
    if banned in ds_src:
        errors.append(f"1.4.15 design system must stay flat, found: {banned}")
# 1.4.14 UX/accessibility pass on the ten screenshots: percent sign
# locked after digits, OS name one LTR phrase, one-line ring detail,
# confirm disabled+labelled while probing, risk stated once, equal
# bottom buttons, retry+cause on update failure, zero updates never
# a warning, upgrade is the primary action, warning triangle icons,
# elapsed/progress labelled, one labelled back path, panel chip is
# status text, proportional ring arc, cores folded into the label.
for required in ("usedOfTotal", "latinPhrase", "نصب است",
                 "در حال بررسی وضعیت…", "قبل از شروع بدان",
                 "تلاش دوباره", "علت: $status", "پیشرفت تقریبی",
                 "زمان سپری‌شده", "مدت اجرا", "Icons.Default.Warning",
                 "برگشت به فهرست دکمه‌ها", "animated.coerceAtLeast(0.02f)",
                 "سرور به‌روز است · آخرین بررسی ذخیره شده",
                 "heightIn(min = 52.dp)"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.14 UX element missing: {required}")
for banned in ("هنوز هیچ بسته‌ای نصب نشده است", "تأیید آپگرید کامل\"" ):
    if banned in main:
        errors.append(f"1.4.14 UX duplicate back in UI: {banned}")
# 1.4.13 UX/accessibility pass on the server-tools screenshot:
# sheet content keeps safe bottom padding so the primary action is
# never clipped by the gesture bar; resource details wrap fully
# (no ellipsis); the OS name keeps LTS on its own line group via
# non-breaking spaces; an up-to-date server shows no zero metrics;
# percent reads «۳۰٪»; muted/accent contrast raised; rings expose
# a Persian contentDescription.
for required in (".navigationBarsPadding()",
                 "bottom = 24.dp",
                 "overview.kind != UpdateOverviewKind.UP_TO_DATE",
                 "latinPhrase",
                 "contentDescription = buildString",
                 "MrmAppColors.TextMuted", "MrmAppColors.CardTextMuted"):
    if required not in ui_source and required not in dash_src:
        errors.append(f"1.4.13 UX element missing: {required}")
detail = ui_function("ServerDetailScreen")
# All six home tools use the same sheet; sections retain their controls,
# hidden background keeper and shared status without navigating away.
for sheet in ("UPDATE", "OPTIMIZE", "FIREWALL", "SERVICES", "HEALTH", "BACKUP"):
    if not re.search(rf'openToolSheet\(ToolSheet\.{sheet}\)', detail):
        errors.append(f"home tool must open the shared sheet: {sheet}")
for required in ("ToolSheet.SERVICES, ToolSheet.HEALTH, ToolSheet.BACKUP ->",
                 "key(sheet)", "ServerToolSection(", "sheetSectionBusy", "sheetTask != null || sheetSectionBusy",
                 "if (toolSheet == sheet) sheetSectionBusy = busy", "onReportChange = { latestHealth = it }",
                 "onUpdatesChange = ::recordUpdates", "maintenanceRefreshRequest++",
                 "sheetTask?.let { task ->", "LaunchedEffect(sheetVisible, toolSheet)"):
    if required not in detail:
        errors.append(f"shared server tool section behavior missing: {required}")
if re.search(r'\b(?:serviceStatus|problemStatus|backupStatus)\.first,\s*on(?:Services|Health|Backup)', detail):
    errors.append("services, health and backup must not navigate away from home")
for status in ("serviceStatus", "problemStatus", "backupStatus"):
    declaration = re.search(rf'^\s*val {status} =', detail, re.MULTILINE)
    if not declaration or declaration.start() > detail.find("Box(Modifier.fillMaxSize()"):
        errors.append(f"home tool status must be in scope for both row and sheet: {status}")
for section in ("ServicesLogsSection(", "HealthSection(", "BackupSection("):
    if section in detail:
        errors.append(f"home must delegate section content to the shared sheet: {section}")
section_sheet = ui_source.split("fun ServerToolSection", 1)[1].split("fun ToolGroupRow", 1)[0]
for required in ("ToolSheet.SERVICES -> ServicesLogsSection(", "ToolSheet.HEALTH -> HealthSection(",
                 "ToolSheet.BACKUP -> BackupSection(", "sharedUpdates = sharedUpdates",
                 "onUpdatesChange = onUpdatesChange", "onReportChange = onReportChange"):
    if required not in section_sheet:
        errors.append(f"shared server tool section wiring missing: {required}")
if section_sheet.count("autoLoad = true, onBusyChange = onBusyChange") != 2:
    errors.append("services and backup must preserve auto-load and busy reporting inside the sheet")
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
# assembleDebugAndroidTest is the test APK, not a debug release: it is allowed.
if re.search(r"\bassembleDebug\b(?!AndroidTest)", workflow) or "MRM-Server-debug-APK" in workflow:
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
    if required not in ui_source:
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
for required in ("fun ToolGroupRow", "fun ServicesLogsSection",
                 "آپدیت و آپگرید با هم", "سرویس‌ها و لاگ‌ها",
                 "نگهداری سرور", "ترمینال پیشرفته",
                 "زمان روشن بودن", "فضای دیسک", "وضعیت رم"):
    if required not in ui_source:
        errors.append(f"graphical UI missing: {required}")
maint = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("PACKAGE_REFRESH", '"package-refresh", "آپدیت"', "آپگرید سرور",
                 "package lists refreshed; nothing installed"):
    if required not in maint:
        errors.append(f"update/upgrade split missing: {required}")
if 'listOf("uptime", "df -h /", "free -h"' in main:
    errors.append("terminal presets must be Persian-labelled, not raw commands")

# Graphical file manager: full file operations, SFTP streaming with
# progress/cancel and sudo chunk fallback for system files. (The 1.2.0
# living-core home was replaced by the action-first home in 1.3.0.)
for required in ("fun ToolGroupRow", "fun MoreScreen", "fun ResourcesSummary",
                 "updatesAvailable", "بسته آماده است",
                 "FileManagerScreen",
                 "چسباندن", "پوشهٔ تازه",
                 "combinedClickable",
                 "CreateDocument", "OpenDocument",
                 "downloadFile", "uploadFile", "cancelTransfer"):
    if required not in ui_source:
        errors.append(f"living-core/file-manager UI missing: {required}")
for res_name in ("dock_tools", "dock_panels", "dock_tunnels", "dock_files", "dock_more"):
    if f"R.string.{res_name}" not in ui_source:
        errors.append(f"section label missing: {res_name}")
for label in ("آپدیت و آپگرید", "فایروال و Fail2Ban"):
    if f'"{label}"' not in ui_source:
        errors.append(f"section label missing: {label}")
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
if "var latestHealth by remember(server.id)" not in ui_source:
    errors.append("latestHealth must be mutable delegated state")
if "val latestHealth = remember" in ui_source:
    errors.append("latestHealth is reassigned by HealthSection; "
                  "it cannot be a val")

# Home declutter (phone screenshot 2026-12-23): health, services and
# backup share the tool sheet from home; standalone routes remain for
# restored screens. One shared pending-update count feeds home/health/
# maintenance/worker, and delete moved into the overflow menu
# (muted at first; red-labelled since page-02, 2026-12-29).
home = ui_function("ServerDetailScreen")
for required in ("openToolSheet(ToolSheet.UPDATE)", "DashboardToolsCard(", "ResourcesSummary(server)",
                 "sharedUpdates?.count", "onMaintenance", "DropdownMenu(",
                 "Icons.Default.MoreVert", '"حذف سرور", color = MrmColors.Error'):
    if required not in home:
        errors.append(f"decluttered home missing: {required}")
for required in ("Screen.HEALTH", "Screen.SERVICES", "Screen.MAINTENANCE",
                 "Screen.BACKUP", "fun ServerSectionPage",
                 "autoLoad = true,\n                                onBusyChange = { sectionBusy = it }",
                 "onBusyChange = { sectionBusy = it }",
                 "autoLoad = true,"):
    if required not in ui_source:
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
    if required not in ui_source:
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
                 "آخرین شمار مشترک",
                 "vault.remove(HealthKeys.latest(profile.id))",
                 "UpdateCountCodec.newer("):
    if required not in ui_source:
        errors.append(f"1.2.1 audit fix missing: {required}")
if "fun newer(" not in health_src2:
    errors.append("shared count must reject stale-probe overwrites")
if "current.host != server.host" not in worker_src3:
    errors.append("worker must re-validate endpoint identity before persisting")

# 1.2.2 screenshot round (2026-12-24): online not clipped, metric
# order, sort chips fit, file rows date-only, graphical catalogs.
for required in ("آنلاین", "fun CatalogTile", "panelIcon(panel.id)",
                 "tunnelIcon(tunnel.category)", "روی این سرور فعال است",
                 "روی این سرور نصب است"):
    if required not in ui_source:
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
for required in ("جزئیات سرور و بسته‌ها",
                 "منابع بسته‌های منتظر"):
    if required not in ui_source:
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
for required in ("در حال انجام:", "نمایش لاگ کامل", "آپدیت‌های آماده: قبل",
                 "از فهرست آپدیت خارج شدند", "تازه به فهرست آپدیت اضافه شدند",
                 # Phase 2 (CR-01): the entry probe is now also gated on
                 # "no operation running" (so a rebuild cannot wipe a live
                 # operation), but it must still skip PACKAGE_REFRESH.
                 "autoLoad && running == null", "!(focusTask == MaintenanceTask.PACKAGE_REFRESH && focusStartPending)", "probeNow(password, afterTask = true)",
                 "MaintenanceFeedback.phase(task, log)"):
    if required not in ui_source:
        errors.append(f"1.3.1 maintenance feedback UI missing: {required}")
maint131 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("data class MaintenanceOperationResult", "object MaintenanceFeedback",
                 "fun phase(", "fun result(", "tail -n 160"):
    if required not in maint131:
        errors.append(f"1.3.1 maintenance feedback model missing: {required}")
maint_ui = ui_source.split("fun MaintenanceSection", 1)[1].split(
    "fun BackupSection", 1)[0]
if "if (autoLoad && state == null) probe()" in maint_ui:
    errors.append("maintenance entry must always re-probe, not trust cache")

# 1.3.2 phased/kept-back updates: read-only apt simulations separate
# installable, Ubuntu-phased and kept-back packages; full-upgrade is a
# separate explicit-warning action and is blocked when its simulation
# removes packages or when only phased packages remain.
for required in ("بسته‌های مرحله‌ای",
                 "بسته‌های نگه‌داشته‌شده",
                 "چرا مرحله‌ای‌ها می‌مانند؟",
                 "چرا نگه‌داشته‌شده‌ها می‌مانند؟",
                 "هنوز مرحله‌ای مانده‌اند",
                 "هنوز به‌خاطر وابستگی تازه نگه داشته شده‌اند"):
    if required not in ui_source:
        errors.append(f"1.3.2 phased/kept-back UI missing: {required}")
maint132 = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
for required in ("enum class UpdateDisposition", "FULL_UPGRADE",
                 "apt-get -s -o Debug::NoLocking=true upgrade",
                 "apt-get -s -o Debug::NoLocking=true full-upgrade",
                 "deferred due to phasing", "packages have been kept back",
                 "update_deferred=", "full_removed_package=",
                 "هشدار صریح", "مرحله‌بندی اوبونتو را دور نمی‌زند",
                 "simulation now removes or downgrades packages; refusing"):
    if required not in maint132:
        errors.append(f"1.3.2 phased/kept-back model missing: {required}")
probe132 = maint132.split("object MaintenanceProbe", 1)[1].split(
    "object MaintenanceRun", 1)[0]
for banned in ("apt-get update", "apt-get install", "apt-get -y"):
    if banned in probe132:
        errors.append(f"1.3.2 probe simulation must stay read-only: {banned}")

# Stage 1 follow-up (2026-12-25, his order): no action card, animated
# resource rings, update drawer with apt update / apt upgrade / both.
for banned in ("الان این کار رو بکن", "fun HomeActionCard"):
    if banned in main:
        errors.append(f"removed action card must stay removed: {banned}")
for required in ("fun SheetTaskButton", "apt update", "apt upgrade",
                 "آپدیت و آپگرید با هم", "focusTask",
                 "enum class ToolSheet", "ToolSheet.OPTIMIZE",
                 "ToolSheet.FIREWALL", "MaintenanceTask.BBR",
                 "MaintenanceTask.TIME_SYNC", "MaintenanceTask.FAIL2BAN",
                 "MaintenanceTask.UFW", "وضعیت بررسی نشده"):
    if required not in ui_source:
        errors.append(f"stage-1 follow-up UI missing: {required}")
for required in ("animateFloatAsState", "DashboardResourceBar",
                 "fillMaxWidth(animated"):
    if required not in dash_src:
        errors.append(f"resource snapshot bar missing: {required}")
maint_new = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
if "UPDATE_AND_UPGRADE" not in maint_new:
    errors.append("combined update+upgrade task missing")

# UI regression (1.4.22): upload lives in the files action bar; the
# launcher wiring and busy/listing gating stay in FileManagerScreen.
file_ui = ui_function("FileManagerScreen")
if 'onUpload = { uploadLauncher.launch(arrayOf("*/*")) }' not in file_ui:
    errors.append("file upload action missing from UI")
if "enabled = !busy && currentListing != null" not in file_ui:
    errors.append("file actions must stay gated on busy/listing state")

badge = ui_source.split("fun PanelBadge", 1)[1].split("fun PanelDetail", 1)[0]
if not re.search(r'maxLines\s*=\s*Int\.MAX_VALUE\b', badge):
    errors.append("status badges must allow all lines so long Persian labels do not clip")
if not re.search(r'softWrap\s*=\s*true\b', badge):
    errors.append("status badges must wrap at word boundaries")
if not re.search(r'widthIn\(\s*max\s*=\s*(?:12[0-9]|1[3-5][0-9]|160)\.dp\s*\)', badge):
    errors.append("status badges must cap width so adjacent names keep space")

# Disabled controls are exempt from WCAG, but the upload label should still
# be readable. These are the same tokens used by the button in both states.
def contrast(foreground, background):
    def luminance(name):
        value = app_color(name)
        if value is None:
            return None
        digits = value[-6:]   # 0xAARRGGBB -> RRGGBB
        rgb = [int(digits[i:i + 2], 16) / 255 for i in (0, 2, 4)]
        linear = [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in rgb]
        return .2126 * linear[0] + .7152 * linear[1] + .0722 * linear[2]
    fg, bg = luminance(foreground), luminance(background)
    if fg is None or bg is None:
        return None
    lighter, darker = sorted((fg, bg), reverse=True)
    return (lighter + .05) / (darker + .05)

for foreground, background in (("Muted", "Raised"), ("AccentInk", "Accent")):
    ratio = contrast(foreground, background)
    if ratio is None or ratio < 4.5:
        errors.append(f"file upload contrast too low: {foreground} on {background}")

# Shared UI foundation: one dark-navy page background and one header shell.
for required in ("private val AppBackgroundTop = MrmAppColors.GradientTop",
                 "private val AppBackgroundBottom = MrmAppColors.GradientBottom",
                 "val AppBackground = Brush.verticalGradient(",
                 "listOf(AppBackgroundTop, AppBackgroundBottom)",
                 "background = AppBackgroundBottom"):
    if required not in ui_source:
        errors.append(f"shared page background missing: {required}")
if app_color("AppBackgroundTop") != "0xFF0A1428":
    errors.append("the shared page background must stay the approved navy")
if main.count("Brush.verticalGradient(") != 1 or "Brush.radialGradient(" in main:
    errors.append("page backgrounds must use the single shared gradient")
if ".background(Bg)" in main or "Color(0xFF0D1117)" in main:
    errors.append("old neutral page backgrounds must not return")
root_ui = main.split("fun MrmServerApp", 1)[1].split("fun HorizontalDock", 1)[0]
if "fillMaxSize().background(AppBackground)" not in root_ui:
    errors.append("root page background must use the shared gradient")

for name in ("CorruptSecurityLockScreen", "LockScreen"):
    if ".background(AppBackground)" not in ui_function(name):
        errors.append(f"{name} must use the shared page background")
for name in ("ServerSectionPage", "ServerDetailScreen", "FileManagerScreen"):
    if re.search(r'Brush\.(radialGradient|verticalGradient)\(', ui_function(name)):
        errors.append(f"{name} must not define a separate page background")

header = ui_function("AppPageHeader")
for required in ("heightIn(min = 48.dp)", "RoundedCornerShape(16.dp)",
                 "Icons.Default.ArrowForward", "LivingRaised", "LivingLine",
                 "AppHeaderTitle(title, compact = compact)", "maxLines = 2"):
    if required not in header:
        errors.append(f"shared page header missing: {required}")
title_style = ui_function("AppHeaderTitle")
for required in ("MaterialTheme.typography.headlineLarge", "MaterialTheme.typography.headlineMedium",
                 "maxLines = 2", "TextAlign.Center", "TextAlign.Start"):
    if required not in title_style:
        errors.append(f"shared header title missing: {required}")
for required in ("headlineLarge = style(24, 34, FontWeight.Bold)",
                 "headlineMedium = style(20, 30, FontWeight.Bold)"):
    if required not in ui_source:
        errors.append(f"shared header type scale missing: {required}")
for name, required in (("AddServerScreen", "backEnabled = !testing"),
                       ("TerminalScreen", "backEnabled = !running"),
                       ("ServerSectionPage", "backEnabled = backEnabled")):
    if required not in ui_function(name):
        errors.append(f"{name} must preserve its header back state")
for name, required in (("AddServerScreen", "if (!testing) requestBack()"),
                       ("TerminalScreen", "if (!running) onBack()"),
                       ("ServerSectionPage", "BackHandler(enabled = backEnabled)")):
    if required not in ui_function(name):
        errors.append(f"{name} must preserve its system-back behavior")
for name in ("ServersScreen", "EmptyServersScreen", "AddServerScreen", "ServerSectionPage",
             "TerminalScreen",
             "SettingsScreen", "PasarGuardWizard",
             "ThreeXUiWizard", "GenericPanelWizard", "TunnelWizard"):
    if "AppPageHeader(" not in ui_function(name):
        errors.append(f"{name} must use the shared page header")
for name in ("PasarGuardWizard", "ThreeXUiWizard", "GenericPanelWizard", "TunnelWizard"):
    wizard = ui_function(name)
    for required in ("compact = true", "backEnabled = step != WizardStep.INSTALLING",
                     "WizardStep.PRECHECK, WizardStep.RESULT -> closeWizard()"):
        if required not in wizard:
            errors.append(f"{name} must keep its header and install-time back behavior: {required}")
for name in ("CorruptSecurityLockScreen", "LockScreen"):
    if "AppHeaderTitle(" not in ui_function(name):
        errors.append(f"{name} must use the shared title style")

android_theme = (root/"app/src/main/res/values/themes.xml").read_text()
for name, value in (("windowBackground", "#0A1428"), ("statusBarColor", "#0A1428"),
                    ("navigationBarColor", "#060B18")):
    if f'<item name="android:{name}">{value}</item>' not in android_theme:
        errors.append(f"Android theme must match the shared background: {name}")
for foreground in ("TextPrimary", "LivingMuted"):
    ratio = contrast(foreground, "AppBackgroundTop")
    if ratio is None or ratio < 4.5:
        errors.append(f"shared header contrast too low: {foreground} on AppBackgroundTop")

# Typography: one compact Persian scale and relative line height for plain Text.
for required in ("androidx.compose.ui.unit.em", "lineHeight = 1.5.em",
                 "bodyMedium = style(13, 20, FontWeight.Normal)",
                 "displayLarge = style(32, 42, FontWeight.Bold)"):
    if required not in ui_source:
        errors.append(f"shared typography missing: {required}")
manual_sizes = {int(size) for size in re.findall(r'fontSize\s*=\s*(\d+)\.sp', main)}
allowed_sizes = {11, 12, 13, 14, 15, 16, 18, 20, 24, 28, 32}
if not manual_sizes <= allowed_sizes:
    errors.append(f"text sizes outside the shared scale: {sorted(manual_sizes - allowed_sizes)}")
for required in ("fun DashboardResourceBar",
                 "softWrap = true", "contentDescription = buildString"):
    if required not in dash_src:
        errors.append(f"resource detail typography missing: {required}")

# Shared controls: 10dp fields/buttons, 12dp ordinary cards and 48dp touch targets.
for required in ("val AppControlShape = MrmAppShapes.Control",
                 "val AppCardShape = MrmAppShapes.Card",
                 "small = AppControlShape", "medium = AppCardShape"):
    if required not in ui_source:
        errors.append(f"shared control shape missing: {required}")
for name in ("Button", "OutlinedButton", "TextButton"):
    control = ui_function(name)
    for required in ("shape: Shape = AppControlShape", "modifier.heightIn(min = 48.dp)",
                     f"androidx.compose.material3.{name}("):
        if required not in control:
            errors.append(f"{name} must use the shared control defaults: {required}")
if "ButtonDefaults.TextButtonContentPadding" not in ui_function("TextButton"):
    errors.append("text buttons must preserve Material's default padding")
for name in ("Field", "PasswordField"):
    if "shape = AppControlShape" not in ui_function(name):
        errors.append(f"{name} must use the shared field shape")
for name in ("SurfaceCard", "SheetTaskButton", "ToolGroupRow", "CatalogTile"):
    if "AppCardShape" not in ui_function(name):
        errors.append(f"{name} must use the shared ordinary-card shape")
for name, required in (("ServerDetailScreen", "AppCardShape"),
                       ("MaintenanceSection", "AppCardShape"),
                       ("ServicesLogsSection", "contentPadding = actionPadding"),
                       ("FileManagerScreen", "FileActionBar(")):
    if required not in ui_function(name):
        errors.append(f"{name} must use shared controls: {required}")
for name in ("ServerDetailScreen", "ServicesLogsSection", "TerminalScreen", "PasarGuardWizard",
             "ThreeXUiWizard", "GenericPanelWizard", "TunnelWizard", "LockScreen"):
    control = ui_function(name)
    if re.search(r'\b(?:height|size)\(\s*(?:40|44|52)\.dp\s*\)', control):
        errors.append(f"{name} must not use smaller or inconsistent interactive targets")
if re.search(r'\bheight\(\s*(?:44|52)\.dp\s*\)', main):
    errors.append("ordinary buttons must use the 48dp touch target")
if re.search(r'\bshape\s*=\s*RoundedCornerShape\(\s*(?:15|999)\.dp\s*\)', main):
    errors.append("ordinary controls must not use separate 15dp or pill shapes")

# Bottom dock: disabled tabs stay legible but clearly differ from enabled tabs.
dock = ui_function("HorizontalDock")
for required in ("!enabled -> if (active) LivingMuted else Faint", "active -> LivingBright",
                 "else -> LivingMuted", "!active -> Color.Transparent", "enabled -> MrmAppColors.Raised",
                 "else -> LivingRaised", "selected = active", "if (!enabled) disabled()",
                 "enabled = enabled", "role = Role.Tab", "onSelect(screen)",
                 "tint = itemColor", "color = itemColor", "icon, null"):
    if required not in dock:
        errors.append(f"bottom dock state missing: {required}")
if "HorizontalDock(screen, enabled = !sectionBusy)" not in root_ui:
    errors.append("bottom dock must keep its section-busy guard")
for foreground, background in (("LivingBright", "AccentSoft"), ("LivingMuted", "LivingRaised"),
                               ("Faint", "LivingRaised")):
    ratio = contrast(foreground, background)
    if ratio is None or ratio < 4.5:
        errors.append(f"bottom dock contrast too low: {foreground} on {background}")

# Servers: status must be visible as text, not communicated by colour alone.
server_list = ui_function("ServersScreen")
for required in ("serverStatusLabel(context, server.status)", "serverStatusColor(server.status)",
                 "StatusDot(server.status)", "PersianFormat.mixed(server.name)",
                 "PersianFormat.mixed(server.panelLabel)"):
    if required not in server_list:
        errors.append(f"server list status or name formatting missing: {required}")
for required in ("R.string.server_status_online", "R.string.server_status_warning",
                 "R.string.server_status_offline", "R.string.server_status_unknown"):
    if required not in ui_function("serverStatusLabel"):
        errors.append(f"server status text missing: {required}")
for foreground in ("Accent", "Warn", "Danger", "Faint"):
    ratio = contrast(foreground, "Surface")
    if ratio is None or ratio < 4.5:
        errors.append(f"server status contrast too low: {foreground} on Surface")

# Home: distinguish a live check, failure and a cached result without inventing data.
home = ui_function("ServerDetailScreen")
for required in ("maintenanceProbeFailed = parsed == null", "maintenanceChecking = true",
                 "maintenanceChecking = false", "mutableStateOf(sharedUpdates != null)",
                 "maintenanceChecking -> PersianFormat.loading(\"در حال بررسی…\") to Muted",
                 "maintenanceProbeFailed -> \"بررسی ناموفق\" to Warn",
                 "updateCountStale -> \"ذخیره‌شده: ", "cachedUpdates.count == 0",
                 "آخرین وضعیت: ${serverStatusLabel(context, server.status)}", "اعداد زیر آخرین نتیجهٔ ذخیره‌شده‌اند.",
                 "updateStatus.first", "updateStatus.second", "ToolSheet.UPDATE -> updateSheetStatus",
                 "updateCountStale = winner.count != updates", "در بررسی قبلی مشکلی نبود"):
    if required not in home:
        errors.append(f"home data freshness missing: {required}")

# Update/upgrade drawer (phone screenshots): navigation is read-only;
# package-changing actions have a separate confirmation and technical
# output is opt-in. The overview exposes evidence and full-upgrade.
for required in ("fun openTask(task: MaintenanceTask, start: Boolean = false)",
                 "openTask(op, start = false)", "sheetFocus.start(task)",
                 "openTask(MaintenanceTask.PACKAGE_REFRESH, start = true)",
                 "openTask(MaintenanceTask.UPDATE, start = true)",
                 "openTask(MaintenanceTask.UPDATE_AND_UPGRADE, start = true)",
                 "openTask(MaintenanceTask.FULL_UPGRADE, start = true)",
                 "focusStartPending = sheetFocus.startPending", "onFocusConsumed",
                 "if (!focusStartPending || focusStarted || running != null)",
                 "if (task.needsUpdateConfirmation || task.needsOptimizeConfirmation || task.needsFirewallConfirmation || task.needsMirrorConfirmation)", "confirm = task", "UpdateConfirmation(",
                 "UpdateOperationCard(", "UpdateOverviewCard(\n            overview,"):
    if required not in ui_source:
        errors.append(f"update drawer safe navigation/confirmation missing: {required}")
if re.search(r'fun openTask\(task: MaintenanceTask, start: Boolean = true\)', main):
    errors.append("viewing an update task must not implicitly execute it")
update_actions = ui_function("UpdateActions")
for required in ("UpdateOverviewCard", 'title = "آپدیت"',
                 "قدم اول؛ فقط فهرست بسته‌ها تازه می‌شود", "آپگرید بسته‌ها", "آپدیت و آپگرید با هم",
                 "آپگرید کامل سرور", "ری‌استارت لازم است"):
    if required not in update_actions:
        errors.append(f"update drawer action/evidence missing: {required}")
if "apt update" in update_actions or "apt upgrade" in update_actions:
    errors.append("raw apt commands must not dominate the update action list")
if 'title = "تازه‌کردن فهرست بسته‌ها"' in main:
    errors.append("the standalone package-list action must be labelled آپدیت")
if 'MaintenanceTask.PACKAGE_REFRESH -> "آپدیت"' not in home:
    errors.append("the update task header must use the same short label")
if "context.getString(R.string.update_button), fontSize = 15.sp" not in ui_function("UpdateUnavailableCard"):
    errors.append("the empty-state refresh button must be labelled آپدیت")
for required in ("الان بسته‌ای برای نصب نیست", "پیشرفته؛ فقط وقتی وابستگی تازه لازم است", "وضعیت نگه‌داشته‌شده‌ها نامعلوم است"):
    if required not in update_actions:
        errors.append(f"update action guidance missing: {required}")
update_confirmation = ui_function("UpdateConfirmation")
for required in ("task.updateHint(state)", "if (!probing && !failed && hint != UpdateTaskHint.NONE)",
                 "UpdateTaskHint.NO_PACKAGES", "UpdateTaskHint.DEFERRED_ONLY", "UpdateTaskHint.FULL_NOT_NEEDED",
                 "UpdateTaskHint.FULL_PHASED", "if (!probing && !failed) state?.let", "if (probing) Row",
                 "else if (failed || state == null)", "blocker == null && !probing && !failed"):
    if required not in update_confirmation:
        errors.append(f"update confirmation guidance/freshness missing: {required}")
if "onRefresh" not in update_confirmation or "if (onRefresh != null) Button" not in ui_function("UpdateUnavailableCard"):
    errors.append("empty update confirmation must offer a direct list refresh")
if "برگشت به فهرست دکمه‌ها" not in home:
    errors.append("confirmation must not repeat the bottom back button")
# Phase 2: the probe's initial state moved into the process-scoped registry
# (CR-01) but must still be derived from the focus task's confirmations.
for required in ("rememberProcessState(\"$maintKey:probing\")",
                 "autoLoad && (focusTask?.needsUpdateConfirmation == true || focusTask?.needsOptimizeConfirmation == true || focusTask?.needsFirewallConfirmation == true || focusTask?.needsMirrorConfirmation == true)",
                 "if (!probing) probe()", "confirmation.updateHint(current) == UpdateTaskHint.NONE && !probing && !failed",
                 "onRefresh = onRefreshTask", "onRefreshTask = { openTask(MaintenanceTask.PACKAGE_REFRESH, start = true) }"):
    if required not in ui_source:
        errors.append(f"update confirmation focus safety missing: {required}")
update_operation = ui_function("UpdateOperationCard")
update_shell = ui_function("OperationCardShell")
for required in ("var logExpanded by remember(task, startedAt) { mutableStateOf(false) }",
                 "if (logExpanded)", "خروجی دستور", "MaintenanceFeedback.updateResultTitle",
                 "زمان سپری‌شده", "if (failed && status != null)"):
    if required not in update_shell:
        errors.append(f"update result/log presentation missing: {required}")
for required in ("آپدیت در حال انجام", "هیچ بسته‌ای نصب یا آپگرید نشد"):
    if required not in update_operation:
        errors.append(f"update result/log presentation missing: {required}")
if update_shell.count("زمان سپری‌شده") != 1:
    errors.append("update operation must show elapsed time once")
for required in ("data class MaintenanceFocus", "val MaintenanceTask.isUpdateTask",
                 "val MaintenanceTask.needsUpdateConfirmation", "enum class UpdateOverviewKind",
                 "fun updateResultTitle", "val unknown: Boolean = false", "enum class UpdateTaskHint",
                 "fun MaintenanceTask.updateHint", "this == UPDATE && state.updatesAvailable == null",
                 "this == UPDATE && state.updatesAvailable == 0", "this == UPDATE && state.updateSimulationKnown",
                 "state.keptBackUpdates == null && state.updatesAvailable != 0"):
    if required not in maint132:
        errors.append(f"update navigation/evidence model missing: {required}")

# Optimization drawer: BBR and time are explicit, own-config-safe and
# distinguish enabled NTP from actual synchronization.
opt_actions = ui_function("OptimizationActions")
for required in ("UpdateUnifiedRow(", "MaintenanceTask.BBR.actionLabel",
                 "همگام‌سازی ساعت", "منطقهٔ زمانی عوض نمی‌شود",
                 "onBbr", "onTime", "بررسی دوباره وضعیت"):
    if required not in opt_actions:
        errors.append(f"optimization drawer actions/status missing: {required}")
opt_confirm = ui_function("OptimizationConfirmation")
for required in ("task.optimizationHint(state)", "OptimizationHint.BBR_EXTERNAL", "OptimizationHint.BBR_UNSUPPORTED",
                 "OptimizationHint.TIME_SYNCED", "OptimizationHint.TIME_UNSUPPORTED", "state != null && blocker == null && !probing && !failed",
                 "R.string.opt_confirm_bbr_enable", "R.string.opt_confirm_ntp_enable", "R.string.opt_cancel_back"):
    if required not in opt_confirm:
        errors.append(f"optimization confirmation safety missing: {required}")
opt_operation = ui_function("OptimizationOperationCard")
for required in ("OptimizationOutcome.PENDING", "OptimizationOutcome.UNVERIFIED", "MaintenanceFeedback.optimizationTitle",
                 "روشن بودن با همگام بودن فرق دارد", "مقدار قبلی معلوم نیست", "بررسی دوباره وضعیت",
                 "var logExpanded by remember(task, startedAt) { mutableStateOf(false) }", "if (logExpanded)"):
    if required not in opt_operation:
        errors.append(f"optimization result evidence missing: {required}")
for required in ("fun recheckOptimization", "focusTask.optimizationHint(current) == OptimizationHint.NONE", "OptimizationConfirmation(",
                 "OptimizationOperationCard("):
    if required not in ui_source:
        errors.append(f"optimization focused wiring missing: {required}")
for required in ("val MaintenanceTask.isOptimizeTask", "val MaintenanceTask.needsOptimizeConfirmation", "enum class OptimizationHint",
                 "enum class OptimizationOutcome", "fun optimizationOutcome", "fun optimizationTitle", "bbrBackupPresent",
                 "ntpEnabled", "timeSyncAvailable", "99-mrm-bbr.conf.mrm-backup", "previous network values unknown; no live value changed",
                 "BBR already active outside our config; nothing changed", "NTP enabled but clock not synchronized yet",
                 "NTPSynchronized", "chronyd.service chrony.service systemd-timesyncd.service"):
    if required not in maint132:
        errors.append(f"optimization model/probe safety missing: {required}")

# Grouped home tools: title and status share a column so long statuses cannot squeeze titles.
tool_row = ui_function("ToolGroupRow")
for required in ("Arrangement.spacedBy(2.dp)", "lineHeight = 20.sp", "lineHeight = 16.sp",
                 "heightIn(min = 56.dp)", "PersianFormat.mixed(subtitle)"):
    if required not in tool_row:
        errors.append(f"home tool row layout missing: {required}")
if tool_row.count("maxLines = 2") < 2:
    errors.append("home tool title and status must both allow two lines")

# File manager: show a clear loading state while the previous listing is still visible.
file_ui = ui_function("FileManagerScreen")
for required in ("if (loading && currentListing != null)", "R.string.files_refreshing",
                 "R.string.files_refreshing_hint"):
    if required not in file_ui:
        errors.append(f"file manager loading feedback missing: {required}")
# 1.4.22: search/breadcrumb/entry presentation lives in ui/files;
# the behaviour (clear search, hidden-only empty state, current
# breadcrumb, mixed-name order, non-repeating icon descriptions)
# is gated there plus its wiring here.
for required in ("val hiddenOnly = search.isBlank() && !showHidden",
                 "entries.all { it.name.startsWith(\".\") }",
                 "R.string.files_empty_hidden",
                 "showHidden = true", "R.string.files_show_hidden_desc",
                 "FileBreadcrumb(", "onCrumb = { load(it) }"):
    if required not in file_ui:
        errors.append(f"file manager search/empty state missing: {required}")
for required in ("trailingIcon = if (value.isNotEmpty())", "R.string.files_clear_search",
                 "horizontalScroll(rememberScrollState())",
                 "R.string.files_current_folder", "PersianFormat.mixed(label)",
                 "PersianFormat.mixed(entry.name)",
                 "fileEntryIcon(entry), contentDescription = null",
                 "PersianFormat.isolate(hostLabel)"):
    if required not in files_ui_src:
        errors.append(f"file manager presentation missing: {required}")
if "fileEntryIcon(entry), entry.name" in files_ui_src:
    errors.append("file/folder icons must not repeat the visible name for screen readers")

# Services: log loading must not masquerade as a restart, and output must open visibly.
services_ui = ui_function("ServicesLogsSection")
for required in ("busyOperation = unit.name to action", "logBusyUnit = unit?.name ?: \"system\"",
                 "if (unitAction == ServiceAction.START)", "if (unitAction == ServiceAction.RESTART)",
                 "if (unitAction == ServiceAction.STOP)", "if (logBusyUnit == unit.name)",
                 "if (logBusyUnit == \"system\")", "در حال گرفتن لاگ…", "logTitle?.let", "AlertDialog(",
                 "heightIn(max = 320.dp)", "بستن لاگ", "logText = message",
                 "status?.let", "verticalScroll(rememberScrollState())"):
    if required not in services_ui:
        errors.append(f"service log feedback missing: {required}")
if not re.search(r'Text\(\s*logText, color = TermText', services_ui):
    errors.append("service log output must still render as terminal text")
if "busyUnit = unit?.name" in services_ui:
    errors.append("service log loading must not reuse the action state")
if not (0 <= services_ui.find("status?.let") < services_ui.find("services?.let")):
    errors.append("service status must stay above the list")
for required in ("disabledContentColor = Muted", "disabledContainerColor = Raised",
                 "colors = serviceButtonColors", "colors = stopButtonColors",
                 "val stopBlocked = GraphicalActions.isHardBlocked(unit.name, ServiceAction.STOP)",
                 "enabled = !actionsBusy && !stopBlocked",
                 "GraphicalActions.protectedReason(unit.name, ServiceAction.STOP)",
                 "if (query.isNotEmpty())", "پاک کردن جستجو", "onClick = { query = \"\" }",
                 "query = \"\"; filter = \"all\"", "نمایش همهٔ سرویس‌ها"):
    if required not in services_ui:
        errors.append(f"service controls/search feedback missing: {required}")
stop_button = services_ui.split("onClick = { confirm = unit to ServiceAction.STOP }", 1)[1].split(
    "onClick = { showLog(unit) }", 1)[0]
if not re.search(r'Text\("خاموش", color = LocalContentColor\.current', stop_button):
    errors.append("disabled stop button must use its enabled/disabled content color")
if not re.search(r'if \(actionsBusy \|\| stopBlocked\) Muted else Danger', services_ui):
    errors.append("disabled stop icon must not retain a hard-coded danger color")

# Catalog accordions: expose their expanded state and action to screen readers.
for name in ("PanelsScreen", "TunnelsScreen"):
    catalog = ui_function(name)
    # 1.4.19/1.4.20: catalog accordion headers live in ui/panels and
    # ui/tunnels.
    if name == "PanelsScreen":
        catalog += panels_ui_src
    if name == "TunnelsScreen":
        catalog += tunnels_ui_src
    # 1.4.26: accordion a11y goes through shared MrmListRow
    # (role + stateDescription there, clickLabel/stateLabel here).
    for required in ('clickLabel = if (open) "بستن $name" else "باز کردن $name"',
                     'stateLabel = if (open) "باز است" else "بسته است"'):
        if required not in catalog:
            errors.append(f"{name} accordion accessibility missing: {required}")
    for required in ("role = Role.Button", "stateDescription = stateLabel"):
        if required not in row_src:
            errors.append(f"{name} shared-row accessibility missing: {required}")
    if not re.search(r'if \(open\) Icons\.Default\.ExpandLess else Icons\.Default\.ExpandMore,\s*null', catalog) and \
            not re.search(r'if \(open\) Icons\.Default\.ExpandLess else Icons\.Default\.ExpandMore,\s*contentDescription = null', catalog):
        errors.append(f"{name} accordion chevron must not repeat its accessible action")
if "androidx.compose.ui.semantics.stateDescription" not in main:
    errors.append("catalog accordion state description import missing")

# Tunnel catalog: report loading, missing credentials and failed/incomplete probes; retry visibly.
tunnels_ui = ui_function("TunnelsScreen")
for required in ("mutableStateOf(server != null)", "LaunchedEffect(server?.id, precheckRequest)",
                 "precheckChecking = true", "precheckChecking = false", "precheckError = null",
                 "if (password == null)", "رمز این سرور روی گوشی پیدا نشد", "response.exitCode == 0",
                 'it.trim().startsWith("units=")', "parsed.systemdAvailable == null",
                 "parsed.systemdAvailable == false", "systemd روی سرور پیدا نشد",
                 "بررسی تانل‌ها ناموفق بود", "در حال بررسی تانل‌های نصب‌شده…", "وضعیت نصب قبلی نمایش داده می‌شود.",
                 "وضعیت نصب هنوز تأیید نشده است.", "if (precheckError != null && !precheckChecking)",
                 "onRetry = { precheckRequest++ }"):
    if required not in tunnels_ui:
        errors.append(f"tunnel catalog feedback missing: {required}")
if tunnels_ui.count("precheckRequest++") < 2:
    errors.append("tunnel catalog must retry both from the UI and after closing its wizard")
if "precheck = null" in tunnels_ui:
    errors.append("tunnel catalog must retain the prior result while refreshing the same server")
if not re.search(r'else -> precheck = parsed', tunnels_ui):
    errors.append("tunnel catalog must only replace its cached result with a complete probe")
tunnel_model = (root/"app/src/main/java/com/mrm/server/model/Tunnels.kt").read_text()
for marker in ("echo 'systemd=1'", "echo 'systemd=0'", r"printf 'units=%s\n'"):
    if marker not in tunnel_model:
        errors.append(f"tunnel probe completion marker missing: {marker}")

# Tunnel management: keep all action names during loading and give the stop button its own row.
tunnel_actions = ui_function("TunnelManageActions")
for required in ("TunnelInstall.ManageAction.entries.chunked(2)", "row.forEach { action ->",
                 "SecondaryButton(", "Modifier.weight(1f)",
                 "if (running == action)", "PersianFormat.loading(action.label)",
                 "action.label", "ConfirmationDialog(",
                 "destructive = action == TunnelInstall.ManageAction.STOP",
                 "if (action.needsConfirmation) confirm = action else run(action)"):
    if required not in tunnel_actions:
        errors.append(f"tunnel action control missing: {required}")
if re.search(r'if \(running == action\)\s*\{[^{}]*\{[^{}]*\}\s*[^{}]*\}\s*else\s*\{\s*Text\(', tunnel_actions):
    errors.append("running tunnel action must not replace its text with only a spinner")

# Backup/restore: global feedback stays near the top; validation stays inside the restore dialog.
backup_ui = ui_function("BackupSection")
for required in ("status?.takeUnless { probing }?.let { message ->", "if (failed)", "else if (busy)",
                 "Icons.Default.Info", "modifier = Modifier.weight(1f)", "restoreError = error",
                 "PasswordField(stringResource(R.string.backup_restore_pass_label), restorePassphrase",
                 "restoreError = null", "enabled = restoreAck", "BackupRun.passphraseError(restorePassphrase)",
                 "scheduleValidationAttempted && schedulePassphraseError != null",
                 "R.string.backup_schedule_pass_incomplete",
                 "transferTarget = file.name", 'transferTarget = "upload"',
                 "transferring && transferTarget == file.name", 'transferring && transferTarget == "upload"',
                 "busyOp == BackupOp.RESTORE && restoreTargetName == file.name"):
    if required not in backup_ui:
        errors.append(f"backup feedback missing: {required}")
if not (0 <= backup_ui.find("status?.takeUnless { probing }?.let { message ->") < backup_ui.find("state?.let { current ->")):
    errors.append("backup status must be shown near the top, before the long state section")
if re.search(r'^            status\?\.let\s*\{\s*Text\(it', backup_ui, re.MULTILINE):
    errors.append("backup global status must not return to the bottom as plain text")
for required in ("disabledContentColor = Muted", "colors = backupOutlinedColors", "colors = restoreButtonColors",
                 "colors = deleteButtonColors", "color = LocalContentColor.current", "tint = LocalContentColor.current",
                 "if (!current.canElevate)", "R.string.backup_restore_needs_root"):
    if required not in backup_ui:
        errors.append(f"backup disabled controls/reason missing: {required}")
if not re.search(r'PersianFormat\.isolate\(file\.name\),\s*color = TextPrimary, fontSize = 12\.sp, lineHeight = 16\.sp, fontFamily = Mono,\s*modifier = Modifier\.weight\(1f\),\s*maxLines = 3', backup_ui):
    errors.append("backup filenames must use two or more lines without changing their LTR order")
if not re.search(r'Text\(stringResource\(R\.string\.backup_create\), color = LocalContentColor\.current', backup_ui):
    errors.append("disabled backup-create text must inherit its readable button color")

# Settings/security UI: field-specific PIN feedback, scrollable locks and honest disabled controls.
lock_ui = ui_function("LockScreen")
for required in ("isError = pinError != null", "supportingText =", "pinError = null", "biometricError",
                 "verticalScroll(rememberScrollState())", "PinLock.lockoutSeconds(failed)",
                 "PinLock.verify(pin, security.pinSalt, security.pinHash)"):
    if required not in lock_ui:
        errors.append(f"lock PIN feedback/scroll missing: {required}")
# Page-01 fixes (2026-12-29): the Done key must not spend a failed attempt
# below the minimum PIN length; biometrics stay closed during the whole
# PIN lockout (no auto-prompt, disabled button); the forgotten-PIN recovery
# guidance stays reachable from the lock screen itself.
for required in ("pin.length !in PinLock.MIN_LENGTH..PinLock.MAX_LENGTH",
                 "R.string.lock_forgot_pin", "showForgottenPin",
                 "enabled = !lockedOut", "!lockedOut && security.biometricEnabled"):
    if required not in lock_ui:
        errors.append(f"lock page-01 fix missing: {required}")
corrupt_ui = ui_function("CorruptSecurityLockScreen")
for required in ("Settings.ACTION_APPLICATION_DETAILS_SETTINGS",
                 "R.string.security_open_settings", "R.string.security_recovery_steps"):
    if required not in corrupt_ui:
        errors.append(f"corrupt recovery settings action missing: {required}")
if "verticalScroll(rememberScrollState())" not in corrupt_ui:
    errors.append("corrupt-security recovery screen must stay scrollable")
security_ui = ui_function("SecuritySection")
for required in ("dialogErrorField", "clearDialogError()", 'dialogErrorField = "current"',
                 'dialogErrorField = "new"', 'dialogErrorField = "repeat"',
                 'error = if (dialogErrorField == "current") dialogError else null',
                 'error = if (dialogErrorField == "new") dialogError else null',
                 'error = if (dialogErrorField == "repeat") dialogError else null',
                 "PinLock.verify(", "PinLock.isValidPin(newPin)", "newPin != repeatPin"):
    if required not in security_ui:
        errors.append(f"security PIN field feedback missing: {required}")
pin_field = ui_function("PinField")
for required in ("supporting: String? = null", "error: String? = null", "isError = error != null",
                 "supportingText = (error ?: supporting)", "PersianFormat.mixed(label)"):
    if required not in pin_field:
        errors.append(f"PIN field feedback missing: {required}")
settings_ui = ui_function("SettingsScreen")
for required in ("disabledContentColor = Muted", "if (servers.isEmpty())", "R.string.settings_health_needs_server",
                 "settings.cpuWarnPercent > 50", "settings.cpuWarnPercent < 99", "settings.ramWarnPercent > 50",
                 "settings.ramWarnPercent < 99", "settings.diskWarnPercent > 50", "settings.diskWarnPercent < 99",
                 "settings.backupMaxAgeDays > 1", "settings.backupMaxAgeDays < 90", "settings.updatesWarnCount > 1",
                 "settings.updatesWarnCount < 500", "R.string.settings_ranges_hint"):
    if required not in settings_ui:
        errors.append(f"settings disabled/boundary feedback missing: {required}")
threshold_ui = ui_function("ThresholdRow")
for required in ("enabled = canDecrease", "enabled = canIncrease", "if (canDecrease) TextPrimary else Muted",
                 "if (canIncrease) TextPrimary else Muted", "Modifier.size(48.dp)"):
    if required not in threshold_ui:
        errors.append(f"threshold disabled control missing: {required}")

# UX navigation: nested More pages return to their origin; Android Back from dock tabs returns home.
for required in ("var moreOrigin by rememberSaveable", "fun backFromNested()",
                 "screen = if (moreOrigin) Screen.MORE else Screen.HOME", "moreOrigin = false",
                 "BackHandler(enabled = !sectionBusy && screen in listOf(", "Screen.PANELS, Screen.TUNNELS, Screen.FILES, Screen.MORE",
                 "onSettings = { moreOrigin = true; screen = Screen.SETTINGS }",
                 "onServers = { moreOrigin = true; screen = Screen.SERVERS }",
                 "onBack = { moreOrigin = false; screen = Screen.MORE }",
                 "backDescription = if (moreOrigin) context.getString(R.string.common_back_to_more) else context.getString(R.string.common_back_to_home)",
                 "backDescription = if (moreOrigin) context.getString(R.string.common_back_to_more) else context.getString(R.string.common_back_to_server)"):
    if required not in root_ui:
        errors.append(f"navigation origin/back behavior missing: {required}")
root_back = re.search(r'BackHandler\(enabled = !sectionBusy && screen in listOf\((.*?)\)\)', root_ui, re.DOTALL)
if root_back and "Screen.HOME" in root_back.group(1):
    errors.append("Android Back on home must retain the platform exit behavior")
servers_ui = ui_function("ServersScreen")
for required in ("BackHandler(enabled = onBack != null)", "onBack?.invoke()", "backDescription = backDescription"):
    if required not in servers_ui:
        errors.append(f"server list system back missing: {required}")
settings_ui = ui_function("SettingsScreen")
for required in ("onBack: () -> Unit", "BackHandler(enabled = true) { onBack() }",
                 "stringResource(R.string.settings_title)",
                 "stringResource(R.string.settings_back_desc)"):
    if required not in settings_ui:
        errors.append(f"settings back navigation missing: {required}")
terminal_ui = ui_function("TerminalScreen")
for required in ("backDescription: String = \"برگشت به سرور\"", "backDescription = backDescription",
                 "if (!running) onBack()"):
    if required not in terminal_ui:
        errors.append(f"terminal back navigation missing: {required}")

# UX servers/home: protect unsaved form input and offer recovery directly on refresh failure.
add_ui = ui_function("AddServerScreen")
for required in ("originalPassword", "val dirty = if (initial == null)", "currentProxy() != ProxyConfig()",
                 "password != originalPassword", "currentProxy() != initial.proxy", "fun requestBack()",
                 "if (testing) return", "if (confirmPinReset)", "if (dirty) confirmDiscard = true else onBack()",
                 "onBack = { requestBack() }", "if (confirmDiscard)",
                 "R.string.add_server_discard_confirm", "R.string.add_server_discard_cancel"):
    if required not in add_ui:
        errors.append(f"unsaved server form protection missing: {required}")
if "confirmDiscard = false; onBack()" not in add_ui:
    errors.append("discard confirmation must explicitly leave only when confirmed")
home_ui = ui_function("ServerDetailScreen")
if not re.search(r'refreshError\?\.let\s*\{.*?TextButton\(onClick = \{ refresh\(\) \}, enabled = !refreshing, modifier = Modifier\.heightIn\(min = 48\.dp\)\).*?تلاش دوباره', home_ui, re.DOTALL):
    errors.append("home refresh failure must offer retry beside the error")

# Page-02 fixes (2026-12-29): manual refresh re-runs stats and the
# maintenance probe under one header state; a transient operation
# result is emphasized on its tool row while steady health stays
# quiet; the percent is Vazirmatn (Persian digits, no Monospace);
# the refresh-error card uses the dashboard type scale and never
# shows raw exception text; the server-menu delete item is red and
# «انتخاب سرور» says what it does («فهرست سرورها»).
for required in ("onRefresh = { maintenanceRefreshRequest++; refresh() }",
                 "val dashboardRefreshing = refreshing || maintenanceChecking",
                 "refreshing = dashboardRefreshing",
                 "emphasizeStatus = updateOpStatus != null",
                 "emphasizeStatus = optimizeOpStatus != null",
                 "emphasizeStatus = firewallOpStatus != null",
                 "فهرست سرورها",
                 '"حذف سرور", color = MrmColors.Error',
                 "val dashboardFontFamily = remember(dashboardContext)"):
    if required not in home_ui:
        errors.append(f"dashboard page-02 fix missing: {required}")
if "جزئیات فنی: " in home_ui:
    errors.append("dashboard refresh error must not show raw exception text")
err_card = home_ui.split("آمار تازه گرفته نشد", 1)[1].split("تلاش دوباره", 1)[0] \
    if "آمار تازه گرفته نشد" in home_ui else ""
if "MaterialTheme.typography" in err_card:
    errors.append("dashboard refresh-error card must use the dashboard type scale")
if dash_src.count("FontFamily.Monospace") != 1:
    errors.append("dashboard percent must not use Monospace (host label only)")
# Phase D: the setting is read once, in MrmMotion; every animation asks it.
if "mrmMotionEnabled()" not in dash_src:
    errors.append("dashboard resource bars must honour the system animator scale")
header_src = dash_src.split("fun DashboardHeader", 1)[1]
if "heading()" not in header_src or "maxLines = 2" not in header_src:
    errors.append("dashboard header needs a heading and a two-line server name")
tools_src = dash_src.split("fun DashboardToolsCard", 1)[1].split(
    "Full dashboard preview", 1)[0]
for required in ("tool.emphasizeStatus", "subtitleFontWeight"):
    if required not in tools_src:
        errors.append(f"dashboard emphasized op status missing: {required}")
listrow_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem"
               /"MrmListRow.kt").read_text()
if "subtitleFontWeight: FontWeight = FontWeight.Normal" not in listrow_src:
    errors.append("MrmListRow must keep the subtitle weight hook for page-02")

# Page «آپدیت و آپگرید» fixes (2026-12-29): Latin values are whole-phrase
# isolates (no token reversal), no stale drawer copy, no 11sp text or
# 72dp confirmation spacers on this page, the reboot «نه» is neutral,
# the update/mirror operation cards share one shell, radar labels stay
# inside the dial, and the raw log keeps its copy feedback briefly.
# The update page is a set of functions now, so presence and ban gates read the
# whole page area rather than one function's body.
upd = "".join(ui_function(n) for n in
              ("UpdateActions", "UpdateDetailsCard", "UpdateHistoryCard", "MirrorMenu",
               "UpdateConfirmation", "UpdateOperationCard", "MirrorOperationCard",
               "OperationCardShell", "UpdateUnifiedRow"))
for required in ("latinValue = true",
                 "context.getString(R.string.update_row_reboot), context.getString(R.string.update_no)",
                 "OperationCardShell(", "dimmed = !enabled",
                 "PersianFormat.latinPhrase(suite)"):
    if required not in upd:
        errors.append(f"update page fix missing: {required}")
if "در همین کشو" in upd:
    errors.append("update running card must not mention the removed drawer")
if "Spacer(Modifier.height(72.dp))" in upd:
    errors.append("update confirmation cards must not keep the 72dp spacer")
if re.search(r"fontSize\s*=\s*11\.sp", upd):
    errors.append("update page must not use 11sp text")
if upd.count("fun UpdateOperationCard(") != 1 or \
        upd.count("fun MirrorOperationCard(") != 1:
    errors.append("update/mirror operation cards must stay single wrappers over the shared shell")
radar_src = (root/"app/src/main/java/com/mrm/server/ui/update"
             /"UpdateRadar.kt").read_text()
if "radius = 4.5f" not in radar_src or "mrmMotionEnabled()" not in radar_src:
    errors.append("radar labels must stay in the dial and honour reduce-motion")
terminal_src = (root/"app/src/main/java/com/mrm/server/ui/update"
                /"RawLogTerminal.kt").read_text()
if "delay(2_000)" not in terminal_src or \
        "LaunchedEffect(log) { copied = false }" in terminal_src:
    errors.append("raw log copy feedback must survive new log lines briefly")

# «ابزار سرور» revisit (2026-12-29): the name/address block is the
# server switcher; the hero quiet line (kernel/SSH latency) stays
# removed; the header hides the default :22 port.
for required in ("onServerTap", "تغییر سرور"):
    if required not in dash_src:
        errors.append(f"dashboard switcher missing: {required}")
for required in ("showServerSwitcher", "onSelectServer = { picked ->",
                 "if (server.port == 22) server.host"):
    if required not in ui_source:
        errors.append(f"dashboard switcher wiring missing: {required}")
if "پاسخ SSH (تقریبی)" in dash_src:
    errors.append("dashboard hero quiet line must stay removed (declutter)")

# UX file manager: clear search only after a real folder change and retry the failed target.
file_ui = ui_function("FileManagerScreen")
for required in ("loadFailure = null", "val previousPath = listing?.path", "listing = parsed",
                 "var sortMode by remember(server.id) { mutableStateOf(\"name\") }",
                 "var showHidden by remember(server.id) { mutableStateOf(true) }",
                 "val retryLoadTarget = loadFailure?.takeIf { failed && status == it.second }?.first",
                 "load(retryLoadTarget ?: currentListing?.path ?: path)",
                 "loadFailure = target to message", "PersianFormat.isolate(target)",
                 "retryLoadTarget?.let { target ->", "onClick = { load(target) }",
                 "R.string.files_retry", 'if (retryLoadTarget != "~")', '{ load("~") }'):
    if required not in file_ui:
        errors.append(f"file manager folder navigation/retry missing: {required}")
if not re.search(r'if \(parsed != null\) \{\s*val previousPath = listing\?\.path\s*if \(previousPath != null &&\s*FileManager\.normalizePath\(previousPath\) != FileManager\.normalizePath\(parsed\.path\)\s*\) search = ""\s*listing = parsed', file_ui):
    errors.append("file manager search must reset only after a successful, different folder")
if not re.search(r'\} else \{\s*val message = context\.getString\(\s*R\.string\.files_open_failed_full.*?failed = true\s*status = message\s*loadFailure = target to message', file_ui, re.DOTALL):
    errors.append("file manager must associate the failed target with its current error")
if not re.search(r'status\?\.let \{ message ->.*?retryLoadTarget\?\.let \{ target ->.*?onClick = \{ load\(target\) \}', file_ui, re.DOTALL):
    errors.append("file manager retry must be shown beside the current folder error")

# UX services/logs: keep action success separate from refresh feedback and retry the same log.
services_ui = ui_function("ServicesLogsSection")
for required in ("fun load(preserveActionFeedback: Boolean = false)", "if (!preserveActionFeedback) actionSuccess = null",
                 "load(preserveActionFeedback = true)", "actionSuccess =", "status = null",
                 "actionSuccess?.let", "سرویس‌ها گرفته نشد", "if (r.exitCode != 0)",
                 "fun showLog(unit: ServiceUnit?, retry: Boolean = false)", "logTarget = unit",
                 "if (!retry)", "logTitle = null", "logFailed = true", "logFailed = false",
                 "showLog(logTarget, retry = true)", "enabled = logBusyUnit == null", "تلاش دوباره",
                 "if (logBusyUnit != null) return", "logFailed -> Text(", "color = Danger", "لاگ گرفته نشد"):
    if required not in services_ui:
        errors.append(f"service action/log recovery feedback missing: {required}")
if not re.search(r'if \(r\.exitCode == 0\) \{\s*actionSuccess = .*?انجام شد.*?status = null\s*load\(preserveActionFeedback = true\)', services_ui, re.DOTALL):
    errors.append("service action success must survive its automatic list refresh")
if not re.search(r'actionSuccess\?\.let.*?status\?\.let.*?services\?\.let', services_ui, re.DOTALL):
    errors.append("service action success and refresh errors must both render above the list")
if not re.search(r'logFailed -> Text\(\s*logText, color = Danger.*?else -> CompositionLocalProvider\(LocalLayoutDirection provides LayoutDirection.Ltr\)', services_ui, re.DOTALL):
    errors.append("Persian log errors must stay RTL while successful log output remains LTR")
if not re.search(r'if \(logFailed\) \{\s*TextButton\(onClick = \{ showLog\(logTarget, retry = true\) \}, enabled = logBusyUnit == null\)', services_ui):
    errors.append("failed logs must offer retry for the same target in the dialog")
if not re.search(r'logBusyUnit != null -> Row\(.*?در حال گرفتن لاگ', services_ui, re.DOTALL):
    errors.append("log retry must show progress inside the open dialog")
if services_ui.count("if (r.exitCode != 0)") < 2:
    errors.append("both service-list and log failures must honor a nonzero SSH exit")
if not re.search(r'logTarget = unit.*?GraphicalActions\.logCommand\(unit\?\.name\)', services_ui, re.DOTALL) or "showLog(null)" not in services_ui or "showLog(unit)" not in services_ui:
    errors.append("log retry must preserve both a service target and the system journal target")

# UX catalogs/wizards: searchable catalogs and explicit, non-automatic recovery from failed installs.
search_ui = ui_function("CatalogSearch")
for required in ("OutlinedTextField(", "value = query", "onValueChange = onQueryChange",
                 "Icons.Default.Search, null", "R.string.catalog_clear_search",
                 "singleLine = true", "ImeAction.Search", "if (query.isNotBlank() && !hasResults)",
                 "Text(emptyMessage", "TextButton(onClick = { onQueryChange(\"\") })"):
    if required not in search_ui:
        errors.append(f"catalog search control missing: {required}")
if search_ui.count('onQueryChange("")') < 2:
    errors.append("catalog search must be clearable from both the field and empty state")
for name, item, plural, label in (("PanelsScreen", "panel", "Panels", "جستجوی پنل"),
                                   ("TunnelsScreen", "tunnel", "Tunnels", "جستجوی تانل")):
    catalog = ui_function(name)
    for required in ("var query by remember", "val searchTerm = query.trim()",
                     f"{item.capitalize()}Catalog.all.filter", f"{item}.name.contains(searchTerm, ignoreCase = true)",
                     f"{item}.description.contains(searchTerm, ignoreCase = true)",
                     f"visible{plural}.forEach", "CatalogSearch(", f'label = "{label}"',
                     "onQueryChange = { query = it }"):
        if required not in catalog:
            errors.append(f"{name} search missing: {required}")
    # 1.4.19/1.4.20: catalog search emptiness is about the searched
    # set; the installed/installable filter has its own empty state.
    expected_results = f"hasResults = searched{plural}.isNotEmpty()"
    if expected_results not in catalog:
        errors.append(f"{name} search missing: {expected_results}")
    if f"{item.capitalize()}Catalog.all.forEach" in catalog:
        errors.append(f"{name} must render its filtered catalog, not the unfiltered list")
recovery_ui = ui_function("WizardFailureRecovery")
for required in ("OutlinedButton(", "onClick = onEdit", "R.string.wizard_back_to_settings",
                 "R.string.wizard_fail_settings_kept", "heightIn(min = 48.dp)"):
    if required not in recovery_ui:
        errors.append(f"wizard failure recovery control missing: {required}")
if "startInstall()" in recovery_ui or "closeWizard()" in recovery_ui:
    errors.append("wizard failure recovery must not launch an install or close the wizard")
for name in ("PasarGuardWizard", "ThreeXUiWizard", "GenericPanelWizard", "TunnelWizard"):
    wizard = ui_function(name)
    # TunnelWizard's failure heading now comes from strings.xml; the panel wizards
    # still hold theirs. Either form satisfies the gate, the ordering does not move.
    if not re.search(r'(?:✕ نصب کامل نشد|R\.string\.\w*install_incomplete).*?WizardFailureRecovery \{ step = WizardStep\.FORM \}.*?onClick = \{ closeWizard\(\) \}', wizard, re.DOTALL):
        errors.append(f"{name} must offer edit-only recovery in its failed result")

# UX backup: show shared passphrase fields for manual or scheduled encryption and gate schedule apply by real changes.
backup_fields = ui_function("BackupPassphraseFields")
for required in ("PasswordField(", "R.string.backup_pass_label", "R.string.backup_pass_confirm",
                 "onPassphraseChange", "onConfirmChange", "onSaveChange",
                 "toggleable(value = save, role = Role.Switch)", "R.string.backup_pass_store"):
    if required not in backup_fields:
        errors.append(f"shared backup passphrase fields missing: {required}")
backup_ui = ui_function("BackupSection")
for required in ("schedulePassphraseBaseline", "mutableStateOf(schedulePassphraseBaseline)",
                 "if (op == BackupOp.SCHEDULE) schedulePassphraseBaseline = pass.orEmpty()",
                 "val scheduleDirty", "effectiveSchedule != current.schedule", "effectiveKeep != current.keepCount",
                 "effectiveScheduleEncrypt != current.scheduledEncrypted", "passphrase != schedulePassphraseBaseline",
                 "val passphraseFieldsInManual = present.isNotEmpty() && encrypt", "if (passphraseFieldsInManual)",
                 "if (effectiveScheduleEncrypt && !passphraseFieldsInManual)",
                 "enabled = !busy && scheduleDirty && scheduleBlocker == null", "if (scheduleDirty) OutlinedButton",
                 "scheduleDirty && scheduleValidationAttempted && schedulePassphraseError != null"):
    if required not in backup_ui:
        errors.append(f"backup schedule UX missing: {required}")
if backup_ui.count("BackupPassphraseFields(") != 2:
    errors.append("backup passphrase fields must be available for manual and scheduled encryption without duplication")
if not re.search(r'effectiveSchedule != BackupSchedule\.OFF &&\s*\(effectiveKeep != current\.keepCount \|\| effectiveScheduleEncrypt != current\.scheduledEncrypted', backup_ui):
    errors.append("hidden retention/encryption choices must not dirty an OFF schedule")

# UX settings/security: recover denied notification permission and submit PIN from the last field.
settings_ui = ui_function("SettingsScreen")
for required in ("notificationPermissionDenied", "fun notificationsAllowed()", "POST_NOTIFICATIONS",
                 "PackageManager.PERMISSION_GRANTED", "Lifecycle.Event.ON_RESUME", "notificationPermissionDenied = !granted",
                 "fun openNotificationSettings()", "Settings.ACTION_APP_NOTIFICATION_SETTINGS",
                 "Settings.EXTRA_APP_PACKAGE", "Settings.ACTION_APPLICATION_DETAILS_SETTINGS",
                 "if (settings.enabled && notificationPermissionDenied)",
                 "R.string.settings_open_notification_settings"):
    if required not in settings_ui:
        errors.append(f"notification permission recovery missing: {required}")
if not re.search(r'if \(notificationPermissionDenied && !denied && settings\.enabled\).*?R\.string\.settings_notification_granted', settings_ui, re.DOTALL):
    errors.append("notification permission granted from Android settings must update the app feedback")
security_ui = ui_function("SecuritySection")
for required in ("fun submitDialog(mode: String)", "val submit = { submitDialog(mode) }",
                 'TextButton(onClick = submit, enabled = mode == "set" || !lockedOut)', "heightIn(max = 360.dp).verticalScroll(rememberScrollState())",
                 'imeAction = if (mode == "disable") ImeAction.Done else ImeAction.Next',
                 'onDone = if (mode == "disable") submit else null', 'imeAction = ImeAction.Done, onDone = submit'):
    if required not in security_ui:
        errors.append(f"PIN dialog keyboard/scroll recovery missing: {required}")
if security_ui.count("PinLock.isValidPin(newPin)") != 1:
    errors.append("PIN dialog validation must remain shared between the button and keyboard")
pin_field = ui_function("PinField")
for required in ("imeAction: ImeAction = ImeAction.Next", "onDone: (() -> Unit)? = null",
                 "imeAction = imeAction", "KeyboardActions(onDone = { onDone?.invoke() })", "KeyboardActions.Default"):
    if required not in pin_field:
        errors.append(f"PIN field keyboard actions missing: {required}")

# Security regression: PIN verification in settings shares the lockout;
# corrupt records and failed writes must never silently disable protection.
for required in ("requiresRecovery", "fun failedAttempt", "fun clearAttempts", "fun onlyAttemptsChanged",
                 "SecuritySettings.recovery()", "attempts < 0 || until < 0"):
    if required not in security_src:
        errors.append(f"security fail-closed model missing: {required}")
for required in ("fun saveSecurity(updated: SecuritySettings): Boolean", "getOrDefault(false)",
                 "if (saved || PinLock.onlyAttemptsChanged(security, cleaned)) security = cleaned",
                 "if (securityCorrupt || security.requiresRecovery)"):
    if required not in ui_source:
        errors.append(f"security persistence failure must be handled: {required}")
for required in ("fun wrongCurrentPin()", "PinLock.failedAttempt(security, now)",
                 "if (mode != \"set\" && PinLock.isLockedOut", "wrongCurrentPin()",
                 "PinLock.clearAttempts(security.copy(", "if (!onSecurityChange(",
                 "fun storageFailure()", "enabled = !lockedOut"):
    if required not in security_ui:
        errors.append(f"settings PIN rate limit/persistence missing: {required}")
for required in ("PinLock.failedAttempt(security, now)", "if (onSecurityChange(PinLock.clearAttempts(security)))",
                 "if (PinLock.isLockedOut(security, now)) return", "if (!saved) pinError"):
    if required not in lock_ui:
        errors.append(f"lock PIN rate limit/persistence missing: {required}")

# Installer supply-chain regression: every checked official source must be
# immutable and paired with a 64-character SHA-256 digest.
source_values = dict(re.findall(r'const val (\w+) = "([^"]+)"', installer_src))
for key, url in list(source_values.items()):
    if not key.endswith("_URL"):
        continue
    digest = source_values.get(key[:-4] + "_SHA256", "")
    if not re.fullmatch(r"[0-9a-f]{64}", digest):
        errors.append(f"installer digest missing or invalid: {key}")
    if "raw.githubusercontent.com/" in url and not re.search(r"/[0-9a-f]{40}/", url):
        errors.append(f"installer URL is not pinned to a commit: {key}")
    if "github.com/" in url and "/releases/" in url and "/releases/latest/" in url:
        errors.append(f"installer URL uses mutable latest: {key}")
for name in ("PASARGUARD", "PASARGUARD_COMMON", "PASARGUARD_SYSTEM", "PASARGUARD_DOCKER",
             "PASARGUARD_GITHUB", "PASARGUARD_ENV", "PASARGUARD_BACKUP", "PASARGUARD_RESTORE",
             "PASARGUARD_TIMESCALE_COMPOSE", "PASARGUARD_SQLITE_COMPOSE", "PASARGUARD_PANEL_ENV",
             "THREE_X_UI", "S_UI", "TX_UI", "REBECCA", "MARZBAN", "MARZBAN_COMPOSE", "MARZBAN_ENV",
             "MARZBAN_XRAY", "MARZNESHIN", "MARZNESHIN_ENV", "MARZNESHIN_COMPOSE", "MARZNESHIN_NODE",
             "HIDDIFY_INSTALLER", "HIDDIFY_UTILS", "HIDDIFY_ARCHIVE", "UV_AMD64", "UV_ARM64", "REMNAWAVE_COMPOSE", "REMNAWAVE_ENV",
             "OUTLINE", "NETBIRD", "DOCKER", "YQ_AMD64", "YQ_ARM64"):
    if f"InstallerSources.{name}_URL" not in panels_src or f"InstallerSources.{name}_SHA256" not in panels_src:
        errors.append(f"panel installer does not use pinned source and digest: {name}")
for name in ("KARIZ", "HYSTERIA", "TAILSCALE", "ZEROTIER", "CLOUDFLARE_AMD64", "CLOUDFLARE_ARM64",
             "FRP_AMD64", "FRP_ARM64", "BACKPACK_AMD64", "BACKPACK_ARM64", "BACKHAUL_AMD64", "BACKHAUL_ARM64",
             "GOST_AMD64", "GOST_ARM64", "CHISEL_AMD64", "CHISEL_ARM64", "WSTUNNEL_AMD64", "WSTUNNEL_ARM64",
             "BORE_AMD64", "BORE_ARM64", "SING_BOX_AMD64", "SING_BOX_ARM64", "XRAY_AMD64", "XRAY_ARM64",
             "SHADOWSOCKS_AMD64", "SHADOWSOCKS_ARM64", "NEBULA_AMD64", "NEBULA_ARM64"):
    if f"InstallerSources.{name}_URL" not in tunnel_install_src or f"InstallerSources.{name}_SHA256" not in tunnel_install_src:
        errors.append(f"tunnel installer does not use pinned source and digest: {name}")
if 'github_asset()' in tunnel_install_src or 'api.github.com/repos/' in tunnel_install_src:
    errors.append('tunnel assets must not be selected by dynamic GitHub API pattern')

shell_src = (root/"app/src/main/java/com/mrm/server/model/ShellQuote.kt").read_text()
normalized_shell = shell_src.replace("${'$'}", "$")
for required in ("panel_bootstrap_password()", "panel_log_sanitized()", "panel_json_success()",
                 "panel_csrf()", "panel_change_credentials()", "chmod 600", "trap 'rm -f",
                 "--data-urlencode", "X-Requested-With: XMLHttpRequest", "X-CSRF-Token: %s"):
    if required not in normalized_shell:
        errors.append(f"panel credential helper missing: {required}")
for required in ("panel_change_credentials 3x-ui", "panel_change_credentials s-ui",
                 "panel_change_credentials tx-ui", "panel_log_sanitized", "--role full_access",
                 "127.0.0.1:%s:51821/tcp", "INSECURE: \"%s\"", "chmod 600 .env",
                 "InstallerSources.HIDDIFY_ARCHIVE_SHA256", "InstallerSources.HIDDIFY_PANEL_REF",
                 "InstallerSources.HIDDIFY_SETUPTOOLS_SHA256", "InstallerSources.OUTLINE_WATCHTOWER_VERSION", "uv export --directory", "--require-hashes",
                 "--no-build-isolation", "panel_update=${'$'}?; [", "config_update=${'$'}?; [", "install_shared_libs_from_local",
                 "file://${'$'}WORK/panel.env", "file://${'$'}WORK/marzban-files", "file://${'$'}WORK/marzneshin-files",
                 ".env key missing after rewrite", "remnawave-config.env", "outline_capture",
                 "Outline sensitive output redacted", "fun deleteHandoverCommand"):
    if required not in panels_src:
        errors.append(f"panel credential / exposure guard missing: {required}")
remnawave_section = panels_src.split('"remnawave" ->', 1)[1].split('"outline" ->', 1)[0]
if "sudo sed -i" in remnawave_section:
    errors.append("Remnawave generated secrets must not enter sed argv")
for required in ("--token-file /etc/cloudflared/token", "install -m 600 /dev/stdin /etc/cloudflared/token",
                 "--auth-key=\"file:$WORK/tailscale.key\"", "TAILSCALE_VERSION=", "chmod 600 \"$WORK/tailscale.key\""):
    if required not in tunnel_install_src.replace("${'$'}", "$"):
        errors.append(f"tunnel credential file guard missing: {required}")
for required in ("scheme=https", "scheme=http", "health?.scheme", "scheme: String? = null"):
    if required not in panels_src and required not in ui_source:
        errors.append(f"TX-UI scheme wiring missing: {required}")
for required in ("رمز SSH روی گوشی ذخیره نشد", "اطلاعات مدیر روی گوشی ذخیره نشد",
                 "فایل تحویل برای امنیت روی سرور نگه داشته شد", "if (saved)"):
    if required not in ui_source:
        errors.append(f"credential persistence failure guard missing: {required}")
backup_src = (root/"app/src/main/java/com/mrm/server/model/Backup.kt").read_text()
for required in ("require(BackupNames.isValid(file.name))", "checksum sidecar missing or symlink",
                 "invalid checksum sidecar", "sha256sum -c", "[ ! -L"):
    if required not in backup_src:
        errors.append(f"backup integrity guard missing: {required}")
graphical_src = (root/"app/src/main/java/com/mrm/server/model/GraphicalActions.kt").read_text()
if "| head -n 300" in graphical_src or "| tail -n 120" in graphical_src:
    errors.append("service/log probe must preserve systemctl/journalctl failures")

# Security regression: Chisel/bore must use native environment auth,
# and a failed SSH pin commit must never silently continue.
normalized_tunnels = tunnel_install_src.replace("${'$'}", "$")
for required in ("write_auth_env() {", "[ -n \"$value\" ] || fail 9",
                 'YAML_JSON_DQ_HELPERS.trimIndent().prependIndent("            ")',
                 'body.prependIndent("            ")',
                 "sudo -n install -m 600 /dev/stdin \"$CFG/env\" || fail 13",
                 "sudo -n test -s \"$2\" || fail 13", "env_line=\"EnvironmentFile=$2\"",
                 "sudo -n tee", "<<UNIT_EOF || fail 21"):
    if required not in normalized_tunnels:
        errors.append(f"tunnel auth environment missing: {required}")
for name, end, binary, env_key in (("chisel", "wstunnel", "chisel", "AUTH"),
                                    ("bore", "wireguard", "bore", "BORE_SECRET")):
    section = normalized_tunnels.split(f"fun {name}Body", 1)[1].split(
        f"fun {end}Body", 1)[0]
    if f"write_auth_env {env_key} " not in section:
        errors.append(f"{name} must write its native authentication environment")
    if name == "chisel" and ('[ -n "$MRM_USERNAME" ] || fail 9' not in section or
                              '[ -n "$MRM_SECRET" ] || fail 9' not in section):
        errors.append("Chisel must reject empty username and secret before building AUTH")
    units = [line for line in section.splitlines()
             if "write_unit " in line and f"/{binary} " in line]
    if len(units) != 2 or any('"$CFG/env"' not in line or
                              f'test -n "$${env_key}"' not in line or
                              "--auth" in line or "--secret" in line for line in units):
        errors.append(f"{name} service units must guard and load EnvironmentFile without auth argv")
    if "sudo sed -i" in section:
        errors.append(f"{name} must not inject EnvironmentFile with a fallible sed")
if "MRM_SECONDARY_PORT}" in normalized_tunnels.split("fun chiselBody", 1)[1].split(
        "fun wstunnelBody", 1)[0]:
    errors.append("Chisel reverse remote must not contain a stray closing brace")
for source in (main, worker_src2):
    if "vault.put(HostKeys.vaultId(serverId), fingerprint)" not in source:
        errors.append("SSH pin learner must return the vault commit result")

# Execute the generated Bash helpers with a fake sudo in a temporary
# directory: no network, root access or repository writes are needed.
if shutil.which("bash") and shutil.which("install"):
    def tunnel_shell_helper(name, following):
        start = tunnel_install_src.index(f"            {name}() {{")
        end = tunnel_install_src.index(f"            {following}() {{", start)
        return textwrap.dedent(tunnel_install_src[start:end]).replace(
            "${'$'}", "$").replace("${tunnel.name}", "Test")

    try:
        auth_helper = tunnel_shell_helper("write_auth_env", "write_unit")
        unit_helper = tunnel_shell_helper("write_unit", "backup_file")
        for name, body in (("auth", auth_helper), ("unit", unit_helper)):
            syntax = subprocess.run(["bash", "-n"], input=body, text=True, capture_output=True)
            if syntax.returncode:
                errors.append(f"tunnel {name} Bash syntax: {syntax.stderr.strip()}")
        mock = ('CFG=$1; UNIT_FILE=$2; UNIT=auth-test.service\n'
                'sudo() { if [ "$1" = -n ]; then shift; fi; '
                'if [ "$1" = tee ]; then cat > "$UNIT_FILE"; else "$@"; fi; }\n'
                'fail() { exit "$1"; }\n')
        with tempfile.TemporaryDirectory() as temp:
            temp_root = pathlib.Path(temp)
            for i, (key, value) in enumerate((("AUTH", "user:#abc;def=ghi+!"),
                                               ("BORE_SECRET", "#abc;def=ghi+!"),
                                               ("BORE_SECRET", 'slash\\quote"end'))):
                cfg = temp_root / f"case-{i}"; cfg.mkdir()
                unit_file = cfg / "auth-test.service"
                harness = mock + auth_helper + "\n" + unit_helper + (
                    '\nwrite_auth_env "$3" "$4"\nwrite_unit /bin/true "$CFG/env"\n')
                result = subprocess.run(["bash", "-c", harness, "bash", str(cfg), str(unit_file), key, value],
                                        text=True, capture_output=True)
                if result.returncode:
                    errors.append(f"tunnel auth Bash execution: {result.stderr.strip()}")
                    continue
                escaped = value.replace("\\", "\\\\").replace('"', '\\"')
                if (cfg / "env").read_text() != f'{key}="{escaped}"\n':
                    errors.append("tunnel auth EnvironmentFile escaping failed")
                if sys.platform != "win32" and (cfg / "env").stat().st_mode & 0o777 != 0o600:
                    errors.append("tunnel auth EnvironmentFile must be 0600")
                unit_text = unit_file.read_text()
                if f"EnvironmentFile={cfg}/env" not in unit_text or "ExecStart=/bin/true" not in unit_text or value in unit_text:
                    errors.append("tunnel service must load auth from EnvironmentFile, not argv")
            for i, value in enumerate(("", "bad\nvalue", "bad\rvalue")):
                cfg = temp_root / f"invalid-{i}"; cfg.mkdir()
                unit_file = cfg / "auth-test.service"
                harness = mock + auth_helper + '\nwrite_auth_env BORE_SECRET "$3"\n'
                result = subprocess.run(["bash", "-c", harness, "bash", str(cfg), str(unit_file), value],
                                        text=True, capture_output=True)
                if result.returncode != 9 or (cfg / "env").exists():
                    errors.append("tunnel auth must reject empty or multiline secrets")
            cfg = temp_root / "missing"; cfg.mkdir()
            unit_file = cfg / "auth-test.service"
            harness = mock + unit_helper + '\nwrite_unit /bin/true "$CFG/env"\n'
            result = subprocess.run(["bash", "-c", harness, "bash", str(cfg), str(unit_file)],
                                    text=True, capture_output=True)
            if result.returncode != 13 or unit_file.exists():
                errors.append("tunnel service must fail closed when EnvironmentFile is missing")
    except (ValueError, OSError) as error:
        errors.append(f"tunnel auth Bash regression check failed: {error}")

# Parse generated Kotlin Bash templates without requiring Android/Gradle.
# Interpolations are replaced only for syntax checking; helpers and bodies
# are checked separately so the outer heredoc indentation stays intact.
def raw_value(source, declaration):
    start = source.index(declaration)
    opening = source.index('"""', start) + 3
    closing = source.index('"""', opening)
    return source[opening:closing]


def render_shell(raw):
    raw = raw.replace("${'$'}", "__MRM_DOLLAR__")
    raw = re.sub(r'\$\{if \([^\n]*?\) """(.*?)"""\.trimIndent\(\) else """(.*?)"""\.trimIndent\(\)\}',
                 lambda m: m.group(1), raw, flags=re.S)
    raw = re.sub(r'\$\{if \([^\n]*?\) """(.*?)"""\.trimIndent\(\) else ""\}',
                 lambda m: m.group(1), raw, flags=re.S)
    def interpolation(match):
        value = match.group(1)
        if 'HELPERS' in value or 'body.prependIndent' in value or 'collectPaths(' in value:
            return ''
        if value.startswith('InstallerSources.'):
            return source_values.get(value.split('.')[1], 'KOTLIN_VALUE')
        return 'KOTLIN_VALUE'
    raw = re.sub(r'\$\{([^{}]+)\}', interpolation, raw)
    raw = raw.replace('__MRM_DOLLAR__', '$')
    return textwrap.dedent(raw).strip() + '\n'


if shutil.which('bash'):
    templates = {}
    for name in ('YAML_JSON_DQ_HELPERS', 'VERIFIED_DOWNLOAD_HELPER', 'PANEL_CREDENTIAL_HELPERS'):
        templates[name] = raw_value(shell_src, f'val {name}: String =')
    for name in ('PasarGuardInstall', 'ThreeXUiInstall'):
        section = panels_src.split(f'object {name}', 1)[1]
        start = section.index('fun installScript')
        opening = section.index('"""', start) + 3
        closing = section.index('"""', opening)
        templates[name] = section[opening:closing]
    generic_section = panels_src.split('object GenericPanelInstall', 1)[1]
    for name, body in re.findall(r'"([a-z-]+)" -> """(.*?)"""\.trimIndent\(\)', generic_section, re.S):
        templates[f'panel:{name}'] = body
    opening = generic_section.index('        return """') + len('        return """')
    closing = generic_section.index('"""', opening)
    templates['generic outer'] = generic_section[opening:closing]
    tunnel_section = tunnel_install_src.split('object TunnelInstall', 1)[1]
    opening = tunnel_section.index('        return """') + len('        return """')
    closing = tunnel_section.index('"""', opening)
    templates['tunnel outer'] = tunnel_section[opening:closing]
    for name, body in re.findall(r'private fun (\w+)\([^\n]*\): String = """(.*?)"""\.trimIndent\(\)', tunnel_section, re.S):
        templates[f'tunnel:{name}'] = body
    graphical = (root/"app/src/main/java/com/mrm/server/model/GraphicalActions.kt").read_text()
    for name in ('servicesCommand', 'actionCommand'):
        marker = f'val {name}: String =' if name == 'servicesCommand' else f'fun {name}('
        templates[name] = raw_value(graphical, marker)
    backup = (root/"app/src/main/java/com/mrm/server/model/Backup.kt").read_text()
    for name in ('createBody', 'restoreBody'):
        section = backup.split(f'fun {name}', 1)[1].split('/**', 1)[0]
        opening = section.index('return """') + len('return """')
        closing = section.rindex('""".trimIndent()')
        templates[name] = section[opening:closing]
    for name, raw in templates.items():
        try:
            syntax = subprocess.run(['bash', '-n'], input=render_shell(raw), text=True, capture_output=True)
            if syntax.returncode:
                errors.append(f'{name} Bash syntax: {syntax.stderr.strip()}')
        except (ValueError, OSError) as error:
            errors.append(f'{name} Bash syntax check failed: {error}')

# Execute the download/pinning and panel credential helpers using local
# fixtures only; no installer or network request runs in this regression.
if shutil.which('bash') and shutil.which('sed') and shutil.which('sha256sum'):
    try:
        download_helper = render_shell(templates['VERIFIED_DOWNLOAD_HELPER'])
        panel_helper = render_shell(templates['PANEL_CREDENTIAL_HELPERS'])
        with tempfile.TemporaryDirectory() as temp:
            temp_root = pathlib.Path(temp)
            fixture = temp_root / 'fixture'
            fixture.write_text('verified fixture\n')
            import hashlib
            digest = hashlib.sha256(fixture.read_bytes()).hexdigest()
            curl_mock = ('curl() { local out=; while [ "$#" -gt 0 ]; do '
                         'if [ "$1" = -o ]; then out=$2; shift; fi; shift; done; '
                         'cp "$FIXTURE" "$out"; }\n')
            harness = curl_mock + download_helper + '\nFIXTURE=$1\ndownload_checked fixture "$2" "$3"\n'
            output = temp_root / 'download'
            result = subprocess.run(['bash', '-c', harness, 'bash', str(fixture), str(output), digest],
                                    text=True, capture_output=True)
            if result.returncode or output.read_text() != fixture.read_text():
                errors.append(f'verified download Bash execution failed: {result.stderr.strip()}')
            result = subprocess.run(['bash', '-c', harness, 'bash', str(fixture), str(output), '0' * 64],
                                    text=True, capture_output=True)
            if not result.returncode or output.exists():
                errors.append('verified download must delete mismatched bytes and fail closed')
            arch_start = tunnel_install_src.index('            download_arch() {')
            arch_end = tunnel_install_src.index('            ensure_pkg() {', arch_start)
            arch_helper = textwrap.dedent(tunnel_install_src[arch_start:arch_end]).replace("${'$'}", '$')
            arch_mock = 'download_checked() { printf "%s|%s|%s\\n" "$1" "$2" "$3"; }\nfail() { exit "$1"; }\n'
            for arch, expected in (('amd64', 'amd|output|amd-hash'), ('arm64', 'arm|output|arm-hash'), ('other', '')):
                harness = arch_mock + arch_helper + '\nARCH=$1; download_arch amd amd-hash arm arm-hash output\n'
                result = subprocess.run(['bash', '-c', harness, 'bash', arch], text=True, capture_output=True)
                if (arch == 'other' and result.returncode != 11) or (arch != 'other' and (result.returncode or result.stdout.strip() != expected)):
                    errors.append(f'tunnel architecture download selection failed: {arch}: {result.stderr.strip()}')
            source = temp_root / 'refs.sh'
            source.write_text('https://github.com/${fetch_repo}/raw/main/\nhttps://get.docker.com\n')
            harness = download_helper + '\npin_installer_ref "$1" \'https://github.com/${fetch_repo}/raw/main/\' \'https://raw.githubusercontent.com/${fetch_repo}/abc/\' && pin_installer_ref "$1" \'https://get.docker.com\' \'https://example.test/a&b|c\'\n'
            result = subprocess.run(['bash', '-c', harness, 'bash', str(source)], text=True, capture_output=True)
            if result.returncode or source.read_text() != 'https://raw.githubusercontent.com/${fetch_repo}/abc/\nhttps://example.test/a&b|c\n':
                errors.append(f'installer reference pinning failed: {result.stderr.strip()}')
            cases = [
                ('colorized_echo green "File saved in $CONFIG_DIR/docker-compose.yml"',
                 'colorized_echo green "File saved in $CONFIG_DIR/docker-compose.yml"; sed -i s,dawsh/marzneshin:latest,dawsh/marzneshin:v0.7.4, "$CONFIG_DIR/docker-compose.yml"'),
                ('if ! git clone --quiet --depth 1 --recurse-submodules ${ref:+--branch "$ref"} "$HIDDIFY_PANEL_GIT_URL" "$dir/src"; then',
                 'if ! { git clone --quiet --depth 1 --recurse-submodules ${ref:+--branch "$ref"} "$HIDDIFY_PANEL_GIT_URL" "$dir/src" && [ "$(git -C "$dir/src" rev-parse HEAD)" = "abc" ]; }; then'),
                (r'literal \[a\].* ^$ &| end', r'replaced \1 &| [b] "$value"'),
                ('https://github.com/$FETCH_REPO/raw/master/marzban.sh', 'https://raw.githubusercontent.com/Gozargah/Marzban-scripts/abc/marzban.sh'),
                ('a.b', 'a.b/new'),
            ]
            harness = download_helper + '\npin_installer_ref "$1" "$2" "$3"\n'
            for old, new in cases:
                source.write_text(old + '\n' + 'lookalike-without-match\n')
                result = subprocess.run(['bash', '-c', harness, 'bash', str(source), old, new], text=True, capture_output=True)
                if result.returncode or source.read_text() != new + '\nlookalike-without-match\n':
                    errors.append(f'installer pinning must handle literal shell and BRE characters: {old!r}: {result.stderr.strip()}')
            source.write_text('aXb\n')
            result = subprocess.run(['bash', '-c', harness, 'bash', str(source), 'a.b', 'replacement'], text=True, capture_output=True)
            if not result.returncode or source.read_text() != 'aXb\n':
                errors.append('installer pinning must reject a missing literal even when BRE would match')
            source.write_text('one\n')
            result = subprocess.run(['bash', '-c', harness, 'bash', str(source), 'one', 'two\nthree'], text=True, capture_output=True)
            if not result.returncode or source.read_text() != 'one\n':
                errors.append('installer pinning must reject multiline replacements')
            hiddify_match = re.search(r"pin_installer_ref .*? 'if ! git clone.*?' '(.*?)' \|\| exit 10", panels_src, re.S)
            if not hiddify_match:
                errors.append('Hiddify must guard the git clone and commit together')
            else:
                hiddify_guard = hiddify_match.group(1).replace('${InstallerSources.HIDDIFY_PANEL_REF}', source_values['HIDDIFY_PANEL_REF']).replace("${'$'}", '$')
                mock = 'git() { if [ "$1" = clone ]; then return "$CLONE"; fi; printf %s "$HEAD"; }\nref=test; dir=/test; HIDDIFY_PANEL_GIT_URL=test\n'
                harness = mock + hiddify_guard + '\nexit 1\nfi\nexit 0\n'
                for clone, head, expected in (('0', source_values['HIDDIFY_PANEL_REF'], 0), ('0', 'wrong', 1), ('1', source_values['HIDDIFY_PANEL_REF'], 1)):
                    result = subprocess.run(['bash', '-c', harness], text=True, capture_output=True, env={**__import__('os').environ, 'CLONE': clone, 'HEAD': head})
                    if result.returncode != expected:
                        errors.append(f'Hiddify must reject clone/commit failures: clone={clone}, head={head}: {result.stderr.strip()}')
            import shlex
            lock_line = next((line for line in panels_src.splitlines() if 'pin_installer_ref' in line and 'uv export --directory' in line), '')
            if not lock_line:
                errors.append('Hiddify must use the reviewed runtime lock and pinned build backend')
            else:
                lock_guard = shlex.split(render_shell(lock_line))[3]
                project = temp_root / 'hiddify-project'
                (project / 'src').mkdir(parents=True)
                mock = r'''
uv() {
  if [ "$1" = export ]; then
    while [ "$#" -gt 0 ]; do if [ "$1" = --output-file ]; then out=$2; shift; fi; shift; done
    if [ "$MODE" = nohash ]; then printf 'runtime==1\n' > "$out"; else printf 'runtime==1 --hash=sha256:abc\n' > "$out"; fi
  else
    printf '%s\n' "$*" >> "$SEEN"
    [ "$MODE" != pipfail ] || return 9
  fi
}
'''
                for mode, expected in (('ok', 0), ('nohash', 1), ('pipfail', 9)):
                    seen = project / f'{mode}-seen'
                    harness = mock + '\ndir=$1; SEEN=$2; MODE=$3; rc=0\n' + lock_guard + '\nexit "$rc"\n'
                    result = subprocess.run(['bash', '-c', harness, 'bash', str(project), str(seen), mode], text=True, capture_output=True)
                    if result.returncode != expected:
                        errors.append(f'Hiddify locked pip must fail closed ({mode}): {result.stderr.strip()}')
                    if mode == 'ok':
                        requirements = (project / 'src' / 'mrm-requirements.txt').read_text()
                        calls = seen.read_text() if seen.exists() else ''
                        if '--hash=sha256:abc' not in requirements or source_values['HIDDIFY_SETUPTOOLS_SHA256'] not in requirements or '--require-hashes' not in calls or '--no-build-isolation' not in calls:
                            errors.append('Hiddify must enforce runtime hashes and a pinned build backend')
                    elif mode == 'nohash' and seen.exists():
                        errors.append('Hiddify must not run pip when exported runtime hashes are missing')
            mock = r'''
curl() {
  local out= url= data= path= arg= token= csrf= health=0
  while [ "$#" -gt 0 ]; do
    arg=$1
    case "$arg" in
      -w) health=1; shift ;;
      -o) out=$2; shift ;;
      --data-urlencode) data=$2; shift; path=${data#*@}; [ -f "$path" ] || return 1;
        [ "$(stat -c %a "$path")" = 600 ] || return 1;
        printf '%s=%s\n' "${data%%@*}" "$(cat "$path")" >> "$WORK/seen" ;;
      -H) if [[ "$2" == @* ]]; then csrf=${2#@}; [ -f "$csrf" ] || return 1; token=$(cat "$csrf"); fi; shift ;;
      http://*|https://*) url=$arg ;;
    esac
    shift
  done
  if [ "$health" = 1 ]; then printf 200; return 0; fi
  case "$url" in
    */panel/csrf-token) printf '{"success":true,"obj":"after"}' > "$out" ;;
    */csrf-token) printf '{"success":true,"obj":"before"}' > "$out" ;;
    */login) if [ "$KIND" = 3x-ui ] && [ "$token" != 'X-CSRF-Token: before' ]; then return 1; fi; printf '{"success":true}' > "$out" ;;
    */changePass|*/updateUser) if [ "$KIND" = 3x-ui ] && [ "$token" != 'X-CSRF-Token: after' ]; then return 1; fi; printf '{"success":true}' > "$out" ;;
    *) return 1 ;;
  esac
}
'''
            for kind in ('3x-ui', 's-ui', 'tx-ui'):
                work = temp_root / kind
                work.mkdir()
                harness = mock + panel_helper + '\nWORK=$1; KIND=$2; panel_change_credentials "$KIND" 24567 path old oldpass new newpass\n'
                result = subprocess.run(['bash', '-c', harness, 'bash', str(work), kind], text=True, capture_output=True)
                if result.returncode:
                    errors.append(f'{kind} credential Bash execution failed: {result.stderr.strip()}')
                    continue
                seen = (work / 'seen').read_text()
                if 'oldpass' not in seen or 'newpass' not in seen or any((work / name).exists() for name in ('panel-old-pass', 'panel-new-pass', 'panel-cookies', 'panel-csrf-header')):
                    errors.append(f'{kind} credential files must be 0600 and removed by trap')
            log = subprocess.run(['bash', '-c', panel_helper + '\nprintf "%s\\n" "PGAdmin Password: secret" "XUI_PASSWORD=secret" "https://example.test/secret/admin/" "ordinary" | panel_log_sanitized\n'], text=True, capture_output=True)
            if log.returncode or 'secret' in log.stdout or 'ordinary' not in log.stdout:
                errors.append('panel log sanitization must redact credentials and keep ordinary output')
            outline_start = panels_src.index('            outline_capture() {')
            outline_end = panels_src.index('            ensure_docker() {', outline_start)
            outline_helper = textwrap.dedent(panels_src[outline_start:outline_end]).replace(
                "${'$'}", "$").replace('${handoverPath(panel)}', '$HANDOVER')
            handover = temp_root / 'outline-handover'
            handover.touch(mode=0o600)
            harness = outline_helper + '\nHANDOVER=$1; printf "%s\\n" \'{"apiUrl":"https://example.test/key"}\' \'{"password":"secret"}\' ordinary | outline_capture\n'
            result = subprocess.run(['bash', '-c', harness, 'bash', str(handover)], text=True, capture_output=True)
            if result.returncode or 'secret' in result.stdout or 'apiUrl' in result.stdout or 'apiUrl' not in handover.read_text() or 'ordinary' not in result.stdout:
                errors.append('Outline handover must be separated from logs and kept root-only')
    except (ValueError, OSError) as error:
        errors.append(f'installer/panel Bash regression check failed: {error}')

# --- Phase 2.2 (R3/R9): Android compatibility and cross-family safety ---
gradle = (root/"app/build.gradle.kts").read_text()
manifest = (root/"app/src/main/AndroidManifest.xml").read_text()
service_src = (root/"app/src/main/java/com/mrm/server/operation/OperationService.kt").read_text()
registry_src = (root/"app/src/main/java/com/mrm/server/operation/OperationRegistry.kt").read_text()
center_src = (root/"app/src/main/java/com/mrm/server/operation/OperationCenter.kt").read_text()
impact_src = (root/"app/src/main/java/com/mrm/server/operation/OperationImpact.kt").read_text()

sdk = {}
for key in ("compileSdk", "minSdk", "targetSdk"):
    found = re.search(rf"\b{key}\s*=\s*(\d+)", gradle)
    if found:
        sdk[key] = int(found.group(1))
for key in ("compileSdk", "minSdk", "targetSdk"):
    if key not in sdk:
        errors.append(f"gradle: {key} must be declared explicitly")
if sdk.get("minSdk", 0) < 26:
    errors.append("gradle: a foreground-service notification with a cancel action needs minSdk>=26")
if sdk.get("targetSdk") != sdk.get("compileSdk"):
    errors.append("gradle: targetSdk must match compileSdk so the API-35 behaviour is compiled in")

# The declared service type, the permissions and the runtime type must agree.
if 'android:name=".operation.OperationService"' not in manifest:
    errors.append("manifest: OperationService is not declared")
elif not re.search(r'android:name="\.operation\.OperationService".*?android:foregroundServiceType="dataSync"', manifest, re.DOTALL):
    errors.append("manifest: OperationService must declare foregroundServiceType=dataSync (Android 14+)")
if 'android.permission.FOREGROUND_SERVICE"' not in manifest:
    errors.append("manifest: FOREGROUND_SERVICE permission missing")
if 'android.permission.FOREGROUND_SERVICE_DATA_SYNC' not in manifest:
    errors.append("manifest: FOREGROUND_SERVICE_DATA_SYNC permission missing for a dataSync service")
if "ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC" not in service_src:
    errors.append("runtime foreground type must match the manifest dataSync declaration")

# Android 15: targetSdk 35 + dataSync => the 6h/24h shared quota applies, and
# the ONLY callback that reports it is Service.onTimeout(int, int) (API 35).
# Phase 2.2.1: the single-argument onTimeout(int) is the SHORT_SERVICE callback of
# API 34 and must never be counted as dataSync coverage.
if sdk.get("targetSdk", 0) >= 35 and 'android:foregroundServiceType="dataSync"' in manifest:
    if "override fun onTimeout(startId: Int, fgsType: Int)" not in service_src:
        errors.append("Android 15 dataSync quota: Service.onTimeout(startId, fgsType) must be implemented")
    if service_src.count("handleForegroundTimeout()") < 3:
        errors.append("both timeout callbacks must route to the shared safe shutdown")
    if "runCatching { OperationCenter.onForegroundTimeout() }" not in service_src:
        errors.append("a failing state update must never keep the service past its deadline")
    if "OperationCenter.onForegroundTimeout()" not in service_src:
        errors.append("a foreground timeout must record UNKNOWN instead of dropping the operation state")
    if "fun onForegroundTimeout()" not in center_src:
        errors.append("OperationCenter.onForegroundTimeout() is missing")
    # The 40 lines of the handler must stay free of SSH, sleeps and blocking work.
    if "fun handleForegroundTimeout()" in service_src:
        handler = service_src.split("fun handleForegroundTimeout()", 1)[1][:600]
        for banned in ("Jsch", "Ssh", "Thread.sleep", "runBlocking", "delay(", "exec("):
            if banned in handler:
                errors.append(f"foreground timeout handler must not run blocking work before stopping: {banned}")
    else:
        errors.append("handleForegroundTimeout() is missing")
if "override fun onTimeout(startId: Int)" in service_src and "SHORT_SERVICE" not in service_src:
    errors.append("the single-argument onTimeout is the API 34 SHORT_SERVICE callback and must be documented as such")

# Android 12+ background start rejection must degrade once, never in a loop.
if "ForegroundServiceStartNotAllowedException" not in service_src:
    errors.append("the Android 12+ background-start rejection must be documented at the call site")
if service_src.count("refusedId = lastAttemptId") < 2:
    errors.append("a rejected start must be recorded once per operation (no retry storm)")

# R9 cross-family: every host states its impact and the registry checks the server.
if "fun keepsServerLocked(" not in registry_src or "keepsServerLocked(now, unknownTtlMillis)" not in registry_src:
    errors.append("R9: the registry must enforce a server-wide lock for sensitive operations")
if "impact.isSensitive" not in registry_src:
    errors.append("R9: the server lock must be driven by OperationImpact.isSensitive")
if "impact.requiresCleanServer" not in registry_src:
    errors.append("R9: destructive and reversible work must also require a clean server")
if "val requiresCleanServer: Boolean" not in impact_src:
    errors.append("R9: OperationImpact must declare requiresCleanServer")
if "get() = this != READ_ONLY" not in impact_src:
    errors.append("R9: every mutating impact class must require a clean server; read-only is the exemption")
# Phase 2.2.1: widening the lock is only safe if a refusal is never silent.
if "internal fun blockedByServerLock(context: Context, start: OperationStart): String?" not in ui_source:
    errors.append("R9: a refused start must be reported to the user, not swallowed")
if ui_source.count("blockedByServerLock(") < 15:
    errors.append("R9: every mutating launch must surface a refused start (blockedByServerLock)")
if "fun clearUnknownForServer(" not in center_src:
    errors.append("R9: a fresh check must be able to release the server-wide lock")
host_calls = re.findall(r"rememberOperationHost\(([^)]*)\)", main)
if not host_calls:
    errors.append("R9: no operation host found in MainActivity")
for call in host_calls:
    if "OperationImpact." not in call:
        errors.append(f"R9: rememberOperationHost without an explicit OperationImpact: {call}")
# maint probe, maintenance re-check, backup probe and health check must all
# release the server lock after a real read.
if ui_source.count("clearUnknownForServer()") < 4:
    errors.append("R9: every fresh server read must offer the recovery path (clearUnknownForServer)")

# Phase A (UI audit): colour literals live in the design system only. The audit
# found 42 of them split across MainActivity and the terminal, several a
# different hex from the matching MrmColors role; a new screen must never add a
# 43rd. MrmTokens.kt is the only allowed home.
color_literals = []
for source_path in (root/"app/src/main").rglob("*.kt"):
    relative = source_path.relative_to(root).as_posix()
    if relative.endswith("ui/designsystem/MrmTokens.kt"):
        continue
    for number, line in enumerate(source_path.read_text(encoding="utf-8").splitlines(), 1):
        if "Color(0x" in line:
            color_literals.append(f"{relative}:{number}")
if color_literals:
    errors.append("colour literals outside MrmTokens.kt: " + ", ".join(color_literals[:8]))
if not APP_COLORS:
    errors.append("the app colour layer (MrmAppColors) is missing from the design system")
if not APP_SHAPES:
    errors.append("the app shape layer (MrmAppShapes) is missing from the design system")
# Every referenced token must exist: a typo here is a Kotlin compile error, which
# no text gate would otherwise catch before CI.
declared_tokens = set(re.findall(r'\bval (\w+)', APP_COLORS)) | set(re.findall(r'\bval (\w+)', APP_SHAPES))
referenced_tokens = set()
for source_path in (root/"app/src/main").rglob("*.kt"):
    referenced_tokens |= set(re.findall(r'MrmApp(?:Colors|Shapes)\.(\w+)',
                                        source_path.read_text(encoding="utf-8")))
missing_tokens = sorted(referenced_tokens - declared_tokens)
if missing_tokens:
    errors.append("design-system references that do not exist: " + ", ".join(missing_tokens))

# Phase B (accessibility): rules that a screen reader or a large system font
# would otherwise break, checked here because a device test is not available in
# this environment.
def source_lines(path):
    return path.read_text(encoding="utf-8").splitlines()


for source_path in (root/"app/src/main").rglob("*.kt"):
    lines = source_lines(source_path)
    relative = source_path.relative_to(root).as_posix()
    for index, line in enumerate(lines):
        # 1. A tap target must tell a screen reader what it is.
        if ".clickable(" in line:
            window = "\n".join(lines[index:index + 9])
            if "role =" not in window:
                errors.append(f"{relative}:{index + 1} clickable without a role")
        # 2. Single-line text must say what happens when it does not fit;
        #    Clip silently cuts words, which Persian text under a large font
        #    scale hits immediately. Terminal/mono output keeps its hard clip.
        if re.search(r'maxLines\s*=\s*1\b', line):
            window = "\n".join(lines[index:index + 4])
            if "overflow" not in window and "softWrap = false" not in window and "Mono" not in window:
                errors.append(f"{relative}:{index + 1} maxLines = 1 without an overflow decision")
        # 3. Persian UI text stays at or above the 12sp floor of the type scale;
        #    monospaced terminal output is the documented exception.
        match = re.search(r'fontSize\s*=\s*(\d+)\.sp', line)
        if match and int(match.group(1)) < 12:
            window = "\n".join(lines[index:index + 3])
            if "Mono" not in window:
                errors.append(f"{relative}:{index + 1} text under the 12sp floor: {match.group(1)}sp")
    # 4. An icon-only button must carry a description; a null there leaves the
    #    whole control unnamed for TalkBack.
    text = source_path.read_text(encoding="utf-8")
    if "fun IconButton(" in text:
        continue
    for match in re.finditer(r'\bIconButton\(', text):
        block = text[match.end():match.end() + 600]
        if re.search(r'Icon\([^)]*,\s*null', block):
            errors.append(f"{relative}: an IconButton wraps an unnamed icon")

# H6 (found while fixing the first CI run): the family lock describes ONE
# server's unknown state. Matching the family alone blocked the same action on
# every other server, which the refusal message never claimed.
if "it.family == family && it.serverId == serverId &&" not in registry_src:
    errors.append("H6: the family lock must be scoped to the same server")
h6_test = (root/"app/src/test/java/com/mrm/server/OperationServerLockTest.kt").read_text()
for required in ("fun aFamilyLockNeverLeaksToAnotherServer()",
                 "fun operationsWithoutAServerStillLockTheirOwnFamily()"):
    if required not in h6_test:
        errors.append(f"H6: missing regression test {required}")

# Phase C (typography): the font-size vocabulary is closed. The audit measured
# 438 literal sizes collapsing onto eight values (11..20sp); a ninth would mean
# a new step invented on one screen, so it has to be a deliberate edit here.
# Line heights are NOT forced to one value per size: the home tool row and other
# components pin their own (see the gates that require lineHeight = 20.sp /
# 16.sp), and collapsing them is a visual decision that needs a device pass.
ALLOWED_FONT_SIZES = {11, 12, 13, 14, 15, 16, 18, 20}
for source_path in (root/"app/src/main").rglob("*.kt"):
    lines = source_lines(source_path)
    relative = source_path.relative_to(root).as_posix()
    for index, line in enumerate(lines):
        match = re.search(r'fontSize\s*=\s*(\d+)\.sp', line)
        if match and int(match.group(1)) not in ALLOWED_FONT_SIZES:
            errors.append(
                f"{relative}:{index + 1} font size outside the type scale: {match.group(1)}sp")

# Phase D (motion): one motion vocabulary, one reduce-motion gate.
# Reading the setting outside MrmMotion means an animation can quietly ignore
# "remove animations", which is what the three shimmer bars used to do.
motion_src = (root/"app/src/main/java/com/mrm/server/ui/designsystem/MrmMotion.kt")
if not motion_src.exists():
    errors.append("the motion system (MrmMotion.kt) is missing")
else:
    motion_text = motion_src.read_text()
    for required in ("object MrmMotion", "const val Fast", "const val Base", "const val Slow",
                     "fun mrmMotionEnabled()", "fun mrmDuration(", "fun mrmScreenTransition("):
        if required not in motion_text:
            errors.append(f"motion system missing: {required}")
for source_path in (root/"app/src/main").rglob("*.kt"):
    if source_path.name == "MrmMotion.kt":
        continue
    if "ANIMATOR_DURATION_SCALE" in source_path.read_text(encoding="utf-8"):
        errors.append(f"{source_path.name}: the reduce-motion setting must only be read in MrmMotion.kt")
# The screen change must be the shared transition, not an ad-hoc animation.
if "mrmScreenTransition(motionEnabled)" not in main:
    errors.append("screen changes must use mrmScreenTransition so reduce-motion is honoured")
if "AnimatedContent(" not in main:
    errors.append("screen changes must animate through AnimatedContent")

# Phase E (responsive): a fixed height clips a button label once the system
# font grows; the minimum keeps the 48dp touch target and lets the button grow.
for source_path in (root/"app/src/main").rglob("*.kt"):
    lines = source_lines(source_path)
    relative = source_path.relative_to(root).as_posix()
    for index, line in enumerate(lines):
        if ".height(48.dp)" not in line:
            continue
        window = "\n".join(lines[max(0, index - 6):index + 7])
        if "Button(" in window or "colors =" in window or "contentPadding" in window:
            errors.append(
                f"{relative}:{index + 1} a button must use heightIn(min = 48.dp), not a fixed height")
# The reading-width cap must exist and be applied to the content column and dock,
# otherwise a tablet stretches every row across the window.
breakpoints = (root/"app/src/main/java/com/mrm/server/ui/designsystem/MrmBreakpoints.kt")
if not breakpoints.exists():
    errors.append("layout breakpoints (MrmBreakpoints.kt) are missing")
elif "val MaxContentWidth" not in breakpoints.read_text():
    errors.append("MrmBreakpoints must declare MaxContentWidth")
if main.count("Modifier.mrmContentWidth()") < 2:
    errors.append("the content column and the bottom dock must both respect MaxContentWidth")
elif "MaxContentWidth" not in breakpoints.read_text():
    errors.append("mrmContentWidth must clamp to MaxContentWidth")

# Phase F (architecture): extracted screens live in one place each. One
# definition, in its own file, and MainActivity must not grow them back.
EXTRACTED_SCREEN_NAMES = ("FileManagerScreen", "TerminalScreen", "SettingsScreen", "TunnelsScreen", "ServerDetailScreen", "BackupSection", "MaintenanceSection", "PanelsScreen",
    "PasarGuardWizard", "ThreeXUiWizard", "GenericPanelWizard",
    "TunnelWizard", "ServicesLogsSection", "SecuritySection",
    "HealthSection", "LockScreen", "OptimizationActions",
    "OptimizationOperationCard", "UpdateOverviewCard", "OperationCardShell",
    "UfwRulesMenu",
    "FirewallActions",
    "Fail2banIgnoreMenu",
    "Fail2banBannedMenu",
    "SshLoginAlertMenu",
    "TelegramAlertMenu",
    "PanelDetail",
    "PasarGuardManageActions",
    "UpdateActions",
    "UpdateOperationCard",
    "UpdateConfirmation",
)
for extracted_name in EXTRACTED_SCREEN_NAMES:
    if not ui_present(extracted_name):
        errors.append(f"{extracted_name} is missing from the extracted screens")
    if re.search(rf'fun {extracted_name}\b', main):
        errors.append(f"{extracted_name} must not be re-inlined into MainActivity")
for path in EXTRACTED_SCREENS:
    source_file = root/path
    if not source_file.exists():
        errors.append(f"extracted screen file missing: {path}")
    elif f"internal fun {source_file.stem}(" not in source_file.read_text():
        errors.append(f"{path} must keep one internal composable named after the file")
# stringResource() is a composable call. A semantics lambda is not a composable
# scope, so reading a resource there fails to compile — it has caught this work
# twice (LockScreen, then three spots in FileComponents). Compile is still the
# only proof, but this catches the mistake before the build does.
def _semantics_blocks(text):
    for m in re.finditer(r"\.(?:semantics|clearAndSetSemantics) \{", text):
        depth, i = 1, m.end()
        while depth and i < len(text):
            if text[i] == "{":
                depth += 1
            elif text[i] == "}":
                depth -= 1
            i += 1
        yield text[:m.start()].count("\n") + 1, text[m.end():i]

for _rel in [str(x.relative_to(root)) for x in sorted((root/"app/src/main/java").rglob("*.kt"))]:
    _text = (root/_rel).read_text()
    for _line, _block in _semantics_blocks(_text):
        if "stringResource(" in _block:
            errors.append(
                f"{_rel}:{_line} stringResource() inside a semantics block; "
                "use context.getString()"
            )

# Phase G ratchet: the Persian text budget only goes down. Migration moves text
# into strings.xml; nothing may add new inline literals while that is in progress.
PERSIAN_LITERAL_BUDGET = 2418
_persian_total = 0
for _f in sorted((root/"app/src/main/java").rglob("*.kt")):
    _code = re.sub(r"/\*.*?\*/", "", _f.read_text(), flags=re.DOTALL)
    _code = re.sub(r"//[^\n]*", "", _code)
    _persian_total += len(re.findall(r'"[^"\n]*[\u0600-\u06FF][^"\n]*"', _code))
if _persian_total > PERSIAN_LITERAL_BUDGET:
    errors.append(
        f"inline Persian literals grew to {_persian_total} (budget {PERSIAN_LITERAL_BUDGET}); "
        "put user-facing text in res/values/strings.xml"
    )

main_lines = len(main.splitlines())
if main_lines > 3650:
    errors.append(f"MainActivity must keep shrinking; it is {main_lines} lines (budget 13700)")

# A moved file is wired by an import. Two imports glued onto one line compile the
# same as one, which is how a merged line reached CI once; both are gated now.
for source_path in (root/"app/src/main").rglob("*.kt"):
    for line_no, line in enumerate(source_lines(source_path), 1):
        stripped = line.lstrip()
        if stripped.startswith(("//", "*")):
            continue
        if stripped.count("import ") > 1:
            errors.append(f"{source_path.relative_to(root)}:{line_no} two imports on one line")
for path in EXTRACTED_SCREENS:
    fqcn = path.split("app/src/main/java/")[1][:-3].replace("/", ".")
    if f"import {fqcn}" not in main:
        errors.append(f"MainActivity must import the extracted {fqcn}")

# A screen that moved to its own package must import the internal helpers it
# borrows. Missing one is a compile error, not a silent warning, so the gate
# checks it before CI does. Comments are stripped first: a name mentioned in prose
# is not a dependency.
def _code_only(source):
    source = re.sub(r"/\*.*?\*/", "", source, flags=re.DOTALL)
    return re.sub(r"//[^\n]*", "", source)

_internal_decls = {}
for _path in (root/"app/src/main/java/com/mrm/server").rglob("*.kt"):
    _src = _path.read_text(encoding="utf-8")
    _pkg = re.search(r"^package\s+([\w.]+)", _src, re.MULTILINE).group(1)
    for _line in _src.splitlines():
        if not _line.startswith("internal "):
            continue
        _m = re.match(r"internal (?:(?:suspend|inline|operator|infix|tailrec) )*"
                      r"(?:data |sealed |abstract |open |enum )*"
                      r"(?:class|object|interface|typealias|val|var|fun)\s+(?:<[^>]+>\s*)?"
                      r"(?:[A-Za-z_][A-Za-z0-9_.<>?]*\.)?([A-Za-z_][A-Za-z0-9_]*)", _line)
        if _m:
            _internal_decls.setdefault(_m.group(1), _pkg)
for _path in sorted((root/"app/src/main/java/com/mrm/server/ui").rglob("*.kt")):
    _src = _path.read_text()
    _pkg = re.search(r"^package\s+([\w.]+)", _src).group(1)
    _code = _code_only(_src)
    _explicit = {l.strip().split(".")[-1].split(" as ")[-1] for l in _src.splitlines()
                 if l.startswith("import ") and not l.rstrip().endswith("*")}
    _wild = [l.strip()[len("import "):].rstrip("*").rstrip(".") for l in _src.splitlines()
             if l.startswith("import ") and l.rstrip().endswith("*")]
    _local = {m.group(1) for m in re.finditer(r"^\s*(?:private |internal |public )?"
                                              r"(?:val|var|fun|class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)",
                                              _src, re.MULTILINE)}
    for _name, _decl_pkg in _internal_decls.items():
        if _name in _local or _name in _explicit or _decl_pkg == _pkg:
            continue
        if not re.search(r"(?<![A-Za-z0-9_.])" + re.escape(_name) + r"(?![A-Za-z0-9_])", _code):
            continue
        if any(_decl_pkg == w or _decl_pkg.startswith(w + ".") for w in _wild):
            continue
        errors.append(f"{_path.relative_to(root)}: borrows {_name} from {_decl_pkg} without an import")

# A moved declaration leaves a stale import behind: the old package compiles as
# an unresolved reference and the call site loses type inference, which surfaces
# as "cannot infer a type" far from the cause. Every com.mrm.server import must
# name a declaration that exists in exactly that package.
_declared_by_pkg = {}
for _path in (root/"app/src/main/java").rglob("*.kt"):
    _src = _path.read_text(encoding="utf-8")
    _pkg = re.search(r"^package\s+([\w.]+)", _src, re.MULTILINE).group(1)
    for _line in _src.splitlines():
        if not _line or _line[0].isspace() or _line.startswith(("import", "package", "@", "//", "*")):
            continue
        _m = re.match(r"^(?:(?:internal|private|public) )?(?:(?:suspend|inline|operator|infix|tailrec) )*"
                      r"(?:data |sealed |abstract |open |enum )*"
                      r"(?:class|object|interface|typealias|val|var|fun)\s+(?:<[^>]+>\s*)?"
                      r"(?:[A-Za-z_][A-Za-z0-9_.<>?]*\.)?([A-Za-z_][A-Za-z0-9_]*)", _line)
        if _m:
            _declared_by_pkg.setdefault(_pkg, set()).add(_m.group(1))
for _path in (root/"app/src/main/java").rglob("*.kt"):
    for _line in _path.read_text(encoding="utf-8").splitlines():
        if not _line.startswith("import com.mrm.server.") or _line.rstrip().endswith("*") or " as " in _line:
            continue
        _pkg, _, _name = _line[len("import "):].strip().rpartition(".")
        if _name in ("R", "BuildConfig"):
            continue                     # generated by the Android plugin
        if _name not in _declared_by_pkg.get(_pkg, set()):
            errors.append(f"{_path.relative_to(root)}: stale import {_pkg}.{_name}")

# Phase G (strings): a migrated file must not grow Persian literals back. Every
# user-facing string lives in strings.xml, so the text can be reviewed and
# translated without reading Kotlin.
STRINGS_MIGRATED = (
    "app/src/main/java/com/mrm/server/ui/settings/SettingsScreen.kt",
    "app/src/main/java/com/mrm/server/ui/lock/LockScreen.kt",
    "app/src/main/java/com/mrm/server/ui/servers/AddServerScreen.kt",
    "app/src/main/java/com/mrm/server/ui/tunnels/TunnelWizard.kt",
    "app/src/main/java/com/mrm/server/ui/files/FileComponents.kt",
    "app/src/main/java/com/mrm/server/ui/files/FileManagerScreen.kt",
    "app/src/main/java/com/mrm/server/ui/panels/PasarGuardWizard.kt",
    "app/src/main/java/com/mrm/server/ui/panels/GenericPanelWizard.kt",
    "app/src/main/java/com/mrm/server/ui/backup/BackupSection.kt",
)

# Some files mix user-facing labels with text that must stay in code (operation
# titles, log lines, strings built from runtime values). Those migrate in steps:
# the budget is the number of Persian literals still allowed in the file and it
# may only go down. A file leaves this map only when it reaches zero.
STRINGS_PARTIAL_BUDGET = {
    # MainActivity left this map: its last ten literals (the server-lock refusal,
    # the status words and the launch failure detail) now take a Context and read
    # from strings.xml, so the file is fully migrated. A regression there is caught
    # by the global inline-literal budget below.
    # One literal is a search key, not text: the precheck reports a busy port with
    # a Persian sentence and the wizard looks for "اشغال" inside it. Moving that
    # word to resources would break the match, so the file keeps exactly one.
    "app/src/main/java/com/mrm/server/ui/panels/ThreeXUiWizard.kt": 1,
}
for _rel, _budget in STRINGS_PARTIAL_BUDGET.items():
    _path = root/_rel
    if not _path.exists():
        errors.append(f"partially migrated file missing: {_rel}")
        continue
    _code = re.sub(r"/\*.*?\*/", "", _path.read_text(), flags=re.DOTALL)
    _code = re.sub(r"//[^\n]*", "", _code)
    _left = len(re.findall(r'"[^"\n]*[\u0600-\u06FF][^"\n]*"', _code))
    if _left > _budget:
        errors.append(
            f"{_rel} grew back to {_left} inline Persian literals (budget {_budget}); "
            "move the new text to strings.xml"
        )
# The resource file and the code must agree in both directions: an unknown id will
# not compile, and an unused entry is text nobody reads.
_declared_strings = set(re.findall(r'<string name="([^"]+)"', strings_source))
_used_strings = set(re.findall(r"R\.string\.([A-Za-z0-9_]+)", ui_source))
for _name in sorted(_used_strings - _declared_strings):
    errors.append(f"R.string.{_name} is used but not declared in strings.xml")
for _name in sorted(_declared_strings - _used_strings):
    errors.append(f"strings.xml entry {_name} is not used anywhere")
# Wording guard: these four sentences were built in Kotlin until the Context pass.
# The plumbing changed, the words must not.
for _name, _needle in (
    ("operation_lock_unknown_state", "اول «بررسی دوباره» را بزن تا قفل آزاد شود."),
    ("operation_lock_busy", "تا پایانش صبر کن."),
    ("launch_exit_code", "کد خروج %1$s"),
    ("launch_ssh_error", "خطای SSH"),
):
    if _needle not in strings_source:
        errors.append(f"wording drift: {_name} must still read «{_needle}»")
for _rel in STRINGS_MIGRATED:
    _path = root/_rel
    if not _path.exists():
        errors.append(f"migrated file missing: {_rel}")
        continue
    _code = re.sub(r"/\*.*?\*/", "", _path.read_text(), flags=re.DOTALL)
    for _n, _line in enumerate(_code.splitlines(), 1):
        _bare = re.sub(r"//[^\n]*", "", _line)
        if re.search(r'"[^"\n]*[\u0600-\u06FF]', _bare):
            errors.append(f"{_rel}:{_n} Persian literal must live in strings.xml")
# Compose: a numeric literal in mutableStateOf boxes the value on every write.
# mutableIntStateOf / mutableLongStateOf / mutableFloatStateOf keep it primitive
# and behave identically otherwise (same structural equality, same delegation).
for _path in sorted((root/"app/src").rglob("*.kt")):
    for _n, _line in enumerate(_path.read_text().split("\n"), 1):
        _bare = re.sub(r"//[^\n]*", "", _line)
        if re.search(r"mutableStateOf\(\s*-?[0-9]", _bare) or (
            "mutableStateOf(" in _bare and re.search(r"currentTimeMillis|nanoTime", _bare)
        ):
            errors.append(
                f"{_path.relative_to(root)}:{_n} boxes a numeric literal; "
                "use mutableInt/Long/FloatStateOf"
            )
# Warn-only: signing/keystore.enc is bot-committed on remote main and
# may be absent in a local checkout; that must not fail local gates.
if not (root/"signing/keystore.enc").exists():
    print("warning: signing/keystore.enc absent in this checkout "
          "(present on remote main; CI decrypts it)", file=sys.stderr)


# Stage 1a (1.4.59, F-01..F-07): lockout/exposure fixes must not regress.
_maint = (root/"app/src/main/java/com/mrm/server/model/Maintenance.kt").read_text()
_backup = (root/"app/src/main/java/com/mrm/server/model/Backup.kt").read_text()
_shellq = (root/"app/src/main/java/com/mrm/server/model/ShellQuote.kt").read_text()
_section = (root/"app/src/main/java/com/mrm/server/ui/maintenance/MaintenanceSection.kt").read_text()
for _req, _src, _name in [
    ("--same-owner", _backup, "F-01 owner preservation"),
    ("--same-permissions", _backup, "F-01 mode preservation"),
    ("rolling back from the pre-restore safety backup", _backup, "F-01 rollback"),
    ("ACTIVE_SERVICES", _backup, "F-01 previously-active restart"),
    ("mktemp -d /tmp/.mrm-run.XXXXXX", _shellq, "F-02 private run dir"),
    ("install -m 700 /dev/stdin", _shellq, "F-02 atomic script install"),
    ("decision_list=", _maint, "F-03 exposed counting"),
    ("docker_unknown", _maint, "F-03 unknown on probe failure"),
    ("--numeric-owner", _backup, "F-01 numeric owner"),
    ("ABSENT_PATHS", _backup, "F-01 absent-root rollback"),
    ("MRM_PASS_FILE", _backup, "F-02 pass in run dir"),
    ("MRM_SECRET_FILE", _maint, "F-02 telegram secret in run dir"),
    ("exclusiveStdinSecretFile", _shellq, "F-02 exclusive secret creation"),
    ("ufw already active; nothing changed", _maint, "F-04 server-real toggle"),
    ("not registered; ufw not enabled", _maint, "F-04 pre-enable verification"),
    ("guardedPorts", _maint, "F-05 semantic delete guard"),
    ("appProfile", _maint, "F-05 app-profile parse"),
    ("freshBefore.sshConnectionPort", _section, "F-06 real ssh port launch"),
    ("real ssh port unknown; nothing changed", _maint, "F-06 fail closed"),
    ("prefix in 24..32", _maint, "F-07 ipv4 cap"),
    ("prefix in 64..128", _maint, "F-07 ipv6 cap"),
    ("isPreservableIgnoreEntry", _maint, "F-07 preservation"),
    ("no verifiable sshd log source", _maint, "F-07 backend evidence"),
    ("manual sshd jail exists", _maint, "F-07 manual sshd refusal"),
]:
    if _req not in _src:
        errors.append(f"stage1a gate missing: {_name} ({_req})")
for _banned, _src, _name in [
    ("try-restart", _backup, "F-01 try-restart back"),
    ("--no-same-owner", _backup, "F-01 root-owned restore back"),
    ("--no-same-permissions", _backup, "F-01 mode-stripping restore back"),
    (".mrm-maint-${task.id}.sh", _maint, "F-02 fixed maint script path back"),
    (".mrm-backup-${op.id}.sh", _backup, "F-02 fixed backup script path back"),
    ("head -n 200", _maint, "F-05 200-rule cap back"),
    ("head -n 1000", _maint, "F-05 1000-rule cap back"),
    (".mrm-backup-pass", _backup, "F-02 fixed pass path back"),
    (".mrm-telegram-secret", _maint, "F-02 fixed telegram secret path back"),
    ("launchSpec(task, freshBefore, server.port)", _section, "F-06 profile port launch back"),
    ("prefix in 16..32", _maint, "F-07 broad ipv4 cap back"),
    ("prefix in 32..128", _maint, "F-07 broad ipv6 cap back"),
]:
    if _banned in _src:
        errors.append(f"stage1a regression: {_name} ({_banned})")

print("\n".join(errors) if errors else f"gates OK · inline Persian literals {_persian_total}/{PERSIAN_LITERAL_BUDGET}")
sys.exit(1 if errors else 0)
