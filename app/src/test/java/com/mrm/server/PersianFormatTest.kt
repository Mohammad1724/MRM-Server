package com.mrm.server

import com.mrm.server.model.PersianFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianFormatTest {
    // LRI…PDI isolate a numeric token LTR; RLM keeps a number-first
    // phrase RTL. Without them the phone reversed 1.4 GiB to 4.1 and
    // flipped the uptime phrase.
    private val lri = "\u2066"
    private val pdi = "\u2069"
    private val rlm = "\u200F"
    private val lrm = "\u200E"

    @Test fun digitsArePersian() {
        assertEquals("۸۲", PersianFormat.digits(82))
        assertEquals("۰", PersianFormat.digits(0))
        assertEquals("۱۰۸۰", PersianFormat.digits(1080))
    }

    @Test fun percentTokenIsIsolated() {
        assertEquals("$rlm${lri}۴۱$lrm٪$pdi", PersianFormat.percent(41))
        assertEquals("$rlm${lri}۱۸$lrm٪$pdi", PersianFormat.percent(18))
        assertEquals("—", PersianFormat.percent(null))
    }

    @Test fun latencyPhraseStaysRtlWithIsolatedNumber() {
        assertEquals("$rlm${lri}۸۲$pdi میلی‌ثانیه", PersianFormat.latency(82))
        assertEquals("$rlm${lri}۲·۱$pdi ثانیه", PersianFormat.latency(2114))
        assertEquals("${lri}۲۱۱۴$pdi", PersianFormat.latencyNumber(2114))
        assertEquals("بررسی نشده", PersianFormat.latency(null))
        assertEquals("—", PersianFormat.latencyNumber(null))
    }

    @Test fun gibDecimalTokenIsIsolatedNotReversed() {
        // Phone values: RAM 1.4 of 7.7 GiB, disk 7.0 of 76.4 GiB.
        val gib = 1_048_576L
        assertEquals("$rlm${lri}۱·۴$pdi گیگ", PersianFormat.gib(1468006))
        assertEquals(
            "مصرف $rlm${lri}۱·۴$pdi گیگ از $rlm${lri}۷·۷$pdi گیگ",
            PersianFormat.usedOfTotal(1468006, 8074035)
        )
        assertEquals(
            "مصرف $rlm${lri}۷·۰$pdi گیگ از $rlm${lri}۷۶·۴$pdi گیگ",
            PersianFormat.usedOfTotal(7 * gib, 80111206)
        )
        assertEquals("بررسی نشده", PersianFormat.usedOfTotal(null, 7 * gib))
        assertEquals(
            "$rlm${lri}۱·۴$pdi از $rlm${lri}۷·۷$pdi گیگ",
            PersianFormat.usedOfTotalCompact(1468006, 8074035)
        )
        assertEquals("بررسی نشده", PersianFormat.usedOfTotalCompact(null, 7 * gib))
        assertEquals(
            "${lri}Ubuntu\u00A024.04.5\u00A0LTS$pdi",
            PersianFormat.latinPhrase("Ubuntu 24.04.5 LTS")
        )
        assertFalse(PersianFormat.gib(8_189_768).contains('٫'))
        assertFalse(PersianFormat.gib(8_189_768).contains(','))
    }

    @Test fun uptimePhraseOrderIsDaysThenHours() {
        assertEquals(
            "$rlm${lri}۱۶$pdi روز و ${lri}۱۵$pdi ساعت",
            PersianFormat.uptime(16 * 86_400L + 15 * 3_600L)
        )
        assertEquals(
            "$rlm${lri}۵$pdi ساعت و ${lri}۱۲$pdi دقیقه",
            PersianFormat.uptime(18_720)
        )
        assertEquals("$rlm${lri}۴۰$pdi دقیقه", PersianFormat.uptime(2_400))
        assertEquals("بررسی نشده", PersianFormat.uptime(null))
    }

    @Test fun exitCodeLineIsRtlSafeWithoutBrackets() {
        assertEquals("کد خروج: ${lri}۰$pdi", PersianFormat.exitCode(0))
        assertEquals("کد خروج: ${lri}۱۲۷$pdi", PersianFormat.exitCode(127))
    }

    @Test fun mixedDescriptionTokensAreIsolated() {
        // Phone defects: ۸۰۰۰ / ۲۰۹۵ reversed, Ubuntu range flipped.
        assertEquals(
            "داشبورد روی پورت ${lri}۸۰۰۰$pdi با ${lri}SSL$pdi.",
            PersianFormat.mixed("داشبورد روی پورت ۸۰۰۰ با SSL.")
        )
        assertEquals(
            "پنل ${lri}sing-box$pdi؛ پورت ${lri}۲۰۹۵$pdi و مسیر ${lri}/app/$pdi است.",
            PersianFormat.mixed("پنل sing-box؛ پورت ۲۰۹۵ و مسیر /app/ است.")
        )
        assertEquals(
            "اوبونتو ${lri}۲۲٫۰۴$pdi تا ${lri}۲۶٫۰۴$pdi، حداقل ${lri}۱$pdi گیگ رم.",
            PersianFormat.mixed("اوبونتو ۲۲٫۰۴ تا ۲۶٫۰۴، حداقل ۱ گیگ رم.")
        )
        assertEquals("متن فارسی ساده", PersianFormat.mixed("متن فارسی ساده"))
        // Hidden file names keep their leading dot (1.4.23 phone shot
        // showed «cache.» with the dot at the visual end).
        assertEquals("\u2066.cache\u2069", PersianFormat.mixed(".cache"))
        assertEquals("\u2066.bash_history\u2069", PersianFormat.mixed(".bash_history"))
        // Phone defects 1.4.18: Latin tokens with digits/separators
        // split apart and flipped inside Persian sentences.
        assertEquals(
            "${lri}Fail2Ban$pdi: نصب نیست",
            PersianFormat.mixed("Fail2Ban: نصب نیست")
        )
        assertEquals(
            "${lri}AES-256$pdi؛ رمز",
            PersianFormat.mixed("AES-256؛ رمز")
        )
        assertEquals(
            "در ${lri}/var/mrmbackups/$pdi می‌ماند",
            PersianFormat.mixed("در /var/mrmbackups/ می‌ماند")
        )
        assertEquals(
            "منطقهٔ زمانی: ${lri}Etc/UTC$pdi",
            PersianFormat.mixed("منطقهٔ زمانی: Etc/UTC")
        )
        // mixed() on a pre-formatted phrase must not nest isolates.
        val compact = PersianFormat.usedOfTotalCompact(7_660_000, 80_111_206)
        assertEquals(compact, PersianFormat.mixed(compact))
    }

    @Test fun coresAndClockTokensAreIsolated() {
        assertEquals("$rlm${lri}۴$pdi هسته", PersianFormat.cores(4))
        assertEquals(null, PersianFormat.cores(null))
        assertEquals("آخرین بررسی ${lri}۰۸:۰۰$pdi", PersianFormat.checkedAt(8, 0))
        assertEquals(
            "${lri}۲۱:۳۳$pdi",
            PersianFormat.serverClock(1766003600, "Europe/Berlin")
        )
        assertEquals(
            "${lri}۲۰:۳۳$pdi",
            PersianFormat.serverClock(1766003600, null)
        )
        assertEquals(null, PersianFormat.serverClock(1766003600, "not/a-zone"))
        assertEquals(null, PersianFormat.serverClock(null, "Etc/UTC"))
    }

    @Test fun journalUsageAndTimezoneNoteAreHonest() {
        assertEquals("$rlm${lri}۵۶۴·۶$pdi مگابایت", PersianFormat.journalUsageLabel("564.6M"))
        assertEquals("$rlm${lri}۱·۲$pdi گیگابایت", PersianFormat.journalUsageLabel("1.2G"))
        assertEquals(null, PersianFormat.journalUsageLabel(null))
        assertEquals(null, PersianFormat.journalUsageLabel("  "))
        assertTrue(
            PersianFormat.timezoneDifferenceNote("Etc/UTC", "Asia/Tehran")!!
                .contains("منطقهٔ زمانی")
        )
        assertEquals(null, PersianFormat.timezoneDifferenceNote("Asia/Tehran", "Asia/Tehran"))
        assertEquals(null, PersianFormat.timezoneDifferenceNote("not/a-zone", "Asia/Tehran"))
        assertEquals(null, PersianFormat.timezoneDifferenceNote(null, "Asia/Tehran"))
    }

    @Test fun gregorianToJalaliMatchesKnownDates() {
        // Nowruz 1405 is 21 March 2026; the dates below were checked against
        // the standard Solar Hijri calendar.
        assertEquals(Triple(1405, 1, 1), PersianFormat.jalali(2026, 3, 21))
        assertEquals(Triple(1404, 12, 29), PersianFormat.jalali(2026, 3, 20))
        assertEquals(Triple(1405, 10, 1), PersianFormat.jalali(2026, 12, 22))
        assertEquals(Triple(1405, 10, 8), PersianFormat.jalali(2026, 12, 29))
        assertEquals(Triple(1398, 10, 12), PersianFormat.jalali(2020, 1, 2))
        assertEquals("۱۴۰۵/۱۰/۰۸", PersianFormat.jalaliDateLabel(java.time.LocalDate.of(2026, 12, 29))
            .removePrefix("\u2066").removeSuffix("\u2069"))
    }

    @Test fun epochChecksUsePersianDigitsAndRejectInvalidValues() {
        val epoch = java.time.Instant.parse("2020-01-02T08:05:00Z").epochSecond
        val label = PersianFormat.checkedAtEpoch(epoch)
        assertFalse(label.isNullOrBlank())
        assertFalse(label!!.contains("2020"))
        assertFalse(Regex("[0-9]").containsMatchIn(label))
        assertTrue(label.contains("آخرین بررسی"))
        assertEquals(null, PersianFormat.checkedAtEpoch(null))
        assertEquals(null, PersianFormat.checkedAtEpoch(0))
        assertEquals(null, PersianFormat.checkedAtEpoch(Long.MAX_VALUE))
    }

    @Test fun loadingLineIsRtlAnchoredWithIsolatedEllipsis() {
        // Phone defect: «در حال گرفتن لاگ…» read scrambled with a stray dot.
        assertEquals(
            "$rlm" + "در حال گرفتن لاگ" + "${lri}…$pdi",
            PersianFormat.loading("در حال گرفتن لاگ…")
        )
        assertEquals(
            "$rlm" + "در حال پیش‌بررسی" + "${lri}…$pdi",
            PersianFormat.loading("در حال پیش‌بررسی…")
        )
    }

    @Test fun boundsClampAndLoadingEllipsisOnce() {
        assertEquals("$rlm${lri}۱۰۰$lrm٪$pdi", PersianFormat.percent(250))
        assertEquals("$rlm${lri}۰$lrm٪$pdi", PersianFormat.percent(-5))
        assertEquals("$rlm${lri}۰$pdi میلی‌ثانیه", PersianFormat.latency(-10))
        assertEquals(null, PersianFormat.cores(0))
        assertEquals(null, PersianFormat.cores(-2))
        // Huge KiB must not overflow into a negative/wrong size.
        assertFalse(PersianFormat.gib(Long.MAX_VALUE / 2).contains("-"))
        // Double ellipsis collapses to one isolated ellipsis.
        assertEquals(
            "$rlm" + "در حال بررسی" + "${lri}…$pdi",
            PersianFormat.loading("در حال بررسی……")
        )
        assertEquals(
            "$rlm" + "در حال بررسی" + "${lri}…$pdi",
            PersianFormat.loading("در حال بررسی...")
        )
    }

    @Test fun sslSentenceDoesNotEndWithLatinToken() {
        // Phone defect: «…پورت ۸۰۰۰ با SSL.» dropped SSL. to its own
        // left-aligned line. The catalog wording now ends in Persian.
        assertEquals(
            "داشبورد با ${lri}SSL$pdi روی پورت ${lri}۸۰۰۰$pdi است.",
            PersianFormat.mixed("داشبورد با SSL روی پورت ۸۰۰۰ است.")
        )
    }

    @Test fun fileListMetaIsDateOnly() {
        // Phone defect: owner uid «0» + mode «700» in every row read
        // as a folder size of zero.
        val meta = PersianFormat.fileListMeta(1_700_000_000)
        assertEquals(true, meta.startsWith("ویرایش "))
        assertEquals(false, meta.contains("700"))
        assertEquals("تاریخ نامشخص", PersianFormat.fileListMeta(null))
    }
}
