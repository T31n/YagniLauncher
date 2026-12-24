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
package com.eblan.launcher.domain.usecase.launcherapps

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.grid.ApplicationInfoGridItem
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.launcherapps.LauncherAppsActivityInfo
import com.eblan.launcher.domain.model.userdata.UserData
import com.eblan.launcher.domain.platform.AppWidgetManagerWrapper
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.IconPackManager
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.platform.PackageManagerWrapper
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanAppWidgetProviderInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanShortcutConfigRepository
import com.eblan.launcher.domain.repository.EblanShortcutInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemRepository
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.cacheIconPackFilesForComponents
import com.eblan.launcher.domain.usecase.util.isTopLevel
import com.eblan.launcher.domain.usecase.util.toGridItems
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Imports a newly installed package's activities, widgets, shortcuts, and launchable entries. */
class AddPackageUseCase @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val packageManagerWrapper: PackageManagerWrapper,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val appWidgetManagerWrapper: AppWidgetManagerWrapper,
    private val eblanAppWidgetProviderInfoRepository: EblanAppWidgetProviderInfoRepository,
    private val eblanShortcutInfoRepository: EblanShortcutInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val eblanShortcutConfigRepository: EblanShortcutConfigRepository,
    private val fileManager: FileManager,
    private val iconPackManager: IconPackManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val applicationInfoGridItemRepository: ApplicationInfoGridItemRepository,
    private val folderGridItemRepository: FolderGridItemRepository,
    private val gridRepository: GridRepository,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Loads package components, stores their metadata, and optionally adds activities to the home screen.
     *
     * @param serialNumber The user profile where the package is installed.
     * @param packageName The package to import.
     */
    suspend operator fun invoke(
        serialNumber: Long,
        packageName: String,
    ) {
        withContext(ioDispatcher) {
            val userData = userDataRepository.userDataFlow.first()
            val generalSettings = userData.generalSettings
            val iconsSettings = userData.iconsSettings

            val launcherAppsActivityInfos = launcherAppsWrapper.getActivityListWithCacheIcons(
                serialNumber = serialNumber,
                packageName = packageName,
                iconTint = iconsSettings.iconTint,
                colorSource = generalSettings.colorSource,
                customSeedColor = generalSettings.customSeedColor,
                iconShape = iconsSettings.iconShape,
                theme = generalSettings.theme,
                colorSchemeSettings = generalSettings.colorSchemeSettings,
            )

            eblanApplicationInfoRepository.upsertEblanApplicationInfos(
                launcherAppsActivityInfos.map { currentLauncherAppsActivityInfo ->
                    EblanApplicationInfo(
                        componentName = currentLauncherAppsActivityInfo.componentName,
                        serialNumber = currentLauncherAppsActivityInfo.serialNumber,
                        packageName = currentLauncherAppsActivityInfo.packageName,
                        icon = currentLauncherAppsActivityInfo.activityIcon,
                        label = currentLauncherAppsActivityInfo.activityLabel,
                        customIcon = null,
                        customLabel = null,
                        isHidden = false,
                        firstInstallTime = currentLauncherAppsActivityInfo.firstInstallTime,
                        lastUpdateTime = currentLauncherAppsActivityInfo.lastUpdateTime,
                        flags = currentLauncherAppsActivityInfo.flags,
                        folderIndex = -1,
                        folderId = null,
                    )
                },
            )

            addEblanAppWidgetProviderInfos(
                serialNumber = serialNumber,
                packageName = packageName,
            )

            addEblanShortcutInfos(
                serialNumber = serialNumber,
                packageName = packageName,
            )

            addEblanShortcutConfigs(
                serialNumber = serialNumber,
                packageName = packageName,
            )

            if (userData.homeSettings.addNewAppsToHomeScreen && launcherAppsActivityInfos.isNotEmpty()) {
                addNewApplicationsToHomeScreen(
                    launcherAppsActivityInfos = launcherAppsActivityInfos,
                    userData = userData,
                )
            }

            cacheIconPackFilesForComponents(
                iconPackPackageName = iconsSettings.iconPackPackageName,
                componentNames = launcherAppsActivityInfos.map { launcherAppsActivityInfo ->
                    launcherAppsActivityInfo.componentName
                },
                generalSettings = generalSettings,
                iconsSettings = iconsSettings,
                fileManager = fileManager,
                iconPackManager = iconPackManager,
                iconKeyGenerator = iconKeyGenerator,
                onProgress = {},
            )
        }
    }

    /** Places newly installed activities onto the home-screen grid atomically. */
    private suspend fun addNewApplicationsToHomeScreen(
        launcherAppsActivityInfos: List<LauncherAppsActivityInfo>,
        userData: UserData,
    ) {
        gridRepository.withTransaction {
            val homeGridItems = gridRepository.getGridItems().toGridItems()
                .filter { currentGridItem ->
                    currentGridItem.isTopLevel() && currentGridItem.associate == Associate.Grid
                }
                .toMutableList()
            val newApplicationInfoGridItems = mutableListOf<ApplicationInfoGridItem>()

            launcherAppsActivityInfos.forEach { currentLauncherAppsActivityInfo ->
                addNewApplicationToHomeScreen(
                    gridItems = homeGridItems,
                    serialNumber = currentLauncherAppsActivityInfo.serialNumber,
                    componentName = currentLauncherAppsActivityInfo.componentName,
                    packageName = currentLauncherAppsActivityInfo.packageName,
                    icon = currentLauncherAppsActivityInfo.activityIcon,
                    label = currentLauncherAppsActivityInfo.activityLabel,
                    homeSettings = userData.homeSettings,
                    folderSettings = userData.folderSettings,
                    applicationInfoGridItems = newApplicationInfoGridItems,
                    folderGridItemRepository = folderGridItemRepository,
                )
            }

            if (newApplicationInfoGridItems.isNotEmpty()) {
                applicationInfoGridItemRepository.insertApplicationInfoGridItems(
                    newApplicationInfoGridItems,
                )
            }
        }
    }

    /** Imports widget-provider metadata and caches the provider's associated icons. */
    private suspend fun addEblanAppWidgetProviderInfos(
        serialNumber: Long,
        packageName: String,
    ) {
        val eblanAppWidgetProviderInfos = appWidgetManagerWrapper.getInstalledProvidersForProfilesWithCacheIcons()
            .filter { currentAppWidgetManagerAppWidgetProviderInfo ->
                currentAppWidgetManagerAppWidgetProviderInfo.serialNumber == serialNumber &&
                    currentAppWidgetManagerAppWidgetProviderInfo.packageName == packageName
            }.map { currentAppWidgetManagerAppWidgetProviderInfo ->
                currentCoroutineContext().ensureActive()

                currentAppWidgetManagerAppWidgetProviderInfo.toEblanAppWidgetProviderInfo(
                    fileManager = fileManager,
                    launcherAppsWrapper = launcherAppsWrapper,
                    packageManagerWrapper = packageManagerWrapper,
                    iconKeyGenerator = iconKeyGenerator,
                )
            }

        eblanAppWidgetProviderInfoRepository.upsertEblanAppWidgetProviderInfos(eblanAppWidgetProviderInfos)
    }

    /** Imports launcher shortcuts for the specified package when shortcut data is available. */
    private suspend fun addEblanShortcutInfos(
        serialNumber: Long,
        packageName: String,
    ) {
        val eblanShortcutInfos =
            launcherAppsWrapper.getShortcutsByPackageNameWithCacheIcons(
                serialNumber = serialNumber,
                packageName = packageName,
            )?.map { currentLauncherAppsShortcutInfo ->
                currentLauncherAppsShortcutInfo.toEblanShortcutInfo()
            }

        if (eblanShortcutInfos != null) {
            eblanShortcutInfoRepository.upsertEblanShortcutInfos(eblanShortcutInfos)
        }
    }

    /** Imports shortcut-configuration activities and their cached icon metadata. */
    private suspend fun addEblanShortcutConfigs(
        serialNumber: Long,
        packageName: String,
    ) {
        val eblanShortcutConfigs = launcherAppsWrapper.getShortcutConfigActivityListWithCacheIcons(
            serialNumber = serialNumber,
            packageName = packageName,
        ).map { currentShortcutConfigActivityInfo ->
            currentCoroutineContext().ensureActive()

            currentShortcutConfigActivityInfo.toEblanShortcutConfig(
                fileManager = fileManager,
                launcherAppsWrapper = launcherAppsWrapper,
                packageManagerWrapper = packageManagerWrapper,
                iconKeyGenerator = iconKeyGenerator,
            )
        }

        eblanShortcutConfigRepository.upsertEblanShortcutConfigs(eblanShortcutConfigs)
    }
}
