package com.shreyas.jim.core

import kotlin.math.abs

/** Estimated 1-rep max, personal records and what to lift next time. */
object Strength {

    /** Epley estimate. Reps above 15 count as 15, where the formula stops being useful. */
    fun e1rm(weightKg: Double?, reps: Int?): Double {
        val w = weightKg ?: return 0.0
        val r = reps ?: return 0.0
        if (w <= 0.0 || r <= 0) return 0.0
        if (r == 1) return w
        return w * (1 + r.coerceAtMost(15) / 30.0)
    }

    fun isWork(s: WorkSet): Boolean = s.done && s.kind != SetKind.WARMUP

    /** Done, non-warm-up sets of one exercise in a workout. */
    fun workSets(w: Workout, exerciseId: String): List<WorkSet> =
        w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }.filter(::isWork)

    data class Bests(
        val heaviestKg: Double? = null,
        val bestE1rm: Double? = null,
        val mostReps: Int? = null,
        val longestSec: Int? = null,
        val bestSetVolume: Double? = null,
    ) {
        val isEmpty: Boolean get() = heaviestKg == null && bestE1rm == null && mostReps == null && longestSec == null

        fun with(s: WorkSet): Bests {
            if (!isWork(s)) return this
            val w = s.weightKg?.takeIf { it > 0 }
            val reps = s.reps?.takeIf { it > 0 }
            val e = if (w != null && reps != null) e1rm(w, reps) else null
            val vol = if (w != null && reps != null) w * reps else null
            return Bests(
                heaviestKg = maxOrNull(heaviestKg, if (reps != null) w else null),
                bestE1rm = maxOrNull(bestE1rm, e),
                mostReps = maxOrNullInt(mostReps, reps),
                longestSec = maxOrNullInt(longestSec, s.seconds?.takeIf { it > 0 }),
                bestSetVolume = maxOrNull(bestSetVolume, vol),
            )
        }

        private fun maxOrNull(a: Double?, b: Double?) = if (a == null) b else if (b == null) a else maxOf(a, b)
        private fun maxOrNullInt(a: Int?, b: Int?) = if (a == null) b else if (b == null) a else maxOf(a, b)
    }

    fun bests(workouts: List<Workout>, exerciseId: String): Bests {
        var b = Bests()
        for (w in workouts) for (s in workSets(w, exerciseId)) b = b.with(s)
        return b
    }

    enum class PrType(val label: String) {
        WEIGHT("Heaviest weight"), E1RM("Best est. 1RM"), REPS("Most reps"), TIME("Longest hold")
    }

    /** Records a set beats compared with everything before it. Nothing counts on the very first session. */
    fun prs(set: WorkSet, tracking: Tracking, before: Bests): List<PrType> {
        if (!isWork(set) || before.isEmpty) return emptyList()
        val out = ArrayList<PrType>()
        when (tracking) {
            Tracking.WEIGHT_REPS -> {
                val w = set.weightKg ?: 0.0
                val r = set.reps ?: 0
                if (w > 0 && r > 0) {
                    val prevHeavy = before.heaviestKg
                    if (prevHeavy != null && w > prevHeavy + 0.001) out += PrType.WEIGHT
                    val prevE = before.bestE1rm
                    if (prevE != null && e1rm(w, r) > prevE + 0.05) out += PrType.E1RM
                }
            }
            Tracking.REPS -> {
                val prev = before.mostReps
                val r = set.reps ?: 0
                if (prev != null && r > prev) out += PrType.REPS
            }
            Tracking.TIME -> {
                val prev = before.longestSec
                val s = set.seconds ?: 0
                if (prev != null && s > prev) out += PrType.TIME
            }
            Tracking.CARDIO -> {}
        }
        return out
    }

    /**
     * PRs for every done set in [workout], in the order they were done, compared with [history]
     * (workouts before this one) and the earlier sets of the same workout.
     */
    fun prsInWorkout(history: List<Workout>, workout: Workout, lookup: (String) -> Exercise?): Map<String, List<PrType>> {
        val out = HashMap<String, List<PrType>>()
        val running = HashMap<String, Bests>()
        val ordered = workout.exercises.flatMap { x -> x.sets.filter { it.done }.map { x.exerciseId to it } }
            .sortedBy { it.second.doneAt ?: Long.MAX_VALUE }
        for ((exId, s) in ordered) {
            val tracking = lookup(exId)?.tracking ?: Tracking.WEIGHT_REPS
            val before = running.getOrPut(exId) { bests(history.filter { it.id != workout.id }, exId) }
            val p = prs(s, tracking, before)
            if (p.isNotEmpty()) out[s.id] = p
            running[exId] = before.with(s)
        }
        return out
    }

    /** Sets of the most recent finished workout that included the exercise (empty if never done). */
    fun lastSession(workouts: List<Workout>, exerciseId: String, before: Long = Long.MAX_VALUE): List<WorkSet> {
        val w = workouts.filter { it.startedAt < before && it.endedAt != null }
            .sortedByDescending { it.startedAt }
            .firstOrNull { x -> x.exercises.any { it.exerciseId == exerciseId && it.sets.any { s -> s.done } } }
            ?: return emptyList()
        return w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }.filter { it.done }
    }

    /** Smallest sensible jump for an exercise. 0 means progress by reps instead. */
    fun step(e: Exercise): Double = e.stepKg ?: when (e.equipment) {
        Equipment.BARBELL, Equipment.SMITH -> if (e.lowerBody) 5.0 else 2.5
        Equipment.EZ_BAR, Equipment.DUMBBELL, Equipment.CABLE -> 2.5
        Equipment.MACHINE -> 5.0
        Equipment.KETTLEBELL -> 4.0
        else -> 0.0
    }

    data class Suggestion(val weightKg: Double?, val reps: Int?, val seconds: Int?, val text: String)

    /** Double progression: hit the top of the rep range on every set, then add the smallest step. */
    fun suggest(e: Exercise, repMin: Int, repMax: Int, last: List<WorkSet>): Suggestion? {
        val work = last.filter(::isWork)
        if (work.isEmpty()) return null
        return when (e.tracking) {
            Tracking.WEIGHT_REPS -> {
                val top = work.mapNotNull { it.weightKg }.filter { it > 0 }.maxOrNull() ?: return null
                val atTop = work.filter { abs((it.weightKg ?: 0.0) - top) < 0.001 }
                val allTop = atTop.all { (it.reps ?: 0) >= repMax }
                val step = step(e)
                if (allTop && step > 0) {
                    val next = top + step
                    Suggestion(next, repMin, null, "You hit $repMax reps on every set at ${Fmt.kg(top)} kg. Go up to ${Fmt.kg(next)} kg.")
                } else {
                    val best = atTop.maxOf { it.reps ?: 0 }
                    val target = (best + 1).coerceIn(repMin, repMax)
                    Suggestion(top, target, null, "Stay at ${Fmt.kg(top)} kg and aim for $target reps.")
                }
            }
            Tracking.REPS -> {
                val best = work.maxOf { it.reps ?: 0 }
                if (best <= 0) return null
                val added = work.mapNotNull { it.weightKg }.maxOrNull()
                Suggestion(added, best + 1, null, "Beat last time's $best reps: aim for ${best + 1}.")
            }
            Tracking.TIME -> {
                val best = work.maxOf { it.seconds ?: 0 }
                if (best <= 0) return null
                Suggestion(null, null, best + 5, "Hold for ${best + 5} s, 5 s longer than last time.")
            }
            Tracking.CARDIO -> null
        }
    }

    /** Set rows for a new workout: the suggestion if there is one, otherwise last time's numbers. */
    fun prefill(
        e: Exercise, sets: Int, repMin: Int, repMax: Int, last: List<WorkSet>, newId: () -> String,
    ): List<WorkSet> {
        val sug = suggest(e, repMin, repMax, last)
        val prev = last.filter(::isWork)
        return (0 until sets.coerceAtLeast(1)).map { i ->
            val p = prev.getOrNull(i) ?: prev.lastOrNull()
            when (e.tracking) {
                Tracking.WEIGHT_REPS -> WorkSet(newId(), weightKg = sug?.weightKg ?: p?.weightKg, reps = sug?.reps ?: p?.reps ?: repMin)
                Tracking.REPS -> WorkSet(newId(), weightKg = p?.weightKg, reps = sug?.reps ?: p?.reps ?: repMin)
                Tracking.TIME -> WorkSet(newId(), seconds = sug?.seconds ?: p?.seconds ?: repMin)
                Tracking.CARDIO -> WorkSet(newId(), seconds = p?.seconds ?: repMin * 60, distanceKm = p?.distanceKm)
            }
        }
    }
}
