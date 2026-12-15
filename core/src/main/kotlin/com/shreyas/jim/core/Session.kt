package com.shreyas.jim.core

/** Everything that happens to a workout while it runs. Pure functions: old workout in, new workout out. */
object Session {

    /** If the gap since the last mark is outside this range, guess the set took about 45 s. */
    private const val MIN_SET_MS = 5_000L
    private const val MAX_SET_MS = 180_000L
    private const val GUESS_SET_MS = 45_000L

    fun start(data: AppData, routine: Routine?, now: Long, newId: () -> String = { Ids.new() }): Workout {
        val exercises = routine?.exercises.orEmpty().mapNotNull { p ->
            val e = data.exercise(p.exerciseId) ?: return@mapNotNull null
            val last = Strength.lastSession(data.workouts, e.id, now)
            WorkExercise(
                id = newId(), exerciseId = e.id, restSec = p.restSec, repMin = p.repMin, repMax = p.repMax, note = p.note,
                sets = Strength.prefill(e, p.sets, p.repMin, p.repMax, last, newId),
            )
        }
        return Workout(
            id = newId(), name = routine?.name ?: "Workout", routineId = routine?.id, startedAt = now,
            exercises = exercises, markAt = now,
        )
    }

    fun addExercise(data: AppData, w: Workout, exerciseId: String, now: Long, newId: () -> String = { Ids.new() }): Workout {
        val e = data.exercise(exerciseId) ?: return w
        val last = Strength.lastSession(data.workouts, e.id, now)
        val (min, max) = when (e.tracking) {
            Tracking.TIME -> 30 to 60
            Tracking.CARDIO -> 10 to 20
            else -> 8 to 12
        }
        val sets = Strength.prefill(e, 3, min, max, last, newId)
        val rest = if (e.tracking == Tracking.CARDIO) 0 else data.settings.defaultRestSec
        return w.copy(exercises = w.exercises + WorkExercise(newId(), e.id, sets, rest, min, max))
    }

    /** Marks a set done. Starts the exercise's rest timer when it has one. */
    fun complete(w: Workout, exIdx: Int, setIdx: Int, now: Long, restLabel: String, newId: () -> String = { Ids.new() }): Workout {
        val x = w.exercises.getOrNull(exIdx) ?: return w
        val s = x.sets.getOrNull(setIdx) ?: return w
        if (s.done) return w
        val prevDone = w.exercises.flatMap { it.sets }.mapNotNull { it.doneAt }.maxOrNull()
        val mark = w.markAt
        var start = if (mark != null && now - mark in MIN_SET_MS..MAX_SET_MS) mark else now - GUESS_SET_MS
        start = maxOf(start, prevDone?.plus(MIN_SET_MS) ?: w.startedAt, w.startedAt)
        start = minOf(start, now - 1_000)
        val updated = s.copy(done = true, startedAt = start, doneAt = now)
        val withSet = replaceSet(w, exIdx, setIdx, updated)
        return if (x.restSec > 0) {
            withSet.copy(rest = RestTimer(newId(), now, now + x.restSec * 1000L, restLabel), markAt = null)
        } else {
            withSet.copy(rest = null, markAt = now)
        }
    }

    fun uncomplete(w: Workout, exIdx: Int, setIdx: Int): Workout {
        val s = w.exercises.getOrNull(exIdx)?.sets?.getOrNull(setIdx) ?: return w
        return replaceSet(w, exIdx, setIdx, s.copy(done = false, startedAt = null, doneAt = null, hrAvg = null, hrMax = null))
    }

    /** The rest ran out. Only ends the rest it was asked about, so a newer rest is never cut short. */
    fun endRest(w: Workout, restId: String, at: Long): Workout =
        if (w.rest?.id == restId) w.copy(rest = null, markAt = at) else w

    fun skipRest(w: Workout, now: Long): Workout = if (w.rest == null) w else w.copy(rest = null, markAt = now)

    fun adjustRest(w: Workout, deltaSec: Int, now: Long): Workout {
        val r = w.rest ?: return w
        val ends = maxOf(r.endsAt + deltaSec * 1000L, now + 1_000)
        return w.copy(rest = r.copy(endsAt = ends))
    }

