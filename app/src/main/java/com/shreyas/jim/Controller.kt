package com.shreyas.jim

import android.app.Application
import android.net.Uri
import android.util.Log
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.BodyEntry
import com.shreyas.jim.core.BodyKind
import com.shreyas.jim.core.Codec
import com.shreyas.jim.core.Csv
import com.shreyas.jim.core.Equipment
import com.shreyas.jim.core.Exercise
import com.shreyas.jim.core.HeartRate
import com.shreyas.jim.core.Ids
import com.shreyas.jim.core.Muscle
import com.shreyas.jim.core.Pack
import com.shreyas.jim.core.Routine
import com.shreyas.jim.core.Session
import com.shreyas.jim.core.Settings
import com.shreyas.jim.core.Source
import com.shreyas.jim.core.Templates
import com.shreyas.jim.core.Tracking
import com.shreyas.jim.core.WatchSnapshot
import com.shreyas.jim.core.WatchWorkout
import com.shreyas.jim.core.WorkSet
import com.shreyas.jim.core.Workout
import com.shreyas.jim.data.Store
import com.shreyas.jim.health.Health
import com.shreyas.jim.service.WorkoutService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Everything the screens can ask for. Changes go through the Store; watch data comes from Health. */
class Controller(private val app: Application, val store: Store, val health: Health) {

    data class HealthState(val status: Health.Status, val granted: Set<String>, val checked: Boolean) {
        val connected: Boolean get() = status == Health.Status.AVAILABLE && granted.isNotEmpty()
        fun has(p: String) = p in granted
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _health = MutableStateFlow(HealthState(Health.Status.UNAVAILABLE, emptySet(), checked = false))
    val healthState: StateFlow<HealthState> = _health

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    private var lastSync = 0L

    private val zone: ZoneId get() = ZoneId.systemDefault()
    fun now(): Long = System.currentTimeMillis()

    fun say(text: String) {
        _messages.tryEmit(text)
    }

    fun onResume() {
        scope.launch {
            refreshHealthState()
            syncWatch(force = false)
        }
        if (store.value.active != null) WorkoutService.ensureRunning(app)
    }

    // ---------------- workouts ----------------

    fun startWorkout(routineId: String?) {
        store.update { d -> if (d.active != null) d else d.copy(active = Session.start(d, d.routine(routineId), now())) }
        WorkoutService.ensureRunning(app)
    }

    private fun active(f: (AppData, Workout) -> Workout) {
        store.update { d -> d.active?.let { w -> d.copy(active = f(d, w)) } ?: d }
    }

    fun completeSet(exIdx: Int, setIdx: Int) {
        active { d, w -> Session.complete(w, exIdx, setIdx, now(), nextUp(d, w, exIdx, setIdx)) }
        WorkoutService.ensureRunning(app)
    }

    fun undoSet(exIdx: Int, setIdx: Int) = active { _, w -> Session.uncomplete(w, exIdx, setIdx) }

    fun editSet(exIdx: Int, setIdx: Int, f: (WorkSet) -> WorkSet) = active { _, w -> Session.updateSet(w, exIdx, setIdx, f) }

    fun addSet(exIdx: Int) = active { _, w -> Session.addSet(w, exIdx) }

    fun removeSet(exIdx: Int, setIdx: Int) = active { _, w -> Session.removeSet(w, exIdx, setIdx) }

    fun addExercise(exerciseId: String) = active { d, w -> Session.addExercise(d, w, exerciseId, now()) }

    fun removeExercise(exIdx: Int) = active { _, w -> Session.removeExercise(w, exIdx) }

    fun moveExercise(from: Int, to: Int) = active { _, w -> Session.moveExercise(w, from, to) }

    fun setExerciseRest(exIdx: Int, sec: Int) = active { _, w -> Session.setRest(w, exIdx, sec) }

    fun renameWorkout(name: String) = active { _, w -> w.copy(name = name.ifBlank { w.name }) }

    fun workoutNote(note: String) = active { _, w -> w.copy(note = note) }

    fun skipRest() = active { _, w -> Session.skipRest(w, now()) }

    fun adjustRest(deltaSec: Int) = active { _, w -> Session.adjustRest(w, deltaSec, now()) }

    /** Called by the service when the timer runs out. */
    fun restEnded(restId: String, at: Long) = active { _, w -> Session.endRest(w, restId, at) }

    fun discardWorkout() {
        store.update { it.copy(active = null) }
        WorkoutService.stop(app)
    }

