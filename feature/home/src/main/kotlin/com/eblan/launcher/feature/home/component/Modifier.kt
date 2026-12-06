/*
 *
 *   Copyright 2023 Einstein Blanco
 *
 *   Licensed under the GNU General Public License v3.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       https://www.gnu.org/licenses/gpl-3.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */
package com.eblan.launcher.feature.home.component

import android.graphics.Paint
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.DRAG_HANDLE_SIZE
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalStatusBarManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun Modifier.swipeGestures(
    // State
    enabled: Boolean = true,
    // Gestures
    swipeDown: EblanAction,
    swipeUp: EblanAction,
    // Actions
    onOpenAppDrawer: () -> Unit,
): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val launcherApps = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current

    val currentOnOpenAppDrawer by rememberUpdatedState(onOpenAppDrawer)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    return if ((
            swipeUp.eblanActionType != EblanActionType.None ||
                swipeDown.eblanActionType != EblanActionType.None
            ) && enabled
    ) {
        val swipeY = remember { Animatable(0f) }

        val maxSwipeY = with(density) {
            40.dp.roundToPx()
        }

        pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = {
                    scope.launch {
                        swipeY.snapTo(0f)
                    }
                },
                onVerticalDrag = { _, dragAmount ->
                    scope.launch {
                        swipeY.snapTo(swipeY.value + dragAmount)
                    }
                },
                onDragCancel = {
                    scope.launch {
                        swipeY.animateTo(0f)
                    }
                },
                onDragEnd = {
                    scope.launch {
                        val lastSwipeY = swipeY.value

                        swipeY.animateTo(0f)

                        when {
                            lastSwipeY <= -maxSwipeY -> {
                                handleEblanAction(
                                    // Context and Action
                                    context = context,
                                    eblanAction = swipeUp,
                                    // System Wrappers
                                    launcherApps = launcherApps,
                                    statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                    // Callbacks
                                    onOpenAppDrawer = currentOnOpenAppDrawer,
                                    onRecordAppLaunch = currentOnRecordAppLaunch,
                                )
                            }

                            lastSwipeY >= maxSwipeY -> {
                                handleEblanAction(
                                    // Context and Action
                                    context = context,
                                    eblanAction = swipeDown,
                                    // System Wrappers
                                    launcherApps = launcherApps,
                                    statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                    // Callbacks
                                    onOpenAppDrawer = currentOnOpenAppDrawer,
                                    onRecordAppLaunch = currentOnRecordAppLaunch,
                                )
                            }
                        }
                    }
                },
            )
        }.offset {
            IntOffset(
                x = 0,
                y = swipeY.value.roundToInt().coerceIn(-maxSwipeY..maxSwipeY),
            )
        }
    } else {
        this
    }
}

internal fun Modifier.popup(
    // Dimensions
    width: Int,
    height: Int,
    // Position
    x: Int,
    y: Int,
): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minWidth = 0, minHeight = 0),
    )

    val parentCenterX = x + width / 2

    val topY = y - placeable.height
    val bottomY = y + height

    val childX = parentCenterX - placeable.width / 2
    val childY = if (topY < 0) bottomY else topY

    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(
            x = childX.coerceIn(0, constraints.maxWidth - placeable.width),
            y = childY.coerceIn(0, constraints.maxHeight - placeable.height),
        )
    }
}

internal class LayoutCoordinatesHolder {
    var coordinates: LayoutCoordinates? = null

    fun positionInRootOrZero(): IntOffset = coordinates?.takeIf { it.isAttached }?.positionInRoot()?.round() ?: IntOffset.Zero

    fun sizeOrZero(): IntSize = coordinates?.takeIf { it.isAttached }?.size ?: IntSize.Zero
}

internal fun Modifier.captureLayoutCoordinates(
    holder: LayoutCoordinatesHolder,
): Modifier = onPlaced { currentLayoutCoordinates ->
    holder.coordinates = currentLayoutCoordinates
}

