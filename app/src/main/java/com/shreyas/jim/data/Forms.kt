package com.shreyas.jim.data

import android.content.Context
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExerciseLibrary
import org.json.JSONObject

/** The 3D form demos: which of JIM's exercises have one, and the demo itself. Everything is inside the app, so it works offline. */
object Forms {
    private const val FOLDER = "form"
    @Volatile private var map: Map<String, String>? = null
    @Volatile private var demos: Map<String, Exercise>? = null
    @Volatile private var files: ExerciseLibrary? = null

    private fun map(ctx: Context): Map<String, String> = map ?: runCatching {
        val j = JSONObject(ctx.assets.open("$FOLDER/jim.json").use { it.readBytes().decodeToString() })
        j.keys().asSequence().associateWith { j.getString(it) }
    }.getOrDefault(emptyMap()).also { map = it }

    fun has(ctx: Context, exerciseId: String) = exerciseId in map(ctx)

    fun library(ctx: Context): ExerciseLibrary = files ?: ExerciseLibrary(ctx.applicationContext.assets, FOLDER).also { files = it }

    /** Reads a file the first time, so call it away from the main thread. */
    fun demo(ctx: Context, exerciseId: String): Exercise? {
        val id = map(ctx)[exerciseId] ?: return null
        val all = demos ?: library(ctx).exercises().associateBy { it.id }.also { demos = it }
        return all[id]
    }
}
