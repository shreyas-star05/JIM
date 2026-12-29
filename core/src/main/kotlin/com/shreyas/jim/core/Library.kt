package com.shreyas.jim.core

import com.shreyas.jim.core.Equipment.BARBELL
import com.shreyas.jim.core.Equipment.BODYWEIGHT
import com.shreyas.jim.core.Equipment.CABLE
import com.shreyas.jim.core.Equipment.CARDIO_MACHINE
import com.shreyas.jim.core.Equipment.DUMBBELL
import com.shreyas.jim.core.Equipment.EZ_BAR
import com.shreyas.jim.core.Equipment.KETTLEBELL
import com.shreyas.jim.core.Equipment.MACHINE
import com.shreyas.jim.core.Equipment.OTHER
import com.shreyas.jim.core.Equipment.SMITH
import com.shreyas.jim.core.Muscle.BACK
import com.shreyas.jim.core.Muscle.BICEPS
import com.shreyas.jim.core.Muscle.CALVES
import com.shreyas.jim.core.Muscle.CARDIO
import com.shreyas.jim.core.Muscle.CHEST
import com.shreyas.jim.core.Muscle.CORE
import com.shreyas.jim.core.Muscle.FOREARMS
import com.shreyas.jim.core.Muscle.FULL_BODY
import com.shreyas.jim.core.Muscle.GLUTES
import com.shreyas.jim.core.Muscle.HAMSTRINGS
import com.shreyas.jim.core.Muscle.QUADS
import com.shreyas.jim.core.Muscle.SHOULDERS
import com.shreyas.jim.core.Muscle.TRAPS
import com.shreyas.jim.core.Muscle.TRICEPS

/** The built-in exercises: what a typical Indian commercial gym has. Their 3D demos are matched in tools/forms.py. */
object Library {

    private fun ex(
        id: String, name: String, primary: Muscle, equipment: Equipment,
        vararg secondary: Muscle, tracking: Tracking = Tracking.WEIGHT_REPS, stepKg: Double? = null,
    ) = Exercise(id, name, primary, secondary.toList(), equipment, tracking, custom = false, stepKg = stepKg)

