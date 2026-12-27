package com.sujal.sleeptimer.surface.widget

import android.app.Application
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.composeForPreview
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPreviewRenderingTest {
    @Test
    @Config(qualifiers = "notnight-mdpi")
    fun dialLight() = render(DialWidget(), "dial-light", 180, 180)

    @Test
    @Config(qualifiers = "night-mdpi")
    fun dialDark() = render(DialWidget(), "dial-dark", 180, 180)

    @Test
    @Config(qualifiers = "notnight-mdpi")
    fun presetsLight() = render(PresetsWidget(), "presets-light", 320, 80)

    @Test
    @Config(qualifiers = "night-mdpi")
    fun presetsDark() = render(PresetsWidget(), "presets-dark", 320, 80)

    private fun render(widget: GlanceAppWidget, name: String, width: Int, height: Int) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val remote = widget.composeForPreview(context, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        val view = remote.apply(context, FrameLayout(context))
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        assertThat(texts(view)).contains("30")
        if (widget is PresetsWidget) {
            assertThat(texts(view)).containsAtLeast("15", "45", "60")
        } else {
            assertThat(texts(view)).contains("Tap to start")
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val referenceId = if (widget is PresetsWidget) {
            R.drawable.widget_preview_presets
        } else {
            R.drawable.widget_preview_dial
        }
        val reference = BitmapFactory.decodeResource(context.resources, referenceId)
        val output = File("build/outputs/widget-previews/$name.png")
        output.parentFile.mkdirs()
        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(bitmap.width to bitmap.height).isEqualTo(reference.width to reference.height)
        assertThat(largestChannelDifference(bitmap, reference)).isAtMost(ROUNDING_TOLERANCE)
    }

    private fun largestChannelDifference(actual: Bitmap, expected: Bitmap): Int {
        val first = pixels(actual)
        val second = pixels(expected)
        return first.indices.maxOf { index ->
            CHANNEL_SHIFTS.maxOf { shift ->
                abs((first[index] ushr shift and CHANNEL_MASK) - (second[index] ushr shift and CHANNEL_MASK))
            }
        }
    }

    private fun pixels(bitmap: Bitmap): IntArray = IntArray(bitmap.width * bitmap.height).also {
        bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private companion object {
        // The references were rendered on an arm64 Mac. x86 rounds anti-aliased arc edges one level differently (D081).
        const val ROUNDING_TOLERANCE = 1
        const val CHANNEL_MASK = 0xFF
        val CHANNEL_SHIFTS = listOf(0, 8, 16, 24)
    }
}