internal class OnDemandLayerCapture(
    private val graphicsContext: GraphicsContext,
    private val coroutineScope: CoroutineScope,
) : RememberObserver {
    private var pendingCapture by mutableStateOf<CompletableDeferred<ImageBitmap>?>(null)
    private var inFlightCapture: CompletableDeferred<ImageBitmap>? = null

    override fun onRemembered() = Unit

    override fun onForgotten() {
        cancelAll()
    }

    override fun onAbandoned() {
        cancelAll()
    }

    private fun cancelAll() {
        pendingCapture?.cancel()
        pendingCapture = null
        inFlightCapture?.cancel()
        inFlightCapture = null
    }

    suspend fun capture(): ImageBitmap {
        val deferred = CompletableDeferred<ImageBitmap>()
        pendingCapture?.cancel()
        pendingCapture = deferred

        return try {
            deferred.await()
        } finally {
            if (pendingCapture === deferred) {
                pendingCapture = null
            }

            if (inFlightCapture === deferred) {
                inFlightCapture = null
            }
        }
    }

    fun ContentDrawScope.drawAndCaptureIfRequested(captureAlpha: Float = 1f) {
        val deferred = pendingCapture

        if (deferred == null || deferred === inFlightCapture) {
            drawContent()
            return
        }

        if (!coroutineScope.isActive) {
            drawContent()
            deferred.cancel()
            return
        }

        inFlightCapture = deferred
        val layer = graphicsContext.createGraphicsLayer()
        var recorded = false
        try {
            layer.alpha = captureAlpha
            layer.record {
                this@drawAndCaptureIfRequested.drawContent()
            }
            drawLayer(layer)
            recorded = true
        } finally {
            if (!recorded) {
                graphicsContext.releaseGraphicsLayer(layer)
                deferred.cancel()
            }
        }

        val job = coroutineScope.launch {
            try {
                deferred.complete(layer.toImageBitmap())
            } catch (throwable: Throwable) {
                deferred.completeExceptionally(throwable)
            }
        }
        job.invokeOnCompletion {
            graphicsContext.releaseGraphicsLayer(layer)
            if (!deferred.isCompleted) {
                deferred.cancel()
            }
        }
    }
}

@Composable
internal fun rememberOnDemandLayerCapture(): OnDemandLayerCapture {
    val graphicsContext = LocalGraphicsContext.current
    val coroutineScope = rememberCoroutineScope()

    return remember(
        key1 = graphicsContext,
        key2 = coroutineScope,
    ) {
        OnDemandLayerCapture(
            graphicsContext = graphicsContext,
            coroutineScope = coroutineScope,
        )
    }
}

internal fun Modifier.onDemandLayerCapture(
    capture: OnDemandLayerCapture,
    captureAlpha: Float = 1f,
): Modifier = drawWithContent {
    with(capture) {
        drawAndCaptureIfRequested(captureAlpha = captureAlpha)
    }
}

@Composable
internal fun Modifier.gridItemSharedElement(
    // Transition State
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    // Visibility Control
    enabled: Boolean,
    visible: Boolean,
    isTarget: Boolean = true,
): Modifier {
    if (!enabled) return this

    var keepAttached by remember(sharedElementKey) { mutableStateOf(isTarget) }

    if (isTarget && !keepAttached) {
        SideEffect {
            keepAttached = true
        }
    } else if (!isTarget && keepAttached) {
        LaunchedEffect(sharedTransitionScope, sharedElementKey) {
            withFrameNanos { }
            snapshotFlow { sharedTransitionScope.isTransitionActive }
                .first { isTransitionActive -> !isTransitionActive }
            keepAttached = false
        }
    }

    return if (visible && (isTarget || keepAttached)) {
        with(sharedTransitionScope) {
            sharedElementWithCallerManagedVisibility(
                sharedContentState = rememberSharedContentState(sharedElementKey),
                visible = true,
            )
        }
    } else {
        this
    }
}

