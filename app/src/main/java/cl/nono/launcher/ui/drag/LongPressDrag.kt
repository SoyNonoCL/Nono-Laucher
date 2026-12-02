package cl.nono.launcher.ui.drag

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CancellationException

private class Bounds { var rect = Rect.Zero }

/**
 * Toque → [onTap]. Mantener presionado y mover → arrastrar
 * ([onDragStart] recibe la posición del dedo en pantalla).
 */
fun Modifier.longPressDrag(
    key: Any,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (cancelled: Boolean) -> Unit,
): Modifier = composed {
    val bounds = remember { Bounds() }
    val haptic = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)

    onGloballyPositioned { bounds.rect = it.boundsInRoot() }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var tapped = false
                var cancelled = false
                val timedOut = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id }
                        when {
                            ch == null -> { cancelled = true; break }
                            ch.changedToUpIgnoreConsumed() -> {
                                if (!ch.isConsumed) { ch.consume(); tapped = true } else cancelled = true
                                break
                            }
                            ch.isConsumed || (ch.position - down.position).getDistance() > viewConfiguration.touchSlop -> {
                                cancelled = true; break
                            }
                        }
                    }
                } == null
                if (tapped) { tap(); return@awaitEachGesture }
                if (cancelled || !timedOut) return@awaitEachGesture

                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                var dragging = false
                var total = Offset.Zero
                try {
                    val finished = drag(down.id) { change ->
                        val delta = change.positionChange()
                        total += delta
                        if (!dragging && total.getDistance() > viewConfiguration.touchSlop) {
                            dragging = true
                            start(bounds.rect.topLeft + down.position + total)
                        } else if (dragging) {
                            move(delta)
                        }
                        change.consume()
                    }
                    if (dragging) end(!finished)
                } catch (e: CancellationException) {
                    if (dragging) end(true)
                    throw e
                }
            }
        }
}
