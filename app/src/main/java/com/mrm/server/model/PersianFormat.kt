package com.mrm.server.model

/** Pure Persian UI formatting helpers; kept Android-free so they are unit-testable. */
object PersianFormat {
    private val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    // Bidi controls. Persian digits are weak (AN) and separators like «·»
    // and «٪» are neutral, so inside an RTL paragraph the renderer
    // reversed decimal tokens on the phone (1.4 GiB showed as 4.1, 7.0 of
    // 76.4 as 0.7 of 4.76) and flipped number+unit phrases. Every numeric
    // token is therefore wrapped in an LTR isolate (LRI…PDI) so its
    // internal order is fixed left-to-right, and phrases that start with
    // a number get a leading RLM so the phrase itself stays RTL
    // (number on the right, unit on its left).
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"
    private const val RLM = "\u200F"
    private const val LRM = "\u200E"

    /** Wrap a numeric token in an LTR isolate so bidi cannot reorder it. */
    fun isolate(token: String): String = "$LRI$token$PDI"

    // Latin words, paths and Persian/Latin digit runs inside a Persian
    // sentence. On the phone the panel descriptions rendered port
    // numbers and the Ubuntu version range reversed, because bare
    // Persian digits are weak (AN) and separators are neutral. Isolate
    // every such token; the Persian words around them keep RTL order.
    // Latin tokens may contain digits and separators (Fail2Ban,
    // AES-256, Etc/UTC, 3x-ui) and paths may have several segments
    // (/var/mrmbackups/); splitting them into pieces let RTL order
    // flip them on the phone.
    private val mixedToken = Regex(
        "(?:/[A-Za-z0-9._-]+)+/?" +
            "|(?:\\.?[A-Za-z][A-Za-z0-9_]*(?:[-._/][A-Za-z0-9_]+)*)" +
            "|(?:[۰-۹0-9]+(?:[\u066B·.:/-][۰-۹0-9]+)*)"
    )

    /** Isolate Latin/digit tokens inside mixed Persian text.
     *  Already-isolated spans pass through untouched, so applying
     *  mixed() to a pre-formatted phrase cannot nest isolates and
     *  reorder it (ring detail «۷·۳ از ۷۶·۴ گیگ»). */
    fun mixed(text: String): String {
        val out = StringBuilder()
        var rest = text
        while (true) {
            val start = rest.indexOf(LRI)
            if (start < 0) break
            val end = rest.indexOf(PDI, start)
            if (end < 0) break
            out.append(mixedToken.replace(rest.substring(0, start)) { isolate(it.value) })
            out.append(rest.substring(start, end + 1))
            rest = rest.substring(end + 1)
        }
        out.append(mixedToken.replace(rest) { isolate(it.value) })
        return out.toString()
    }

    /**
     * Loading/status line («در حال گرفتن لاگ…»). On the phone the
     * trailing ellipsis (neutral) and the spinner beside the button
     * made the line read scrambled («دز حال…» with a stray dot).
     * A leading RLM anchors the paragraph RTL and the ellipsis is
     * isolated so it stays at the visual end of the sentence.
     */
    fun loading(text: String): String =
        RLM + mixed(text.replace(Regex("(…|\\.\\.\\.)+$"), "")) + isolate("…")

    fun digits(value: Int): String = value.toString().map { ch ->
        if (ch in '0'..'9') digits[ch - '0'] else ch
    }.joinToString("")

    fun digits(value: Long): String = digits(value.toString())

    fun digits(value: String): String = value.map { ch ->
        if (ch in '0'..'9') digits[ch - '0'] else ch
    }.joinToString("")

    /** Terminal exit line, rendered in its own RTL paragraph (never inside the LTR output). No brackets: neutral brackets flip sides in RTL. */
    fun exitCode(value: Int): String = "کد خروج: ${isolate(digits(value))}"

    // User-approved reading order «۳۰٪»: digits first, percent sign
    // after them. RLM + isolate keep the token stable in RTL text.
    fun percent(value: Int?): String =
        value?.let { "$RLM${isolate("${digits(it.coerceIn(0, 100))}$LRM٪")}" } ?: "—"