internal fun Modifier.whiteBox(
    textColor: Color,
    visible: Boolean,
): Modifier = if (visible) {
    drawWithCache {
        val strokeWidth = 3.dp.toPx()

        val cornerRadius = 5.dp.toPx()

        val inset = strokeWidth / 2f

        val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = textColor.copy(alpha = 0.3f).toArgb()
            setShadowLayer(12.dp.toPx(), 0f, 0f, textColor.toArgb())
        }

        onDrawBehind {
            drawContext.canvas.nativeCanvas.drawRoundRect(
                inset,
                inset,
                size.width - inset,
                size.height - inset,
                cornerRadius,
                cornerRadius,
                paint,
            )
        }
    }
} else {
    this
}

internal fun Modifier.pagerTransitionEffect(
    pagerState: PagerState,
    page: Int,
    effect: PagerTransitionEffect,
): Modifier = graphicsLayer {
    val pageOffset = pagerState.pageOffsetFor(page)
    val absoluteOffset = abs(pageOffset).coerceIn(0f, 1f)
    val clampedOffset = pageOffset.coerceIn(-1f, 1f)
    val pageWidth = size.width
    val perspective = maxOf(pageWidth * 1.1f, 12f * density)

    val resolvedEffect = if (effect == PagerTransitionEffect.Random) {
        pagerState.randomTransitionEffect()
    } else {
        effect
    }

    when (resolvedEffect) {
        PagerTransitionEffect.None,
        PagerTransitionEffect.Random,
        -> Unit

        PagerTransitionEffect.Fade -> {
            // Pages cross-fade in place instead of sliding past each other.
            translationX = clampedOffset * pageWidth
            alpha = 1f - absoluteOffset
        }

        PagerTransitionEffect.ZoomOut -> {
            val scale = 1f - (0.25f * absoluteOffset)
            scaleX = scale
            scaleY = scale
            alpha = 1f - (0.5f * absoluteOffset)
        }

        PagerTransitionEffect.Depth -> {
            // Shrinks toward the shared seam so neighbouring pages stay touching.
            val scale = 1f - (0.2f * absoluteOffset)
            scaleX = scale
            scaleY = scale
            alpha = 1f - (0.5f * absoluteOffset)
            transformOrigin = seamTransformOrigin(pageOffset)
        }

        PagerTransitionEffect.Cube -> {
            // Shrinks while turning so the whole cube stays on screen.
            val scale = 1f - (0.15f * absoluteOffset)
            scaleX = scale
            scaleY = scale
            rotationY = -90f * clampedOffset
            transformOrigin = seamTransformOrigin(pageOffset)
            cameraDistance = perspective
        }

        PagerTransitionEffect.Flip -> {
            rotationY = -180f * clampedOffset
            // Hidden once past edge-on so the mirrored back face never shows.
            alpha = if (absoluteOffset < 0.5f) 1f else 0f
            cameraDistance = perspective
        }

        PagerTransitionEffect.Parallax -> {
            // The left page lags behind the scroll, so the incoming page slides over it.
            if (pageOffset > 0f) translationX = pageOffset * pageWidth * 0.35f
        }

        PagerTransitionEffect.Stack -> {
            if (pageOffset > 0f) {
                // The left page stays in place and recedes while the incoming page slides over it.
                translationX = minOf(pageOffset, 1f) * pageWidth
                val scale = 1f - (0.12f * absoluteOffset)
                scaleX = scale
                scaleY = scale
                alpha = 1f - (0.25f * absoluteOffset)
            }
        }

        PagerTransitionEffect.CubeInside -> {
            // Mirrors Cube inward so the viewport feels like rotating inside a 3D room.
            val scale = 1f - (0.15f * absoluteOffset)
            scaleX = scale
            scaleY = scale
            rotationY = 90f * clampedOffset
            transformOrigin = seamTransformOrigin(pageOffset)
            cameraDistance = perspective
        }

        PagerTransitionEffect.Accordion -> {
            // Compresses the outgoing page into the shared seam while unfolding the next.
            scaleX = 1f - absoluteOffset
            transformOrigin = seamTransformOrigin(pageOffset)
        }

        PagerTransitionEffect.Windmill -> {
            // Fans pages around a pivot below the screen like playing cards.
            rotationZ = -25f * clampedOffset
            transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1.5f)
            alpha = 1f - (0.25f * absoluteOffset)
        }

        PagerTransitionEffect.Jelly -> {
            // Stretches horizontally and squashes vertically mid-swipe for a rubbery feel.
            val stretch = sin(absoluteOffset * PI.toFloat())
            scaleX = 1f + (0.18f * stretch)
            scaleY = 1f - (0.16f * stretch)
        }

        PagerTransitionEffect.Hinge -> {
            if (pageOffset > 0f) {
                // Pins the outgoing page to its top-left corner and drops it away with gravity.
                translationX = clampedOffset * pageWidth
                translationY = absoluteOffset * absoluteOffset * size.height * 0.35f
                rotationZ = 60f * clampedOffset
                transformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
                alpha = 1f - absoluteOffset
            }
        }

        PagerTransitionEffect.Pinwheel -> {
            // Spins and shrinks pages in place while cross-fading.
            translationX = clampedOffset * pageWidth
            rotationZ = -180f * clampedOffset
            val scale = 1f - absoluteOffset
            scaleX = scale
            scaleY = scale
            alpha = 1f - absoluteOffset
        }

        PagerTransitionEffect.CardToss -> {
            // Tilts and arcs pages upward as if tossing cards across a table.
            rotationZ = -16f * clampedOffset
            translationY = -sin(absoluteOffset * PI.toFloat()) * size.height * 0.1f
            val scale = 1f - (0.15f * absoluteOffset)
            scaleX = scale
            scaleY = scale
            alpha = 1f - (0.3f * absoluteOffset)
        }

        PagerTransitionEffect.Crt -> {
            // Squashes vertically to a scanline, then collapses horizontally into the center.
            translationX = clampedOffset * pageWidth
            when {
                absoluteOffset < 0.35f -> {
                    val t = absoluteOffset / 0.35f
                    scaleY = 1f - (0.96f * t)
                }

                absoluteOffset < 0.5f -> {
                    val t = (absoluteOffset - 0.35f) / 0.15f
                    scaleY = 0.04f
                    scaleX = 1f - t
                    alpha = 1f - t
                }

                else -> {
                    alpha = 0f
                }
            }
        }
    }
}

