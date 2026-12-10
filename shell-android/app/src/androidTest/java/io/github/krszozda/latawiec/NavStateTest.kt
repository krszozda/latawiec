package io.github.krszozda.latawiec

import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MS = 15_000L

// The fixture: `uv run uvicorn examples.hello:app --host 0.0.0.0` on port
// 8000. The greeter's name variable lives in its screen's DivKit card, so it
// survives back-navigation only if the screen's view survives too.
@RunWith(AndroidJUnit4::class)
class NavStateTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext

    // DivKit reports laid-out text with soft line breaks; see TabBarTest.
    private fun screenText(text: String): Pattern = Pattern.compile(text.replace(" ", "\\s+"))

    private fun awaitScreenText(text: String) {
        assertTrue(
            "\"$text\" did not appear",
            device.wait(Until.hasObject(By.text(screenText(text))), TIMEOUT_MS),
        )
    }

    /**
     * Which name reached the server is the question, so name the greeting the
     * screen settled on: "greeted kite" and "greeted ." fail alike otherwise,
     * and one is a slow render while the other is a value that never arrived.
     * Read from the views rather than through UiAutomator, which
     * LiteralTextTest records as finding nothing at all for one DivKit text
     * node: a dump that silently omits the line would say the same as a screen
     * that never rendered it.
     */
    private fun awaitGreeting(expected: String) {
        if (device.wait(Until.hasObject(By.text(screenText(expected))), TIMEOUT_MS)) return
        val views = mutableListOf<View>()
        instrumentation.runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .forEach { flatten(it.window.decorView, views) }
        }
        val lines = views.filterIsInstance<TextView>()
            .map { it.text.toString() }
            .filter { it.isNotBlank() }
        // Naming the whole screen when no greeting line is there: claiming
        // there is none would read the same if the fixture's wording drifted.
        val shown = lines.firstOrNull { it.startsWith("The server greeted") }
        fail(
            if (shown != null) "\"$expected\" did not appear; the screen reads \"$shown\""
            else "\"$expected\" did not appear; no greeting line among $lines",
        )
    }

    @Test
    fun typedStateSurvivesBackNavigation() {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("serverUrl", "http://10.0.2.2:8000"),
        )
        awaitScreenText("Hello from Python")

        device.findObject(By.text(screenText("Greeter"))).click()
        // The empty input surfaces its hint as accessibility text on Android.
        awaitScreenText("Your name")
        device.findObject(By.text(screenText("Your name"))).click()
        assertTrue(device.wait(Until.hasObject(By.focused(true)), TIMEOUT_MS))
        device.findObject(By.focused(true)).text = "kite"
        device.pressBack() // dismiss the keyboard
        // This Text reads the same variable Submit sends, so its appearance
        // says the commit landed before the tap goes out.
        awaitScreenText("Hello, kite!")

        device.findObject(By.text(screenText("Greet"))).click()
        awaitGreeting("The server greeted kite.")

        // Back pops to the greeter view itself: the variable the user typed
        // is still in its card, not refetched away.
        device.pressBack()
        awaitScreenText("Hello, kite!")
    }
}
