package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import com.example.core.localization.AppLanguage
import com.example.core.localization.localized
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the home screen widgets from their real RemoteViews and saves pictures in `build/screens`.
 * The six `widget_preview_*` pictures in the resources are copies of the `widget-contoh-*` ones.
 */
@OptIn(ExperimentalGlanceApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class WidgetPictureTest {

    private val today = "2026-12-19"

    private fun order(id: String, date: String, time: String, meal: String, pax: Int, room: String, menu: String, to: String, status: OrderStatus) =
        OrderRecord(
            id = id, to = to, eventDateRaw = date, time = time, meals = listOf(meal), quantity = pax,
            locationDetails = room, menu = menu, status = status,
        )

    private val waiting = OrderStatus.PENDING
    private val orders = listOf(
        order("a", "2026-12-16", "08:00", "breakfast", 60, "Aras 3", "Sarapan: Nasi lemak, Mihun goreng, Teh tarik", "Syarikat Contoh Sdn Bhd", waiting),
        order("b", "2026-12-20", "08:00", "breakfast", 80, "Dewan Utama", "Sarapan: Roti jala, Kari ayam, Kopi", "Agensi Contoh", OrderStatus.BILLED),
        order("c", "2026-12-22", "09:30", "breakfast", 25, "Bilik Mesyuarat 2", "Sarapan: Nasi kerabu, Teh O", "Pelanggan Korporat Bhd", OrderStatus.APPROVED),
        order("d", "2026-12-22", "12:30", "lunch", 120, "Bilik Mesyuarat 2", "Tengahari: Nasi briyani, Ayam masak merah, Dalca", "Maju Contoh Bhd", waiting),
        order("e", "2027-01-08", "15:30", "hi_tea", 45, "Auditorium", "Hi-Tea: Karipap, Kuih lapis, Kopi", "Pejabat Contoh", waiting),
    )
    private val all = WidgetContent.Orders(orders, isAdmin = true)

    @Test
    fun `pictures for the widget list, in both languages`() {
        for (language in AppLanguage.entries) {
            draw("contoh-${language.tag}-upcoming", WidgetKind.UPCOMING, all, language = language, height = 322)
            draw("contoh-${language.tag}-respond", WidgetKind.RESPOND, all, language = language, height = 322)
            draw("contoh-${language.tag}-price", WidgetKind.SET_PRICE, all, language = language, height = 322)
        }
    }

    @Test
    fun `light theme`() = WidgetKind.entries.forEach { draw("cerah-$it", it, all, isDark = false) }

    @Test
    fun `small sizes`() = WidgetKind.entries.forEach {
        draw("kecil-$it", it, all, width = 160, height = 180)
        draw("sederhana-$it", it, all, width = 230, height = 200)
    }

    @Test
    fun `with the app lock on no client or place is named`() = WidgetKind.entries.forEach { kind ->
        val shown = draw("dikunci-$kind", kind, all, isPrivate = true)
        orders.forEach {
            assertFalse(shown, it.to in shown)
            assertFalse(shown, it.locationDetails in shown)
        }
    }

    @Test
    fun `a customer sees own orders only in the first widget and can book from it`() {
        val none = WidgetContent.Orders(emptyList(), isAdmin = false)
        assertTrue("Tempah sekarang" in draw("pelanggan-kosong", WidgetKind.UPCOMING, none))
        assertTrue("Untuk restoran sahaja." in draw("bukan-admin", WidgetKind.RESPOND, all.copy(isAdmin = false)))
        assertFalse("Tempah sekarang" in draw("admin-kosong", WidgetKind.UPCOMING, none.copy(isAdmin = true)))
        assertTrue("Log masuk" in draw("belum-masuk", WidgetKind.UPCOMING, WidgetContent.SignedOut))
        assertTrue("Data lama" in draw("lama", WidgetKind.UPCOMING, all.copy(isOld = true)))
    }

    @Test
    fun `every style and choice of the settings`() {
        for (isDark in listOf(true, false)) {
            val theme = if (isDark) "gelap" else "cerah"
            draw("kaca-$theme", WidgetKind.RESPOND, all, isDark = isDark, look = WidgetLook(style = WidgetStyle.GLASS, secondLine = SecondLine.MENU, showTime = false))
            draw(
                "kabur-$theme", WidgetKind.RESPOND, all, isDark = isDark, scene = WidgetWallpaper.sceneOf(busyWallpaper(), 824, 1830),
                look = WidgetLook(style = WidgetStyle.FROSTED, secondLine = SecondLine.MENU, showTime = false),
            )
            draw("70-$theme", WidgetKind.RESPOND, all, isDark = isDark, look = WidgetLook(opacity = 70, secondLine = SecondLine.MENU, showTime = false))
            draw("85-$theme", WidgetKind.RESPOND, all, isDark = isDark, look = WidgetLook(opacity = 85))
        }
        val company = WidgetLook(secondLine = SecondLine.COMPANY, showTime = false)
        assertTrue("Agensi Contoh" in draw("syarikat", WidgetKind.UPCOMING, all, look = company))
        // The app lock wins over the choice to show the company.
        assertFalse("Agensi Contoh" in draw("syarikat-dikunci", WidgetKind.UPCOMING, all, look = company, isPrivate = true))
        val timed = draw("masa", WidgetKind.RESPOND, all, look = WidgetLook(showTime = true))
        assertTrue(timed, "Rab 16" in timed && "08:00" in timed)
    }

    /** The cases of `WidgetFormatTest` in Pu. */
    @Test
    fun `rows read as in Pu`() {
        val context = Robolectric.buildActivity(Activity::class.java).get().localized(AppLanguage.BAHASA_MELAYU)
        fun rows(kind: WidgetKind, list: List<OrderRecord> = orders) = widgetList(context, kind, list, today, isPrivate = false).rows

        val next = rows(WidgetKind.UPCOMING)
        assertEquals(listOf("b", "c", "d", "e"), next.map { it.orderId })
        assertEquals(listOf("Ahd 20", "Sel 22", "", "8 Jan"), next.map { it.top })
        assertEquals("Sarapan · 80 pax", next[0].title)
        assertEquals("Dewan Utama", next[0].detail)

        val narrow = widgetList(context, WidgetKind.UPCOMING, orders, today, isPrivate = false, isNarrow = true).rows
        assertEquals("80 pax · Sarapan", narrow[0].title)

        val answers = rows(WidgetKind.RESPOND, orders + orders[0].copy(id = "none", eventDateRaw = ""))
        assertEquals(listOf("a", "d", "e", "none"), answers.map { it.orderId })
        assertEquals("16" to "Dis", answers[0].top to answers[0].bottom)
        assertEquals("lepas tarikh · Nasi lemak, Mihun goreng…", answers[0].detail)
        assertEquals(listOf(true, false, false, false), answers.map { it.isLate })

        val priced = orders[2].copy(prices = mapOf("breakfast" to 9.0), totalAmount = 225.0)
        val open = rows(WidgetKind.SET_PRICE, orders.map { if (it.id == "c") priced else it })
        assertEquals(listOf("a", "d", "e"), open.map { it.orderId })
        assertEquals("16 Dis" to "Rab", open[0].top to open[0].bottom)

        assertEquals("Karipap, Kopi", menuBrief("Karipap,  Kopi "))
        assertEquals("Roti jala, Kari ayam…", menuBrief("Roti jala\nKari ayam\nTeh O"))
        assertEquals("Menara PjH", place(OrderRecord(id = "x", location = "Menara PjH, Presint 2")))
        assertEquals("", place(OrderRecord(id = "x", location = "Lokasi belum dinyatakan")))
    }

    /** Saves the picture and returns every text on it. */
    private fun draw(
        name: String,
        kind: WidgetKind,
        content: WidgetContent,
        language: AppLanguage = AppLanguage.BAHASA_MELAYU,
        isDark: Boolean = true,
        isPrivate: Boolean = false,
        look: WidgetLook = WidgetLook.default(kind),
        scene: WallpaperScene? = null,
        width: Int = 372,
        height: Int = 260,
    ): String {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val widget = object : GlanceAppWidget() {
            override val sizeMode = SizeMode.Exact
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
                WidgetScreen(kind, WidgetView(content, isDark, language, isPrivate), look, isLoading = false, today = today, scene)
            }
        }
        val views = runBlocking { widget.compose(activity, size = DpSize(width.dp, height.dp)) }
        val (w, h) = width * 2 to height * 2
        // Lists are filled only inside a widget host.
        val parent = AppWidgetHostView(activity)
        activity.setContentView(parent, FrameLayout.LayoutParams(w, h))
        parent.addView(views.apply(activity, parent))
        repeat(3) {
            Shadows.shadowOf(activity.mainLooper).idle()
            parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            parent.layout(0, 0, w, h)
            lists(parent).forEach { it.isVerticalScrollBarEnabled = false }
        }
        val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        parent.draw(Canvas(picture))
        File("build/screens").mkdirs()
        File("build/screens/widget-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return views(parent).filterIsInstance<TextView>().joinToString("\n") { it.text }
    }

    private fun views(view: View): List<View> =
        listOf(view) + ((view as? ViewGroup)?.let { group -> (0 until group.childCount).flatMap { views(group.getChildAt(it)) } }.orEmpty())

    private fun lists(view: View) = views(view).filterIsInstance<ListView>()
}
