package com.shreyas.jim.core

import java.util.UUID

object Ids {
    fun new(): String = UUID.randomUUID().toString().replace("-", "").take(12)
}

/** A ready-made split: routines plus the weekdays they fall on (1 = Monday). */
data class Pack(
    val id: String,
    val name: String,
    val blurb: String,
    val routines: List<Routine>,
    /** ISO day of week -> index into [routines]. */
    val days: Map<Int, Int>,
)

object Templates {

    private fun p(id: String, sets: Int, min: Int, max: Int, rest: Int) = PlannedExercise(id, sets, min, max, rest)

    private fun r(name: String, vararg ex: PlannedExercise) = Routine(id = "tpl", name = name, exercises = ex.toList())

    val bodyPartSplit = Pack(
        id = "split5",
        name = "5-day body-part split",
        blurb = "Chest, back, legs, shoulders, arms. Mon to Fri, weekends off.",
        routines = listOf(
            r(
                "Chest",
                p("bench_press", 4, 6, 10, 150),
                p("incline_db_press", 3, 8, 12, 120),
                p("machine_chest_press", 3, 10, 12, 90),
                p("pec_deck", 3, 12, 15, 60),
                p("cable_crossover", 3, 12, 15, 60),
                p("chest_dip", 2, 8, 12, 90),
            ),
            r(
                "Back",
                p("deadlift", 3, 5, 8, 180),
                p("lat_pulldown", 4, 8, 12, 90),
                p("barbell_row", 3, 8, 10, 120),
                p("seated_cable_row", 3, 10, 12, 90),
                p("straight_arm_pulldown", 3, 12, 15, 60),
                p("hyperextension", 2, 12, 15, 60),
            ),
            r(
                "Legs",
                p("squat", 4, 6, 10, 180),
                p("leg_press", 3, 10, 12, 120),
                p("rdl", 3, 8, 10, 120),
                p("leg_extension", 3, 12, 15, 60),
                p("lying_leg_curl", 3, 10, 12, 60),
                p("standing_calf_raise", 4, 12, 15, 60),
            ),
            r(
                "Shoulders",
                p("ohp", 4, 6, 10, 150),
                p("lateral_raise", 4, 12, 15, 60),
                p("cable_lateral_raise", 2, 12, 15, 45),
                p("reverse_pec_deck", 3, 12, 15, 60),
                p("face_pull", 3, 12, 15, 60),
                p("db_shrug", 3, 10, 15, 60),
            ),
            r(
                "Arms",
                p("barbell_curl", 3, 8, 12, 60),
                p("skull_crusher", 3, 8, 12, 60),
                p("hammer_curl", 3, 10, 12, 60),
                p("rope_pushdown", 3, 10, 15, 60),
                p("preacher_curl", 3, 10, 12, 60),
                p("overhead_cable_extension", 3, 10, 15, 60),
                p("hanging_leg_raise", 3, 10, 15, 60),
            ),
        ),
        days = mapOf(1 to 0, 2 to 1, 3 to 2, 4 to 3, 5 to 4),
    )

    val pushPullLegs = Pack(
        id = "ppl",
        name = "Push / Pull / Legs",
        blurb = "Each muscle twice a week. Mon to Sat, Sunday off.",
        routines = listOf(
            r(
                "Push",
                p("bench_press", 4, 6, 10, 150),
                p("incline_db_press", 3, 8, 12, 120),
                p("db_shoulder_press", 3, 8, 12, 120),
                p("lateral_raise", 3, 12, 15, 60),
                p("tricep_pushdown", 3, 10, 15, 60),
                p("overhead_cable_extension", 3, 10, 15, 60),
            ),
            r(
                "Pull",
                p("lat_pulldown", 4, 8, 12, 90),
                p("barbell_row", 3, 6, 10, 120),
                p("seated_cable_row", 3, 10, 12, 90),
                p("face_pull", 3, 12, 15, 60),
                p("barbell_curl", 3, 8, 12, 60),
                p("hammer_curl", 3, 10, 12, 60),
            ),
            r(
                "Legs",
                p("squat", 4, 6, 10, 180),
                p("rdl", 3, 8, 10, 150),
                p("leg_press", 3, 10, 15, 120),
                p("lying_leg_curl", 3, 10, 15, 90),
                p("leg_extension", 3, 12, 15, 60),
                p("standing_calf_raise", 4, 10, 15, 60),
            ),
        ),
        days = mapOf(1 to 0, 2 to 1, 3 to 2, 4 to 0, 5 to 1, 6 to 2),
    )

    val upperLower = Pack(
        id = "ul",
        name = "Upper / Lower",
        blurb = "Four days: Mon and Thu upper, Tue and Fri lower.",
        routines = listOf(
            r(
                "Upper",
                p("bench_press", 4, 6, 8, 150),
                p("barbell_row", 4, 6, 10, 120),
                p("ohp", 3, 6, 10, 120),
                p("lat_pulldown", 3, 8, 12, 90),
                p("db_curl", 2, 10, 12, 60),
                p("tricep_pushdown", 2, 10, 12, 60),
            ),
            r(
                "Lower",
                p("squat", 4, 5, 8, 180),
                p("rdl", 3, 8, 10, 150),
                p("leg_press", 3, 10, 12, 120),
                p("lying_leg_curl", 3, 10, 12, 90),
                p("standing_calf_raise", 4, 10, 15, 60),
                p("hanging_leg_raise", 3, 10, 15, 60),
            ),
        ),
        days = mapOf(1 to 0, 2 to 1, 4 to 0, 5 to 1),
    )

    val fullBody = Pack(
        id = "fb",
        name = "Full body",
        blurb = "Three days: Mon A, Wed B, Fri A.",
        routines = listOf(
            r(
                "Full Body A",
                p("squat", 3, 6, 10, 150),
                p("bench_press", 3, 6, 10, 150),
                p("barbell_row", 3, 8, 10, 120),
                p("lateral_raise", 2, 12, 15, 60),
                p("cable_crunch", 3, 12, 15, 60),
            ),
            r(
                "Full Body B",
                p("deadlift", 3, 5, 6, 180),
                p("ohp", 3, 6, 10, 120),
                p("lat_pulldown", 3, 8, 12, 90),
                p("leg_press", 3, 10, 12, 120),
                p("db_curl", 2, 10, 12, 60),
                p("tricep_pushdown", 2, 10, 12, 60),
            ),
        ),
        days = mapOf(1 to 0, 3 to 1, 5 to 0),
    )

    val packs: List<Pack> = listOf(bodyPartSplit, pushPullLegs, upperLower, fullBody)

    /**
     * Adds the pack's routines with fresh ids. With [setSchedule], its weekdays replace the schedule
     * (days the pack leaves free become rest days).
     */
    fun install(data: AppData, pack: Pack, setSchedule: Boolean, newId: () -> String = { Ids.new() }): AppData {
        val made = pack.routines.map { it.copy(id = newId()) }
        val schedule = if (setSchedule) pack.days.mapValues { (_, i) -> made[i].id } else data.schedule
        return data.copy(routines = data.routines + made, schedule = schedule)
    }

    /** First launch: the 5-day split on Mon-Fri, so the app is ready to train with. */
    fun firstRun(data: AppData, newId: () -> String = { Ids.new() }): AppData =
        if (data.setupDone) data
        else install(data, bodyPartSplit, setSchedule = true, newId = newId).copy(setupDone = true)
}
