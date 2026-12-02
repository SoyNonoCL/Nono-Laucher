package cl.nono.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.Folder
import cl.nono.launcher.data.Keys

/** Una opción del menú que aparece al mantener presionado. */
data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Texto blanco con sombra, para que se lea sobre cualquier fondo de pantalla. */
val WallpaperTextStyle = TextStyle(
    color = Color.White,
    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f),
)

private val IconSize = 54.dp

/** Menú emergente estilo Material You. */
@Composable
fun ActionMenu(expanded: Boolean, onDismiss: () -> Unit, actions: List<MenuAction>) {
    DropdownMenu(
        expanded = expanded && actions.isNotEmpty(),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        actions.forEach { action ->
            DropdownMenuItem(
                text = { Text(action.label) },
                leadingIcon = { Icon(action.icon, contentDescription = null) },
                onClick = {
                    onDismiss()
                    action.onClick()
                },
            )
        }
    }
}

@Composable
private fun ItemLabel(text: String, onWallpaper: Boolean) {
    Spacer(Modifier.height(6.dp))
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = if (onWallpaper) {
            WallpaperTextStyle.copy(fontSize = 12.sp)
        } else {
            TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        },
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

/**
 * Dibuja lo que haya en una casilla: app, carpeta o ícono de ajustes.
 * [onWallpaper] = true en el escritorio (texto blanco con sombra).
 */
@Composable
fun ItemVisual(
    key: String,
    appsByKey: Map<String, AppInfo>,
    folders: Map<String, Folder>,
    showLabel: Boolean,
    onWallpaper: Boolean = true,
) {
    when {
        Keys.isSettings(key) -> SettingsVisual(showLabel, onWallpaper)
        Keys.isFolder(key) -> folders[Keys.folderId(key)]?.let { FolderVisual(it, appsByKey, showLabel, onWallpaper) }
        else -> appsByKey[key]?.let { AppVisual(it, showLabel, onWallpaper) }
    }
}

@Composable
fun AppVisual(app: AppInfo, showLabel: Boolean, onWallpaper: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(IconSize))
        if (showLabel) ItemLabel(app.label, onWallpaper)
    }
}

/** Carpeta estilo Pixel: círculo con hasta 4 íconos chiquitos. */
@Composable
fun FolderVisual(folder: Folder, appsByKey: Map<String, AppInfo>, showLabel: Boolean, onWallpaper: Boolean) {
    val bg = if (onWallpaper) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(IconSize).clip(CircleShape).background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (row in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (col in 0..1) {
                            val app = folder.apps.getOrNull(row * 2 + col)?.let { appsByKey[it] }
                            if (app != null) {
                                Image(app.icon, contentDescription = null, modifier = Modifier.size(19.dp))
                            } else {
                                Spacer(Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
        if (showLabel) ItemLabel(folder.name, onWallpaper)
    }
}

/** Ícono de "Ajustes de Nono". */
@Composable
fun SettingsVisual(showLabel: Boolean, onWallpaper: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(IconSize).clip(CircleShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Ajustes de Nono",
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(28.dp),
            )
        }
        if (showLabel) ItemLabel("Ajustes", onWallpaper)
    }
}

/** Casilla vacía: mantener presionado abre el menú del escritorio. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmptyCell(menu: List<MenuAction>, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuOpen = true
            },
        ),
    ) {
        ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = menu)
    }
}
