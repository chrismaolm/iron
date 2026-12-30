package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Single-layer bouncy clickable adhering to the strict modifier order:
 * graphicsLayer -> shadow (optional) -> clip -> background -> clickable(indication = null)
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    shape: Shape = AppShapes.Pill,
    backgroundColor: Color = Color.Transparent,
    elevationDefault: Dp = 0.dp,
    elevationPressed: Dp = 0.dp,
    shadowColor: Color = Color.Black.copy(alpha = 0.18f),
    debounceMs: Long = 300L,
    hapticType: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    role: Role? = Role.Button,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    var lastClickMs by remember { mutableLongStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "bouncyScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (isPressed && enabled) elevationPressed else elevationDefault,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "bouncyElev",
    )

    val base = this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (elevationDefault > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
            } else Modifier
        )
        .clip(shape)
        .then(
            if (backgroundColor != Color.Transparent) {
                Modifier.background(backgroundColor, shape)
            } else Modifier
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = {
                val now = System.currentTimeMillis()
                if (now - lastClickMs >= debounceMs) {
                    lastClickMs = now
                    if (hapticType != null) haptic.performHapticFeedback(hapticType)
                    onClick()
                }
            },
        )
    base
}

/**
 * Physics constants and pure analytical sampler for the critically damped overscroll settle spring.
 * Guarantee: dampingRatio == 1.0f with initialVelocity == 0f produces strictly monotonic decay
 * back to zero (zero opposite-sign overshoot, exactly 1 peak across pull + release).
 */
object OverscrollPhysics {
    const val SETTLE_DAMPING_RATIO: Float = Spring.DampingRatioNoBouncy // 1.0f (critically damped)
    const val SETTLE_STIFFNESS: Float = 420f
    const val SETTLE_VISIBILITY_THRESHOLD_PX: Float = 0.5f
    const val PULL_DAMPING_FACTOR: Float = 0.28f
    const val RETURN_PULL_FACTOR: Float = 0.45f
    const val MAX_STRETCH_FRACTION: Float = 0.025f

    /**
     * Exact solution of x'' + 2 * omega * x' + omega^2 * x = 0 for ζ = 1, x'(0) = 0:
     * x(t) = x0 * (1 + omega * t) * e^(-omega * t)
     */
    fun criticallyDampedPosition(
        initialOffset: Float,
        timeSeconds: Float,
        stiffness: Float = SETTLE_STIFFNESS,
    ): Float {
        if (timeSeconds <= 0f || initialOffset == 0f) return initialOffset
        val omega = sqrt(stiffness)
        val wt = omega * timeSeconds
        return initialOffset * (1f + wt) * exp(-wt)
    }

    /**
     * Exact velocity dx/dt = -x0 * omega^2 * t * e^(-omega * t).
     */
    fun criticallyDampedVelocity(
        initialOffset: Float,
        timeSeconds: Float,
        stiffness: Float = SETTLE_STIFFNESS,
    ): Float {
        if (timeSeconds <= 0f || initialOffset == 0f) return 0f
        val omega = sqrt(stiffness)
        val wt = omega * timeSeconds
        return -initialOffset * omega * wt * exp(-wt)
    }
}

/**
 * Pure Kotlin single-source state machine coupling overscroll deformation and collapsible header
 * visibility progress. Zero Compose or Android runtime dependencies for deterministic JVM testing.
 *
 * Guarantees:
 * 1. Single physical source: overscrollY and headerCollapseFraction share the exact same scroll pipeline.
 * 2. Asymmetric hysteresis: collapseStartPx != expandStartPx prevents jitter toggling.
 * 3. Re-entry lock: while isSettling or |overscrollY| > 0.5f, reverse header transitions are blocked.
 * 4. Explicit zero-reset: completeSettle() clears deformation, velocity, and accumulators to 0f.
 */
