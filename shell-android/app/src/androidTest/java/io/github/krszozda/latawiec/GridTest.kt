package io.github.krszozda.latawiec

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MS = 15_000L

// The fixture: `uv run uvicorn examples.tabs:app --host 0.0.0.0 --port 8001`
// from sdk-python/ on the host.
@RunWith(AndroidJUnit4::class)
class GridTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private data class Label(val text: String, val x: Int, val y: Int, val width: Int)

    private fun labels(): List<Label> {
        val found = mutableListOf<Label>()
        instrumentation.runOnMainSync {
            val views = mutableListOf<View>()
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .forEach { flatten(it.window.decorView, views) }
            views.filterIsInstance<TextView>().forEach { view ->
                val spot = IntArray(2)
                view.getLocationOnScreen(spot)
                found.add(Label(view.text.toString(), spot[0], spot[1], view.width))
            }
        }
        return found
    }

    /**
     * A grid cell that asks to fill its column has to say how the column
     * divides the row, or the column is laid out zero wide: the tile is drawn
     * nowhere while its row still takes the height, which reads as a screen
     * that rendered half of itself.
     */
    @Test
    fun tilesThatFillTheirColumnShareTheRow() {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData("latawiec://tiles".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("serverUrl", "http://10.0.2.2:8001"),
        )
        // Laid out, not merely present: a TextView is in the tree before the
        // layout pass gives it a size, and sampling in between reads every
        // tile as zero wide, which is the very thing this test calls a bug.
        // A grid that really lays out zero wide runs the deadline out and
        // then fails on the width assertions below, as it should.
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        var shown = labels()
        while (SystemClock.uptimeMillis() < deadline &&
            shown.none { it.text == "south" && it.width > 0 }
        ) {
            SystemClock.sleep(250L)
            shown = labels()
        }

        // The heading says the screen arrived, so a tile missing below it is
        // the grid's doing and not a deep link that went nowhere.
        assertTrue(
            "the tiles screen never arrived: ${shown.map { it.text }}",
            shown.any { it.text == "Tiles" },
        )
        val north = shown.firstOrNull { it.text == "north" }
        val south = shown.firstOrNull { it.text == "south" }
        assertNotNull("the first tile was drawn nowhere: ${shown.map { it.text }}", north)
        assertNotNull("the second tile was drawn nowhere: ${shown.map { it.text }}", south)
        assertTrue("the first tile is zero wide: $north", north!!.width > 0)
        assertTrue("the second tile is zero wide: $south", south!!.width > 0)
        assertEquals("the two tiles did not land in one row", north.y, south.y)

        val screen = context.resources.displayMetrics.widthPixels
        assertTrue(
            "the second tile did not start a column of its own: $north, $south",
            south.x - north.x > screen * 0.4,
        )
    }
}
