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
package com.eblan.launcher.platform.customfont

import android.graphics.Typeface
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.platform.ContentResolverWrapper
import com.eblan.launcher.domain.platform.FileManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

internal class DefaultAndroidCustomFontWrapper @Inject constructor(
    private val contentResolverWrapper: ContentResolverWrapper,
    private val fileManager: FileManager,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : AndroidCustomFontWrapper {
    override suspend fun copyCustomFontFile(sourceUri: String): String? = withContext(ioDispatcher) {
        try {
            val sourceFileBytes = contentResolverWrapper.openBoundedInputStream(
                uri = sourceUri,
                maximumByteCount = MAX_CUSTOM_FONT_FILE_SIZE_BYTES,
            )

            if (sourceFileBytes == null ||
                sourceFileBytes.isEmpty() ||
                sourceFileBytes.size > MAX_CUSTOM_FONT_FILE_SIZE_BYTES
            ) {
                return@withContext null
            }

            val customFontsDirectory = fileManager.getFilesDirectory(FileManager.CUSTOM_FONTS_DIR)

            val customFontFileName = createCustomFontFileName(
                sourceDisplayName = contentResolverWrapper.getDisplayName(sourceUri),
                customFontsDirectory = customFontsDirectory,
            )

            val customFontFilePath = fileManager.updateAndGetFilePath(
                directory = customFontsDirectory,
                name = customFontFileName,
                byteArray = sourceFileBytes,
            ) ?: return@withContext null

            if (!isValidTypefaceFile(customFontFilePath)) {
                File(customFontFilePath).delete()
                return@withContext null
            }

            customFontFilePath
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    override suspend fun deleteCustomFontFilesExcept(keptCustomFontFilePath: String?): Unit = withContext(ioDispatcher) {
        val customFontsDirectory = fileManager.getFilesDirectory(FileManager.CUSTOM_FONTS_DIR)

        customFontsDirectory.listFiles()
            ?.filter { currentFile -> currentFile.absolutePath != keptCustomFontFilePath }
            ?.forEach { currentFile -> currentFile.delete() }
    }

    private fun createCustomFontFileName(
        sourceDisplayName: String?,
        customFontsDirectory: File,
    ): String {
        val sanitizedBaseName = sourceDisplayName
            ?.substringBeforeLast('.')
            ?.replace(INVALID_FILE_NAME_CHARACTERS_REGEX, "_")
            ?.trim('_')
            ?.takeIf { currentBaseName -> currentBaseName.isNotEmpty() }
            ?: DEFAULT_CUSTOM_FONT_BASE_NAME

        val sanitizedExtension = sourceDisplayName
            ?.takeIf { currentDisplayName -> currentDisplayName.contains('.') }
            ?.substringAfterLast('.')
            ?.lowercase()
            ?.replace(INVALID_FILE_NAME_CHARACTERS_REGEX, "")
            ?.takeIf { currentExtension -> currentExtension.isNotEmpty() }
            ?: DEFAULT_CUSTOM_FONT_EXTENSION

        val preferredFileName = "$sanitizedBaseName.$sanitizedExtension"

        return if (File(customFontsDirectory, preferredFileName).exists()) {
            "${sanitizedBaseName}_${System.currentTimeMillis()}.$sanitizedExtension"
        } else {
            preferredFileName
        }
    }

    private fun isValidTypefaceFile(filePath: String): Boolean = try {
        Typeface.Builder(File(filePath)).build() != null
    } catch (_: RuntimeException) {
        false
    }

    private companion object {
        const val MAX_CUSTOM_FONT_FILE_SIZE_BYTES = 10 * 1024 * 1024
        const val DEFAULT_CUSTOM_FONT_BASE_NAME = "custom_font"
        const val DEFAULT_CUSTOM_FONT_EXTENSION = "ttf"
        val INVALID_FILE_NAME_CHARACTERS_REGEX = Regex("[^A-Za-z0-9_-]")
    }
}