class CollapsibleHeaderOverscrollEngine(
    val maxOffsetPx: Float = 84f,
    val hapticThresholdPx: Float = 36f,
    val collapseStartPx: Float = 54f,
    val collapseRangePx: Float = 120f,
    val expandStartPx: Float = 96f,
    val expandRangePx: Float = 120f,
    val noiseDeadZonePx: Float = 2f,
) {
    var overscrollY: Float = 0f
        private set
    var overscrollVelocity: Float = 0f
        private set
    var headerCollapseFraction: Float = 0f
        private set
    var isHeaderCollapsed: Boolean = false
        private set
    var isSettling: Boolean = false
        private set
    var forceExpanded: Boolean = false
        private set
    var pendingCollapsePx: Float = 0f
        private set
    var pendingExpandPx: Float = 0f
        private set
    var triggeredHaptic: Boolean = false
        private set

    fun setForceExpanded(locked: Boolean) {
        forceExpanded = locked
        if (locked) {
            headerCollapseFraction = 0f
            isHeaderCollapsed = false
            pendingCollapsePx = 0f
            pendingExpandPx = 0f
        }
    }

    /**
     * Handles pre-scroll pull-back when overscroll is currently non-zero.
     * Returns consumed delta Y (0f if no pull-back was consumed).
     */
    fun onPreScrollPullBack(availableY: Float): Float {
        if (overscrollY == 0f) return 0f
        val current = overscrollY
        val pullingTowardZero = (current > 0f && availableY < 0f) || (current < 0f && availableY > 0f)
        if (!pullingTowardZero) return 0f

        val next = current + availableY * OverscrollPhysics.RETURN_PULL_FACTOR
        val clamped = if ((current > 0f && next < 0f) || (current < 0f && next > 0f)) 0f else next
        overscrollY = clamped
        overscrollVelocity = 0f
        if (abs(clamped) <= OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
            overscrollY = 0f
            triggeredHaptic = false
        }
        return availableY
    }

    /**
     * Updates header collapse progress from actual content scroll displacement (consumedY).
     * Never triggered by unconsumed overscroll overflow or during settle rebound.
     */
    fun onContentScroll(consumedY: Float, canScroll: Boolean, atTop: Boolean) {
        if (!canScroll || forceExpanded) {
            headerCollapseFraction = 0f
            isHeaderCollapsed = false
            pendingCollapsePx = 0f
            pendingExpandPx = 0f
            return
        }

        // Re-entry lock: block all header state changes while rebounding or displaced.
        if (isSettling || abs(overscrollY) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
            return
        }

        if (atTop && consumedY >= 0f) {
            headerCollapseFraction = 0f
            isHeaderCollapsed = false
            pendingCollapsePx = 0f
            pendingExpandPx = 0f
            return
        }

        if (abs(consumedY) < noiseDeadZonePx) return

        if (consumedY < 0f) {
            // Scrolling up (finger moves up, viewing content further down) -> collapse header
            pendingExpandPx = 0f
            val upwardDelta = -consumedY
            if (headerCollapseFraction >= 1f) {
                headerCollapseFraction = 1f
                isHeaderCollapsed = true
                return
            }

            if (!isHeaderCollapsed && headerCollapseFraction == 0f) {
                pendingCollapsePx += upwardDelta
                if (pendingCollapsePx <= collapseStartPx) return
                val overflow = pendingCollapsePx - collapseStartPx
                pendingCollapsePx = collapseStartPx
                headerCollapseFraction = (overflow / collapseRangePx).coerceIn(0f, 1f)
            } else {
                headerCollapseFraction = (headerCollapseFraction + upwardDelta / collapseRangePx).coerceIn(0f, 1f)
            }
            if (headerCollapseFraction >= 0.5f) {
                isHeaderCollapsed = true
            }
        } else {
            // Scrolling down (finger moves down, returning toward top) -> expand header
            pendingCollapsePx = 0f
            val downwardDelta = consumedY
            if (headerCollapseFraction <= 0f) {
                headerCollapseFraction = 0f
                isHeaderCollapsed = false
                return
            }

            if (isHeaderCollapsed && headerCollapseFraction == 1f) {
                pendingExpandPx += downwardDelta
                if (pendingExpandPx <= expandStartPx) return
                val overflow = pendingExpandPx - expandStartPx
                pendingExpandPx = expandStartPx
                headerCollapseFraction = (1f - overflow / expandRangePx).coerceIn(0f, 1f)
            } else {
                headerCollapseFraction = (headerCollapseFraction - downwardDelta / expandRangePx).coerceIn(0f, 1f)
            }
            if (headerCollapseFraction <= 0.5f) {
                isHeaderCollapsed = false
            }
        }
    }

    /**
     * Handles unconsumed edge overflow drag displacement.
     * Returns true when the caller should emit the single threshold haptic tick.
     */
    fun onOverflowDrag(availableY: Float): Boolean {
        if (abs(availableY) <= OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) return false
        val damped = (overscrollY + availableY * OverscrollPhysics.PULL_DAMPING_FACTOR)
            .coerceIn(-maxOffsetPx, maxOffsetPx)
        overscrollY = damped
        overscrollVelocity = 0f
        if (!triggeredHaptic && abs(damped) >= hapticThresholdPx) {
            triggeredHaptic = true
            return true
        }
        return false
    }

    /**
     * Begins the single damped settle transition. Returns the starting offset,
     * or null if no settle is needed or one is already active.
     */
    fun beginSettle(): Float? {
        if (isSettling) return null
        val start = overscrollY
        if (abs(start) <= OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
            completeSettle()
            return null
        }
        isSettling = true
        overscrollVelocity = 0f
        pendingCollapsePx = 0f
        pendingExpandPx = 0f
        return start
    }

    /**
     * Called on each frame of the critically damped settle animation.
     * Clamps against any opposite-sign crossing as a hard safety guard.
     */
    fun updateSettleFrame(startOffset: Float, value: Float, velocity: Float) {
        val clamped = when {
            startOffset > 0f -> value.coerceIn(0f, startOffset)
            startOffset < 0f -> value.coerceIn(startOffset, 0f)
            else -> 0f
        }
        overscrollY = clamped
        overscrollVelocity = if (clamped == 0f) 0f else velocity
    }

    /**
     * Called if user grabs the list again mid-settle to cancel rebound seamlessly.
     */
    fun cancelSettleForUserInput() {
        isSettling = false
        overscrollVelocity = 0f
    }

    /**
     * Explicitly clears all deformation, velocity, haptic latch, and hysteresis accumulators.
     */
    fun completeSettle() {
        overscrollY = 0f
        overscrollVelocity = 0f
        triggeredHaptic = false
        isSettling = false
        pendingCollapsePx = 0f
        pendingExpandPx = 0f
    }

    /**
     * Full reset used by double-tap scroll-to-top.
     */
    fun resetToExpanded() {
        completeSettle()
        headerCollapseFraction = 0f
        isHeaderCollapsed = false
    }
}

