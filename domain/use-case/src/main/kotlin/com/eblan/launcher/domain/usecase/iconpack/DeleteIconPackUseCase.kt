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
package com.eblan.launcher.domain.usecase.iconpack

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Deletes an icon pack from Room, clears it if active, and removes its cached directory. */
class DeleteIconPackUseCase @Inject constructor(
    private val eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(eblanIconPackInfo: EblanIconPackInfo) = withContext(ioDispatcher) {
        eblanIconPackInfoRepository.deleteEblanIconPackInfo(eblanIconPackInfo)

        val iconsSettings = userDataRepository.userDataFlow.first().iconsSettings
        if (iconsSettings.iconPackPackageName == eblanIconPackInfo.packageName) {
            userDataRepository.updateIconsSettings(
                iconsSettings.copy(iconPackPackageName = ""),
            )
        }

        val iconPackDirectory = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            eblanIconPackInfo.packageName,
        )
        fileManager.deleteDirectory(iconPackDirectory)
    }
}
