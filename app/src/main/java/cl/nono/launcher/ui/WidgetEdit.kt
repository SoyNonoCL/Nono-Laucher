package cl.nono.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cl.nono.launcher.widgets.WidgetHub
import cl.nono.launcher.widgets.WidgetItem
import kotlin.math.roundToInt

private enum class Side { Left, Right, Top, Bottom }

/** Como coerceIn, pero sin reventar si el mínimo es mayor que el máximo. */
private fun Int.safeIn(lo: Int, hi: Int) = if (lo > hi) hi else coerceIn(lo, hi)

/**
 * Modo editar un widget (como Pixel): marco con puntos en los bordes para estirarlo,
 * y botones Quitar / Configurar / Listo.
 */
@Composable
fun WidgetEditOverlay(
    item: WidgetItem,
    cellW: Dp,
    cellH: Dp,
    columns: Int,
    rows: Int,
    reservedRows: Int,
    limits: WidgetHub.Limits,
    onResize: (col: Int, row: Int, spanX: Int, spanY: Int) -> Unit,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val cwPx = with(density) { cellW.toPx() }
    val chPx = with(density) { cellH.toPx() }
    var preview by remember(item) { mutableStateOf(item) }
    val minRow = if (item.page == 0) reservedRows else 0

    fun compute(side: Side, acc: Offset): WidgetItem = when (side) {
        Side.Right -> {
            val sx = (item.spanX + (acc.x / cwPx).roundToInt()).safeIn(limits.minX, columns - item.col)
            item.copy(spanX = sx)
        }
        Side.Left -> {
            val d = (acc.x / cwPx).roundToInt().coerceIn(-item.col, item.spanX - limits.minX.coerceAtMost(item.spanX))
            item.copy(col = item.col + d, spanX = item.spanX - d)
        }
        Side.Bottom -> {
            val sy = (item.spanY + (acc.y / chPx).roundToInt()).safeIn(limits.minY, rows - item.row)
            item.copy(spanY = sy)
        }
        Side.Top -> {
            val d = (acc.y / chPx).roundToInt().coerceIn(minRow - item.row, item.spanY - limits.minY.coerceAtMost(item.spanY))
            item.copy(row = item.row + d, spanY = item.spanY - d)
        }
    }

    // Marco
    Box(
        Modifier
            .offset(cellW * preview.col, cellH * preview.row)
            .size(cellW * preview.spanX, cellH * preview.spanY)
            .padding(2.dp)
            .border(2.dp, colors.primary, RoundedCornerShape(20.dp)),
    )

    // Puntos para estirar
    val handle = 22.dp
    val sides = buildList {
        if (limits.horizontal) { add(Side.Left); add(Side.Right) }
        if (limits.vertical) { add(Side.Top); add(Side.Bottom) }
    }
    for (side in sides) {
        val x = when (side) {
            Side.Left -> cellW * preview.col
            Side.Right -> cellW * (preview.col + preview.spanX)
            else -> cellW * preview.col + cellW * preview.spanX / 2
        } - handle / 2
        val y = when (side) {
            Side.Top -> cellH * preview.row
            Side.Bottom -> cellH * (preview.row + preview.spanY)
            else -> cellH * preview.row + cellH * preview.spanY / 2
        } - handle / 2
        Box(
            Modifier
                .offset(x, y)
                .size(handle)
                .background(colors.primary, CircleShape)
                .border(3.dp, colors.onPrimary, CircleShape)
                .pointerInput(item, side) {
                    var acc = Offset.Zero
                    detectDragGestures(
                        onDragStart = { acc = Offset.Zero },
                        onDragEnd = {
                            val p = preview
                            if (p != item) onResize(p.col, p.row, p.spanX, p.spanY)
                        },
                        onDragCancel = { preview = item },
                    ) { change, drag ->
                        change.consume()
                        acc += drag
                        preview = compute(side, acc)
                    }
                },
        )
    }

    // Botones arriba del widget (o adentro si no hay espacio)
    val toolbarY = (cellH * item.row - 52.dp).coerceAtLeast(0.dp)
    Row(
        modifier = Modifier.offset(cellW * item.col, toolbarY).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AssistChip(
            onClick = {},
            enabled = false,
            label = { Text("Arrastra los puntos para cambiar el tamaño") },
            colors = AssistChipDefaults.assistChipColors(
                disabledContainerColor = colors.surfaceContainerHigh,
                disabledLabelColor = colors.onSurface,
            ),
        )
        AssistChip(
            onClick = onDone,
            label = { Text("Listo") },
            colors = AssistChipDefaults.assistChipColors(containerColor = colors.primaryContainer),
        )
    }
}
