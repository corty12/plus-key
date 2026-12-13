package com.pluskey.app.engine

import com.pluskey.app.model.GestureType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure Kotlin state machine that converts raw Plus Key DOWN / UP events into
 * [GestureType.SINGLE_PRESS], [GestureType.DOUBLE_PRESS], and [GestureType.LONG_PRESS].
 *
 * Key design choices:
 * - Deduplicates identical events emitted by multiple ColorOS logcat tags for the same press.
 * - Fires [GestureType.LONG_PRESS] as soon as the hold threshold elapses (instant flashlight toggle).
 * - Also supports firmware builds that only emit ACTION_UP by checking (eventTime - downTime).
 * - Fires [GestureType.DOUBLE_PRESS] immediately on the second release without waiting for timeout.
 * - Fires [GestureType.SINGLE_PRESS] immediately if double-press is disabled.
 */
class GestureStateMachine(
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val getDoublePressWindowMs: () -> Long,
    private val getLongPressThresholdMs: () -> Long,
    private val isDoublePressEnabled: () -> Boolean = { true },
    private val onGestureDetected: (GestureType) -> Unit,
) {
    private val lock = Any()

    private var isPressed = false
    private var longPressFired = false
    private var tapCount = 0

    private var longPressJob: Job? = null
    private var doubleTapJob: Job? = null

    private var lastEdge: KeyEdge? = null
    private var lastEventTimeMs: Long? = null
    private var lastWallClockMs: Long = 0L

    fun onKeyEvent(event: ParsedKeyEvent) {
        var immediateGesture: GestureType? = null

        synchronized(lock) {
            if (isDuplicate(event)) {
                return
            }

            when (event.edge) {
                KeyEdge.DOWN -> handleDown()
                KeyEdge.UP -> {
                    immediateGesture = handleUp(event)
                }
            }
        }

        if (immediateGesture != null) {
            onGestureDetected(immediateGesture!!)
        }
    }

    fun reset() {
        synchronized(lock) {
            longPressJob?.cancel()
            longPressJob = null
            doubleTapJob?.cancel()
            doubleTapJob = null
            isPressed = false
            longPressFired = false
            tapCount = 0
            lastEdge = null
            lastEventTimeMs = null
            lastWallClockMs = 0L
        }
    }

    private fun isDuplicate(event: ParsedKeyEvent): Boolean {
        val now = nowMs()
        val sameEdge = lastEdge == event.edge
        val duplicateByEventTime =
            sameEdge && event.eventTimeMs != null && event.eventTimeMs == lastEventTimeMs
        val duplicateByBurst =
            sameEdge && event.eventTimeMs == null && (now - lastWallClockMs) < DUPLICATE_BURST_MS

        if (duplicateByEventTime || duplicateByBurst) {
            return true
        }

        lastEdge = event.edge
        lastEventTimeMs = event.eventTimeMs
        lastWallClockMs = now
        return false
    }

    private fun handleDown() {
        if (isPressed) return
        isPressed = true
        longPressFired = false

        // Pause single-press expiry while the user is actively holding or completing a 2nd press.
        doubleTapJob?.cancel()
        doubleTapJob = null

        longPressJob?.cancel()
        val thresholdMs = getLongPressThresholdMs()
        longPressJob = scope.launch {
            delay(thresholdMs)
            val shouldFire = synchronized(lock) {
                if (isPressed && !longPressFired) {
                    longPressFired = true
                    isPressed = false
                    tapCount = 0
                    true
                } else {
                    false
                }
            }
            if (shouldFire) {
                onGestureDetected(GestureType.LONG_PRESS)
            }
        }
    }

    private fun handleUp(event: ParsedKeyEvent): GestureType? {
        longPressJob?.cancel()
        longPressJob = null

        val wasPressed = isPressed
        isPressed = false

        if (longPressFired) {
            longPressFired = false
            return null
        }

        // Fallback ONLY for ColorOS builds where ACTION_DOWN is missing (wasPressed == false):
        // inspect KeyEvent duration directly from eventTime - downTime, guarding against
        // synthetic/zero downTime values.
        val thresholdMs = getLongPressThresholdMs()
        if (!wasPressed && event.downTimeMs != null && event.downTimeMs > 0L && event.eventTimeMs != null) {
            val pressDurationMs = event.eventTimeMs - event.downTimeMs
            if (pressDurationMs in thresholdMs..MAX_VALID_HOLD_MS) {
                doubleTapJob?.cancel()
                doubleTapJob = null
                tapCount = 0
                return GestureType.LONG_PRESS
            }
        }

        // Short tap completed (whether paired with ACTION_DOWN or UP-only logs).
        if (!wasPressed) {
            doubleTapJob?.cancel()
            doubleTapJob = null
        }

        tapCount += 1

        if (tapCount >= 2) {
            doubleTapJob?.cancel()
            doubleTapJob = null
            tapCount = 0
            return GestureType.DOUBLE_PRESS
        }

        if (!isDoublePressEnabled()) {
            tapCount = 0
            return GestureType.SINGLE_PRESS
        }

        val windowMs = getDoublePressWindowMs()
        doubleTapJob?.cancel()
        doubleTapJob = scope.launch {
            delay(windowMs)
            val shouldFireSingle = synchronized(lock) {
                if (!isPressed && tapCount == 1) {
                    tapCount = 0
                    true
                } else {
                    false
                }
            }
            if (shouldFireSingle) {
                onGestureDetected(GestureType.SINGLE_PRESS)
            }
        }

        return null
    }

    companion object {
        private const val DUPLICATE_BURST_MS = 25L
        private const val MAX_VALID_HOLD_MS = 10_000L
    }
}
