package cl.nono.launcher.ui.drag

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.ui.ActionMenu
import cl.nono.launcher.ui.MenuAction
import kotlinx.coroutines.CancellationException

private class RectRef { var rect = Rect.Zero; var origin = Offset.Zero }

private enum class Gesture { Tap, Cancel, SwipeUp }

/**
 * Envuelve un ícono con el comportamiento de Pixel:
 * - Toque → [onTap]
 * - Mantener presionado → menú
 * - Mantener presionado y mover → el menú se cierra y empieza a arrastrarse
 */
@Composable
fun DraggableItem(
    key: String,
    source: DragSource,
    controller: DragController,
    menu: List<MenuAction>,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onDragStarted: () -> Unit = {},
    /** Si no es null, deslizar hacia arriba sobre el ícono hace esto (carpetas en modo "un toque abre la primera app"). */
    onSwipeUp: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val swipeUp by rememberUpdatedState(onSwipeUp)
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = remember { RectRef() }
    val haptic = LocalHapticFeedback.current
    val slop = with(LocalDensity.current) { 10.dp.toPx() }
    val tap by rememberUpdatedState(onTap)
    val started by rememberUpdatedState(onDragStarted)

    Box(
        modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot(); bounds.origin = it.positionInRoot() }
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(key, source) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    // Esperamos el "mantener presionado". Si antes de eso se suelta, es un toque;
                    // si el dedo se mueve, es un desplazamiento (lista, pantallas) y no es nuestro.
                    val early: Gesture? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var result: Gesture? = null
                        while (result == null) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            result = when {
                                change == null -> Gesture.Cancel
                                change.changedToUpIgnoreConsumed() -> {
                                    if (change.isConsumed) {
                                        Gesture.Cancel
                                    } else {
                                        // Lo marcamos como nuestro antes que lo vea el fondo
                                        change.consume()
                                        Gesture.Tap
                                    }
                                }
                                change.isConsumed -> Gesture.Cancel
                                swipeUp != null && (down.position.y - change.position.y) > viewConfiguration.touchSlop * 2 &&
                                    kotlin.math.abs(change.position.x - down.position.x) < viewConfiguration.touchSlop * 2 -> {
                                    change.consume()
                                    Gesture.SwipeUp
                                }
                                (change.position - down.position).getDistance() > viewConfiguration.touchSlop ->
                                    Gesture.Cancel
                                else -> null
                            }
                        }
                        result
                    }

                    when (early) {
                        Gesture.Tap -> { tap(); return@awaitEachGesture }
                        Gesture.SwipeUp -> { swipeUp?.invoke(); return@awaitEachGesture }
                        Gesture.Cancel -> return@awaitEachGesture
                        null -> Unit // pasó el tiempo: es "mantener presionado"
                    }

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                    var dragging = false
                    var total = Offset.Zero
                    try {
                        val finished = drag(down.id) { change ->
                            val delta = change.positionChange()
                            total += delta
                            if (!dragging && total.getDistance() > slop) {
                                dragging = true
                                menuOpen = false
                                controller.start(key, source, bounds.origin + change.position)
                                started()
                            } else if (dragging) {
                                // Posición absoluta: el ícono puede correrse de lugar mientras lo arrastras
                                controller.moveTo(bounds.origin + change.position)
                            }
                            change.consume()
                        }
                        if (dragging) {
                            if (finished) controller.drop() else controller.cancel()
                        }
                    } catch (e: CancellationException) {
                        if (dragging) controller.cancel()
                        throw e
                    }
                }
            },
    ) {
        content()
        ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = menu, itemKey = key)
    }
}
