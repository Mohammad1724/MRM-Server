package com.mrm.server.model

import java.util.Base64

/**
 * Server-side tunnel setup: pinned official binary (or official package
 * repo for WireGuard/AmneziaWG/Tailscale/ZeroTier), config under
 * /etc/mrm-tunnels/<id> (0600, contains secrets), systemd unit
 * mrm-tunnel-<id>, health gate on service + listening socket, and a
 * client handover file the app reads once, stores encrypted in the
 * phone vault and deletes from the server.
 *
 * Binaries live in /usr/local/lib/mrm-tunnels/<id> so a tunnel core
 * never overwrites a panel-managed Xray/sing-box. Secrets travel on
 * the SSH channel's stdin (never inside the exec command, where they
 * would show in remote ps argv) into a root-only 0600 credentials
 * file deleted by trap; they never appear in the install script or
 * log. No install runs in tests.
 */
object TunnelInstall {
    fun logPath(tunnel: TunnelInfo) = "/root/.mrm/${tunnel.id}-tunnel.log"
    fun statusPath(tunnel: TunnelInfo) = "/root/.mrm/${tunnel.id}-tunnel.status"
    fun scriptPath(tunnel: TunnelInfo) = "/root/.mrm/${tunnel.id}-tunnel.sh"
    fun credentialsPath(tunnel: TunnelInfo) = "/root/.mrm/${tunnel.id}-tunnel.env"
    fun handoverPath(tunnel: TunnelInfo) = "/root/.mrm/${tunnel.id}-handover.txt"
    fun binDir(tunnel: TunnelInfo) = "/usr/local/lib/mrm-tunnels/${tunnel.id}"
    fun configDir(tunnel: TunnelInfo) = "/etc/mrm-tunnels/${tunnel.id}"

    fun unitName(tunnel: TunnelInfo): String = when (tunnel.id) {
        "wireguard" -> "wg-quick@mrmwg0.service"
        "amneziawg" -> "awg-quick@mrmag0.service"
        "hysteria2" -> "hysteria-server.service"
        "cloudflare" -> "cloudflared.service"
        "tailscale" -> "tailscaled.service"
        "zerotier" -> "zerotier-one.service"
        else -> "mrm-tunnel-${tunnel.id}.service"
    }

    fun credentialsFile(options: TunnelOptions, serverHost: String): String = listOf(
        "MRM_ROLE=${shellQuote(options.role.name)}",
        "MRM_PORT=${shellQuote(options.port.toString())}",
        "MRM_SECONDARY_PORT=${shellQuote(options.secondaryPort.toString())}",
        "MRM_REMOTE_HOST=${shellQuote(options.remoteHost.trim())}",
        "MRM_REMOTE_PORT=${shellQuote(options.remotePort.toString())}",
        "MRM_LOCAL_PORT=${shellQuote(options.localPort.toString())}",
        "MRM_DOMAIN=${shellQuote(options.domain.trim())}",
        "MRM_EMAIL=${shellQuote(options.email.trim())}",
        "MRM_USERNAME=${shellQuote(options.username.trim())}",
        "MRM_SECRET=${shellQuote(options.secret.trim())}",
        "MRM_EXTRA=${shellQuote(options.extra.trim())}",
        "MRM_PATH=${shellQuote(options.path.trim())}",
        "MRM_EXIT_NODE=${shellQuote(if (options.exitNode) "1" else "0")}",
        "MRM_HOST=${shellQuote(serverHost)}"
    ).joinToString("\n") + "\n"

    fun installScript(tunnel: TunnelInfo): String {
        val body = when (tunnel.id) {
            "frp" -> frpBody(tunnel)
            "backpack" -> backpackBody(tunnel)
            "kariz" -> karizBody(tunnel)
            "backhaul" -> backhaulBody(tunnel)
            "rathole" -> ratholeBody(tunnel)
            "gost" -> gostBody(tunnel)
            "chisel" -> chiselBody(tunnel)
            "wstunnel" -> wstunnelBody(tunnel)
            "bore" -> boreBody(tunnel)
            "wireguard" -> wireguardBody(tunnel, amnezia = false)
            "amneziawg" -> wireguardBody(tunnel, amnezia = true)
            "hysteria2" -> hysteriaBody(tunnel)
            "tuic" -> tuicBody(tunnel)
            "xray" -> xrayBody(tunnel)
            "sing-box" -> singBoxBody(tunnel)
            "shadowsocks" -> shadowsocksBody(tunnel)
            "cloudflare" -> cloudflareBody(tunnel)
            "tailscale" -> tailscaleBody(tunnel)
            "zerotier" -> zerotierBody(tunnel)
            "nebula" -> nebulaBody(tunnel)
            else -> "fail 20"
        }
        return """
            #!/bin/bash
            umask 077
            mkdir -p /root/.mrm && chmod 700 /root/.mrm || exit 11
            echo running > ${statusPath(tunnel)}
            WORK=${'$'}(mktemp -d /tmp/.mrm-tunnel.XXXXXX) || { echo "failed:11" > ${statusPath(tunnel)}; rm -f ${credentialsPath(tunnel)}; exit 11; }
            finish() {
              code=${'$'}?
              rm -f ${credentialsPath(tunnel)}
              rm -rf "${'$'}WORK"
              if [ "${'$'}code" -eq 0 ]; then echo done > ${statusPath(tunnel)}; else echo "failed:${'$'}code" > ${statusPath(tunnel)}; fi
            }
            trap finish EXIT
            fail() { echo "failed:${'$'}1" > ${statusPath(tunnel)}; exit "${'$'}1"; }
            $YAML_JSON_DQ_HELPERS
            BIN=${binDir(tunnel)}
            CFG=${configDir(tunnel)}
            HAND=${handoverPath(tunnel)}
            UNIT=${unitName(tunnel)}
            arch_name() {
              case "${'$'}(uname -m)" in
                x86_64|amd64) echo amd64 ;;
                aarch64|arm64) echo arm64 ;;
                *) return 1 ;;
              esac
            }
            ARCH=${'$'}(arch_name) || ARCH=""
            download() { curl -fsSL "${'$'}1" -o "${'$'}2" || fail 10; }
            github_asset() {
              url=${'$'}(curl -fsSL "https://api.github.com/repos/${'$'}1/releases/tags/${'$'}2" | grep -o 'https://[^"]*releases/download/[^"]*' | grep -E "${'$'}3" | head -n 1)
              [ -n "${'$'}url" ] || fail 10
              download "${'$'}url" "${'$'}4"
            }
            ensure_pkg() {
              command -v "${'$'}1" >/dev/null 2>&1 && return 0
              if command -v apt-get >/dev/null 2>&1; then
                sudo apt-get update -qq && sudo apt-get install -y -qq "${'$'}2" || fail 14
              elif command -v dnf >/dev/null 2>&1; then
                sudo dnf install -y "${'$'}2" || fail 14
              elif command -v yum >/dev/null 2>&1; then
                sudo yum install -y "${'$'}2" || fail 14
              else
                fail 14
              fi
            }
            write_unit() {
              sudo tee "/etc/systemd/system/${'$'}UNIT" >/dev/null <<UNIT_EOF
            [Unit]
            Description=MRM tunnel ${tunnel.name}
            After=network-online.target
            Wants=network-online.target
            [Service]
            Type=simple
            ExecStart=${'$'}1
            Restart=on-failure
            RestartSec=5
            LimitNOFILE=1048576
            [Install]
            WantedBy=multi-user.target
            UNIT_EOF
            }
            backup_file() {
              if [ -f "${'$'}1" ]; then sudo cp -a "${'$'}1" "${'$'}1.mrm-bak-${'$'}(date +%s)" || true; fi
            }
            open_firewall() {
              if command -v ufw >/dev/null 2>&1 && sudo ufw status 2>/dev/null | grep -qi '^Status: active'; then
                sudo ufw allow "${'$'}1/${'$'}2" >/dev/null 2>&1 || true
              fi
            }
            finish_service() {
              sudo systemctl daemon-reload || fail 21
              sudo systemctl enable "${'$'}UNIT" >/dev/null 2>&1 || fail 21
              sudo systemctl restart "${'$'}UNIT" || fail 21
              sleep 3
              if ! sudo systemctl is-active --quiet "${'$'}UNIT"; then
                sudo journalctl -u "${'$'}UNIT" -n 50 --no-pager 2>/dev/null || true
                fail 22
              fi
            }
            {
              [ -s ${credentialsPath(tunnel)} ] || fail 9
              set -a
              . ${credentialsPath(tunnel)}
              set +a
              sudo mkdir -p "${'$'}BIN" "${'$'}CFG"
              sudo chmod 700 "${'$'}CFG"
              : > "${'$'}HAND"; chmod 600 "${'$'}HAND"
              echo "[mrm] setting up ${tunnel.name} ${tunnel.version} role=${'$'}MRM_ROLE"
            ${body.prependIndent("  ")}
              unset MRM_SECRET MRM_EXTRA
              echo "[mrm] tunnel setup finished"
              exit 0
            } >> ${logPath(tunnel)} 2>&1
        """.trimIndent()
    }

