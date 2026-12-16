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
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Deletes an AI icons set's cached directory first, then removes its Room entry and clears it if
 * active. Retains the Room entry and returns `false` when file cleanup fails so deletion can be
 * retried.
 */
class DeleteAiIconsUseCase @Inject constructor(
    private val aiIconsRepository: AiIconsRepository,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(name: String): Boolean = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() ||
            trimmedName == "." ||
            trimmedName == ".." ||
            trimmedName.contains('/') ||
            trimmedName.contains('\\')
        ) {
            return@withContext false
        }

        val aiIconsDirectory = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
            trimmedName,
        )
        val directoryCleanedUp = !aiIconsDirectory.exists() ||
            fileManager.deleteDirectory(aiIconsDirectory)
        if (!directoryCleanedUp) {
            return@withContext false
        }

        aiIconsRepository.deleteAiIconsByName(trimmedName)

        val iconsSettings = userDataRepository.userDataFlow.first().iconsSettings
        if (iconsSettings.aiIconsName == trimmedName) {
            userDataRepository.updateIconsSettings(
                iconsSettings.copy(aiIconsName = ""),
            )
        }

        true
    }
}
