package cl.nono.launcher.wallpapers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Un fondo de internet con licencia libre. */
data class OnlineWallpaper(
    val id: String,
    val source: Source,
    val title: String,
    val credit: String,
    val thumbUrl: String,
    /** Dirección de la imagen grande (ya ajustada al tamaño de la pantalla si la fuente lo permite). */
    val fullUrl: String,
) {
    enum class Source(val label: String, val license: String) {
        PHOTOS("Fotos", "Licencia Unsplash: uso libre, sin pedir permiso (vía Lorem Picsum)"),
        SPACE("Espacio", "NASA: imágenes de dominio público"),
    }
}

object OnlineWallpapers {

    /** Temas del espacio (NASA) para variar la galería. */
    val spaceTopics = listOf("nebula", "galaxy", "earth from space", "aurora", "saturn", "jupiter", "mars surface", "milky way", "hubble", "webb telescope")

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "NonoLauncher")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    /** Fotos (Unsplash vía Lorem Picsum). [page] 1..~33. */
    suspend fun photos(page: Int, screenW: Int, screenH: Int): List<OnlineWallpaper> = withContext(Dispatchers.IO) {
        val arr = JSONArray(get("https://picsum.photos/v2/list?page=$page&limit=30"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            OnlineWallpaper(
                id = "picsum:$id",
                source = OnlineWallpaper.Source.PHOTOS,
                title = "Foto de " + o.optString("author"),
                credit = o.optString("author") + " · Unsplash",
                thumbUrl = "https://picsum.photos/id/$id/360/640",
                fullUrl = "https://picsum.photos/id/$id/$screenW/$screenH",
            )
        }
    }

    /** Espacio (NASA, dominio público). */
    suspend fun space(topic: String, page: Int): List<OnlineWallpaper> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(topic, "UTF-8")
        val items = JSONObject(get("https://images-api.nasa.gov/search?q=$q&media_type=image&page=$page&page_size=30"))
            .getJSONObject("collection").getJSONArray("items")
        (0 until items.length()).mapNotNull { i ->
            val it = items.getJSONObject(i)
            val data = it.optJSONArray("data")?.optJSONObject(0) ?: return@mapNotNull null
            val links = it.optJSONArray("links") ?: return@mapNotNull null
            val list = (0 until links.length()).map { j -> links.getJSONObject(j) }.filter { l -> l.optString("render") == "image" }
            val thumb = list.firstOrNull { l -> l.optString("rel") == "preview" }?.optString("href") ?: return@mapNotNull null
            // La original si no es enorme (< 8 MB); si no, la más grande de las otras
            val orig = list.firstOrNull { l -> l.optString("rel") == "canonical" }
            val full = if (orig != null && orig.optLong("size", Long.MAX_VALUE) < 8_000_000) orig.optString("href")
            else list.filter { l -> l.optString("rel") != "preview" }.maxByOrNull { l -> l.optInt("width") }?.optString("href") ?: thumb
            OnlineWallpaper(
                id = "nasa:" + data.optString("nasa_id"),
                source = OnlineWallpaper.Source.SPACE,
                title = data.optString("title"),
                credit = (data.optString("secondary_creator").ifBlank { data.optString("center") }).ifBlank { "NASA" } + " · NASA",
                thumbUrl = thumb.replace(" ", "%20"),
                fullUrl = full.replace(" ", "%20"),
            )
        }
    }

    // ---------- Descarga de imágenes ----------

    private val thumbs = object : LruCache<String, ImageBitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    /** Como mucho 4 descargas a la vez. */
    private val gate = Semaphore(4)

    fun cachedThumb(url: String): ImageBitmap? = thumbs.get(url)

    suspend fun thumb(url: String): ImageBitmap? {
        thumbs.get(url)?.let { return it }
        return gate.withPermit { download(url, 480)?.asImageBitmap() }?.also { thumbs.put(url, it) }
    }

    /** Imagen grande, achicada a algo más que la pantalla (para no gastar RAM de más). */
    suspend fun full(url: String, maxSide: Int): Bitmap? = download(url, maxSide)

    private suspend fun download(url: String, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 20000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "NonoLauncher")
            val bytes = c.inputStream.use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun freeMemory() = thumbs.evictAll()

    /** ¿Conectado a Wi-Fi (o a una red que no cobra por datos)? */
    fun onUnmeteredNetwork(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
