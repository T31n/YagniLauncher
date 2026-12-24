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
package com.eblan.launcher.domain.usecase.aiicons

import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import java.io.File
import java.io.IOException

internal fun ensureUsableDirectory(directory: File): Boolean {
    val existsAsDirectory = when {
        directory.isDirectory -> true
        directory.exists() -> false
        else -> directory.mkdirs() || directory.isDirectory
    }
    return existsAsDirectory && directory.canWrite()
}

internal fun createAiIconsPreviewItem(aiIconsGeneratedItem: AiIconsGeneratedItem): AiIconsPreviewItem = AiIconsPreviewItem(
    aiIconsGeneratedItem = aiIconsGeneratedItem,
    lastModified = File(aiIconsGeneratedItem.filePath).lastModified(),
)

internal fun readFileBytesSafely(file: File): ByteArray? = try {
    file.readBytes()
} catch (_: IOException) {
    null
}
