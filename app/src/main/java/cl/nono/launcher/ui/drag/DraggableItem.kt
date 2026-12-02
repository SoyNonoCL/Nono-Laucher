package cl.nono.launcher.ui.drag

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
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

private class RectRef { var rect = Rect.Zero }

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
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = remember { RectRef() }
    val haptic = LocalHapticFeedback.current
    val slop = with(LocalDensity.current) { 10.dp.toPx() }
    val tap by rememberUpdatedState(onTap)
    val started by rememberUpdatedState(onDragStarted)

    Box(
        modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(key, source) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)

                    if (longPress == null) {
                        // Se soltó antes del "mantener presionado": fue un toque
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUpIgnoreConsumed() && !up.isConsumed) {
                            up.consume()
                            tap()
                        }
                        return@awaitEachGesture
                    }

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                    var dragging = false
                    var total = Offset.Zero
                    try {
                        val finished = drag(longPress.id) { change ->
                            val delta = change.positionChange()
                            total += delta
                            if (!dragging && total.getDistance() > slop) {
                                dragging = true
                                menuOpen = false
                                controller.start(key, source, bounds.rect.topLeft + longPress.position + total)
                                started()
                            } else if (dragging) {
                                controller.move(delta)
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
        ActionMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, actions = menu)
    }
}
