package com.example.booking

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.data.remote.LocationSuggestionDto
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.MenuDish
import com.example.feature.booking.BookingMenuStep
import com.example.feature.booking.BookingScreen
import com.example.feature.booking.DishPopUp
import com.example.feature.dish3d.DishApart
import com.example.feature.dish3d.rememberDishApart
import com.example.looks.assertReadable
import com.example.looks.keep
import com.example.ui.BookingActions
import com.example.ui.BookingConfirmation
import com.example.ui.BookingUiState
import com.example.ui.QuotationEmailStatus
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every booking step and saves a picture of it in `build/screens`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class BookingScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val menu: List<MenuDish> by lazy {
        val type = Types.newParameterizedType(List::class.java, MenuDish::class.java)
        val json = context.assets.open("default_menu.json").bufferedReader().readText()
        Moshi.Builder().build().adapter<List<MenuDish>>(type).fromJson(json)!!
    }
    private val actions = RecordingActions()

    private val draft by lazy {
        BookingDraft(
            eventType = BookingEventType.OFFICE,
            meals = listOf(BookingMeal.BREAKFAST, BookingMeal.LUNCH),
            pax = 60,
            dishes = menu.filter { it.category == "breakfast" }.take(1) + menu.filter { it.category == "lunch" }.take(3),
            company = "Contoh Sdn Bhd",
            name = "Ahmad bin Abdullah",
            phone = "012-345 6789",
            email = "ahmad@example.com",
            date = "2027-01-06",
            time = "12:30",
            location = "Menara Contoh, Presint 2, Putrajaya",
        )
    }

    @Before
    fun drawImagesImmediately() {
        Coil.setImageLoader(
            ImageLoader.Builder(context).dispatcher(Dispatchers.Main.immediate).allowHardware(false).build(),
        )
    }

    @Test
    fun `a long press on a dish tells more and chooses nothing`() {
        val dish = draft.dishes.first()
        show("2-hidangan-ringkas", BookingUiState(step = 2, draft = draft, menu = menu, isMenuLoading = false))
        compose.onAllNodes(hasText(dish.description(english = false))).assertCountEquals(0)
        compose.onNodeWithTag("dish_${dish.id}").assertIsOn().performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertExists()
        compose.onNode(hasText(dish.description(english = false))).assertExists()
        assertEquals(emptyList<String>(), actions.calls)
        val sheet = (compose.onNodeWithTag("dish_details").fetchSemanticsNode().root as ViewRootForTest).view.rootView
        compose.runOnUiThread {
            val picture = Bitmap.createBitmap(sheet.width, sheet.height, Bitmap.Config.ARGB_8888)
            sheet.draw(Canvas(picture))
            picture.keep("2-hidangan-keterangan")
        }
        compose.onNode(hasText(dish.description(english = false))).performTouchInput { click(center) }
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertExists()
        compose.onNodeWithTag("dish_details").performTouchInput { click(Offset(centerX, 20f)) }
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertDoesNotExist()

        compose.onNodeWithTag("dish_${dish.id}").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertDoesNotExist()

        compose.onNodeWithTag("dish_${dish.id}").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Tutup")).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertDoesNotExist()
        assertEquals(emptyList<String>(), actions.calls)

        compose.onNodeWithTag("dish_${dish.id}").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithTag("dish_choose").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dish_details").assertDoesNotExist()
        assertEquals(1, actions.calls.size)
    }

    @Test fun dishPopUpInLight() = dishPopUp("2-hidangan-kad-cerah", menu.first { it.category == "lunch" }, AppThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun dishPopUpSideways() = dishPopUp("2-hidangan-kad-melintang", menu.first { it.category == "lunch" })

    /** The picture is on the website and the phone is offline, or the dish has none. */
    @Test
    fun dishPopUpWithoutPicture() = dishPopUp("2-hidangan-kad-tiada-gambar", menu.first { it.category == "lunch" }.copy(image = null))

    private val nasiLemak = MenuDish(
        "nasi_lemak_ayam_goreng", nameBm = "Nasi Lemak Ayam Goreng", descBm = "Nasi lemak santan wangi bersama ayam goreng berempah rangup & sambal tumis",
        category = "breakfast", image = "/assets/dishes/cutouts/nasi_lemak_ayam_goreng.webp",
    )

    @Test fun dishApart() = dishApart("2-hidangan-terurai", AppThemeMode.DARK)

    @Test fun dishApartInLight() = dishApart("2-hidangan-terurai-cerah", AppThemeMode.LIGHT)

    /** The parts themselves are drawn by the graphics chip, which only the emulator has; here are the card and the names. */
    private fun dishApart(name: String, theme: AppThemeMode) {
        val calls = mutableListOf<String>()
        lateinit var apart: DishApart
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    apart = rememberDishApart("")
                    DishPopUp(nasiLemak, false, false, { calls += "choose" }, { calls += "close" }, Modifier, apart)
                }
            }
        }
        compose.runOnIdle { apart.isReady = true }
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        assertEquals(1f, apart.open)
        picture(name)
        // A finger that slides over it does nothing.
        compose.onNodeWithTag("dish_details").performTouchInput { swipe(Offset(centerX, 200f), Offset(centerX, 1_000f), 300) }
        compose.waitForIdle()
        assertEquals(1f, apart.open)
        // A tap on the dish puts it together, and the card stays.
        compose.onNodeWithTag("dish_parts").performTouchInput { click(Offset(centerX, height * 0.8f)) }
        compose.waitForIdle()
        assertEquals(0f, apart.open)
        assertEquals(emptyList<String>(), calls)
        // The lower half of the plate lies over the card, and is the dish all the same.
        compose.onNodeWithTag("dish_parts").performTouchInput { click(Offset(centerX, height * 0.8f)) }
        compose.waitForIdle()
        assertEquals(1f, apart.open)
        // The button works under the parts. The dish is whole before the card closes, and a second tap does not undo the choice.
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.onNodeWithTag("dish_choose").performTouchInput { click() } }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf("choose"), calls)
        assertTrue(apart.open in 0.01f..0.99f)
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(listOf("choose", "close"), calls)
        assertEquals(0f, apart.open)
        // Someone in a hurry closes twice: the second time it goes at once.
        calls.clear()
        compose.runOnIdle { apart.show(true) }
        compose.mainClock.advanceTimeBy(3_000)
        repeat(2) { compose.onNodeWithTag("dish_details").performTouchInput { click(Offset(centerX, 20f)) } }
        assertEquals(listOf("close"), calls)
        // The graphics chip goes while the card is closing: it closes all the same.
        calls.clear()
        compose.mainClock.advanceTimeBy(1_000)
        compose.runOnIdle { apart.show(true) }
        compose.mainClock.advanceTimeBy(3_000)
        compose.runOnIdle { apart.close { calls += "close" } }
        assertEquals(emptyList<String>(), calls)
        compose.runOnIdle { apart.giveUp() }
        assertEquals(listOf("close"), calls)
        compose.mainClock.autoAdvance = true
        // Android took the graphics chip away: the picture and the plain card come back.
        compose.waitForIdle()
        compose.onNodeWithTag("dish_scene").assertDoesNotExist()
        calls.clear()
        compose.onNodeWithTag("dish_details").performTouchInput { click(Offset(centerX, 20f)) }
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun `a dish is whole while it moves and comes apart once it stands still`() {
        fun settle() {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(3_000)
            compose.waitForIdle()
        }
        var isStill by mutableStateOf(false)
        lateinit var apart: DishApart
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(AppThemeMode.DARK) {
                    apart = rememberDishApart("")
                    DishPopUp(nasiLemak, false, true, null, {}, Modifier, apart, isStill = isStill)
                }
            }
        }
        compose.runOnIdle { apart.isReady = true }
        settle()
        assertEquals(0f, apart.open)
        compose.runOnIdle { isStill = true }
        settle()
        assertEquals(1f, apart.open)
        compose.runOnIdle { isStill = false }
        settle()
        assertEquals(0f, apart.open)
        // The finger let go half way, so the dish came back to its place.
        compose.runOnIdle { isStill = true }
        settle()
        assertEquals(1f, apart.open)
        // Someone who put it together by hand does not get it apart again.
        compose.runOnIdle { apart.toggle() }
        settle()
        compose.runOnIdle { isStill = false }
        settle()
        compose.runOnIdle { isStill = true }
        settle()
        assertEquals(0f, apart.open)
    }

    private fun dishPopUp(name: String, dish: MenuDish, theme: AppThemeMode = AppThemeMode.DARK) {
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    Surface(color = MaterialTheme.colorScheme.background) { DishPopUp(dish, false, true, {}, {}, Modifier) }
                }
            }
        }
        compose.waitForIdle()
        picture(name)
        compose.onNodeWithTag("dish_choose").assertIsDisplayed()
    }

    @Test
    fun eventStep() {
        show("1-majlis", BookingUiState(draft = draft))
        compose.onNodeWithTag("booking_primary").performClick()
        assertEquals(listOf("next"), actions.calls)
    }

    @Test
    fun datePicker() {
        show("7-kalendar", BookingUiState(step = 3, draft = draft))
        compose.onNodeWithTag("booking_date").performClick()
        // The dialog has its own window; it must still use the language chosen in the app.
        compose.onNodeWithText("Batal").assertIsDisplayed()
    }

    @Test
    fun menuStep() {
        show("2-menu", BookingUiState(step = 2, draft = draft, menu = menu, isMenuLoading = false))
        compose.onNodeWithTag("dish_${draft.dishes.first().id}").performClick()
        assertEquals(listOf("dish ${draft.dishes.first().id}"), actions.calls)
    }

    @Test fun kuihStep() = kuihStep("2-menu-kuih", AppThemeMode.DARK)

    @Test fun kuihStepInLight() = kuihStep("2-menu-kuih-cerah", AppThemeMode.LIGHT)

    /** The box of a chosen kuih asks how many pieces each person gets; no other box does. */
    private fun kuihStep(name: String, theme: AppThemeMode) {
        val kuih = menu.first { it.id == "kuih_muih_campur_sarapan" }
        val breakfast = menu.filter { it.category == "breakfast" }
        var order by mutableStateOf(draft.copy(meals = listOf(BookingMeal.BREAKFAST), dishes = breakfast.take(1)).with(kuih))
        val live = object : BookingActions by actions {
            override fun edit(change: (BookingDraft) -> BookingDraft) { order = change(order) }
        }
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        BookingScreen(BookingUiState(step = 2, draft = order, menu = menu, isMenuLoading = false), live, AppLanguage.BAHASA_MELAYU, onViewOrders = {})
                    }
                }
            }
        }
        compose.onNodeWithTag("booking_menu_grid").performScrollToNode(hasTestTag("dish_${kuih.id}"))
        compose.onNodeWithTag("booking_menu_grid").performTouchInput { swipe(Offset(centerX, height * 0.6f), Offset(centerX, height * 0.4f), 400) }
        compose.waitForIdle()
        fun pcs() = order.dishes.first { it.id == kuih.id }.pcsPerPax
        assertEquals(2, pcs())
        val more = compose.onNodeWithContentDescription("Kuih Muih Campur: tambah satu")
        val less = compose.onNodeWithContentDescription("Kuih Muih Campur: kurang satu")
        less.performClick()
        assertEquals(1, pcs())
        less.assertIsNotEnabled()
        repeat(9) { more.performClick() }
        assertEquals(10, pcs())
        more.assertIsNotEnabled()
        repeat(6) { less.performClick() }
        compose.waitForIdle()
        compose.onNodeWithText("4 pcs").assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
        picture(name)
    }

    /** Two cards side by side leave little room between the buttons: "10 pcs" and "per pax" still take one line each. */
    @Test
    @Config(qualifiers = "w360dp-h780dp-xhdpi")
    fun `the pieces of kuih are not squeezed on a narrow phone`() {
        val kuih = menu.first { it.id == "kuih_muih_campur_sarapan" }
        val others = menu.filter { it.category == "breakfast" && it.id != kuih.id }.take(1)
        val order = draft.copy(meals = listOf(BookingMeal.BREAKFAST), dishes = emptyList()).with(kuih).withPcs(kuih.id, 10)
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(AppThemeMode.LIGHT) {
                    BookingMenuStep(order, listOf(kuih) + others, false, false, false, {}, {}, {}, PaddingValues(20.dp), {}, { Modifier })
                }
            }
        }
        val card = compose.onNodeWithTag("dish_${kuih.id}").getUnclippedBoundsInRoot()
        listOf("10 pcs", "per pax").forEach { words ->
            val text = compose.onNodeWithText(words, useUnmergedTree = true)
            val lines = mutableListOf<TextLayoutResult>()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(lines) }
            assertEquals(words, 1, lines.single().lineCount)
            val place = text.getUnclippedBoundsInRoot()
            assertEquals(words, (card.left + card.right).value / 2, (place.left + place.right).value / 2, 1f)
        }
    }

    @Test
    fun `the review names the pieces of kuih`() {
        val kuih = menu.first { it.id == "kuih_muih_campur_sarapan" }
        show("4-semak-kuih", BookingUiState(step = 4, draft = draft.with(kuih).withPcs(kuih.id, 4)))
        compose.onNodeWithText("4 pcs per pax").assertExists()
    }

    @Test
    fun `a chosen dish flies to the foot of the page`() {
        compose.mainClock.autoAdvance = false
        val state = BookingUiState(step = 2, draft = draft.copy(dishes = draft.dishes.drop(1)), menu = menu, isMenuLoading = false)
        show("2-menu-sebelum", state, afterMillis = 600)
        compose.onNodeWithTag("dish_${draft.dishes.first().id}").performClick()
        compose.mainClock.advanceTimeBy(240)
        picture("2-menu-terbang")
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(listOf("dish ${draft.dishes.first().id}"), actions.calls)
    }

    @Test fun orderPreview() = orderPreview("8-pratonton", AppThemeMode.DARK)

    @Test fun orderPreviewInLight() = orderPreview("8-pratonton-cerah", AppThemeMode.LIGHT)

    private fun orderPreview(name: String, theme: AppThemeMode) {
        val order = draft.copy(dishes = listOf(nasiLemak) + draft.dishes)
        show(null, BookingUiState(step = 4, draft = order), theme)
        // The dish that is pressed is the one that opens.
        compose.onNodeWithTag("preview_${nasiLemak.id}").performScrollTo().performClick()
        fun card(dish: MenuDish) = compose.onNodeWithText(dish.name(english = false)).assertIsDisplayed()
        card(order.dishes[0])
        // The review is only looked at.
        compose.onNodeWithTag("dish_choose").assertDoesNotExist()
        picture(name)
        compose.onNodeWithContentDescription(order.dishes[1].name(english = false)).performClick()
        compose.waitForIdle()
        card(order.dishes[1])
        // A finger does what the row does, also on the card.
        compose.onNodeWithTag("order_preview").performTouchInput { swipe(Offset(width * 0.2f, centerY), Offset(width * 0.9f, centerY), 200) }
        compose.waitForIdle()
        card(order.dishes[0])
        compose.onNodeWithTag("order_preview").performTouchInput { click(Offset(centerX, 20f)) }
        compose.waitForIdle()
        compose.onNodeWithTag("order_preview").assertDoesNotExist()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun menuStepLight() = show(
        "2-menu-siang",
        BookingUiState(step = 2, draft = draft, menu = menu, isMenuLoading = false),
        AppThemeMode.LIGHT,
    )

    @Test
    fun `the rule of sixty is said on its own days only`() {
        val rule = "Hujung minggu dan cuti umum memerlukan minimum 60 pax."
        var state by mutableStateOf(BookingUiState(step = 1, draft = draft.copy(date = "", pax = 50, paxByMeal = null)))
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(AppThemeMode.DARK) {
                    BookingScreen(state, actions, AppLanguage.BAHASA_MELAYU, onViewOrders = {})
                }
            }
        }
        fun said(step: Int, date: String, pax: Int, isSaid: Boolean) {
            state = state.copy(step = step, draft = state.draft.copy(date = date, pax = pax))
            compose.waitForIdle()
            compose.onAllNodesWithText(rule).assertCountEquals(if (isSaid) 1 else 0)
        }
        said(1, "", 50, false)
        said(3, "2026-12-28", 50, false) // Monday
        said(3, "2026-12-26", 50, true) // Saturday, at once and without pressing on
        said(3, "2026-12-26", 60, false)
        said(3, "2026-12-25", 59, true) // Friday, Christmas
        said(1, "2026-12-26", 50, true) // back to change the number
    }

    @Test
    fun `a missing meal is said once, beside the meals`() {
        show(null, BookingUiState(step = 1, issues = mapOf(BookingField.MEALS to BookingIssue.MEAL_REQUIRED), problemCount = 1))
        compose.onAllNodesWithText("Pilih sekurang-kurangnya satu sajian.").assertCountEquals(1)
        compose.onNodeWithText("Pilih sekurang-kurangnya satu sajian.").assertIsDisplayed()
    }

    @Test
    fun detailsStep() = show(
        "3-butiran",
        BookingUiState(
            step = 3,
            draft = draft.copy(date = "2026-12-25", pax = 40),
            issues = mapOf(BookingField.DATE to BookingIssue.RESTRICTED_DAY_MINIMUM),
        ),
    )

    @Test
    fun reviewStep() {
        show("4-semak", BookingUiState(step = 4, draft = draft))
        compose.onNodeWithTag("booking_primary").performClick()
        assertEquals(listOf("submit bm"), actions.calls)
    }

    @Test
    fun reviewInLight() {
        val full = draft.copy(eventType = BookingEventType.OFFICE, company = "Contoh Sdn Bhd", department = "Bahagian Kewangan", email = "ahmad@example.com")
        show("4-semak-cerah", BookingUiState(step = 4, draft = full), AppThemeMode.LIGHT)
        compose.onNodeWithText("Contoh Sdn Bhd").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ubah: Menu").performScrollTo().performClick()
        assertEquals(listOf("goTo 2"), actions.calls)
    }

    @Test
    fun unconfirmed() = show("5-belum-sah", BookingUiState(step = 4, draft = draft, hasUnconfirmedRequest = true))

    @Test
    fun confirmed() = show(
        "6-siap",
        confirmed,
    )

    private val confirmed = BookingUiState(
        step = 4,
        confirmation = BookingConfirmation("id", "QT260001", QuotationEmailStatus.SENT, "ahmad@example.com"),
    )

    /** The rings and the sweep of light are gone after a second, so their pictures are taken on the way. */
    @Test
    fun confirmedOnTheWay() {
        compose.mainClock.autoAdvance = false
        show("6-siap-gelang-cerah", confirmed, AppThemeMode.LIGHT, afterMillis = 330)
        compose.mainClock.advanceTimeBy(420)
        picture("6-siap-kilau-cerah")
    }

    /** No [name] keeps no picture. */
    private fun show(name: String?, state: BookingUiState, theme: AppThemeMode = AppThemeMode.DARK, afterMillis: Long = 0) {
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme(theme) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        BookingScreen(state, actions, AppLanguage.BAHASA_MELAYU, onViewOrders = {})
                    }
                }
            }
        }
        if (afterMillis == 0L) compose.waitForIdle() else compose.mainClock.advanceTimeBy(afterMillis)
        if (name != null) picture(name)
    }

    private fun picture(name: String) {
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            picture.keep(name)
        }
        compose.assertReadable(name)
    }

    private class RecordingActions : BookingActions {
        val calls = mutableListOf<String>()
        override fun edit(change: (BookingDraft) -> BookingDraft) { calls += "edit" }
        override fun toggleDish(dish: MenuDish) { calls += "dish ${dish.id}" }
        override fun searchLocation(text: String) { calls += "search" }
        override fun pickLocation(suggestion: LocationSuggestionDto) { calls += "pick" }
        override fun pickSavedLocation(location: com.example.domain.model.SavedLocation) { calls += "saved ${location.id}" }
        override fun next() { calls += "next" }
        override fun back() { calls += "back" }
        override fun goTo(step: Int) { calls += "goTo $step" }
        override fun retryMenu() { calls += "retry" }
        override fun submit(lang: String) { calls += "submit $lang" }
        override fun discardUnconfirmed() { calls += "discard" }
        override fun startNew() { calls += "new" }
        override fun pickOnMap(place: com.example.domain.model.PickedPlace) { calls += "map" }
        override fun typeLocation(text: String) { calls += "typed $text" }
        override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
        override fun sendVerificationEmail() { calls += "verify" }
        override fun emailVerified() { calls += "verified" }
    }
}
