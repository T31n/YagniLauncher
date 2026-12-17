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
package com.eblan.launcher.data.network.aiicons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.eblan.launcher.domain.platform.ImageSerializer

internal fun isDecodableAndroidIconImage(bytes: ByteArray): Boolean {
    if (!AiIconsImageResolver.hasSupportedRasterImageSignature(bytes)) {
        return false
    }

    val boundsOptions = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

    val sourceWidth = boundsOptions.outWidth
    val sourceHeight = boundsOptions.outHeight
    if (sourceWidth !in ImageSerializer.MIN_ICON_DIMENSION_PX..ImageSerializer.MAX_ICON_DIMENSION_PX ||
        sourceHeight !in ImageSerializer.MIN_ICON_DIMENSION_PX..ImageSerializer.MAX_ICON_DIMENSION_PX
    ) {
        return false
    }

    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = calculateValidationSampleSize(
            width = sourceWidth,
            height = sourceHeight,
        )
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }

    var decodedBitmap: Bitmap? = null
    return try {
        decodedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        decodedBitmap != null && hasVisibleCenterSquarePixels(decodedBitmap)
    } catch (_: OutOfMemoryError) {
        false
    } catch (_: IllegalArgumentException) {
        false
    } finally {
        if (decodedBitmap != null && !decodedBitmap.isRecycled) {
            decodedBitmap.recycle()
        }
    }
}

private fun calculateValidationSampleSize(
    width: Int,
    height: Int,
): Int {
    var inSampleSize = 1
    if (width > ImageSerializer.DEFAULT_ICON_SIZE_PX &&
        height > ImageSerializer.DEFAULT_ICON_SIZE_PX
    ) {
        val halfWidth = width / 2
        val halfHeight = height / 2
        while ((halfWidth / inSampleSize) >= ImageSerializer.DEFAULT_ICON_SIZE_PX &&
            (halfHeight / inSampleSize) >= ImageSerializer.DEFAULT_ICON_SIZE_PX
        ) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

private fun hasVisibleCenterSquarePixels(bitmap: Bitmap): Boolean {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return false

    val side = minOf(width, height)
    val left = (width - side) / 2
    val top = (height - side) / 2
    val rowPixels = IntArray(side)
    for (row in 0 until side) {
        bitmap.getPixels(rowPixels, 0, side, left, top + row, side, 1)
        if (rowPixels.any { pixel -> (pixel ushr 24) > 0 }) {
            return true
        }
    }
    return false
}