    /** Whole Latin phrase (OS name) as one LTR isolate, so its word
     *  order cannot flip inside the RTL header («Ubuntu 24.04.5 LTS»,
     *  never «LTS 24.04.5 Ubuntu»). */
    fun latinPhrase(text: String): String =
        isolate(text.trim().replace(' ', '\u00A0'))

    /** Raw milliseconds read as a meaningless big number on the
     *  phone («۲۸۲۰ میلی‌ثانیه»); a second or more reads in seconds. */
    fun latency(valueMs: Int?): String {
        val ms = valueMs?.coerceAtLeast(0) ?: return "بررسی نشده"
        if (ms < 1000) return "$RLM${isolate(digits(ms))} میلی‌ثانیه"
        val tenths = (ms + 50) / 100
        return "$RLM${isolate("${digits(tenths / 10)}·${digits(tenths % 10)}")} ثانیه"
    }

    /** Bare latency number for the big tile, isolated like every token. */
    fun latencyNumber(valueMs: Int?): String =
        valueMs?.let { isolate(digits(it.coerceAtLeast(0))) } ?: "—"

    fun cores(value: Int?): String? =
        value?.takeIf { it > 0 }?.let { "$RLM${isolate(digits(it))} هسته" }

    /** «آخرین بررسی ⁦۰۸:۰۰⁩» — clock token isolated, phrase stays RTL. */
    /**
     * Leading phrase of [checkedAt] and [checkedAtEpoch]. Callers that only want the
     * time strip it instead of re-typing it, so the two can never drift apart.
     */
    const val CHECKED_LABEL_PREFIX = "آخرین بررسی"

    fun checkedAt(hour: Int, minute: Int): String {
        val hh = digits(hour.coerceIn(0, 23).toString().padStart(2, '0'))
        val mm = digits(minute.coerceIn(0, 59).toString().padStart(2, '0'))
        return "آخرین بررسی ${isolate("$hh:$mm")}"
    }

    /**
     * Server clock from the probe epoch, rendered in the server's
     * own timezone when it is a valid zone id; otherwise UTC is
     * used rather than silently showing phone-local time.
     */
    fun serverClock(epochSeconds: Long?, timezone: String?): String? {
        if (epochSeconds == null || epochSeconds <= 0) return null
        val zone = if (timezone.isNullOrBlank()) {
            java.time.ZoneOffset.UTC
        } else {
            runCatching { java.time.ZoneId.of(timezone) }.getOrNull() ?: return null
        }
        val date = runCatching {
            java.time.Instant.ofEpochSecond(epochSeconds).atZone(zone)
        }.getOrNull() ?: return null
        val hh = digits(date.hour.toString().padStart(2, '0'))
        val mm = digits(date.minute.toString().padStart(2, '0'))
        return isolate("$hh:$mm")
    }

    /**
     * journalctl --disk-usage value ("564.6M", "1.2G") in Persian
     * units with the number isolated, so it never renders flipped
     * as «M564.6» inside RTL text (1.4.50). Unknown shapes pass
     * through as one isolated Latin phrase.
     */
    fun journalUsageLabel(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val match = Regex("^([0-9]+(?:\\.[0-9]+)?)\\s*([KMGT])B?$", RegexOption.IGNORE_CASE)
            .matchEntire(value) ?: return latinPhrase(value)
        val unit = when (match.groupValues[2].uppercase()) {
            "K" -> "کیلوبایت"
            "M" -> "مگابایت"
            "G" -> "گیگابایت"
            else -> "ترابایت"
        }
        return "$RLM${isolate(digits(match.groupValues[1].replace('.', '·')))} $unit"
    }

    /**
     * Why the server clock differs from the phone clock: only when
     * the server zone is valid and not the phone's own zone, so a
     * UTC server beside a Tehran phone does not read as a wrong
     * clock (1.4.50).
     */
    fun timezoneDifferenceNote(
        serverTimezone: String?,
        phoneZoneId: String = java.time.ZoneId.systemDefault().id
    ): String? {
        val zone = serverTimezone?.takeIf { it.isNotBlank() } ?: return null
        if (runCatching { java.time.ZoneId.of(zone) }.getOrNull() == null) return null
        if (zone == phoneZoneId) return null
        return "اختلافش با ساعت گوشی از منطقهٔ زمانی سرور است، نه غلط بودن ساعت"
    }