    val all: List<Exercise> = listOf(
        // Chest
        ex("bench_press", "Barbell Bench Press", CHEST, BARBELL, TRICEPS, SHOULDERS),
        ex("incline_bench_press", "Incline Barbell Bench Press", CHEST, BARBELL, SHOULDERS, TRICEPS),
        ex("decline_bench_press", "Decline Barbell Bench Press", CHEST, BARBELL, TRICEPS),
        ex("db_bench_press", "Dumbbell Bench Press", CHEST, DUMBBELL, TRICEPS, SHOULDERS),
        ex("incline_db_press", "Incline Dumbbell Press", CHEST, DUMBBELL, SHOULDERS, TRICEPS),
        ex("db_fly", "Dumbbell Fly", CHEST, DUMBBELL),
        ex("incline_db_fly", "Incline Dumbbell Fly", CHEST, DUMBBELL, SHOULDERS),
        ex("smith_bench_press", "Smith Machine Bench Press", CHEST, SMITH, TRICEPS),
        ex("smith_incline_press", "Smith Machine Incline Press", CHEST, SMITH, SHOULDERS),
        ex("machine_chest_press", "Machine Chest Press", CHEST, MACHINE, TRICEPS),
        ex("pec_deck", "Pec Deck Fly", CHEST, MACHINE),
        ex("cable_crossover", "Cable Crossover", CHEST, CABLE),
        ex("low_cable_fly", "Low-to-High Cable Fly", CHEST, CABLE, SHOULDERS),
        ex("push_up", "Push-up", CHEST, BODYWEIGHT, TRICEPS, SHOULDERS, tracking = Tracking.REPS),
        ex("chest_dip", "Chest Dip", CHEST, BODYWEIGHT, TRICEPS, SHOULDERS, tracking = Tracking.REPS),

        // Back
        ex("deadlift", "Deadlift", BACK, BARBELL, GLUTES, HAMSTRINGS, TRAPS, stepKg = 5.0),
        ex("barbell_row", "Barbell Row", BACK, BARBELL, BICEPS),
        ex("pull_up", "Pull-up", BACK, BODYWEIGHT, BICEPS, tracking = Tracking.REPS),
        ex("chin_up", "Chin-up", BACK, BODYWEIGHT, BICEPS, tracking = Tracking.REPS),
        ex("lat_pulldown", "Lat Pulldown", BACK, CABLE, BICEPS),
        ex("close_grip_pulldown", "Close-grip Pulldown", BACK, CABLE, BICEPS),
        ex("seated_cable_row", "Seated Cable Row", BACK, CABLE, BICEPS),
        ex("db_row", "One-arm Dumbbell Row", BACK, DUMBBELL, BICEPS),
        ex("tbar_row", "T-bar Row", BACK, MACHINE, BICEPS),
        ex("machine_row", "Chest-supported Machine Row", BACK, MACHINE, BICEPS),
        ex("straight_arm_pulldown", "Straight-arm Pulldown", BACK, CABLE),
        ex("hyperextension", "Back Extension", BACK, BODYWEIGHT, GLUTES, HAMSTRINGS, tracking = Tracking.REPS),
        ex("rack_pull", "Rack Pull", BACK, BARBELL, TRAPS, GLUTES, stepKg = 5.0),

        // Shoulders
        ex("ohp", "Overhead Press", SHOULDERS, BARBELL, TRICEPS),
        ex("db_shoulder_press", "Seated Dumbbell Shoulder Press", SHOULDERS, DUMBBELL, TRICEPS),
        ex("smith_shoulder_press", "Smith Machine Shoulder Press", SHOULDERS, SMITH, TRICEPS),
        ex("machine_shoulder_press", "Machine Shoulder Press", SHOULDERS, MACHINE, TRICEPS),
        ex("arnold_press", "Arnold Press", SHOULDERS, DUMBBELL, TRICEPS),
        ex("lateral_raise", "Dumbbell Lateral Raise", SHOULDERS, DUMBBELL),
        ex("cable_lateral_raise", "Cable Lateral Raise", SHOULDERS, CABLE),
        ex("machine_lateral_raise", "Machine Lateral Raise", SHOULDERS, MACHINE),
        ex("front_raise", "Dumbbell Front Raise", SHOULDERS, DUMBBELL),
        ex("rear_delt_fly", "Rear Delt Fly", SHOULDERS, DUMBBELL, BACK),
        ex("reverse_pec_deck", "Reverse Pec Deck", SHOULDERS, MACHINE, BACK),
        ex("face_pull", "Face Pull", SHOULDERS, CABLE, TRAPS, BACK),
        ex("upright_row", "Upright Row", SHOULDERS, BARBELL, TRAPS),

        // Traps
        ex("barbell_shrug", "Barbell Shrug", TRAPS, BARBELL),
        ex("db_shrug", "Dumbbell Shrug", TRAPS, DUMBBELL),

        // Biceps
        ex("barbell_curl", "Barbell Curl", BICEPS, BARBELL, FOREARMS),
        ex("ez_curl", "EZ-bar Curl", BICEPS, EZ_BAR, FOREARMS),
        ex("db_curl", "Dumbbell Curl", BICEPS, DUMBBELL, FOREARMS),
        ex("hammer_curl", "Hammer Curl", BICEPS, DUMBBELL, FOREARMS),
        ex("incline_db_curl", "Incline Dumbbell Curl", BICEPS, DUMBBELL),
        ex("preacher_curl", "Preacher Curl", BICEPS, EZ_BAR),
        ex("machine_preacher_curl", "Machine Preacher Curl", BICEPS, MACHINE),
        ex("cable_curl", "Cable Curl", BICEPS, CABLE),
        ex("concentration_curl", "Concentration Curl", BICEPS, DUMBBELL),

        // Triceps
        ex("tricep_pushdown", "Triceps Pushdown", TRICEPS, CABLE),
        ex("rope_pushdown", "Rope Pushdown", TRICEPS, CABLE),
        ex("overhead_cable_extension", "Overhead Cable Extension", TRICEPS, CABLE),
        ex("skull_crusher", "Skull Crusher", TRICEPS, EZ_BAR),
        ex("close_grip_bench", "Close-grip Bench Press", TRICEPS, BARBELL, CHEST),
        ex("db_overhead_extension", "Overhead Dumbbell Extension", TRICEPS, DUMBBELL),
        ex("bench_dip", "Bench Dip", TRICEPS, BODYWEIGHT, tracking = Tracking.REPS),
        ex("machine_dip", "Machine Dip", TRICEPS, MACHINE, CHEST),
        ex("db_kickback", "Dumbbell Kickback", TRICEPS, DUMBBELL),

        // Forearms
        ex("wrist_curl", "Wrist Curl", FOREARMS, DUMBBELL),
        ex("reverse_curl", "Reverse Curl", FOREARMS, EZ_BAR, BICEPS),

        // Quads
        ex("squat", "Barbell Back Squat", QUADS, BARBELL, GLUTES, HAMSTRINGS),
        ex("front_squat", "Front Squat", QUADS, BARBELL, GLUTES),
        ex("smith_squat", "Smith Machine Squat", QUADS, SMITH, GLUTES),
        ex("hack_squat", "Hack Squat", QUADS, MACHINE, GLUTES),
        ex("leg_press", "Leg Press", QUADS, MACHINE, GLUTES, HAMSTRINGS),
        ex("leg_extension", "Leg Extension", QUADS, MACHINE),
        ex("goblet_squat", "Goblet Squat", QUADS, DUMBBELL, GLUTES),
        ex("bulgarian_split_squat", "Bulgarian Split Squat", QUADS, DUMBBELL, GLUTES),
        ex("walking_lunge", "Walking Lunge", QUADS, DUMBBELL, GLUTES),
        ex("step_up", "Dumbbell Step-up", QUADS, DUMBBELL, GLUTES),

        // Hamstrings
        ex("rdl", "Romanian Deadlift", HAMSTRINGS, BARBELL, GLUTES, BACK),
        ex("db_rdl", "Dumbbell Romanian Deadlift", HAMSTRINGS, DUMBBELL, GLUTES),
        ex("lying_leg_curl", "Lying Leg Curl", HAMSTRINGS, MACHINE),
        ex("seated_leg_curl", "Seated Leg Curl", HAMSTRINGS, MACHINE),
        ex("good_morning", "Good Morning", HAMSTRINGS, BARBELL, BACK, GLUTES),

        // Glutes
        ex("hip_thrust", "Barbell Hip Thrust", GLUTES, BARBELL, HAMSTRINGS),
        ex("hip_abduction", "Hip Abduction Machine", GLUTES, MACHINE),
        ex("cable_kickback", "Cable Glute Kickback", GLUTES, CABLE, HAMSTRINGS),
        ex("sumo_deadlift", "Sumo Deadlift", GLUTES, BARBELL, QUADS, BACK, HAMSTRINGS),

        // Calves
        ex("standing_calf_raise", "Standing Calf Raise", CALVES, MACHINE),
        ex("seated_calf_raise", "Seated Calf Raise", CALVES, MACHINE),
        ex("leg_press_calf_raise", "Calf Press on Leg Press", CALVES, MACHINE),

        // Core
        ex("plank", "Plank", CORE, BODYWEIGHT, tracking = Tracking.TIME),
        ex("side_plank", "Side Plank", CORE, BODYWEIGHT, tracking = Tracking.TIME),
        ex("crunch", "Crunch", CORE, BODYWEIGHT, tracking = Tracking.REPS),
        ex("cable_crunch", "Cable Crunch", CORE, CABLE),
        ex("hanging_leg_raise", "Hanging Leg Raise", CORE, BODYWEIGHT, tracking = Tracking.REPS),
        ex("lying_leg_raise", "Lying Leg Raise", CORE, BODYWEIGHT, tracking = Tracking.REPS),
        ex("russian_twist", "Russian Twist", CORE, BODYWEIGHT, tracking = Tracking.REPS),
        ex("ab_wheel", "Ab Wheel Rollout", CORE, OTHER, tracking = Tracking.REPS),

        // Full body
        ex("kettlebell_swing", "Kettlebell Swing", GLUTES, KETTLEBELL, HAMSTRINGS, BACK),
        ex("burpee", "Burpee", FULL_BODY, BODYWEIGHT, tracking = Tracking.REPS),

        // Cardio
        ex("treadmill", "Treadmill", CARDIO, CARDIO_MACHINE, tracking = Tracking.CARDIO),
        ex("stationary_bike", "Stationary Bike", CARDIO, CARDIO_MACHINE, tracking = Tracking.CARDIO),
        ex("elliptical", "Cross Trainer", CARDIO, CARDIO_MACHINE, tracking = Tracking.CARDIO),
        ex("stair_climber", "Stair Climber", CARDIO, CARDIO_MACHINE, tracking = Tracking.CARDIO),
        ex("rowing_machine", "Rowing Machine", CARDIO, CARDIO_MACHINE, BACK, tracking = Tracking.CARDIO),
        ex("skipping", "Skipping Rope", CARDIO, OTHER, tracking = Tracking.CARDIO),
    )

    private val index: Map<String, Exercise> = all.associateBy { it.id }

    fun byId(id: String): Exercise? = index[id]

    /** Search by words in the name, muscle or equipment. */
    fun search(list: List<Exercise>, query: String, muscle: Muscle? = null): List<Exercise> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        return list.filter { e ->
            (muscle == null || e.primary == muscle) &&
                words.all { w ->
                    e.name.lowercase().contains(w) || e.primary.label.lowercase().contains(w) ||
                        e.equipment.label.lowercase().contains(w)
                }
        }.sortedBy { it.name }
    }
}
