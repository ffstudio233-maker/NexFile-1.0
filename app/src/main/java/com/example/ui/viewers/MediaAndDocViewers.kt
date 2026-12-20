package com.example.ui.viewers

import android.app.Activity
import android.app.PictureInPictureParams
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Rational
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.theme.AccentDanger
import com.example.ui.theme.AccentSuccess
import com.example.ui.theme.AccentWarning
import com.example.ui.theme.LocalGlassPalette
import com.example.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ImageViewerOverlay(
    initialPath: String,
    playlist: List<String>,
    onClose: () -> Unit,
    onDelete: (String) -> Unit,
    onInspect: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val palette = LocalGlassPalette.current
    val items = remember(playlist, initialPath) { playlist.ifEmpty { listOf(initialPath) } }
    var currentIndex by remember { mutableIntStateOf(items.indexOf(initialPath).coerceAtLeast(0)) }
    val currentPath = items.getOrElse(currentIndex) { initialPath }
    val currentFile = remember(currentPath) { File(currentPath) }

    var scale by remember(currentPath) { mutableFloatStateOf(1f) }
    var offsetX by remember(currentPath) { mutableFloatStateOf(0f) }
    var offsetY by remember(currentPath) { mutableFloatStateOf(0f) }
    var rotation by remember(currentPath) { mutableFloatStateOf(0f) }
    var slideshow by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(slideshow, items.size) {
        if (slideshow && items.size > 1) {
            while (slideshow) {
                delay(3000L)
                currentIndex = (currentIndex + 1) % items.size
            }
        }
    }

    GlassBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(currentPath) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            if (newScale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = currentFile,
                    contentDescription = currentFile.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                            rotationZ = rotation
                        }
                )
            }

            // Top bar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("image_viewer_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentFile.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentIndex + 1}/${items.size} · ${FileUtils.formatBytes(currentFile.length())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90 degrees", tint = palette.accent)
                    }
                    IconButton(onClick = { slideshow = !slideshow }) {
                        Icon(
                            if (slideshow) Icons.Rounded.Pause else Icons.Rounded.Slideshow,
                            contentDescription = "Toggle slideshow",
                            tint = if (slideshow) palette.accentTertiary else palette.textPrimary
                        )
                    }
                }
            }

            // Bottom action bar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .align(Alignment.BottomCenter),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (items.size > 1) currentIndex = if (currentIndex - 1 < 0) items.lastIndex else currentIndex - 1 },
                        enabled = items.size > 1
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { onInspect(currentPath) }) {
                        Icon(Icons.Rounded.Info, contentDescription = "File info", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { FileUtils.shareFiles(context, listOf(currentFile)) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share image", tint = palette.accent)
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete image", tint = AccentDanger)
                    }
                    IconButton(
                        onClick = { if (items.size > 1) currentIndex = (currentIndex + 1) % items.size },
                        enabled = items.size > 1
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next", tint = palette.textPrimary)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete image?") },
            text = { Text("Permanently remove \"${currentFile.name}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(currentPath)
                    onClose()
                }) { Text("Delete", color = AccentDanger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun VideoPlayerOverlay(
    path: String,
    title: String,
    onClose: () -> Unit,
    loadResumeMs: suspend () -> Long,
    onSaveResume: (positionMs: Long, durationMs: Long) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val palette = LocalGlassPalette.current
    var speed by remember { mutableFloatStateOf(1.0f) }

    val exoPlayer = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(path) {
        val resume = loadResumeMs()
        if (resume > 2000L) exoPlayer.seekTo(resume)
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            onSaveResume(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Overlay top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("video_player_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                IconButton(onClick = {
                    val activity = context as? Activity ?: return@IconButton
                    val params = PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                    runCatching { activity.enterPictureInPictureMode(params) }
                }) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                }
            }
            IconButton(onClick = { FileUtils.shareFiles(context, listOf(File(path))) }) {
                Icon(Icons.Rounded.Share, contentDescription = "Share video", tint = Color.White)
            }
        }

        // Speed selector bar
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
                .align(Alignment.BottomEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                FilterChip(
                    selected = speed == s,
                    onClick = {
                        speed = s
                        exoPlayer.playbackParameters = PlaybackParameters(s)
                    },
                    label = { Text("${s}x", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
fun PdfViewerOverlay(
    path: String,
    title: String,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val palette = LocalGlassPalette.current
    val file = remember(path) { File(path) }

    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(path, pageIndex) {
        loading = true
        errorText = null
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (pageCount == 0) error("PDF contains no pages")
                        val safeIdx = pageIndex.coerceIn(0, pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val scaleFactor = 2
                            val bmp = Bitmap.createBitmap(
                                (page.width * scaleFactor).coerceAtMost(2400),
                                (page.height * scaleFactor).coerceAtMost(3200),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap = bmp
                        }
                    }
                }
            }.onFailure {
                errorText = "Unable to render PDF: ${it.localizedMessage ?: "Unsupported or encrypted PDF"}"
            }
        }
        loading = false
    }

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("pdf_viewer_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (pageCount > 0) "Page ${pageIndex + 1} of $pageCount" else "PDF Document",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = { FileUtils.shareFiles(context, listOf(file)) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share PDF", tint = palette.accent)
                    }
                    IconButton(onClick = { FileUtils.openExternal(context, file) }) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open externally", tint = palette.textPrimary)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loading -> CircularProgressIndicator(color = palette.accent)
                    errorText != null -> GlassCard(modifier = Modifier.padding(16.dp)) {
                        Text(
                            errorText.orEmpty(),
                            color = AccentDanger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                    bitmap != null -> Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                            }
                    )
                }
            }

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (pageIndex > 0) pageIndex-- },
                        enabled = pageIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page", tint = palette.textPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(1f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary)
                        }
                        Text("${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(3f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.textPrimary)
                        }
                    }
                    IconButton(
                        onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                        enabled = pageIndex < pageCount - 1
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page", tint = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun HtmlViewerOverlay(
    path: String,
    title: String,
    defaultJsEnabled: Boolean,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val file = remember(path) { File(path) }
    var jsEnabled by remember { mutableStateOf(defaultJsEnabled) }
    var htmlContent by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(path, reloadKey) {
        withContext(Dispatchers.IO) {
            runCatching {
                htmlContent = file.readText(Charsets.UTF_8)
                loadError = null
            }.onFailure {
                loadError = "Unable to read HTML file: ${it.localizedMessage}"
            }
        }
    }

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("html_viewer_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            PillTag(
                                label = if (jsEnabled) "JS Enabled (No Bridge)" else "Sandboxed · JS Off",
                                tint = if (jsEnabled) AccentWarning else AccentSuccess
                            )
                        }
                        IconButton(onClick = { reloadKey++ }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = palette.textPrimary)
                        }
                        IconButton(onClick = { FileUtils.shareFiles(context, listOf(file)) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = palette.accent)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Allow JavaScript", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(checked = jsEnabled, onCheckedChange = { jsEnabled = it })
                    }
                }
            }

            if (loadError != null) {
                GlassCard(modifier = Modifier.padding(16.dp)) {
                    Text(loadError.orEmpty(), color = AccentDanger, modifier = Modifier.padding(20.dp))
                }
            } else if (htmlContent != null) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // Hardened sandbox: zero native JS interfaces, no file:// access
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            settings.domStorageEnabled = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase() ?: return true
                                    return scheme !in setOf("about", "data")
                                }
                            }
                        }
                    },
                    update = { webView ->
                        webView.settings.javaScriptEnabled = jsEnabled
                        webView.loadDataWithBaseURL(
                            null,
                            htmlContent.orEmpty(),
                            "text/html",
                            "UTF-8",
                            null
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }
    }
}
