package com.shreyas.jim.core

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.random.Random

/**
 * Six weeks of believable sample data (workouts with watch heart rate, weigh-ins, sleep, steps).
 * Used by the emulator screenshots and by "Load sample data" in debug builds. Same seed, same data.
 */
object Demo {

    private val startKg = mapOf(
        "bench_press" to 50.0, "incline_db_press" to 16.0, "machine_chest_press" to 40.0, "pec_deck" to 35.0,
        "cable_crossover" to 12.5, "deadlift" to 80.0, "lat_pulldown" to 45.0, "barbell_row" to 40.0,
        "seated_cable_row" to 40.0, "straight_arm_pulldown" to 20.0, "squat" to 60.0, "leg_press" to 120.0,
        "rdl" to 50.0, "leg_extension" to 35.0, "lying_leg_curl" to 30.0, "standing_calf_raise" to 50.0,
        "ohp" to 30.0, "lateral_raise" to 7.5, "cable_lateral_raise" to 5.0, "reverse_pec_deck" to 30.0,
        "face_pull" to 20.0, "db_shrug" to 20.0, "barbell_curl" to 25.0, "skull_crusher" to 20.0,
        "hammer_curl" to 10.0, "rope_pushdown" to 20.0, "preacher_curl" to 20.0, "overhead_cable_extension" to 15.0,
    )

    fun data(now: Long, zone: ZoneId): AppData {
        var counter = 0
        val newId = { "demo" + (counter++) }
        val rnd = Random(7)
        val base = AppData(settings = Settings(birthYear = 1996, goalWeightKg = 78.0, weeklyGoal = 4))
        var d = Templates.install(base, Templates.bodyPartSplit, setSchedule = true, newId = newId).copy(setupDone = true)
        val today = Stats.date(now, zone)
        val maxHr = HeartRate.maxHr(1996, today.year)
        val sessions = HashMap<String, Int>()
        val workouts = ArrayList<Workout>()
        val watchWorkouts = ArrayList<WatchWorkout>()

        for (back in 42 downTo 1) {
            val day = today.minusDays(back.toLong())
            val rid = d.schedule[day.dayOfWeek.value] ?: continue
            if (rnd.nextInt(8) == 0) continue
            val routine = d.routine(rid) ?: continue
            val start = day.atTime(18, 30 + rnd.nextInt(20)).atZone(zone).toInstant().toEpochMilli()
            var t = start + 4 * 60_000L
            val windows = ArrayList<Triple<Long, Long, Int>>()
            val exercises = routine.exercises.mapNotNull { p ->
                val e = d.exercise(p.exerciseId) ?: return@mapNotNull null
                val n = (sessions[e.id] ?: 0) + 1
                sessions[e.id] = n
                val sets = (0 until p.sets).map {
                    val a = t
                    t += 30_000L + rnd.nextInt(30_000)
                    val b = t
                    t += p.restSec * 1000L + rnd.nextInt(25_000)
                    windows += Triple(a, b, 122 + rnd.nextInt(18) + if (e.lowerBody || e.id == "deadlift") 14 else 0)
                    val reps = p.repMin + rnd.nextInt(p.repMax - p.repMin + 1)
                    when (e.tracking) {
                        Tracking.WEIGHT_REPS -> WorkSet(
                            newId(), weightKg = (startKg[e.id] ?: 20.0) + Strength.step(e) * ((n - 1) / 2), reps = reps,
                            done = true, startedAt = a, doneAt = b,
                        )
                        Tracking.REPS -> WorkSet(newId(), reps = (p.repMin + n / 2).coerceAtMost(p.repMax), done = true, startedAt = a, doneAt = b)
                        Tracking.TIME -> WorkSet(newId(), seconds = 40 + n * 5, done = true, startedAt = a, doneAt = b)
                        Tracking.CARDIO -> WorkSet(newId(), seconds = 900, distanceKm = 2.0, done = true, startedAt = a, doneAt = b)
                    }
                }
                WorkExercise(newId(), e.id, sets, p.restSec, p.repMin, p.repMax)
            }
            val end = t
            val samples = heartRate(start, end, windows, rnd)
            var w = Workout(newId(), routine.name, routine.id, start, end, exercises)
            w = HeartRate.applyToSets(w, samples)
            w = w.copy(hr = HeartRate.summary(w, samples, maxHr, end), kcal = (end - start) / 60_000.0 * (6.2 + rnd.nextDouble()))
            if (back <= 10) {
                val ww = WatchWorkout(newId(), "Weight machines", start - 60_000, end + 60_000, w.kcal, w.hr?.avg, w.hr?.max)
                watchWorkouts += ww
                w = w.copy(watchSessionId = ww.id)
            }
            workouts += w
        }

        // Evening walks the watch recorded on its own.
        for (back in 20 downTo 1 step 2) {
            val day = today.minusDays(back.toLong())
            val start = day.atTime(7, 10 + rnd.nextInt(30)).atZone(zone).toInstant().toEpochMilli()
            val min = 28 + rnd.nextInt(14)
            watchWorkouts += WatchWorkout(
                newId(), "Walking", start, start + min * 60_000L, kcal = min * 4.4, avgHr = 96 + rnd.nextInt(10),
                maxHr = 112 + rnd.nextInt(10), distanceKm = min * 0.085,
            )
        }

        // Weigh-ins: about every other day, trending down; body fat weekly from the watch.
        val body = ArrayList<BodyEntry>()
        for (back in 42 downTo 0) {
            val day = today.minusDays(back.toLong())
            val at = day.atTime(7, 5).atZone(zone).toInstant().toEpochMilli()
            if (back % 2 == 0) {
                val kg = 85.4 - (42 - back) * 0.075 + (rnd.nextDouble() - 0.5) * 0.5
                body += BodyEntry(newId(), BodyKind.WEIGHT, at, round1(kg), if (back % 4 == 0) Source.WATCH else Source.MANUAL)
            }
            if (back % 7 == 0) {
                val fat = 23.4 - (42 - back) * 0.035 + (rnd.nextDouble() - 0.5) * 0.4
                body += BodyEntry(newId(), BodyKind.BODY_FAT, at + 60_000, round1(fat), Source.WATCH)
            }
        }

        val watch = WatchSnapshot(
            fetchedAt = now,
            steps = (13 downTo 0).map { back ->
                val day = today.minusDays(back.toLong())
                val gym = d.schedule.containsKey(day.dayOfWeek.value)
                DayValue(day.toEpochDay(), (if (back == 0) 4_200 else if (gym) 9_000 else 6_500) + rnd.nextInt(2_500).toDouble())
            },
            sleep = (13 downTo 0).map { back -> night(today.minusDays(back.toLong()), zone, rnd) },
            nightLowHr = (13 downTo 0).map { back -> DayValue(today.minusDays(back.toLong()).toEpochDay(), 54.0 + rnd.nextInt(6)) },
            spo2 = (13 downTo 0).map { back -> DayValue(today.minusDays(back.toLong()).toEpochDay(), 94.0 + rnd.nextInt(4)) },
            vo2max = DayValue(today.minusDays(5).toEpochDay(), 41.8),
            bmrKcal = DayValue(today.minusDays(2).toEpochDay(), 1785.0),
            heightM = 1.78,
            workouts = watchWorkouts.sortedByDescending { it.start },
        )

        d = d.copy(workouts = workouts.sortedByDescending { it.startedAt }, body = body, watch = watch)
        return d
    }

