package cl.nono.launcher.media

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
        val art = if (previous != null && previous.packageName == pkg && previous.title == title) previous.art
        else artwork(meta)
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
