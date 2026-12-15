package com.shreyas.jim.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Weekly counts, streaks, sets per muscle and progress over time. */
object Stats {

    fun date(t: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()

    fun weekStart(d: LocalDate): LocalDate = d.with(DayOfWeek.MONDAY)

    fun trainedDays(workouts: List<Workout>, zone: ZoneId): Set<LocalDate> =
        workouts.filter { it.endedAt != null }.map { date(it.startedAt, zone) }.toSet()

    /** Workouts per ISO week (Monday start) for the last [weeks] weeks, oldest first. */
    fun workoutsPerWeek(workouts: List<Workout>, weeks: Int, today: LocalDate, zone: ZoneId): List<Pair<LocalDate, Int>> {
        val thisWeek = weekStart(today)
        val counts = workouts.filter { it.endedAt != null }.groupingBy { weekStart(date(it.startedAt, zone)) }.eachCount()
        return (weeks - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            start to (counts[start] ?: 0)
        }
    }

    /** Weeks in a row that reached the goal. This week counts once it's reached; until then it doesn't break the run. */
    fun streakWeeks(workouts: List<Workout>, goal: Int, today: LocalDate, zone: ZoneId): Int {
        if (goal <= 0) return 0
        val counts = workouts.filter { it.endedAt != null }.groupingBy { weekStart(date(it.startedAt, zone)) }.eachCount()
        var streak = 0
        var week = weekStart(today)
        if ((counts[week] ?: 0) >= goal) streak++
        week = week.minusWeeks(1)
        while ((counts[week] ?: 0) >= goal) {
            streak++
            week = week.minusWeeks(1)
        }
        return streak
    }

    /** Working sets per muscle between two times: 1 for the main muscle, 0.5 for each helper. */
    fun setsPerMuscle(data: AppData, from: Long, to: Long): Map<Muscle, Double> {
        val out = LinkedHashMap<Muscle, Double>()
        for (w in data.workouts) {
            if (w.startedAt < from || w.startedAt >= to || w.endedAt == null) continue
            for (x in w.exercises) {
                val e = data.exercise(x.exerciseId) ?: continue
                val n = x.sets.count { it.done && it.kind != SetKind.WARMUP }
                if (n == 0) continue
                out[e.primary] = (out[e.primary] ?: 0.0) + n
                for (m in e.secondary) out[m] = (out[m] ?: 0.0) + n * 0.5
            }
        }
        return out
    }

    /** One point per session: the best estimated 1RM (or reps / seconds) that day. */
    data class Point(val t: Long, val value: Double)

    fun exerciseTrend(workouts: List<Workout>, e: Exercise): List<Point> =
        workouts.filter { it.endedAt != null }.sortedBy { it.startedAt }.mapNotNull { w ->
            val sets = Strength.workSets(w, e.id)
            if (sets.isEmpty()) return@mapNotNull null
            val v = when (e.tracking) {
                Tracking.WEIGHT_REPS -> sets.maxOf { Strength.e1rm(it.weightKg, it.reps) }
                Tracking.REPS -> sets.maxOf { (it.reps ?: 0).toDouble() }
                Tracking.TIME -> sets.maxOf { (it.seconds ?: 0).toDouble() }
                Tracking.CARDIO -> sets.sumOf { (it.seconds ?: 0) / 60.0 }
            }
            if (v > 0) Point(w.startedAt, v) else null
        }

    /** Exercises done at least once, most recent first. */
    fun exercisesDone(workouts: List<Workout>): List<Pair<String, Long>> {
        val last = HashMap<String, Long>()
        for (w in workouts) {
            if (w.endedAt == null) continue
            for (x in w.exercises) {
                if (x.sets.none { it.done }) continue
                val prev = last[x.exerciseId]
                if (prev == null || w.startedAt > prev) last[x.exerciseId] = w.startedAt
            }
        }
        return last.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    fun sessionsWith(workouts: List<Workout>, exerciseId: String): List<Workout> =
        workouts.filter { w -> w.endedAt != null && w.exercises.any { it.exerciseId == exerciseId && it.sets.any { s -> s.done } } }
            .sortedByDescending { it.startedAt }

    fun latest(body: List<BodyEntry>, kind: BodyKind): BodyEntry? = body.filter { it.kind == kind }.maxByOrNull { it.at }

    /** Change from the reading closest to [days] ago to the latest one. */
    fun change(body: List<BodyEntry>, kind: BodyKind, days: Int, now: Long): Double? {
        val list = body.filter { it.kind == kind }.sortedBy { it.at }
        val last = list.lastOrNull() ?: return null
        val target = now - days * 86_400_000L
        val past = list.filter { it.at <= target }.maxByOrNull { it.at } ?: return null
        if (past.id == last.id) return null
        return last.value - past.value
    }

    /** One value per day (the day's last reading), oldest first, for charts. */
    fun bodySeries(body: List<BodyEntry>, kind: BodyKind, zone: ZoneId, sinceDay: LocalDate? = null): List<Pair<LocalDate, Double>> =
        body.filter { it.kind == kind }.sortedBy { it.at }
            .groupBy { date(it.at, zone) }
            .mapValues { (_, v) -> v.last().value }
            .filterKeys { sinceDay == null || !it.isBefore(sinceDay) }
            .toSortedMap().map { (d, v) -> d to v }

    fun bmi(weightKg: Double?, heightM: Double?): Double? =
        if (weightKg == null || heightM == null || heightM <= 0.5) null else weightKg / (heightM * heightM)
}
