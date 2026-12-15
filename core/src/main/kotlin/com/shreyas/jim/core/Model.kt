package com.shreyas.jim.core

enum class Muscle(val label: String) {
    CHEST("Chest"), BACK("Back"), SHOULDERS("Shoulders"), BICEPS("Biceps"), TRICEPS("Triceps"),
    FOREARMS("Forearms"), TRAPS("Traps"), CORE("Core"), QUADS("Quads"), HAMSTRINGS("Hamstrings"),
    GLUTES("Glutes"), CALVES("Calves"), FULL_BODY("Full body"), CARDIO("Cardio");

    companion object {
        fun of(name: String?): Muscle? = entries.firstOrNull { it.name == name }
    }
}

enum class Equipment(val label: String) {
    BARBELL("Barbell"), DUMBBELL("Dumbbell"), MACHINE("Machine"), CABLE("Cable"),
    SMITH("Smith machine"), EZ_BAR("EZ bar"), KETTLEBELL("Kettlebell"), BODYWEIGHT("Bodyweight"),
    BAND("Band"), CARDIO_MACHINE("Cardio machine"), OTHER("Other");

    companion object {
        fun of(name: String?): Equipment = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** What a set of this exercise records. */
enum class Tracking {
    /** kg x reps */
    WEIGHT_REPS,
    /** reps, with optional added kg (pull-ups, dips, push-ups) */
    REPS,
    /** seconds held (plank) */
    TIME,
    /** minutes and optional km (treadmill, bike) */
    CARDIO;

    companion object {
        fun of(name: String?): Tracking = entries.firstOrNull { it.name == name } ?: WEIGHT_REPS
    }
}

data class Exercise(
    val id: String,
    val name: String,
    val primary: Muscle,
    val secondary: List<Muscle> = emptyList(),
    val equipment: Equipment,
    val tracking: Tracking = Tracking.WEIGHT_REPS,
    val custom: Boolean = false,
    /** Override for the progression step in kg. */
    val stepKg: Double? = null,
) {
    val lowerBody: Boolean get() = primary in setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES)
}

/** One exercise inside a routine. For TIME exercises the rep range is seconds; for CARDIO, minutes. */
data class PlannedExercise(
    val exerciseId: String,
    val sets: Int = 3,
    val repMin: Int = 8,
    val repMax: Int = 12,
    val restSec: Int = 90,
    val note: String = "",
)

data class Routine(
    val id: String,
    val name: String,
    val exercises: List<PlannedExercise>,
    val note: String = "",
)

enum class SetKind(val short: String, val label: String) {
    NORMAL("", "Working set"), WARMUP("W", "Warm-up"), DROP("D", "Drop set"), FAILURE("F", "To failure");

    companion object {
        fun of(name: String?): SetKind = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

data class WorkSet(
    val id: String,
    val kind: SetKind = SetKind.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceKm: Double? = null,
    val rir: Int? = null,
    val done: Boolean = false,
    val startedAt: Long? = null,
    val doneAt: Long? = null,
    val hrAvg: Int? = null,
    val hrMax: Int? = null,
)

data class WorkExercise(
    val id: String,
    val exerciseId: String,
    val sets: List<WorkSet>,
    val restSec: Int = 90,
    val repMin: Int? = null,
    val repMax: Int? = null,
    val note: String = "",
)

data class HrPoint(val t: Long, val bpm: Int)

data class HrSummary(
    val avg: Int,
    val max: Int,
    val min: Int,
    val samples: Int,
    /** Seconds in zones 1..5 (50-60, 60-70, 70-80, 80-90, 90-100 % of max HR); empty without a birth year. */
    val zoneSec: List<Int>,
    /** Downsampled curve for the chart. */
    val series: List<HrPoint>,
    val fetchedAt: Long,
)

/** A running rest between sets. */
data class RestTimer(
    val id: String,
    val startedAt: Long,
    val endsAt: Long,
    val label: String,
)

data class Workout(
    val id: String,
    val name: String,
    val routineId: String? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
    val exercises: List<WorkExercise>,
    val note: String = "",
    val hr: HrSummary? = null,
    /** Calories the watch measured during the workout (Health Connect). */
    val kcal: Double? = null,
    /** A Galaxy Watch workout that overlapped this one, if any. */
    val watchSessionId: String? = null,
    val writtenToHealth: Boolean = false,
    /** Active workouts only: the rest timer, and when the current set is assumed to have begun. */
    val rest: RestTimer? = null,
    val markAt: Long? = null,
)

enum class BodyKind { WEIGHT, BODY_FAT }

enum class Source { MANUAL, WATCH }

data class BodyEntry(
    val id: String,
    val kind: BodyKind,
    val at: Long,
    val value: Double,
    val source: Source = Source.MANUAL,
    /** Health Connect record id, so a reading is never imported twice. */
    val healthId: String? = null,
)

data class DayValue(val day: Long, val value: Double)

data class SleepNight(
    /** Epoch day of the morning the sleep ended. */
    val day: Long,
    val start: Long,
    val end: Long,
    val totalMin: Int,
    val awakeMin: Int = 0,
    val lightMin: Int = 0,
    val deepMin: Int = 0,
    val remMin: Int = 0,
)

/** A workout recorded by the watch itself (walk, run, Samsung Health "Weights" session ...). */
data class WatchWorkout(
    val id: String,
    val title: String,
    val start: Long,
    val end: Long,
    val kcal: Double? = null,
    val avgHr: Int? = null,
    val maxHr: Int? = null,
    val distanceKm: Double? = null,
)

/** The latest data pulled from Health Connect, kept so the Watch tab opens instantly and offline. */
data class WatchSnapshot(
    val fetchedAt: Long,
    val steps: List<DayValue> = emptyList(),
    val sleep: List<SleepNight> = emptyList(),
    val nightLowHr: List<DayValue> = emptyList(),
    val spo2: List<DayValue> = emptyList(),
    val vo2max: DayValue? = null,
    val bmrKcal: DayValue? = null,
    val heightM: Double? = null,
    val workouts: List<WatchWorkout> = emptyList(),
)

data class Settings(
    val name: String = "",
    val defaultRestSec: Int = 90,
    val weeklyGoal: Int = 4,
    val birthYear: Int? = null,
    val goalWeightKg: Double? = null,
    val barKg: Double = 20.0,
    val healthHr: Boolean = true,
    val healthBody: Boolean = true,
    val healthDaily: Boolean = true,
    val healthWriteWorkouts: Boolean = false,
    val healthWriteWeight: Boolean = false,
    val keepScreenOn: Boolean = true,
)

data class AppData(
    val version: Int = Codec.VERSION,
    val customExercises: List<Exercise> = emptyList(),
    val routines: List<Routine> = emptyList(),
    /** ISO day of week (1 = Monday .. 7 = Sunday) -> routine id. */
    val schedule: Map<Int, String> = emptyMap(),
    /** Finished workouts, newest first. */
    val workouts: List<Workout> = emptyList(),
    val active: Workout? = null,
    val body: List<BodyEntry> = emptyList(),
    val watch: WatchSnapshot? = null,
    val settings: Settings = Settings(),
    val setupDone: Boolean = false,
) {
    fun exercise(id: String): Exercise? = customExercises.firstOrNull { it.id == id } ?: Library.byId(id)
    fun routine(id: String?): Routine? = id?.let { rid -> routines.firstOrNull { it.id == rid } }
    fun allExercises(): List<Exercise> = Library.all + customExercises
}

/** Heart-rate reading from Health Connect. */
data class HrSample(val t: Long, val bpm: Int)
