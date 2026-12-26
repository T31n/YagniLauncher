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
package com.eblan.launcher.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize

@Composable
fun popupEnterTransition(): EnterTransition = fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) +
    scaleIn(
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        initialScale = 0.8f,
    )

@Composable
fun popupExitTransition(): ExitTransition = fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) +
    scaleOut(
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        targetScale = 0.8f,
    )

@Composable
fun VerticalSlideReveal(
    modifier: Modifier = Modifier,
    visible: Boolean,
    label: String = "AnimatedVisibility",
    content: @Composable (AnimatedVisibilityScope.() -> Unit),
) {
    AnimatedVisibility(
        modifier = modifier,
        visible = visible,
        enter = expandVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>(),
        ) + fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = shrinkVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>(),
        ) + fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
        label = label,
        content = content,
    )
}
