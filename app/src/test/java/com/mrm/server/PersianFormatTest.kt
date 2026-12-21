package com.mrm.server

import com.mrm.server.model.PersianFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class PersianFormatTest {
    @Test fun digitsArePersian() {
        assertEquals("۸۲", PersianFormat.digits(82))
        assertEquals("۰", PersianFormat.digits(0))
        assertEquals("۱۰۸۰", PersianFormat.digits(1080))
    }

    @Test fun percentIsPersianAndUnknownIsHonest() {
        assertEquals("۴۱٪", PersianFormat.percent(41))
        assertEquals("—", PersianFormat.percent(null))
    }

    @Test fun latencyReadsRightToLeft() {
        assertEquals("۸۲ میلی‌ثانیه", PersianFormat.latency(82))
        assertEquals("بررسی نشده", PersianFormat.latency(null))
    }
}
