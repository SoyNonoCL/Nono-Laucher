package cl.nono.launcher.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.nono.launcher.Appearance
import cl.nono.launcher.GlanceStyle
import cl.nono.launcher.GridSpec
import cl.nono.launcher.DockBackground
import cl.nono.launcher.HomeLook
import cl.nono.launcher.PageIndicatorStyle
import cl.nono.launcher.SearchBarPosition
import cl.nono.launcher.icons.IconRenderer
import cl.nono.launcher.icons.IconShape
import cl.nono.launcher.ui.AtAGlance
import cl.nono.launcher.weather.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Unas apps reales para la vista previa, con la forma de ícono elegida. */
@Composable
fun rememberPreviewIcons(shape: IconShape): List<Pair<String, ImageBitmap>> {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { 64.dp.roundToPx() }
    val icons by produceState(emptyList<Pair<String, ImageBitmap>>(), shape) {
        value = withContext(Dispatchers.IO) {
            val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
            runCatching {
                launcherApps.getActivityList(null, android.os.Process.myUserHandle())
                    .filter { it.componentName.packageName != context.packageName }
                    .sortedBy { it.label.toString().lowercase() }
                    .take(70)
                    .map { it.label.toString() to IconRenderer.render(it.getIcon(0), shape, px).asImageBitmap() }
            }.getOrDefault(emptyList())
        }
    }
    return icons
}

/**
 * Marco de "teléfono" chiquito: dibuja [content] al tamaño real de la pantalla
 * y lo achica. El fondo es transparente: se ve tu fondo de pantalla real detrás.
 */
@Composable
fun PhoneFrame(widthFraction: Float, transparent: Boolean, content: @Composable () -> Unit) {
    val conf = LocalConfiguration.current
    val screenW = conf.screenWidthDp.dp
    val screenH = conf.screenHeightDp.dp
    val scale = widthFraction
    Box(
        Modifier
            .size(screenW * scale, screenH * scale)
            .clip(RoundedCornerShape(18.dp))
            .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .then(if (transparent) Modifier else Modifier.background(MaterialTheme.colorScheme.surface))
            // La vista previa no se toca
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
    ) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(screenW, screenH)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
        ) { content() }
    }
}

private val wallpaperText = TextStyle(color = Color.White, shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 6f))