    /** Ends the workout and returns its id, or null if no set was done (then it's simply dropped). */
    fun finishWorkout(): String? {
        var id: String? = null
        store.update { d ->
            val w = d.active ?: return@update d
            val f = Session.finish(w, now())
            id = f?.id
            if (f == null) d.copy(active = null) else d.copy(active = null, workouts = listOf(f) + d.workouts)
        }
        WorkoutService.stop(app)
        id?.let { wid -> scope.launch { afterFinish(wid) } }
        return id
    }

    fun deleteWorkout(id: String) = store.update { d -> d.copy(workouts = d.workouts.filterNot { it.id == id }) }

    fun saveWorkoutAsRoutine(id: String, name: String) {
        store.update { d ->
            val w = d.workouts.firstOrNull { it.id == id } ?: return@update d
            d.copy(routines = d.routines + Session.toRoutine(w, name))
        }
        say("Saved \"$name\" to your routines")
    }

    private fun nextUp(d: AppData, w: Workout, exIdx: Int, setIdx: Int): String {
        val x = w.exercises[exIdx]
        val name = d.exercise(x.exerciseId)?.name ?: "Next set"
        val left = x.sets.withIndex().filter { (i, s) -> i != setIdx && !s.done }
        if (left.isNotEmpty()) return "$name, set ${left.first().index + 1} of ${x.sets.size}"
        val next = w.exercises.drop(exIdx + 1).firstOrNull { e -> e.sets.any { !it.done } }
            ?: w.exercises.take(exIdx).firstOrNull { e -> e.sets.any { !it.done } }
        return next?.let { "Next: " + (d.exercise(it.exerciseId)?.name ?: "exercise") } ?: "All sets done, finish when ready"
    }

    private suspend fun afterFinish(id: String) {
        for (wait in listOf(3_000L, 60_000L, 240_000L)) {
            delay(wait)
            if (store.value.workouts.none { it.id == id }) return
            refreshWorkoutFromWatch(id)
            val w = store.value.workouts.firstOrNull { it.id == id } ?: return
            if ((w.hr?.samples ?: 0) >= 20) break
        }
        val s = store.value.settings
        val w = store.value.workouts.firstOrNull { it.id == id } ?: return
        if (s.healthWriteWorkouts && !w.writtenToHealth && _health.value.has(Health.WRITE_EXERCISE) && w.endedAt != null) {
            if (health.writeWorkout(w.id, w.name, w.startedAt, w.endedAt!!)) {
                store.update { d -> d.copy(workouts = d.workouts.map { if (it.id == id) it.copy(writtenToHealth = true) else it }) }
            }
        }
    }

    /** Pulls heart rate, calories and the matching watch workout for one finished workout. */
    suspend fun refreshWorkoutFromWatch(id: String, quiet: Boolean = true) {
        val st = _health.value
        if (!store.value.settings.healthHr) {
            if (!quiet) say("Heart rate for workouts is off in Settings")
            return
        }
        if (st.status != Health.Status.AVAILABLE || !st.has(Health.HEART_RATE)) {
            if (!quiet) say("Connect your watch data first (Watch tab)")
            return
        }
        val w = store.value.workouts.firstOrNull { it.id == id } ?: return
        val end = w.endedAt ?: return
        val samples = health.heartRate(w.startedAt - 60_000, end + 120_000)
        val totals = if (st.has(Health.CALORIES)) health.totals(w.startedAt, end, wantDistance = false) else null
        val session = if (st.has(Health.EXERCISE)) {
            health.sessions(w.startedAt - 30 * 60_000L, end + 30 * 60_000L)
                .filter { it.origin != health.packageName }
                .maxByOrNull { overlap(it.start, it.end, w.startedAt, end) }
                ?.takeIf { overlap(it.start, it.end, w.startedAt, end) >= (end - w.startedAt) / 2 }
        } else null
        val maxHr = HeartRate.maxHr(store.value.settings.birthYear, LocalDate.now(zone).year)
        store.update { d ->
            d.copy(workouts = d.workouts.map { old ->
                if (old.id != id) old
                else {
                    var nw = if (samples.isNotEmpty()) HeartRate.applyToSets(old, samples) else old
                    val summary = HeartRate.summary(nw, samples, maxHr, now())
                    if (summary != null && summary.samples >= (old.hr?.samples ?: 0)) nw = nw.copy(hr = summary)
                    nw.copy(kcal = totals?.kcal ?: old.kcal, watchSessionId = session?.id ?: old.watchSessionId)
                }
            })
        }
        if (!quiet) {
            val got = store.value.workouts.firstOrNull { it.id == id }?.hr
            say(if (got == null) "No heart rate yet. Open Samsung Health to sync your watch, then try again." else "Heart rate updated: ${got.samples} readings")
        }
    }

