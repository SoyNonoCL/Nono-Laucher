package cl.nono.launcher.media

import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import cl.nono.launcher.badges.Badges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lo que está sonando (o se pausó hace poco). */
data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val isPlaying: Boolean,
    /** Posición en ms cuando se midió y a qué hora (para avanzar la barra sin preguntar a cada rato). */
    val positionMs: Long,
    val positionAt: Long,
    val speed: Float,
    val durationMs: Long,
    val canSeek: Boolean,
    val pausedAt: Long?,
) {
    fun currentPosition(now: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying) return positionMs
        val p = positionMs + ((now - positionAt) * speed).toLong()
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

/**
 * Sigue las apps que reproducen audio o video (Spotify, YouTube, etc.).
 * Usa el mismo permiso de notificaciones que los globitos. Solo escucha mientras Nono está a la vista.
 */
object MediaHub {
    /** Se esconde este tiempo después de pausar. */
    const val HIDE_AFTER_PAUSE_MS = 10 * 60 * 1000L

    private val _now = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _now

    private var manager: MediaSessionManager? = null
    private var current: MediaController? = null
    private val main = Handler(Looper.getMainLooper())
    private val pausedSince = HashMap<String, Long>()
    private var appContext: Context? = null

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    /** Carátulas que llegaron como enlace (uri → imagen), las últimas 12. */
    private val uriArt = object : android.util.LruCache<String, ImageBitmap>(12) {}
    private val loadingUris = HashSet<String>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() {
            current?.unregisterCallback(this)
            current = null
            refresh()
        }
    }

    fun start(context: Context) {
        appContext = context.applicationContext
        if (!Badges.hasPermission(context)) { _now.value = null; return }
        val m = context.getSystemService(MediaSessionManager::class.java) ?: return
        manager = m
        runCatching { m.addOnActiveSessionsChangedListener(sessionsListener, Badges.component(context), main) }
        refresh()
    }

    fun stop() {
        runCatching { manager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        current?.unregisterCallback(callback)
        current = null
        manager = null
    }

    private fun refresh() {
        val ctx = appContext ?: return
        val list = runCatching { manager?.getActiveSessions(Badges.component(ctx)) }.getOrNull().orEmpty()
        pick(list)
    }

    /** Elige la sesión: la que suena; si ninguna, la última pausada. */
    private fun pick(list: List<MediaController>) {
        val playing = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val chosen = playing ?: list.firstOrNull { it.packageName == current?.packageName } ?: list.firstOrNull()
        if (chosen?.sessionToken != current?.sessionToken) {
            current?.unregisterCallback(callback)
            current = chosen
            chosen?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val c = current
        val meta = c?.metadata
        val st = c?.playbackState
        if (c == null || meta == null) { _now.value = null; return }
        val playing = st?.state == PlaybackState.STATE_PLAYING || st?.state == PlaybackState.STATE_BUFFERING
        val pkg = c.packageName
        if (playing) pausedSince.remove(pkg)
        else if (pkg !in pausedSince) {
            // Cuándo se pausó: Android guarda la hora del último cambio de la reproducción
            val ago = st?.lastPositionUpdateTime?.takeIf { it > 0 }?.let { SystemClock.elapsedRealtime() - it } ?: 0L
            pausedSince[pkg] = System.currentTimeMillis() - ago.coerceAtLeast(0)
        }
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        if (title.isBlank()) { _now.value = null; return }
        val previous = _now.value
        val sameTrack = previous != null && previous.packageName == pkg && previous.title == title
        // 1) Imagen que viene directo en los datos de la canción
        val art = artwork(meta)
            // 2) Enlace a la imagen (YouTube, podcasts…): se baja aparte y se muestra al llegar
            ?: artUri(meta)?.let { uri -> uriArt.get(uri) ?: run { loadUri(uri, pkg, title); null } }
            // 3) Mientras tanto, la que ya teníamos de esta misma canción
            ?: if (sameTrack) previous?.art else null
        _now.value = NowPlaying(
            packageName = pkg,
            title = title,
            artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: "",
            art = art,
            isPlaying = playing,
            positionMs = st?.position ?: 0,
            positionAt = st?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION),
            canSeek = (st?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L,
            pausedAt = if (playing) null else pausedSince[pkg],
        )
    }

    /** Carátula achicada (para no gastar RAM con imágenes enormes). */
    private fun artwork(meta: MediaMetadata): ImageBitmap? {
        val b: Bitmap = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return null
        val max = 256
        val scaled = if (b.width > max || b.height > max) {
            val f = max.toFloat() / maxOf(b.width, b.height)
            runCatching { Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true) }.getOrNull() ?: return null
        } else b
        return scaled.asImageBitmap()
    }

    private fun artUri(meta: MediaMetadata): String? = listOf(
        MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
        MediaMetadata.METADATA_KEY_ART_URI,
        MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
    ).firstNotNullOfOrNull { meta.getString(it)?.takeIf { s -> s.isNotBlank() } }

    /** Baja la carátula desde el enlace (archivo de la app o internet) sin trabar la pantalla. */
    private fun loadUri(uri: String, pkg: String, title: String) {
        val ctx = appContext ?: return
        if (!loadingUris.add(uri)) return
        scope.launch {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val u = android.net.Uri.parse(uri)
                    val stream = when (u.scheme) {
                        "http", "https" -> (java.net.URL(uri).openConnection() as java.net.HttpURLConnection).apply {
                            connectTimeout = 6000; readTimeout = 6000
                        }.inputStream
                        else -> ctx.contentResolver.openInputStream(u)
                    }
                    stream?.use { decodeScaled(it.readBytes()) }
                }.getOrNull()
            }
            loadingUris.remove(uri)
            if (bmp != null) {
                uriArt.put(uri, bmp)
                val cur = _now.value
                if (cur != null && cur.packageName == pkg && cur.title == title && cur.art == null) _now.value = cur.copy(art = bmp)
            }
        }
    }

    private fun decodeScaled(bytes: ByteArray): ImageBitmap? {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 256) sample *= 2
        val b = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
        return b?.asImageBitmap()
    }

    // ---------- Imagen del aviso de música (si la app no la pone en los datos) ----------

    private val _notificationArt = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    /** Imagen grande del aviso de reproducción, por app. */
    val notificationArt: StateFlow<Map<String, ImageBitmap>> = _notificationArt
    private val notificationArtKey = HashMap<String, Long>()

    /** Lo llama el servicio de notificaciones al ver un aviso de reproducción. */
    fun onMediaNotification(context: Context, pkg: String, postTime: Long, icon: android.graphics.drawable.Icon?) {
        if (icon == null || notificationArtKey[pkg] == postTime) return
        notificationArtKey[pkg] = postTime
        val d = runCatching { icon.loadDrawable(context) }.getOrNull() ?: return
        val w0 = d.intrinsicWidth.takeIf { it > 0 } ?: 256
        val h0 = d.intrinsicHeight.takeIf { it > 0 } ?: 256
        val f = minOf(1f, 256f / maxOf(w0, h0))
        val b = runCatching { d.toBitmap((w0 * f).toInt().coerceAtLeast(1), (h0 * f).toInt().coerceAtLeast(1)) }.getOrNull() ?: return
        _notificationArt.value = _notificationArt.value + (pkg to b.asImageBitmap())
    }

    // ---------- Botones ----------

    fun playPause() {
        val c = current ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { current?.transportControls?.skipToNext() }
    fun previous() { current?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) { current?.transportControls?.seekTo(ms) }

    /** Abre la app que está sonando. */
    fun open(context: Context) {
        val c = current ?: return
        val pi = c.sessionActivity
        val ok = pi != null && runCatching {
            val opts = android.app.ActivityOptions.makeBasic()
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                opts.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
            pi.send(context, 0, null, null, null, null, opts.toBundle())
        }.isSuccess
        if (!ok) {
            context.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }
}
