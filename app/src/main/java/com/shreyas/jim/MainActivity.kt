package com.shreyas.jim

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.shreyas.jim.ui.Root
import com.shreyas.jim.ui.JimTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Bumped when a notification asks to show the running workout. */
    private val openWorkout = MutableStateFlow(0)

    /** Health Connect opened JIM to show why it asks for health data. */
    private val showPrivacy = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // JIM is always dark, so the clock and battery stay white even when the phone is in light mode.
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT).let { enableEdgeToEdge(it, it) }
        handle(intent)
        val app = application as JimApp
        setContent {
            JimTheme {
                Root(app.controller, openWorkout, showPrivacy)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        if (i.getBooleanExtra(EXTRA_OPEN_WORKOUT, false)) openWorkout.value = openWorkout.value + 1
        if (i.action == ACTION_RATIONALE || i.action == Intent.ACTION_VIEW_PERMISSION_USAGE) showPrivacy.value = true
    }

    override fun onResume() {
        super.onResume()
        (application as JimApp).controller.onResume()
    }

    override fun onStop() {
        super.onStop()
        (application as JimApp).store.flush()
    }

    companion object {
        const val EXTRA_OPEN_WORKOUT = "open_workout"
        const val ACTION_RATIONALE = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
    }
}
