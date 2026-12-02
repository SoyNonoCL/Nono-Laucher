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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nono.launcher.Appearance
import cl.nono.launcher.BadgeColor
import cl.nono.launcher.BadgeCorner
import cl.nono.launcher.BadgeKind
import cl.nono.launcher.BadgeLook
import cl.nono.launcher.FolderIconStyle
import cl.nono.launcher.MenuStyle
import cl.nono.launcher.data.AppShortcut
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.runtime.produceState
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.Folder
import cl.nono.launcher.data.Keys

/** Forma de los íconos (para dibujar carpetas y el ícono de ajustes igual que las apps). */
val LocalIconShape = staticCompositionLocalOf { cl.nono.launcher.icons.IconShape.SYSTEM }

/** Cantidad de notificaciones por app (vacío si los globitos están apagados). */
val LocalBadges = staticCompositionLocalOf<Map<String, Int>> { emptyMap() }

/** Globito rojo con el número, arriba a la derecha del ícono. */
@Composable
private fun BadgeBubble(count: Int, iconSize: Dp, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val look = LocalBadgeLook.current
    val colors = MaterialTheme.colorScheme
    val (bg, fg) = when (look.color) {
        BadgeColor.RED -> colors.error to colors.onError
        BadgeColor.THEME -> colors.primary to colors.onPrimary
        BadgeColor.ORANGE -> Color(0xFFF97316) to Color.White
        BadgeColor.BLUE -> Color(0xFF2563EB) to Color.White
    }
    val dot = look.kind == BadgeKind.DOT
    val size = (iconSize * look.size.factor * (if (dot) 0.6f else 1f)).coerceAtLeast(if (dot) 8.dp else 14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = size, minHeight = size)
            .then(if (look.outline) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = if (dot) 0.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (!dot) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                color = fg,
                style = TextStyle(fontSize = (size.value * 0.55f).sp, fontWeight = FontWeight.Bold, lineHeight = (size.value * 0.6f).sp),
                maxLines = 1,
            )
        }
    }
}

/** Ubica el globito en la esquina elegida. */
@Composable
private fun BoxScope.BadgeAt(count: Int, iconSize: Dp) {
    val corner = LocalBadgeLook.current.corner
    val (align, dx, dy) = when (corner) {
        BadgeCorner.TOP_END -> Triple(Alignment.TopEnd, 6.dp, (-4).dp)
        BadgeCorner.TOP_START -> Triple(Alignment.TopStart, (-6).dp, (-4).dp)
        BadgeCorner.BOTTOM_END -> Triple(Alignment.BottomEnd, 6.dp, 4.dp)
        BadgeCorner.BOTTOM_START -> Triple(Alignment.BottomStart, (-6).dp, 4.dp)
    }
    BadgeBubble(count, iconSize, Modifier.align(align).offset(x = dx, y = dy))
}

/** Globito para la vista previa de Ajustes. */
@Composable
fun BoxScope.BadgeForPreview(count: Int, iconSize: Dp) = BadgeAt(count, iconSize)

/** Estilo de globitos y del ícono de carpeta (se cambian en Ajustes). */
val LocalBadgeLook = staticCompositionLocalOf { BadgeLook() }
val LocalFolderIconStyle = staticCompositionLocalOf { FolderIconStyle.GRID }

/** Para mostrar los atajos de cada app en el menú (los entrega la pantalla principal). */
class MenuExtras(
    val style: MenuStyle,
    val showShortcuts: Boolean,
    val appFor: (String) -> AppInfo?,
    val load: suspend (AppInfo) -> List<AppShortcut>,
    val onLaunch: (AppShortcut) -> Unit,
    val onPin: (AppShortcut) -> Unit,
)

val LocalMenuExtras = staticCompositionLocalOf<MenuExtras?> { null }

/** Una opción del menú que aparece al mantener presionado. */
data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Texto blanco con sombra, para que se lea sobre cualquier fondo de pantalla. */
val WallpaperTextStyle = TextStyle(
    color = Color.White,
    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f),
)

/**
 * Cómo se dibuja un ícono: tamaño, texto, sombra, líneas, y si está sobre el
 * fondo de pantalla (texto blanco) o sobre el cajón (texto del tema).
 */
data class IconStyle(
    val iconSize: Dp = 54.dp,
    val labelSize: TextUnit = 12.sp,
    val showLabels: Boolean = true,
    val shadow: Boolean = true,
    val lines: Int = 1,
    val onWallpaper: Boolean = true,
) {
    fun noLabel() = copy(showLabels = false)

    companion object {
        fun from(a: Appearance, onWallpaper: Boolean) = IconStyle(
            iconSize = a.iconSize.dp,
            labelSize = a.labelSize.sp,
            showLabels = a.showLabels,
            shadow = a.shadow,
            lines = if (a.twoLines) 2 else 1,
            onWallpaper = onWallpaper,
        )
    }
}

/** Menú emergente estilo Material You. */
@Composable
fun ActionMenu(expanded: Boolean, onDismiss: () -> Unit, actions: List<MenuAction>, itemKey: String? = null) {
    val extras = LocalMenuExtras.current
    val app = itemKey?.let { k -> extras?.appFor?.invoke(k) }
    // Atajos de la app (por ejemplo "Nuevo chat"), se cargan al abrir el menú
    val shortcuts by produceState(emptyList<AppShortcut>(), expanded, app?.key) {
        value = if (expanded && app != null && extras?.showShortcuts == true) extras.load(app) else emptyList()
    }
    DropdownMenu(
        expanded = expanded && (actions.isNotEmpty() || shortcuts.isNotEmpty()),
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        shortcuts.forEach { sc ->
            DropdownMenuItem(
                text = { Text(sc.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    sc.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
                        ?: Icon(Icons.Default.Star, contentDescription = null)
                },
                trailingIcon = {
                    // 📌 Fijar el atajo en el escritorio
                    IconButton(onClick = { onDismiss(); extras?.onPin?.invoke(sc) }) {
                        Icon(Icons.Default.Add, contentDescription = "Poner en el escritorio")
                    }
                },
                onClick = { onDismiss(); extras?.onLaunch?.invoke(sc) },
            )
        }
        if (shortcuts.isNotEmpty() && actions.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))

        if (extras?.style == MenuStyle.ICONS) {
            // Estilo "Íconos": las acciones en una fila
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                actions.forEach { action ->
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDismiss(); action.onClick() }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .width(56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(action.icon, contentDescription = action.label)
                        Text(action.label, fontSize = 9.sp, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 10.sp)
                    }
                }
            }
        } else {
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
}