    /** Script base64 in the command; credentials only on stdin (0600). */
    fun launchSpec(
        tunnel: TunnelInfo,
        options: TunnelOptions,
        serverHost: String
    ): LaunchSpec {
        val script = Base64.getEncoder()
            .encodeToString(installScript(tunnel).toByteArray(Charsets.UTF_8))
        val setup = "${noSymlink("/root/.mrm")} && mkdir -p /root/.mrm && chmod 700 /root/.mrm" +
            " && printf '%s' '$script' | base64 -d > ${scriptPath(tunnel)}" +
            " && ${stdinSecretFile(credentialsPath(tunnel))}" +
            " && chmod 700 ${scriptPath(tunnel)}" +
            " && : > ${logPath(tunnel)} && chmod 600 ${logPath(tunnel)}" +
            " && : > ${statusPath(tunnel)} && chmod 600 ${statusPath(tunnel)}"
        return LaunchSpec(
            detachedLaunch(setup, scriptPath(tunnel)),
            credentialsFile(options, serverHost).toByteArray(Charsets.UTF_8)
        )
    }

    fun pollCommand(tunnel: TunnelInfo): String =
        "cat ${statusPath(tunnel)} 2>/dev/null; echo ---LOG---; tail -n 60 ${logPath(tunnel)} 2>/dev/null"

    fun parseProgress(output: String): PasarGuardInstall.InstallProgress =
        PasarGuardInstall.parseProgress(output)

    /** Read the handover once; the app deletes it right after. */
    fun handoverCommand(tunnel: TunnelInfo): String =
        "cat ${handoverPath(tunnel)} 2>/dev/null"

    fun deleteHandoverCommand(tunnel: TunnelInfo): String =
        "rm -f ${handoverPath(tunnel)}; echo deleted"

    fun healthCommand(tunnel: TunnelInfo, options: TunnelOptions): String {
        val listen = TunnelSetup.listenPorts(tunnel, options)
        // One key per port+protocol: a multi-port tunnel (control +
        // public, or TCP+UDP) is only "listening" when every socket
        // is up, never when just the last checked one is.
        val checks = listen.flatMap { (port, proto) ->
            val protos = if (proto == "both") listOf("tcp", "udp") else listOf(proto)
            protos.map { p ->
                val flag = if (p == "udp") "-ulnH" else "-tlnH"
                "if ss $flag 2>/dev/null | awk '{print ${'$'}4}' | sed 's/.*://' | grep -qx '$port'; " +
                    "then echo 'listening_${port}_$p=1'; else echo 'listening_${port}_$p=0'; fi"
            }
        }
        val listenCheck = if (checks.isEmpty()) "echo 'listening=1'"
        else checks.joinToString("\n")
        return """
            printf 'service=%s\n' "${'$'}(systemctl is-active ${unitName(tunnel)} 2>/dev/null)"
            $listenCheck
            printf 'unit=%s\n' '${unitName(tunnel)}'
        """.trimIndent()
    }

    data class Health(
        val serviceActive: Boolean,
        val listening: Boolean,
        val unit: String
    )

