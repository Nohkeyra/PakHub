package com.example.buttons

import com.example.feature.menuadmin.DishPictureField
import com.example.domain.booking.UploadedPicture
import android.appwidget.AppWidgetManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutManagerCompat
import coil.Coil
import coil.ImageLoader
import com.example.core.auth.EmailCodeCheck
import com.example.core.auth.EmailCodeProblem
import com.example.core.auth.EmailCodeRequest
import com.example.core.auth.EmailCodeSending
import com.example.core.auth.EmailCodes
import com.example.core.auth.findActivity
import com.example.core.designsystem.SwipeAction
import com.example.core.designsystem.SwipeActions
import com.example.core.diagnostics.Delivery
import com.example.core.diagnostics.ReportOutbox
import com.example.core.diagnostics.SelfTest
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.core.preferences.UiPreferences
import com.example.data.local.NoteDraft
import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.SessionCountDto
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.InboxMessageDto
import com.example.data.remote.LocationSuggestionDto
import com.example.data.remote.OperationsApi
import com.example.data.repository.AdminActionRepository
import com.example.data.repository.AdminActionResult
import com.example.data.repository.BookingRepository
import com.example.data.repository.CollectorSubmission
import com.example.data.repository.MenuLoad
import com.example.data.repository.SubmitOrderResult
import com.example.data.repository.SupportingPdf
import com.example.data.repository.WeatherRepository
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.MenuDish
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.PdfViewerUiState
import com.example.domain.model.PickedPlace
import com.example.domain.model.SavedLocation
import com.example.feature.booking.BookingDetailsStep
import com.example.feature.booking.CompanyField
import com.example.feature.booking.PlaceChoices
import com.example.feature.calendar.CalendarScreen
import com.example.feature.calendar.NoteActions
import com.example.feature.documents.CancelOrderChoices
import com.example.feature.documents.CollectorForm
import com.example.feature.home.CustomerHomeScreen
import com.example.feature.inbox.InboxBell
import com.example.feature.inbox.InboxScreen
import com.example.feature.profile.SavedLocationActions
import com.example.feature.profile.SavedLocationForm
import com.example.feature.profile.SavedLocationsSection
import com.example.feature.welcome.GuestArea
import com.example.looks.assertReadable
import com.example.looks.keep
import com.example.navigation.AppPlace
import com.example.navigation.AppShortcuts
import com.example.navigation.WawasanAppShell
import com.example.ui.AdminFeedbackMessage
import com.example.ui.BookingViewModel
import com.example.ui.CalendarUiState
import com.example.ui.InboxUiState
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.MenuAdminViewModel
import com.example.ui.NoteConflict
import com.example.ui.PlaceActions
import com.example.ui.PlaceSearch
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import com.example.widget.RespondWidgetReceiver
import com.example.widget.UpcomingOrdersWidgetReceiver
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.squareup.moshi.Moshi
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens the real navigation with an offline server and presses the buttons one by one.
 * A crash, a dead button or a wrong destination fails the test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class ButtonsTest {

    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val calls = mutableListOf<String>()
    private var requested by androidx.compose.runtime.mutableStateOf<String?>(null)
    private var place by androidx.compose.runtime.mutableStateOf<AppPlace?>(null)
    private var feedback by androidx.compose.runtime.mutableStateOf<AdminFeedbackMessage?>(null)
    private val base = OrderRecord(
        id = "o1", userId = "u", to = "Contoh Sdn Bhd", name = "Ahmad", email = "ahmad@example.com",
        contact = "0123456789", billingAddress = "Putrajaya", location = "Menara Contoh",
        eventDateRaw = "2099-01-06", time = "12:30", quantity = 60, meals = listOf("lunch"),
        preparationType = "meal_box", quoteNo = "QT990001", status = OrderStatus.PENDING, rawStatus = "pending",
        menu = "Tengahari: Ayam", latitude = 2.93, longitude = 101.69,
    )
    private val invoiced = base.copy(
        id = "o2", to = "Dua Sdn Bhd", email = "ahmad@example.com", financeEmail = "kewangan@example.com", status = OrderStatus.BILLED, rawStatus = "billed",
        officialInvoiceNo = "RW990001", totalAmount = 900.0, billedAt = "2098-12-01",
    )

    // --- helpers ---

    private fun button(text: String): SemanticsMatcher = hasText(text) and hasClickAction()

    private var shownTheme: AppThemeMode? = null
    private var preferences by mutableStateOf(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU))
    private var lastDraft: BookingDraft? = null

    private fun press(text: String) {
        val node = compose.onAllNodes(button(text)).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    /** The back gesture of the phone, which goes to the window in front. */
    private fun phoneBack() {
        val window = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog
        compose.runOnUiThread { window.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Presses an action behind "More" on the open order. */
    private fun more(tag: String) {
        compose.waitForIdle()
        compose.onNodeWithTag("order_more").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun tab(name: String) {
        compose.onNodeWithTag("nav_$name").performClick()
        compose.waitForIdle()
    }

    private fun pressInList(listTag: String, text: String) {
        compose.onNodeWithTag(listTag).performScrollToNode(button(text))
        press(text)
    }

    private fun sees(text: String) = compose.onAllNodes(hasText(text)).onFirst().assertExists()

    private fun back() {
        compose.onAllNodes(hasContentDescription("Kembali") and hasClickAction()).onFirst().performClick()
        compose.waitForIdle()
    }

    @Test
    fun `an account that cannot be checked can try again or leave`() {
        openShell(isAdmin = false, role = AdminVerificationState.BackendUnreachable)
        press("Cuba lagi")
        press("Log keluar (peranti ini)")
        assertTrue("sign out" in calls)
    }

    private fun openShell(
        isAdmin: Boolean,
        orders: List<OrderRecord> = listOf(base, invoiced),
        theme: AppThemeMode = AppThemeMode.DARK,
        role: AdminVerificationState? = null,
        deleted: List<OrderRecord> = emptyList(),
    ) {
        val container = TestContainer(compose.activity.applicationContext, calls)
        compose.setContent {
            Themed(theme) { Shell(container, isAdmin, orders, role, deleted) }
        }
        compose.waitForIdle()
    }

    private fun savePage(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
        }
        compose.assertReadable(name)
    }

    /** Saves the window that holds [tag]; a sheet has a window of its own. */
    private fun save(name: String, tag: String) {
        compose.waitForIdle()
        val root = compose.onNodeWithTag(tag).fetchSemanticsNode().root as ViewRootForTest
        compose.runOnUiThread {
            val view = root.view.rootView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
                picture.keep(name)
        }
        compose.assertReadable(name)
    }

    /** The profile and the guest pages ask Firebase who is signed in. */
    private fun startFirebase() {
        val app = compose.activity.applicationContext
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("test").setProjectId("test").build(),
            )
        }
    }

    // --- tests ---

    @Test
    fun `swiping a card to payment asks first`() {
        openShell(isAdmin = true)
        tab("documents")
        fun card() = compose.onNodeWithTag("order_card_o2")
        compose.onNodeWithTag("documents_list").performScrollToNode(hasTestTag("order_card_o2"))
        card().performTouchInput { swipe(center, center + Offset(40.dp.toPx(), 0f), 300) }
        compose.waitForIdle()
        compose.onAllNodesWithTag("admin_confirm_dialog_ok").assertCountEquals(0)

        card().performTouchInput { swipe(center, center - Offset(170.dp.toPx(), 0f), 300) }
        compose.waitForIdle()
        assertTrue("payment waits for a second press", calls.isEmpty())
        compose.onNodeWithTag("admin_confirm_dialog_ok").performClick()
        compose.waitForIdle()
        assertEquals(listOf("paid o2 true"), calls)
    }

    @Test
    fun `a pressed button waits for the server and only then says it is done`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        // An older message is not the answer to this press.
        feedback = AdminFeedbackMessage("Lama", isError = false, id = 1)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val otw = compose.onNodeWithTag("admin_stage_otw_button")
        otw.performClick()
        compose.mainClock.advanceTimeBy(600)
        assertTrue("another day asks first", calls.isEmpty())
        compose.onNode(button("Dalam perjalanan") and !hasTestTag("admin_stage_otw_button")).performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        assertEquals(listOf("stage o2 on_the_way"), calls)
        otw.assertIsNotEnabled()
        otw.assert(!hasText("Dalam perjalanan"))

        feedback = AdminFeedbackMessage("Siap", isError = false, id = 2)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        otw.assert(hasText("Dalam perjalanan"))
        save("26-butang-siap", "admin_stage_otw_button")
        compose.mainClock.advanceTimeBy(2_000)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onAllNodesWithTag("admin_stage_otw_button").assertCountEquals(0)
    }

    @Test
    fun `a refused action never shows a tick and the order can be pressed again`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("documents_list").performScrollToNode(hasTestTag("order_card_o2"))
        compose.onNodeWithTag("order_card_o2").performTouchInput { swipe(center, center - Offset(170.dp.toPx(), 0f), 300) }
        compose.waitForIdle()
        compose.onNodeWithTag("admin_confirm_dialog_ok").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("admin_confirm_dialog_ok").assertIsNotEnabled()
        feedback = AdminFeedbackMessage.failed(AdminActionResult.Failure("x", 500))
        compose.waitForIdle()
        compose.onAllNodesWithTag("admin_confirm_dialog_ok").assertCountEquals(0)
        compose.onNodeWithTag("order_card_o2").assertIsDisplayed().performClick()
        compose.waitForIdle()
        more("admin_toggle_payment_button")
        compose.waitForIdle()
        compose.onNodeWithTag("admin_confirm_dialog_ok").assertIsEnabled()
    }

    @Test
    fun `search and filters stay on top of a long list, dark`() = longList(AppThemeMode.DARK, "gelap")

    @Test
    fun `search and filters stay on top of a long list, light`() = longList(AppThemeMode.LIGHT, "cerah")

    @Test
    fun `with very large letters the filter goes under the search`() {
        Settings.System.putFloat(compose.activity.contentResolver, Settings.System.FONT_SCALE, 2f)
        openShell(isAdmin = true)
        tab("documents")
        fun place(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        assertTrue(place("documents_filter").top >= place("documents_search_input").bottom)
        compose.onNodeWithTag("documents_filter").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("documents_filter_quotations").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("documents_filter").assert(hasText("Sebut harga"))
    }

    private fun withData(): List<OrderRecord> {
        val today = com.example.domain.calendar.CalendarMonth.todayKey()
        val order = base.copy(quoteNo = "", status = OrderStatus.APPROVED, rawStatus = "approved", eventDateRaw = today, meals = listOf("lunch"), menu = "Tengahari: Ayam Masak Merah, Nasi Putih")
        fun bill(id: String, no: String, rm: Double) = order.copy(
            id = id, eventDateRaw = "2026-11-18", officialInvoiceNo = no, totalAmount = rm, status = OrderStatus.BILLED, rawStatus = "billed",
            billedAt = "2026-11-20T04:00:00.000Z", billedAtRaw = "2026-11-20T04:00:00.000Z", deliveryStage = "delivered",
        )
        return listOf(
            order.copy(id = "k1", quantity = 120, time = "12:30"), order.copy(id = "k2", to = "Contoh Gas Sdn Bhd", quantity = 45, time = "13:00"),
            order.copy(id = "n1", status = OrderStatus.PENDING, rawStatus = "pending"),
            bill("u1", "RW260041", 5920.0), bill("u2", "RW260052", 2400.0),
        )
    }

    private fun sharedText(): String {
        val chooser = shadowOf(compose.activity).nextStartedActivity
        @Suppress("DEPRECATION")
        return chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)!!
    }

    private fun adminWithData(theme: AppThemeMode, suffix: String) {
        startFirebase()
        openShell(isAdmin = true, orders = withData(), theme = theme)
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_kitchen"))
        compose.onNodeWithTag("dashboard_kitchen").performClick()
        compose.waitForIdle()
        assertEquals(2, compose.onAllNodes(hasText("165")).fetchSemanticsNodes().size)
        save("60-dapur-$suffix", "kitchen")
        compose.onNodeWithTag("kitchen_share").performClick()
        assertTrue(sharedText().contains("Ayam Masak Merah: 165"))
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasText("Invois belum dibayar"))
        compose.onNodeWithText("Invois belum dibayar").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("debt_RW260041").performClick()
        compose.waitForIdle()
        save("61-hutang-$suffix", "debts")
        compose.onNodeWithTag("debt_share").performClick()
        assertTrue(sharedText().contains("RM 8,320.00"))
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        tab("documents")
        compose.onNodeWithTag("documents_list").performScrollToNode(hasTestTag("order_card_n1"))
        compose.onNodeWithTag("order_card_n1").performClick()
        compose.waitForIdle()
        save("62-luluskan-$suffix", "order_approve")
        compose.onNodeWithTag("order_approve").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_approve").assertDoesNotExist()
    }

    @Test
    fun `admin with orders, dark`() = adminWithData(AppThemeMode.DARK, "gelap")

    @Test
    fun `admin with orders, light`() = adminWithData(AppThemeMode.LIGHT, "cerah")

    private fun customerOwes(theme: AppThemeMode, suffix: String) {
        startFirebase()
        openShell(isAdmin = false, orders = withData(), theme = theme)
        compose.onNodeWithTag("customer_home").performScrollToNode(hasTestTag("home_unpaid"))
        compose.onNodeWithText("RM 8,320.00").assertExists()
        save("63-belum-bayar-$suffix", "home_unpaid")
        compose.onNodeWithTag("home_receipt").performClick()
        val link = shadowOf(compose.activity).nextStartedActivity.dataString.orEmpty()
        assertTrue(link, link.contains("60173157721") && link.contains("RW260041"))
        compose.onNodeWithTag("home_unpaid_RW260041").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sheet_open_invoice_pdf_button").assertExists()
    }

    @Test
    fun `a customer who owes sees it at home, dark`() = customerOwes(AppThemeMode.DARK, "gelap")

    @Test
    fun `a customer who owes sees it at home, light`() = customerOwes(AppThemeMode.LIGHT, "cerah")

    private fun longList(theme: AppThemeMode, suffix: String) {
        val many = (10..29).map { invoiced.copy(id = "o$it", to = "Syarikat $it Sdn Bhd", officialInvoiceNo = "RW9900$it") } +
            invoiced.copy(id = "road", to = "Atas Jalan Sdn Bhd", deliveryStage = "on_the_way", eventDateRaw = "2099-01-05")
        openShell(isAdmin = true, orders = many + base, theme = theme)
        tab("documents")
        val list = compose.onNodeWithTag("documents_list")
        fun top() = compose.onNodeWithTag("documents_bar").fetchSemanticsNode().boundsInRoot.top - list.fetchSemanticsNode().boundsInRoot.top
        val rest = top()
        assertTrue("the bar stands under the title", rest > 40f)
        save("27-dokumen-atas-$suffix", "documents_list")

        // A finger on the bar itself also moves the list.
        compose.onNodeWithTag("documents_bar").performTouchInput { swipe(center, center - Offset(0f, 700f), 400) }
        compose.waitForIdle()
        assertEquals(0f, top())
        hardwarePicture("28-dokumen-melekat-$suffix")

        compose.onNodeWithTag("documents_filter").performClick()
        compose.waitForIdle()
        save("27A-dokumen-tapis-$suffix", "documents_filter_pending")
        compose.onNodeWithTag("documents_filter_pending").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o1").assertIsDisplayed()
        compose.onNodeWithTag("documents_filter").assert(hasText("Menunggu"))
        save("27B-dokumen-menunggu-$suffix", "documents_list")
        compose.onNodeWithTag("documents_filter").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("documents_filter_all").performClick()
        compose.waitForIdle()
        list.performScrollToIndex(12)
        compose.onNodeWithTag("documents_search_input").performTextInput("RW990025")
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o25").assertIsDisplayed()
        compose.onNode(hasContentDescription("Padam carian") and hasClickAction()).performClick()
        compose.waitForIdle()
        list.performScrollToIndex(0)
        compose.waitForIdle()
        assertEquals(rest, top())

        // Coming back from another page keeps the place in the list.
        list.performScrollToNode(hasTestTag("order_card_o20"))
        tab("more")
        tab("documents")
        compose.onNodeWithTag("order_card_o20").assertIsDisplayed()
    }

    /** Blur exists only where the graphics chip draws, so this one does not use a plain canvas. */
    private fun hardwarePicture(name: String) {
        lateinit var picture: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            ImageReader.newInstance(view.width, view.height, PixelFormat.RGBA_8888, 1).use { reader ->
                val content = RenderNode("screen").apply { setPosition(0, 0, view.width, view.height) }
                view.draw(content.beginRecording())
                content.endRecording()
                val renderer = HardwareRenderer().apply {
                    setSurface(reader.surface)
                    setContentRoot(content)
                }
                renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                reader.acquireLatestImage().use { image ->
                    val plane = image.planes[0]
                    picture = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, view.height, Bitmap.Config.ARGB_8888)
                    picture.copyPixelsFromBuffer(plane.buffer)
                }
                renderer.destroy()
            }
        }
        picture.keep(name)
    }

    // Robolectric never gets idle while a dialog with a text field is open, so the WhatsApp dialog
    // and the form of a saved location are pressed outside their dialogs.
    @Test
    fun `a swipe acts only past the mark, and only on a side that has an action`() {
        var left by mutableStateOf<SwipeAction?>(null)
        compose.setContent {
            Themed {
                SwipeActions(SwipeAction(Icons.Outlined.Chat, "WhatsApp") { calls += "whatsapp" }, left, Modifier.testTag("swipe")) {
                    Text("Kad", Modifier.fillMaxWidth().height(80.dp))
                }
            }
        }
        fun swipeBy(distance: Dp) {
            compose.onNodeWithTag("swipe").performTouchInput { swipe(center, center + Offset(distance.toPx(), 0f), 300) }
            compose.waitForIdle()
        }
        swipeBy(60.dp)
        swipeBy((-170).dp)
        assertEquals(emptyList<String>(), calls)
        swipeBy(170.dp)
        left = SwipeAction(Icons.Outlined.Payments, "Dibayar") { calls += "paid" }
        swipeBy((-170).dp)
        assertEquals(listOf("whatsapp", "paid"), calls)
    }

    @Test
    fun `the documents tab counts what waits, for the restaurant only`() {
        openShell(isAdmin = true)
        compose.onNodeWithTag("nav_waiting", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("nav_documents").assert(hasStateDescription("1 tempahan menunggu"))
    }

    @Test
    fun `a customer repeats an old order from the first page`() {
        openShell(isAdmin = false, orders = listOf(base, base.copy(id = "o9", eventDateRaw = "2020-01-06", status = OrderStatus.COMPLETED)))
        compose.onAllNodesWithTag("nav_waiting", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("customer_home").performScrollToNode(hasTestTag("home_repeat_o9"))
        compose.onNodeWithTag("home_repeat_o9").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_1").assertExists()
        assertEquals("Menara Contoh", lastDraft?.location)
        assertEquals("", lastDraft?.date)
    }

    @Test
    fun `a company order asks for the person in charge and the boss, a private one for a name`() {
        var draft by mutableStateOf(BookingDraft(eventType = BookingEventType.OFFICE))
        compose.setContent {
            Themed {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                    BookingDetailsStep(draft, emptyMap(), PlaceSearch(), false, { draft = it(draft) }, Places { draft = it(draft) })
                }
            }
        }
        sees("Nama anda (PIC)")
        sees("Attn: nama ketua atau boss (pilihan)")
        sees("Kami e-mel mereka sekali untuk minta pengesahan.")
        compose.onNodeWithTag("booking_finance_email").performScrollTo().performTextInput("kewangan@example.com")
        assertEquals("kewangan@example.com", draft.financeEmail)
        draft = draft.copy(eventType = BookingEventType.PRIVATE)
        compose.waitForIdle()
        sees("Nama penuh")
        sees("E-mel untuk invois")
        compose.onAllNodesWithTag("booking_finance_email").assertCountEquals(0)
        compose.onAllNodes(hasText("Nama anda (PIC)")).assertCountEquals(0)
    }

    /** The real changes of the form, without a server. */
    private inner class Places(val edit: ((BookingDraft) -> BookingDraft) -> Unit) : PlaceActions {
        override fun searchLocation(text: String) { calls += "search $text" }
        override fun pickLocation(suggestion: LocationSuggestionDto) = edit { it.copy(location = suggestion.displayName, latitude = suggestion.lat, longitude = suggestion.lng) }
        override fun pickSavedLocation(location: SavedLocation) = edit { it.copy(location = location.address, locationDetails = location.details) }
        override fun typeLocation(text: String) = edit { it.copy(location = text, latitude = null, longitude = null) }
        override fun pickOnMap(place: PickedPlace) = edit { it.copy(location = place.text.orEmpty(), latitude = place.point.latitude, longitude = place.point.longitude) }
        override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
    }

    @Test
    fun `the map strip opens the map and shrinks once a place has a pin`() {
        var draft by mutableStateOf(BookingDraft(location = "Dewan Baru"))
        val actions = SavedLocationActions(emptyList(), {}, {})
        compose.setContent {
            Themed {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                    BookingDetailsStep(draft, emptyMap(), PlaceSearch(), false, { draft = it(draft) }, Places { draft = it(draft) }, savedLocations = actions)
                    SavedLocationsSection(actions)
                }
            }
        }
        button("Simpan lokasi ini").let { compose.onNode(it).assertExists() }
        button("Tambah lokasi").let { compose.onNode(it).assertExists() }
        compose.onAllNodesWithTag("map_change").assertCountEquals(0)
        compose.onNodeWithTag("map_pick").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("map_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("map_close").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("map_confirm").assertCountEquals(0)
        assertEquals("Dewan Baru", draft.location)
        draft = draft.copy(latitude = 2.9, longitude = 101.6)
        compose.waitForIdle()
        compose.onAllNodesWithTag("map_pick").assertCountEquals(0)
        compose.onNodeWithTag("map_change").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("map_confirm").assertExists()
    }

    // Robolectric never gets idle while a sheet with a text field is open, so its content is pressed without the sheet.
    @Test
    fun `a place comes from the saved ones, from the search or from the words typed`() {
        val office = SavedLocation("loc_1", "Pejabat", "Menara Contoh", "Aras 3")
        val found = LocationSuggestionDto(title = "Dewan Seri", displayName = "Dewan Seri, Presint 16", lat = 2.9, lng = 101.6)
        var draft by mutableStateOf(BookingDraft())
        var search by mutableStateOf(PlaceSearch())
        compose.setContent {
            Themed { PlaceChoices("", search, listOf(office), Places { draft = it(draft) }, onMap = { calls += "map" }, onDone = { calls += "done" }) }
        }
        compose.onNodeWithTag("saved_location_loc_1").performClick()
        assertEquals("Menara Contoh" to "Aras 3", draft.location to draft.locationDetails)
        compose.onNodeWithTag("place_map").performClick()
        compose.onNodeWithTag("place_search").performTextInput("Dewan Seri")
        compose.waitForIdle()
        compose.onAllNodesWithTag("saved_location_loc_1").assertCountEquals(0)
        search = PlaceSearch(isFailed = true)
        compose.waitForIdle()
        compose.onNodeWithTag("retry").performClick()
        compose.onNodeWithTag("place_typed").performClick()
        assertEquals("Dewan Seri", draft.location)
        search = PlaceSearch(listOf(found))
        compose.waitForIdle()
        compose.onNode(hasText("Dewan Seri").and(hasClickAction()).and(hasSetTextAction().not())).performClick()
        assertEquals(2.9, draft.latitude!!, 0.0)
        assertEquals(listOf("done", "map", "search Dewan Seri", "search Dewan Seri", "done", "done"), calls)
    }

    @Test
    fun `the form of a saved location changes and removes it`() {
        var location by mutableStateOf(SavedLocation(label = "", address = "Dewan Baru"))
        compose.setContent { Themed { SavedLocationForm(location, { location = it }, { calls += "remove" }) } }
        compose.onAllNodes(button("Padam lokasi ini")).assertCountEquals(0)
        compose.onNodeWithTag("location_label").performTextInput("Dewan")
        compose.waitForIdle()
        assertEquals("Dewan", location.label)
        location = location.copy(id = "loc_1")
        compose.waitForIdle()
        press("Padam lokasi ini")
        sees("Padam Dewan?")
        press("Batal")
        assertEquals(emptyList<String>(), calls)
        press("Padam lokasi ini")
        compose.onNodeWithTag("confirm").performClick()
        assertEquals(listOf("remove"), calls)
    }

    @Test
    fun `every page can switch between light and dark`() {
        startFirebase()
        openShell(isAdmin = true)
        fun switches(page: String) {
            val before = shownTheme
            compose.onAllNodesWithTag("theme_switch").assertCountEquals(1)
            compose.onNodeWithTag("theme_switch").performClick()
            compose.waitForIdle()
            assertNotEquals(page, before, shownTheme)
        }
        listOf("dashboard", "booking", "documents", "calendar", "more").forEach { tab(it); switches(it) }
        val tools = listOf("Invois konsolidasi", "Payment Advice", "Pelanggan", "Urus menu", "Kesihatan sistem")
        tools.forEach { tool ->
            tab("more")
            compose.onNodeWithTag("more_screen").performScrollToNode(button(tool))
            press(tool)
            switches(tool)
            back()
        }
    }

    private fun reachesEveryTab() {
        openShell(isAdmin = true)
        // A column without room squeezes its last child to nothing, so its height says whether it is there.
        listOf("booking", "documents", "calendar", "more", "dashboard").forEach { name ->
            compose.onNodeWithTag("nav_$name").also { runCatching { it.performScrollTo() } }.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            tab(name)
            compose.onNodeWithTag("nav_$name").assertIsSelected()
        }
    }

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun `a phone on its side reaches every page`() = reachesEveryTab()

    @Test
    @Config(qualifiers = "w640dp-h340dp-land-xhdpi")
    fun `a small phone on its side reaches every page`() = reachesEveryTab()

    @Test
    fun `pictures of the documents in the dark theme`() = documentPictures(AppThemeMode.DARK, "gelap")

    @Test
    fun `pictures of the documents in the light theme`() = documentPictures(AppThemeMode.LIGHT, "cerah")

    private fun documentPictures(theme: AppThemeMode, suffix: String) {
        openShell(isAdmin = true, theme = theme)
        tab("documents")
        save("20-dokumen-$suffix", "documents_list")
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("order_weather").fetchSemanticsNodes().isNotEmpty() }
        save("21-tempahan-$suffix", "sheet_open_invoice_pdf_button")
        compose.onNodeWithTag("order_details").performClick()
        save("22-tempahan-butiran-$suffix", "order_details")
        compose.onNodeWithTag("order_more").performScrollTo().performClick()
        save("23-tempahan-lagi-$suffix", "order_status")
        compose.onNodeWithTag("order_status").performClick()
        save("24-tempahan-status-$suffix", "admin_status_cancelled")
        phoneBack()
        compose.onNodeWithTag("order_status").assertExists()
        phoneBack()
        compose.onNodeWithTag("order_more").assertExists()
        phoneBack()
        compose.onNodeWithTag("order_card_o1").performClick()
        save("25-tempahan-baru-$suffix", "order_price")
        phoneBack()
        tab("more")
        pressInList("more_screen", "Pelanggan")
        save("28-pelanggan-$suffix", "nav_more")
    }

    @Test
    fun `translated screens still reach the activity`() {
        var found: android.app.Activity? = null
        var title = ""
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                val context = androidx.compose.ui.platform.LocalContext.current
                found = context.findActivity()
                title = context.getString(com.example.R.string.documents_title)
            }
        }
        compose.waitForIdle()
        assertEquals(compose.activity, found)
        assertEquals("Dokumen", title)
    }

    @Test
    fun `admin tabs and every row of the More menu open the right screen`() {
        openShell(isAdmin = true)
        tab("booking"); sees("Order")
        tab("documents"); sees("Contoh Sdn Bhd")
        tab("calendar"); sees("Tempah tarikh ini")
        tab("more")
        mapOf(
            "Invois konsolidasi" to "Syarikat, alamat, e-mel dan PIC yang sama",
            "Pelanggan" to "Pelanggan",
            "Urus menu" to "Tambah hidangan",
            "Kesihatan sistem" to "Semak semula",
            "Tetapan" to "Saiz tulisan",
            "Bantuan" to "WhatsApp restoran",
        ).forEach { (row, expected) ->
            pressInList("more_screen", row)
            // The server check answers from another thread.
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(expected)).fetchSemanticsNodes().isNotEmpty() }
            compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            compose.onNodeWithTag("more_screen").assertExists()
        }
        tab("dashboard")
        compose.onNodeWithTag("dashboard_list").assertIsDisplayed()
    }

    @Test
    fun `the picture of a dish is chosen, and what it contains is ticked`() {
        var dish by mutableStateOf(MenuDish("x", nameBm = "Aglio Olio", category = "lunch"))
        compose.setContent { Themed { DishPictureField(dish, english = false, isBusy = false, onChoose = { calls += "choose" }, onChange = { dish = it }) } }
        press("Pilih gambar berlatar biru")
        assertEquals(listOf("choose"), calls)
        dish = dish.copy(image = "/api/menu-pictures/0123456789abcdef01234567/menu.webp?rim=1017&of=1365")
        compose.waitForIdle()
        sees("Tukar gambar")
        for (name in listOf("Tepung gandum", "Telur")) compose.onNodeWithText(name).performClick()
        compose.waitForIdle()
        assertEquals(listOf("flour", "egg_raw"), UploadedPicture.read(dish.image)!!.has)
        compose.onNodeWithText("Telur").performClick()
        compose.waitForIdle()
        assertEquals(listOf("flour"), UploadedPicture.read(dish.image)!!.has)
    }

    @Test
    fun `app diagnostics is in Settings and its report reaches the admin`() {
        openShell(isAdmin = true)
        tab("more")
        pressInList("more_screen", "Tetapan")
        // The tag is on the frame around the list, and this row is below what is drawn first.
        compose.onNode(hasScrollAction() and hasAnyAncestor(hasTestTag("settings_screen"))).performScrollToNode(button("Diagnostik app"))
        press("Diagnostik app")
        press("Jalankan diagnostik")
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Laporan sudah sampai kepada admin.")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("report pakhub 11"), calls)
    }

    @Test
    fun `the bell of the customer opens the messages, and a message opens its order`() {
        openShell(isAdmin = false)
        compose.onNodeWithTag("home_inbox").assertExists().performClick()
        compose.waitForIdle()
        sees("Mesej")
        back()
        compose.onNodeWithTag("customer_home").assertExists()
    }

    @Test
    fun `a message leads to its order, unless that order is gone`() {
        val message = InboxMessageDto("m1", "o1", "Tempahan diluluskan", "Restoran menerima tempahan anda.", "2026-12-25T04:00:00.000Z", unread = true)
        val state = InboxUiState(listOf(message, message.copy(id = "m2", orderId = "gone", unread = false)), unread = 1)
        compose.setContent { Themed { InboxScreen(state, listOf(base), { calls += it.id }, onRetry = {}, onBack = {}) } }
        sees("25 Dis 26 · 12:00 PM")
        sees("Baharu")
        compose.onAllNodes(button("Lihat tempahan")).assertCountEquals(1)
        press("Lihat tempahan")
        assertEquals(listOf("o1"), calls)
    }

    @Test
    fun `a message from the restaurant is answered on its WhatsApp`() {
        val message = InboxMessageDto(
            "m1", "o1", "Mesej daripada restoran", "Boleh kami hantar 30 minit awal?\nTerima kasih.", "2026-12-25T04:00:00.000Z",
            unread = true, status = "message", orderNo = "QT990001",
        )
        val state = InboxUiState(listOf(message, message.copy(id = "m2", title = "Tempahan diluluskan", status = "approved")), unread = 1)
        compose.setContent { Themed { InboxScreen(state, listOf(base), {}, onRetry = {}, onBack = {}) } }
        compose.onAllNodesWithTag("inbox_reply").assertCountEquals(1)
        press("Balas di WhatsApp")
        val chat = shadowOf(compose.activity).nextStartedActivity.data!!
        assertEquals("/60173157721", chat.path)
        assertEquals("Salam, tentang tempahan QT990001: ", chat.getQueryParameter("text"))
    }

    @Test
    fun `the notification of a message opens the messages`() {
        openShell(isAdmin = false)
        place = AppPlace.INBOX
        compose.waitForIdle()
        sees("Mesej")
        assertEquals(null, place)
        back()
        compose.onNodeWithTag("customer_home").assertExists()
    }

    @Test
    fun `the message page opens from the order and says when it cannot load`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        more("order_message")
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("retry").fetchSemanticsNodes().isNotEmpty() }
        sees("Hantar mesej")
        sees("QT990001")
        compose.onNodeWithTag("retry").performClick()
        compose.onAllNodesWithTag("message_text").assertCountEquals(0)
        back()
        compose.onNodeWithTag("documents_list").assertExists()
    }

    @Test
    fun `a customer reaches the restaurant from More and from Help`() {
        openShell(isAdmin = false)
        tab("more")
        pressInList("more_screen", "WhatsApp restoran")
        assertEquals("https://wa.me/60173157721", shadowOf(compose.activity).nextStartedActivity.dataString)
        pressInList("more_screen", "Bantuan")
        press("WhatsApp restoran")
        assertEquals("https://wa.me/60173157721", shadowOf(compose.activity).nextStartedActivity.dataString)
    }

    @Test
    fun `a name that looks like a PETRONAS company is changed only by the customer`() {
        var company by mutableStateOf("Petronas Carigali")
        compose.setContent { Themed { CompanyField(company, { company = it }) } }
        compose.onAllNodesWithTag("company_code").assertCountEquals(0)
        press("PETRONAS CARIGALI SDN. BHD.")
        assertEquals("PETRONAS CARIGALI SDN. BHD.", company)
        sees("Kod PETRONAS: 0003")
    }

    @Test
    fun `admin home leads to the work that waits`() {
        openShell(isAdmin = true)
        sees("Tiada majlis hari ini.")
        press("Invois belum dibayar")
        sees("Dua Sdn Bhd")
        compose.onAllNodes(hasText("Contoh Sdn Bhd")).assertCountEquals(0)
        tab("dashboard")
        press("Tempahan menunggu")
        sees("Contoh Sdn Bhd")
        compose.onAllNodes(hasText("Dua Sdn Bhd")).assertCountEquals(0)
        tab("dashboard")
        compose.onNodeWithTag("dashboard_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("agenda_o1"))
        compose.onNodeWithTag("agenda_o1").performClick()
        compose.waitForIdle()
        sees("Tetapkan harga dan bil")
    }

    @Test
    fun `the booking button of the widget opens the booking`() {
        openShell(isAdmin = false)
        place = AppPlace.of("booking")
        compose.waitForIdle()
        sees("Order")
        assertEquals(null, place)
    }

    @Test
    fun `a long press on the icon leads to the calendar or the waiting orders`() {
        openShell(isAdmin = true)
        place = AppPlace.CALENDAR
        compose.waitForIdle()
        sees("Tempah tarikh ini")
        place = AppPlace.WAITING
        compose.waitForIdle()
        sees("Contoh Sdn Bhd")
        compose.onAllNodes(hasText("Dua Sdn Bhd")).assertCountEquals(0)
        assertEquals(null, place)
    }

    @Test
    fun `admin picks one of the three widgets`() {
        val widgets = shadowOf(AppWidgetManager.getInstance(compose.activity))
        widgets.setRequestPinAppWidgetSupported(true)
        openShell(isAdmin = true)
        tab("more")
        pressInList("more_screen", "Pasang widget")
        listOf("Order! Order!", "Respond", "Set Price").forEach { sees(it) }
        compose.onNodeWithTag("widget_add_respond").performClick()
        compose.waitForIdle()
        val respond = ComponentName(compose.activity, RespondWidgetReceiver::class.java)
        assertEquals(1, AppWidgetManager.getInstance(compose.activity).getAppWidgetIds(respond).size)
    }

    @Test
    fun `a customer adds the only widget at once`() {
        shadowOf(AppWidgetManager.getInstance(compose.activity)).setRequestPinAppWidgetSupported(true)
        openShell(isAdmin = false)
        tab("more")
        pressInList("more_screen", "Pasang widget")
        val upcoming = ComponentName(compose.activity, UpcomingOrdersWidgetReceiver::class.java)
        assertEquals(1, AppWidgetManager.getInstance(compose.activity).getAppWidgetIds(upcoming).size)
        compose.onNodeWithTag("widget_add_respond").assertDoesNotExist()
    }

    @Test
    fun `the icon offers only what the account can use`() {
        fun offered(places: List<AppPlace>, language: AppLanguage): List<String> {
            AppShortcuts.show(compose.activity, places, language)
            return ShortcutManagerCompat.getDynamicShortcuts(compose.activity).sortedBy { it.rank }.map { it.shortLabel.toString() }
        }
        assertEquals(listOf("Order menunggu", "Kalendar", "Tempah"), offered(AppPlace.forAdmin, AppLanguage.BAHASA_MELAYU))
        assertEquals(listOf("Order", "Documents"), offered(AppPlace.forCustomer, AppLanguage.ENGLISH))
        assertEquals(listOf("Tempah"), offered(AppPlace.forGuest, AppLanguage.BAHASA_MELAYU))
        assertEquals(null, AppPlace.of("../settings"))
    }

    @Test
    fun `a guest who asks for the booking lands in it`() {
        startFirebase()
        val container = TestContainer(compose.activity.applicationContext)
        var isRequested by mutableStateOf(true)
        compose.setContent {
            Themed {
                GuestArea(
                    container, preferences, {}, {}, {},
                    isBookingRequested = isRequested, onRequestedBookingOpened = { isRequested = false },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_1").assertExists()
        assertEquals(false, isRequested)
    }

    @Test
    fun `a widget row or a notification opens its own order`() {
        openShell(isAdmin = true)
        requested = "o1"
        compose.waitForIdle()
        sees("Tetapkan harga dan bil")
        assertEquals(null, requested)
    }

    @Test
    fun `admin sets a price from an order`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Tetapkan harga dan bil")
        compose.onNodeWithTag("pricing_submit").assertExists()
        back()
        compose.onNodeWithTag("documents_list").assertIsDisplayed()
    }

    @Test
    fun `the price page says so when the order was deleted meanwhile`() {
        val container = TestContainer(compose.activity.applicationContext)
        var orders by mutableStateOf(listOf(base, invoiced))
        compose.setContent { Themed { Shell(container, isAdmin = true, orders) } }
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Tetapkan harga dan bil")
        orders = listOf(invoiced)
        compose.waitForIdle()
        sees("Order ini dah tiada.")
        save("3E-order-dah-tiada", "order_page_empty")
        back()
        compose.onNodeWithTag("documents_list").assertIsDisplayed()
    }

    @Test
    fun `the form of a dish closes only when the server has the dish`() {
        startFirebase()
        val model = MenuAdminViewModel(TestContainer(compose.activity.applicationContext))
        val dish = MenuDish("", "Grilled Fish", "Ikan Bakar", price = 12.5, category = "lunch")
        model.edit(dish)
        model.save(dish)
        compose.waitUntil(5000) {
            shadowOf(Looper.getMainLooper()).idle()
            model.state.value.error != null
        }
        assertEquals(dish, model.state.value.editing)
        assertEquals(null, model.state.value.busyDishId)
        model.edit(null)
        assertEquals(null, model.state.value.error)
    }

    @Test
    fun `an invoice e-mail that may be lost is told to the admin only`() {
        openShell(isAdmin = true, orders = listOf(base, invoiced.copy(invoiceDeliveryStatus = "uncertain")))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        sees("E-mel invois tidak pasti sampai")
        save("29-emel-tidak-pasti", "order_email_problem")
        compose.onNodeWithTag("order_email_problem").performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Tanya pelanggan dahulu", substring = true)).assertExists()
        press("E-mel invois")
        assertEquals(listOf("email o2"), calls)
    }

    @Test
    fun `an invoice unpaid for 30 days offers its reminder to the admin only`() {
        val late = invoiced.copy(eventDateRaw = "2026-11-23", status = OrderStatus.COMPLETED, billedAtRaw = daysAgo(33))
        openShell(isAdmin = true, orders = listOf(late))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        sees("33 hari belum bayar. Hantar ingatan")
        save("29C-ingatan-bayaran", "order_payment_reminder")
        compose.onNodeWithTag("order_payment_reminder").performClick()
        compose.waitForIdle()
        assertEquals(listOf("reminder o2"), calls)
    }

    @Test
    fun `a reminder is not offered twice on one day`() {
        val late = invoiced.copy(eventDateRaw = "2026-11-23", status = OrderStatus.COMPLETED, billedAtRaw = daysAgo(33))
        openShell(isAdmin = true, orders = listOf(late.copy(paymentReminderStatus = "delivered", paymentReminderAt = daysAgo(0))))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        sees("33 hari belum bayar. Ingatan sudah dihantar")
        compose.onNodeWithTag("order_payment_reminder").assertIsNotEnabled()
    }

    private fun daysAgo(days: Int): String = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.ROOT)
        .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(System.currentTimeMillis() - days * 86_400_000L))

    @Test
    fun `admin opens the versions of an invoice`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        more("order_revisions")
        compose.waitForIdle()
        sees("RW990001")
        sees("Versi invois tidak dapat dimuatkan.")
        press("Cuba lagi")
        back()
        compose.onNodeWithTag("documents_list").assertIsDisplayed()
    }

    @Test
    fun `admin order buttons reach the server actions`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        more("order_status")
        compose.waitForIdle()
        compose.onNodeWithTag("admin_status_rejected").performClick()
        sees("Kenapa tolak tempahan ini?")
        sees("Tanpa sebab")
        press("Batal")

        compose.onNodeWithTag("order_card_o2").performClick()
        compose.onNodeWithTag("sheet_open_invoice_pdf_button").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o2").performClick()
        more("admin_email_invoice_button")
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o2").performClick()
        more("admin_stage_delivered_button")
        compose.waitForIdle()
        assertEquals(listOf("pdf o2", "email o2", "stage o2 delivered"), calls)
    }

    @Test
    fun `the admin decides on a request to cancel`() {
        openShell(isAdmin = true, orders = listOf(base.copy(status = OrderStatus.CANCEL_REQUESTED, rawStatus = "cancel_requested")))
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Jawab permintaan batal")
        sees("Apa keputusan anda?")
        compose.onNodeWithTag("cancel_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("cancel_keep_order").performScrollTo().performClick()
        compose.onNodeWithTag("cancel_confirm").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(listOf("server o1 approved null"), calls)
    }

    @Test
    fun `the admin can cancel an order that nobody asked to cancel`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        more("order_status")
        compose.waitForIdle()
        compose.onNodeWithTag("admin_status_cancelled").performClick()
        compose.waitForIdle()
        sees("Batalkan tempahan ini?")
        compose.onAllNodesWithTag("cancel_keep_order").assertCountEquals(0)
        compose.onNodeWithTag("cancel_without_charge").performScrollTo().performClick()
        compose.onNodeWithTag("cancel_confirm").assertIsDisplayed().performClick()
        compose.waitForIdle()
        sees("Batalkan tempahan Contoh Sdn Bhd?")
        assertTrue(calls.isEmpty())
        press("Kembali")
        assertTrue(calls.isEmpty())
        compose.onNodeWithTag("cancel_confirm").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("confirm").performClick()
        compose.waitForIdle()
        assertEquals(listOf("server o1 cancelled null"), calls)
    }

    @Test
    fun `just before the event the customer phones instead of asking`() {
        openShell(isAdmin = false, orders = listOf(base.copy(eventDateRaw = CalendarMonth.todayKey(), time = "00:00")))
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Minta batal")
        sees("Untuk batal dalam 10 jam sebelum majlis, telefon restoran.")
        press("Telefon restoran")
        assertEquals("+60178582642", shadowOf(compose.activity).nextStartedActivity.data?.schemeSpecificPart)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `the PETRONAS collector waits for the admin's own confirmation`() {
        var collector by mutableStateOf(CollectorSubmission())
        compose.setContent { Themed { CollectorForm(collector, leftOut = emptyList(), { edited, _ -> collector = edited }, { calls += "pick" }) } }
        assertFalse(collector.isConfirmed)
        compose.onNodeWithTag("collector_confirm").performClick()
        assertTrue(collector.isConfirmed)
        compose.onNodeWithTag("collector_add_pdf").performClick()
        assertEquals(listOf("pick"), calls)
    }

    @Test
    fun `an order on its way and on its own day is delivered with one press`() {
        openShell(isAdmin = true, orders = listOf(invoiced.copy(deliveryStage = "on_the_way")))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_rider").assertExists()
        compose.onNodeWithTag("order_call").performClick()
        val call = org.robolectric.Shadows.shadowOf(compose.activity).nextStartedActivity
        assertEquals("tel:0123456789", call.dataString)
        compose.onNodeWithTag("admin_stage_delivered_button").performClick()
        compose.waitForIdle()
        assertEquals(listOf("stage o2 delivered"), calls)
    }

    @Test
    fun `every action of the old order sheet is still there`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitForIdle()
        listOf(
            "admin_stage_otw_button", "sheet_open_invoice_pdf_button", "admin_whatsapp_invoice_button", "order_call", "order_rider",
        ).forEach { compose.onNodeWithTag(it).assertIsDisplayed() }
        compose.onNodeWithTag("order_more").performClick()
        compose.waitForIdle()
        listOf(
            "admin_stage_delivered_button", "admin_toggle_payment_button", "admin_email_invoice_button", "order_price",
            "order_revisions", "sheet_open_quotation_pdf_button", "order_reorder", "order_status", "order_message",
        ).forEach { compose.onNodeWithTag(it).assertExists() }
        // Each kind of action stands under its own name.
        listOf("Penghantaran", "Invois & bayaran", "Tempahan").forEach { compose.onNode(hasText(it) and isHeading()).assertExists() }
        // A debt stays on the list until it is paid or cancelled.
        compose.onAllNodesWithTag("order_delete").assertCountEquals(0)
        compose.onNodeWithTag("order_page_back").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_more").assertIsDisplayed()
    }

    @Test
    fun `pictures of the messages in the dark theme`() = inboxPictures(AppThemeMode.DARK, "gelap")

    @Test
    fun `pictures of the messages in the light theme`() = inboxPictures(AppThemeMode.LIGHT, "cerah")

    private fun inboxPictures(theme: AppThemeMode, suffix: String) {
        // The dish on the first page is there before the picture is taken.
        Coil.setImageLoader(ImageLoader.Builder(compose.activity).dispatcher(Dispatchers.Main.immediate).allowHardware(false).build())
        val news = InboxMessageDto("m1", "o1", "Tempahan diluluskan", "Restoran menerima tempahan anda.", "2026-12-25T04:00:00.000Z", unread = true)
        val known = news.copy(id = "m2", title = "Invois dihantar", body = "Invois RW990001 dihantar ke e-mel anda.", unread = false)
        var state by mutableStateOf(InboxUiState(emptyList()))
        var isHome by mutableStateOf(false)
        compose.setContent {
            Themed(theme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    if (isHome) {
                        CustomerHomeScreen("Ahmad", LiveDataState.Ready(listOf(base)), {}, {}, {}, {}, {}, inboxBell = { InboxBell(3) {} }, today = "2098-12-20", hour = 9)
                    } else {
                        InboxScreen(state, listOf(base), {}, {}, {})
                    }
                }
            }
        }
        savePage("32-mesej-kosong-$suffix")
        state = InboxUiState(listOf(news, known), unread = 1)
        savePage("32-mesej-baharu-$suffix")
        state = InboxUiState(listOf(news.copy(unread = false), known))
        savePage("32-mesej-dibaca-$suffix")
        isHome = true
        savePage("33-loceng-$suffix")
    }

    @Test
    fun `pictures of the answer to a request to cancel, dark`() = cancelPictures(AppThemeMode.DARK, "gelap")

    @Test
    fun `pictures of the answer to a request to cancel, light`() = cancelPictures(AppThemeMode.LIGHT, "cerah")

    @Test
    fun `pictures of the answer to a request to cancel, dark with double text`() = cancelPictures(AppThemeMode.DARK, "gelap-tulisan-200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `pictures of the answer to a request to cancel, light on a small phone`() = cancelPictures(AppThemeMode.LIGHT, "cerah-kecil")

    /** Drawn on a page: a sheet with a text field never comes to rest here. The charge is typed as the admin types it. */
    private fun cancelPictures(theme: AppThemeMode, suffix: String, textScale: Float = 1f) {
        Settings.System.putFloat(compose.activity.contentResolver, Settings.System.FONT_SCALE, textScale)
        val order = invoiced.copy(status = OrderStatus.CANCEL_REQUESTED, rawStatus = "cancel_requested")
        val given = mutableListOf<Long?>()
        compose.setContent {
            Themed(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    CancelOrderChoices(order, "2099-01-03", english = false, onCancelOrder = { given += it }, onKeepOrder = {})
                }
            }
        }
        savePage("34-jawab-batal-$suffix")
        compose.onNodeWithTag("cancel_confirm").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("cancel_with_charge").performScrollTo().performClick()
        sees("Invois lama dibatalkan.")
        compose.onNodeWithTag("cancel_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("cancel_charge_amount").assertIsFocused()
        compose.onNodeWithTag("cancel_charge_amount").performTextInput("250")
        savePage("35-caj-batal-$suffix")
        compose.onNodeWithTag("cancel_confirm").assertIsDisplayed().performClick()
        compose.waitForIdle()
        sees("Batalkan tempahan Dua Sdn Bhd, caj RM 250.00?")
        assertTrue(given.isEmpty())
        save("35A-sah-batal-$suffix", "confirm")
        compose.onNodeWithTag("confirm").performClick()
        compose.waitForIdle()
        assertEquals(listOf<Long?>(25_000L), given)
    }

    /** What is left of a small phone above its keyboard. */
    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `the charge and its button are both seen above the keyboard`() {
        val order = invoiced.copy(status = OrderStatus.CANCEL_REQUESTED, rawStatus = "cancel_requested")
        compose.setContent {
            Themed(AppThemeMode.LIGHT) {
                Surface(Modifier.fillMaxWidth().height(320.dp), color = MaterialTheme.colorScheme.surface) {
                    CancelOrderChoices(order, "2099-01-03", english = false, onCancelOrder = {}, onKeepOrder = {})
                }
            }
        }
        compose.onNodeWithTag("cancel_with_charge").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("cancel_charge_amount").assertIsDisplayed().performTextInput("250")
        compose.onNodeWithTag("cancel_confirm").assertIsDisplayed()
        savePage("35B-caj-atas-papan-kekunci")
    }

    @Test
    fun `pictures of the company list and the collector papers, dark`() = smallPartPictures(AppThemeMode.DARK, "gelap")

    @Test
    fun `pictures of the company list and the collector papers, light`() = smallPartPictures(AppThemeMode.LIGHT, "cerah")

    private fun smallPartPictures(theme: AppThemeMode, suffix: String) {
        val papers = CollectorSubmission(
            isConfirmed = true,
            files = listOf("Pesanan belian PO-1234.pdf", "Senarai kehadiran mesyuarat bahagian operasi 6 Januari.pdf").map { SupportingPdf(it, ByteArray(10)) },
        )
        var company by mutableStateOf("")
        var isCompany by mutableStateOf(true)
        compose.setContent {
            Themed(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(20.dp)) {
                        if (isCompany) CompanyField(company, { company = it }) else CollectorForm(papers, leftOut = listOf("Pelan dewan.jpg"), { _, _ -> }, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("booking_company").performTextInput("Petronas")
        savePage("36-cadangan-syarikat-$suffix")
        isCompany = false
        savePage("37-kolektor-pdf-$suffix")
    }

    @Test
    fun `customer sheet of a billed order, dark`() = customerSheet(AppThemeMode.DARK, "gelap")

    @Test
    fun `customer sheet of a billed order, light`() = customerSheet(AppThemeMode.LIGHT, "cerah")

    private fun customerSheet(theme: AppThemeMode, suffix: String) {
        openShell(isAdmin = false, theme = theme)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        compose.waitForIdle()
        listOf("order_remind", "sheet_open_quotation_pdf_button", "order_edit", "order_reorder", "order_cancel")
            .forEach { compose.onNodeWithTag(it).assertIsDisplayed() }
        save("30-pelanggan-menunggu-$suffix", "order_remind")
        phoneBack()
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitForIdle()
        listOf(
            "sheet_open_invoice_pdf_button", "sheet_open_quotation_pdf_button", "order_reorder", "order_cancel",
        ).forEach { compose.onNodeWithTag(it).assertIsDisplayed() }
        // Nothing to follow before the food leaves, and an unpaid invoice stays in the list.
        listOf("order_more", "order_track", "order_hide").forEach { compose.onAllNodesWithTag(it).assertCountEquals(0) }
        save("31-pelanggan-dibil-$suffix", "order_cancel")
        compose.onNodeWithTag("sheet_open_invoice_pdf_button").performClick()
        compose.waitForIdle()
        assertEquals(listOf("pdf o2"), calls)
    }

    @Test
    fun `customer books, reorders, cancels and reminds`() {
        openShell(isAdmin = false, orders = listOf(base))
        compose.onNodeWithTag("home_book").performClick()
        compose.waitForIdle()
        sees("Order")

        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        compose.onNodeWithTag("order_reorder").performScrollTo().performClick()
        compose.waitForIdle()
        // The old order fills the form: 60 pax for lunch.
        sees("Tengah hari · 60 pax")

        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Ingatkan restoran")
        compose.onNodeWithTag("order_card_o1").performClick()
        press("Minta batal")
        press("Minta batal")
        assertEquals(listOf("remind o1", "cancel o1"), calls)
    }

    @Test
    fun `a dish on the home screen starts a booking with that dish`() {
        openShell(isAdmin = false)
        compose.onNodeWithTag("customer_home").performScrollToNode(androidx.compose.ui.test.hasTestTag("home_dish_ayam"))
        compose.onNodeWithTag("home_dish_ayam").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_1").assertExists()
        compose.onNodeWithTag("booking_event_private").performScrollTo().performClick()
        compose.onNodeWithTag("booking_primary").performClick()
        compose.waitForIdle()
        compose.onNode(hasContentDescription("1 hidangan dipilih")).assertIsDisplayed()
    }

    @Test
    fun `booking buttons lead from the first step to the menu and back`() {
        openShell(isAdmin = false)
        tab("booking")
        compose.onNodeWithTag("booking_primary").performClick()
        sees("Pilih jenis majlis.")
        compose.onNodeWithTag("booking_event_private").performScrollTo().performClick()
        compose.onNodeWithTag("booking_meal_lunch").performScrollTo().performClick()
        compose.onNodeWithTag("booking_primary").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_2").assertExists()
        compose.onNodeWithTag("booking_menu_grid").performScrollToNode(androidx.compose.ui.test.hasTestTag("dish_ayam"))
        compose.onNodeWithTag("dish_ayam").performClick()
        compose.waitForIdle()
        compose.onNode(hasContentDescription("1 hidangan dipilih")).assertIsDisplayed()
        compose.onNodeWithTag("booking_preview").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_preview").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tutup").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_preview").assertDoesNotExist()
        // The card of the preview takes the dish out of the order, as the one of the menu does.
        compose.onNodeWithTag("booking_preview").performClick()
        press("Buang dari tempahan")
        compose.waitForIdle()
        compose.onNodeWithTag("order_preview").assertDoesNotExist()
        compose.onNodeWithTag("booking_preview").assertDoesNotExist()
        compose.onNodeWithTag("dish_ayam").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_primary").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_3").assertExists()
        back()
        compose.onNodeWithTag("booking_step_2").assertExists()
    }

    @Test
    fun `calendar date opens the booking form with that date`() {
        openShell(isAdmin = false)
        tab("calendar")
        compose.onAllNodes(hasContentDescription("Bulan seterusnya")).onFirst().performClick()
        compose.waitForIdle()
        press("Tempah tarikh ini")
        compose.onNodeWithTag("booking_step_1").assertExists()
    }

    @Test
    fun `the buttons of a calendar note`() {
        val date = "2099-01-06"
        val mine = CalendarNoteDto("u_$date", date, "Admin", "Bawa meja")
        val other = CalendarNoteDto("v_$date", date, "Pelanggan", "Pintu belakang")
        var state by mutableStateOf(CalendarUiState(month = CalendarMonth(2099, 1), selectedDate = date))
        val actions = NoteActions(
            edit = { calls += "edit $it" },
            save = { calls += "save" },
            discard = { calls += "discard" },
            delete = { calls += "delete ${it.id}" },
            replaceTheirs = { calls += "mine ${it.mine}" },
            keepTheirs = { calls += "theirs ${it.theirs}" },
            closeConflict = { calls += "close" },
        )
        compose.setContent {
            Themed { CalendarScreen(true, state, emptyList(), "u_$date", false, {}, {}, actions, {}, {}, { calls += "retry" }) }
        }
        fun see(tag: String) = compose.onNodeWithTag("calendar_screen").performScrollToNode(hasTestTag(tag))
        see("note_save")
        compose.onNodeWithTag("note_save").assertIsNotEnabled()
        state = state.copy(notesError = AdminActionResult.Failure("offline", null))
        compose.waitForIdle()
        see("retry")
        compose.onNodeWithTag("retry").performClick()
        assertEquals("retry", calls.last())
        // The own note stands in the field, where a change replaces it knowingly.
        state = state.copy(notes = listOf(mine, other), notesError = null)
        compose.waitForIdle()
        see("note_save")
        compose.onNodeWithTag("note_save").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("2 ")
        assertTrue(calls.last().startsWith("edit ") && "Bawa meja" in calls.last())
        press("Padam")
        assertTrue(calls.none { it.startsWith("delete") })
        compose.onNodeWithTag("confirm").performClick()
        assertEquals("delete v_$date", calls.last())
        // With a draft there is something to save or to take back, and that asks first.
        state = state.copy(drafts = mapOf(date to NoteDraft("2 meja", "Bawa meja")))
        compose.waitForIdle()
        see("note_save")
        compose.onNodeWithText("Belum disimpan").assertExists()
        compose.onNodeWithTag("note_save").performScrollTo().performClick()
        assertEquals("save", calls.last())
        press("Buang perubahan")
        assertEquals("save", calls.last())
        compose.onNodeWithTag("confirm").performClick()
        assertEquals("discard", calls.last())
        // Someone else changed the note: both texts are there, and either can stay.
        state = state.copy(conflict = NoteConflict(date, "3 kerusi", "2 meja"))
        compose.waitForIdle()
        compose.onNodeWithText("3 kerusi", substring = true).assertExists()
        compose.onNodeWithTag("confirm").performClick()
        assertEquals("mine 2 meja", calls.last())
        press("Guna nota terkini")
        assertEquals("theirs 3 kerusi", calls.last())
    }

    @Test
    fun `a paid invoice can be hidden by the customer`() {
        openShell(isAdmin = false, orders = listOf(invoiced.copy(paymentStatus = "paid")))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_hide").performClick()
        sees("Restoran tetap menyimpan rekodnya.")
        press("Batal")
    }

    @Test
    fun `the customer follows the food once it has left`() {
        openShell(isAdmin = false, orders = listOf(invoiced.copy(deliveryStage = "on_the_way")))
        tab("documents")
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_track").assertIsDisplayed()
    }

    @Test
    fun `an order the restaurant removed says so, dark`() = removedOrder(AppThemeMode.DARK, "gelap")

    @Test
    fun `an order the restaurant removed says so, light`() = removedOrder(AppThemeMode.LIGHT, "cerah")

    private fun removedOrder(theme: AppThemeMode, suffix: String) {
        openShell(isAdmin = false, orders = listOf(base.copy(deletedByAdmin = true), invoiced.copy(deletedByAdmin = true)), theme = theme)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").assert(hasText("Dibuang", substring = true))
        compose.onNodeWithTag("order_card_o2").assert(hasText("Dibuang", substring = true)).assert(!hasText("Belum bayar", substring = true))
        compose.onNodeWithTag("order_card_o1").performClick()
        compose.waitForIdle()
        sees("Restoran telah membuang tempahan ini. Tanya restoran jika anda masih memerlukannya.")
        listOf("order_remind", "order_edit", "order_cancel", "order_track").forEach { compose.onAllNodesWithTag(it).assertCountEquals(0) }
        listOf("order_reorder", "order_hide").forEach { compose.onNodeWithTag(it).assertIsDisplayed() }
        save("32-pelanggan-dibuang-$suffix", "order_hide")
    }

    @Test
    fun `a deleted order can come back, dark`() = deletedOrders(AppThemeMode.DARK, "gelap")

    @Test
    fun `a deleted order can come back, light`() = deletedOrders(AppThemeMode.LIGHT, "cerah")

    private fun deletedOrders(theme: AppThemeMode, suffix: String) {
        openShell(isAdmin = true, theme = theme, deleted = listOf(invoiced, base).map { it.copy(deletedByAdmin = true) })
        tab("more")
        pressInList("more_screen", "Tempahan dipadam")
        // The debt stands out, because it left the list of debts.
        compose.onAllNodes(hasText("Belum bayar")).assertCountEquals(1)
        savePage("38-tempahan-dipadam-$suffix")
        compose.onNodeWithTag("restore_o2").performClick()
        // Nothing reaches a server here, so the failure is said and the order stays in the list.
        val spoken = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        compose.waitUntil(5_000) { compose.onAllNodes(spoken).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasText("Tempahan dipulihkan")).assertCountEquals(0)
        compose.onNodeWithTag("restore_o2").assertExists()
        back()
        compose.onNodeWithTag("more_screen").assertIsDisplayed()
    }

    @Test
    fun `the customer's calendar tells only whether a day is taken, dark`() = customerCalendar(AppThemeMode.DARK, "gelap")

    @Test
    fun `the customer's calendar tells only whether a day is taken, light`() = customerCalendar(AppThemeMode.LIGHT, "cerah")

    private fun customerCalendar(theme: AppThemeMode, suffix: String) {
        // An older server still sends the real figures.
        val taken = mapOf("lunch" to SessionCountDto(4, 300), "breakfast" to SessionCountDto(2, 90))
        var state by mutableStateOf(
            CalendarUiState(CalendarMonth(2099, 1), "2099-01-06", mapOf("2099-01-06" to taken, "2099-01-08" to taken)),
        )
        compose.setContent {
            Themed(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CalendarScreen(false, state, emptyList(), "u_2099-01-06", false, {}, {}, NoteActions(), {}, {}, {})
                }
            }
        }
        sees("Ada tempahan")
        listOf("pax", "390", "300").forEach { compose.onAllNodes(hasText(it, substring = true)).assertCountEquals(0) }
        compose.onNodeWithContentDescription("8 Januari 2099, Ada tempahan").assertExists()
        compose.onNodeWithContentDescription("9 Januari 2099, Kosong").assertExists()
        compose.onAllNodesWithTag("note_save").assertCountEquals(0)
        savePage("39-kalendar-pelanggan-$suffix")
        state = state.copy(selectedDate = "2099-01-09")
        compose.waitForIdle()
        sees("Kosong")
    }

    @Test
    fun `an order action that fails says so, and TalkBack reads it`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        more("order_delete")
        compose.waitForIdle()
        compose.onNodeWithTag("confirm").performClick()
        // The sheet is closed by now, so the only text that speaks up is the message itself.
        val spoken = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        compose.waitUntil(5_000) { compose.onAllNodes(spoken).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasText("Tempahan dipadam")).assertCountEquals(0)
    }

    @Test
    fun `a guest runs app diagnostics and copies the result, and nothing is sent`() {
        startFirebase()
        val container = TestContainer(compose.activity.applicationContext, calls)
        compose.setContent { Themed { GuestArea(container, preferences, { preferences = it(preferences) }, {}, {}) } }
        compose.onNodeWithTag("welcome_settings").performClick()
        compose.waitForIdle()
        pressInList("settings_screen", "Diagnostik app")
        press("Jalankan diagnostik")
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Salin keputusan")).fetchSemanticsNodes().isNotEmpty() }
        press("Salin keputusan")
        sees("Disalin")
        val copied = compose.activity.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString()
        assertTrue(copied, copied.startsWith("Diagnostik app: Wawasan✘Order "))
        assertTrue(copied, copied.endsWith("Log masuk, Sesi, Data akaun anda: Tak diuji (Perlu log masuk)"))
        assertEquals(emptyList<String>(), calls)
        back()
        compose.onNodeWithTag("settings_screen").assertExists()
    }

    @Test
    fun `guest opens the menu and the sign-in page`() {
        startFirebase()
        val container = TestContainer(compose.activity.applicationContext)
        compose.setContent {
            Themed { GuestArea(container, preferences, { preferences = it(preferences) }, { calls += "language" }, {}) }
        }
        compose.onNodeWithTag("language_switch").performClick()
        assertEquals(listOf("language"), calls)
        compose.onNodeWithTag("theme_switch").performClick()
        compose.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, shownTheme)
        compose.onNodeWithTag("welcome_settings").performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasText("Notifikasi")).assertCountEquals(0)
        press("Kekalkan skrin menyala")
        assertTrue(preferences.keepsScreenOn)
        pressInList("settings_screen", "Bantuan")
        sees("WhatsApp restoran")
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_screen").assertExists()
        back()
        compose.onNodeWithTag("welcome_book").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_1").assertExists()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("welcome_sign_in").performClick()
        compose.waitForIdle()
        // Google, then a code by e-mail; the password is one tap away and back.
        compose.onNodeWithTag("google_sign_in_button").assertExists()
        compose.onNodeWithTag("email_code_submit").assertExists()
        compose.onNodeWithTag("auth_other_way").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("email_auth_submit").assertExists()
        compose.onNodeWithTag("auth_other_way").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("email_code_submit").assertExists()
        assertTrue(compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty())
    }

    @Composable
    private fun Themed(theme: AppThemeMode = AppThemeMode.DARK, content: @Composable () -> Unit) {
        var mode by remember { mutableStateOf(theme) }
        shownTheme = mode
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme(
                mode,
                onToggleTheme = { mode = if (mode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK },
                content = content,
            )
        }
    }

    @Composable
    private fun Shell(container: AppContainer, isAdmin: Boolean, orders: List<OrderRecord>, role: AdminVerificationState? = null, deleted: List<OrderRecord> = emptyList()) {
        val booking = remember { BookingViewModel("u", container.bookingRepository, container.bookingDraftStore) }
        val bookingState by booking.state.collectAsState()
        lastDraft = bookingState.draft
        WawasanAppShell(
            container = container,
            onBookFrom = booking::startFrom,
            requestedOrderId = requested,
            requestedPlace = place,
            onRequestedPlaceOpened = { place = null },
            onRequestedOrderOpened = { requested = null },
            session = AuthenticatedSession(
                "u", "Ahmad", "ahmad@example.com", true, null,
                role ?: if (isAdmin) AdminVerificationState.AdminVerified(false) else AdminVerificationState.NotAdmin,
            ),
            backendHealth = BackendHealthState.Unknown,
            ordersState = remember(orders) { LiveDataState.Ready(orders) },
            deletedOrders = deleted,
            presetsState = LiveDataState.Ready(emptyList()),
            profileState = LiveDataState.Ready(null),
            bookingState = bookingState,
            bookingActions = booking,
            pdfViewerState = PdfViewerUiState.Idle,
            emailPreviewState = InvoiceEmailPreviewUiState.Idle,
            paymentAdviceState = LiveDataState.Ready(emptyList()),
            reviewingAdviceId = null,
            unreviewedAdviceCount = 0,
            isActionRunning = false,
            actionFeedback = feedback,
            isSigningOut = false,
            signOutAllError = false,
            preferences = preferences,
            onChangePreferences = { preferences = it(preferences) },
            onRetryVerifyRole = {}, onCheckBackendHealth = {}, onRetryFirestoreSync = {}, onRefreshPaymentAdvice = {},
            onMarkPaymentAdviceReviewed = {},
            onOpenOfficialPdf = { order, _, _ -> calls += "pdf ${order.id}" },
            onSwitchPdfLanguage = {}, onRetryPdfDownload = {}, onClosePdfViewer = {},
            onUpdateOrderStatus = { order, status -> calls += "status ${order.id} ${status.raw}" },
            onTogglePaymentStatus = { order, paid -> calls += "paid ${order.id} $paid" },
            onUpdateDeliveryStage = { order, stage -> calls += "stage ${order.id} $stage" },
            onOpenEmailComposer = { calls += "email ${it.id}" },
            onOpenPaymentReminder = { order, _ -> calls += "reminder ${order.id}" },
            onPrepareEmailPreview = { _, _, _, _, _ -> }, onInspectEmailPreviewPdf = { _, _, _ -> },
            onConfirmSendEmail = { _, _ -> }, onDismissEmailPreview = {},
            onSendWhatsapp = { order, _, _ -> calls += "whatsapp ${order.id}" },
            onRequestCancellation = { calls += "cancel ${it.id}" },
            onRemindRestaurant = { calls += "remind ${it.id}" },
            onDismissFeedback = {}, onSignOutCurrentDevice = { calls += "sign out" }, onSignOutAllDevices = {}, onDismissSignOutAllError = {},
        )
    }

    /** The real container, except that nothing can reach the production server. */
    private class TestContainer(context: Context, calls: MutableList<String> = mutableListOf()) : AppContainer by DefaultAppContainer(context) {
        override val adminActionRepository: AdminActionRepository = Proxy.newProxyInstance(
            AdminActionRepository::class.java.classLoader,
            arrayOf(AdminActionRepository::class.java),
        ) { _, method, arguments ->
            if (method.name != "updateOrderStatus") error("Offline: ${method.name}")
            calls += "server ${arguments[0]} ${arguments[1]} ${arguments[2]}"
            AdminActionResult.Success(Unit)
        } as AdminActionRepository

        override val operationsApi: OperationsApi = Proxy.newProxyInstance(
            OperationsApi::class.java.classLoader,
            arrayOf(OperationsApi::class.java),
        ) { _, method, _ -> error("Offline: ${method.name}") } as OperationsApi

        /** The phone's checks, answered here: none reaches Firebase or a server. */
        override fun selfTestChecks(isGuest: Boolean): Map<String, suspend () -> SelfTest.Outcome> = SelfTest.GUEST_IDS.associateWith { id ->
            val check: suspend () -> SelfTest.Outcome = {
                when {
                    isGuest && id in SelfTest.ACCOUNT_IDS -> SelfTest.notTested(SelfTest.NEEDS_SIGN_IN)
                    id == "location" -> SelfTest.notTested("no-permission")
                    else -> SelfTest.pass
                }
            }
            check
        }

        override val reportOutbox = ReportOutbox(
            context.getSharedPreferences("test_reports", Context.MODE_PRIVATE), Moshi.Builder().build(), currentUid = { "u" },
        ) {
            calls += "report ${it.app} ${it.checks.size}"
            Delivery.DELIVERED
        }

        override val emailCodes = object : EmailCodes {
            override suspend fun send(email: String, lang: String) = EmailCodeSending.Failed(EmailCodeProblem.OFFLINE)
            override suspend fun check(request: EmailCodeRequest, code: String) = EmailCodeCheck.Failed(EmailCodeProblem.OFFLINE)
        }

        override val weatherRepository = WeatherRepository(
            OkHttpClient.Builder().addInterceptor { chain ->
                val sky = """{"properties":{"timeseries":[{"time":"2099-01-06T04:00:00Z","data":{"instant":{"details":{"air_temperature":28.7}},"next_1_hours":{"summary":{"symbol_code":"heavyrain"}}}}]}}"""
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(sky.toResponseBody()).build()
            }.build(),
            Moshi.Builder().build(), "test", now = { 4_071_355_200_000 },
        )

        override val bookingRepository: BookingRepository = object : BookingRepository {
            private val menu = listOf(MenuDish("ayam", nameBm = "Ayam", nameEn = "Chicken", category = "lunch", image = "/assets/dishes/cutouts/ayam_masak_merah.webp"))
            override suspend fun loadBundledMenu() = menu
            override suspend fun loadMenu() = MenuLoad(menu, isFallback = false)
            override suspend fun submitOrder(request: CreateOrderRequestDto) = SubmitOrderResult.Unconfirmed("offline")
            override suspend fun sendQuotation(orderId: String, email: String, name: String, lang: String): String? = null
            override suspend fun searchLocations(query: String) = emptyList<LocationSuggestionDto>()
            override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
            override suspend fun sendVerificationEmail() = false
            override suspend fun rememberBillingAddress(company: String, address: String) = Unit
            override suspend fun saveFinanceEmail(email: String, company: String, lang: String, isResend: Boolean) = AdminActionResult.Success(Unit)
            override suspend fun requestCancellation(orderId: String) = AdminActionResult.Success(Unit)
            override suspend fun remindRestaurant(orderId: String) = AdminActionResult.Success(Unit)
        }
    }
}
