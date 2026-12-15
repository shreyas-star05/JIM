package com.shreyas.jim.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoreTest {

    private val zone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val t0 = LocalDate.of(2026, 12, 14).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ids(): () -> String {
        var n = 0
        return { "id" + (n++) }
    }

    private fun bench(vararg sets: Pair<Double, Int>, at: Long, id: String = "w$at"): Workout = Workout(
        id = id, name = "Chest", startedAt = at, endedAt = at + 3_600_000,
        exercises = listOf(
            WorkExercise("x$at", "bench_press", sets.mapIndexed { i, (kg, reps) ->
                WorkSet("s$at-$i", weightKg = kg, reps = reps, done = true, doneAt = at + (i + 1) * 120_000L)
            }),
        ),
    )

    // ---------- library and templates ----------

    @Test
    fun libraryIdsAreUniqueAndTemplatesUseRealExercises() {
        val idsList = Library.all.map { it.id }
        assertEquals(idsList.size, idsList.toSet().size)
        for (pack in Templates.packs) {
            for (r in pack.routines) for (p in r.exercises) {
                assertNotNull("${pack.id}/${r.name}: ${p.exerciseId}", Library.byId(p.exerciseId))
                assertTrue(p.repMin <= p.repMax)
            }
            for ((day, i) in pack.days) {
                assertTrue(day in 1..7)
                assertTrue(i in pack.routines.indices)
            }
        }
    }

    @Test
    fun firstRunSetsUpTheFiveDaySplitOnWeekdays() {
        val d = Templates.firstRun(AppData(), ids())
        assertTrue(d.setupDone)
        val names = (1..7).map { day -> d.routine(d.schedule[day])?.name }
        assertEquals(listOf("Chest", "Back", "Legs", "Shoulders", "Arms", null, null), names)
        assertEquals(d, Templates.firstRun(d, ids()))
    }

    // ---------- backup format ----------

    @Test
    fun backupRoundTripKeepsEverything() {
        val demo = Demo.data(t0, zone)
        val active = Session.start(demo, demo.routines.first(), t0, ids())
        val withActive = demo.copy(active = Session.complete(active, 0, 0, t0 + 60_000, "Rest", ids()))
        val back = Codec.decode(Codec.encode(withActive))
        assertEquals(withActive, back)
    }

    @Test
    fun backupRejectsOtherFiles() {
        try {
            Codec.decode("{\"hello\":1}")
            fail("should reject")
        } catch (e: Codec.BadBackup) {
            // expected
        }
        try {
            Codec.decode("not json")
            fail("should reject")
        } catch (e: Codec.BadBackup) {
            // expected
        }
    }

    @Test
    fun oldBackupWithMissingFieldsStillOpens() {
        val d = Codec.decode("{\"app\":\"JIM\",\"workouts\":[{\"id\":\"a\",\"startedAt\":5,\"endedAt\":9,\"exercises\":[]}]}")
        assertEquals(1, d.workouts.size)
        assertEquals(90, d.settings.defaultRestSec)
        assertTrue(d.setupDone)
    }

    // ---------- strength ----------

    @Test
    fun estimatedOneRepMax() {
        assertEquals(100.0, Strength.e1rm(100.0, 1), 1e-9)
        assertEquals(133.333, Strength.e1rm(100.0, 10), 0.001)
        assertEquals(0.0, Strength.e1rm(null, 5), 1e-9)
        assertEquals(0.0, Strength.e1rm(100.0, 0), 1e-9)
    }

    @Test
    fun suggestsMoreWeightWhenEverySetHitTheTop() {
        val e = Library.byId("bench_press")!!
        val last = listOf(60.0 to 12, 60.0 to 12, 60.0 to 12).map { (kg, r) -> WorkSet("a", weightKg = kg, reps = r, done = true) }
        val s = Strength.suggest(e, 8, 12, last)!!
        assertEquals(62.5, s.weightKg!!, 1e-9)
        assertEquals(8, s.reps)
    }

    @Test
    fun suggestsSameWeightWhenNotEverySetHitTheTop() {
        val e = Library.byId("bench_press")!!
        val last = listOf(60.0 to 11, 60.0 to 10, 60.0 to 9).map { (kg, r) -> WorkSet("a", weightKg = kg, reps = r, done = true) }
        val s = Strength.suggest(e, 8, 12, last)!!
        assertEquals(60.0, s.weightKg!!, 1e-9)
        assertEquals(12, s.reps)
    }

    @Test
    fun lowerBodyBarbellJumpsFiveKilos() {
        val e = Library.byId("squat")!!
        val last = List(3) { WorkSet("a", weightKg = 100.0, reps = 10, done = true) }
        assertEquals(105.0, Strength.suggest(e, 6, 10, last)!!.weightKg!!, 1e-9)
    }

    @Test
    fun bodyweightExercisesProgressByReps() {
        val e = Library.byId("pull_up")!!
        val last = listOf(8, 7, 6).map { WorkSet("a", reps = it, done = true) }
        assertEquals(9, Strength.suggest(e, 6, 10, last)!!.reps)
    }

    @Test
    fun warmupsAreIgnoredForSuggestions() {
        val e = Library.byId("bench_press")!!
        val last = listOf(
            WorkSet("w", kind = SetKind.WARMUP, weightKg = 40.0, reps = 12, done = true),
            WorkSet("a", weightKg = 60.0, reps = 12, done = true),
        )
        assertEquals(62.5, Strength.suggest(e, 8, 12, last)!!.weightKg!!, 1e-9)
    }

    @Test
    fun personalRecordsAreFoundInOrder() {
        val history = listOf(bench(60.0 to 10, at = t0 - 7 * 86_400_000L))
        val today = bench(62.5 to 8, 62.5 to 8, 60.0 to 12, at = t0, id = "today")
        val prs = Strength.prsInWorkout(history, today) { Library.byId(it) }
        val sets = today.exercises[0].sets
        assertEquals(listOf(Strength.PrType.WEIGHT), prs[sets[0].id])
        assertNull(prs[sets[1].id])
        assertEquals(listOf(Strength.PrType.E1RM), prs[sets[2].id])
    }

    @Test
    fun noRecordsOnTheFirstEverSession() {
        val today = bench(62.5 to 8, at = t0)
        assertTrue(Strength.prsInWorkout(emptyList(), today) { Library.byId(it) }.isEmpty())
    }

    @Test
    fun startingARoutineFillsInTheSuggestion() {
        var d = Templates.firstRun(AppData(), ids())
        d = d.copy(workouts = listOf(bench(60.0 to 12, 60.0 to 12, 60.0 to 12, 60.0 to 12, at = t0 - 86_400_000L)))
        val chest = d.routines.first { it.name == "Chest" }
        val w = Session.start(d, chest, t0, ids())
        val first = w.exercises.first()
        assertEquals("bench_press", first.exerciseId)
        assertEquals(4, first.sets.size)
        assertTrue(first.sets.all { it.weightKg == 62.5 && it.reps == 6 })
    }

    // ---------- session timing ----------

    @Test
    fun setTimesFollowTheRestTimer() {
        val d = Templates.firstRun(AppData(), ids())
        var w = Session.start(d, d.routines.first(), t0, ids())
        w = Session.complete(w, 0, 0, t0 + 60_000, "Rest", ids())
        val s0 = w.exercises[0].sets[0]
        assertEquals(t0, s0.startedAt)
        assertEquals(t0 + 60_000, s0.doneAt)
        val rest = w.rest!!
        assertEquals(t0 + 60_000 + 150_000, rest.endsAt)
        assertNull(w.markAt)

        w = Session.endRest(w, rest.id, rest.endsAt)
        assertNull(w.rest)
        w = Session.complete(w, 0, 1, rest.endsAt + 40_000, "Rest", ids())
        assertEquals(rest.endsAt, w.exercises[0].sets[1].startedAt)

        // A long pause: the set is assumed to have taken about 45 seconds.
        w = Session.skipRest(w, rest.endsAt + 60_000)
        val late = rest.endsAt + 60_000 + 15 * 60_000
        w = Session.complete(w, 0, 2, late, "Rest", ids())
        assertEquals(late - 45_000, w.exercises[0].sets[2].startedAt)
    }

    @Test
    fun endRestIgnoresAnOutdatedTimer() {
        val d = Templates.firstRun(AppData(), ids())
        var w = Session.start(d, d.routines.first(), t0, ids())
        w = Session.complete(w, 0, 0, t0 + 60_000, "Rest", ids())
        val same = Session.endRest(w, "not-this-one", t0 + 200_000)
        assertEquals(w, same)
    }

    @Test
    fun finishKeepsOnlyDoneSets() {
        val d = Templates.firstRun(AppData(), ids())
        var w = Session.start(d, d.routines.first(), t0, ids())
        assertNull(Session.finish(w, t0 + 60_000))
        w = Session.complete(w, 0, 0, t0 + 60_000, "Rest", ids())
        val f = Session.finish(w, t0 + 120_000)!!
        assertEquals(1, f.exercises.size)
        assertEquals(1, f.exercises[0].sets.size)
        assertEquals(t0 + 120_000, f.endedAt)
        assertNull(f.rest)
    }

    @Test
    fun finishingLongAfterTheLastSetEndsSoonAfterIt() {
        val d = Templates.firstRun(AppData(), ids())
        var w = Session.start(d, d.routines.first(), t0, ids())
        w = Session.complete(w, 0, 0, t0 + 60_000, "Rest", ids())
        val f = Session.finish(w, t0 + 5 * 3_600_000)!!
        assertEquals(t0 + 60_000 + 5 * 60_000, f.endedAt)
    }

    // ---------- heart rate ----------

    @Test
    fun heartRatePerSetUsesTheSetWindow() {
        val samples = (0..24).map { i ->
            val t = t0 + i * 5_000L
            HrSample(t, if (i in 2..10) 140 else 100)
        }
        val w = Workout(
            "w", "Chest", startedAt = t0, endedAt = t0 + 120_000,
            exercises = listOf(WorkExercise("x", "bench_press", listOf(
                WorkSet("s", weightKg = 60.0, reps = 8, done = true, startedAt = t0 + 10_000, doneAt = t0 + 50_000),
            ))),
        )
        val s = HeartRate.applyToSets(w, samples).exercises[0].sets[0]
        assertEquals(140, s.hrAvg)
        assertEquals(140, s.hrMax)
    }

    @Test
    fun sparseReadingsFallBackToNearbyOnes() {
        val samples = listOf(HrSample(t0, 100), HrSample(t0 + 70_000, 120))
        val w = Workout(
            "w", "Chest", startedAt = t0, endedAt = t0 + 120_000,
            exercises = listOf(WorkExercise("x", "bench_press", listOf(
                WorkSet("s", done = true, startedAt = t0 + 10_000, doneAt = t0 + 50_000),
            ))),
        )
        val s = HeartRate.applyToSets(w, samples).exercises[0].sets[0]
        assertEquals(110, s.hrAvg)
        assertEquals(120, s.hrMax)
    }

    @Test
    fun zonesAndSummary() {
        val samples = (0 until 60).map { HrSample(t0 + it * 10_000L, 150) }
        val w = Workout("w", "x", startedAt = t0, endedAt = t0 + 600_000, exercises = emptyList())
        val maxHr = HeartRate.maxHr(1996, 2026)!!
        assertEquals(190, maxHr)
        val h = HeartRate.summary(w, samples, maxHr, t0 + 700_000)!!
        assertEquals(150, h.avg)
        assertEquals(60, h.samples)
        assertEquals(listOf(0, 0, 590, 0, 0), h.zoneSec)
        assertNull(HeartRate.summary(w, emptyList(), maxHr, t0))
        assertTrue(HeartRate.summary(w, samples, null, t0)!!.zoneSec.isEmpty())
    }

    @Test
    fun overnightLowIgnoresASingleDropout() {
        val samples = (0 until 60).map { HrSample(t0 + it * 60_000L, if (it == 30) 40 else 56) }
        val low = HeartRate.lowestRollingAvg(samples)!!
        assertTrue("low was $low", low in 50..56)
        assertEquals(55, HeartRate.lowestRollingAvg((0 until 20).map { HrSample(t0 + it * 60_000L, 55) }))
    }

    @Test
    fun downsampleKeepsThePointCountDown() {
        val samples = (0 until 2000).map { HrSample(t0 + it * 1_000L, 100 + it % 20) }
        val pts = HeartRate.downsample(samples, 240)
        assertTrue(pts.size <= 240)
        assertTrue(pts.zipWithNext().all { (a, b) -> a.t < b.t })
    }

    // ---------- stats ----------

    @Test
    fun streakCountsFullWeeksAndAWeekInProgress() {
        val today = LocalDate.of(2026, 12, 16) // Wednesday
        fun at(d: LocalDate) = d.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val workouts = ArrayList<Workout>()
        for (weekBack in 1..3) {
            val monday = today.with(java.time.DayOfWeek.MONDAY).minusWeeks(weekBack.toLong())
            for (i in 0 until 4) workouts += bench(60.0 to 10, at = at(monday.plusDays(i.toLong())))
        }
        workouts += bench(60.0 to 10, at = at(today.minusDays(2)))
        assertEquals(3, Stats.streakWeeks(workouts, 4, today, zone))
        val more = workouts + listOf(1L, 0L).map { bench(60.0 to 10, at = at(today.minusDays(it)) + 60_000) } +
            bench(60.0 to 10, at = at(today) + 120_000)
        assertEquals(4, Stats.streakWeeks(more, 4, today, zone))
        val perWeek = Stats.workoutsPerWeek(workouts, 4, today, zone)
        assertEquals(listOf(4, 4, 4, 1), perWeek.map { it.second })
    }

    @Test
    fun setsPerMuscleCountHelpersAsHalf() {
        val d = AppData(workouts = listOf(bench(60.0 to 10, 60.0 to 10, 60.0 to 10, at = t0)))
        val m = Stats.setsPerMuscle(d, t0 - 1, t0 + 1)
        assertEquals(3.0, m[Muscle.CHEST]!!, 1e-9)
        assertEquals(1.5, m[Muscle.TRICEPS]!!, 1e-9)
        assertEquals(1.5, m[Muscle.SHOULDERS]!!, 1e-9)
    }

    @Test
    fun exerciseTrendIsOnePointPerSession() {
        val ws = listOf(bench(60.0 to 10, at = t0), bench(62.5 to 10, 50.0 to 5, at = t0 + 86_400_000L))
        val e = Library.byId("bench_press")!!
        val pts = Stats.exerciseTrend(ws, e)
        assertEquals(2, pts.size)
        assertEquals(Strength.e1rm(62.5, 10), pts[1].value, 1e-9)
    }

    @Test
    fun bodyChangeComparesWithTheReadingBeforeTheCutoff() {
        val day = 86_400_000L
        val body = listOf(
            BodyEntry("a", BodyKind.WEIGHT, t0 - 10 * day, 85.0),
            BodyEntry("b", BodyKind.WEIGHT, t0 - 6 * day, 84.0),
            BodyEntry("c", BodyKind.WEIGHT, t0, 83.2),
        )
        assertEquals(-1.8, Stats.change(body, BodyKind.WEIGHT, 7, t0)!!, 1e-9)
        assertEquals(83.2, Stats.latest(body, BodyKind.WEIGHT)!!.value, 1e-9)
        assertNull(Stats.change(body, BodyKind.BODY_FAT, 7, t0))
    }

    // ---------- small things ----------

    @Test
    fun plates() {
        assertEquals(listOf(25.0, 15.0), Plates.load(100.0, 20.0).perSide)
        val l = Plates.load(62.5, 20.0)
        assertEquals(listOf(20.0, 1.25), l.perSide)
        assertEquals(0.0, l.leftoverKg, 1e-9)
        assertTrue(Plates.load(15.0, 20.0).perSide.isEmpty())
    }

    @Test
    fun formatting() {
        assertEquals("62.5", Fmt.kg(62.5))
        assertEquals("60", Fmt.kg(60.0))
        assertEquals("1.25", Fmt.kg(1.25))
        assertEquals("1:05", Fmt.clock(65_000))
        assertEquals("1:02:05", Fmt.clock(3_725_000))
        assertEquals("1 h 05 min", Fmt.minutes(65 * 60_000L))
        assertEquals(62.5, Fmt.parseDouble("62,5")!!, 1e-9)
        assertNull(Fmt.parseDouble("abc"))
        assertEquals("12,345", Fmt.thousands(12345))
        assertEquals("7 h 5 m", Fmt.hoursMinutes(425))
    }

    @Test
    fun csvHasARowPerDoneSet() {
        val d = AppData(workouts = listOf(bench(60.0 to 10, 62.5 to 8, at = t0)))
        val lines = Csv.sets(d, zone).trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains("Barbell Bench Press"))
        assertTrue(lines[2].contains("62.5"))
    }

    @Test
    fun demoDataLooksReal() {
        val d = Demo.data(t0, zone)
        assertTrue(d.workouts.size >= 20)
        assertTrue(d.workouts.all { it.hr != null && it.endedAt != null })
        assertTrue(d.workouts.flatMap { w -> w.exercises.flatMap { it.sets } }.all { it.hrAvg != null })
        assertEquals(14, d.watch!!.steps.size)
        assertFalse(d.body.isEmpty())
        assertEquals(d, Demo.data(t0, zone))
    }
}
