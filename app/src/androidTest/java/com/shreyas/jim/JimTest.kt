package com.shreyas.jim

import android.Manifest
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Demo
import com.shreyas.jim.core.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.ZoneId

/**
 * Walks through every screen with six weeks of sample data, logging a real set and finishing a
 * workout on the way, and saves a screenshot of each screen for review.
 */
@RunWith(AndroidJUnit4::class)
class JimTest {

    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = JimApp.instance

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(500)
        rule.waitForIdle()
        val dialogs = rule.onAllNodes(isDialog()).fetchSemanticsNodes()
        val node = if (dialogs.isNotEmpty()) rule.onAllNodes(isDialog())[0] else rule.onRoot(useUnmergedTree = true)
        val bitmap = try {
            node.captureToImage().asAndroidBitmap()
        } catch (e: Throwable) {
            rule.onRoot(useUnmergedTree = true).captureToImage().asAndroidBitmap()
        }
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it) }
            ?: ctx.getExternalFilesDir("screens")!!
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("JimTest", "screenshot $name")
    }

    private fun click(tag: String) {
        rule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun loadDemo() {
        rule.runOnUiThread { app.store.replace(Demo.data(System.currentTimeMillis(), ZoneId.systemDefault())) }
        rule.waitForIdle()
    }

    /** The 3D view is drawn on its own surface, which only a picture of the whole screen shows. */
    private fun screen(name: String) {
        rule.waitForIdle()
        Thread.sleep(2500)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it) } ?: ctx.getExternalFilesDir("screens")!!
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun seeFormEverywhere() {
        loadDemo()
        click("tab-plan")
        rule.onNodeWithTag("plan").performScrollToNode(hasTestTag("routine-Chest"))
        click("routine-Chest")
        click("plan-form-0")
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("form-player").fetchSemanticsNodes().isNotEmpty() }
        rule.mainClock.autoAdvance = true
        screen("30-form-bench")
        click("form-speed-1")
        click("form-mistake-0")
        screen("31-form-mistake")
        click("form-wrong-1")
        screen("32-form-right")
        click("form-mistake-0")
        click("form-muscle-0")
        screen("33-form-one-muscle")
        click("form-play")
        click("form-back")
        shot("34-plan-with-form")
        click("start-routine")
        shot("35-workout-with-form")
        click("form-1")
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("form-player").fetchSemanticsNodes().isNotEmpty() }
        screen("36-form-from-workout")
        click("form-back")
        assertNotNull("the workout is still running", app.store.value.active)
        rule.onNodeWithTag("workout-list").performScrollToNode(hasTestTag("workout-add-exercise"))
        click("workout-add-exercise")
        rule.onNodeWithTag("exercise-search").performTextInput("hack squat")
        rule.waitForIdle()
        click("pick-form-hack_squat")
        rule.waitUntil(20_000) { rule.onAllNodesWithTag("form-player").fetchSemanticsNodes().isNotEmpty() }
        screen("37-form-from-picker")
        rule.onAllNodesWithTag("form-back").onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("exercise-search").assertExists()
    }

    /** Every exercise JIM lists has its demo's files in the app, or has no button. */
    @Test
    fun everyDemoOpens() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val with = com.shreyas.jim.core.Library.all.filter { com.shreyas.jim.data.Forms.has(ctx, it.id) }
        assertEquals(100, with.size)
        for (e in with) {
            val demo = com.shreyas.jim.data.Forms.demo(ctx, e.id)
            assertNotNull(e.id, demo)
            for (f in listOf("clips/${demo!!.id}-male.bin")) ctx.assets.open("form/$f").use { assertTrue(e.id, it.read() == 'T'.code) }
        }
    }

    @Test
    fun firstRunIsReadyToTrain() {
        rule.runOnUiThread { app.store.replace(Templates.firstRun(AppData())) }
        rule.waitForIdle()
        val d = app.store.value
        assertEquals(5, d.routines.size)
        assertEquals("Chest", d.routine(d.schedule[1])?.name)
        shot("00-first-run-home")
        click("tab-plan")
        shot("00-first-run-plan")
    }

    @Test
    fun tapThroughEveryScreen() {
        loadDemo()
        shot("01-home")
        rule.onNodeWithTag("home").performScrollToIndex(3)
        shot("02-home-scrolled")

        // Plan -> routine -> start it
        click("tab-plan")
        shot("03-plan")
        rule.onNodeWithTag("plan").performScrollToNode(hasTestTag("routine-Chest"))
        click("routine-Chest")
        shot("04-routine-editor")
        click("start-routine")
        assertNotNull(app.store.value.active)
        shot("05-workout")

        // Log the first set: the rest timer starts.
        click("done-0-0")
        val active = app.store.value.active!!
        assertTrue(active.exercises[0].sets[0].done)
        assertNotNull(active.rest)
        shot("06-rest-timer")
        click("skip-rest")
        assertNull(app.store.value.active!!.rest)
        click("done-0-1")
        click("skip-rest")

        // The exercise picker
        rule.onNodeWithTag("workout-list").performScrollToNode(hasTestTag("workout-add-exercise"))
        click("workout-add-exercise")
        shot("07-exercise-picker")
        rule.onNodeWithTag("exercise-search").performTextInput("plank")
        rule.waitForIdle()
        click("pick-plank")
        rule.waitForIdle()

        // Finish
        click("finish")
        shot("08-finish-dialog")
        click("confirm-finish")
        assertNull(app.store.value.active)
        shot("09-workout-summary")
        back()
        back()

        // History and a past workout with watch heart rate
        click("tab-history")
        shot("10-history")
        rule.onAllNodesWithTag("workout-card", useUnmergedTree = true)[1].performClick()
        rule.waitForIdle()
        shot("11-workout-detail")
        rule.onNodeWithTag("workout-detail").performScrollToIndex(4)
        shot("12-workout-detail-sets")
        back()

        // Progress
        click("tab-progress")
        shot("13-progress-strength")
        click("progress-seg-1")
        shot("14-progress-muscles")
        click("progress-seg-2")
        shot("15-progress-consistency")
        click("progress-seg-0")
        rule.onNodeWithTag("progress").performScrollToNode(hasTestTag("progress-bench_press"))
        click("progress-bench_press")
        shot("16-exercise-detail")
        back()

        // Watch
        click("tab-watch")
        shot("17-watch")
        rule.onNodeWithTag("watch").performScrollToIndex(5)
        shot("18-watch-sleep-steps")
        rule.onNodeWithTag("watch").performScrollToIndex(9)
        shot("19-watch-body")

        // Settings
        click("tab-home")
        click("settings")
        shot("20-settings")
        rule.onNodeWithTag("settings-screen").performScrollToIndex(5)
        shot("21-settings-data")

        assertEquals(1, app.store.value.workouts.count { it.startedAt > System.currentTimeMillis() - 3_600_000 })
    }
}
