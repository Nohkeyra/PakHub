package com.example.feature.documents

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Refresh
import com.example.core.designsystem.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.model.CachedPdfDocument
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.PdfErrorReason
import com.example.domain.model.PdfViewerUiState
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

@Composable
fun OfficialPdfViewerOverlay(
    state: PdfViewerUiState,
    /** Null when the document exists in one language only. */
    onSwitchLanguage: ((String) -> Unit)?,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    if (state is PdfViewerUiState.Idle) return

    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val activeLang = when (state) {
        is PdfViewerUiState.Loading -> state.lang
        is PdfViewerUiState.Ready -> state.document.lang
        is PdfViewerUiState.Error -> state.lang
        PdfViewerUiState.Idle -> "bm"
    }
    val docType = when (state) {
        is PdfViewerUiState.Loading -> state.docType
        is PdfViewerUiState.Ready -> state.document.docType
        is PdfViewerUiState.Error -> state.docType
        PdfViewerUiState.Idle -> OfficialPdfType.INVOICE
    }
    val title = when (state) {
        is PdfViewerUiState.Loading -> state.title
        is PdfViewerUiState.Ready -> state.title
        is PdfViewerUiState.Error -> state.title
        PdfViewerUiState.Idle -> ""
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pdf_viewer_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("pdf_viewer_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            id = if (docType == OfficialPdfType.INVOICE) {
                                R.string.pdf_viewer_invoice_label
                            } else {
                                R.string.pdf_viewer_quotation_label
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                }

                // EN / BM toggle re-fetches official PDF from server
                if (onSwitchLanguage != null) {
                    Surface(
                        onClick = { onSwitchLanguage(if (activeLang == "en") "bm" else "en") },
                        shape = CircleShape,
                        color = WawasanTheme.colors.accentSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("pdf_viewer_lang_toggle"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (activeLang == "en") "EN" else "BM",
                                style = MaterialTheme.typography.labelLarge,
                                color = WawasanTheme.colors.accentSoftContent,
                            )
                        }
                    }
                }

                if (state is PdfViewerUiState.Ready) {
                    IconButton(
                        onClick = { shareOfficialPdf(context, state.document) },
                        modifier = Modifier.testTag("pdf_viewer_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(id = R.string.pdf_viewer_share),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            HorizontalDivider(color = WawasanTheme.colors.border)

            when (state) {
                PdfViewerUiState.Idle -> Unit

                is PdfViewerUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(id = R.string.pdf_viewer_loading),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(id = R.string.pdf_viewer_loading_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = WawasanTheme.colors.textMuted,
                            )
                        }
                    }
                }

                is PdfViewerUiState.Error -> {
                    val errorRes = when (state.reason) {
                        PdfErrorReason.UNAUTHORIZED -> R.string.pdf_viewer_error_unauthorized
                        PdfErrorReason.NOT_FOUND -> R.string.pdf_viewer_error_not_found
                        PdfErrorReason.NOT_ISSUED_YET -> R.string.pdf_viewer_error_not_issued
                        PdfErrorReason.INVALID_PDF -> R.string.pdf_viewer_error_invalid
                        PdfErrorReason.NETWORK_OR_SERVER -> R.string.pdf_viewer_error_network
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        WawasanSurfaceCard {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = stringResource(id = R.string.pdf_viewer_error_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(id = errorRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WawasanTheme.colors.textMuted,
                                )
                                Button(
                                    onClick = onRetry,
                                    modifier = Modifier.testTag("pdf_viewer_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(text = stringResource(id = R.string.action_retry))
                                }
                            }
                        }
                    }
                }

                is PdfViewerUiState.Ready -> {
                    NativePdfPageRenderer(
                        filePath = state.document.absolutePath,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NativePdfPageRenderer(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    var pageCount by remember(filePath) { mutableIntStateOf(0) }
    var currentPage by remember(filePath) { mutableIntStateOf(0) }
    var renderedBitmap by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    var renderError by remember(filePath) { mutableStateOf(false) }

    var scale by remember(filePath, currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(filePath, currentPage) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(filePath) {
        val pages = withContext(Dispatchers.IO) { runCatching { PdfPages(File(filePath)) }.getOrNull() }
        if (pages == null) {
            renderError = true
            return@LaunchedEffect
        }
        pageCount = pages.count
        try {
            // A quick second press waits its turn; the page in between is then left out.
            snapshotFlow { currentPage }.collectLatest { index ->
                val bitmap = withContext(Dispatchers.IO) { runCatching { pages.draw(index) }.getOrNull() }
                renderError = bitmap == null
                if (bitmap != null) renderedBitmap = bitmap
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { pages.close() }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(WawasanTheme.colors.surfaceElevated)
                .pointerInput(currentPage, filePath) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.2f
                            }
                        },
                    )
                }
                .pointerInput(currentPage, filePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1.01f) {
                            val maxX = size.width * (nextScale - 1f) * 0.5f
                            val maxY = size.height * (nextScale - 1f) * 0.5f
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                renderError -> {
                    Text(
                        text = stringResource(id = R.string.pdf_viewer_render_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                renderedBitmap != null -> {
                    Image(
                        bitmap = renderedBitmap!!.asImageBitmap(),
                        contentDescription = stringResource(
                            id = R.string.pdf_viewer_page_format,
                            currentPage + 1,
                            pageCount.coerceAtLeast(1),
                        ),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }
                else -> {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        HorizontalDivider(color = WawasanTheme.colors.border)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = { if (currentPage > 0) currentPage -= 1 },
                enabled = currentPage > 0,
                modifier = Modifier.testTag("pdf_prev_page_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(id = R.string.pdf_viewer_prev_page),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WawasanStatusBadge(
                    text = stringResource(
                        id = R.string.pdf_viewer_page_format,
                        (currentPage + 1).coerceAtMost(pageCount.coerceAtLeast(1)),
                        pageCount.coerceAtLeast(1),
                    ),
                    highlighted = true,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(id = R.string.pdf_viewer_zoom_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }

            IconButton(
                onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
                enabled = currentPage < pageCount - 1,
                modifier = Modifier.testTag("pdf_next_page_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(id = R.string.pdf_viewer_next_page),
                )
            }
        }
    }
}

/** The pages of one file. Android draws one page at a time and stops the app if the file closes under it, so each call waits for the last. */
internal class PdfPages(file: File) : Closeable {
    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = try {
        PdfRenderer(descriptor)
    } catch (e: Exception) {
        descriptor.close()
        throw e
    }
    val count: Int = renderer.pageCount

    @Synchronized
    fun draw(index: Int): Bitmap = renderer.openPage(index.coerceIn(0, count - 1)).use { page ->
        val width = (page.width * 2).coerceIn(720, 1800)
        val height = (page.height.toFloat() / page.width * width).toInt().coerceIn(1, 3200)
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(AndroidColor.WHITE)
            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }

    @Synchronized
    override fun close() {
        renderer.close()
        descriptor.close()
    }
}

private fun shareOfficialPdf(context: Context, doc: CachedPdfDocument) {
    val file = File(doc.absolutePath)
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(
        context,
        "${BuildConfig.APPLICATION_ID}.fileprovider",
        file,
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, doc.displayFileName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(
            sendIntent,
            context.getString(R.string.pdf_share_chooser_title),
        ),
    )
}