    private fun overlap(a1: Long, a2: Long, b1: Long, b2: Long): Long = (minOf(a2, b2) - maxOf(a1, b1)).coerceAtLeast(0)

    // ---------------- routines and plan ----------------

    fun newRoutine(): String {
        val id = Ids.new()
        store.update { d -> d.copy(routines = d.routines + Routine(id, "New routine", emptyList())) }
        return id
    }

    fun saveRoutine(r: Routine) = store.update { d -> d.copy(routines = d.routines.map { if (it.id == r.id) r else it }) }

    fun deleteRoutine(id: String) = store.update { d ->
        d.copy(routines = d.routines.filterNot { it.id == id }, schedule = d.schedule.filterValues { it != id })
    }

    fun duplicateRoutine(id: String) = store.update { d ->
        val r = d.routine(id) ?: return@update d
        d.copy(routines = d.routines + r.copy(id = Ids.new(), name = r.name + " (copy)"))
    }

    fun setDay(day: Int, routineId: String?) = store.update { d ->
        d.copy(schedule = if (routineId == null) d.schedule - day else d.schedule + (day to routineId))
    }

    fun installPack(pack: Pack, setSchedule: Boolean) {
        store.update { d -> Templates.install(d, pack, setSchedule) }
        say(if (setSchedule) "${pack.name} added and set as your week" else "${pack.name} added")
    }

    fun addCustomExercise(name: String, muscle: Muscle, equipment: Equipment, tracking: Tracking): String {
        val id = "custom_" + Ids.new()
        store.update { d -> d.copy(customExercises = d.customExercises + Exercise(id, name.trim(), muscle, emptyList(), equipment, tracking, custom = true)) }
        return id
    }

    // ---------------- body ----------------

    fun addBody(kind: BodyKind, value: Double) {
        val entry = BodyEntry(Ids.new(), kind, now(), value, Source.MANUAL)
        store.update { d -> d.copy(body = (d.body + entry).sortedBy { it.at }) }
        if (kind == BodyKind.WEIGHT && store.value.settings.healthWriteWeight && _health.value.has(Health.WRITE_WEIGHT)) {
            scope.launch { health.writeWeight(entry.id, entry.at, value) }
        }
    }

    fun deleteBody(id: String) = store.update { d -> d.copy(body = d.body.filterNot { it.id == id }) }

    // ---------------- settings ----------------

    fun updateSettings(f: (Settings) -> Settings) = store.update { d -> d.copy(settings = f(d.settings)) }

    // ---------------- Health Connect ----------------

    suspend fun refreshHealthState() {
        val status = health.status()
        val granted = if (status == Health.Status.AVAILABLE) health.granted() else emptySet()
        _health.value = HealthState(status, granted, checked = true)
    }

    fun onPermissionsResult() {
        scope.launch {
            refreshHealthState()
            if (_health.value.connected) {
                say("Watch data connected")
                syncWatch(force = true)
            }
        }
    }

    fun syncNow() {
        scope.launch {
            refreshHealthState()
            if (!_health.value.connected) say("Connect your watch data first") else syncWatch(force = true)
        }
    }

