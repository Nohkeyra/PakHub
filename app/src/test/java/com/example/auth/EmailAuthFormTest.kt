package com.example.auth

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.core.auth.EmailAuthInput
import com.example.core.auth.EmailAuthMode
import com.example.core.auth.EmailAuthResult
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.feature.auth.EmailAuthForm
import com.example.ui.theme.RestoranWawasanTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class EmailAuthFormTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val sent = mutableListOf<EmailAuthInput>()
    private var answer = EmailAuthResult.SUCCESS
    private var signedIn = 0

    @Before
    fun open() = compose.setContent {
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                        EmailAuthForm(onSubmit = { sent += it; answer }, onSignedIn = { signedIn++ })
                    }
                }
            }
        }
    }

    private fun type(tag: String, text: String) = compose.onNodeWithTag(tag).performTextInput(text)
    private fun send() = compose.onNodeWithTag("email_auth_submit").performClick()

    @Test
    fun signIn() {
        send()
        assertEquals(0, sent.size)
        type("email_auth_email", "ali@example.com")
        type("email_auth_password", "contoh123")
        send()
        assertEquals(EmailAuthInput(EmailAuthMode.SIGN_IN, "ali@example.com", "contoh123"), sent.single())
        assertEquals(1, signedIn)
    }

    @Test
    fun wrongPasswordStaysOnTheForm() {
        answer = EmailAuthResult.WRONG_CREDENTIALS
        type("email_auth_email", "ali@example.com")
        type("email_auth_password", "contoh123")
        send()
        compose.onNodeWithText("E-mel atau kata laluan tidak sah.").assertIsDisplayed()
        assertEquals(0, signedIn)
        save("8-log-masuk")
    }

    @Test
    fun registerNeedsNameAndPhone() {
        compose.onNodeWithText("Belum ada akaun? Daftar").performClick()
        type("email_auth_email", "ali@example.com")
        type("email_auth_password", "contoh123")
        send()
        assertEquals(0, sent.size)
        type("email_auth_name", "Ali")
        type("email_auth_phone", "0123456789")
        send()
        assertEquals(EmailAuthMode.REGISTER, sent.single().mode)
    }

    @Test
    fun resetReturnsToSignInWithoutSigningIn() {
        compose.onNodeWithText("Lupa kata laluan?").performClick()
        type("email_auth_email", "ali@example.com")
        send()
        compose.onNodeWithTag("email_auth_message").assertIsDisplayed()
        compose.onNodeWithTag("email_auth_password").assertIsDisplayed()
        assertEquals(0, signedIn)
    }

    private fun save(name: String) = compose.runOnUiThread {
        val view = compose.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        File("build/screens").mkdirs()
        File("build/screens/$name.jpg").outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 70, it) }
    }
}
