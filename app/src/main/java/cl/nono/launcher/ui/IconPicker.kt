package cl.nono.launcher.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.icons.IconPack
import cl.nono.launcher.icons.IconPackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pantalla "Cambiar ícono": original, galería o un ícono de cualquier pack instalado
 * (con buscador y el ícono sugerido para esa app arriba).
 */
@Composable
fun IconPickerDialog(
    app: AppInfo,
    hasCustom: Boolean,
    onPickPack: (pack: String, name: String) -> Unit,
    onPickGallery: () -> Unit,
    onOriginal: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    /** Ícono que se muestra arriba (si no, el de la app). */
    headerIcon: (@Composable () -> Unit)? = null,
    /** Texto de la opción "original". */
    originalLabel: Pair<String, String> = "Ícono original" to "El que trae la app",
    /** Contenido extra antes de las opciones (galería de íconos de Nono). */
    extra: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    var packName by rememberSaveable { mutableStateOf<String?>(null) }
    val packs by produceState<List<IconPack>?>(null) {
        value = withContext(Dispatchers.IO) { IconPackManager.installed(context) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                val pack = packs?.firstOrNull { it.packageName == packName }
                if (pack == null) {
                    // ---------- Pantalla principal ----------
                    Header(title = "Cambiar ícono", onBack = onDismiss, closeIcon = true)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (headerIcon != null) headerIcon() else Image(app.icon, contentDescription = null, modifier = Modifier.size(72.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(app.label, style = MaterialTheme.typography.titleLarge)
                    }
                    LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            extra?.invoke()
                            Option("Imagen de la galería", "Elige una foto o imagen", Icons.Default.Face, onPickGallery)
                            Option(originalLabel.first, originalLabel.second, Icons.Default.Close, onOriginal)
                            if (hasCustom) {
                                Option("Quitar personalización", "Vuelve al pack general o al tema", Icons.Default.Refresh, onReset)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Text(
                                "Packs de íconos",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        when {
                            packs == null -> item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            packs!!.isEmpty() -> item {
                                Option(
                                    "No tienes packs instalados",
                                    "Toca para buscar \"icon pack\" en Play Store",
                                    Icons.Default.ShoppingCart,
                                ) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                            else -> items(packs!!, key = { it.packageName }) { p ->
                                ListItem(
                                    headlineContent = { Text(p.label) },
                                    leadingContent = {
                                        p.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) }
                                    },
                                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable { packName = p.packageName },
                                )
                            }
                        }
                    }
                } else {
                    // ---------- Íconos de un pack ----------
                    BackHandler { packName = null }
                    PackIcons(app, pack, onBack = { packName = null }, onPick = { onPickPack(pack.packageName, it) })
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit, closeIcon: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(if (closeIcon) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Option(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Grilla con todos los íconos del pack, con buscador y el sugerido primero. */
@Composable
private fun PackIcons(app: AppInfo, pack: IconPack, onBack: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val data by produceState<Pair<String?, List<String>>?>(null, pack.packageName) {
        value = withContext(Dispatchers.IO) {
            IconPackManager.iconNameFor(context, pack.packageName, app.component) to
                IconPackManager.drawableNames(context, pack.packageName)
        }
    }
    val suggested = data?.first
    val names = remember(data, query) {
        val all = data?.second.orEmpty()
        val q = query.trim().lowercase().replace(' ', '_')
        if (q.isEmpty()) all else all.filter { it.lowercase().contains(q) }
    }

    Header(title = pack.label, onBack = onBack)
    TextField(
        value = query,
        onValueChange = { query = it },
        singleLine = true,
        placeholder = { Text("Buscar ícono (ej.: whatsapp)") },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Borrar") }
        },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )

    if (data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(72.dp),
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (suggested != null && query.isBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Sugerido para ${app.label}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(4.dp))
            }
            item { PackIconCell(pack.packageName, suggested, highlighted = true) { onPick(suggested) } }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Todos (${names.size})",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
                )
            }
        }
        if (names.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    if (query.isBlank()) "Este pack no trae lista de íconos" else "No hay íconos con \"$query\"",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
        items(names, key = { it }) { name -> PackIconCell(pack.packageName, name) { onPick(name) } }
    }
}

/** Un ícono del pack: se carga recién cuando aparece en pantalla. */
@Composable
private fun PackIconCell(pack: String, name: String, highlighted: Boolean = false, onClick: () -> Unit) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { 56.dp.roundToPx() }
    val bitmap by produceState<ImageBitmap?>(null, pack, name) {
        value = withContext(Dispatchers.IO) { IconPackManager.loadBitmap(context, pack, name, sizePx) }
    }
    Column(
        modifier = Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            bitmap?.let { Image(it, contentDescription = name, modifier = Modifier.size(56.dp)) }
                ?: Box(
                    Modifier.size(40.dp).aspectRatio(1f).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name.replace('_', ' '),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
