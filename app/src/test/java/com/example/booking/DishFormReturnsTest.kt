package com.example.booking

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.domain.booking.MenuDish
import com.example.feature.menuadmin.DishFields
import com.example.feature.menuadmin.DishForm
import com.example.ui.MenuAdminViewModel
import com.example.ui.theme.RestoranWawasanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android may close the app behind the photo picker. Only what was saved is left then: no model, no remembered state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class DishFormReturnsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `what was typed about a new dish is there again`() {
        val saved = SavedStateHandle()
        val models = mutableListOf<MenuAdminViewModel>()
        val phone = StateRestorationTester(compose)
        phone.setContent {
            val model = remember { MenuAdminViewModel(DishPictureUploadTest.Offline(compose.activity), saved).also { models += it } }
            val state by model.state.collectAsState()
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme {
                    // Without the dialog around it: Robolectric never comes to rest with a text field in a dialog.
                    state.editing?.let { dish -> DishFields(rememberSaveable(dish, saver = DishForm.saver(dish)) { DishForm(dish) }, null, null) }
                }
            }
        }
        compose.runOnIdle { models.single().edit(MenuDish("", category = "lunch")) }
        compose.onNodeWithText("Nama (BM)").performTextInput("Ikan Bakar")
        phone.emulateSavedInstanceStateRestore()
        assertEquals("the model is a new one", 2, models.size)
        compose.onNodeWithText("Ikan Bakar").assertExists()
    }
}