    /** Pulls everything the watch shares. Runs at most every 10 minutes unless forced. */
    suspend fun syncWatch(force: Boolean) {
        val st = _health.value
        if (!st.connected || _syncing.value) return
        if (!force && now() - lastSync < 10 * 60_000L) return
        _syncing.value = true
        try {
            val now = now()
            val s = store.value.settings
            val prev = store.value.watch

            if (s.healthBody) {
                val since = store.value.body.filter { it.source == Source.WATCH }.maxOfOrNull { it.at }?.minus(86_400_000L)
                    ?: (now - 30 * 86_400_000L)
                val readings = health.body(since, now).filter { it.origin != health.packageName }
                if (readings.isNotEmpty()) {
                    store.update { d ->
                        val known = d.body.mapNotNull { it.healthId }.toSet()
                        val fresh = readings.filter { it.healthId !in known }.map {
                            BodyEntry(Ids.new(), it.kind, it.at, Math.round(it.value * 10) / 10.0, Source.WATCH, it.healthId)
                        }
                        if (fresh.isEmpty()) d else d.copy(body = (d.body + fresh).sortedBy { it.at })
                    }
                }
            }

            var snap = prev ?: WatchSnapshot(fetchedAt = 0)
            if (s.healthDaily) {
                val steps = if (st.has(Health.STEPS)) health.stepsPerDay(14, zone) else emptyList()
                val sleep = if (st.has(Health.SLEEP)) health.sleep(14, zone, now) else emptyList()
                val lows = if (st.has(Health.HEART_RATE)) {
                    sleep.takeLast(7).mapNotNull { n ->
                        val hr = health.heartRate(n.start, n.end)
                        HeartRate.lowestRollingAvg(hr)?.let { com.shreyas.jim.core.DayValue(n.day, it.toDouble()) }
                    }
                } else emptyList()
                val spo2 = if (st.has(Health.OXYGEN)) health.spo2PerDay(14, zone, now) else emptyList()
                snap = snap.copy(
                    steps = steps.ifEmpty { snap.steps },
                    sleep = sleep.ifEmpty { snap.sleep },
                    nightLowHr = lows.ifEmpty { snap.nightLowHr },
                    spo2 = spo2.ifEmpty { snap.spo2 },
                    vo2max = (if (st.has(Health.VO2)) health.latestVo2Max(now, zone) else null) ?: snap.vo2max,
                    bmrKcal = (if (st.has(Health.BMR)) health.latestBmr(now, zone) else null) ?: snap.bmrKcal,
                    heightM = (if (st.has(Health.HEIGHT)) health.latestHeight(now) else null) ?: snap.heightM,
                )
            }

            if (st.has(Health.EXERCISE)) {
                val known = snap.workouts.associateBy { it.id }
                val sessions = health.sessions(now - 30 * 86_400_000L, now)
                    .filter { it.origin != health.packageName }
                    .sortedByDescending { it.start }
                    .take(30)
                val list = sessions.map { r ->
                    known[r.id] ?: run {
                        val totals = health.totals(r.start, r.end, wantDistance = st.has(Health.DISTANCE))
                        val hr = if (st.has(Health.HEART_RATE)) health.heartRate(r.start, r.end) else emptyList()
                        WatchWorkout(
                            id = r.id,
                            title = r.title?.takeIf { it.isNotBlank() } ?: Health.typeName(r.type),
                            start = r.start,
                            end = r.end,
                            kcal = totals.kcal,
                            avgHr = hr.takeIf { it.isNotEmpty() }?.map { it.bpm }?.average()?.roundToInt(),
                            maxHr = hr.maxOfOrNull { it.bpm },
                            distanceKm = totals.distanceKm,
                        )
                    }
                }
                snap = snap.copy(workouts = list)
            }
            store.update { d -> d.copy(watch = snap.copy(fetchedAt = now)) }

            // Fill in heart rate for recent workouts whose watch data arrived late.
            val recent = store.value.workouts.filter { w ->
                val end = w.endedAt ?: return@filter false
                now - end < 48 * 3_600_000L && (w.hr == null || w.hr!!.samples < 20 || w.kcal == null)
            }
            for (w in recent) refreshWorkoutFromWatch(w.id)
            lastSync = now
        } catch (e: Exception) {
            Log.e("JimSync", "sync failed", e)
        } finally {
            _syncing.value = false
        }
    }

    // ---------------- backups ----------------

    fun exportBackup(uri: Uri) = scope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(Codec.encode(store.value).toByteArray()) } != null
            }.getOrDefault(false)
        }
        say(if (ok) "Backup saved" else "Couldn't save the backup")
    }

    fun exportCsv(uri: Uri) = scope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(Csv.sets(store.value, zone).toByteArray()) } != null
            }.getOrDefault(false)
        }
        say(if (ok) "CSV saved" else "Couldn't save the CSV")
    }

    fun importBackup(uri: Uri) = scope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("empty")
                Codec.decode(text)
            }
        }
        result.onSuccess { d ->
            store.replace(d.copy(active = null))
            WorkoutService.stop(app)
            say("Backup restored: ${d.workouts.size} workouts")
        }.onFailure {
            say(if (it is Codec.BadBackup) it.message ?: "Not a JIM backup" else "Couldn't read that file")
        }
    }

    fun loadDemo() {
        store.replace(com.shreyas.jim.core.Demo.data(now(), zone))
        say("Sample data loaded")
    }

    fun eraseAll() {
        WorkoutService.stop(app)
        store.replace(Templates.firstRun(AppData()))
        say("All data erased")
    }
}
