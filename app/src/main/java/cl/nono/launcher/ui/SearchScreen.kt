package cl.nono.launcher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nono.launcher.LauncherIntents
import cl.nono.launcher.SearchProvider
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.Folder
import cl.nono.launcher.search.Calculator
import cl.nono.launcher.search.UnitConverter
import java.text.Normalizer

private val accents = Regex("\\p{Mn}+")
private fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(accents, "").lowercase().trim()

/** Puntaje simple: empieza con > empieza una palabra > contiene. */
private fun score(label: String, q: String): Int {
    val l = norm(label)
    return when {
        l.startsWith(q) -> 3
        l.split(' ', '-', '.').any { it.startsWith(q) } -> 2
        l.contains(q) -> 1
        else -> 0
    }
}

/**
 * Búsqueda de Nono: apps, accesos directos, carpetas, calculadora,
 * conversor de unidades y "Buscar con…".
 */
@Composable
fun SearchScreen(
    apps: List<AppInfo>,
    shortcuts: List<AppInfo>,
    folders: List<Folder>,
    appsByKey: Map<String, AppInfo>,
    onLaunch: (AppInfo) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val q = norm(query)
    val appHits = remember(q, apps) {
        if (q.isEmpty()) emptyList()
        else apps.map { it to score(it.label, q) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    val shortcutHits = remember(q, shortcuts) {
        if (q.isEmpty()) emptyList() else shortcuts.filter { score(it.label, q) > 0 }.take(6)
    }
    val folderHits = remember(q, folders) {
        if (q.isEmpty()) emptyList() else folders.filter { score(it.name, q) > 0 }
    }
    val calc = remember(query) { Calculator.evaluate(query) }
    val conv = remember(query) { UnitConverter.convert(query) }

    fun go(app: AppInfo) { onLaunch(app) }

    Column(
        modifier
            .fillMaxSize()
            .background(colors.surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        // Barra
        Row(
            Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar") }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Busca apps, calcula, convierte…") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    val first = appHits.firstOrNull()
                    when {
                        first != null -> go(first)
                        query.isNotBlank() -> { LauncherIntents.webSearch(context, query); onClose() }
                    }
                }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Borrar") }
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            // Resultado de la calculadora o del conversor
            listOfNotNull(calc?.let { "= $it" to it }, conv?.let { it to it.substringAfter("= ") }).forEach { (shown, copy) ->
                item {
                    ResultCard(shown, "Toca para copiar") { copyText(context, copy) }
                }
            }

            if (appHits.isNotEmpty()) {
                item { SectionTitle("Apps") }
                item {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(appHits.take(12), key = { it.key }) { app ->
                            Column(
                                Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).clickable { go(app) }.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(app.icon, contentDescription = null, modifier = Modifier.size(50.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(app.label, fontSize = 12.sp, maxLines = 1, color = colors.onSurface)
                            }
                        }
                    }
                }
            }

            if (folderHits.isNotEmpty()) {
                item { SectionTitle("Carpetas") }
                items(folderHits, key = { "f" + it.id }) { f ->
                    ListRow(
                        icon = { FolderMini(f, appsByKey) },
                        title = f.name,
                        subtitle = "${f.apps.size} apps",
                    ) { onOpenFolder(f) }
                }
            }

            if (shortcutHits.isNotEmpty()) {
                item { SectionTitle("Accesos directos") }
                items(shortcutHits, key = { "s" + it.key }) { s ->
                    ListRow(icon = { Image(s.icon, contentDescription = null, modifier = Modifier.size(36.dp)) }, title = s.label, subtitle = null) { go(s) }
                }
            }

            if (query.isNotBlank()) {
                item { SectionTitle("Buscar \"${query.trim()}\" con") }
                item {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SearchProvider.entries.toList()) { p ->
                            AssistChip(
                                onClick = { LauncherIntents.searchWith(context, p, query.trim()); onClose() },
                                label = { Text(p.label) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Tip: escribe \"12*1500\" para calcular o \"10 km a mi\" para convertir.",
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Nono", text))
    Toast.makeText(context, "Copiado: $text", Toast.LENGTH_SHORT).show()
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun ResultCard(text: String, hint: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(colors.primaryContainer).clickable(onClick = onClick).padding(16.dp),
    ) {
        Text(text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = colors.onPrimaryContainer)
        Text(hint, fontSize = 12.sp, color = colors.onPrimaryContainer.copy(alpha = 0.7f))
    }
}

@Composable
private fun ListRow(icon: @Composable () -> Unit, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FolderMini(f: Folder, appsByKey: Map<String, AppInfo>) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        f.apps.firstOrNull()?.let { appsByKey[it] }?.let { Image(it.icon, contentDescription = null, modifier = Modifier.size(24.dp)) }
    }
}
