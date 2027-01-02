package com.example.looks

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import com.example.ui.OrderMessageUiState
import com.example.feature.documents.OrderMessageScreen
import com.example.feature.documents.OrderMessageActions
import com.example.data.remote.OrderMessageDto
import com.example.data.remote.MessageRecipientDto
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.core.preferences.UiPreferences
import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.InboxMessageDto
import com.example.feature.booking.BookingMenuStep
import com.example.feature.booking.DishPopUp
import com.example.feature.calendar.NoteActions
import com.example.data.remote.SessionCountDto
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.MenuDish
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.UserProfileRecord
import com.example.feature.billing.PricingScreen
import com.example.feature.calendar.CalendarScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.help.HelpScreen
import com.example.feature.home.CustomerHomeScreen
import com.example.feature.inbox.InboxBell
import com.example.feature.inbox.InboxScreen
import com.example.feature.lock.LockScreen
import com.example.feature.menuadmin.MenuAdminScreen
import com.example.feature.more.MoreMenu
import com.example.feature.more.MoreScreen
import com.example.feature.profile.ProfileScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.welcome.WelcomeScreen
import com.example.ui.AccountUiState
import com.example.ui.CalendarUiState
import com.example.ui.InboxUiState
import com.example.ui.MenuAdminUiState
import com.example.ui.PricingUiState
import com.example.ui.theme.AppThemeMode
import com.example.delivery.PlacePages
import com.example.ui.theme.RestoranWawasanTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The main pages on the phones and with the text sizes that people really have, read as TalkBack reads them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class EveryScreenSizeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun drawImagesImmediately() {
        Coil.setImageLoader(ImageLoader.Builder(compose.activity).dispatcher(Dispatchers.Main.immediate).allowHardware(false).build())
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `a small phone`() = every("kecil", AppThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "w360dp-h780dp-xhdpi")
    fun `text at one and a half`() = every("tulisan-150", AppThemeMode.DARK, 1.5f)

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `text at double`() = every("tulisan-200", AppThemeMode.LIGHT, 2f)

    @Test
    @Config(qualifiers = "w840dp-h1100dp-mdpi")
    fun `a tablet`() = every("tablet", AppThemeMode.DARK)

    @Test
    @Config(qualifiers = "w915dp-h412dp-land-xhdpi")
    fun `a phone on its side`() = every("melintang", AppThemeMode.DARK, isCompared = false)

    private fun every(situation: String, theme: AppThemeMode, textScale: Float = 1f, isCompared: Boolean = true) {
        Settings.System.putFloat(compose.activity.contentResolver, Settings.System.FONT_SCALE, textScale)
        var page by mutableStateOf(pages.keys.first())
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme, onToggleTheme = {}) {
                    Surface(color = MaterialTheme.colorScheme.background) { key(page) { pages.getValue(page)() } }
                }
            }
        }
        val wrong = pages.keys.mapNotNull { name ->
            page = name
            compose.waitForIdle()
            if (name == "tetapan") compose.waitForFiles()
            val seen = runCatching { if (isCompared) compose.runOnUiThread { draw().keep("saiz/$situation-$name") } }
            val read = runCatching { compose.assertReadable("$situation, $name") }
            listOfNotNull(seen.exceptionOrNull()?.message, read.exceptionOrNull()?.message).joinToString("\n").ifEmpty { null }
        }
        if (wrong.isNotEmpty()) throw AssertionError(wrong.joinToString("\n\n"))
    }

    private fun draw(): Bitmap {
        val view = compose.activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    private val order = OrderRecord(
        id = "a", to = "Kementerian Contoh Sdn Bhd", name = "Ahmad", email = "ahmad@example.com", billingAddress = "Putrajaya",
        eventDateRaw = "2027-01-06", time = "12:30", quantity = 160, meals = listOf("breakfast", "lunch"), location = "Presint 2, Putrajaya",
        preparationType = "buffet", serviceChargeRate = 10.0, quoteNo = "QT270001", status = OrderStatus.PENDING, rawStatus = "pending",
    )
    private val billed = order.copy(id = "b", eventDateRaw = "2026-12-23", status = OrderStatus.BILLED, officialInvoiceNo = "RW260001", totalAmount = 12_400.0, billedAt = "2026-12-20")
    private val session = AuthenticatedSession("u", "Ahmad", "ahmad@example.com", emailVerified = true, photoUrl = null)
    private val dishes = listOf("nasi_briyani" to "Nasi Briyani", "ayam_masak_merah" to "Ayam Masak Merah").map { (id, name) ->
        MenuDish(id, name, name, price = 14.5, category = "lunch", image = "/assets/dishes/cutouts/$id.webp")
    }

    private val messages = listOf(
        InboxMessageDto("m1", "a", "Tempahan anda diteruskan", "Permintaan batal untuk QT270001 tidak diterima. Tempahan berjalan seperti biasa.", "2026-12-25T04:00:00.000Z", unread = true),
        InboxMessageDto("m2", "gone", "Tempahan diluluskan", "Restoran menerima tempahan anda.", "2026-12-24T01:30:00.000Z"),
    )

    private val pages: Map<String, @Composable () -> Unit> = linkedMapOf(
        "utama-pelanggan" to {
            CustomerHomeScreen("Ahmad", LiveDataState.Ready(listOf(order.copy(status = OrderStatus.APPROVED))), {}, {}, {}, {}, {}, menu = dishes, inboxBell = { InboxBell(12) {} }, today = "2026-12-22", hour = 15)
        },
        "utama-admin" to {
            DashboardScreen(LiveDataState.Ready(listOf(billed, order, order.copy(id = "c", status = OrderStatus.CANCEL_REQUESTED))), BackendHealthState.Healthy(true), 2, false, {}, {}, {}, {}, {}, {}, today = "2026-12-23", conflictCount = 1)
        },
        "kalendar" to {
            CalendarScreen(
                true,
                CalendarUiState(
                    CalendarMonth(2027, 1), "2027-01-06", mapOf("2027-01-06" to mapOf("lunch" to SessionCountDto(2, 160))),
                    listOf(CalendarNoteDto("admin_2027-01-06", "2027-01-06", "Admin", "Bawa meja tambahan")),
                ),
                listOf(order), "admin_2027-01-06", false, {}, {}, NoteActions(), {}, {}, {}, today = "2027-01-04",
            )
        },
        "harga" to { PricingScreen(order.copy(prices = mapOf("breakfast" to 8.5, "lunch" to 15.0), deliveryCharge = 50.0), PricingUiState(), onSubmit = {}, onBack = {}) },
        "urus-menu" to { MenuAdminScreen(MenuAdminUiState(dishes, isLoading = false), false, { _, _ -> }, {}, {}, {}, {}, {}, {}) },
        "hidangan" to {
            DishPopUp(dishes[1].copy(descBm = "Ayam goreng lembut dimasak dalam sos cili tomato yang pekat, manis dan pedas"), false, false, {}, {}, Modifier)
        },
        "menu-kuih" to {
            val kuih = MenuDish("kuih", "Kuih Muih Campur", "Kuih Muih Campur", category = "lunch", image = "/assets/dishes/cutouts/kuih_muih_campur.webp", pricePcs = 2)
            BookingMenuStep(
                BookingDraft(meals = listOf(BookingMeal.LUNCH)).with(kuih).withPcs("kuih", 10), listOf(kuih) + dishes, false, false, false,
                {}, {}, {}, PaddingValues(20.dp), {}, { Modifier },
            )
        },
        "profil" to { ProfileScreen(session, UserProfileRecord("u", "Ahmad", "ahmad@example.com", "0123456789", "Contoh Sdn Bhd"), true, AccountUiState(), true, true, {}, {}, {}, {}) },
        "tetapan" to { SettingsScreen(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU), {}, {}, onHelp = {}, version = "1.0") },
        "lagi" to { MoreScreen(session, false, false, {}, {}, {}, {}, menu = { MoreMenu(true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }) },
        "bantuan" to { HelpScreen(onBack = {}) },
        "hantar-mesej" to {
            val sent = OrderMessageDto("m1", "Pesanan anda sudah kami terima.", "2027-01-04T02:05:00.000Z", "saved")
            OrderMessageScreen(
                order.copy(contact = "0123456789"),
                OrderMessageUiState("Boleh kami hantar 30 minit lebih awal?", MessageRecipientDto("Ahmad", order.to, true), listOf(sent), sent = sent),
                OrderMessageActions({}, {}, {}, {}, {}, {}), {},
            )
        },
        "mesej" to { InboxScreen(InboxUiState(messages, unread = 1), listOf(order), {}, {}, {}) },
        "peta-senarai" to { PlacePages.List() },
        "peta-besar" to { PlacePages.Large() },
        "majlis-di-mana" to { PlacePages.Sheet() },
        "kunci" to { LockScreen(onUnlock = {}) },
        "selamat-datang" to { WelcomeScreen({}, {}, {}, {}) },
    )
}
