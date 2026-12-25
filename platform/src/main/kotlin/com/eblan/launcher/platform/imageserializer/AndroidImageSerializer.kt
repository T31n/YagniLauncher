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
package com.eblan.launcher.platform.imageserializer

import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.drawable.Drawable
import com.eblan.launcher.domain.model.userdata.ColorSchemeSettings
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.domain.platform.ImageSerializer
import java.io.File

interface AndroidImageSerializer : ImageSerializer {
    suspend fun createByteArray(drawable: Drawable): ByteArray?

    suspend fun createByteArray(bitmap: Bitmap?): ByteArray?

    suspend fun createDrawablePath(
        drawable: Drawable,
        file: File,
    )

    fun getShapedDrawable(
        drawable: Drawable,
        iconShape: IconShape,
    ): Drawable?

    fun getIconShapePath(
        iconShape: IconShape,
        width: Float,
        height: Float,
    ): Path?

    fun getTintedAndShapedDrawable(
        drawable: Drawable,
        colorSource: ColorSource,
        customSeedColor: Int,
        theme: Theme,
        iconShape: IconShape,
        colorSchemeSettings: ColorSchemeSettings,
    ): Drawable?
}
