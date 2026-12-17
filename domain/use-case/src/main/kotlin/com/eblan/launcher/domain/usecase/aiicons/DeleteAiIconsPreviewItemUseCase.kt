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

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.usecase.util.isValidPathSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Deletes a single staged icon file from an AI icons preview session. Returns `true` when the file
 * was deleted or was already absent, and `false` if it still exists after deletion was attempted.
 */
class DeleteAiIconsPreviewItemUseCase @Inject constructor(
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        previewSessionId: String,
        componentName: String,
    ): Boolean {
        require(isValidPathSegment(previewSessionId)) {
            "previewSessionId must be a valid path segment"
        }
        require(componentName.isNotBlank()) { "componentName must not be blank" }

        return withContext(ioDispatcher) {
            val previewDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
                previewSessionId,
            )
            val hashedName = iconKeyGenerator.getHashedName(componentName)
            val stagedFile = File(previewDirectory, hashedName)
            stagedFile.delete() || !stagedFile.exists()
        }
    }
}
