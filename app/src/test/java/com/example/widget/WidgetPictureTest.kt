package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the home screen widget from its real RemoteViews and saves pictures in `build/screens`. */
@OptIn(ExperimentalGlanceApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ms-w412dp-h915dp-xhdpi", application = android.app.Application::class)
class WidgetPictureTest {

    private val orders = listOf(
        OrderRecord(id = "a", to = "Maju Jaya Sdn Bhd", eventDateRaw = "2027-01-06", time = "12:30", quantity = 120, status = OrderStatus.BILLED),
        OrderRecord(id = "b", to = "Contoh Sdn Bhd", eventDateRaw = "2027-01-07", time = "08:30", quantity = 60, status = OrderStatus.PENDING),
        OrderRecord(id = "c", to = "Pejabat Contoh", eventDateRaw = "2027-01-11", time = "15:00", quantity = 80, status = OrderStatus.APPROVED),
    )

    @Test
    fun orders() = draw("widget-tempahan", WidgetContent.Orders(orders))

    @Test
    fun locked() = draw("widget-dikunci", WidgetContent.Orders(orders), showNames = false)

    @Test
    fun empty() = draw("widget-kosong", WidgetContent.Orders(emptyList()))

    @Test
    fun signedOut() = draw("widget-belum-masuk", WidgetContent.SignedOut)

    private fun draw(name: String, content: WidgetContent, showNames: Boolean = true) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val widget = object : GlanceAppWidget() {
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WidgetBody(content, showNames) }
        }
        val views = runBlocking { widget.compose(activity, size = DpSize(364.dp, 200.dp)) }
        // Lists are filled only inside a widget host.
        val parent = AppWidgetHostView(activity)
        activity.setContentView(parent, FrameLayout.LayoutParams(728, 400))
        parent.addView(views.apply(activity, parent))
        repeat(3) {
            Shadows.shadowOf(activity.mainLooper).idle()
            parent.measure(View.MeasureSpec.makeMeasureSpec(728, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY))
            parent.layout(0, 0, 728, 400)
        }
        val picture = Bitmap.createBitmap(728, 400, Bitmap.Config.ARGB_8888)
        parent.draw(Canvas(picture))
        File("build/screens").mkdirs()
        File("build/screens/$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
