package com.example.auth

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.core.auth.EmailCodeCheck
import com.example.core.auth.EmailCodeProblem
import com.example.core.auth.EmailCodeRequest
import com.example.core.auth.EmailCodeSending
import com.example.core.auth.EmailCodes
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizedContent
import com.example.feature.auth.EmailCodeForm
import com.example.ui.theme.RestoranWawasanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class EmailCodeFormTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val sent = mutableListOf<String>()
    private val tried = mutableListOf<String>()
    private var signedIn = 0
    private var sending: EmailCodeProblem? = null

    private val codes = object : EmailCodes {
        override suspend fun send(email: String, lang: String): EmailCodeSending {
            sent += "$email $lang"
            return sending?.let { EmailCodeSending.Failed(it) }
                ?: EmailCodeSending.Sent(EmailCodeRequest("r${sent.size}", email, resendAfterSeconds = 60))
        }

        override suspend fun check(request: EmailCodeRequest, code: String): EmailCodeCheck {
            tried += "${request.requestId} $code"
            return if (code == "123456") EmailCodeCheck.SignedIn else EmailCodeCheck.Failed(EmailCodeProblem.WRONG, 5 - tried.size)
        }
    }

    private fun open(fixedEmail: String? = null) = compose.setContent {
        LocalizedContent(AppLanguage.BAHASA_MELAYU) {
            RestoranWawasanTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                        EmailCodeForm(codes, "bm", onSignedIn = { signedIn++ }, fixedEmail = fixedEmail)
                    }
                }
            }
        }
    }

    private fun send() = compose.onNodeWithTag("email_code_submit").performClick()

    @Test
    fun aWrongCodeStaysAndTheRightOneSignsIn() {
        open()
        send()
        compose.onNodeWithText("Masukkan alamat e-mel yang sah.").assertIsDisplayed()
        assertEquals(0, sent.size)
        compose.onNodeWithTag("email_code_email").performTextInput("ali@example.com")
        send()
        compose.onNodeWithText("Kod dihantar ke ali@example.com. Kod sah selama 10 minit.").assertIsDisplayed()
        compose.onNodeWithTag("email_code_resend").assertIsNotEnabled()

        // The first complete code goes out by itself.
        compose.onNodeWithTag("email_code_code").performTextInput("111111")
        compose.onNodeWithText("Kod itu tidak betul. Tinggal 4 cubaan.").assertIsDisplayed()
        assertEquals(0, signedIn)

        // After a wrong one the person sends it, also when it was pasted with a space.
        compose.onNodeWithTag("email_code_code").performTextReplacement("123 456")
        assertEquals(listOf("r1 111111"), tried)
        send()
        assertEquals(listOf("r1 111111", "r1 123456"), tried)
        assertEquals(1, signedIn)
        assertEquals(listOf("ali@example.com bm"), sent)
    }

    @Test
    fun aKnownAddressGetsItsCodeAtOnce() {
        open(fixedEmail = "ali@example.com")
        compose.waitForIdle()
        assertEquals(listOf("ali@example.com bm"), sent)
        compose.onNodeWithTag("email_code_email").assertDoesNotExist()
        compose.onNodeWithText("Tukar e-mel").assertDoesNotExist()
    }

    @Test
    fun aServerWithoutCodesPointsToTheOtherWays() {
        sending = EmailCodeProblem.UNAVAILABLE
        open()
        compose.onNodeWithTag("email_code_email").performTextInput("ali@example.com")
        send()
        compose.onNodeWithText("Kod tidak dapat dihantar sekarang. Guna Google atau kata laluan.").assertIsDisplayed()
        assertEquals(0, signedIn)
    }
}
