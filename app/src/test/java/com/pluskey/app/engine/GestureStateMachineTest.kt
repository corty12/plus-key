package com.pluskey.app.engine

import com.pluskey.app.model.GestureType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GestureStateMachineTest {

    @Test
    fun singlePressFiresAfterDoublePressWindow() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 1000, eventTimeMs = 1000))
        advanceTimeBy(80)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 1000, eventTimeMs = 1080))
        runCurrent()
        assertEquals(emptyList<GestureType>(), detected)

        advanceTimeBy(320)
        runCurrent()
        assertEquals(listOf(GestureType.SINGLE_PRESS), detected)
    }

    @Test
    fun doublePressFiresImmediatelyOnSecondRelease() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        // First tap
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 1000, eventTimeMs = 1000))
        advanceTimeBy(70)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 1000, eventTimeMs = 1070))

        // Second tap within 320 ms
        advanceTimeBy(120)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 1190, eventTimeMs = 1190))
        advanceTimeBy(60)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 1190, eventTimeMs = 1250))
        runCurrent()

        assertEquals(listOf(GestureType.DOUBLE_PRESS), detected)

        // Ensure no stray single press arrives later
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(listOf(GestureType.DOUBLE_PRESS), detected)
    }

    @Test
    fun longPressFiresAsSoonAsThresholdElapsesAndIgnoresRelease() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 2000, eventTimeMs = 2000))
        advanceTimeBy(450)
        runCurrent()
        assertEquals(listOf(GestureType.LONG_PRESS), detected)

        advanceTimeBy(200)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 2000, eventTimeMs = 2650))
        advanceTimeBy(500)
        runCurrent()
        assertEquals(listOf(GestureType.LONG_PRESS), detected)
    }

    @Test
    fun upOnlyLogLineUsesEventTimeMinusDownTimeForLongPress() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        // Simulates firmware where ACTION_DOWN is omitted and only ACTION_UP is logged.
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 3000, eventTimeMs = 3600))
        runCurrent()

        assertEquals(listOf(GestureType.LONG_PRESS), detected)
    }

    @Test
    fun deduplicatesIdenticalLogLinesFromMultipleSystemTags() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        // Two ColorOS tags log the same physical press with the same eventTime.
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 5000, eventTimeMs = 5000))
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 5000, eventTimeMs = 5000))
        advanceTimeBy(60)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 5000, eventTimeMs = 5060))
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 5000, eventTimeMs = 5060))

        advanceTimeBy(350)
        runCurrent()
        assertEquals(listOf(GestureType.SINGLE_PRESS), detected)
    }

    @Test
    fun singlePressFiresImmediatelyWhenDoublePressDisabled() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            isDoublePressEnabled = { false },
            onGestureDetected = { detected += it },
        )

        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 1000, eventTimeMs = 1000))
        advanceTimeBy(50)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 1000, eventTimeMs = 1050))
        runCurrent()

        assertEquals(listOf(GestureType.SINGLE_PRESS), detected)
    }

    @Test
    fun shortPressWithBogusDownTimeStillFiresSinglePressWhenActionDownObserved() = runTest {
        val detected = mutableListOf<GestureType>()
        val machine = GestureStateMachine(
            scope = this,
            nowMs = { testScheduler.currentTime },
            getDoublePressWindowMs = { 320L },
            getLongPressThresholdMs = { 450L },
            onGestureDetected = { detected += it },
        )

        // ColorOS sometimes logs a stale or zero downTime on synthetic KeyEvents even for a 60ms tap.
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.DOWN, downTimeMs = 0L, eventTimeMs = 5000L))
        advanceTimeBy(60)
        machine.onKeyEvent(ParsedKeyEvent(KeyEdge.UP, downTimeMs = 0L, eventTimeMs = 5060L))
        advanceTimeBy(350)
        runCurrent()

        assertEquals(listOf(GestureType.SINGLE_PRESS), detected)
    }
}
