package com.mrm.server.model

/** Pure Persian UI formatting helpers; kept Android-free so they are unit-testable. */
object PersianFormat {
    private val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digits(value: Int): String = value.toString().map { ch ->
        if (ch in '0'..'9') digits[ch - '0'] else ch
    }.joinToString("")

    fun percent(value: Int?): String = value?.let { "${digits(it)}٪" } ?: "—"

    fun latency(valueMs: Int?): String = valueMs?.let { "${digits(it)} میلی‌ثانیه" } ?: "بررسی نشده"

}
