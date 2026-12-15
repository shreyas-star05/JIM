package com.shreyas.jim.core

/** What to put on each side of the bar. */
object Plates {
    val standard = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)

    data class Load(val perSide: List<Double>, val totalKg: Double, val leftoverKg: Double)

    fun load(targetKg: Double, barKg: Double, plates: List<Double> = standard): Load {
        var side = (targetKg - barKg) / 2
        if (side <= 0.0) return Load(emptyList(), barKg, targetKg - barKg)
        val out = ArrayList<Double>()
        for (p in plates.sortedDescending()) {
            while (side + 1e-9 >= p) {
                out += p
                side -= p
            }
        }
        val total = barKg + out.sum() * 2
        return Load(out, total, targetKg - total)
    }
}

/** Spreadsheet export: one row per set. */
object Csv {
    fun sets(data: AppData, zone: java.time.ZoneId): String {
        val sb = StringBuilder("date,workout,exercise,set,kind,weight_kg,reps,seconds,distance_km,rir,hr_avg,hr_max\n")
        for (w in data.workouts.sortedBy { it.startedAt }) {
            val date = Stats.date(w.startedAt, zone).toString()
            for (x in w.exercises) {
                val name = data.exercise(x.exerciseId)?.name ?: x.exerciseId
                x.sets.filter { it.done }.forEachIndexed { i, s ->
                    sb.append(listOf(
                        date, cell(w.name), cell(name), (i + 1).toString(), s.kind.name.lowercase(),
                        s.weightKg?.let { Fmt.kg(it) } ?: "", s.reps?.toString() ?: "", s.seconds?.toString() ?: "",
                        s.distanceKm?.toString() ?: "", s.rir?.toString() ?: "", s.hrAvg?.toString() ?: "", s.hrMax?.toString() ?: "",
                    ).joinToString(",")).append('\n')
                }
            }
        }
        return sb.toString()
    }

    private fun cell(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
