package com.example.feature.welcome

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.LanguageSwitch
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.ThemeSwitch
import com.example.feature.more.BusyButton
import com.example.ui.theme.WawasanTheme

/** First screen without an account. The neon sign belongs to dark mode only; light mode keeps the original logo. */
@Composable
fun WelcomeScreen(
    onToggleLanguage: () -> Unit,
    onSettings: () -> Unit,
    onBook: () -> Unit,
    onSignIn: () -> Unit,
) {
    val isDark = WawasanTheme.colors.isDark
    val context = LocalContext.current
    val glow = remember(isDark) { Animatable(1f) }
    LaunchedEffect(isDark) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (!isDark || scale == 0f) return@LaunchedEffect
        // A tube that catches: two short flickers, then steady light.
        glow.snapTo(0.15f)
        glow.animateTo(1f, keyframes {
            durationMillis = 1_100
            0.8f at 120
            0.25f at 220
            0.9f at 380
            0.4f at 480
            1f at 900
        })
    }
    // Sideways or with large text the content is taller than the screen, so it scrolls.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxHeight = maxHeight
        // On a phone held sideways the texts would lie on the pattern.
        if (maxHeight >= 600.dp) BatikClothFoot(Modifier.align(Alignment.BottomCenter).height(maxHeight * 0.33f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .safeDrawingPadding()
                .padding(24.dp)
                .testTag("welcome_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.End)) {
                LanguageSwitch(onToggleLanguage)
                ThemeSwitch()
                RoundIconButton(
                    Icons.Outlined.Settings, stringResource(R.string.settings_title), onSettings, Modifier.testTag("welcome_settings"),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(if (isDark) R.drawable.wawasan_neon_sign else R.drawable.wawasan_official_logo),
                    contentDescription = stringResource(R.string.brand_emblem_desc),
                    modifier = Modifier.size(if (maxHeight < 500.dp) 150.dp else 260.dp).graphicsLayer { alpha = glow.value },
                )
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.welcome_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BusyButton(stringResource(R.string.welcome_book), onClick = onBook, modifier = Modifier.testTag("welcome_book"))
                OutlinedButton(
                    onClick = onSignIn,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("welcome_sign_in"),
                ) { Text(stringResource(R.string.welcome_sign_in)) }
            }
        }
    }
}
