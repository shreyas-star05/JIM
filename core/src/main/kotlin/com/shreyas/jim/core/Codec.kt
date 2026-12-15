package com.shreyas.jim.core

/**
 * JIM's save file and backup format. Every field has a default when reading, so older
 * backups always open in newer versions.
 */
object Codec {
    const val VERSION = 1
    const val APP = "JIM"

    class BadBackup(message: String) : Exception(message)

    fun encode(d: AppData): String = Json.write(appData(d))

    fun decode(text: String): AppData {
        val root = try {
            Json.parse(text)
        } catch (e: Json.ParseException) {
            throw BadBackup("This file isn't valid JSON (${e.message}).")
        }
        @Suppress("UNCHECKED_CAST")
        val map = root as? Map<String, Any?> ?: throw BadBackup("This file isn't a JIM backup.")
        val o = JsonObj(map)
        if (o.str("app") != APP) throw BadBackup("This file isn't a JIM backup.")
        return appData(o)
    }

    // ---------- writing ----------

    private fun appData(d: AppData): Map<String, Any?> = linkedMapOf(
        "app" to APP,
        "version" to VERSION,
        "settings" to settings(d.settings),
        "setupDone" to d.setupDone,
        "customExercises" to d.customExercises.map(::exercise),
        "routines" to d.routines.map(::routine),
        "schedule" to d.schedule.entries.sortedBy { it.key }.associate { (k, v) -> k.toString() to v },
        "workouts" to d.workouts.map(::workout),
        "active" to d.active?.let(::workout),
        "body" to d.body.map(::body),
        "watch" to d.watch?.let(::watch),
    )

    private fun settings(s: Settings): Map<String, Any?> = linkedMapOf(
        "name" to s.name,
        "defaultRestSec" to s.defaultRestSec,
        "weeklyGoal" to s.weeklyGoal,
        "birthYear" to s.birthYear,
        "goalWeightKg" to s.goalWeightKg,
        "barKg" to s.barKg,
        "healthHr" to s.healthHr,
        "healthBody" to s.healthBody,
        "healthDaily" to s.healthDaily,
        "healthWriteWorkouts" to s.healthWriteWorkouts,
        "healthWriteWeight" to s.healthWriteWeight,
        "keepScreenOn" to s.keepScreenOn,
    )

    private fun exercise(e: Exercise): Map<String, Any?> = linkedMapOf(
        "id" to e.id,
        "name" to e.name,
        "primary" to e.primary.name,
        "secondary" to e.secondary.map { it.name },
        "equipment" to e.equipment.name,
        "tracking" to e.tracking.name,
        "stepKg" to e.stepKg,
    )

    private fun routine(r: Routine): Map<String, Any?> = linkedMapOf(
        "id" to r.id,
        "name" to r.name,
        "note" to r.note,
        "exercises" to r.exercises.map { p ->
            linkedMapOf<String, Any?>(
                "exerciseId" to p.exerciseId, "sets" to p.sets, "repMin" to p.repMin, "repMax" to p.repMax,
                "restSec" to p.restSec, "note" to p.note,
            )
        },
    )

    private fun workout(w: Workout): Map<String, Any?> = linkedMapOf(
        "id" to w.id,
        "name" to w.name,
        "routineId" to w.routineId,
        "startedAt" to w.startedAt,
        "endedAt" to w.endedAt,
        "note" to w.note,
        "kcal" to w.kcal,
        "watchSessionId" to w.watchSessionId,
        "writtenToHealth" to w.writtenToHealth,
        "markAt" to w.markAt,
        "rest" to w.rest?.let { linkedMapOf<String, Any?>("id" to it.id, "startedAt" to it.startedAt, "endsAt" to it.endsAt, "label" to it.label) },
        "hr" to w.hr?.let(::hr),
        "exercises" to w.exercises.map { x ->
            linkedMapOf<String, Any?>(
                "id" to x.id, "exerciseId" to x.exerciseId, "restSec" to x.restSec, "repMin" to x.repMin,
                "repMax" to x.repMax, "note" to x.note, "sets" to x.sets.map(::set),
            )
        },
    )

    private fun set(s: WorkSet): Map<String, Any?> = linkedMapOf(
        "id" to s.id,
        "kind" to s.kind.name,
        "weightKg" to s.weightKg,
        "reps" to s.reps,
        "seconds" to s.seconds,
        "distanceKm" to s.distanceKm,
        "rir" to s.rir,
        "done" to s.done,
        "startedAt" to s.startedAt,
        "doneAt" to s.doneAt,
        "hrAvg" to s.hrAvg,
        "hrMax" to s.hrMax,
    )

