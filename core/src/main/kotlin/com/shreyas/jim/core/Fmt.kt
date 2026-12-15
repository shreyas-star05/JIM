package com.shreyas.jim.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Number and time formatting shared by the app and the tests. */
object Fmt {

    /** 62.5 -> "62.5", 60.0 -> "60", 1.25 -> "1.25". */
    fun kg(v: Double): String {
        val r = (v * 100).roundToLong() / 100.0
        if (abs(r - r.roundToLong()) < 1e-9) return r.roundToLong().toString()
        return String.format(Locale.US, "%.2f", r).trimEnd('0').trimEnd('.')
    }

    fun kgOrDash(v: Double?): String = v?.let { kg(it) } ?: "-"

    fun one(v: Double): String = String.format(Locale.US, "%.1f", v)

    /** 1:05:09 or 5:09. */
    fun clock(ms: Long): String {
        val total = (ms.coerceAtLeast(0) / 1000)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun restClock(sec: Int): String = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

    /** "1 h 05 min" or "48 min". */
    fun minutes(ms: Long): String {
        val total = (ms.coerceAtLeast(0) / 60_000)
        val h = total / 60
        val m = total % 60
        return if (h > 0) String.format(Locale.US, "%d h %02d min", h, m) else "$m min"
    }

    /** "7 h 12 m" for sleep. */
    fun hoursMinutes(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} m" else "$min m"

    /** 12345 -> "12,345". */
    fun thousands(v: Long): String = String.format(Locale.US, "%,d", v)

    fun signed(v: Double, decimals: Int = 1): String {
        val s = String.format(Locale.US, "%.${decimals}f", v)
        return if (v > 0) "+$s" else s
    }

    /** Volume like "12.4 t" or "840 kg". */
    fun volume(kg: Double): String = if (kg >= 1000) one(kg / 1000) + " t" else kg.roundToLong().toString() + " kg"

    /** Parses what someone types in a number box, accepting a comma as decimal point. */
    fun parseDouble(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

    fun parseInt(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it >= 0 }
}
