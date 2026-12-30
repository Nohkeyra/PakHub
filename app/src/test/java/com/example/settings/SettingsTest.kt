package com.example.settings

import org.junit.Assert.assertNull
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import org.robolectric.RuntimeEnvironment
import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.core.preferences.DataStoreAppPreferencesRepository
import com.example.core.preferences.TextSize
import com.example.core.preferences.UiPreferences
import com.example.data.repository.UpdateCheck
import com.example.data.repository.UpdateState
import com.example.feature.settings.AccountSettings
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.TemporaryFiles
import com.example.push.PushManager
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi", application = android.app.Application::class)
@OptIn(ExperimentalMaterial3Api::class)
class SettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `text size counts on top of Android's and also in a dialog`() {
        Settings.System.putFloat(context.contentResolver, Settings.System.FONT_SCALE, 1.2f)
        var chosen by mutableFloatStateOf(TextSize.LARGEST.scale)
        var isOpen by mutableStateOf(false)
        var onPage = 0f
        var inDialog = 0f
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU, chosen) {
                onPage = LocalDensity.current.fontScale
                if (isOpen) AlertDialog({}, {}, text = { inDialog = LocalDensity.current.fontScale; Text("x") })
            }
        }
        compose.waitForIdle()
        isOpen = true
        compose.waitForIdle()
        assertEquals(1.5f, onPage, 0.001f)
        assertEquals(1.5f, inDialog, 0.001f)
        isOpen = false
        chosen = 1f
        compose.waitForIdle()
        isOpen = true
        compose.waitForIdle()
        assertEquals(1.2f, onPage, 0.001f)
        assertEquals(1.2f, inDialog, 0.001f)
    }

    @Test
    fun `vibration off is off in a dialog and a sheet too`() {
        var vibrates by mutableStateOf(false)
        lateinit var ofPhone: HapticFeedback
        lateinit var inDialog: HapticFeedback
        lateinit var inSheet: HapticFeedback
        compose.setContent {
            ofPhone = LocalHapticFeedback.current
            RestoranWawasanTheme(vibrates = vibrates) {
                AlertDialog({}, {}, text = { inDialog = LocalHapticFeedback.current })
                ModalBottomSheet({}) { inSheet = LocalHapticFeedback.current }
            }
        }
        compose.waitForIdle()
        listOf(inDialog, inSheet).forEach { assertTrue(it.javaClass.name, it.javaClass.name.endsWith("Still")) }
        vibrates = true
        compose.waitForIdle()
        listOf(inDialog, inSheet).forEach { assertFalse(it.javaClass.name.endsWith("Still")) }
        assertSame(ofPhone, inDialog)
    }

    @Test
    fun `the test notification shows once notifications are on`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        PushManager.createChannel(app)
        app.getSharedPreferences("wawasan_device", Context.MODE_PRIVATE).edit().putBoolean("push_enabled", true).commit()
        val account = AccountSettings(isAdmin = false, muted = emptySet(), onNotice = { _, _ -> true })
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme { SettingsScreen(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU), {}, {}, account) }
            }
        }
        compose.onNode(hasText("Hantar") and hasClickAction()).performClick()
        compose.waitForIdle()
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals("Notifikasi sampai ke telefon ini.", shown.extras.getCharSequence("android.text").toString())
    }

    @Test
    fun `every choice reaches the preferences`() {
        var kept by mutableStateOf(UiPreferences(chosenLanguage = AppLanguage.BAHASA_MELAYU))
        compose.setContent {
            LocalizedContent(kept.language, kept.textSize.scale) {
                RestoranWawasanTheme(kept.themeMode) { SettingsScreen(kept, { kept = it(kept) }, {}) }
            }
        }
        compose.onNodeWithTag("text_size").performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        listOf("Cerah", "Getaran", "Bunyi pembuka", "Kekalkan skrin menyala", "Skrin penuh", "English").forEach {
            val button = hasText(it) and hasClickAction()
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(button)
            compose.onNode(button).performClick()
            compose.waitForIdle()
        }
        assertEquals(UiPreferences(AppThemeMode.LIGHT, AppLanguage.ENGLISH, TextSize.LARGEST, false, true, true, hasOpenerSound = false), kept)
    }

    @Test
    fun `the language of the phone is followed until one is chosen`() {
        RuntimeEnvironment.setQualifiers("+ms-rMY")
        assertEquals(AppLanguage.BAHASA_MELAYU, UiPreferences().language)
        assertEquals(AppLanguage.ENGLISH, UiPreferences(chosenLanguage = AppLanguage.ENGLISH).language)
        RuntimeEnvironment.setQualifiers("+en-rUS")
        assertEquals(AppLanguage.ENGLISH, UiPreferences().language)
    }

    @Test
    fun `the value older versions saved by themselves does not count as a choice`() {
        val repository = DataStoreAppPreferencesRepository(ApplicationProvider.getApplicationContext())
        val tag = stringPreferencesKey("language_tag")
        assertNull(repository.read(preferencesOf(tag to "en")).chosenLanguage)
        assertEquals(AppLanguage.BAHASA_MELAYU, repository.read(preferencesOf(tag to "ms")).chosenLanguage)
        val choice = stringPreferencesKey("language_choice")
        assertNull(repository.read(preferencesOf(choice to "system", tag to "ms")).chosenLanguage)
        assertEquals(AppLanguage.ENGLISH, repository.read(preferencesOf(choice to "en")).chosenLanguage)
    }

    @Test
    fun `system colours are those of the phone`() {
        RuntimeEnvironment.setQualifiers("+night")
        assertTrue(AppThemeMode.SYSTEM.isDark())
        RuntimeEnvironment.setQualifiers("+notnight")
        assertFalse(AppThemeMode.SYSTEM.isDark())
        assertTrue(AppThemeMode.DARK.isDark())
    }

    @Test
    fun `the version row asks and answers`() {
        var update by mutableStateOf(UpdateState())
        var asked = 0
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) {
                RestoranWawasanTheme { SettingsScreen(UiPreferences(), {}, {}, update = update, onCheckUpdate = { asked++ }) }
            }
        }
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        list.performScrollToNode(hasText("Semak"))
        compose.onNode(hasText("Semak") and hasClickAction()).performClick()
        compose.waitForIdle()
        assertEquals(1, asked)
        update = UpdateState(check = UpdateCheck.LATEST)
        compose.waitForIdle()
        list.performScrollToNode(hasText("Ini versi terbaru", substring = true))
        update = UpdateState(check = UpdateCheck.FAILED)
        compose.waitForIdle()
        list.performScrollToNode(hasText("Tidak dapat semak", substring = true))
    }

    @Test
    fun `choices are read back as they were kept`() = runBlocking {
        val repository = DataStoreAppPreferencesRepository(context)
        assertEquals(UiPreferences(), repository.preferences.first())
        val chosen = UiPreferences(AppThemeMode.LIGHT, AppLanguage.BAHASA_MELAYU, TextSize.SMALL, false, true, true)
        repository.update { chosen }
        assertEquals(chosen, repository.preferences.first())
    }

    @Test
    fun `clearing removes what can be fetched again and nothing else`() = runBlocking {
        val pdf = File(context.cacheDir, "pdfs/RW.pdf").apply { parentFile?.mkdirs(); writeText("12345") }
        val draft = File(context.filesDir, "draft").apply { writeText("keep") }
        assertTrue(TemporaryFiles.size(context) >= 5)
        TemporaryFiles.clear(context)
        assertFalse(pdf.exists())
        assertEquals("keep", draft.readText())
    }
}