    private fun hr(h: HrSummary): Map<String, Any?> = linkedMapOf(
        "avg" to h.avg, "max" to h.max, "min" to h.min, "samples" to h.samples, "zoneSec" to h.zoneSec,
        "fetchedAt" to h.fetchedAt,
        // Compact: [t0, bpm0, t1, bpm1, ...]
        "series" to h.series.flatMap { listOf(it.t, it.bpm.toLong()) },
    )

    private fun body(b: BodyEntry): Map<String, Any?> = linkedMapOf(
        "id" to b.id, "kind" to b.kind.name, "at" to b.at, "value" to b.value, "source" to b.source.name,
        "healthId" to b.healthId,
    )

    private fun watch(w: WatchSnapshot): Map<String, Any?> = linkedMapOf(
        "fetchedAt" to w.fetchedAt,
        "steps" to w.steps.map(::dayValue),
        "sleep" to w.sleep.map { n ->
            linkedMapOf<String, Any?>(
                "day" to n.day, "start" to n.start, "end" to n.end, "totalMin" to n.totalMin, "awakeMin" to n.awakeMin,
                "lightMin" to n.lightMin, "deepMin" to n.deepMin, "remMin" to n.remMin,
            )
        },
        "nightLowHr" to w.nightLowHr.map(::dayValue),
        "spo2" to w.spo2.map(::dayValue),
        "vo2max" to w.vo2max?.let(::dayValue),
        "bmrKcal" to w.bmrKcal?.let(::dayValue),
        "heightM" to w.heightM,
        "workouts" to w.workouts.map { x ->
            linkedMapOf<String, Any?>(
                "id" to x.id, "title" to x.title, "start" to x.start, "end" to x.end, "kcal" to x.kcal,
                "avgHr" to x.avgHr, "maxHr" to x.maxHr, "distanceKm" to x.distanceKm,
            )
        },
    )

    private fun dayValue(v: DayValue): Map<String, Any?> = linkedMapOf("day" to v.day, "value" to v.value)

    // ---------- reading ----------

    private fun appData(o: JsonObj): AppData = AppData(
        version = o.int("version", VERSION),
        settings = o.objOrNull("settings")?.let(::settings) ?: Settings(),
        setupDone = o.bool("setupDone", true),
        customExercises = o.objs("customExercises").map(::exercise),
        routines = o.objs("routines").map(::routine),
        schedule = (o.objOrNull("schedule")?.map ?: emptyMap()).mapNotNull { (k, v) ->
            val day = k.toIntOrNull()
            if (day != null && day in 1..7 && v is String) day to v else null
        }.toMap(),
        workouts = o.objs("workouts").map(::workout).sortedByDescending { it.startedAt },
        active = o.objOrNull("active")?.let(::workout),
        body = o.objs("body").map(::body).sortedBy { it.at },
        watch = o.objOrNull("watch")?.let(::watch),
    )

    private fun settings(o: JsonObj): Settings {
        val d = Settings()
        return Settings(
            name = o.str("name", d.name),
            defaultRestSec = o.int("defaultRestSec", d.defaultRestSec),
            weeklyGoal = o.int("weeklyGoal", d.weeklyGoal),
            birthYear = o.intOrNull("birthYear"),
            goalWeightKg = o.doubleOrNull("goalWeightKg"),
            barKg = o.double("barKg", d.barKg),
            healthHr = o.bool("healthHr", d.healthHr),
            healthBody = o.bool("healthBody", d.healthBody),
            healthDaily = o.bool("healthDaily", d.healthDaily),
            healthWriteWorkouts = o.bool("healthWriteWorkouts", d.healthWriteWorkouts),
            healthWriteWeight = o.bool("healthWriteWeight", d.healthWriteWeight),
            keepScreenOn = o.bool("keepScreenOn", d.keepScreenOn),
        )
    }

    private fun exercise(o: JsonObj) = Exercise(
        id = o.str("id"),
        name = o.str("name", "Exercise"),
        primary = Muscle.of(o.strOrNull("primary")) ?: Muscle.FULL_BODY,
        secondary = o.strs("secondary").mapNotNull { Muscle.of(it) },
        equipment = Equipment.of(o.strOrNull("equipment")),
        tracking = Tracking.of(o.strOrNull("tracking")),
        custom = true,
        stepKg = o.doubleOrNull("stepKg"),
    )