    fun parseHealth(output: String): Health {
        val values = linkedMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val sep = line.indexOf('=')
            if (sep > 0) values[line.substring(0, sep).trim()] =
                line.substring(sep + 1).trim()
        }
        val perSocket = values.filterKeys { it.startsWith("listening_") }.values
        return Health(
            serviceActive = values["service"] == "active",
            listening = if (perSocket.isNotEmpty()) {
                perSocket.all { it == "1" }
            } else {
                values["listening"] == "1"
            },
            unit = values["unit"].orEmpty()
        )
    }

    enum class ManageAction(val label: String, val needsConfirmation: Boolean) {
        RESTART("ری‌استارت", true),
        LOGS("لاگ", false),
        STOP("توقف و غیرفعال‌کردن", true)
    }

    fun manageCommand(tunnel: TunnelInfo, action: ManageAction): String =
        when (action) {
            ManageAction.RESTART ->
                "sudo -n systemctl restart ${unitName(tunnel)} && systemctl is-active ${unitName(tunnel)}"
            ManageAction.LOGS ->
                "timeout 15 sudo -n journalctl -u ${unitName(tunnel)} -n 120 --no-pager 2>&1 | tail -n 120"
            ManageAction.STOP ->
                "sudo -n systemctl disable --now ${unitName(tunnel)} && echo stopped"
        }

    // ---- per-tunnel bodies (bash, secrets only via $MRM_* env) ----

    private fun frpBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/fatedier/frp/releases/download/v0.72.1/frp_0.72.1_linux_${'$'}ARCH.tar.gz" ${'$'}WORK/frp.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="2cd1ea94ad059d457d52a74a5346fa7807ed196187405e834f5547df20ee4394" ;;
          arm64) mrm_expected="3e871c34999cc25a20078fe3ccd3e58c6bdd339abe7a07320c5431cb08f0ce2d" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/frp.tar.gz" | sha256sum -c - >/dev/null || fail 12
        download "https://github.com/fatedier/frp/releases/download/v0.72.1/frp_sha256_checksums.txt" ${'$'}WORK/frp-checksums.txt
        (cd "${'$'}WORK" && grep "frp_0.72.1_linux_${'$'}ARCH.tar.gz" frp-checksums.txt | sed 's| .*|  frp.tar.gz|' | sha256sum -c -) || fail 12
        rm -rf ${'$'}WORK/frp-extract && mkdir -p ${'$'}WORK/frp-extract
        tar -xzf ${'$'}WORK/frp.tar.gz -C ${'$'}WORK/frp-extract --strip-components=1 || fail 12
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          sudo install -m 0755 ${'$'}WORK/frp-extract/frps "${'$'}BIN/frps" || fail 12
          backup_file "${'$'}CFG/frps.toml"
          sudo tee "${'$'}CFG/frps.toml" >/dev/null <<EOF
        bindPort = ${'$'}MRM_PORT
        auth.method = "token"
        auth.token = "${'$'}MRM_SECRET"
        transport.tls.force = true
        allowPorts = [{ start = ${'$'}MRM_SECONDARY_PORT, end = ${'$'}MRM_SECONDARY_PORT }]
        EOF
          sudo chmod 600 "${'$'}CFG/frps.toml"
          "${'$'}BIN/frps" verify -c "${'$'}CFG/frps.toml" || fail 13
          write_unit "${'$'}BIN/frps -c ${'$'}CFG/frps.toml"
          open_firewall "${'$'}MRM_PORT" tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # FRP client (foreign server) frpc.toml
        serverAddr = "${'$'}MRM_HOST"
        serverPort = ${'$'}MRM_PORT
        auth.method = "token"
        auth.token = "${'$'}MRM_SECRET"
        transport.tls.enable = true
        [[proxies]]
        name = "panel"
        type = "tcp"
        localIP = "127.0.0.1"
        localPort = ${'$'}MRM_LOCAL_PORT
        remotePort = ${'$'}MRM_SECONDARY_PORT
        EOF
        else
          sudo install -m 0755 ${'$'}WORK/frp-extract/frpc "${'$'}BIN/frpc" || fail 12
          backup_file "${'$'}CFG/frpc.toml"
          sudo tee "${'$'}CFG/frpc.toml" >/dev/null <<EOF
        serverAddr = "${'$'}MRM_REMOTE_HOST"
        serverPort = ${'$'}MRM_REMOTE_PORT
        auth.method = "token"
        auth.token = "${'$'}MRM_SECRET"
        transport.tls.enable = true
        [[proxies]]
        name = "panel"
        type = "tcp"
        localIP = "127.0.0.1"
        localPort = ${'$'}MRM_LOCAL_PORT
        remotePort = ${'$'}MRM_SECONDARY_PORT
        EOF
          sudo chmod 600 "${'$'}CFG/frpc.toml"
          "${'$'}BIN/frpc" verify -c "${'$'}CFG/frpc.toml" || fail 13
          write_unit "${'$'}BIN/frpc -c ${'$'}CFG/frpc.toml"
          echo "FRP client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public port ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        finish_service
    """.trimIndent()


    private fun backpackBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/AminMGMT/BackPack/releases/download/v2.1.0/backpack_linux_${'$'}ARCH.tar.gz" ${'$'}WORK/backpack.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="40085b14211e496b8f54888d17414544af3ee45e5bf95bef5dcbb858af7c7a38" ;;
          arm64) mrm_expected="fb133132e818f73be0c9fbb93f8b51ad445232b843ff5cf47868e35410acc4cc" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/backpack.tar.gz" | sha256sum -c - >/dev/null || fail 12
        download "https://github.com/AminMGMT/BackPack/releases/download/v2.1.0/SHA256SUMS" ${'$'}WORK/backpack-sums.txt
        (cd "${'$'}WORK" && grep -E "backpack_linux_${'$'}ARCH.tar.gz" backpack-sums.txt | sed 's| .*|  backpack.tar.gz|' | sha256sum -c -) || fail 12
        rm -rf ${'$'}WORK/backpack-extract && mkdir -p ${'$'}WORK/backpack-extract
        tar -xzf ${'$'}WORK/backpack.tar.gz -C ${'$'}WORK/backpack-extract || fail 12
        bp_bin=${'$'}(find ${'$'}WORK/backpack-extract -maxdepth 2 -name backpack -type f | head -n 1)
        [ -n "${'$'}bp_bin" ] || fail 12
        sudo install -m 0755 "${'$'}bp_bin" "${'$'}BIN/backpack" || fail 12
        backup_file "${'$'}CFG/config.toml"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [server]
        bind_addr = "0.0.0.0:${'$'}MRM_PORT"
        transport = "tcp"
        token = "${'$'}MRM_SECRET"
        peer_auth = "required"
        accept_udp = false
        sniffer = false
        web_port = 0
        log_level = "info"
        ports = ["${'$'}MRM_SECONDARY_PORT=127.0.0.1:${'$'}MRM_LOCAL_PORT"]
        EOF
          open_firewall "${'$'}MRM_PORT" tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # BackPack client (foreign server) config.toml
        [client]
        remote_addr = "${'$'}MRM_HOST:${'$'}MRM_PORT"
        transport = "tcp"
        token = "${'$'}MRM_SECRET"
        peer_auth = "required"
        connection_pool = 8
        retry_interval = 3
        sniffer = false
        web_port = 0
        log_level = "info"
        EOF
        else
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [client]
        remote_addr = "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT"
        transport = "tcp"
        token = "${'$'}MRM_SECRET"
        peer_auth = "required"
        connection_pool = 8
        retry_interval = 3
        sniffer = false
        web_port = 0
        log_level = "info"
        EOF
          echo "BackPack client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        sudo chmod 600 "${'$'}CFG/config.toml"
        "${'$'}BIN/backpack" check -c "${'$'}CFG/config.toml" || fail 13
        write_unit "${'$'}BIN/backpack -c ${'$'}CFG/config.toml"
        finish_service
    """.trimIndent()

    private fun karizBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://raw.githubusercontent.com/Erfan-XRay/Kariz/1687cd88d038fec925878a9d6ad17bac86392d5d/scripts/kariz.sh" ${'$'}WORK/kariz.sh
        echo "b18379f0e8254a7cfae145bda085e7494c2cdb5a9b12d0b233b222e454008b57  ${'$'}WORK/kariz.sh" | sha256sum -c - >/dev/null || fail 12
        sudo bash ${'$'}WORK/kariz.sh install --version v2.9.1 || fail 12
        [ -x /usr/local/bin/kariz ] || fail 12
        backup_file "${'$'}CFG/config.toml"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        role = "entry"
        mode = "reverse"
        profile = "balanced"
        [tunnel]
        transport = "tcpmux"
        listen = "0.0.0.0:${'$'}MRM_PORT"
        token = "${'$'}MRM_SECRET"
        [[forward]]
        listen = "0.0.0.0:${'$'}MRM_SECONDARY_PORT"
        target = "127.0.0.1:${'$'}MRM_LOCAL_PORT"
        protocol = "tcp"
        [log]
        level = "info"
        EOF
          open_firewall "${'$'}MRM_PORT" tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # Kariz exit (foreign server) config.toml
        role = "exit"
        mode = "reverse"
        profile = "balanced"
        [tunnel]
        transport = "tcpmux"
        remote = "${'$'}MRM_HOST:${'$'}MRM_PORT"
        token = "${'$'}MRM_SECRET"
        pool = 8
        [log]
        level = "info"
        EOF
        else
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        role = "exit"
        mode = "reverse"
        profile = "balanced"
        [tunnel]
        transport = "tcpmux"
        remote = "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT"
        token = "${'$'}MRM_SECRET"
        pool = 8
        [log]
        level = "info"
        EOF
          echo "Kariz exit -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        sudo chmod 600 "${'$'}CFG/config.toml"
        /usr/local/bin/kariz check -c "${'$'}CFG/config.toml" || fail 13
        write_unit "/usr/local/bin/kariz run -c ${'$'}CFG/config.toml"
        finish_service
    """.trimIndent()

    private fun backhaulBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/Musixal/Backhaul/releases/download/v0.7.2/backhaul_linux_${'$'}ARCH.tar.gz" ${'$'}WORK/backhaul.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="57bf95c2eabeddb1152d2e94ac42f4310883ce0fb909ee2a57bd53503b2dabbc" ;;
          arm64) mrm_expected="9a424c97ff16fc3f682e8314c418790d2b5bf3136e008edbb6cd402ea00999f6" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/backhaul.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/backhaul-extract && mkdir -p ${'$'}WORK/backhaul-extract
        tar -xzf ${'$'}WORK/backhaul.tar.gz -C ${'$'}WORK/backhaul-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/backhaul-extract/backhaul "${'$'}BIN/backhaul" || fail 12
        backup_file "${'$'}CFG/config.toml"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [server]
        bind_addr = "0.0.0.0:${'$'}MRM_PORT"
        transport = "tcpmux"
        token = "${'$'}MRM_SECRET"
        accept_udp = false
        sniffer = false
        web_port = 0
        log_level = "info"
        ports = ["${'$'}MRM_SECONDARY_PORT=${'$'}MRM_LOCAL_PORT"]
        EOF
          open_firewall "${'$'}MRM_PORT" tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # Backhaul client (foreign server) config.toml
        [client]
        remote_addr = "${'$'}MRM_HOST:${'$'}MRM_PORT"
        transport = "tcpmux"
        token = "${'$'}MRM_SECRET"
        connection_pool = 8
        retry_interval = 3
        sniffer = false
        web_port = 0
        log_level = "info"
        EOF
        else
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [client]
        remote_addr = "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT"
        transport = "tcpmux"
        token = "${'$'}MRM_SECRET"
        connection_pool = 8
        retry_interval = 3
        sniffer = false
        web_port = 0
        log_level = "info"
        EOF
          echo "Backhaul client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        sudo chmod 600 "${'$'}CFG/config.toml"
        write_unit "${'$'}BIN/backhaul -c ${'$'}CFG/config.toml"
        finish_service
    """.trimIndent()

    private fun ratholeBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        ensure_pkg unzip unzip
        if [ "${'$'}ARCH" = "amd64" ]; then
          # Rathole v0.5.0 assets publish no digest or sums file; this download stays pinned by release tag only (audit phase 3b).
          github_asset rathole-org/rathole v0.5.0 'x86_64-unknown-linux-gnu\.zip' ${'$'}WORK/rathole.zip
        else
          github_asset rathole-org/rathole v0.5.0 'aarch64.*linux.*\.zip' ${'$'}WORK/rathole.zip
        fi
        rm -rf ${'$'}WORK/rathole-extract && mkdir -p ${'$'}WORK/rathole-extract
        unzip -o -q ${'$'}WORK/rathole.zip -d ${'$'}WORK/rathole-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/rathole-extract/rathole "${'$'}BIN/rathole" || fail 12
        backup_file "${'$'}CFG/config.toml"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          keys=${'$'}("${'$'}BIN/rathole" --genkey 2>/dev/null) || fail 13
          priv=${'$'}(printf '%s\n' "${'$'}keys" | grep -oiE '[A-Za-z0-9+/]{42,}={0,2}' | head -n 1)
          pub=${'$'}(printf '%s\n' "${'$'}keys" | grep -oiE '[A-Za-z0-9+/]{42,}={0,2}' | tail -n 1)
          [ -n "${'$'}priv" ] && [ -n "${'$'}pub" ] && [ "${'$'}priv" != "${'$'}pub" ] || fail 13
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [server]
        bind_addr = "0.0.0.0:${'$'}MRM_PORT"
        [server.transport]
        type = "noise"
        [server.transport.noise]
        local_private_key = "${'$'}priv"
        [server.services.panel]
        token = "${'$'}MRM_SECRET"
        bind_addr = "0.0.0.0:${'$'}MRM_SECONDARY_PORT"
        EOF
          open_firewall "${'$'}MRM_PORT" tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # Rathole client (foreign server) config.toml
        [client]
        remote_addr = "${'$'}MRM_HOST:${'$'}MRM_PORT"
        [client.transport]
        type = "noise"
        [client.transport.noise]
        remote_public_key = "${'$'}pub"
        [client.services.panel]
        token = "${'$'}MRM_SECRET"
        local_addr = "127.0.0.1:${'$'}MRM_LOCAL_PORT"
        EOF
          write_unit "${'$'}BIN/rathole -s ${'$'}CFG/config.toml"
        else
          sudo tee "${'$'}CFG/config.toml" >/dev/null <<EOF
        [client]
        remote_addr = "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT"
        [client.transport]
        type = "noise"
        [client.transport.noise]
        remote_public_key = "${'$'}MRM_EXTRA"
        [client.services.panel]
        token = "${'$'}MRM_SECRET"
        local_addr = "127.0.0.1:${'$'}MRM_LOCAL_PORT"
        EOF
          echo "Rathole client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
          write_unit "${'$'}BIN/rathole -c ${'$'}CFG/config.toml"
        fi
        sudo chmod 600 "${'$'}CFG/config.toml"
        finish_service
    """.trimIndent()

    private fun gostBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/go-gost/gost/releases/download/v3.3.3/gost_3.3.3_linux_${'$'}ARCH.tar.gz" ${'$'}WORK/gost.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="f4c1255dc892a7014c0ad6e5f1c3573108f7bea4403f04f21873406ab58aa666" ;;
          arm64) mrm_expected="4c704c92df6eeea8a3b08d0de4fd3c44343095a20136b3b6cf334f98d2f174ab" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/gost.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/gost-extract && mkdir -p ${'$'}WORK/gost-extract
        tar -xzf ${'$'}WORK/gost.tar.gz -C ${'$'}WORK/gost-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/gost-extract/gost "${'$'}BIN/gost" || fail 12
        backup_file "${'$'}CFG/gost.yml"
        case "${'$'}MRM_ROLE" in
          FORWARD)
            sudo tee "${'$'}CFG/gost.yml" >/dev/null <<EOF
        services:
        - name: relay-tcp
          addr: ":${'$'}MRM_PORT"
          handler: { type: tcp }
          listener: { type: tcp }
          forwarder:
            nodes:
            - name: target-0
              addr: ${'$'}(yaml_dq "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT")
        - name: relay-udp
          addr: ":${'$'}MRM_PORT"
          handler: { type: udp }
          listener: { type: udp }
          forwarder:
            nodes:
            - name: target-0
              addr: ${'$'}(yaml_dq "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT")
        EOF
            open_firewall "${'$'}MRM_PORT" tcp
            open_firewall "${'$'}MRM_PORT" udp
            echo "GOST forward :${'$'}MRM_PORT -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} (tcp+udp, no auth)" > "${'$'}HAND"
            ;;
          SOCKS)
            sudo tee "${'$'}CFG/gost.yml" >/dev/null <<EOF
        services:
        - name: socks5
          addr: ":${'$'}MRM_PORT"
          handler:
            type: socks5
            auth:
              username: ${'$'}(yaml_dq "${'$'}MRM_USERNAME")
              password: ${'$'}(yaml_dq "${'$'}MRM_SECRET")
          listener: { type: tcp }
        EOF
            open_firewall "${'$'}MRM_PORT" tcp
            echo "socks5://${'$'}MRM_USERNAME:${'$'}MRM_SECRET@${'$'}MRM_HOST:${'$'}MRM_PORT}" > "${'$'}HAND"
            ;;
          RELAY_SERVER)
            sudo tee "${'$'}CFG/gost.yml" >/dev/null <<EOF
        services:
        - name: relay-server
          addr: ":${'$'}MRM_PORT"
          handler:
            type: relay
            auth:
              username: ${'$'}(yaml_dq "${'$'}MRM_USERNAME")
              password: ${'$'}(yaml_dq "${'$'}MRM_SECRET")
          listener: { type: tcp }
        EOF
            open_firewall "${'$'}MRM_PORT" tcp
            cat > "${'$'}HAND" <<EOF
        # GOST entry (Iran server): role=RELAY remote=${'$'}MRM_HOST:${'$'}MRM_PORT} username=${'$'}MRM_USERNAME password=${'$'}MRM_SECRET
        gost -L tcp://:443/127.0.0.1:443 -F relay://${'$'}MRM_USERNAME}:${'$'}MRM_SECRET@${'$'}MRM_HOST:${'$'}MRM_PORT
        EOF
            ;;
          RELAY)
            sudo tee "${'$'}CFG/gost.yml" >/dev/null <<EOF
        services:
        - name: relay-entry
          addr: ":${'$'}MRM_PORT"
          handler: { type: tcp }
          listener: { type: tcp }
          forwarder:
            chain: chain-0
            nodes:
            - name: target-0
              addr: 127.0.0.1:${'$'}MRM_LOCAL_PORT
        chains:
        - name: chain-0
          hops:
          - name: hop-0
            nodes:
            - name: exit-0
              addr: ${'$'}(yaml_dq "${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT")
              connector:
                type: relay
                auth:
                  username: ${'$'}(yaml_dq "${'$'}MRM_USERNAME")
                  password: ${'$'}(yaml_dq "${'$'}MRM_SECRET")
              dialer: { type: tcp }
        EOF
            open_firewall "${'$'}MRM_PORT" tcp
            echo "GOST chain entry :${'$'}MRM_PORT -> relay ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} -> 127.0.0.1:${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
            ;;
        esac
        sudo chmod 600 "${'$'}CFG/gost.yml"
        write_unit "${'$'}BIN/gost -C ${'$'}CFG/gost.yml"
        finish_service
    """.trimIndent()

    private fun chiselBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/jpillora/chisel/releases/download/v1.13.1/chisel_1.13.1_linux_${'$'}ARCH.gz" ${'$'}WORK/chisel.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="7bf37f8e577d702eecf8c479d56a8aef14f75a34e46d0c91f5072dca47be4c61" ;;
          arm64) mrm_expected="6b820301588e7ba20929d9305a687cd8a960ba6fd087dcdf4c9616d2c995bc6b" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/chisel.gz" | sha256sum -c - >/dev/null || fail 12
        gunzip -c ${'$'}WORK/chisel.gz > ${'$'}WORK/chisel-bin || fail 12
        sudo install -m 0755 ${'$'}WORK/chisel-bin "${'$'}BIN/chisel" || fail 12
        printf 'AUTH=%s:%s\n' "${'$'}MRM_USERNAME" "${'$'}MRM_SECRET" | sudo tee "${'$'}CFG/env" >/dev/null
        sudo chmod 600 "${'$'}CFG/env"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          if [ ! -f "${'$'}CFG/server.key" ]; then
            "${'$'}BIN/chisel" server --keygen "${'$'}CFG/server.key" > "${'$'}CFG/keygen.out" 2>&1 || fail 13
          fi
          sudo chmod 600 "${'$'}CFG/server.key"
          fp=${'$'}(grep -oiE '[A-Za-z0-9+/=_-]{20,}' "${'$'}CFG/keygen.out" 2>/dev/null | tail -n 1)
          write_unit "${'$'}BIN/chisel server --host 0.0.0.0 --port ${'$'}MRM_PORT --keyfile ${'$'}CFG/server.key --auth ${'$'}{AUTH} --socks5 --reverse"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          open_firewall "${'$'}MRM_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # Chisel client (foreign server): reverse-expose local service
        # fingerprint: ${'$'}fp
        chisel client --fingerprint ${'$'}fp --auth ${'$'}MRM_USERNAME}:${'$'}MRM_SECRET http://${'$'}MRM_HOST}:${'$'}MRM_PORT R:0.0.0.0:${'$'}MRM_SECONDARY_PORT}:127.0.0.1:${'$'}MRM_LOCAL_PORT
        EOF
        else
          write_unit "${'$'}BIN/chisel client --fingerprint ${'$'}MRM_EXTRA --auth ${'$'}{AUTH} http://${'$'}MRM_REMOTE_HOST}:${'$'}MRM_REMOTE_PORT R:0.0.0.0:${'$'}MRM_SECONDARY_PORT}:127.0.0.1:${'$'}MRM_LOCAL_PORT"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          echo "Chisel client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        finish_service
        if [ "${'$'}MRM_ROLE" = "SERVER" ] && [ -z "${'$'}fp" ]; then
          fp=${'$'}(sudo journalctl -u "${'$'}UNIT" --no-pager 2>/dev/null | grep -i fingerprint | grep -oiE '[A-Za-z0-9+/=_-]{20,}' | tail -n 1)
          cat > "${'$'}HAND" <<EOF
        # Chisel client (foreign server): reverse-expose local service
        # fingerprint: ${'$'}fp
        chisel client --fingerprint ${'$'}fp --auth ${'$'}MRM_USERNAME:${'$'}MRM_SECRET http://${'$'}MRM_HOST:${'$'}MRM_PORT R:0.0.0.0:${'$'}MRM_SECONDARY_PORT:127.0.0.1:${'$'}MRM_LOCAL_PORT
        EOF
        fi
    """.trimIndent()

    private fun wstunnelBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/erebe/wstunnel/releases/download/v11.1.0/wstunnel_11.1.0_linux_${'$'}ARCH.tar.gz" ${'$'}WORK/wstunnel.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="512edf4e7bb64fc133522220123514868fae75b5bae4124b53e396787276aa23" ;;
          arm64) mrm_expected="148895f957a68be39e2b65d28c5f2065b9c58c4a0cfd48c560b2b3267f398464" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/wstunnel.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/wstunnel-extract && mkdir -p ${'$'}WORK/wstunnel-extract
        tar -xzf ${'$'}WORK/wstunnel.tar.gz -C ${'$'}WORK/wstunnel-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/wstunnel-extract/wstunnel "${'$'}BIN/wstunnel" || fail 12
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          printf 'WSTUNNEL_RESTRICT_HTTP_UPGRADE_PATH_PREFIX=%s\n' "${'$'}MRM_SECRET" | sudo tee "${'$'}CFG/env" >/dev/null
          sudo chmod 600 "${'$'}CFG/env"
          write_unit "${'$'}BIN/wstunnel server wss://[::]:${'$'}MRM_PORT --restrict-to 127.0.0.1:${'$'}MRM_SECONDARY_PORT --restrict-to 127.0.0.1:${'$'}MRM_LOCAL_PORT"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          open_firewall "${'$'}MRM_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # wstunnel client (foreign server): reverse-expose local service
        wstunnel client -P ${'$'}MRM_SECRET -R 'tcp://0.0.0.0:${'$'}MRM_SECONDARY_PORT}:127.0.0.1:${'$'}MRM_LOCAL_PORT' wss://${'$'}MRM_HOST}:${'$'}MRM_PORT
        EOF
        else
          printf 'WSTUNNEL_HTTP_UPGRADE_PATH_PREFIX=%s\n' "${'$'}MRM_SECRET" | sudo tee "${'$'}CFG/env" >/dev/null
          sudo chmod 600 "${'$'}CFG/env"
          write_unit "${'$'}BIN/wstunnel client -R tcp://0.0.0.0:${'$'}MRM_SECONDARY_PORT}:127.0.0.1:${'$'}MRM_LOCAL_PORT wss://${'$'}MRM_REMOTE_HOST}:${'$'}MRM_REMOTE_PORT"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          echo "wstunnel client -> ${'$'}MRM_REMOTE_HOST:${'$'}MRM_REMOTE_PORT} public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        finish_service
    """.trimIndent()

    private fun boreBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        if [ "${'$'}ARCH" = "amd64" ]; then
          github_asset ekzhang/bore v0.6.0 'x86_64-unknown-linux-musl\.tar\.gz' ${'$'}WORK/bore.tar.gz
        else
          github_asset ekzhang/bore v0.6.0 'aarch64-unknown-linux-musl\.tar\.gz' ${'$'}WORK/bore.tar.gz
        fi
        if [ "${'$'}ARCH" = "amd64" ]; then mrm_expected="e484d1e3acba77169b773f31a5bfb34192d4b660f44a094a658a2522cd2270f7"; else mrm_expected="ffc4515f3617420b243758cf36ed6a63208d7dba76b2ec3e90d1f476a9742951"; fi
        echo "${'$'}mrm_expected  ${'$'}WORK/bore.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/bore-extract && mkdir -p ${'$'}WORK/bore-extract
        tar -xzf ${'$'}WORK/bore.tar.gz -C ${'$'}WORK/bore-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/bore-extract/bore "${'$'}BIN/bore" || fail 12
        printf 'BORE_SECRET=%s\n' "${'$'}MRM_SECRET" | sudo tee "${'$'}CFG/env" >/dev/null
        sudo chmod 600 "${'$'}CFG/env"
        if [ "${'$'}MRM_ROLE" = "SERVER" ]; then
          write_unit "${'$'}BIN/bore server --min-port ${'$'}MRM_SECONDARY_PORT --max-port ${'$'}MRM_SECONDARY_PORT --secret ${'$'}{BORE_SECRET}"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          open_firewall 7835 tcp
          open_firewall "${'$'}MRM_SECONDARY_PORT" tcp
          cat > "${'$'}HAND" <<EOF
        # bore client (foreign server)
        bore local ${'$'}MRM_LOCAL_PORT --to ${'$'}MRM_HOST --port ${'$'}MRM_SECONDARY_PORT --secret ${'$'}MRM_SECRET
        EOF
        else
          write_unit "${'$'}BIN/bore local ${'$'}MRM_LOCAL_PORT --to ${'$'}MRM_REMOTE_HOST --port ${'$'}MRM_SECONDARY_PORT --secret ${'$'}{BORE_SECRET}"
          sudo sed -i "s|^\[Service\]|[Service]\nEnvironmentFile=${'$'}CFG/env|" "/etc/systemd/system/${'$'}UNIT"
          echo "bore client -> ${'$'}MRM_REMOTE_HOST public ${'$'}MRM_SECONDARY_PORT local ${'$'}MRM_LOCAL_PORT" > "${'$'}HAND"
        fi
        finish_service
    """.trimIndent()

    private fun wireguardBody(tunnel: TunnelInfo, amnezia: Boolean): String {
        val iface = if (amnezia) "mrmag0" else "mrmwg0"
        val subnet = if (amnezia) "10.9.0" else "10.8.0"
        val confDir = if (amnezia) "/etc/amnezia/amneziawg" else "/etc/wireguard"
        val tool = if (amnezia) "awg" else "wg"
        val install = if (amnezia) """
            ensure_pkg add-apt-repository software-properties-common
            sudo apt-get install -y -qq python3-launchpadlib gnupg2 "linux-headers-${'$'}(uname -r)" iptables || fail 14
            sudo add-apt-repository -y ppa:amnezia/ppa || fail 14
            sudo apt-get update -qq && sudo apt-get install -y -qq amneziawg || fail 14
            modinfo amneziawg >/dev/null 2>&1 || fail 15
        """.trimIndent() else """
            if command -v apt-get >/dev/null 2>&1; then
              sudo apt-get update -qq && sudo apt-get install -y -qq wireguard iptables || fail 14
            elif command -v dnf >/dev/null 2>&1; then
              sudo dnf install -y wireguard-tools iptables || fail 14
            elif command -v yum >/dev/null 2>&1; then
              sudo yum install -y wireguard-tools iptables || fail 14
            else
              fail 14
            fi
        """.trimIndent()
        // Obfuscation parameters are randomised per install (same
        // values in server config and client handover) so every MRM
        // AmneziaWG server does not share one DPI fingerprint. H
        // ranges sit in disjoint bands so they can never overlap.
        val obfuscationSetup = if (amnezia) """
            rand_range() { r=${'$'}(od -An -N4 -tu4 /dev/urandom | tr -d ' '); echo ${'$'}((${'$'}1 + r % (${'$'}2 - ${'$'}1 + 1))); }
            awg_jc=${'$'}(rand_range 4 10)
            awg_jmin=${'$'}(rand_range 40 70)
            awg_jmax=${'$'}((${'$'}awg_jmin + 30 + ${'$'}(rand_range 0 20)))
            awg_s1=${'$'}(rand_range 30 80)
            awg_s2=${'$'}(rand_range 60 120)
            awg_s3=${'$'}(rand_range 15 45)
            awg_s4=${'$'}(rand_range 8 25)
            awg_h1=${'$'}(rand_range 100000000 400000000)
            awg_h2=${'$'}(rand_range 500000000 800000000)
            awg_h3=${'$'}(rand_range 900000000 1200000000)
            awg_h4=${'$'}(rand_range 1300000000 1600000000)
        """.trimIndent() else ""
        val obfuscation = if (amnezia) """
            Jc = ${'$'}awg_jc
            Jmin = ${'$'}awg_jmin
            Jmax = ${'$'}awg_jmax
            S1 = ${'$'}awg_s1
            S2 = ${'$'}awg_s2
            S3 = ${'$'}awg_s3
            S4 = ${'$'}awg_s4
            H1 = ${'$'}awg_h1-${'$'}((${'$'}awg_h1 + 100))
            H2 = ${'$'}awg_h2-${'$'}((${'$'}awg_h2 + 100))
            H3 = ${'$'}awg_h3-${'$'}((${'$'}awg_h3 + 100))
            H4 = ${'$'}awg_h4-${'$'}((${'$'}awg_h4 + 100))
        """.trimIndent() else ""
        return """
            $install
            $obfuscationSetup
            ensure_pkg iptables iptables
            sudo mkdir -p $confDir
            sudo chmod 700 $confDir
            backup_file "$confDir/$iface.conf"
            wan=${'$'}(ip route get 1.1.1.1 2>/dev/null | sed -n 's/.* dev \([^ ]*\).*/\1/p' | head -n 1)
            [ -n "${'$'}wan" ] || wan=eth0
            server_key=${'$'}($tool genkey) || fail 13
            server_pub=${'$'}(printf '%s' "${'$'}server_key" | $tool pubkey) || fail 13
            client_key=${'$'}($tool genkey) || fail 13
            client_pub=${'$'}(printf '%s' "${'$'}client_key" | $tool pubkey) || fail 13
            psk=${'$'}($tool genpsk) || fail 13
            sudo tee "$confDir/$iface.conf" >/dev/null <<EOF
            [Interface]
            Address = $subnet.1/24
            ListenPort = ${'$'}MRM_PORT
            PrivateKey = ${'$'}server_key
            $obfuscation
            PostUp = iptables -t nat -A POSTROUTING -s $subnet.0/24 -o ${'$'}wan -j MASQUERADE
            PostUp = iptables -A FORWARD -i %i -j ACCEPT
            PostUp = iptables -A FORWARD -o %i -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT
            PostDown = iptables -t nat -D POSTROUTING -s $subnet.0/24 -o ${'$'}wan -j MASQUERADE
            PostDown = iptables -D FORWARD -i %i -j ACCEPT
            PostDown = iptables -D FORWARD -o %i -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT
            [Peer]
            PublicKey = ${'$'}client_pub
            PresharedKey = ${'$'}psk
            AllowedIPs = $subnet.2/32
            EOF
            sudo chmod 600 "$confDir/$iface.conf"
            printf 'net.ipv4.ip_forward=1\n' | sudo tee /etc/sysctl.d/99-mrm-tunnel.conf >/dev/null
            sudo sysctl -w net.ipv4.ip_forward=1 >/dev/null || true
            open_firewall "${'$'}MRM_PORT" udp
            cat > "${'$'}HAND" <<EOF
            [Interface]
            PrivateKey = ${'$'}client_key
            Address = $subnet.2/32
            DNS = 1.1.1.1
            $obfuscation
            [Peer]
            PublicKey = ${'$'}server_pub
            PresharedKey = ${'$'}psk
            Endpoint = ${'$'}MRM_HOST}:${'$'}MRM_PORT
            AllowedIPs = 0.0.0.0/0
            PersistentKeepalive = 25
            EOF
            finish_service
            $tool show $iface >/dev/null 2>&1 || fail 22
        """.trimIndent()
    }

    private fun hysteriaBody(tunnel: TunnelInfo): String = """
        download "https://raw.githubusercontent.com/apernet/hysteria/9e099131c474a699d2c310bab676d0d717c497f0/scripts/install_server.sh" ${'$'}WORK/hy2-install.sh
        echo "7eff77a205445d5a2f846b57433369e465bb767e5c228d2f3785012a6a5f3fc5  ${'$'}WORK/hy2-install.sh" | sha256sum -c - >/dev/null || fail 12
        sudo bash ${'$'}WORK/hy2-install.sh --version v2.14.1 || fail 12
        [ -x /usr/local/bin/hysteria ] || fail 12
        sudo mkdir -p /etc/hysteria
        backup_file /etc/hysteria/config.yaml
        if [ -n "${'$'}MRM_DOMAIN" ]; then
          sudo tee /etc/hysteria/config.yaml >/dev/null <<EOF
        listen: :${'$'}MRM_PORT
        acme:
          domains:
            - ${'$'}(yaml_dq "${'$'}MRM_DOMAIN")
          email: ${'$'}(yaml_dq "${'$'}MRM_EMAIL")
          type: http
        auth:
          type: password
          password: ${'$'}(yaml_dq "${'$'}MRM_SECRET")
        masquerade:
          type: proxy
          proxy:
            url: https://www.wikipedia.org/
            rewriteHost: true
        EOF
          echo "hysteria2://${'$'}MRM_SECRET@${'$'}MRM_DOMAIN}:${'$'}MRM_PORT/?sni=${'$'}MRM_DOMAIN#MRM-Hysteria2" > "${'$'}HAND"
          open_firewall 80 tcp
        else
          ensure_pkg openssl openssl
          sudo openssl req -x509 -nodes -newkey ec -pkeyopt ec_paramgen_curve:P-256 -keyout "${'$'}CFG/key.pem" -out "${'$'}CFG/cert.pem" -days 3650 -subj "/CN=${'$'}MRM_HOST" >/dev/null 2>&1 || fail 13
          sudo chown root:hysteria "${'$'}CFG/cert.pem" "${'$'}CFG/key.pem" 2>/dev/null || true
          sudo chmod 640 "${'$'}CFG/cert.pem" "${'$'}CFG/key.pem"
          pin=${'$'}(openssl x509 -in "${'$'}CFG/cert.pem" -noout -fingerprint -sha256 | sed 's/.*=//; s/://g' | tr 'A-F' 'a-f')
          sudo tee /etc/hysteria/config.yaml >/dev/null <<EOF
        listen: :${'$'}MRM_PORT
        tls:
          cert: ${'$'}CFG/cert.pem
          key: ${'$'}CFG/key.pem
        auth:
          type: password
          password: ${'$'}(yaml_dq "${'$'}MRM_SECRET")
        masquerade:
          type: proxy
          proxy:
            url: https://www.wikipedia.org/
            rewriteHost: true
        EOF
          echo "hysteria2://${'$'}MRM_SECRET@${'$'}MRM_HOST}:${'$'}MRM_PORT/?sni=${'$'}MRM_HOST&insecure=1&pinSHA256=${'$'}pin#MRM-Hysteria2" > "${'$'}HAND"
        fi
        sudo chown root:hysteria /etc/hysteria/config.yaml 2>/dev/null || true
        sudo chmod 640 /etc/hysteria/config.yaml
        open_firewall "${'$'}MRM_PORT" udp
        finish_service
    """.trimIndent()

    private fun singBoxBinary(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/SagerNet/sing-box/releases/download/v1.14.10/sing-box-1.14.10-linux-${'$'}ARCH.tar.gz" ${'$'}WORK/sing-box.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="735c69efe07748af75f29ab5cb6c75b233980cc8591cb8439b037e2d1d1d00ef" ;;
          arm64) mrm_expected="93eb704158172adbc85b44670a3dc547db43efd4613a99400e84fdc079de7578" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/sing-box.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/sing-box-extract && mkdir -p ${'$'}WORK/sing-box-extract
        tar -xzf ${'$'}WORK/sing-box.tar.gz -C ${'$'}WORK/sing-box-extract --strip-components=1 || fail 12
        sudo install -m 0755 ${'$'}WORK/sing-box-extract/sing-box "${'$'}BIN/sing-box" || fail 12
    """.trimIndent()

    private fun tuicBody(tunnel: TunnelInfo): String = """
        ${singBoxBinary(tunnel)}
        ensure_pkg openssl openssl
        sni=${'$'}MRM_DOMAIN
        [ -n "${'$'}sni" ] || sni=${'$'}MRM_HOST
        sudo openssl req -x509 -nodes -newkey ec -pkeyopt ec_paramgen_curve:P-256 -keyout "${'$'}CFG/key.pem" -out "${'$'}CFG/cert.pem" -days 3650 -subj "/CN=${'$'}sni" >/dev/null 2>&1 || fail 13
        sudo chmod 600 "${'$'}CFG/key.pem"
        backup_file "${'$'}CFG/config.json"
        sudo tee "${'$'}CFG/config.json" >/dev/null <<EOF
        {
          "log": { "level": "info" },
          "inbounds": [
            {
              "type": "tuic",
              "tag": "tuic-in",
              "listen": "::",
              "listen_port": ${'$'}MRM_PORT,
              "users": [{ "uuid": ${'$'}(json_dq "${'$'}MRM_EXTRA"), "password": ${'$'}(json_dq "${'$'}MRM_SECRET") }],
              "congestion_control": "bbr",
              "tls": {
                "enabled": true,
                "server_name": ${'$'}(json_dq "${'$'}sni"),
                "alpn": ["h3"],
                "certificate_path": "${'$'}CFG/cert.pem",
                "key_path": "${'$'}CFG/key.pem"
              }
            }
          ],
          "outbounds": [{ "type": "direct", "tag": "direct" }],
          "route": { "final": "direct" }
        }
        EOF
        sudo chmod 600 "${'$'}CFG/config.json"
        "${'$'}BIN/sing-box" check -c "${'$'}CFG/config.json" || fail 13
        write_unit "${'$'}BIN/sing-box run -c ${'$'}CFG/config.json"
        open_firewall "${'$'}MRM_PORT" udp
        cat > "${'$'}HAND" <<EOF
        {
          "type": "tuic",
          "tag": "tuic-out",
          "server": ${'$'}(json_dq "${'$'}MRM_HOST"),
          "server_port": ${'$'}MRM_PORT,
          "uuid": ${'$'}(json_dq "${'$'}MRM_EXTRA"),
          "password": ${'$'}(json_dq "${'$'}MRM_SECRET"),
          "congestion_control": "bbr",
          "tls": { "enabled": true, "server_name": ${'$'}(json_dq "${'$'}sni"), "alpn": ["h3"], "insecure": true }
        }
        EOF
        finish_service
    """.trimIndent()

    private fun xrayBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        ensure_pkg unzip unzip
        if [ "${'$'}ARCH" = "amd64" ]; then asset=Xray-linux-64.zip; else asset=Xray-linux-arm64-v8a.zip; fi
        download "https://github.com/XTLS/Xray-core/releases/download/v26.11.9/${'$'}asset" ${'$'}WORK/xray.zip
        case "${'$'}ARCH" in
          amd64) mrm_expected="b651f7e1d9966ee2c1b1ee1bf8b52c72771824d3065dce96bbc8bcc19ed95f82" ;;
          arm64) mrm_expected="64ed6858982a7f5eb85d88b811089063bd4f17561f4c8f44e0f1dc8e6f6430be" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/xray.zip" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/xray-extract && mkdir -p ${'$'}WORK/xray-extract
        unzip -o -q ${'$'}WORK/xray.zip -d ${'$'}WORK/xray-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/xray-extract/xray "${'$'}BIN/xray" || fail 12
        for f in geoip.dat geosite.dat; do
          if [ -f "${'$'}WORK/xray-extract/${'$'}f" ]; then sudo install -m 0644 "${'$'}WORK/xray-extract/${'$'}f" "${'$'}BIN/${'$'}f"; fi
        done
        keys=${'$'}("${'$'}BIN/xray" x25519 2>/dev/null) || fail 13
        priv=${'$'}(printf '%s\n' "${'$'}keys" | grep -i 'private' | awk '{print ${'$'}NF}')
        pub=${'$'}(printf '%s\n' "${'$'}keys" | grep -iE 'public|password' | awk '{print ${'$'}NF}')
        [ -n "${'$'}priv" ] && [ -n "${'$'}pub" ] || fail 13
        backup_file "${'$'}CFG/config.json"
        entry_sid=${'$'}(head -c 4 /dev/urandom | od -An -tx1 | tr -d ' \n')
        if [ "${'$'}MRM_ROLE" = "EXIT" ]; then
          entry_uuid=${'$'}MRM_EXTRA
          entry_sid=${'$'}MRM_PATH
          outbound='"outbounds": [{ "protocol": "freedom", "tag": "direct" }]'
        else
          entry_uuid=${'$'}MRM_USERNAME
          outbound=${'$'}(cat <<OUT_EOF
        "outbounds": [
            {
              "protocol": "vless",
              "tag": "exit",
              "settings": {
                "vnext": [{
                  "address": ${'$'}(json_dq "${'$'}MRM_REMOTE_HOST"),
                  "port": ${'$'}MRM_REMOTE_PORT,
                  "users": [{ "id": ${'$'}(json_dq "${'$'}MRM_EXTRA"), "encryption": "none", "flow": "xtls-rprx-vision" }]
                }]
              },
              "streamSettings": {
                "network": "tcp",
                "security": "reality",
                "realitySettings": {
                  "serverName": ${'$'}(json_dq "${'$'}MRM_DOMAIN"),
                  "fingerprint": "chrome",
                  "publicKey": ${'$'}(json_dq "${'$'}MRM_SECRET"),
                  "shortId": ${'$'}(json_dq "${'$'}MRM_PATH")
                }
              }
            },
            { "protocol": "freedom", "tag": "direct" }
          ]
        OUT_EOF
        )
        fi
        sudo tee "${'$'}CFG/config.json" >/dev/null <<EOF
        {
          "log": { "loglevel": "warning" },
          "inbounds": [
            {
              "tag": "vless-in",
              "listen": "0.0.0.0",
              "port": ${'$'}MRM_PORT,
              "protocol": "vless",
              "settings": {
                "clients": [{ "id": ${'$'}(json_dq "${'$'}entry_uuid"), "flow": "xtls-rprx-vision" }],
                "decryption": "none"
              },
              "streamSettings": {
                "network": "tcp",
                "security": "reality",
                "realitySettings": {
                  "show": false,
                  "dest": ${'$'}(json_dq "${'$'}MRM_DOMAIN:443"),
                  "xver": 0,
                  "serverNames": [${'$'}(json_dq "${'$'}MRM_DOMAIN")],
                  "privateKey": ${'$'}(json_dq "${'$'}priv"),
                  "shortIds": [${'$'}(json_dq "${'$'}entry_sid")]
                }
              },
              "sniffing": { "enabled": true, "destOverride": ["http", "tls", "quic"] }
            }
          ],
          ${'$'}outbound
        }
        EOF
        sudo chmod 600 "${'$'}CFG/config.json"
        XRAY_LOCATION_ASSET="${'$'}BIN" "${'$'}BIN/xray" run -test -config "${'$'}CFG/config.json" || fail 13
        write_unit "${'$'}BIN/xray run -config ${'$'}CFG/config.json"
        sudo sed -i "s|^\[Service\]|[Service]\nEnvironment=XRAY_LOCATION_ASSET=${'$'}BIN|" "/etc/systemd/system/${'$'}UNIT"
        open_firewall "${'$'}MRM_PORT" tcp
        echo "vless://${'$'}entry_uuid@${'$'}MRM_HOST}:${'$'}MRM_PORT}?encryption=none&flow=xtls-rprx-vision&security=reality&sni=${'$'}MRM_DOMAIN&fp=chrome&pbk=${'$'}pub&sid=${'$'}entry_sid&type=tcp#MRM-Xray" > "${'$'}HAND"
        finish_service
    """.trimIndent()

    private fun singBoxBody(tunnel: TunnelInfo): String = """
        ${singBoxBinary(tunnel)}
        keys=${'$'}("${'$'}BIN/sing-box" generate reality-keypair 2>/dev/null) || fail 13
        priv=${'$'}(printf '%s\n' "${'$'}keys" | grep -i 'private' | awk '{print ${'$'}NF}')
        pub=${'$'}(printf '%s\n' "${'$'}keys" | grep -i 'public' | awk '{print ${'$'}NF}')
        [ -n "${'$'}priv" ] && [ -n "${'$'}pub" ] || fail 13
        backup_file "${'$'}CFG/config.json"
        entry_sid=${'$'}(head -c 4 /dev/urandom | od -An -tx1 | tr -d ' \n')
        if [ "${'$'}MRM_ROLE" = "EXIT" ]; then
          entry_uuid=${'$'}MRM_EXTRA
          entry_sid=${'$'}MRM_PATH
          outbound='"outbounds": [{ "type": "direct", "tag": "direct" }], "route": { "final": "direct" }'
        else
          entry_uuid=${'$'}MRM_USERNAME
          outbound=${'$'}(cat <<OUT_EOF
        "outbounds": [
            {
              "type": "vless",
              "tag": "exit",
              "server": ${'$'}(json_dq "${'$'}MRM_REMOTE_HOST"),
              "server_port": ${'$'}MRM_REMOTE_PORT,
              "uuid": ${'$'}(json_dq "${'$'}MRM_EXTRA"),
              "flow": "xtls-rprx-vision",
              "tls": {
                "enabled": true,
                "server_name": ${'$'}(json_dq "${'$'}MRM_DOMAIN"),
                "utls": { "enabled": true, "fingerprint": "chrome" },
                "reality": {
                  "enabled": true,
                  "public_key": ${'$'}(json_dq "${'$'}MRM_SECRET"),
                  "short_id": ${'$'}(json_dq "${'$'}MRM_PATH")
                }
              }
            },
            { "type": "direct", "tag": "direct" }
          ],
          "route": { "final": "exit" }
        OUT_EOF
        )
        fi
        sudo tee "${'$'}CFG/config.json" >/dev/null <<EOF
        {
          "log": { "level": "warn" },
          "inbounds": [
            {
              "type": "vless",
              "tag": "vless-in",
              "listen": "::",
              "listen_port": ${'$'}MRM_PORT,
              "users": [{ "uuid": ${'$'}(json_dq "${'$'}entry_uuid"), "flow": "xtls-rprx-vision" }],
              "tls": {
                "enabled": true,
                "server_name": ${'$'}(json_dq "${'$'}MRM_DOMAIN"),
                "reality": {
                  "enabled": true,
                  "handshake": { "server": "${'$'}MRM_DOMAIN", "server_port": 443 },
                  "private_key": "${'$'}priv",
                  "short_id": ["${'$'}entry_sid"]
                }
              }
            }
          ],
          ${'$'}outbound
        }
        EOF
        sudo chmod 600 "${'$'}CFG/config.json"
        "${'$'}BIN/sing-box" check -c "${'$'}CFG/config.json" || fail 13
        write_unit "${'$'}BIN/sing-box run -c ${'$'}CFG/config.json"
        open_firewall "${'$'}MRM_PORT" tcp
        echo "vless://${'$'}entry_uuid@${'$'}MRM_HOST}:${'$'}MRM_PORT}?encryption=none&flow=xtls-rprx-vision&security=reality&sni=${'$'}MRM_DOMAIN&fp=chrome&pbk=${'$'}pub&sid=${'$'}entry_sid&type=tcp#MRM-sing-box" > "${'$'}HAND"
        finish_service
    """.trimIndent()

    private fun shadowsocksBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        ensure_pkg xz xz-utils
        if [ "${'$'}ARCH" = "amd64" ]; then
          github_asset shadowsocks/shadowsocks-rust v1.25.0 'x86_64-unknown-linux-gnu\.tar\.xz' ${'$'}WORK/ss.tar.xz
        else
          github_asset shadowsocks/shadowsocks-rust v1.25.0 'aarch64-unknown-linux-gnu\.tar\.xz' ${'$'}WORK/ss.tar.xz
        fi
        if [ "${'$'}ARCH" = "amd64" ]; then mrm_expected="874f817fcf3e6d7681ec715a1c13c686c6eaae936524d102639b38364f3966ae"; else mrm_expected="9c3b7fd2df1b7fd12cd80bb3b57d9de98a0fb526921669c3ac40587b88be3009"; fi
        echo "${'$'}mrm_expected  ${'$'}WORK/ss.tar.xz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/ss-extract && mkdir -p ${'$'}WORK/ss-extract
        tar -xJf ${'$'}WORK/ss.tar.xz -C ${'$'}WORK/ss-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/ss-extract/ssserver "${'$'}BIN/ssserver" || fail 12
        ensure_pkg openssl openssl
        password=${'$'}(openssl rand -base64 32) || fail 13
        backup_file "${'$'}CFG/config.json"
        sudo tee "${'$'}CFG/config.json" >/dev/null <<EOF
        {
          "server": "0.0.0.0",
          "server_port": ${'$'}MRM_PORT,
          "password": ${'$'}(json_dq "${'$'}password"),
          "method": "2022-blake3-aes-256-gcm",
          "mode": "tcp_and_udp",
          "timeout": 300
        }
        EOF
        sudo chmod 600 "${'$'}CFG/config.json"
        write_unit "${'$'}BIN/ssserver -c ${'$'}CFG/config.json"
        open_firewall "${'$'}MRM_PORT" tcp
        open_firewall "${'$'}MRM_PORT" udp
        encoded=${'$'}(printf '%s' "${'$'}password" | sed 's/+/%2B/g; s|/|%2F|g; s/=/%3D/g')
        cat > "${'$'}HAND" <<EOF
        ss://2022-blake3-aes-256-gcm:${'$'}encoded@${'$'}MRM_HOST}:${'$'}MRM_PORT#MRM-Shadowsocks
        {
          "server": ${'$'}(json_dq "${'$'}MRM_HOST"),
          "server_port": ${'$'}MRM_PORT,
          "password": ${'$'}(json_dq "${'$'}password"),
          "method": "2022-blake3-aes-256-gcm",
          "mode": "tcp_and_udp"
        }
        EOF
        finish_service
    """.trimIndent()

    private fun cloudflareBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/cloudflare/cloudflared/releases/download/2026.12.2/cloudflared-linux-${'$'}ARCH" ${'$'}WORK/cloudflared-bin
        case "${'$'}ARCH" in
          amd64) mrm_expected="758796d8fdea3c095a6899865e50a7a80b99d12d63a6e0e881ac14dcb1da51c2" ;;
          arm64) mrm_expected="4dcab96c353485a9b7f3919c2762f2875560553469460c821a696b6f16e2d947" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/cloudflared-bin" | sha256sum -c - >/dev/null || fail 12
        sudo install -m 0755 ${'$'}WORK/cloudflared-bin "${'$'}BIN/cloudflared" || fail 12
        sudo "${'$'}BIN/cloudflared" service uninstall >/dev/null 2>&1 || true
        sudo "${'$'}BIN/cloudflared" service install "${'$'}MRM_SECRET" >/dev/null 2>&1 || fail 13
        cat > "${'$'}HAND" <<EOF
        Cloudflare Tunnel is connected from ${'$'}MRM_HOST.
        Configure public hostnames and routes for this tunnel in the Cloudflare dashboard.
        The tunnel token stays encrypted in the phone vault.
        EOF
        finish_service
    """.trimIndent()

    private fun tailscaleBody(tunnel: TunnelInfo): String = """
        # Canonical vendor installer; no hashable source-of-truth copy exists in the public Tailscale repos, so the signed distro package it installs is the trust anchor (audit phase 3b).
        download "https://tailscale.com/install.sh" ${'$'}WORK/tailscale-install.sh
        sudo sh ${'$'}WORK/tailscale-install.sh || fail 12
        command -v tailscale >/dev/null 2>&1 || fail 12
        if [ "${'$'}MRM_EXIT_NODE" = "1" ]; then
          printf 'net.ipv4.ip_forward=1\nnet.ipv6.conf.all.forwarding=1\n' | sudo tee /etc/sysctl.d/99-mrm-tunnel.conf >/dev/null
          sudo sysctl -w net.ipv4.ip_forward=1 net.ipv6.conf.all.forwarding=1 >/dev/null || true
          sudo tailscale up --authkey="${'$'}MRM_SECRET" --hostname="${'$'}MRM_DOMAIN" --advertise-exit-node --accept-dns=false || fail 13
        else
          sudo tailscale up --authkey="${'$'}MRM_SECRET" --hostname="${'$'}MRM_DOMAIN" --accept-dns=false || fail 13
        fi
        ts_ip=${'$'}(tailscale ip -4 2>/dev/null | head -n 1)
        cat > "${'$'}HAND" <<EOF
        Tailscale host: ${'$'}MRM_DOMAIN
        Tailscale IPv4: ${'$'}ts_ip
        Exit node advertised: ${'$'}MRM_EXIT_NODE
        Approve the exit node in the Tailscale admin console if enabled.
        EOF
        finish_service
    """.trimIndent()

    private fun zerotierBody(tunnel: TunnelInfo): String = """
        # Canonical vendor installer served only from install.zerotier.com; no hashable source exists in the public ZeroTierOne repo (audit phase 3b).
        download "https://install.zerotier.com" ${'$'}WORK/zerotier-install.sh
        sudo bash ${'$'}WORK/zerotier-install.sh || fail 12
        command -v zerotier-cli >/dev/null 2>&1 || fail 12
        finish_service
        sudo zerotier-cli join "${'$'}MRM_EXTRA" || fail 13
        if [ "${'$'}MRM_EXIT_NODE" = "1" ]; then
          ensure_pkg iptables iptables
          wan=${'$'}(ip route get 1.1.1.1 2>/dev/null | sed -n 's/.* dev \([^ ]*\).*/\1/p' | head -n 1)
          [ -n "${'$'}wan" ] || wan=eth0
          printf 'net.ipv4.ip_forward=1\n' | sudo tee /etc/sysctl.d/99-mrm-tunnel.conf >/dev/null
          sudo sysctl -w net.ipv4.ip_forward=1 >/dev/null || true
          sudo iptables -t nat -C POSTROUTING -o "${'$'}wan" -j MASQUERADE 2>/dev/null || sudo iptables -t nat -A POSTROUTING -o "${'$'}wan" -j MASQUERADE || true
          sudo iptables -C FORWARD -i zt+ -j ACCEPT 2>/dev/null || sudo iptables -A FORWARD -i zt+ -j ACCEPT || true
          sudo iptables -C FORWARD -o zt+ -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT 2>/dev/null || sudo iptables -A FORWARD -o zt+ -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT || true
        fi
        member=${'$'}(sudo zerotier-cli info 2>/dev/null | awk '{print ${'$'}3}')
        cat > "${'$'}HAND" <<EOF
        ZeroTier network: ${'$'}MRM_EXTRA
        Member ID: ${'$'}member
        Authorize this member in ZeroTier Central.
        For exit node, also add managed route 0.0.0.0/0 via this member in Central.
        EOF
    """.trimIndent()

    private fun nebulaBody(tunnel: TunnelInfo): String = """
        [ -n "${'$'}ARCH" ] || fail 11
        download "https://github.com/slackhq/nebula/releases/download/v1.12.0/nebula-linux-${'$'}ARCH.tar.gz" ${'$'}WORK/nebula.tar.gz
        case "${'$'}ARCH" in
          amd64) mrm_expected="44bf6ae565cf7e5391ca49e8c5f9e3b825755c385eacf79a1f0d28a0b7d3fe51" ;;
          arm64) mrm_expected="1279bdde8ccaa0e8c0f90276a295cb471a1d10b5a5308d68d3ed519803df503a" ;;
          *) fail 11 ;;
        esac
        echo "${'$'}mrm_expected  ${'$'}WORK/nebula.tar.gz" | sha256sum -c - >/dev/null || fail 12
        rm -rf ${'$'}WORK/nebula-extract && mkdir -p ${'$'}WORK/nebula-extract
        tar -xzf ${'$'}WORK/nebula.tar.gz -C ${'$'}WORK/nebula-extract || fail 12
        sudo install -m 0755 ${'$'}WORK/nebula-extract/nebula "${'$'}BIN/nebula" || fail 12
        sudo install -m 0755 ${'$'}WORK/nebula-extract/nebula-cert "${'$'}BIN/nebula-cert" || fail 12
        cd "${'$'}CFG" || fail 13
        if [ ! -f ca.crt ]; then
          sudo "${'$'}BIN/nebula-cert" ca -name "MRM Nebula" -out-crt ca.crt -out-key ca.key || fail 13
        fi
        sudo rm -f lighthouse.crt lighthouse.key host1.crt host1.key
        sudo "${'$'}BIN/nebula-cert" sign -name lighthouse -ip 10.42.0.1/24 -out-crt lighthouse.crt -out-key lighthouse.key || fail 13
        sudo "${'$'}BIN/nebula-cert" sign -name host1 -ip 10.42.0.2/24 -out-crt host1.crt -out-key host1.key || fail 13
        sudo chmod 600 ca.key lighthouse.key host1.key
        backup_file "${'$'}CFG/lighthouse.yml"
        sudo tee "${'$'}CFG/lighthouse.yml" >/dev/null <<EOF
        pki:
          ca: ${'$'}CFG/ca.crt
          cert: ${'$'}CFG/lighthouse.crt
          key: ${'$'}CFG/lighthouse.key
        static_host_map:
          "10.42.0.1": [${'$'}(yaml_dq "${'$'}MRM_HOST:${'$'}MRM_PORT")]
        lighthouse:
          am_lighthouse: true
          interval: 60
        listen:
          host: 0.0.0.0
          port: ${'$'}MRM_PORT
        punchy:
          punch: true
          respond: true
        relay:
          am_relay: true
          use_relays: false
        firewall:
          outbound:
            - port: any
              proto: any
              host: any
          inbound:
            - port: any
              proto: icmp
              host: any
            - port: any
              proto: any
              host: any
        EOF
        sudo chmod 600 "${'$'}CFG/lighthouse.yml"
        write_unit "${'$'}BIN/nebula -config ${'$'}CFG/lighthouse.yml"
        open_firewall "${'$'}MRM_PORT" udp
        {
          echo "# Nebula host1 bundle: save ca.crt, host1.crt, host1.key and host.yml"
          echo "# --- host.yml ---"
          cat <<EOF
        pki:
          ca: ca.crt
          cert: host1.crt
          key: host1.key
        static_host_map:
          "10.42.0.1": [${'$'}(yaml_dq "${'$'}MRM_HOST:${'$'}MRM_PORT")]
        lighthouse:
          am_lighthouse: false
          interval: 60
          hosts:
            - "10.42.0.1"
        listen:
          host: 0.0.0.0
          port: 0
        punchy:
          punch: true
          respond: true
        relay:
          relays:
            - "10.42.0.1"
          use_relays: true
        firewall:
          outbound:
            - port: any
              proto: any
              host: any
          inbound:
            - port: any
              proto: icmp
              host: any
        EOF
          echo "# --- ca.crt ---"
          sudo cat "${'$'}CFG/ca.crt"
          echo "# --- host1.crt ---"
          sudo cat "${'$'}CFG/host1.crt"
          echo "# --- host1.key ---"
          sudo cat "${'$'}CFG/host1.key"
        } > "${'$'}HAND"
        finish_service
    """.trimIndent()
}
