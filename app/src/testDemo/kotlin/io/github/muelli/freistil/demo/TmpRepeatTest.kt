package io.github.muelli.freistil.demo

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.Libre3StoreFactory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class TmpRepeatTest(@Suppress("unused") private val n: Int) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data(): List<Array<Any>> = (1..60).map { arrayOf<Any>(it) }
    }
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private fun text(id: Int) = app.getString(id)
    private val io = Executors.newSingleThreadExecutor()
    private fun stored() = io.submit<Boolean> { Libre3StoreFactory.readingsReader(app).newest() != null }.get()

    @Test
    fun home() {
        println("MAIN=" + Thread.currentThread().id + " " + Thread.currentThread().name)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(timeoutMillis = 60_000) {
                    stored() && compose.onAllNodesWithText(text(R.string.no_sensor)).fetchSemanticsNodes().isEmpty()
                }
                compose.onNodeWithText(text(R.string.demo_banner)).assertExists()
                compose.onAllNodesWithText(text(R.string.home_scan_sensor)).assertCountEquals(0)
            }
        } catch (t: Throwable) {
            println("FLAKE " + t)
            for ((th, st) in Thread.getAllStackTraces()) {
                println("THREAD " + th.id + " " + th.name + " " + th.state)
                st.take(40).forEach { println("    at " + it) }
            }
            throw t
        }
    }
}
