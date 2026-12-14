package cl.nono.launcher.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.repeatOnLifecycle
import cl.nono.launcher.icons.material.Pause
import cl.nono.launcher.icons.material.SkipNext
import cl.nono.launcher.icons.material.SkipPrevious
import cl.nono.launcher.media.MediaHub
import cl.nono.launcher.media.NowPlaying
import kotlinx.coroutines.delay

/** ¿Se muestra? Sonando, o pausado hace menos de 10 minutos. */
fun NowPlaying.shouldShow(nowMs: Long = System.currentTimeMillis()): Boolean =
    isPlaying || (pausedAt != null && nowMs - pausedAt < MediaHub.HIDE_AFTER_PAUSE_MS)

/** Control multimedia: carátula, título, artista, ⏮ ⏯ ⏭ y barra de avance. */
@Composable
fun MediaCard(media: NowPlaying, modifier: Modifier = Modifier, appIcon: androidx.compose.ui.graphics.ImageBitmap? = null) {
    val context = LocalContext.current
    // Si la app no manda carátula: la imagen de su aviso de música, y si tampoco, su ícono
    val notifArt by MediaHub.notificationArt.collectAsState()
    val art = media.art ?: notifArt[media.packageName]
    // La barra avanza cada segundo solo mientras suena y Nono está a la vista
    var tick by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(media.isPlaying, lifecycleOwner) {
        if (!media.isPlaying) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) { tick = android.os.SystemClock.elapsedRealtime(); delay(1000) }
        }
    }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val position = media.currentPosition(tick)
    val fraction = dragFraction ?: if (media.durationMs > 0) position.toFloat() / media.durationMs else 0f

    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Carátula (toca para abrir la app)
        Box(
            Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .clickable { MediaHub.open(context) },
            contentAlignment = Alignment.Center,
        ) {
            when {
                art != null -> Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                appIcon != null -> Image(appIcon, contentDescription = null, modifier = Modifier.fillMaxSize(0.7f))
                else -> Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Column(Modifier.clickable { MediaHub.open(context) }) {
                Text(media.title, style = WallpaperTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (media.artist.isNotBlank()) {
                    Text(media.artist, style = WallpaperTextStyle.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (media.durationMs > 0) {
                Spacer(Modifier.height(6.dp))
                SeekBar(
                    fraction = fraction,
                    enabled = media.canSeek,
                    onDrag = { dragFraction = it },
                    onRelease = { f ->
                        dragFraction = null
                        MediaHub.seekTo((f * media.durationMs).toLong())
                    },
                )
                Text(
                    "${fmt((fraction * media.durationMs).toLong())} / ${fmt(media.durationMs)}",
                    style = WallpaperTextStyle.copy(fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        ControlButton(Icons.Filled.SkipPrevious, "Anterior", 36) { MediaHub.previous() }
        ControlButton(if (media.isPlaying) Icons.Filled.Pause else Icons.Default.PlayArrow, if (media.isPlaying) "Pausar" else "Reproducir", 44, filled = true) { MediaHub.playPause() }
        ControlButton(Icons.Filled.SkipNext, "Siguiente", 36) { MediaHub.next() }
    }
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, size: Int, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .then(if (filled) Modifier.background(Color.White) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size((size * 0.6f).dp))
    }
}

/** Barra fina que se puede tocar o arrastrar. */
@Composable
private fun SeekBar(fraction: Float, enabled: Boolean, onDrag: (Float) -> Unit, onRelease: (Float) -> Unit) {
    var width by remember { mutableStateOf(1) }
    var last by remember { mutableStateOf(fraction) }
    Box(
        Modifier.fillMaxWidth().height(16.dp)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .then(
                if (!enabled) Modifier else Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { o -> onRelease((o.x / width).coerceIn(0f, 1f)) }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> last = (o.x / width).coerceIn(0f, 1f); onDrag(last) },
                            onDragEnd = { onRelease(last) },
                            onDragCancel = { onRelease(last) },
                        ) { change, _ ->
                            change.consume()
                            last = (change.position.x / width).coerceIn(0f, 1f)
                            onDrag(last)
                        }
                    },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(3.dp).clip(CircleShape).background(Color.White))
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    return if (h > 0) "%d:%02d:%02d".format(h, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