@Composable
private fun PreviewIcon(icon: Pair<String, ImageBitmap>?, a: Appearance, onWallpaper: Boolean, showLabel: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) Image(icon.second, null, Modifier.size(a.iconSize.dp))
        else Box(Modifier.size(a.iconSize.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
        if (showLabel && a.showLabels) {
            Spacer(Modifier.height(5.dp))
            val lines = if (a.twoLines) 2 else 1
            Text(
                icon?.first ?: "App",
                maxLines = lines,
                minLines = lines,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = if (onWallpaper) {
                    wallpaperText.copy(fontSize = a.labelSize.sp, shadow = if (a.shadow) wallpaperText.shadow else null)
                } else {
                    TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = a.labelSize.sp)
                },
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

/** Vista previa del escritorio con la grilla, "De un vistazo", dock y búsqueda. */
@Composable
fun HomePreview(
    grid: GridSpec,
    home: Appearance,
    glanceStyle: GlanceStyle,
    showClock: Boolean,
    showWeather: Boolean,
    icons: List<Pair<String, ImageBitmap>>,
    shapeForFolders: IconShape,
    look: HomeLook = HomeLook(),
) {
    val searchPill = @Composable { top: Boolean ->
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = if (top) 0.dp else 6.dp)
                .height(54.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)),
        )
    }
    Column(Modifier.fillMaxSize().padding(top = 32.dp, bottom = 20.dp)) {
        if (look.searchBar == SearchBarPosition.TOP) searchPill(true)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = look.marginH.dp, vertical = look.marginV.dp)) {
            val cellW: Dp = maxWidth / grid.columns
            val cellH: Dp = maxHeight / grid.rows
            AtAGlance(
                weather = Weather(18, 2, true),
                showWeather = showWeather,
                hasPermission = true,
                onRequestPermission = {},
                onDateClick = {},
                onWeatherClick = {},
                modifier = Modifier.size(maxWidth, cellH * grid.reservedRows),
                style = glanceStyle,
                showClock = showClock,
            )
            var n = 0
            for (index in 0 until grid.cellsPerPage) {
                if (grid.isReserved(0, index)) continue
                val row = index / grid.columns
                val col = index % grid.columns
                Box(Modifier.offset(cellW * col, cellH * row).size(cellW, cellH), contentAlignment = Alignment.Center) {
                    PreviewIcon(icons.getOrNull(n++ % icons.size.coerceAtLeast(1)), home, onWallpaper = true)
                }
            }
            // Cuadrícula tenue para ver la distribución
            for (r in 0..grid.rows) Box(Modifier.offset(0.dp, cellH * r).size(maxWidth, 1.dp).background(Color.White.copy(alpha = 0.15f)))
            for (c in 0..grid.columns) Box(Modifier.offset(cellW * c, 0.dp).size(1.dp, maxHeight).background(Color.White.copy(alpha = 0.15f)))
        }
        // Indicador de páginas
        when (look.indicator) {
            PageIndicatorStyle.DOTS, PageIndicatorStyle.AUTO -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
                repeat(grid.pages) { i ->
                    Box(Modifier.padding(horizontal = 3.dp).size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == 0) 0.95f else 0.4f)))
                }
            }
            PageIndicatorStyle.LINE -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(72.dp, 3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                    Box(Modifier.size(72.dp / grid.pages, 3.dp).clip(CircleShape).background(Color.White))
                }
            }
            PageIndicatorStyle.NUMBER -> Text("1 / ${grid.pages}", style = wallpaperText.copy(fontSize = 12.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            PageIndicatorStyle.NONE -> Spacer(Modifier.height(18.dp))
        }
        val dockBg = when (look.dockBackground) {
            DockBackground.NONE -> Color.Transparent
            DockBackground.LIGHT -> Color.White.copy(alpha = 0.22f)
            DockBackground.DARK -> Color.Black.copy(alpha = 0.32f)
            DockBackground.THEME -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = (look.marginH + 4).dp)
                .clip(RoundedCornerShape(look.dockRadius.dp)).background(dockBg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(grid.dockSize) { i ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PreviewIcon(icons.getOrNull(icons.size - 1 - i), home, onWallpaper = true, showLabel = false)
                }
            }
        }
        if (look.searchBar == SearchBarPosition.BOTTOM) searchPill(false)
    }
}

/** Vista previa del cajón de apps. */
@Composable
fun DrawerPreview(columns: Int, drawer: Appearance, icons: List<Pair<String, ImageBitmap>>) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.surface).padding(top = 40.dp)) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp)
                .clip(CircleShape).background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.CenterStart,
        ) { Text("   Buscar apps", color = colors.onSurfaceVariant, fontSize = 16.sp) }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todas", "Comunicación", "Finanzas").forEachIndexed { i, t ->
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (i == 0) colors.secondaryContainer else colors.surfaceContainer)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) { Text(t, fontSize = 14.sp, color = colors.onSurface) }
            }
        }
        icons.chunked(columns).take(8).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                row.forEach { ic -> Box(Modifier.weight(1f)) { PreviewIcon(ic, drawer, onWallpaper = false) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Muestra de una forma de ícono para elegirla. */
@Composable
fun ShapeSample(shape: IconShape, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(10.dp)
            .width(76.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(48.dp)
                .clip(if (shape == IconShape.SYSTEM) RoundedCornerShape(30) else shape.composeShape)
                .background(colors.primary),
            contentAlignment = Alignment.Center,
        ) {
            if (shape == IconShape.SYSTEM) Text("A", color = colors.onPrimary, fontSize = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(shape.label, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, color = colors.onSurface)
    }
}
