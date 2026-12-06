package cl.nono.launcher.ui.drag

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.DropTarget

/**
 * Lleva la cuenta de lo que se está arrastrando: qué es, de dónde viene,
 * dónde está el dedo y sobre qué casilla está.
 */
class DragController {

    var item by mutableStateOf<String?>(null)
        private set
    var source by mutableStateOf<DragSource?>(null)
        private set
    /** Posición del dedo en la pantalla. */
    var position by mutableStateOf(Offset.Zero)
        private set
    /** Casilla (o zona) que está debajo del dedo. */
    var hovered by mutableStateOf<DropTarget?>(null)
        private set

    val isDragging: Boolean get() = item != null

    /** Qué hacer al soltar (lo define la pantalla principal). [side]: -1 borde izquierdo, 0 centro, 1 borde derecho. */
    var onDrop: (key: String, source: DragSource, target: DropTarget, side: Int) -> Unit = { _, _, _, _ -> }

    /** Zonas que manejan su propio "soltar" (las carpetas abiertas, para reordenar). */
    private val handlers = HashMap<DropTarget, (String) -> Unit>()
    fun setHandler(target: DropTarget, handler: ((String) -> Unit)?) {
        if (handler == null) handlers.remove(target) else handlers[target] = handler
    }

    /** Si el dedo está en el borde izquierdo (-1), al centro (0) o en el borde derecho (1) de la casilla. */
    val side: Int
        get() {
            val r = hovered?.let { targets[it] } ?: return 0
            if (r.width <= 0f) return 0
            val f = (position.x - r.left) / r.width
            return when {
                f < 0.28f -> -1
                f > 0.72f -> 1
                else -> 0
            }
        }

    /** Rectángulos en pantalla de cada casilla donde se puede soltar. */
    private val targets = HashMap<DropTarget, Rect>()

    fun register(target: DropTarget, rect: Rect) { targets[target] = rect }
    fun unregister(target: DropTarget) { targets.remove(target) }

    fun start(key: String, from: DragSource, at: Offset) {
        item = key
        source = from
        position = at
        refresh()
    }

    fun move(delta: Offset) {
        position += delta
        refresh()
    }

    /** Posición absoluta del dedo (sirve aunque el ícono se mueva de lugar mientras lo arrastras). */
    fun moveTo(at: Offset) {
        if (at == position) return
        position = at
        refresh()
    }

    /** Recalcula la casilla bajo el dedo (por ejemplo, después de cambiar de pantalla). */
    fun refresh() {
        val pos = position
        // Primero las zonas "Quitar" / "Desinstalar", que están encima de todo
        hovered = targets.entries.firstOrNull { (t, r) -> t !is DropTarget.ToSlot && r.contains(pos) }?.key
            ?: targets.entries.firstOrNull { (_, r) -> r.width > 0f && r.contains(pos) }?.key
    }

    fun drop() {
        val k = item
        val s = source
        val t = hovered
        val sd = side
        reset()
        if (k == null || s == null || t == null) return
        val h = handlers[t]
        if (h != null) h(k) else onDrop(k, s, t, sd)
    }

    fun cancel() = reset()

    private fun reset() {
        item = null
        source = null
        hovered = null
    }
}

/**
 * Marca un elemento como lugar donde se puede soltar.
 * Si [highlight] es true, se ilumina cuando pasas el ícono por encima.
 */
@Composable
fun Modifier.dropTarget(
    controller: DragController,
    target: DropTarget,
    highlight: Boolean = true,
): Modifier {
    DisposableEffect(controller, target) {
        onDispose { controller.unregister(target) }
    }
    val lit = highlight && controller.isDragging && controller.hovered == target
    return this
        .onGloballyPositioned { controller.register(target, it.boundsInRoot()) }
        .then(
            if (lit) Modifier.background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            else Modifier,
        )
}