/**
 * Single-source Compose controller owning BOTH list overscroll deformation and floating header
 * visibility progress through one NestedScrollConnection and zero layout-height mutations.
 */
@Stable
class CollapsibleHeaderOverscrollController(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    val headerTravelPx: Float,
    maxOffsetPx: Float,
    hapticThresholdPx: Float,
    collapseStartPx: Float,
    collapseRangePx: Float,
    expandStartPx: Float,
    expandRangePx: Float,
) {
    private val engine = CollapsibleHeaderOverscrollEngine(
        maxOffsetPx = maxOffsetPx,
        hapticThresholdPx = hapticThresholdPx,
        collapseStartPx = collapseStartPx,
        collapseRangePx = collapseRangePx,
        expandStartPx = expandStartPx,
        expandRangePx = expandRangePx,
    )

    private var settleJob: Job? = null

    var overscrollY by mutableFloatStateOf(0f)
        private set

    var headerCollapseFraction by mutableFloatStateOf(0f)
        private set

    val isHeaderInteractive: Boolean by derivedStateOf {
        headerCollapseFraction < 0.85f
    }

    private fun syncStateFromEngine() {
        overscrollY = engine.overscrollY
        headerCollapseFraction = engine.headerCollapseFraction
    }

    private fun cancelActiveSettle() {
        settleJob?.cancel()
        settleJob = null
    }

    private fun startSingleCriticallyDampedSettle() {
        val startOffset = engine.beginSettle() ?: run {
            syncStateFromEngine()
            return
        }
        cancelActiveSettle()
        settleJob = scope.launch {
            try {
                animate(
                    initialValue = startOffset,
                    targetValue = 0f,
                    initialVelocity = 0f,
                    animationSpec = spring(
                        dampingRatio = OverscrollPhysics.SETTLE_DAMPING_RATIO,
                        stiffness = OverscrollPhysics.SETTLE_STIFFNESS,
                        visibilityThreshold = OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX,
                    ),
                ) { value, velocity ->
                    engine.updateSettleFrame(startOffset, value, velocity)
                    overscrollY = engine.overscrollY
                }
            } catch (_: CancellationException) {
                // Re-grabbed or disposed mid-settle; finalization handled by caller or finally.
            } finally {
                engine.completeSettle()
                settleJob = null
                syncStateFromEngine()
            }
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) {
                if (engine.isSettling) {
                    cancelActiveSettle()
                    engine.cancelSettleForUserInput()
                }
                if (engine.overscrollY != 0f) {
                    val consumedY = engine.onPreScrollPullBack(available.y)
                    if (consumedY != 0f) {
                        overscrollY = engine.overscrollY
                        return Offset(0f, consumedY)
                    }
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            val canScroll = listState.canScrollForward || listState.canScrollBackward
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0

            // 1. Content displacement drives header visibility directly (never overscroll overflow).
            if (abs(consumed.y) > 0f || !canScroll || atTop) {
                engine.onContentScroll(
                    consumedY = consumed.y,
                    canScroll = canScroll,
                    atTop = atTop,
                )
                headerCollapseFraction = engine.headerCollapseFraction
            }

            // 2. Unconsumed user drag overflow drives single-source elastic overscroll.
            if (source == NestedScrollSource.UserInput && abs(available.y) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                val shouldHaptic = engine.onOverflowDrag(available.y)
                overscrollY = engine.overscrollY
                if (shouldHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            // If user releases while overscrolled, absorb vertical fling velocity so list fling
            // cannot fight the single critically damped return-to-zero spring.
            if (abs(engine.overscrollY) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                return Velocity(0f, available.y)
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            startSingleCriticallyDampedSettle()
            return Velocity.Zero
        }
    }

    fun setHeaderLockedExpanded(locked: Boolean) {
        engine.setForceExpanded(locked)
        syncStateFromEngine()
    }

    fun resetToExpanded() {
        cancelActiveSettle()
        engine.resetToExpanded()
        syncStateFromEngine()
    }

    fun dispose() {
        cancelActiveSettle()
        engine.completeSettle()
        syncStateFromEngine()
    }

    /**
     * Modifier applied to the floating header overlay. Pure transform/alpha only — never animates
     * height, padding, or margin.
     */
    fun headerGraphicsModifier(): Modifier = Modifier.graphicsLayer {
        val fraction = headerCollapseFraction
        alpha = (1f - fraction).coerceIn(0f, 1f)
        translationY = -fraction * headerTravelPx
    }

    /**
     * Modifier applied to the scrollable list container (single NestedScrollConnection point).
     * Anchors elastic stretch at the pulled edge rather than viewport center.
     */
    fun listScrollModifier(): Modifier = Modifier
        .nestedScroll(nestedScrollConnection)
        .graphicsLayer {
            val offset = overscrollY
            translationY = offset
            if (abs(offset) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                val stretch = (abs(offset) / 960f).coerceIn(0f, OverscrollPhysics.MAX_STRETCH_FRACTION)
                transformOrigin = TransformOrigin(
                    pivotFractionX = 0.5f,
                    pivotFractionY = if (offset >= 0f) 0f else 1f,
                )
                scaleY = 1f + stretch
            } else {
                scaleY = 1f
            }
        }
}

@Composable
fun rememberCollapsibleHeaderOverscrollController(
    listState: LazyListState,
    headerTravelDp: Dp = 64.dp,
    maxOffsetDp: Dp = 30.dp,
    hapticThresholdDp: Dp = 14.dp,
    collapseStartDp: Dp = 18.dp,
    collapseRangeDp: Dp = 44.dp,
    expandStartDp: Dp = 34.dp,
    expandRangeDp: Dp = 44.dp,
): CollapsibleHeaderOverscrollController {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val controller = remember(listState, density) {
        with(density) {
            CollapsibleHeaderOverscrollController(
                listState = listState,
                scope = scope,
                haptic = haptic,
                headerTravelPx = headerTravelDp.toPx(),
                maxOffsetPx = maxOffsetDp.toPx(),
                hapticThresholdPx = hapticThresholdDp.toPx(),
                collapseStartPx = collapseStartDp.toPx(),
                collapseRangePx = collapseRangeDp.toPx(),
                expandStartPx = expandStartDp.toPx(),
                expandRangePx = expandRangeDp.toPx(),
            )
        }
    }

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    return controller
}

/**
 * Critically damped single-peak vertical overscroll driven entirely in graphicsLayer
 * (zero recomposition, zero opposite-sign overshoot, explicit zero-reset on settle end).
 * For screens with a collapsible floating header, prefer [rememberCollapsibleHeaderOverscrollController].
 */
fun Modifier.jellyOverscroll(
    maxOffsetPx: Float = 84f,
    hapticThresholdPx: Float = 36f,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val engine = remember(maxOffsetPx, hapticThresholdPx) {
        CollapsibleHeaderOverscrollEngine(
            maxOffsetPx = maxOffsetPx,
            hapticThresholdPx = hapticThresholdPx,
        )
    }
    var overscrollY by remember(engine) { mutableFloatStateOf(0f) }
    var settleJob by remember(engine) { mutableStateOf<Job?>(null) }

    DisposableEffect(engine) {
        onDispose {
            settleJob?.cancel()
            settleJob = null
            engine.completeSettle()
            overscrollY = 0f
        }
    }

    fun startSettle() {
        val startOffset = engine.beginSettle() ?: run {
            overscrollY = engine.overscrollY
            return
        }
        settleJob?.cancel()
        settleJob = scope.launch {
            try {
                animate(
                    initialValue = startOffset,
                    targetValue = 0f,
                    initialVelocity = 0f,
                    animationSpec = spring(
                        dampingRatio = OverscrollPhysics.SETTLE_DAMPING_RATIO,
                        stiffness = OverscrollPhysics.SETTLE_STIFFNESS,
                        visibilityThreshold = OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX,
                    ),
                ) { value, velocity ->
                    engine.updateSettleFrame(startOffset, value, velocity)
                    overscrollY = engine.overscrollY
                }
            } catch (_: CancellationException) {
                // Handled in finally
            } finally {
                engine.completeSettle()
                settleJob = null
                overscrollY = 0f
            }
        }
    }

    val connection = remember(engine) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (engine.isSettling) {
                        settleJob?.cancel()
                        settleJob = null
                        engine.cancelSettleForUserInput()
                    }
                    if (engine.overscrollY != 0f) {
                        val consumedY = engine.onPreScrollPullBack(available.y)
                        if (consumedY != 0f) {
                            overscrollY = engine.overscrollY
                            return Offset(0f, consumedY)
                        }
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                    val shouldHaptic = engine.onOverflowDrag(available.y)
                    overscrollY = engine.overscrollY
                    if (shouldHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(engine.overscrollY) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                startSettle()
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            val offset = overscrollY
            translationY = offset
            if (abs(offset) > OverscrollPhysics.SETTLE_VISIBILITY_THRESHOLD_PX) {
                val stretch = (abs(offset) / 960f).coerceIn(0f, OverscrollPhysics.MAX_STRETCH_FRACTION)
                transformOrigin = TransformOrigin(
                    pivotFractionX = 0.5f,
                    pivotFractionY = if (offset >= 0f) 0f else 1f,
                )
                scaleY = 1f + stretch
            } else {
                scaleY = 1f
            }
        }
}

/**
 * Adaptive-width pill button with single-layer feedback and restrained single-layer micro shadow.
 */
@Composable
fun FeedbackPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    containerColor: Color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = if (isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val shadowElev = if (isPrimary && !isDark && enabled) 3.dp else 0.dp
    val shadowCol = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .wrapContentWidth()
            .widthIn(min = 64.dp)
            .bouncyClickable(
                enabled = enabled,
                pressedScale = 0.96f,
                shape = AppShapes.Pill,
                backgroundColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
                elevationDefault = shadowElev,
                elevationPressed = 0.dp,
                shadowColor = shadowCol,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                content = content,
            )
        }
    }
}

/**
 * Naked top-bar / action icon button with transparent >= 48dp hit target and zero ripple flash.
 */
@Composable
fun FeedbackIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = Color.Transparent,
    visualSize: Dp = 40.dp,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .bouncyClickable(
                    enabled = enabled,
                    pressedScale = 0.90f,
                    shape = AppShapes.Pill,
                    backgroundColor = containerColor,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides tint) {
                icon()
            }
        }
    }
}
