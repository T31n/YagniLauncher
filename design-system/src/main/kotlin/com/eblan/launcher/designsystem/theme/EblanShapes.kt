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
package com.eblan.launcher.designsystem.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Shape

object EblanShapes {
    val single: Shape
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.shapes.extraLarge

    val first: Shape
        @Composable
        @ReadOnlyComposable
        get() = groupedShape(top = MaterialTheme.shapes.extraLarge, bottom = MaterialTheme.shapes.extraSmall)

    val middle: Shape
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.shapes.extraSmall

    val last: Shape
        @Composable
        @ReadOnlyComposable
        get() = groupedShape(top = MaterialTheme.shapes.extraSmall, bottom = MaterialTheme.shapes.extraLarge)
}

private fun groupedShape(
    top: CornerBasedShape,
    bottom: CornerBasedShape,
): CornerBasedShape = top.copy(
    bottomStart = bottom.bottomStart,
    bottomEnd = bottom.bottomEnd,
)
