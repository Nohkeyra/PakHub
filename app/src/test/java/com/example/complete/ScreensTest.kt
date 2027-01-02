package com.example.complete

import android.content.ClipboardManager
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import com.example.data.remote.DiagnosticReportDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.core.localization.localized
import com.example.core.diagnostics.SelfTest
import com.example.data.remote.CheckResultDto
import com.example.data.remote.DiagnosticReportsDto
import com.example.data.remote.ErrorCountDto
import com.example.data.remote.FailureCountDto
import com.example.data.remote.ReportSummaryDto
import com.example.data.remote.StoredReportDto
import com.example.data.remote.VersionCountDto
import com.example.feature.diagnostics.ReportState
import com.example.feature.diagnostics.SelfTestContent
import com.example.feature.more.UserReports
import com.example.core.preferences.TextSize
import com.example.core.preferences.UiPreferences
import com.example.data.remote.CalendarNoteDto
import com.example.data.local.NoteDraft
import com.example.feature.calendar.NoteActions
import com.example.ui.NoteConflict
import com.example.data.remote.FailedJobDto
import com.example.data.remote.InvoiceRevisionDto
import com.example.data.remote.PriceConflictDto
import com.example.data.remote.SessionCountDto
import com.example.data.repository.AppRelease
import com.example.data.repository.ReleaseNotes
import com.example.data.repository.Road
import com.example.data.repository.UpdateState
import com.example.domain.booking.MenuDish
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminDay
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.CustomerNotice
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.UserProfileRecord
import com.example.feature.billing.ConsolidatedScreen
import com.example.feature.billing.PricingInput
import com.example.feature.billing.PricingScreen
import com.example.feature.calendar.CalendarScreen
import com.example.feature.conflicts.ConflictsScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.delivery.PlacePages
import com.example.feature.delivery.TrackingPage
import com.example.feature.delivery.ridden
import com.example.feature.documents.RevisionsScreen
import com.example.feature.help.HelpScreen
import com.example.feature.home.CustomerHomeScreen
import com.example.feature.lock.LockScreen
import com.example.feature.menuadmin.DishFields
import com.example.feature.menuadmin.DishForm
import com.example.feature.menuadmin.MenuAdminScreen
import com.example.feature.more.FailedJobs
import com.example.feature.more.JobRetry
import com.example.feature.more.MoreMenu
import com.example.feature.more.MoreScreen
import com.example.feature.more.RetryFields
import com.example.feature.more.WidgetPicker
import com.example.feature.profile.ProfileScreen
import com.example.feature.settings.AccountSettings
import com.example.feature.settings.CustomerNotices
import com.example.feature.settings.SettingsScreen
import com.example.feature.update.UpdateOffer
import com.example.feature.welcome.WelcomeScreen
import com.example.looks.assertReadable
import com.example.looks.keep
import com.example.looks.waitForFiles
import com.example.ui.AccountUiState
import com.example.ui.CalendarUiState
import com.example.ui.ConflictsUiState
import com.example.ui.ConsolidatedUiState
import com.example.ui.MenuAdminUiState
import com.example.ui.MenuAdminViewModel
import com.example.ui.PlaceSearch
import com.example.ui.PricingUiState
import com.example.ui.RevisionsUiState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertTextEquals
import com.example.data.remote.InboxMessageDto
import com.example.data.remote.MessageRecipientDto
import com.example.data.remote.OrderMessageDto
import com.example.data.remote.OrderMessagesDto
import com.example.data.remote.SentOrderMessageDto
import com.example.data.repository.OrderMessageDrafts
import com.example.feature.documents.OrderMessageActions
import com.example.feature.documents.OrderMessageScreen
import com.example.feature.inbox.InboxScreen
import com.example.ui.InboxUiState
import com.example.ui.OrderMessageUiState
import com.example.ui.OrderMessageViewModel
import org.robolectric.Shadows.shadowOf
import java.io.File
import org.junit.Assert.assertEquals
import coil.Coil
import coil.ImageLoader
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollTo
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.domain.billing.FinanceAnswer
import com.example.domain.billing.FinanceOffice
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingMeal
import com.example.feature.booking.BookingDetailsStep
import com.example.feature.documents.AdminEmailPreviewDialog
import com.example.ui.InvoiceEmailPreviewUiState
import androidx.compose.foundation.layout.Arrangement
import com.example.feature.documents.InvoiceRecipientFields
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every new screen, saves a picture in `build/screens` and presses its main button. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class ScreensTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun drawImagesImmediately() {
        Coil.setImageLoader(ImageLoader.Builder(compose.activity).dispatcher(Dispatchers.Main.immediate).allowHardware(false).build())
    }

    private val order = OrderRecord(
        id = "a", to = "Contoh Sdn Bhd", name = "Ahmad", email = "ahmad@example.com", billingAddress = "Putrajaya",
        eventDateRaw = "2027-01-06", time = "12:30", quantity = 60, meals = listOf("breakfast", "lunch"),
        preparationType = "buffet", serviceChargeRate = 10.0, quoteNo = "QT270001", status = OrderStatus.PENDING, rawStatus = "pending",
    )

    @Test
    fun `the last price of the client fills in with one press`() {
        val now = order.copy(preparationType = "meal_box", menuByMeal = mapOf("breakfast" to "Nasi Lemak Biasa, Kuih Lapis", "lunch" to "Nasi Campur"))
        val past = now.copy(id = "b", eventDateRaw = "2026-12-12", status = OrderStatus.BILLED, rawStatus = "billed", prices = mapOf("breakfast" to 9.0))
        val menu = listOf(com.example.domain.booking.MenuDish("nc", nameBm = "Nasi Campur", price = 12.0, category = "lunch"))
        for ((theme, suffix) in listOf(AppThemeMode.DARK to "gelap")) {
            show(theme) { PricingScreen(now, PricingUiState(), onSubmit = {}, onBack = {}, orders = listOf(now, past), menu = menu) }
            save("64-cadangan-harga-$suffix")
        }
        compose.onNodeWithTag("price_hint_breakfast").performClick()
        compose.onNodeWithTag("price_hint_lunch").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("price_hint_breakfast").assertDoesNotExist()
        compose.onNodeWithTag("price_breakfast").assert(hasText("9"))
        compose.onNodeWithTag("price_lunch").assert(hasText("12"))
        compose.onNodeWithTag("pricing_submit").assertIsEnabled()
        save("64A-cadangan-diambil-gelap")
    }

    @Test
    fun pricing() {
        var sent: PricingInput? = null
        show { PricingScreen(order, PricingUiState(), onSubmit = { sent = it }, onBack = {}) }
        compose.onNodeWithTag("pricing_submit").assertIsNotEnabled()
        compose.onNodeWithTag("price_breakfast").performTextInput("8.50")
        compose.onNodeWithTag("price_lunch").performTextInput("15")
        compose.onNodeWithTag("price_delivery").performTextClearance()
        compose.onNodeWithTag("price_delivery").performTextInput("50")
        save("10-harga")
        compose.onNodeWithTag("pricing_submit").assertIsEnabled().performClick()
        compose.onNodeWithText("Sahkan").performClick()
        // 60 × 8.50 + 60 × 15 = 1410; service 10% = 141; delivery 50.
        assertEquals(160_100L, sent?.quote?.totalCents)
        assertEquals(false, sent?.consolidated)
    }

    @Test
    fun consolidated() {
        val held = order.copy(status = OrderStatus.BILLED, billingMode = "consolidated", totalAmount = 1601.0)
        var previewed = emptyList<String>()
        show {
            ConsolidatedScreen(
                orders = listOf(held, held.copy(id = "b", eventDateRaw = "2027-01-08", totalAmount = 900.5)),
                state = ConsolidatedUiState(),
                onPreview = { ids, _, _, _ -> previewed = ids },
                onIssue = {}, onSelectionChanged = {}, onBack = {},
            )
        }
        compose.onNodeWithText("Contoh Sdn Bhd").performClick()
        save("11-disatukan")
        compose.onNodeWithText("Pratonton RM 2,501.50").performClick()
        assertEquals(listOf("a", "b"), previewed)
    }

    @Test
    fun message() = message(AppThemeMode.DARK, "")

    @Test
    fun messageLight() = message(AppThemeMode.LIGHT, "-cerah")

    private fun message(theme: AppThemeMode, suffix: String) {
        val words = "Salam Ahmad, boleh kami hantar 30 minit lebih awal, pukul 12:00?\nTerima kasih."
        val earlier = OrderMessageDto("m1", "Pesanan anda sudah kami terima.", "2027-01-04T02:05:00.000Z", "saved")
        val sent = mutableListOf<String>()
        val model = OrderMessageViewModel(
            "a", OrderMessageDrafts(),
            fetch = { AdminActionResult.Success(OrderMessagesDto(MessageRecipientDto("Ahmad", "Contoh Sdn Bhd", true), listOf(earlier))) },
            post = {
                sent += it.text
                AdminActionResult.Success(SentOrderMessageDto(OrderMessageDto("m2", it.text, "2027-01-05T03:10:00.000Z", "sent")))
            },
        )
        show(theme) {
            val state by model.state.collectAsState()
            OrderMessageScreen(order, state, OrderMessageActions(model::write, model::check, model::edit, model::send, model::another, model::load), {})
        }
        compose.onNodeWithText("Kepada Ahmad · QT270001").assertExists()
        compose.onNodeWithText("Contoh Sdn Bhd").assertDoesNotExist()
        compose.onNodeWithTag("message_check").assertIsNotEnabled()
        compose.onNodeWithTag("message_text").performTextInput(words)
        save("1P-mesej-tulis$suffix")
        compose.onNodeWithTag("message_check").performClick()
        compose.onNodeWithTag("message_preview").assertTextEquals(words)
        save("1Q-mesej-semak$suffix")
        compose.onNodeWithTag("message_edit").performClick()
        compose.onNodeWithTag("message_check").performClick()
        assertEquals("nothing goes out before the last press", emptyList<String>(), sent)
        compose.onNodeWithTag("message_send").performClick()
        save("1R-mesej-dihantar$suffix")
        assertEquals(listOf(words), sent)
        compose.onNodeWithTag("message_sent").assertExists()
        compose.onNodeWithTag("message_text").assertDoesNotExist()
        compose.onNodeWithTag("message_whatsapp").assertDoesNotExist()
        compose.onNodeWithTag("message_another").performClick()
        compose.onNodeWithTag("message_sent").assertDoesNotExist()
        compose.onNodeWithTag("message_check").assertIsNotEnabled()
        compose.onNodeWithText("Pesanan anda sudah kami terima.").assertDoesNotExist()
        compose.onNodeWithText("2 mesej dihantar").performClick()
        compose.onNodeWithText("Pesanan anda sudah kami terima.").assertExists()
    }

    @Test
    fun `without an app account only WhatsApp is offered`() = withoutAccount(AppThemeMode.DARK, "1S-mesej-tiada-akaun")

    @Test
    fun `without an app account, light`() = withoutAccount(AppThemeMode.LIGHT, "1S-mesej-tiada-akaun-cerah")

    private fun withoutAccount(theme: AppThemeMode, picture: String) {
        val state = OrderMessageUiState(recipient = MessageRecipientDto("Ahmad", hasAppAccount = false))
        show(theme) { OrderMessageScreen(order.copy(contact = "012-345 6789"), state, OrderMessageActions({}, {}, {}, {}, {}, {}), {}) }
        compose.onNodeWithTag("message_check").assertDoesNotExist()
        save(picture)
        compose.onNodeWithTag("message_whatsapp").performClick()
        assertEquals("https://wa.me/60123456789", shadowOf(compose.activity).nextStartedActivity.dataString)
    }

    @Test
    fun inbox() = inbox(AppThemeMode.DARK, "1T-peti-mesej")

    @Test
    fun inboxLight() = inbox(AppThemeMode.LIGHT, "1U-peti-mesej-cerah")

    private fun inbox(theme: AppThemeMode, picture: String) {
        val messages = listOf(
            InboxMessageDto(
                "m2", "a", "Mesej daripada restoran", "Salam Ahmad, boleh kami hantar 30 minit lebih awal, pukul 12:00?\nTerima kasih.",
                "2027-01-05T03:10:00.000Z", unread = true, status = "message", orderNo = "QT270001",
            ),
            InboxMessageDto("m1", "a", "Tempahan diluluskan", "Restoran menerima tempahan anda.", "2027-01-04T02:05:00.000Z", status = "approved"),
        )
        show(theme) { InboxScreen(InboxUiState(messages, unread = 1), listOf(order), {}, {}, {}) }
        save(picture)
    }

    @Test
    fun revisions() = revisions(AppThemeMode.DARK, "1D-versi-invois")

    @Test
    fun revisionsLight() = revisions(AppThemeMode.LIGHT, "1E-versi-invois-cerah")

    private fun revisions(theme: AppThemeMode, picture: String) {
        val kept = listOf(
            InvoiceRevisionDto("b", "2027-01-05T04:05:00.000Z", 160_100),
            InvoiceRevisionDto("a", "2027-01-03T17:30:00.000Z", 155_000),
        )
        val opened = mutableListOf<String>()
        show(theme) {
            RevisionsScreen("RW270001", RevisionsUiState(isLoading = false, revisions = kept), { opened += it.id }, {}, {})
        }
        save(picture)
        compose.onNodeWithText("04 Jan 27 · 1:30 AM").assertExists()
        compose.onNodeWithText("Versi 2, terkini").performClick()
        compose.onNodeWithText("Versi 1").performClick()
        assertEquals(listOf("b", "a"), opened)
    }

    @Test
    fun help() = help(AppThemeMode.DARK, "1F-bantuan")

    @Test
    fun helpLight() = help(AppThemeMode.LIGHT, "1G-bantuan-cerah")

    private fun help(theme: AppThemeMode, picture: String) {
        show(theme) { HelpScreen(onBack = {}) }
        val answer = "1–29 pack tiada minimum notis"
        compose.onNodeWithText(answer, substring = true).assertDoesNotExist()
        compose.onNodeWithText("Berapa awal saya perlu memesan?").performClick()
        compose.onNodeWithText(answer, substring = true).assertExists()
        save(picture)
        compose.onNodeWithText("Privasi").performClick()
        compose.onNodeWithText("Hak Pemadaman & Akses").performClick()
        compose.onNodeWithText("pemadaman sepenuhnya", substring = true).assertExists()
        compose.onNodeWithText("Terma").performClick()
        compose.onNodeWithText("Invois & Pembayaran").assertExists()
        compose.onNodeWithText("Lesen").performClick()
        compose.onNodeWithText("MapLibre Native").assertExists()
    }

    /** Every question has its answer, in both languages. */
    @Test
    fun helpIsComplete() {
        val lists = listOf("values", "values-ms").map { folder ->
            val text = File("src/main/res/$folder/help.xml").readText()
            Regex("<string-array name=\"(\\w+)\">(.*?)</string-array>", RegexOption.DOT_MATCHES_ALL).findAll(text)
                .associate { list -> list.groupValues[1] to Regex("<item>(.+?)</item>").findAll(list.groupValues[2]).count() }
        }
        val counts = mapOf("faq" to 11, "terms" to 9, "privacy" to 4)
            .flatMap { (part, count) -> listOf("help_${part}_titles" to count, "help_${part}_bodies" to count) }.toMap()
        lists.forEach { assertEquals(counts, it) }
    }

    @Test
    fun notices() = notices(AppThemeMode.DARK, "1H-makluman")

    @Test
    fun noticesLight() = notices(AppThemeMode.LIGHT, "1I-makluman-cerah")

    private fun notices(theme: AppThemeMode, picture: String) {
        val sent = mutableListOf<Pair<CustomerNotice, Boolean>>()
        var works = true
        show(theme) {
            CustomerNotices(setOf(CustomerNotice.BILL)) { notice, on ->
                sent += notice to on
                works
            }
        }
        compose.onNodeWithText("Status tempahan").assertIsOn()
        compose.onNodeWithText("Bil").assertIsOff()
        save(picture)
        compose.onNodeWithText("Bil").performClick()
        compose.onNodeWithText("Bil").assertIsOn()
        works = false
        compose.onNodeWithText("Keputusan pembatalan").performClick()
        compose.onNodeWithText("Keputusan pembatalan").assertIsOn()
        compose.onNodeWithText("Tidak disimpan. Semak sambungan dan cuba lagi.").assertExists()
        assertEquals(listOf(CustomerNotice.BILL to true, CustomerNotice.CANCELLATION to false), sent)
    }

    private var repairs = 0

    @Test
    fun conflicts() = conflicts(AppThemeMode.DARK, "1J-konflik")

    @Test
    fun conflictsLight() = conflicts(AppThemeMode.LIGHT, "1K-konflik-cerah")

    private fun conflicts(theme: AppThemeMode, picture: String) {
        val known = PriceConflictDto("c1", order.id, "RW260001", "Syarikat Satu Sdn Bhd", mapOf("lunch" to 18.5), "2026-12-23T04:05:00.000Z")
        val calls = mutableListOf<String>()
        show(theme) {
            ConflictsScreen(
                ConflictsUiState(listOf(known, known.copy(id = "c2", orderId = "lain", customerName = "Syarikat Dua Sdn Bhd"))),
                listOf(order), { calls += "open ${it.id}" }, { calls += "dismiss ${it.id}" }, {},
            )
        }
        save(picture)
        compose.onAllNodesWithText("18.50", substring = true).assertCountEquals(2)
        // An order that is no longer in the list cannot be opened, only dismissed.
        compose.onNodeWithText("Buka tempahan").performClick()
        compose.onAllNodesWithText("Buang")[1].performClick()
        assertEquals(listOf("open ${order.id}"), calls)
        compose.onNodeWithTag("confirm").performClick()
        assertEquals(listOf("open ${order.id}", "dismiss c2"), calls)
    }

    @Test
    fun failedJobs() = failedJobs(AppThemeMode.DARK, "1L-kerja-gagal")

    @Test
    fun failedJobsLight() = failedJobs(AppThemeMode.LIGHT, "1M-kerja-gagal-cerah")

    @Test
    fun widgetPicker() {
        show { WidgetPicker() }
        save("pasang-widget")
    }

    @Test
    fun widgetPickerInLight() {
        show(AppThemeMode.LIGHT) { WidgetPicker() }
        save("pasang-widget-cerah")
    }

    private fun failedJobs(theme: AppThemeMode, picture: String) {
        show(theme) {
            FailedJobs(listOf(FailedJobDto("j1", "WWS-01", "calendar", 5), FailedJobDto("j2", "WWS-02", "admin_push", 5)), false) { _, _ -> }
        }
        compose.onNodeWithText("Kalendar").assertExists()
        compose.onNodeWithText("Notifikasi admin").assertExists()
        save(picture)
    }

    @Test
    fun retryNeedsAReasonAndACheck() {
        val retry = JobRetry()
        show { RetryFields(retry) }
        compose.onNodeWithText("Saya sudah semak. Ia mungkin dihantar dua kali.").performClick()
        assertEquals(false, retry.isComplete)
        compose.onNodeWithText("Sebab").performTextInput("Kalendar sudah pulih")
        assertEquals(true, retry.isComplete)
    }

    @Test
    fun menuAdmin() {
        val dishes = listOf(
            MenuDish("1", "Laksa Johor", "Laksa Johor", price = 11.0, category = "breakfast"),
            MenuDish("2", "Beef Rendang", "Rendang Daging", price = 14.5, category = "lunch", available = false),
        )
        show { MenuAdminScreen(MenuAdminUiState(dishes, isLoading = false, repaired = 3), false, { _, _ -> }, {}, {}, {}, { repairs++ }, {}, {}) }
        save("12-urus-menu")
        compose.onNodeWithText("3 gambar dibaiki.").assertExists()
        compose.onNodeWithText("Baiki gambar").performClick()
        assertEquals(1, repairs)
    }

    @Test
    fun calendar() {
        var booked = ""
        val state = CalendarUiState(
            month = CalendarMonth(2027, 1),
            selectedDate = "2027-01-06",
            sessions = mapOf("2027-01-06" to mapOf("lunch" to SessionCountDto(2, 160))),
            notes = listOf(CalendarNoteDto("admin_2027-01-06", "2027-01-06", "Admin", "Bawa meja tambahan")),
        )
        show {
            CalendarScreen(true, state, listOf(order), "admin_2027-01-06", false, {}, {}, NoteActions(), { booked = it }, {}, {}, today = "2027-01-04")
        }
        save("13-kalendar")
        compose.onNodeWithText("Tempah tarikh ini").performClick()
        assertEquals("2027-01-06", booked)
    }

    @Test
    fun calendarNotes() = calendarNotes(AppThemeMode.DARK, "")

    @Test
    fun calendarNotesLight() = calendarNotes(AppThemeMode.LIGHT, "-cerah")

    private fun calendarNotes(theme: AppThemeMode, end: String) {
        val changed = CalendarUiState(
            month = CalendarMonth(2027, 1),
            selectedDate = "2027-01-07",
            notes = listOf(CalendarNoteDto("admin_2027-01-07", "2027-01-07", "Admin", "Bawa meja")),
            drafts = mapOf("2027-01-07" to NoteDraft("Bawa meja dan 2 pemanas", "Bawa meja")),
            failures = mapOf("2027-01-07" to AdminActionResult.Failure("x", kind = FailureKind.UNCERTAIN)),
        )
        var state by mutableStateOf(changed)
        show(theme) { CalendarScreen(true, state, emptyList(), "admin_2027-01-07", false, {}, {}, NoteActions(), {}, {}, {}, today = "2027-01-04") }
        compose.onNodeWithTag("calendar_screen").performScrollToNode(hasTestTag("note_save"))
        save("13A-nota-belum-simpan$end")
        state = changed.copy(failures = emptyMap(), conflict = NoteConflict("2027-01-07", "Bawa meja bulat, 8 unit", "Bawa meja dan 2 pemanas"))
        compose.waitForIdle()
        // A question stands in a window of its own.
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false).keep("13B-nota-berubah$end")
        compose.assertReadable("13B-nota-berubah$end")
    }

    @Test
    fun adminHome() {
        val orders = listOf(
            order.copy(id = "1", eventDateRaw = "2026-12-23", time = "08:30", quantity = 40, to = "Syarikat Satu Sdn Bhd", location = "Presint 2, Putrajaya", status = OrderStatus.APPROVED),
            order.copy(id = "2", eventDateRaw = "2026-12-23", time = "12:30", quantity = 120, location = "Dewan Utama", status = OrderStatus.BILLED, officialInvoiceNo = "RW260001", totalAmount = 2400.0, billedAt = "2026-12-20"),
            order.copy(id = "3", eventDateRaw = "2026-12-24", quantity = 30, status = OrderStatus.CANCEL_REQUESTED),
            order.copy(id = "4", location = "Menara Contoh, Kuala Lumpur"),
            order.copy(id = "5", eventDateRaw = "2026-12-23", to = "Dibatalkan", status = OrderStatus.CANCELLED),
        )
        val day = AdminDay.from(orders, "2026-12-23")
        assertEquals(listOf("1", "2"), day.today.map { it.id })
        assertEquals(listOf("3", "4"), day.next.map { it.id })
        assertEquals(240_000L, day.unpaidCents)
        assertEquals("1", day.nearestWaiting?.id)
        assertEquals(3, day.waiting.size)
        show {
            DashboardScreen(
                LiveDataState.Ready(orders), BackendHealthState.Healthy(true), 2, false,
                {}, {}, {}, {}, {}, {}, today = "2026-12-23", conflictCount = 1,
            )
        }
        save("17-utama-admin")
        compose.onNodeWithTag("dashboard_list").performScrollToIndex(6)
        save("19-utama-admin-bawah")
    }

    @Test
    fun more() = more(AppThemeMode.DARK, "18-lagi")

    @Test
    fun moreLight() = more(AppThemeMode.LIGHT, "1C-lagi-cerah")

    private fun more(theme: AppThemeMode, picture: String) {
        val session = AuthenticatedSession("u", "Ahmad", "ahmad@example.com", emailVerified = true, photoUrl = null)
        show(theme) {
            MoreScreen(
                session = session, isSigningOut = false, signOutAllError = false, onReverifyRole = {},
                onSignOutCurrentDevice = {}, onSignOutAllDevices = {}, onDismissSignOutAllError = {},
                menu = { MoreMenu(false, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) },
            )
        }
        save(picture)
    }

    @Test
    fun adminMoreMenuDoesNotExposeCustomerProfile() {
        show {
            MoreMenu(true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
        compose.onNodeWithText(compose.activity.getString(R.string.profile_title)).assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.consolidated_title)).assertExists()
    }

    @Test
    fun customerMoreMenuKeepsCustomerProfile() {
        show {
            MoreMenu(false, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
        compose.onNodeWithText(compose.activity.getString(R.string.profile_title)).assertExists()
    }

    @Test
    fun settings() {
        show { SettingsScreen(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU), {}, {}, onHelp = {}, version = "1.0") }
        compose.waitForFiles()
        save("3A-tetapan")
    }

    @Test
    fun settingsOfACustomer() {
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("wawasan_device", Context.MODE_PRIVATE)
            .edit().putBoolean("push_enabled", true).commit()
        val account = AccountSettings(isAdmin = false, muted = emptySet(), onNotice = { _, _ -> true })
        show { SettingsScreen(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU), {}, {}, account, version = "1.0") }
        compose.waitForFiles()
        save("3C-tetapan-pelanggan")
    }

    @Test
    fun settingsLightWithLargeText() {
        val chosen = UiPreferences(AppThemeMode.LIGHT, AppLanguage.BAHASA_MELAYU, TextSize.LARGEST)
        compose.setContent {
            LocalizedContent(chosen.language, chosen.textSize.scale) {
                RestoranWawasanTheme(chosen.themeMode, onToggleTheme = {}) {
                    Surface(color = MaterialTheme.colorScheme.background) { SettingsScreen(chosen, {}, {}, onHelp = {}, version = "1.0") }
                }
            }
        }
        compose.waitForFiles()
        save("3B-tetapan-cerah-tulisan-besar")
    }

    @Test
    fun paymentAdvice() {
        val advice = listOf(
            com.example.domain.model.PaymentAdviceItem(
                "p1", "Payment advice 2027", "akaun@example.com", "2027-01-06T02:00:00Z", "Bayaran untuk RW270001",
                "needs_review", "Jumlah tidak sama", listOf("RW270001"), listOf("RW270001"), listOf("a"),
            ),
        )
        var deleted: String? = null
        show(AppThemeMode.LIGHT) {
            com.example.feature.advice.PaymentAdviceScreen(
                LiveDataState.Ready(advice), LiveDataState.Ready(listOf(order)), null, AppLanguage.BAHASA_MELAYU, {}, {}, { _, _, _ -> }, {},
                onDelete = { deleted = it },
            )
        }
        save("24-bayaran-cerah")
        compose.onNodeWithTag("advice_delete_p1").performScrollTo().performClick()
        compose.onNodeWithText("Padam e-mel ini?").assertExists()
        assertEquals(null, deleted)
        compose.onNodeWithTag("advice_delete_confirm").performClick()
        assertEquals("p1", deleted)
    }

    @Test
    fun clients() {
        val client = com.example.domain.model.CompanyPresetRecord(
            "c1", companyName = "Contoh Sdn Bhd", companyCode = "1234", billingAddress = "Putrajaya",
            deliveryAddress = "Menara Contoh", contactName = "Ahmad", contactPhone = "0123456789",
        )
        show(AppThemeMode.LIGHT) {
            com.example.feature.clients.ClientsScreen(
                presetsState = LiveDataState.Ready(listOf(client)), profileState = LiveDataState.Ready(null),
                ordersState = LiveDataState.Ready(listOf(order)), onRetrySync = {}, onBack = {}, isAdmin = true,
            )
        }
        save("25-pelanggan-data-cerah")
    }

    @Test
    fun lock() {
        var asked = 0
        show { LockScreen(onUnlock = { asked++ }) }
        save("1D-kunci")
        compose.onNode(hasText("Buka kunci") and hasClickAction()).performClick()
        assertEquals(2, asked)
    }

    @Test fun adminDay() = adminDay(AppThemeMode.DARK, "")

    @Test fun adminDayInLight() = adminDay(AppThemeMode.LIGHT, "-cerah")

    /** One delivered, one on the road, one still to go, one that has no price yet; and an order for tomorrow that waits. */
    private fun adminDay(theme: AppThemeMode, end: String) {
        val today = order.copy(eventDateRaw = "2026-12-23", status = OrderStatus.BILLED, isDelivery = true)
        val orders = listOf(
            today.copy(id = "1", time = "08:30", quantity = 40, to = "Syarikat Satu Sdn Bhd", location = "Presint 2, Putrajaya", officialInvoiceNo = "RW260001", totalAmount = 2400.0, deliveryStage = "delivered"),
            today.copy(id = "2", time = "12:30", quantity = 120, location = "Dewan Utama", deliveryStage = "on_the_way"),
            today.copy(id = "3", time = "15:30", quantity = 45, to = "Syarikat Dua Sdn Bhd", location = "Bilik Mesyuarat 2"),
            order.copy(id = "4", eventDateRaw = "2026-12-24", quantity = 60, status = OrderStatus.PENDING),
            order.copy(id = "5", eventDateRaw = "2027-01-20", quantity = 30, status = OrderStatus.CANCEL_REQUESTED),
        )
        show(theme) {
            DashboardScreen(LiveDataState.Ready(orders), BackendHealthState.Healthy(true), 2, false, {}, {}, {}, {}, {}, {}, today = "2026-12-23")
        }
        save("17A-utama-admin-hari-ini$end")
    }

    /** An invoice unpaid for 30 days waits on the first page. */
    @Test
    fun adminDayWithReminder() {
        val issued = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.ROOT)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(System.currentTimeMillis() - 33 * 86_400_000L))
        val late = order.copy(
            id = "1", eventDateRaw = "2026-11-23", to = "Syarikat Satu Sdn Bhd", status = OrderStatus.COMPLETED,
            officialInvoiceNo = "RW260001", totalAmount = 900.0, billedAt = issued, billedAtRaw = issued,
        )
        val opened = mutableListOf<String>()
        show {
            DashboardScreen(LiveDataState.Ready(listOf(late)), BackendHealthState.Healthy(true), 0, false, { opened += it.id }, {}, {}, {}, {}, {}, today = "2026-12-23")
        }
        save("17B-utama-admin-ingatan")
        compose.onNodeWithText("Belum bayar lebih 30 hari").performClick()
        assertEquals(listOf("1"), opened)
    }

    @Test
    fun lockLight() {
        show(AppThemeMode.LIGHT) { LockScreen(onUnlock = {}) }
        save("1E-kunci-cerah")
    }

    @Test
    fun adminHomeLight() {
        val orders = listOf(order.copy(id = "1", eventDateRaw = "2026-12-23", time = "08:30"))
        compose.setContent {
            LocalizedContent(AppLanguage.ENGLISH) {
                RestoranWawasanTheme(AppThemeMode.LIGHT) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        DashboardScreen(
                            LiveDataState.Ready(orders), BackendHealthState.Healthy(true), 0, true,
                            {}, {}, {}, {}, {}, {}, today = "2026-12-23",
                        )
                    }
                }
            }
        }
        save("1A-utama-cerah")
    }

    @Test
    fun loadingAndDelivery() {
        show {
            androidx.compose.foundation.layout.Column {
                com.example.core.designsystem.SkeletonCards(1)
                CustomerHomeScreen(
                    "Ahmad", LiveDataState.Ready(listOf(order.copy(status = OrderStatus.BILLED, deliveryStage = "on_the_way"))),
                    {}, {}, {}, {}, {}, today = "2026-12-22", hour = 15,
                )
            }
        }
        save("1B-dalam-perjalanan")
    }

    /** The server has just answered with an invoice number. */
    @Test
    fun billed() {
        compose.mainClock.autoAdvance = false
        show { PricingScreen(order, PricingUiState(savedInvoiceNo = "RW270001"), onSubmit = {}, onBack = {}) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("pricing_submit").assertIsNotEnabled()
        compose.onNodeWithText("Sudah dibil: RW270001").assertExists()
        compose.runOnUiThread { picture("10-harga-siap") }
    }

    @Test
    fun calendarLight() {
        val state = CalendarUiState(
            month = CalendarMonth(2027, 1),
            selectedDate = "2027-01-06",
            sessions = mapOf(
                "2027-01-06" to mapOf("lunch" to SessionCountDto(2, 160), "hi_tea" to SessionCountDto(1, 30)),
                "2027-01-13" to mapOf("lunch" to SessionCountDto(4, 300)),
            ),
        )
        show(AppThemeMode.LIGHT) {
            CalendarScreen(true, state, listOf(order), "admin_2027-01-06", false, {}, {}, NoteActions(), {}, {}, {}, today = "2027-01-04")
        }
        save("13-kalendar-cerah")
    }

    @Test
    fun pricingLight() {
        val priced = order.copy(prices = mapOf("breakfast" to 8.5, "lunch" to 15.0), deliveryCharge = 50.0)
        show(AppThemeMode.LIGHT) { PricingScreen(priced, PricingUiState(), onSubmit = {}, onBack = {}) }
        save("10-harga-cerah")
    }

    @Test
    fun tracking() = tracking(AppThemeMode.DARK, "1N-jejak")

    @Test
    fun trackingLight() = tracking(AppThemeMode.LIGHT, "1O-jejak-cerah")

    private fun tracking(theme: AppThemeMode, picture: String) {
        val moving = order.copy(
            status = OrderStatus.BILLED, officialInvoiceNo = "RW270001", deliveryStage = "on_the_way", location = "Dewan Utama, Presint 5",
        )
        var isBack = false
        show(theme) {
            TrackingPage(moving, 12, 0.6f, "", null, { isBack = true }, map = { Box(it.background(Color.Gray)) }) {}
        }
        compose.onNodeWithText("12").assertExists()
        compose.onNodeWithText("minit").assertExists()
        save(picture)
        compose.onNodeWithContentDescription("Kembali").performClick()
        assertEquals(true, isBack)
    }

    /** The rider stands where the road says, and in the middle while nobody can tell. */
    @Test
    fun wayOfTheRider() {
        assertEquals(0.75f, ridden(300.0, 1_200.0))
        assertEquals(0f, ridden(1_500.0, 1_200.0))
        assertEquals(0.5f, ridden(null, 1_200.0))
        assertEquals(0.5f, ridden(300.0, null))
        assertEquals(13, Road(emptyList(), 600.0).minutes)
        assertEquals(1, Road(emptyList(), 0.0).minutes)
        assertEquals(null, Road(emptyList(), null).minutes)
    }

    /** Words for developers must not reach the people who use the app. */
    @Test
    fun plainWords() {
        val banned = Regex("firestore|\\brender\\b|firebase|/api|backend|preset|revoke|bypass|authori[sz]ation|phase \\d|fasa \\d", RegexOption.IGNORE_CASE)
        val text = Regex("<string name=\"(\\w+)\">(.*?)</string>")
        val found = listOf("values", "values-ms").flatMap { File("src/main/res/$it").listFiles().orEmpty().toList() }
            .filter { it.name.startsWith("strings") }
            .flatMap { file -> text.findAll(file.readText()).filter { banned.containsMatchIn(it.groupValues[2]) }.map { "${file.path}: ${it.groupValues[1]}" } }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun home() {
        show {
            CustomerHomeScreen(
                "Ahmad", LiveDataState.Ready(listOf(order.copy(status = OrderStatus.APPROVED))),
                {}, {}, {}, {}, {}, menu = DISHES, today = "2026-12-22", hour = 15,
            )
        }
        save("14-utama")
    }

    @Test
    fun homeLight() {
        show(AppThemeMode.LIGHT) {
            CustomerHomeScreen("Ahmad", LiveDataState.Ready(emptyList()), {}, {}, {}, {}, {}, menu = DISHES, today = "2026-12-22", hour = 15)
        }
        save("1G-utama-pelanggan-cerah")
    }

    @Test
    fun profile() {
        val session = AuthenticatedSession("u", "Ahmad", "ahmad@example.com", emailVerified = false, photoUrl = null)
        var saved: UserProfileRecord? = null
        val stored = UserProfileRecord("u", "Ahmad", "ahmad@example.com", "0123456789", "Contoh Sdn Bhd")
        show { ProfileScreen(session, stored, true, AccountUiState(), true, true, { saved = it }, {}, {}, {}) }
        save("15-profil")
        compose.onNodeWithTag("profile_save").assertIsNotEnabled()
        compose.onNodeWithText("Contoh Sdn Bhd").performTextInput("X")
        compose.onNodeWithTag("profile_save").performClick()
        assertEquals("Ahmad", saved?.name)
    }

    private fun office(answer: FinanceAnswer) = FinanceOffice("Contoh Sdn Bhd", "kewangan@example.com", answer)

    @Test
    fun financeAcceptedInProfile() = financeInProfile(AppThemeMode.DARK, FinanceAnswer.ACCEPTED, "15A-profil-kewangan-disahkan")

    @Test
    fun financeAcceptedInProfileLight() = financeInProfile(AppThemeMode.LIGHT, FinanceAnswer.ACCEPTED, "15A-profil-kewangan-disahkan-cerah")

    @Test
    fun financeWaitingInProfile() = financeInProfile(AppThemeMode.DARK, FinanceAnswer.WAITING, "15B-profil-kewangan-menunggu")

    private fun financeInProfile(theme: AppThemeMode, answer: FinanceAnswer, picture: String) {
        val session = AuthenticatedSession("u", "Ahmad", "ahmad@example.com", emailVerified = true, photoUrl = null)
        var saved: UserProfileRecord? = null
        var again = 0
        val stored = UserProfileRecord("u", "Ahmad", "ahmad@example.com", "0123456789", "Contoh Sdn Bhd", billingAddress = "Menara Contoh, Presint 2, 62100 Putrajaya", financeOffice = office(answer))
        show(theme) { ProfileScreen(session, stored, true, AccountUiState(), true, true, { saved = it }, {}, {}, {}, onAskFinanceAgain = { again++ }) }
        compose.onNodeWithTag("profile_finance_email").performScrollTo()
        if (answer == FinanceAnswer.WAITING) compose.onNodeWithTag("profile_finance_again").performScrollTo().performClick()
        assertEquals(if (answer == FinanceAnswer.WAITING) 1 else 0, again)
        save(picture)
        // The mark belongs to the saved address: another one has not been accepted by anyone.
        compose.onNodeWithTag("profile_finance_email").performTextClearance()
        compose.onNodeWithTag("profile_finance_email").performTextInput("kewangan@")
        compose.onAllNodesWithText(if (answer == FinanceAnswer.WAITING) "Menunggu" else "Disahkan").assertCountEquals(0)
        compose.onNodeWithTag("profile_save").assertIsNotEnabled()
        compose.onNodeWithTag("profile_finance_email").performTextInput("contoh.com")
        compose.onNodeWithTag("profile_save").performClick()
        assertEquals("kewangan@contoh.com", saved?.financeOffice?.email)
    }

    @Test
    fun financeEmptyInBooking() = financeInBooking(AppThemeMode.DARK, FinanceOffice(), "3P-butiran-kewangan-kosong")

    @Test
    fun financeAcceptedInBooking() = financeInBooking(AppThemeMode.DARK, office(FinanceAnswer.ACCEPTED), "3Q-butiran-kewangan-disahkan")

    @Test
    fun financeAcceptedInBookingLight() = financeInBooking(AppThemeMode.LIGHT, office(FinanceAnswer.ACCEPTED), "3Q-butiran-kewangan-disahkan-cerah")

    @Test
    fun financeWaitingInBooking() = financeInBooking(AppThemeMode.DARK, office(FinanceAnswer.WAITING), "3R-butiran-kewangan-menunggu")

    private fun financeInBooking(theme: AppThemeMode, office: FinanceOffice, picture: String) {
        val draft = BookingDraft(
            eventType = BookingEventType.OFFICE, meals = listOf(BookingMeal.LUNCH), company = "Contoh Sdn Bhd", name = "Ahmad", phone = "012-345 6789",
            email = "ahmad@example.com", date = "2027-01-06", location = "Putrajaya",
        )
        show(theme) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                BookingDetailsStep(draft, emptyMap(), PlaceSearch(), false, {}, PlacePages.Nothing, financeOffice = office)
            }
        }
        compose.onNodeWithTag("booking_finance_email").performScrollTo()
        save(picture)
    }

    /** Who gets the invoice is on screen before it goes, both times: when it is billed and when it is sent again. */
    @Test
    fun financeEmailOnBilling() {
        val priced = order.copy(prices = mapOf("breakfast" to 8.5, "lunch" to 15.0), financeEmail = "kewangan@example.com")
        show { PricingScreen(priced, PricingUiState(), onSubmit = {}, onBack = {}) }
        compose.onNodeWithTag("pricing_submit").performClick()
        compose.onNodeWithText("Invois RW dikeluarkan dan dihantar ke kewangan@example.com, salinan ke ahmad@example.com.").assertExists()
        saveDialog("10A-harga-emel-kewangan")
    }

    /** The fields stand outside their dialog: a text field in a dialog never comes to rest in this test. */
    @Test
    fun financeEmailInTheMailForm() {
        var recipients by mutableStateOf(InvoiceRecipients("kewangan@example.com", "ahmad@example.com"))
        var hasCopy by mutableStateOf(true)
        show { Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) { InvoiceRecipientFields(recipients, hasCopy) { recipients = it } } }
        save("29A-hantar-invois-penerima")
        compose.onNodeWithTag("email_preview_copy_input").performTextClearance()
        compose.onNodeWithTag("email_preview_copy_input").performTextInput("bos@example.com")
        assertEquals(InvoiceRecipients("kewangan@example.com", "bos@example.com"), recipients)
        hasCopy = false
        compose.waitForIdle()
        compose.onAllNodesWithTag("email_preview_copy_input").assertCountEquals(0)
    }

    @Test
    fun financeEmailBeforeSending() {
        val billed = order.copy(status = OrderStatus.BILLED, officialInvoiceNo = "RW270001", financeEmail = "kewangan@example.com")
        val preview = InvoiceEmailPreviewPayloadDto(
            "p", "kewangan@example.com", "Invois RW270001 - Restoran Wawasan", "Salam, invois dilampirkan.", "Invoice_RW270001.pdf",
            cc = "ahmad@example.com", invoiceNumbers = listOf("RW270001"), totalBytes = 120_000,
        )
        show { AdminEmailPreviewDialog(InvoiceEmailPreviewUiState.ReadyToSend(billed, preview), "bm", { _, _, _, _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}) }
        compose.onNodeWithText("Salinan: ahmad@example.com").assertExists()
        saveDialog("29B-hantar-invois-sedia")
    }

    /** A reminder opens prepared: who gets it, what it says, and one button. */
    @Test
    fun paymentReminderBeforeSending() {
        val billed = order.copy(status = OrderStatus.COMPLETED, officialInvoiceNo = "RW270001", financeEmail = "kewangan@example.com")
        val preview = InvoiceEmailPreviewPayloadDto(
            "p", "kewangan@example.com", "[Restoran Wawasan] Ingatan bayaran: Invois RW270001",
            "Salam hormat Contoh Sdn Bhd,\n\nRekod kami menunjukkan invois di bawah, bertarikh 24/11/2026, belum dibayar. " +
                "Invois dilampirkan semula bersama butiran bank untuk memudahkan urusan tuan/puan. Abaikan emel ini jika bayaran telah dibuat.\n\n" +
                "No. invois: RW270001\nJumlah belum dibayar: RM 900.00",
            "Invoice_RW270001.pdf", cc = "ahmad@example.com", invoiceNumbers = listOf("RW270001"), totalBytes = 120_000,
        )
        var sent = 0
        show {
            AdminEmailPreviewDialog(
                InvoiceEmailPreviewUiState.ReadyToSend(billed, preview, isReminder = true), "bm",
                { _, _, _, _, _ -> }, { _, _, _ -> }, { _, _ -> sent++ }, {},
            )
        }
        saveDialog("29D-ingatan-bayaran-sedia")
        compose.onNodeWithText("Hantar ingatan").performClick()
        assertEquals(1, sent)
        compose.onNodeWithText("PETRONAS Collector").assertDoesNotExist()
    }

    private fun saveDialog(name: String) {
        compose.waitForIdle()
        val root = compose.onNode(isDialog()).fetchSemanticsNode().root as ViewRootForTest
        compose.runOnUiThread {
            val view = root.view.rootView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
        }
    }

    @Test
    fun `what is typed in the profile stays when the phone turns and when the server sends news`() {
        val session = AuthenticatedSession("u", "Ahmad", "ahmad@example.com", emailVerified = true, photoUrl = null)
        var stored by mutableStateOf<UserProfileRecord?>(UserProfileRecord("u", "Ahmad", "ahmad@example.com", "0123456789"))
        val turning = StateRestorationTester(compose)
        turning.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme { ProfileScreen(session, stored, true, AccountUiState(), true, true, {}, {}, {}, {}) }
            }
        }
        compose.onNodeWithText("Bahagian atau unit (pilihan)").performTextInput("Kewangan")
        turning.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Kewangan").assertExists()
        stored = stored?.copy(company = "Contoh Sdn Bhd")
        compose.waitForIdle()
        compose.onNodeWithText("Kewangan").assertExists()
        compose.onNodeWithText("Contoh Sdn Bhd").assertExists()
        stored = stored?.copy(department = "Kewangan")
        compose.onNodeWithTag("profile_save").assertIsNotEnabled()
        stored = stored?.copy(department = "Akaun")
        compose.waitForIdle()
        compose.onNodeWithText("Akaun").assertExists()
    }

    @Test
    fun `a dish stays typed when it could not be saved and when the phone turns`() {
        val dish = MenuDish("", category = "lunch")
        var problem by mutableStateOf<String?>(null)
        lateinit var form: DishForm
        val turning = StateRestorationTester(compose)
        turning.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        form = rememberSaveable(dish, saver = DishForm.saver(dish)) { DishForm(dish) }
                        DishFields(form, problem, onDelete = null)
                    }
                }
            }
        }
        compose.onNodeWithText("Nama (BM)").performTextInput("Ikan Bakar")
        compose.onNodeWithText("Nama (English)").performTextInput("Grilled Fish")
        assertEquals(null, form.finished)
        compose.onNodeWithText("Harga (RM)").performTextInput("12.50")
        problem = compose.activity.localized(AppLanguage.BAHASA_MELAYU).getString(R.string.error_offline)
        turning.emulateSavedInstanceStateRestore()
        save("3D-hidangan-gagal-disimpan")
        assertEquals(MenuDish("", "Grilled Fish", "Ikan Bakar", price = 12.5, category = "lunch"), form.finished)
    }

    @Test
    fun `an unclear answer is settled by the live menu`() {
        val old = MenuDish("1", "Laksa", "Laksa", price = 11.0, category = "breakfast")
        val new = MenuDish("", "Grilled Fish ", "Ikan Bakar", price = 12.5, category = "lunch")
        val added = new.copy(id = "9", nameEn = "Grilled Fish")
        fun has(live: List<MenuDish>, sent: MenuDish, before: List<MenuDish>) = MenuAdminViewModel.hasDish(live, sent, before)
        assertEquals(true, has(listOf(old, added), new, listOf(old)))
        assertEquals(false, has(listOf(old), new, listOf(old)))
        assertEquals("the same name was already there", false, has(listOf(old, added), new, listOf(old, added)))
        assertEquals(true, has(listOf(old.copy(price = 12.0)), old.copy(price = 12.0), listOf(old)))
        assertEquals(false, has(listOf(old), old.copy(price = 12.0), listOf(old)))
    }

    @Test
    fun welcome() {
        show { WelcomeScreen({}, {}, {}, {}) }
        save("16-selamat-datang")
    }

    @Test
    fun welcomeLight() {
        show(AppThemeMode.LIGHT) { WelcomeScreen({}, {}, {}, {}) }
        save("1F-selamat-datang-cerah")
    }

    @Test
    fun `update offer`() {
        val notes = ReleaseNotes(ms = listOf("Kemas kini terus dalam app", "Nama jalan pada peta rider lebih besar"))
        val release = AppRelease(99, "1.23.0", sha256 = "", size = 12_400_000, notes = notes)
        var state by mutableStateOf(UpdateState(release))
        var theme by mutableStateOf(AppThemeMode.DARK)
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        UpdateOffer(state, AppLanguage.BAHASA_MELAYU, onUpdate = {}, onLater = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Versi 1.23.0").assertExists()
        plainWords()
        save("40-kemas-kini-gelap")
        state = state.copy(progress = 0.4f)
        theme = AppThemeMode.LIGHT
        compose.onNodeWithText("Batal").assertExists()
        save("40-kemas-kini-cerah")
        state = UpdateState(release, hasFailed = true)
        compose.onNodeWithText("Kemas kini tak berjaya. Semak internet dan cuba lagi.").assertExists()
        plainWords()
    }

    @Test
    fun selfTestInTheDarkTheme() = selfTest(AppThemeMode.DARK, "43-diagnostik-gelap")

    @Test
    fun selfTestInTheLightTheme() = selfTest(AppThemeMode.LIGHT, "43-diagnostik-cerah")

    private fun selfTest(theme: AppThemeMode, name: String) {
        var ran = 0
        show(theme) { SelfTestContent(selfTestResults, isRunning = false, ReportState.DELIVERED, onRun = { ran++ }, onResend = {}, onBack = {}) }
        save(name)
        compose.onNodeWithText("Jalankan diagnostik").performClick()
        assertEquals(1, ran)
    }

    @Test
    fun `a report that did not arrive can be sent again`() {
        var resent = 0
        show { SelfTestContent(selfTestResults, isRunning = false, ReportState.PENDING, onRun = {}, onResend = { resent++ }, onBack = {}) }
        save("43-diagnostik-belum-sampai")
        compose.onNodeWithText("Hantar semula sekarang").performClick()
        assertEquals(1, resent)
    }

    @Test
    fun selfTestOfAGuestInTheDarkTheme() = selfTestOfAGuest(AppThemeMode.DARK, "43-diagnostik-tetamu-gelap")

    @Test
    fun selfTestOfAGuestInTheLightTheme() = selfTestOfAGuest(AppThemeMode.LIGHT, "43-diagnostik-tetamu-cerah")

    private fun selfTestOfAGuest(theme: AppThemeMode, name: String) {
        val results = SelfTest.GUEST_IDS.map { id ->
            when (id) {
                in SelfTest.ACCOUNT_IDS -> CheckResultDto(id, SelfTest.NOT_TESTED, SelfTest.NEEDS_SIGN_IN)
                "location" -> CheckResultDto(id, SelfTest.NOT_TESTED, "no-permission")
                "signin_service" -> CheckResultDto(id, SelfTest.FAIL, "offline")
                else -> CheckResultDto(id, SelfTest.PASS)
            }
        }
        val report = DiagnosticReportDto(
            "11111111-2222-3333-4444-555555555555", "pakhub", "1.36.339", "android", "Google Pixel 7", "Android 16",
            "2026-12-30T22:48:00.000Z", results,
        )
        show(theme) { SelfTestContent(results, isRunning = false, report = null, onRun = {}, onResend = {}, onBack = {}, isGuest = true, toCopy = report) }
        plainWords()
        save(name)
        compose.onNodeWithTag("self_test_copy").performClick()
        // The whole text, so anything added to it has to be looked at here first.
        val copied = compose.activity.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString()
        assertEquals(
            """
            Diagnostik app: Wawasan✘Order 1.36.339 (android)
            Google Pixel 7, Android 16
            31 Dis 26 · 6:48 AM
            Internet: Lulus
            Server restoran: Lulus
            Servis log masuk: Gagal (Tiada internet)
            Sambungan cloud: Lulus
            Notifikasi: Lulus
            Lokasi: Tak diuji (Lokasi belum dibenarkan)
            Menu: Lulus
            Storan telefon ini: Lulus
            Versi app: Lulus
            Log masuk, Sesi, Data akaun anda: Tak diuji (Perlu log masuk)
            """.trimIndent(),
            copied,
        )
    }

    private val selfTestResults = SelfTest.IDS.map { id ->
        when (id) {
            "notifications" -> CheckResultDto(id, SelfTest.FAIL, "server-none")
            "location" -> CheckResultDto(id, SelfTest.NOT_TESTED, "no-permission")
            "menu" -> CheckResultDto(id, SelfTest.WARNING, "built-in-list")
            else -> CheckResultDto(id, SelfTest.PASS)
        }
    }

    @Test
    fun userReports() {
        val report = StoredReportDto("r1", "pakhub", "1.36.303", "Google Pixel 7", "Android 16", "customer", "2026-12-30T12:00:00.000Z", selfTestResults)
        val summary = ReportSummaryDto(
            total = 1, withFailures = 1, failures = listOf(FailureCountDto("notifications", 1)),
            versions = listOf(VersionCountDto("pakhub", "1.36.303", 1, 1)), errors = listOf(ErrorCountDto("notifications", "server-none", 1)),
        )
        show {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { UserReports(DiagnosticReportsDto(listOf(report), summary)) }
        }
        save("44-laporan-pengguna")
        compose.onNodeWithText("Pelanggan · Wawasan✘Order", substring = true).performClick()
        compose.onNodeWithText("Storan telefon ini").assertExists()
    }

    private fun show(theme: AppThemeMode = AppThemeMode.DARK, content: @Composable () -> Unit) = compose.setContent {
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme(theme, onToggleTheme = {}) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
        }
    }

    private fun save(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread { picture(name) }
        compose.assertReadable(name)
    }

    private fun picture(name: String) {
        val view = compose.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        picture.keep(name)
    }

    private companion object {
        val DISHES = listOf("nasi_briyani" to "Nasi Briyani", "rendang_daging" to "Rendang Daging", "ayam_masak_merah" to "Ayam Masak Merah").map { (id, name) ->
            com.example.domain.booking.MenuDish(id, nameBm = name, nameEn = name, category = "lunch", image = "/assets/dishes/cutouts/$id.webp")
        }
    }
}
