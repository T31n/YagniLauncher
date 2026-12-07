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
package com.eblan.launcher.feature.home.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.TextUnit

internal sealed interface OverlayContent {
    data class Icon(
        val model: Any?,
        val alpha: Float = 1f,
        val contentScale: ContentScale = ContentScale.Fit,
        val fillMaxSize: Boolean = true,
    ) : OverlayContent

    data class Bitmap(
        val imageBitmap: ImageBitmap,
    ) : OverlayContent

    data class Label(
        val text: String,
        val color: Color,
        val fontSize: TextUnit,
        val maxLines: Int,
        val alpha: Float = 1f,
    ) : OverlayContent

    data class FolderPreview(
        val cornerRadius: Int,
        val borderWidth: Int,
        val borderColor: Color,
        val backgroundColor: Color,
        val tiles: List<FolderPreviewTile>,
    ) : OverlayContent
}

internal sealed interface FolderPreviewTile {
    val id: String

    data class Icon(
        override val id: String,
        val model: Any?,
        val alpha: Float = 1f,
    ) : FolderPreviewTile

    data class DefaultFolder(
        override val id: String,
        val tint: Color,
    ) : FolderPreviewTile
}
