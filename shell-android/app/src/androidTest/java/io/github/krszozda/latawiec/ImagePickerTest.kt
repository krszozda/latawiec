package io.github.krszozda.latawiec

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MS = 15_000L

// The fixture: `uv run uvicorn examples.tabs:app --host 0.0.0.0 --port 8001`
// from sdk-python/ on the host.
@RunWith(AndroidJUnit4::class)
class ImagePickerTest {

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun screenText(text: String): Pattern = Pattern.compile(text.replace(" ", "\\s+"))

    private fun awaitScreenText(text: String) {
        assertTrue(
            "\"$text\" did not appear",
            device.wait(Until.hasObject(By.text(screenText(text))), TIMEOUT_MS),
        )
    }

    private var seeded: Uri? = null

    @After
    fun unseed() {
        seeded?.let { context.contentResolver.delete(it, null, null) }
    }

    /** The picker needs something to show; apps may insert their own media. */
    private fun seedPhoto(): Int {
        val png = ByteArrayOutputStream()
        val bitmap = createBitmap(64, 64)
        bitmap.eraseColor(Color.BLUE)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
        val bytes = png.toByteArray()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "latawiec-seed.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        }
        val row = checkNotNull(
            context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values),
        ) { "MediaStore took no row for the photo to pick" }
        seeded = row
        checkNotNull(context.contentResolver.openOutputStream(row)) {
            "MediaStore's own row for the photo would not open"
        }.use { it.write(bytes) }
        return bytes.size
    }

    @Test
    fun aPhotoFromTheGalleryReachesTheServerAndPreviews() {
        val seededBytes = seedPhoto()
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData("latawiec://photo".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("serverUrl", "http://10.0.2.2:8001"),
        )
        awaitScreenText("Pick a photo")
        device.findObject(By.text(screenText("Choose a photo"))).click()

        // icon_thumbnail is MediaProvider's own id for a grid cell, and the
        // first one found is the newest photo, so the row seeded above.
        // Measured on the API 35 google_apis_playstore image CI runs.
        val cell = device.wait(
            Until.findObject(
                By.res("com.google.android.providers.media.module:id/icon_thumbnail"),
            ),
            TIMEOUT_MS,
        )
        assertNotNull("the system picker showed no grid cell", cell)
        cell.click()

        // The fixture echoes the byte count it received, so the seed's length
        // coming back says that many bytes crossed the picker's content URI,
        // the multipart body and @app.upload. An equality rather than a look
        // for "bytes=" because the seed is a bare PNG this test wrote, and
        // the picker was measured to hand it back at its own length.
        val echoed = device.wait(
            Until.findObject(By.text(Pattern.compile(".*\\?bytes=\\d+"))),
            TIMEOUT_MS,
        )
        assertNotNull("the picked photo never reached the server", echoed)
        assertEquals(
            "the server was handed some other photo",
            "bytes=$seededBytes",
            echoed.text.substringAfterLast("?"),
        )
    }
}
