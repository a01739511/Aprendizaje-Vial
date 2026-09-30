package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/** Captures the complete map content without the screen chrome for visual QA. */
@RunWith(AndroidJUnit4::class)
class IndividualMapFullCaptureTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun captureCompleteMapContent() {
        composeTestRule.setContent {
            IndividualMapFullContentPreview()
        }
        composeTestRule.waitForIdle()

        val bitmap = composeTestRule
            .onNodeWithTag("individual-map-full-content")
            .captureToImage()
            .asAndroidBitmap()
        val output = File(
            InstrumentationRegistry.getInstrumentation()
                .targetContext
                .cacheDir,
            "individual_map_full_content_qa.png"
        )
        FileOutputStream(output).use { stream ->
            check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) {
                "Unable to encode the full map capture"
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDisplayName = "individual_map_full_content_qa_${System.nanoTime()}.png"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, outputDisplayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = checkNotNull(
            context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values
            )
        )
        context.contentResolver.openOutputStream(uri).use { stream ->
            checkNotNull(stream).use { destination ->
                output.inputStream().use { source -> source.copyTo(destination) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.update(
                uri,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                },
                null,
                null
            )
        }
    }
}
