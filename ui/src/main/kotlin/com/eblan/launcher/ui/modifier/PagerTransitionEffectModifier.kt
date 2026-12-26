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
package com.eblan.launcher.ui.modifier

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun Modifier.pagerTransitionEffect(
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
        randomPagerTransitionEffectAt(index = pagerState.settledPage * 7 + 3)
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
            // Shrinks toward the shared seam so neighboring pages stay touching.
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
            // Squashes vertically to a Scanline, then collapses horizontally into the center.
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

private val randomPagerTransitionEffects = PagerTransitionEffect.entries.filter {
    it != PagerTransitionEffect.None && it != PagerTransitionEffect.Random
}

fun randomPagerTransitionEffectAt(index: Int): PagerTransitionEffect {
    val size = randomPagerTransitionEffects.size
    return randomPagerTransitionEffects[((index % size) + size) % size]
}

private fun PagerState.pageOffsetFor(page: Int): Float = (currentPage - page) + currentPageOffsetFraction

private fun seamTransformOrigin(pageOffset: Float): TransformOrigin = TransformOrigin(
    pivotFractionX = if (pageOffset > 0f) 1f else 0f,
    pivotFractionY = 0.5f,
)
