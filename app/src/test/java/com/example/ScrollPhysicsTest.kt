package com.example

import com.example.ui.components.CollapsibleHeaderOverscrollEngine
import com.example.ui.components.OverscrollPhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ScrollPhysicsTest {

    /**
     * Counts local displacement magnitude peaks |x(t)| across a sampled pull-then-release waveform.
     * Any peak beyond 1 indicates a secondary rebound/jelly oscillation.
     */
    private fun countMagnitudePeaks(samples: List<Float>, epsilon: Float = 0.05f): Int {
        if (samples.size < 3) return 0
        val mags = samples.map { abs(it) }
        var peaks = 0
        var lastTrend = 0 // 1 = rising, -1 = falling
        for (i in 1 until mags.size) {
            val diff = mags[i] - mags[i - 1]
            if (diff > epsilon) {
                lastTrend = 1
            } else if (diff < -epsilon) {
                if (lastTrend == 1) peaks++
                lastTrend = -1
            }
        }
        return peaks
    }

    @Test
    fun criticallyDampedSettle_bottomPull_hasExactlyOnePeakAndZeroOvershoot() {
        val engine = CollapsibleHeaderOverscrollEngine(maxOffsetPx = 90f, hapticThresholdPx = 36f)
        val samples = mutableListOf(0f)

        // Pull up at bottom (negative available.y -> negative overscrollY)
        repeat(6) {
            engine.onOverflowDrag(-40f)
            samples.add(engine.overscrollY)
        }
        val startOffset = engine.beginSettle()
        assertNotNull(startOffset)
        assertTrue(startOffset!! < 0f)

        // Sample 60fps frames for 0.8s using exact critically damped solution (ζ = 1.0, v0 = 0)
        var prevMag = abs(startOffset)
        for (frame in 1..48) {
            val t = frame / 60f
            val pos = OverscrollPhysics.criticallyDampedPosition(startOffset, t)
            val vel = OverscrollPhysics.criticallyDampedVelocity(startOffset, t)
            engine.updateSettleFrame(startOffset, pos, vel)
            samples.add(engine.overscrollY)

            // Zero opposite-sign overshoot (must never become positive)
            assertTrue("Overshoot detected at frame $frame: ${engine.overscrollY}", engine.overscrollY <= 0f)
            // Monotonic decay of |offset|
            val curMag = abs(engine.overscrollY)
            assertTrue("Non-monotonic rebound at frame $frame: $curMag > $prevMag", curMag <= prevMag + 1e-4f)
            prevMag = curMag
        }

        engine.completeSettle()
        samples.add(engine.overscrollY)

        assertEquals("Expected exactly 1 peak across pull + release", 1, countMagnitudePeaks(samples))
        assertEquals(0f, engine.overscrollY, 0f)
        assertEquals(0f, engine.overscrollVelocity, 0f)
        assertFalse(engine.isSettling)
        assertFalse(engine.triggeredHaptic)
    }

    @Test
    fun criticallyDampedSettle_topPull_hasExactlyOnePeakAndZeroOvershoot() {
        val engine = CollapsibleHeaderOverscrollEngine(maxOffsetPx = 90f, hapticThresholdPx = 36f)
        val samples = mutableListOf(0f)

        // Pull down at top (positive available.y -> positive overscrollY)
        repeat(5) {
            engine.onOverflowDrag(42f)
            samples.add(engine.overscrollY)
        }
        val startOffset = engine.beginSettle()
        assertNotNull(startOffset)
        assertTrue(startOffset!! > 0f)

        for (frame in 1..48) {
            val t = frame / 60f
            val pos = OverscrollPhysics.criticallyDampedPosition(startOffset, t)
            val vel = OverscrollPhysics.criticallyDampedVelocity(startOffset, t)
            engine.updateSettleFrame(startOffset, pos, vel)
            samples.add(engine.overscrollY)
            assertTrue("Overshoot detected at frame $frame: ${engine.overscrollY}", engine.overscrollY >= 0f)
        }

        engine.completeSettle()
        samples.add(engine.overscrollY)

        assertEquals("Expected exactly 1 peak across pull + release", 1, countMagnitudePeaks(samples))
        assertEquals(0f, engine.overscrollY, 0f)
        assertEquals(0f, engine.overscrollVelocity, 0f)
    }

    @Test
    fun dampingRatioIsCriticallyDamped() {
        assertEquals(1.0f, OverscrollPhysics.SETTLE_DAMPING_RATIO, 0f)
    }

    @Test
    fun asymmetricHysteresis_preventsSmallJitterToggling() {
        val engine = CollapsibleHeaderOverscrollEngine(
            collapseStartPx = 54f,
            collapseRangePx = 120f,
            expandStartPx = 96f,
            expandRangePx = 120f,
        )
        assertTrue("Expand threshold must exceed collapse threshold", engine.expandStartPx > engine.collapseStartPx)

        // Alternating small scrolls below collapseStartPx keep header fully expanded
        repeat(10) {
            engine.onContentScroll(consumedY = -30f, canScroll = true, atTop = false)
            engine.onContentScroll(consumedY = 25f, canScroll = true, atTop = false)
        }
        assertEquals(0f, engine.headerCollapseFraction, 0f)
        assertFalse(engine.isHeaderCollapsed)

        // Sustained upward scroll past collapseStartPx + collapseRangePx collapses header cleanly
        engine.onContentScroll(consumedY = -(54f + 120f + 10f), canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 1e-4f)
        assertTrue(engine.isHeaderCollapsed)

        // Downward scroll larger than collapseStartPx (54f) but below expandStartPx (96f) keeps header collapsed
        engine.onContentScroll(consumedY = 70f, canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 0f)
        assertTrue(engine.isHeaderCollapsed)

        // Sustained downward scroll past expandStartPx + expandRangePx expands header cleanly
        engine.onContentScroll(consumedY = 96f + 120f, canScroll = true, atTop = false)
        assertEquals(0f, engine.headerCollapseFraction, 1e-4f)
        assertFalse(engine.isHeaderCollapsed)
    }

    @Test
    fun reentryLock_blocksHeaderToggleDuringOverscrollAndSettle() {
        val engine = CollapsibleHeaderOverscrollEngine(
            collapseStartPx = 40f,
            collapseRangePx = 100f,
            expandStartPx = 80f,
            expandRangePx = 100f,
        )

        // Fully collapse header first
        engine.onContentScroll(consumedY = -200f, canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 0f)
        assertTrue(engine.isHeaderCollapsed)

        // Pull into bottom overscroll
        engine.onOverflowDrag(-120f)
        assertTrue(engine.overscrollY < -10f)

        // Attempt huge reverse scroll delta while displaced -> MUST be blocked
        engine.onContentScroll(consumedY = 300f, canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 0f)
        assertTrue(engine.isHeaderCollapsed)

        // Begin settle -> second beginSettle must return null (single settle guard)
        val startOffset = engine.beginSettle()
        assertNotNull(startOffset)
        assertNull(engine.beginSettle())
        assertTrue(engine.isSettling)

        // Attempt huge reverse scroll delta while settling -> MUST be blocked
        engine.onContentScroll(consumedY = 300f, canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 0f)
        assertTrue(engine.isHeaderCollapsed)

        // Even after settle completes, accumulators are explicitly zeroed
        engine.completeSettle()
        assertEquals(0f, engine.overscrollY, 0f)
        assertEquals(0f, engine.overscrollVelocity, 0f)
        assertEquals(0f, engine.pendingCollapsePx, 0f)
        assertEquals(0f, engine.pendingExpandPx, 0f)
        assertFalse(engine.isSettling)
        assertEquals(1f, engine.headerCollapseFraction, 0f)
    }

    @Test
    fun updateSettleFrame_clampsOppositeSignAnomaly() {
        val engine = CollapsibleHeaderOverscrollEngine()
        engine.onOverflowDrag(-100f)
        val start = engine.beginSettle()!!
        // Feed an artificial positive overshoot value
        engine.updateSettleFrame(startOffset = start, value = 12f, velocity = 500f)
        assertEquals(0f, engine.overscrollY, 0f)
        assertEquals(0f, engine.overscrollVelocity, 0f)
    }

    @Test
    fun shortListAndForceExpanded_lockHeaderOpen() {
        val engine = CollapsibleHeaderOverscrollEngine()
        engine.onContentScroll(consumedY = -200f, canScroll = true, atTop = false)
        assertEquals(1f, engine.headerCollapseFraction, 0f)

        engine.onContentScroll(consumedY = -200f, canScroll = false, atTop = true)
        assertEquals(0f, engine.headerCollapseFraction, 0f)
        assertFalse(engine.isHeaderCollapsed)

        engine.setForceExpanded(true)
        engine.onContentScroll(consumedY = -200f, canScroll = true, atTop = false)
        assertEquals(0f, engine.headerCollapseFraction, 0f)
    }
}
