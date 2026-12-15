package com.shreyas.jim.data

import android.util.Log
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Codec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * All of JIM's data in one JSON file in the app's private storage. Every change is saved on a
 * background thread; the previous version is kept as a .bak in case a write is ever cut short.
 */
class Store(private val file: File) {

    private val backup = File(file.parentFile, file.name + ".bak")
    private val temp = File(file.parentFile, file.name + ".tmp")
    private val io = Executors.newSingleThreadExecutor()
    private val pending = AtomicBoolean(false)

    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    val value: AppData get() = state.value

    fun update(f: (AppData) -> AppData) {
        state.update(f)
        scheduleSave()
    }

    fun replace(d: AppData) = update { d }

    /** Waits until the latest data is on disk. */
    fun flush() {
        try {
            io.submit { write(state.value) }.get()
        } catch (e: Exception) {
            Log.e(TAG, "flush failed", e)
        }
    }

    private fun scheduleSave() {
        if (!pending.compareAndSet(false, true)) return
        io.execute {
            pending.set(false)
            write(state.value)
        }
    }

    private fun load(): AppData {
        for (f in listOf(file, backup)) {
            if (!f.exists()) continue
            try {
                return Codec.decode(f.readText())
            } catch (e: Exception) {
                Log.e(TAG, "could not read ${f.name}", e)
            }
        }
        return AppData()
    }

    @Synchronized
    private fun write(d: AppData) {
        try {
            val text = Codec.encode(d)
            temp.writeText(text)
            if (file.exists()) file.copyTo(backup, overwrite = true)
            if (!temp.renameTo(file)) file.writeText(text)
        } catch (e: Exception) {
            Log.e(TAG, "save failed", e)
        }
    }

    companion object {
        private const val TAG = "JimStore"
    }
}