private val randomTransitionEffects = PagerTransitionEffect.entries.filter {
    it != PagerTransitionEffect.None && it != PagerTransitionEffect.Random
}

private fun PagerState.randomTransitionEffect(): PagerTransitionEffect {
    val size = randomTransitionEffects.size
    val index = ((settledPage * 7 + 3) % size + size) % size
    return randomTransitionEffects[index]
}

private fun PagerState.pageOffsetFor(page: Int): Float = (currentPage - page) + currentPageOffsetFraction

private fun seamTransformOrigin(pageOffset: Float): TransformOrigin = TransformOrigin(
    pivotFractionX = if (pageOffset > 0f) 1f else 0f,
    pivotFractionY = 0.5f,
)

@Composable
internal fun Modifier.resizeHandleModifier(color: Color): Modifier = size(DRAG_HANDLE_SIZE)
    .drawBehind {
        drawCircle(
            color = color,
            radius = 5.dp.toPx(),
        )
    }

@Composable
internal fun Modifier.dashedResizeOutline(color: Color): Modifier {
    val density = LocalDensity.current

    val dashLength = with(density) { 8.dp.toPx() }
    val gapLength = with(density) { 5.dp.toPx() }

    val dashPhase = rememberInfiniteTransition("resizeOutline")
        .animateFloat(
            initialValue = 0f,
            targetValue = dashLength + gapLength,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 5000,
                    easing = LinearEasing,
                ),
            ),
            label = "resizeOutlinePhase",
        )

    return drawWithCache {
        val strokeWidth = 2.dp.toPx()
        val cornerRadius = CornerRadius(12.dp.toPx())
        val intervals = floatArrayOf(dashLength, gapLength)

        onDrawBehind {
            val stroke = Stroke(
                width = strokeWidth,
                pathEffect = PathEffect.dashPathEffect(
                    intervals = intervals,
                    phase = dashPhase.value,
                ),
            )

            drawRoundRect(
                color = color,
                cornerRadius = cornerRadius,
                style = stroke,
            )
        }
    }
}
