package com.example.feature.welcome

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LanguageSwitch
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.ThemeSwitch
import com.example.core.designsystem.WelcomeClothFoot
import com.example.core.designsystem.softButtonColors
import com.example.feature.more.BusyButton
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.WawasanWelcomeEdge

/**
 * First screen without an account: the sign hung on a plaster wall with palm leaves, the neon one in dark mode.
 * [onSettings] also leads to Help, so it stays reachable before signing in.
 */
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
        val isLow = maxHeight < 500.dp
        Image(
            painter = painterResource(if (isDark) R.drawable.welcome_wall_night else R.drawable.welcome_wall_day),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopStart,
            modifier = Modifier.fillMaxSize(),
        )
        // On a phone held sideways the texts would lie on the pattern.
        if (maxHeight >= 600.dp) WelcomeClothFoot(Modifier.align(Alignment.BottomCenter).height(maxHeight * 0.33f))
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
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                LanguageSwitch(onToggleLanguage, isPlain = true)
                ThemeSwitch(isPlain = true)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The picture holds the sign with its shadow or its light around it, so it reaches past its own place.
                val sign = if (isLow) 112.dp else 168.dp
                Box(Modifier.size(sign), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(if (isDark) R.drawable.welcome_sign_night else R.drawable.welcome_sign_day),
                        contentDescription = stringResource(R.string.brand_emblem_desc),
                        modifier = Modifier.requiredSize(sign * (315f / 170f)).graphicsLayer { alpha = glow.value },
                    )
                }
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Bismillah(Modifier.padding(vertical = 16.dp))
                Text(
                    stringResource(R.string.welcome_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
            Column(Modifier.padding(top = if (isLow) 16.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BusyButton(stringResource(R.string.welcome_book), onClick = onBook, modifier = Modifier.testTag("welcome_book"))
                SoftButton(
                    onClick = onSignIn,
                    colors = softButtonColors(MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .then(if (isDark) Modifier else Modifier.border(1.5.dp, WawasanWelcomeEdge, CircleShape))
                        .testTag("welcome_sign_in"),
                ) { Text(stringResource(R.string.welcome_sign_in)) }
                // It stands on the cloth, so it carries its own quiet ground.
                TextButton(
                    onClick = onSettings,
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                        contentColor = WawasanTheme.colors.textMuted,
                    ),
                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("welcome_settings"),
                ) { Text(stringResource(R.string.welcome_help)) }
            }
        }
    }
}
