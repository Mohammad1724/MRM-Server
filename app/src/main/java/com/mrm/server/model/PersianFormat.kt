package com.mrm.server.model

/** Pure Persian UI formatting helpers; kept Android-free so they are unit-testable. */
object PersianFormat {
    private val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digits(value: Int): String = value.toString().map { ch ->
        if (ch in '0'..'9') digits[ch - '0'] else ch
    }.joinToString("")

    fun percent(value: Int?): String = value?.let { "${digits(it)}٪" } ?: "—"

    fun latency(valueMs: Int?): String = valueMs?.let { "${digits(it)} میلی‌ثانیه" } ?: "بررسی نشده"

    fun digits(value: Long): String = digits(value.toString())

    fun digits(value: String): String = value.map { ch ->
        if (ch in '0'..'9') digits[ch - '0'] else ch
    }.joinToString("")

    /** «۳ روز و ۴ ساعت» / «۵ ساعت و ۱۲ دقیقه» / «۴۰ دقیقه» */
    fun uptime(totalSeconds: Long?): String {
        if (totalSeconds == null || totalSeconds < 0) return "بررسی نشده"
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        return when {
            days > 0 -> "${digits(days)} روز و ${digits(hours)} ساعت"
            hours > 0 -> "${digits(hours)} ساعت و ${digits(minutes)} دقیقه"
            else -> "${digits(minutes)} دقیقه"
        }
    }

    /** KiB from /proc and df, shown as GiB with one decimal with a middle dot (the Persian decimal glyph renders like a comma in this font). */
    fun gib(kb: Long?): String {
        if (kb == null || kb < 0) return "—"
        val tenths = (kb * 10 + 524_288) / 1_048_576
        return "${digits(tenths / 10)}·${digits((tenths % 10).toInt())} گیگ"
    }

    fun usedOfTotal(usedKb: Long?, totalKb: Long?): String =
        if (usedKb == null || totalKb == null) "بررسی نشده"
        else "${gib(usedKb)} از ${gib(totalKb)}"
}
