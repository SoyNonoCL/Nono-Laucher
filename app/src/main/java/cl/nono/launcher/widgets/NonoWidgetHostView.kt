package cl.nono.launcher.widgets

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * La vista de un widget, con los gestos de Pixel encima:
 * - Toque normal → lo maneja el widget (botones, listas, etc.)
 * - Mantener presionado y soltar → modo editar (cambiar tamaño)
 * - Mantener presionado y mover → mover el widget
 * - Deslizar a los lados → cambiar de pantalla
 */
class NonoWidgetHostView(context: Context) : AppWidgetHostView(context) {

    interface Listener {
        fun onLongPress()
        fun onLongPressRelease()
        fun onDragStart(rawX: Float, rawY: Float)
        fun onDragMove(rawX: Float, rawY: Float)
        fun onDragEnd(cancelled: Boolean)
        fun onPageDrag(dx: Float)
        fun onPageDragEnd(velocityX: Float)
    }

    var listener: Listener? = null

    private enum class Mode { Idle, LongPressed, Dragging, Paging }

    private var mode = Mode.Idle
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var velocity: VelocityTracker? = null

    private val longPress = Runnable {
        if (mode == Mode.Idle) {
            mode = Mode.LongPressed
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            parent?.requestDisallowInterceptTouchEvent(true)
            listener?.onLongPress()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Velocidad en coordenadas de pantalla (la vista se mueve mientras pasas de página)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            velocity?.recycle()
            velocity = VelocityTracker.obtain()
        }
        MotionEvent.obtain(ev).also {
            it.setLocation(ev.rawX, ev.rawY)
            velocity?.addMovement(it)
            it.recycle()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                mode = Mode.Idle
                downX = ev.rawX
                downY = ev.rawY
                lastX = ev.rawX
                removeCallbacks(longPress)
                postDelayed(longPress, longPressTimeout)
            }
            else -> if (mode == Mode.Idle) watchIdle(ev)
        }
        return mode != Mode.Idle
    }

    /** Antes del "mantener": si se mueve, o es un desplazamiento del widget, o un cambio de página. */
    private fun watchIdle(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downX
                val dy = ev.rawY - downY
                if (abs(dx) > slop || abs(dy) > slop) {
                    removeCallbacks(longPress)
                    if (abs(dx) > abs(dy) * 1.2f) {
                        mode = Mode.Paging
                        lastX = ev.rawX
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
        }
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (mode) {
            Mode.Idle -> {
                // Ningún botón del widget tomó el toque: igual lo seguimos
                if (ev.actionMasked != MotionEvent.ACTION_DOWN) watchIdle(ev)
                if (mode == Mode.Paging) handlePaging(ev)
            }
            Mode.LongPressed -> when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> if (abs(ev.rawX - downX) > slop || abs(ev.rawY - downY) > slop) {
                    mode = Mode.Dragging
                    listener?.onDragStart(ev.rawX, ev.rawY)
                }
                MotionEvent.ACTION_UP -> { mode = Mode.Idle; listener?.onLongPressRelease() }
                MotionEvent.ACTION_CANCEL -> mode = Mode.Idle
            }
            Mode.Dragging -> when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> listener?.onDragMove(ev.rawX, ev.rawY)
                MotionEvent.ACTION_UP -> { mode = Mode.Idle; listener?.onDragEnd(cancelled = false) }
                MotionEvent.ACTION_CANCEL -> { mode = Mode.Idle; listener?.onDragEnd(cancelled = true) }
            }
            Mode.Paging -> handlePaging(ev)
        }
        return true
    }

    private fun handlePaging(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                listener?.onPageDrag(ev.rawX - lastX)
                lastX = ev.rawX
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                velocity?.computeCurrentVelocity(1000)
                listener?.onPageDragEnd(velocity?.xVelocity ?: 0f)
                mode = Mode.Idle
            }
        }
    }
}