@Composable
private fun ItemLabel(text: String, style: IconStyle) {
    if (!style.showLabels) return
    Spacer(Modifier.height(5.dp))
    val color = if (style.onWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val shadowColor = if (style.onWallpaper) Color.Black.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.25f)
    Text(
        text = text,
        maxLines = style.lines,
        minLines = style.lines,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = TextStyle(
            color = color,
            fontSize = style.labelSize,
            lineHeight = style.labelSize * 1.15f,
            shadow = if (style.shadow) Shadow(shadowColor, Offset(0f, 1f), 6f) else null,
        ),
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

/** Dibuja lo que haya en una casilla: app, carpeta o ícono de ajustes. */
@Composable
fun ItemVisual(
    key: String,
    appsByKey: Map<String, AppInfo>,
    folders: Map<String, Folder>,
    style: IconStyle,
) {
    when {
        Keys.isSettings(key) -> SettingsVisual(style)
        Keys.isFolder(key) -> folders[Keys.folderId(key)]?.let { FolderVisual(it, appsByKey, style) }
        else -> appsByKey[key]?.let { AppVisual(it, style) }
    }
}

@Composable
fun AppVisual(app: AppInfo, style: IconStyle) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(style.iconSize))
            BadgeAt(LocalBadges.current[app.badgeKey] ?: 0, style.iconSize)
        }
        ItemLabel(app.label, style)
    }
}

/** Carpeta estilo Pixel: círculo con hasta 4 íconos chiquitos. */
@Composable
fun FolderVisual(folder: Folder, appsByKey: Map<String, AppInfo>, style: IconStyle) {
    val bg = if (style.onWallpaper) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceContainerHighest
    val mini = style.iconSize * 0.35f
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
        val iconStyle = LocalFolderIconStyle.current
        val apps = folder.apps.mapNotNull { appsByKey[it] }
        if (iconStyle == FolderIconStyle.FIRST_APP && apps.isNotEmpty()) {
            // La primera app en grande, con un círculo que dice cuántas hay
            Box(Modifier.size(style.iconSize)) {
                Image(apps.first().icon, contentDescription = null, modifier = Modifier.size(style.iconSize))
                Box(
                    Modifier.align(Alignment.BottomEnd).size(style.iconSize * 0.36f).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${apps.size}", fontSize = (style.iconSize.value * 0.18f).sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        } else if (iconStyle == FolderIconStyle.STACK && apps.isNotEmpty()) {
            // Pila: hasta 3 íconos montados uno sobre otro
            Box(Modifier.size(style.iconSize).clip(LocalIconShape.current.composeShape).background(bg)) {
                val s = style.iconSize * 0.62f
                apps.take(3).reversed().forEachIndexed { i, a ->
                    val step = style.iconSize * 0.12f
                    val shift = step * (apps.take(3).size - 1 - i)
                    Image(a.icon, contentDescription = null, modifier = Modifier.size(s).offset(x = style.iconSize * 0.08f + shift, y = style.iconSize * 0.08f + shift))
                }
            }
        } else
        Box(
            modifier = Modifier.size(style.iconSize).clip(LocalIconShape.current.composeShape).background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (row in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (col in 0..1) {
                            val app = folder.apps.getOrNull(row * 2 + col)?.let { appsByKey[it] }
                            if (app != null) {
                                Image(app.icon, contentDescription = null, modifier = Modifier.size(mini))
                            } else {
                                Spacer(Modifier.size(mini))
                            }
                        }
                    }
                }
            }
        }
        FolderBadge(folder, appsByKey, style)
        }
        ItemLabel(folder.name, style)
    }
}

@Composable
private fun FolderBadge(folder: Folder, appsByKey: Map<String, AppInfo>, style: IconStyle) {
    val badges = LocalBadges.current
    val total = folder.apps.sumOf { k -> appsByKey[k]?.let { badges[it.badgeKey] } ?: 0 }
    Box(Modifier.size(style.iconSize)) {
        BadgeAt(total, style.iconSize)
    }
}

/** Ícono de "Ajustes de Nono". */
@Composable
fun SettingsVisual(style: IconStyle) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(style.iconSize).clip(LocalIconShape.current.composeShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Ajustes de Nono",
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(style.iconSize * 0.5f),
            )
        }
        ItemLabel("Ajustes", style)
    }
}

/** Elemento que se toca y tiene menú, pero no se arrastra (carpetas del cajón). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapMenuItem(
    menu: List<MenuAction>,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            ),
    ) {
        content()
        ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = menu)
    }
}

/** Casilla vacía: mantener presionado abre el menú del escritorio. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmptyCell(menu: List<MenuAction>, modifier: Modifier = Modifier, onTap: () -> Unit = {}, onDoubleTap: (() -> Unit)? = null) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTap,
            onDoubleClick = onDoubleTap,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuOpen = true
            },
        ),
    ) {
        ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = menu)
    }
}