    /**
     * Gregorian → Jalali (Solar Hijri) date. Pure arithmetic so it does not
     * depend on Android's calendar support. Returns (year, month 1..12, day 1..31).
     */
    fun jalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = gy - 1600
        val gm2 = gm - 1
        val gd2 = gd - 1
        var g = 365 * gy2 + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 +
            gdm[gm2] + gd2
        if (gm2 > 1 && ((gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0)) g++
        var j = g - 79
        val jNp = j / 12053
        j %= 12053
        var jy = 979 + 33 * jNp + 4 * (j / 1461)
        j %= 1461
        if (j >= 366) {
            jy += (j - 1) / 365
            j = (j - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (j < 186) {
            jm = 1 + j / 31
            jd = 1 + j % 31
        } else {
            jm = 7 + (j - 186) / 30
            jd = 1 + (j - 186) % 30
        }
        return Triple(jy, jm, jd)
    }

    /** «۱۴۰۵/۱۰/۰۸» for a Gregorian date in the phone's timezone. */
    fun jalaliDateLabel(date: java.time.LocalDate): String {
        val (y, m, d) = jalali(date.year, date.monthValue, date.dayOfMonth)
        fun two(n: Int) = n.toString().padStart(2, '0')
        return isolate(digits("$y/${two(m)}/${two(d)}"))
    }

    /** Timestamp in the phone's timezone; older checks include a Persian (Jalali) date. */
    fun checkedAtEpoch(epochSeconds: Long?): String? {
        if (epochSeconds == null || epochSeconds <= 0) return null
        val zone = java.time.ZoneId.systemDefault()
        val date = runCatching { java.time.Instant.ofEpochSecond(epochSeconds).atZone(zone) }
            .getOrNull() ?: return null
        val today = java.time.LocalDate.now(zone)
        val day = when (date.toLocalDate()) {
            today -> "امروز"
            today.minusDays(1) -> "دیروز"
            else -> jalaliDateLabel(date.toLocalDate())
        }
        val hh = digits(date.hour.toString().padStart(2, '0'))
        val mm = digits(date.minute.toString().padStart(2, '0'))
        return "آخرین بررسی: $day، ${isolate("$hh:$mm")}"
    }

    /** «۱۶ روز و ۱۵ ساعت» / «۵ ساعت و ۱۲ دقیقه» / «۴۰ دقیقه» */
    fun uptime(totalSeconds: Long?): String {
        if (totalSeconds == null || totalSeconds < 0) return "بررسی نشده"
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        return RLM + when {
            days > 0 -> "${isolate(digits(days))} روز و ${isolate(digits(hours))} ساعت"
            hours > 0 -> "${isolate(digits(hours))} ساعت و ${isolate(digits(minutes))} دقیقه"
            else -> "${isolate(digits(minutes))} دقیقه"
        }
    }

    /** KiB from /proc and df, shown as GiB with one decimal with a middle dot (the Persian decimal glyph renders like a comma in this font). The decimal token is LTR-isolated so ۱·۴ never renders as ۴·۱. */
    /** Byte count as whole mebibytes, for kernel buffer sizes. */
    fun mib(bytes: Long?): String {
        if (bytes == null || bytes < 0) return "—"
        val mib = (bytes + 524_288) / 1_048_576
        return "$RLM${isolate(digits(mib))} مگابایت"
    }

    fun gib(kb: Long?): String {
        if (kb == null || kb < 0) return "—"
        // Divide before multiplying so huge KiB values cannot overflow.
        val tenths = (kb / 1_048_576) * 10 +
            ((kb % 1_048_576) * 10 + 524_288) / 1_048_576
        return "$RLM${isolate("${digits(tenths / 10)}·${digits((tenths % 10).toInt())}")} گیگ"
    }

    // Label-first so RTL order cannot swap used/total (the phone
    // showed total first): «مصرف ۷·۰ از ۷۶·۴ گیگ».
    fun usedOfTotal(usedKb: Long?, totalKb: Long?): String =
        if (usedKb == null || totalKb == null) "بررسی نشده"
        else "مصرف ${gib(usedKb)} از ${gib(totalKb)}"

    /** Two short lines for under a resource ring: used, then total. */
    fun usedOfTotalLines(usedKb: Long?, totalKb: Long?): String =
        if (usedKb == null || totalKb == null) "بررسی نشده"
        else "${gib(usedKb)}\nاز ${gib(totalKb)}"

    private fun gibNumber(kb: Long): String {
        val tenths = (kb / 1_048_576) * 10 +
            ((kb % 1_048_576) * 10 + 524_288) / 1_048_576
        return "$RLM${isolate("${digits(tenths / 10)}·${digits((tenths % 10).toInt())}")}"
    }

    /** One compact line under a ring: «۱·۲ از ۷·۷ گیگ». */
    fun usedOfTotalCompact(usedKb: Long?, totalKb: Long?): String =
        if (usedKb == null || totalKb == null || usedKb < 0 || totalKb < 0) "بررسی نشده"
        else "${gibNumber(usedKb)} از ${gib(totalKb)}"

    /** Living-core orb text: big primary duration + smaller remainder. */
    fun uptimeParts(totalSeconds: Long?): Pair<String, String> {
        if (totalSeconds == null || totalSeconds < 0) {
            return "بررسی نشده" to "آمار سرور هنوز گرفته نشده"
        }
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        return when {
            days > 0 -> "$RLM${isolate(digits(days))} روز" to
                "${RLM}و ${isolate(digits(hours))} ساعت و ${isolate(digits(minutes))} دقیقه روشن است"
            hours > 0 -> "$RLM${isolate(digits(hours))} ساعت" to
                "${RLM}و ${isolate(digits(minutes))} دقیقه روشن است"
            else -> "$RLM${isolate(digits(minutes))} دقیقه" to "روشن است"
        }
    }

    /** File sizes in Persian units; the numeric token stays isolated. */
    fun bytes(value: Long?): String {
        if (value == null || value < 0) return "—"
        if (value < 1024) return "$RLM${isolate(digits(value))} بایت"
        val units = listOf("کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
        var scaled = value.toDouble()
        var unit = -1
        while (scaled >= 1024 && unit < units.lastIndex) {
            scaled /= 1024
            unit++
        }
        val rounded = if (scaled >= 100) {
            digits(scaled.toLong())
        } else {
            val tenths = kotlin.math.round(scaled * 10).toLong()
            if (tenths % 10L == 0L) digits(tenths / 10)
            else "${digits(tenths / 10)}·${digits((tenths % 10).toInt())}"
        }
        return "$RLM${isolate(rounded)} ${units[unit]}"
    }

    fun kibibytes(valueKb: Long?): String =
        if (valueKb == null || valueKb < 0) "—" else bytes(valueKb * 1024)

    /** Short list metadata: date only. Owner uid «0» and octal mode
     *  in every row read as a misleading folder size on the phone;
     *  full owner/permissions live in the properties sheet. */
    fun fileListMeta(epochSeconds: Long?): String =
        if (epochSeconds == null || epochSeconds <= 0) "تاریخ نامشخص"
        else "ویرایش ${fileDate(epochSeconds)}"

    /** Gregorian file date, labelled as such by callers where needed. */
    fun fileDate(epochSeconds: Long?): String {
        if (epochSeconds == null || epochSeconds <= 0) return "نامشخص"
        val dateTime = java.time.Instant.ofEpochSecond(epochSeconds)
            .atZone(java.time.ZoneId.systemDefault())
        val text = "%04d/%02d/%02d %02d:%02d".format(
            java.util.Locale.US,
            dateTime.year, dateTime.monthValue, dateTime.dayOfMonth,
            dateTime.hour, dateTime.minute
        )
        return isolate(digits(text))
    }
}
