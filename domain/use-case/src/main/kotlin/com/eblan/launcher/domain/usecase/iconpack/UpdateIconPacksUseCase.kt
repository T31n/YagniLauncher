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
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.IconPackManager
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.platform.PackageManagerWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import com.eblan.launcher.domain.usecase.util.cacheIconPackFilesForComponents
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Refreshes cached icons for an installed icon pack and stores its launcher-visible metadata. */
class UpdateIconPacksUseCase @Inject constructor(
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val iconPackManager: IconPackManager,
    private val fileManager: FileManager,
    private val eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val userDataRepository: UserDataRepository,
    private val iconKeyGenerator: IconKeyGenerator,
    private val packageManagerWrapper: PackageManagerWrapper,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Updates icon-pack files and metadata when the package is installed for the personal user.
     *
     * @param iconPackPackageName The package name of the icon pack to refresh.
     */
    suspend operator fun invoke(
        iconPackPackageName: String,
        onProgress: (Float) -> Unit = {},
    ) {
        withContext(ioDispatcher) {
            val userData = userDataRepository.userDataFlow.first()
            val generalSettings = userData.generalSettings
            val iconsSettings = userData.iconsSettings

            val eblanApplicationInfo =
                eblanApplicationInfoRepository.getEblanApplicationInfosByPackageName(
                    serialNumber = PERSONAL_USER_SERIAL_NUMBER,
                    packageName = iconPackPackageName,
                ).firstOrNull()

            if (eblanApplicationInfo != null) {
                cacheIconPackFilesForComponents(
                    iconPackPackageName = iconPackPackageName,
                    componentNames = launcherAppsWrapper.getFastActivityList().map { currentFastLauncherAppsActivityInfo ->
                        currentFastLauncherAppsActivityInfo.componentName
                    },
                    generalSettings = generalSettings,
                    iconsSettings = iconsSettings,
                    fileManager = fileManager,
                    iconPackManager = iconPackManager,
                    iconKeyGenerator = iconKeyGenerator,
                    onProgress = onProgress,
                )

                val iconFile = File(
                    fileManager.getFilesDirectory(FileManager.ICONS_DIR),
                    iconKeyGenerator.getActivityIconKey(
                        serialNumber = PERSONAL_USER_SERIAL_NUMBER,
                        componentName = eblanApplicationInfo.componentName,
                    ),
                )

                val icon = packageManagerWrapper.getApplicationIconCache(
                    packageName = iconPackPackageName,
                    file = iconFile,
                    serialNumber = PERSONAL_USER_SERIAL_NUMBER,
                )

                eblanIconPackInfoRepository.upsertEblanIconPackInfo(
                    EblanIconPackInfo(
                        packageName = eblanApplicationInfo.packageName,
                        icon = icon,
                        label = eblanApplicationInfo.label,
                    ),
                )

                onProgress(1f)
            }
        }
    }
}
