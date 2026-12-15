package com.shreyas.jim.core

import kotlin.math.roundToInt

/** Turns the watch's heart-rate readings into per-set numbers, zones and a chart. */
object HeartRate {

    /** Gaps longer than this between readings don't count towards zone time. */
    private const val MAX_GAP_MS = 60_000L
    /** When a set's own window has no reading, look this far either side. */
    private const val SLACK_MS = 30_000L

    val zoneNames = listOf("Warm-up", "Fat burn", "Cardio", "Hard", "Peak")
    val zoneRanges = listOf("50-60%", "60-70%", "70-80%", "80-90%", "90-100%")

    fun maxHr(birthYear: Int?, year: Int): Int? = birthYear?.let { (220 - (year - it)).coerceIn(120, 220) }

    /** 0..4 for zones 1..5, -1 below zone 1. */
    fun zone(bpm: Int, maxHr: Int): Int {
        val pct = bpm * 100 / maxHr
        return when {
            pct >= 90 -> 4
            pct >= 80 -> 3
            pct >= 70 -> 2
            pct >= 60 -> 1
            pct >= 50 -> 0
            else -> -1
        }
    }

    /** Readings between [from] and [to], inclusive. [samples] must be sorted by time. */
    fun window(samples: List<HrSample>, from: Long, to: Long): List<HrSample> {
        if (samples.isEmpty() || to < from) return emptyList()
        var lo = 0
        var hi = samples.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (samples[mid].t < from) lo = mid + 1 else hi = mid
        }
        val out = ArrayList<HrSample>()
        var i = lo
        while (i < samples.size && samples[i].t <= to) {
            out += samples[i]; i++
        }
        return out
    }

    /** Average and maximum heart rate for each done set, from the readings in its time window. */
    fun applyToSets(w: Workout, samples: List<HrSample>): Workout {
        val sorted = samples.sortedBy { it.t }
        return w.copy(exercises = w.exercises.map { x ->
            x.copy(sets = x.sets.map { s ->
                val a = s.startedAt
                val b = s.doneAt
                if (!s.done || a == null || b == null) s
                else {
                    val inside = window(sorted, a, b).ifEmpty { window(sorted, a - SLACK_MS, b + SLACK_MS) }
                    if (inside.isEmpty()) s
                    else s.copy(hrAvg = inside.map { it.bpm }.average().roundToInt(), hrMax = inside.maxOf { it.bpm })
                }
            })
        })
    }

    fun summary(w: Workout, samples: List<HrSample>, maxHr: Int?, now: Long): HrSummary? {
        val end = w.endedAt ?: now
        val inside = window(samples.sortedBy { it.t }, w.startedAt, end)
        if (inside.isEmpty()) return null
        val zones = IntArray(5)
        if (maxHr != null) {
            for (i in inside.indices) {
                val next = inside.getOrNull(i + 1)?.t ?: break
                val dt = (next - inside[i].t).coerceAtMost(MAX_GAP_MS)
                val z = zone(inside[i].bpm, maxHr)
                if (z >= 0) zones[z] += (dt / 1000).toInt()
            }
        }
        return HrSummary(
            avg = inside.map { it.bpm }.average().roundToInt(),
            max = inside.maxOf { it.bpm },
            min = inside.minOf { it.bpm },
            samples = inside.size,
            zoneSec = if (maxHr != null) zones.toList() else emptyList(),
            series = downsample(inside, 240),
            fetchedAt = now,
        )
    }

    /** Averages readings into at most [maxPoints] time buckets, for charts. */
    fun downsample(samples: List<HrSample>, maxPoints: Int): List<HrPoint> {
        if (samples.isEmpty()) return emptyList()
        if (samples.size <= maxPoints) return samples.map { HrPoint(it.t, it.bpm) }
        val t0 = samples.first().t
        val span = (samples.last().t - t0).coerceAtLeast(1)
        val buckets = HashMap<Int, MutableList<HrSample>>()
        for (s in samples) {
            val b = ((s.t - t0) * (maxPoints - 1) / span).toInt()
            buckets.getOrPut(b) { ArrayList() } += s
        }
        return buckets.keys.sorted().map { k ->
            val list = buckets.getValue(k)
            HrPoint(list.map { it.t }.average().toLong(), list.map { it.bpm }.average().roundToInt())
        }
    }

    /**
     * The lowest 5-minute average, used for the overnight low while asleep.
     * Needs at least 2 readings in a window so a single dropout doesn't count.
     */
    fun lowestRollingAvg(samples: List<HrSample>, windowMs: Long = 5 * 60_000L): Int? {
        val sorted = samples.sortedBy { it.t }
        if (sorted.size < 2) return sorted.firstOrNull()?.bpm
        var best: Double? = null
        var j = 0
        var sum = 0L
        for (i in sorted.indices) {
            while (j < sorted.size && sorted[j].t - sorted[i].t <= windowMs) {
                sum += sorted[j].bpm; j++
            }
            val n = j - i
            if (n >= 2) {
                val avg = sum.toDouble() / n
                if (best == null || avg < best) best = avg
            }
            sum -= sorted[i].bpm
        }
        return best?.roundToInt() ?: sorted.minOf { it.bpm }
    }

    /** How dense the readings were: readings per minute over the workout. */
    fun density(h: HrSummary?, durationMs: Long): Double {
        if (h == null || durationMs <= 0) return 0.0
        return h.samples / (durationMs / 60_000.0)
    }
}
