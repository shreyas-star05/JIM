package com.shreyas.jim.health

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import com.shreyas.jim.core.BodyKind
import com.shreyas.jim.core.DayValue
import com.shreyas.jim.core.HrSample
import com.shreyas.jim.core.SleepNight
import com.shreyas.jim.core.Stats
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

/**
 * Health Connect, where Samsung Health puts everything the Galaxy Watch measures.
 * Every read is allowed to fail on its own (a permission turned off, Health Connect busy):
 * the rest of the sync carries on.
 */
class Health(private val context: Context) {

    enum class Status { AVAILABLE, NEEDS_UPDATE, UNAVAILABLE }

    data class BodyReading(val healthId: String, val kind: BodyKind, val at: Long, val value: Double, val origin: String)

    data class SessionReading(val id: String, val type: Int, val title: String?, val start: Long, val end: Long, val origin: String)

    data class Totals(val kcal: Double?, val distanceKm: Double?)

    fun status(): Status = try {
        when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
            HealthConnectClient.SDK_AVAILABLE -> Status.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_UPDATE
            else -> Status.UNAVAILABLE
        }
    } catch (e: Exception) {
        Status.UNAVAILABLE
    }

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context, PROVIDER) }

    suspend fun granted(): Set<String> {
        if (status() != Status.AVAILABLE) return emptySet()
        return try {
            client.permissionController.getGrantedPermissions()
        } catch (e: Exception) {
            Log.w(TAG, "granted", e)
            emptySet()
        }
    }

    fun manageIntent(): Intent? = try {
        HealthConnectClient.getHealthConnectManageDataIntent(context, PROVIDER)
    } catch (e: Exception) {
        null
    }

    // ---------- reads ----------

    private suspend fun <T : Record> readAll(type: KClass<T>, from: Long, to: Long): List<T> {
        val out = ArrayList<T>()
        var token: String? = null
        var pages = 0
        do {
            val res = client.readRecords(
                ReadRecordsRequest(type, TimeRangeFilter.between(Instant.ofEpochMilli(from), Instant.ofEpochMilli(to)), pageToken = token),
            )
            out += res.records
            token = res.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < 40)
        return out
    }

    private suspend fun <T> safe(what: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: Exception) {
        Log.w(TAG, "$what failed: ${e.message}")
        null
    }

    suspend fun heartRate(from: Long, to: Long): List<HrSample> = safe("heart rate") {
        readAll(HeartRateRecord::class, from, to)
            .flatMap { r -> r.samples.map { HrSample(it.time.toEpochMilli(), it.beatsPerMinute.toInt()) } }
            .filter { it.t in from..to && it.bpm in 25..250 }
            .sortedBy { it.t }
    } ?: emptyList()

    suspend fun body(from: Long, to: Long): List<BodyReading> {
        val w = safe("weight") {
            readAll(WeightRecord::class, from, to).map {
                BodyReading(it.metadata.id, BodyKind.WEIGHT, it.time.toEpochMilli(), it.weight.inKilograms, it.metadata.dataOrigin.packageName)
            }
        } ?: emptyList()
        val f = safe("body fat") {
            readAll(BodyFatRecord::class, from, to).map {
                BodyReading(it.metadata.id, BodyKind.BODY_FAT, it.time.toEpochMilli(), it.percentage.value, it.metadata.dataOrigin.packageName)
            }
        } ?: emptyList()
        return w + f
    }

    suspend fun stepsPerDay(days: Int, zone: ZoneId): List<DayValue> = safe("steps") {
        val today = LocalDate.now(zone)
        val start = today.minusDays((days - 1).toLong()).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        val groups = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        val byDay = groups.associate { g -> g.startTime.toLocalDate().toEpochDay() to (g.result[StepsRecord.COUNT_TOTAL] ?: 0L).toDouble() }
        (days - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong()).toEpochDay()
            DayValue(d, byDay[d] ?: 0.0)
        }
    } ?: emptyList()

    suspend fun sleep(days: Int, zone: ZoneId, now: Long): List<SleepNight> = safe("sleep") {
        val recs = readAll(SleepSessionRecord::class, now - (days + 1) * DAY, now)
        recs.groupBy { Stats.date(it.endTime.toEpochMilli(), zone).toEpochDay() }.map { (day, list) ->
            var awake = 0
            var light = 0
            var deep = 0
            var rem = 0
            var asleep = 0
            for (r in list) {
                if (r.stages.isEmpty()) {
                    asleep += minutes(r.startTime, r.endTime)
                } else {
                    for (s in r.stages) {
                        val m = minutes(s.startTime, s.endTime)
                        when (s.stage) {
                            SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED, 7 -> awake += m
                            SleepSessionRecord.STAGE_TYPE_LIGHT -> light += m
                            SleepSessionRecord.STAGE_TYPE_DEEP -> deep += m
                            SleepSessionRecord.STAGE_TYPE_REM -> rem += m
                            else -> asleep += m
                        }
                    }
                }
            }
            SleepNight(
                day = day,
                start = list.minOf { it.startTime.toEpochMilli() },
                end = list.maxOf { it.endTime.toEpochMilli() },
                totalMin = light + deep + rem + asleep,
                awakeMin = awake, lightMin = light, deepMin = deep, remMin = rem,
            )
        }.filter { it.totalMin >= 60 }.sortedBy { it.day }.takeLast(days)
    } ?: emptyList()

    suspend fun spo2PerDay(days: Int, zone: ZoneId, now: Long): List<DayValue> = safe("oxygen") {
        readAll(OxygenSaturationRecord::class, now - days * DAY, now)
            .groupBy { Stats.date(it.time.toEpochMilli(), zone).toEpochDay() }
            .map { (d, list) -> DayValue(d, list.map { it.percentage.value }.average()) }
            .sortedBy { it.day }
    } ?: emptyList()

    suspend fun latestVo2Max(now: Long, zone: ZoneId): DayValue? = safe("vo2 max") {
        readAll(Vo2MaxRecord::class, now - 30 * DAY, now).maxByOrNull { it.time }?.let {
            DayValue(Stats.date(it.time.toEpochMilli(), zone).toEpochDay(), it.vo2MillilitersPerMinuteKilogram)
        }
    }

    suspend fun latestBmr(now: Long, zone: ZoneId): DayValue? = safe("bmr") {
        readAll(BasalMetabolicRateRecord::class, now - 30 * DAY, now).maxByOrNull { it.time }?.let {
            DayValue(Stats.date(it.time.toEpochMilli(), zone).toEpochDay(), it.basalMetabolicRate.inKilocaloriesPerDay)
        }
    }

    suspend fun latestHeight(now: Long): Double? = safe("height") {
        readAll(HeightRecord::class, now - 30 * DAY, now).maxByOrNull { it.time }?.height?.inMeters
    }

    suspend fun sessions(from: Long, to: Long): List<SessionReading> = safe("exercise sessions") {
        readAll(ExerciseSessionRecord::class, from, to).map {
            SessionReading(
                it.metadata.id, it.exerciseType, it.title, it.startTime.toEpochMilli(), it.endTime.toEpochMilli(),
                it.metadata.dataOrigin.packageName,
            )
        }
    } ?: emptyList()

    /** Calories and distance the watch recorded between two times. */
    suspend fun totals(from: Long, to: Long, wantDistance: Boolean): Totals {
        val range = TimeRangeFilter.between(Instant.ofEpochMilli(from), Instant.ofEpochMilli(to))
        val kcal = safe("calories") {
            val res = client.aggregate(AggregateRequest(metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL), timeRangeFilter = range))
            res[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
        }
        val km = if (!wantDistance) null else safe("distance") {
            val res = client.aggregate(AggregateRequest(metrics = setOf(DistanceRecord.DISTANCE_TOTAL), timeRangeFilter = range))
            res[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
        }
        return Totals(kcal?.takeIf { it > 0 }, km?.takeIf { it > 0.01 })
    }

    // ---------- writes ----------

    suspend fun writeWorkout(id: String, title: String, start: Long, end: Long): Boolean = safe("write workout") {
        val a = Instant.ofEpochMilli(start)
        val b = Instant.ofEpochMilli(end)
        val rules = ZoneId.systemDefault().rules
        client.insertRecords(
            listOf(
                ExerciseSessionRecord(
                    startTime = a,
                    startZoneOffset = rules.getOffset(a),
                    endTime = b,
                    endZoneOffset = rules.getOffset(b),
                    metadata = Metadata.manualEntry("jim-$id", 1L),
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                    title = title,
                    notes = null,
                ),
            ),
        )
        true
    } ?: false

    suspend fun writeWeight(id: String, at: Long, kg: Double): Boolean = safe("write weight") {
        val t = Instant.ofEpochMilli(at)
        client.insertRecords(
            listOf(
                WeightRecord(
                    time = t,
                    zoneOffset = ZoneId.systemDefault().rules.getOffset(t),
                    weight = Mass.kilograms(kg),
                    metadata = Metadata.manualEntry("jim-weight-$id", 1L),
                ),
            ),
        )
        true
    } ?: false

    val packageName: String get() = context.packageName

    companion object {
        private const val TAG = "JimHealth"
        private const val DAY = 86_400_000L
        const val PROVIDER = "com.google.android.apps.healthdata"

        val HEART_RATE = HealthPermission.getReadPermission(HeartRateRecord::class)
        val STEPS = HealthPermission.getReadPermission(StepsRecord::class)
        val SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val OXYGEN = HealthPermission.getReadPermission(OxygenSaturationRecord::class)
        val EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val CALORIES = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
        val DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)
        val VO2 = HealthPermission.getReadPermission(Vo2MaxRecord::class)
        val WEIGHT = HealthPermission.getReadPermission(WeightRecord::class)
        val BODY_FAT = HealthPermission.getReadPermission(BodyFatRecord::class)
        val BMR = HealthPermission.getReadPermission(BasalMetabolicRateRecord::class)
        val HEIGHT = HealthPermission.getReadPermission(HeightRecord::class)
        val WRITE_EXERCISE = HealthPermission.getWritePermission(ExerciseSessionRecord::class)
        val WRITE_WEIGHT = HealthPermission.getWritePermission(WeightRecord::class)

        val READ = setOf(HEART_RATE, STEPS, SLEEP, OXYGEN, EXERCISE, CALORIES, DISTANCE, VO2, WEIGHT, BODY_FAT, BMR, HEIGHT)
        val ALL = READ + setOf(WRITE_EXERCISE, WRITE_WEIGHT)

        fun typeName(type: Int): String = when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill run"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Stationary bike"
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weightlifting"
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Cross trainer"
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Pool swim"
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING -> "Stair climbing"
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing machine"
            ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
            else -> "Workout"
        }

        private fun minutes(a: Instant, b: Instant): Int = ((b.toEpochMilli() - a.toEpochMilli()) / 60_000L).toInt().coerceAtLeast(0)
    }
}
