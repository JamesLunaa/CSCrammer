package com.example.civora.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.civora.AppContainer
import com.example.civora.data.db.CivoraDatabase
import com.example.civora.platform.DesktopInput
import com.example.civora.platform.LocalDesktopInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.swing.SwingUtilities
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The real App() at desktop window size, offscreen, driven through the same [DesktopInput] the
 * window feeds. Screenshots land in `build/ui-preview/` for a look by eye.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class DesktopUiTest {
    private lateinit var dir: File
    private lateinit var db: CivoraDatabase
    private lateinit var container: AppContainer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val input = DesktopInput()
    private val shots = File("build/ui-preview").apply { mkdirs() }

    @BeforeTest
    fun setUp() {
        dir = createTempDirectory("civora-ui").toFile()
        db = Room.databaseBuilder<CivoraDatabase>(File(dir, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "settings.preferences_pb") }
        container = AppContainer(db, store)
        runBlocking { container.seeder.ensureSeeded() }
    }

    @AfterTest
    fun tearDown() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
    }

    /** A real window's lifecycle is RESUMED while shown; the test host's never starts, which breaks Navigation. */
    private val lifecycleOwner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private fun ComposeUiTest.launch() = setContent {
        CompositionLocalProvider(LocalDesktopInput provides input, LocalLifecycleOwner provides lifecycleOwner) {
            App(container, maxContentWidth = 760.dp)
        }
    }

    private fun ComposeUiTest.await(text: String, substring: Boolean = false): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty() }
        return onAllNodes(hasText(text, substring))[0]
    }

    /** Real clicks and keys arrive on the Swing thread, which Lifecycle (via Navigation) insists on. */
    private fun <T> onSwing(block: () -> T): T {
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun ComposeUiTest.press(key: Key): Boolean {
        waitForIdle()
        val used = onSwing { input.onKeyEvent(KeyEvent(key, KeyEventType.KeyDown)) }
        waitForIdle()
        return used
    }

    private fun ComposeUiTest.click(node: SemanticsNodeInteraction) {
        waitForIdle()
        onSwing {
            runCatching { node.performScrollTo() } // no-op when not in a scrolling container
            node.performClick()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.shot(name: String) {
        waitForIdle()
        ImageIO.write((this as SkikoComposeUiTest).captureToImage().toAwtImage(), "png", File(shots, "$name.png"))
    }

    @Test
    fun quizKeysPickCheckAndAdvanceThenEscGoesHome() = runDesktopComposeUiTest(1100, 800) {
        launch()
        await("Quick review", substring = true)
        shot("home-wide")
        click(onAllNodes(hasText("Quick review", substring = true))[0])
        await("1 / 10")

        press(Key.Enter) // nothing picked yet: no-op
        assertTrue(onAllNodes(hasText("Check answer")).fetchSemanticsNodes().isNotEmpty())
        press(Key.Two)
        press(Key.Enter) // check
        await("Next")
        shot("quiz-checked")
        press(Key.Enter) // next
        await("2 / 10")
        press(Key.C)
        press(Key.NumPadEnter)
        await("Next")

        press(Key.Escape) // the quiz has no guard: back to Home
        await("Civil Service Exam reviewer")
    }

    @Test
    fun mockKeysAndGuards() = runDesktopComposeUiTest(1100, 800) {
        launch()
        click(await("Mock exam"))
        click(await("Mini mock"))
        click(await("Start mini mock"))
        await("1 / 50")

        press(Key.One)
        await("1 / 50") // position unchanged
        await("1 / 50", substring = false)
        press(Key.DirectionRight)
        await("2 / 50")
        press(Key.F)
        press(Key.DirectionLeft)
        await("1 / 50")
        shot("mock")

        // Closing the window mid-exam asks first instead of closing.
        assertFalse(onSwing { input.mayClose() })
        await("Leave the exam?")
        assertFalse(press(Key.One)) // dialogs block shortcuts
        click(onAllNodes(hasText("Stay"))[0])
        waitForIdle()

        press(Key.Escape) // Esc is guarded too
        await("Leave the exam?")
        click(onAllNodes(hasText("Leave"))[0])
        await("Civil Service Exam reviewer")
        assertTrue(onSwing { input.mayClose() }) // nothing to guard on Home
    }

    @Test
    fun narrowWindowAndScrollingScreens() = runDesktopComposeUiTest(460, 700) {
        runBlocking {
            // Some history, so Progress has subject bars, weak topics and sessions to scroll through.
            val ids = container.questions.random(30).map { it.id }
            repeat(3) { n ->
                val session = container.progress.startSession("quick", "{}", 10)
                ids.drop(n * 10).take(10).forEachIndexed { i, id ->
                    container.progress.recordAttempt(session, id, "A", i % 3 != 0, 4_000)
                }
                container.progress.finishSession(session, 7, 60_000)
            }
        }
        launch()
        await("Quick review", substring = true)
        shot("home-narrow")
        click(await("Progress"))
        await("By subject")
        shot("stats-narrow")
    }
}
