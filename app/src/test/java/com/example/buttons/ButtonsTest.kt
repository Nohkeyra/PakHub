package com.example.buttons

import org.junit.Assert.assertNotEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.runtime.mutableStateOf
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.platform.ViewRootForTest
import java.io.File
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import com.example.core.auth.findActivity
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.LocationSuggestionDto
import com.example.data.remote.OperationsApi
import com.example.data.repository.AdminActionResult
import com.example.data.repository.BookingRepository
import com.example.data.repository.MenuLoad
import com.example.data.repository.SubmitOrderResult
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.domain.booking.MenuDish
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.PdfViewerUiState
import com.example.feature.welcome.GuestArea
import com.example.navigation.WawasanAppShell
import com.example.ui.BookingViewModel
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy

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
    private val base = OrderRecord(
        id = "o1", userId = "u", to = "Contoh Sdn Bhd", name = "Ahmad", email = "ahmad@example.com",
        contact = "0123456789", billingAddress = "Putrajaya", location = "Menara Contoh",
        eventDateRaw = "2099-01-06", time = "12:30", quantity = 60, meals = listOf("lunch"),
        preparationType = "meal_box", quoteNo = "QT990001", status = OrderStatus.PENDING, rawStatus = "pending",
        menu = "Tengahari: Ayam",
    )
    private val invoiced = base.copy(
        id = "o2", to = "Dua Sdn Bhd", status = OrderStatus.BILLED, rawStatus = "billed",
        officialInvoiceNo = "RW990001", totalAmount = 900.0, billedAt = "2098-12-01",
    )

    // --- helpers ---

    private fun button(text: String): SemanticsMatcher = hasText(text) and hasClickAction()

    private var shownTheme: AppThemeMode? = null

    private fun press(text: String) {
        val node = compose.onAllNodes(button(text)).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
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

    private fun openShell(
        isAdmin: Boolean,
        orders: List<OrderRecord> = listOf(base, invoiced),
        theme: AppThemeMode = AppThemeMode.DARK,
    ) {
        val container = TestContainer(compose.activity.applicationContext)
        compose.setContent {
            Themed(theme) { Shell(container, isAdmin, orders) }
        }
        compose.waitForIdle()
    }

    /** Saves the window that holds [tag]; a sheet has a window of its own. */
    private fun save(name: String, tag: String) {
        compose.waitForIdle()
        val root = compose.onNodeWithTag(tag).fetchSemanticsNode().root as ViewRootForTest
        compose.runOnUiThread {
            val view = root.view.rootView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            File("build/screens").mkdirs()
            File("build/screens/$name.jpg").outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 70, it) }
        }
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
        listOf("dashboard", "booking", "documents", "calendar", "settings").forEach { tab(it); switches(it) }
        val tools = listOf("Profil", "Invois disatukan", "Payment advice", "Pelanggan", "Urus menu", "Semakan server")
        tools.forEach { tool ->
            tab("settings")
            compose.onNodeWithTag("settings_screen").performScrollToNode(button(tool))
            press(tool)
            switches(tool)
            back()
        }
    }

    @Test
    fun `pictures of the documents in the dark theme`() = documentPictures(AppThemeMode.DARK, "gelap")

    @Test
    fun `pictures of the documents in the light theme`() = documentPictures(AppThemeMode.LIGHT, "cerah")

    private fun documentPictures(theme: AppThemeMode, suffix: String) {
        openShell(isAdmin = true, theme = theme)
        tab("documents")
        save("20-dokumen-$suffix", "documents_list")
        compose.onNodeWithTag("order_card_o2").performClick()
        save("21-tempahan-$suffix", "sheet_open_invoice_pdf_button")
        compose.onNodeWithTag("order_delete").performScrollTo()
        save("22-tempahan-bawah-$suffix", "order_delete")
        press("Tutup")
        tab("settings")
        pressInList("settings_screen", "Pelanggan")
        save("23-pelanggan-$suffix", "nav_settings")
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
        tab("booking"); sees("Untuk acara yang mana?")
        tab("documents"); sees("Contoh Sdn Bhd")
        tab("calendar"); sees("Tempah tarikh ini")
        tab("settings")
        mapOf(
            "Profil" to "Nama penuh",
            "Invois disatukan" to "Syarikat, alamat, e-mel dan PIC yang sama",
            "Pelanggan" to "Pelanggan",
            "Urus menu" to "Tambah hidangan",
            "Semakan server" to "Semak semula",
        ).forEach { (row, expected) ->
            pressInList("settings_screen", row)
            sees(expected)
            compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            compose.onNodeWithTag("settings_screen").assertExists()
        }
        tab("dashboard")
        compose.onNodeWithTag("dashboard_list").assertIsDisplayed()
    }

    @Test
    fun `admin home leads to the work that waits`() {
        openShell(isAdmin = true)
        sees("Tiada acara hari ini.")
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
    fun `admin order buttons reach the server actions`() {
        openShell(isAdmin = true)
        tab("documents")
        compose.onNodeWithTag("order_card_o1").performClick()
        compose.onNodeWithTag("admin_status_chip_rejected").performScrollTo().performClick()
        sees("Kenapa tolak tempahan ini?")
        press("Batal")

        compose.onNodeWithTag("order_card_o2").performClick()
        compose.onNodeWithTag("sheet_open_invoice_pdf_button").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.onNodeWithTag("admin_email_invoice_button").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("order_card_o2").performClick()
        compose.onNodeWithTag("admin_stage_otw_button").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("pdf o2", "email o2", "stage o2 on_the_way"), calls)
    }

    @Test
    fun `customer books, reorders, cancels and reminds`() {
        openShell(isAdmin = false, orders = listOf(base))
        compose.onNodeWithTag("home_book").performClick()
        compose.waitForIdle()
        sees("Untuk acara yang mana?")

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
        sees("1 hidangan dipilih")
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
        sees("1 hidangan dipilih")
        compose.onNodeWithTag("booking_preview").performClick()
        compose.waitForIdle()
        sees("Pratonton tempahan")
        // Without a graphics chip the box itself stays empty; the button must work all the same.
        press("Tutup kotak")
        press("Buka kotak")
        sees("Tutup kotak")
        compose.onNodeWithTag("box_stage").performClick()
        compose.waitForIdle()
        sees("Buka kotak")
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        compose.waitForIdle()
        compose.onNodeWithTag("box_stage").assertDoesNotExist()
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
    fun `guest opens the menu and the sign-in page`() {
        startFirebase()
        val container = TestContainer(compose.activity.applicationContext)
        compose.setContent {
            Themed { GuestArea(container, AppThemeMode.DARK, AppLanguage.BAHASA_MELAYU, { calls += "theme" }, { calls += "language" }, {}) }
        }
        press("English")
        press("Cerah")
        assertEquals(listOf("language", "theme"), calls)
        compose.onNodeWithTag("welcome_book").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("booking_step_1").assertExists()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("welcome_sign_in").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("email_auth_submit").assertExists()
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
    private fun Shell(container: AppContainer, isAdmin: Boolean, orders: List<OrderRecord>) {
        val booking = remember { BookingViewModel("u", container.bookingRepository, container.bookingDraftStore) }
        val bookingState by booking.state.collectAsState()
        WawasanAppShell(
            container = container,
            onBookFrom = booking::startFrom,
            requestedOrderId = requested,
            onRequestedOrderOpened = { requested = null },
            session = AuthenticatedSession(
                "u", "Ahmad", "ahmad@example.com", true, null,
                if (isAdmin) AdminVerificationState.AdminVerified(false) else AdminVerificationState.NotAdmin,
            ),
            backendHealth = BackendHealthState.Unknown,
            ordersState = remember { LiveDataState.Ready(orders) },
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
            actionFeedback = null,
            isSigningOut = false,
            signOutAllError = false,
            themeMode = AppThemeMode.DARK,
            language = AppLanguage.BAHASA_MELAYU,
            onSelectTheme = {}, onSelectLanguage = {}, onToggleLanguage = {},
            onRetryVerifyRole = {}, onCheckBackendHealth = {}, onRetryFirestoreSync = {}, onRefreshPaymentAdvice = {},
            onMarkPaymentAdviceReviewed = {},
            onOpenOfficialPdf = { order, _, _ -> calls += "pdf ${order.id}" },
            onSwitchPdfLanguage = {}, onRetryPdfDownload = {}, onClosePdfViewer = {},
            onUpdateOrderStatus = { order, status -> calls += "status ${order.id} ${status.raw}" },
            onTogglePaymentStatus = { order, paid -> calls += "paid ${order.id} $paid" },
            onUpdateDeliveryStage = { order, stage -> calls += "stage ${order.id} $stage" },
            onOpenEmailComposer = { calls += "email ${it.id}" },
            onPrepareEmailPreview = { _, _, _, _ -> }, onInspectEmailPreviewPdf = { _, _, _ -> },
            onConfirmSendEmail = { _, _ -> }, onDismissEmailPreview = {},
            onSendWhatsapp = { order, _, _ -> calls += "whatsapp ${order.id}" },
            onRequestCancellation = { calls += "cancel ${it.id}" },
            onRemindRestaurant = { calls += "remind ${it.id}" },
            onDismissFeedback = {}, onSignOutCurrentDevice = {}, onSignOutAllDevices = {}, onDismissSignOutAllError = {},
        )
    }

    /** The real container, except that nothing can reach the production server. */
    private class TestContainer(context: Context) : AppContainer by DefaultAppContainer(context) {
        override val operationsApi: OperationsApi = Proxy.newProxyInstance(
            OperationsApi::class.java.classLoader,
            arrayOf(OperationsApi::class.java),
        ) { _, method, _ -> error("Offline: ${method.name}") } as OperationsApi

        override val bookingRepository: BookingRepository = object : BookingRepository {
            private val menu = listOf(MenuDish("ayam", nameBm = "Ayam", nameEn = "Chicken", category = "lunch", image = "/assets/dishes/cutouts/ayam_masak_merah.webp"))
            override suspend fun loadBundledMenu() = menu
            override suspend fun loadMenu() = MenuLoad(menu, isFallback = false)
            override suspend fun submitOrder(request: CreateOrderRequestDto) = SubmitOrderResult.Unconfirmed("offline")
            override suspend fun sendQuotation(orderId: String, email: String, name: String, lang: String): String? = null
            override suspend fun searchLocations(query: String) = emptyList<LocationSuggestionDto>()
            override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
            override suspend fun sendVerificationEmail() = false
            override suspend fun requestCancellation(orderId: String) = AdminActionResult.Success(Unit)
            override suspend fun remindRestaurant(orderId: String) = AdminActionResult.Success(Unit)
        }
    }
}
