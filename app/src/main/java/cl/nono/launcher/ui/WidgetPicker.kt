package cl.nono.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import cl.nono.launcher.ui.drag.longPressDrag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

private class WidgetApp(
    val key: String,
    val label: String,
    val icon: ImageBitmap?,
    val widgets: List<Pair<AppWidgetProviderInfo, String>>,
)

/**
 * Lista de widgets agrupados por app (como en Pixel).
 * Toque → se agrega en el primer espacio libre. Mantener y arrastrar → lo pones donde quieras.
 */
@Composable
fun WidgetPicker(
    spanLabel: (AppWidgetProviderInfo) -> String,
    onTapAdd: (AppWidgetProviderInfo) -> Unit,
    onDragStart: (AppWidgetProviderInfo, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (cancelled: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }

    val apps by produceState<List<WidgetApp>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
            cl.nono.launcher.widgets.WidgetHub.providers(context)
                .groupBy { it.provider.packageName + "#" + it.profile.hashCode() }
                .map { (key, list) ->
                    val pkg = list.first().provider.packageName
                    val profile = list.first().profile
                    val appInfo = runCatching { launcherApps.getApplicationInfo(pkg, 0, profile) }.getOrNull()
                    val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: pkg
                    val icon = appInfo?.let {
                        runCatching { pm.getUserBadgedIcon(pm.getApplicationIcon(it), profile).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    }
                    WidgetApp(key, label, icon, list.map { it to it.loadLabel(pm) })
                }
                .sortedBy { it.label.lowercase() }
        }
    }

    val shown = remember(apps, query) {
        val q = norm(query.trim())
        val all = apps.orEmpty()
        if (q.isEmpty()) all else all.mapNotNull { app ->
            if (norm(app.label).contains(q)) app
            else app.widgets.filter { norm(it.second).contains(q) }.takeIf { it.isNotEmpty() }
                ?.let { WidgetApp(app.key, app.label, app.icon, it) }
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(colors.surface)
            .systemBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Cerrar") }
            Text("Widgets", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Buscar widgets") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Borrar") } },
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Text(
            "Toca para agregar · Mantén presionado y arrastra para elegir dónde",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )

        if (apps == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            items(shown, key = { it.key }) { app ->
                val open = query.isNotBlank() || app.key in expanded
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = if (app.key in expanded) expanded - app.key else expanded + app.key }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        app.icon?.let { Image(it, null, Modifier.size(36.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (app.widgets.size == 1) "1 widget" else "${app.widgets.size} widgets",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                    }
                    if (open) {
                        app.widgets.forEach { (info, label) ->
                            WidgetPreviewItem(
                                info = info,
                                label = label,
                                size = spanLabel(info),
                                onTap = { onTapAdd(info) },
                                onDragStart = { pos -> onDragStart(info, pos) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewItem(
    info: AppWidgetProviderInfo,
    label: String,
    size: String,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val preview by produceState<ImageBitmap?>(null, info) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val dpi = context.resources.displayMetrics.densityDpi
                val d: Drawable = info.loadPreviewImage(context, dpi) ?: info.loadIcon(context, dpi)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 300
                val h = d.intrinsicHeight.takeIf { it > 0 } ?: 300
                val scale = minOf(1f, 600f / w)
                d.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .longPressDrag(info.provider.flattenToString() + info.profile.hashCode(), onTap, onDragStart, onDrag, onDragEnd)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp, max = 160.dp), contentAlignment = Alignment.Center) {
            preview?.let { Image(it, contentDescription = label, contentScale = ContentScale.Fit, modifier = Modifier.heightIn(max = 160.dp)) }
                ?: CircularProgressIndicator(Modifier.size(24.dp))
        }
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(size, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

private val accents = Regex("\\p{Mn}+")
private fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(accents, "").lowercase()