    fun updateSet(w: Workout, exIdx: Int, setIdx: Int, f: (WorkSet) -> WorkSet): Workout {
        val s = w.exercises.getOrNull(exIdx)?.sets?.getOrNull(setIdx) ?: return w
        return replaceSet(w, exIdx, setIdx, f(s))
    }

    fun addSet(w: Workout, exIdx: Int, newId: () -> String = { Ids.new() }): Workout {
        val x = w.exercises.getOrNull(exIdx) ?: return w
        val last = x.sets.lastOrNull()
        val s = WorkSet(
            id = newId(), weightKg = last?.weightKg, reps = last?.reps, seconds = last?.seconds, distanceKm = last?.distanceKm,
        )
        return replaceExercise(w, exIdx, x.copy(sets = x.sets + s))
    }

    fun removeSet(w: Workout, exIdx: Int, setIdx: Int): Workout {
        val x = w.exercises.getOrNull(exIdx) ?: return w
        if (setIdx !in x.sets.indices) return w
        return replaceExercise(w, exIdx, x.copy(sets = x.sets.filterIndexed { i, _ -> i != setIdx }))
    }

    fun setRest(w: Workout, exIdx: Int, restSec: Int): Workout {
        val x = w.exercises.getOrNull(exIdx) ?: return w
        return replaceExercise(w, exIdx, x.copy(restSec = restSec.coerceIn(0, 900)))
    }

    fun removeExercise(w: Workout, exIdx: Int): Workout =
        if (exIdx in w.exercises.indices) w.copy(exercises = w.exercises.filterIndexed { i, _ -> i != exIdx }) else w

    fun moveExercise(w: Workout, from: Int, to: Int): Workout {
        if (from !in w.exercises.indices || to !in w.exercises.indices || from == to) return w
        val list = w.exercises.toMutableList()
        val item = list.removeAt(from)
        list.add(to, item)
        return w.copy(exercises = list)
    }

    /** Ends the workout, keeping only sets that were done. Null when nothing was done. */
    fun finish(w: Workout, now: Long): Workout? {
        val kept = w.exercises.map { x -> x.copy(sets = x.sets.filter { it.done }) }.filter { it.sets.isNotEmpty() }
        if (kept.isEmpty()) return null
        val lastDone = kept.flatMap { it.sets }.mapNotNull { it.doneAt }.maxOrNull() ?: now
        // If the app was left open long after the last set, end the workout a few minutes after it.
        val end = if (now - lastDone > 30 * 60_000L) lastDone + 5 * 60_000L else now
        return w.copy(exercises = kept, endedAt = end, rest = null, markAt = null)
    }

    fun doneSets(w: Workout): Int = w.exercises.sumOf { x -> x.sets.count { it.done && it.kind != SetKind.WARMUP } }

    fun totalSets(w: Workout): Int = w.exercises.sumOf { it.sets.size }

    fun volumeKg(w: Workout): Double = w.exercises.sumOf { x ->
        x.sets.filter { it.done && it.kind != SetKind.WARMUP }.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) }
    }

    /** Turns a workout into a reusable routine. */
    fun toRoutine(w: Workout, name: String, newId: () -> String = { Ids.new() }): Routine = Routine(
        id = newId(),
        name = name,
        exercises = w.exercises.map { x ->
            val work = x.sets.count { it.kind != SetKind.WARMUP }.coerceAtLeast(1)
            PlannedExercise(x.exerciseId, work, x.repMin ?: 8, x.repMax ?: 12, x.restSec, x.note)
        },
    )

    private fun replaceSet(w: Workout, exIdx: Int, setIdx: Int, s: WorkSet): Workout {
        val x = w.exercises[exIdx]
        return replaceExercise(w, exIdx, x.copy(sets = x.sets.mapIndexed { i, old -> if (i == setIdx) s else old }))
    }

    private fun replaceExercise(w: Workout, exIdx: Int, x: WorkExercise): Workout =
        w.copy(exercises = w.exercises.mapIndexed { i, old -> if (i == exIdx) x else old })
}
