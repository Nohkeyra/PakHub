package com.example.feature.booking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.core.designsystem.plateShadow
import com.example.domain.booking.MenuDish
import com.example.domain.booking.UploadedPicture
import com.example.feature.dish3d.DishCache
import com.example.ui.theme.WawasanTheme

private const val WEB_ASSET_HOST = "https://wawasanhub.vercel.app"

/** The plate of a dish, or a small sign for one without a picture or while the phone is offline. */
@Composable
internal fun DishPicture(
    image: String?,
    category: String,
    modifier: Modifier = Modifier,
    sign: Dp = 24.dp,
    shadow: Float = 0f,
    onMissing: () -> Unit = {},
) {
    val model = dishImageModel(image)
    var isMissing by remember(model) { mutableStateOf(model == null) }
    if (isMissing) {
        LaunchedEffect(model) { onMissing() }
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                if (category == MenuDish.DRINKS) Icons.Outlined.LocalCafe else Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = WawasanTheme.colors.textMuted,
                modifier = Modifier.size(sign),
            )
        }
    } else {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onError = { isMissing = true },
            modifier = modifier.then(if (shadow > 0) Modifier.plateShadow(shadow) else Modifier),
        )
    }
}

/** Uses the picture inside the app when there is one, otherwise the one on the website. */
@Composable
internal fun dishImageModel(path: String?): String? {
    if (path.isNullOrBlank()) return null
    if (path.startsWith("http")) return path
    val assets = LocalContext.current.assets
    val bundled = remember(assets) { DishCache.bundledCutouts(assets) }
    val file = path.substringAfterLast('/')
    return if (path.startsWith("/assets/dishes/cutouts/") && file in bundled) {
        "file:///android_asset/dishes/cutouts/$file"
    } else {
        webPicture(path)
    }
}

/**
 * A picture on the website. The phone keeps it without asking again, so the version of the app is part of its address:
 * a new version fetches the pictures once more, and a replaced one does not stay old.
 */
internal fun webPicture(path: String, version: Int = BuildConfig.VERSION_CODE): String =
    // The address of an uploaded picture changes with the picture.
    if (path.startsWith(UploadedPicture.FOLDER)) WEB_ASSET_HOST + path
    else WEB_ASSET_HOST + "/" + path.trimStart('/') + (if ('?' in path) "&" else "?") + "app=" + version