    private fun round1(v: Double) = Math.round(v * 10) / 10.0

    private fun heartRate(start: Long, end: Long, windows: List<Triple<Long, Long, Int>>, rnd: Random): List<HrSample> {
        val out = ArrayList<HrSample>()
        var t = start
        while (t <= end) {
            val inSet = windows.firstOrNull { t in it.first..it.second }
            val bpm = if (inSet != null) {
                inSet.third + rnd.nextInt(9) - 4
            } else {
                val prev = windows.lastOrNull { it.second < t }
                if (prev == null) 92 + rnd.nextInt(6)
                else {
                    val dt = (t - prev.second) / 1000.0
                    (98 + (prev.third - 98) * exp(-dt / 45.0)).toInt() + rnd.nextInt(5) - 2
                }
            }
            out += HrSample(t, bpm)
            t += 10_000
        }
        return out
    }

    private fun night(wake: LocalDate, zone: ZoneId, rnd: Random): SleepNight {
        val start = wake.minusDays(1).atTime(23, 15 + rnd.nextInt(40)).atZone(zone).toInstant().toEpochMilli()
        val total = 390 + rnd.nextInt(80)
        val end = start + (total + 20) * 60_000L
        val deep = total * (12 + rnd.nextInt(6)) / 100
        val rem = total * (18 + rnd.nextInt(6)) / 100
        val awake = 12 + rnd.nextInt(14)
        return SleepNight(wake.toEpochDay(), start, end, total, awake, total - deep - rem, deep, rem)
    }
}
