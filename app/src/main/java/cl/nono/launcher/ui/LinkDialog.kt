package cl.nono.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cl.nono.launcher.data.CustomLink
import cl.nono.launcher.data.SettingOption
import cl.nono.launcher.data.SettingsCatalog
import java.text.Normalizer

/**
 * "Agregar acceso directo": un sitio web (con su logo) o una opción de Ajustes del teléfono.
 * [onCreateWeb] recibe nombre, dirección y una función para avisar que terminó.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AddLinkDialog(
    onCreateWeb: (label: String, url: String, done: () -> Unit) -> Unit,
    onCreateSetting: (SettingOption) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val normalized = CustomLink.normalizeUrl(url)

    fun createWeb() {
        val u = normalized ?: return
        working = true
        onCreateWeb(name.trim().ifEmpty { CustomLink.suggestLabel(u) }, u) { working = false; onDismiss() }
    }

    Dialog(onDismissRequest = { if (!working) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss, enabled = !working) { Icon(Icons.Default.Close, contentDescription = "Cancelar") }
                    Text("Agregar acceso directo", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (tab == 0) {
                        Button(enabled = normalized != null && !working, onClick = ::createWeb) {
                            if (working) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Crear")
                        }
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    listOf("Sitio web", "Ajuste del teléfono").forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = tab == i,
                            onClick = { tab = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(t) }
                    }
                }

                if (tab == 0) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        singleLine = true,
                        label = { Text("Dirección (ej: bancoestado.cl)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        isError = url.isNotBlank() && normalized == null,
                        supportingText = { if (url.isNotBlank() && normalized == null) Text("Esa dirección no parece válida") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text("Nombre (opcional)") },
                        placeholder = { normalized?.let { Text(CustomLink.suggestLabel(it)) } },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                    Text(
                        if (working) "Bajando el logo del sitio…"
                        else "Se abre con tu navegador predeterminado. Nono pone el logo del sitio como ícono (si no tiene, usa la inicial).",
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text("Buscar ajuste") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Toca uno para ponerlo en el escritorio", fontSize = 13.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                    val q = norm(query)
                    LazyColumn(Modifier.weight(1f)) {
                        items(SettingsCatalog.all.filter { q.isEmpty() || norm(it.label).contains(q) }, key = { it.label }) { o ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onCreateSetting(o); onDismiss() }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(o.color)), contentAlignment = Alignment.Center) {
                                    Text(o.emoji, fontSize = 20.sp)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(o.label, color = colors.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val marks = Regex("\\p{Mn}+")
private fun norm(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(marks, "").lowercase().trim()