    private fun routine(o: JsonObj) = Routine(
        id = o.str("id"),
        name = o.str("name", "Routine"),
        note = o.str("note"),
        exercises = o.objs("exercises").map { p ->
            PlannedExercise(
                exerciseId = p.str("exerciseId"), sets = p.int("sets", 3), repMin = p.int("repMin", 8),
                repMax = p.int("repMax", 12), restSec = p.int("restSec", 90), note = p.str("note"),
            )
        },
    )

    private fun workout(o: JsonObj) = Workout(
        id = o.str("id"),
        name = o.str("name", "Workout"),
        routineId = o.strOrNull("routineId"),
        startedAt = o.long("startedAt"),
        endedAt = o.longOrNull("endedAt"),
        note = o.str("note"),
        kcal = o.doubleOrNull("kcal"),
        watchSessionId = o.strOrNull("watchSessionId"),
        writtenToHealth = o.bool("writtenToHealth"),
        markAt = o.longOrNull("markAt"),
        rest = o.objOrNull("rest")?.let { RestTimer(it.str("id"), it.long("startedAt"), it.long("endsAt"), it.str("label")) },
        hr = o.objOrNull("hr")?.let(::hr),
        exercises = o.objs("exercises").map { x ->
            WorkExercise(
                id = x.str("id"), exerciseId = x.str("exerciseId"), restSec = x.int("restSec", 90),
                repMin = x.intOrNull("repMin"), repMax = x.intOrNull("repMax"), note = x.str("note"),
                sets = x.objs("sets").map(::set),
            )
        },
    )

    private fun set(o: JsonObj) = WorkSet(
        id = o.str("id"),
        kind = SetKind.of(o.strOrNull("kind")),
        weightKg = o.doubleOrNull("weightKg"),
        reps = o.intOrNull("reps"),
        seconds = o.intOrNull("seconds"),
        distanceKm = o.doubleOrNull("distanceKm"),
        rir = o.intOrNull("rir"),
        done = o.bool("done"),
        startedAt = o.longOrNull("startedAt"),
        doneAt = o.longOrNull("doneAt"),
        hrAvg = o.intOrNull("hrAvg"),
        hrMax = o.intOrNull("hrMax"),
    )

    private fun hr(o: JsonObj): HrSummary {
        val flat = o.longs("series")
        val series = (0 until flat.size / 2).map { HrPoint(flat[2 * it], flat[2 * it + 1].toInt()) }
        return HrSummary(
            avg = o.int("avg"), max = o.int("max"), min = o.int("min"), samples = o.int("samples"),
            zoneSec = o.longs("zoneSec").map { it.toInt() }, series = series, fetchedAt = o.long("fetchedAt"),
        )
    }

    private fun body(o: JsonObj) = BodyEntry(
        id = o.str("id"),
        kind = if (o.str("kind") == BodyKind.BODY_FAT.name) BodyKind.BODY_FAT else BodyKind.WEIGHT,
        at = o.long("at"),
        value = o.double("value"),
        source = if (o.str("source") == Source.WATCH.name) Source.WATCH else Source.MANUAL,
        healthId = o.strOrNull("healthId"),
    )

    private fun watch(o: JsonObj) = WatchSnapshot(
        fetchedAt = o.long("fetchedAt"),
        steps = o.objs("steps").map(::dayValue),
        sleep = o.objs("sleep").map { n ->
            SleepNight(
                day = n.long("day"), start = n.long("start"), end = n.long("end"), totalMin = n.int("totalMin"),
                awakeMin = n.int("awakeMin"), lightMin = n.int("lightMin"), deepMin = n.int("deepMin"), remMin = n.int("remMin"),
            )
        },
        nightLowHr = o.objs("nightLowHr").map(::dayValue),
        spo2 = o.objs("spo2").map(::dayValue),
        vo2max = o.objOrNull("vo2max")?.let(::dayValue),
        bmrKcal = o.objOrNull("bmrKcal")?.let(::dayValue),
        heightM = o.doubleOrNull("heightM"),
        workouts = o.objs("workouts").map { x ->
            WatchWorkout(
                id = x.str("id"), title = x.str("title", "Workout"), start = x.long("start"), end = x.long("end"),
                kcal = x.doubleOrNull("kcal"), avgHr = x.intOrNull("avgHr"), maxHr = x.intOrNull("maxHr"),
                distanceKm = x.doubleOrNull("distanceKm"),
            )
        },
    )

    private fun dayValue(o: JsonObj) = DayValue(o.long("day"), o.double("value"))
}
