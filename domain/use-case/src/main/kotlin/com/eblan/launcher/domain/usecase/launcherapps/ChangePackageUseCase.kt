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
import com.eblan.launcher.domain.model.shortcutconfig.EblanShortcutConfig
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.platform.AppWidgetManagerWrapper
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.platform.PackageManagerWrapper
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanAppWidgetProviderInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.EblanShortcutConfigRepository
import com.eblan.launcher.domain.repository.ShortcutConfigGridItemRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.repository.WidgetGridItemRepository
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Refreshes application, widget, shortcut, and shortcut-configuration data after a package change. */
class ChangePackageUseCase @Inject constructor(
    private val packageManagerWrapper: PackageManagerWrapper,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val applicationInfoGridItemRepository: ApplicationInfoGridItemRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val eblanAppWidgetProviderInfoRepository: EblanAppWidgetProviderInfoRepository,
    private val appWidgetManagerWrapper: AppWidgetManagerWrapper,
    private val shortcutConfigGridItemRepository: ShortcutConfigGridItemRepository,
    private val eblanShortcutConfigRepository: EblanShortcutConfigRepository,
    private val fileManager: FileManager,
    private val widgetGridItemRepository: WidgetGridItemRepository,
    private val iconKeyGenerator: IconKeyGenerator,
    private val userDataRepository: UserDataRepository,
    private val eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val updateIconPacksUseCase: UpdateIconPacksUseCase,
    private val changeShortcutsUseCase: ChangeShortcutsUseCase,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Refreshes the installed components associated with a package for the specified user profile.
     *
     * @param serialNumber The user profile where the package is installed.
     * @param packageName The package whose components changed.
     */
    suspend operator fun invoke(
        serialNumber: Long,
        packageName: String,
    ) {
        withContext(ioDispatcher) {
            val userData = userDataRepository.userDataFlow.first()
            val generalSettings = userData.generalSettings
            val iconsSettings = userData.iconsSettings

            syncPackageApplications(
                packageName = packageName,
                serialNumber = serialNumber,
                generalSettings = generalSettings,
                iconsSettings = iconsSettings,
            )

            syncPackageWidgetProviders(
                serialNumber = serialNumber,
                packageName = packageName,
            )

            changeShortcutsUseCase(
                serialNumber = serialNumber,
                packageName = packageName,
            )

            if (serialNumber == PERSONAL_USER_SERIAL_NUMBER &&
                (
                    iconsSettings.iconPackPackageName == packageName ||
                        eblanIconPackInfoRepository.getEblanIconPackByPackageName(packageName) != null
                    )
            ) {
                updateIconPacksUseCase(
                    iconPackPackageName = packageName,
                    onProgress = {},
                )
            }
        }
    }

    /** Reconciles application activities and shortcut-configuration records with the package manager. */
    private suspend fun syncPackageApplications(
        packageName: String,
        serialNumber: Long,
        generalSettings: GeneralSettings,
        iconsSettings: IconsSettings,
    ) {
        val launcherAppsActivityInfosByPackageName = launcherAppsWrapper.getActivityListWithCacheIcons(
            serialNumber = serialNumber,
            packageName = packageName,
            iconTint = iconsSettings.iconTint,
            colorSource = generalSettings.colorSource,
            customSeedColor = generalSettings.customSeedColor,
            iconShape = iconsSettings.iconShape,
            theme = generalSettings.theme,
            colorSchemeSettings = generalSettings.colorSchemeSettings,
        )

        val newEblanShortcutConfigs = mutableListOf<EblanShortcutConfig>()

        val oldSyncEblanApplicationInfosByPackageName =
            eblanApplicationInfoRepository.getEblanApplicationInfosByPackageName(
                serialNumber = serialNumber,
                packageName = packageName,
            ).map { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.toSyncEblanApplicationInfo()
            }

        val newSyncEblanApplicationInfosByPackageName = buildList {
            launcherAppsActivityInfosByPackageName.forEach { launcherAppsActivityInfo ->
                currentCoroutineContext().ensureActive()

                newEblanShortcutConfigs.addAll(
                    launcherAppsWrapper.getShortcutConfigActivityListWithCacheIcons(
                        serialNumber = launcherAppsActivityInfo.serialNumber,
                        packageName = launcherAppsActivityInfo.packageName,
                    ).map { currentShortcutConfigActivityInfo ->
                        currentCoroutineContext().ensureActive()

                        currentShortcutConfigActivityInfo.toEblanShortcutConfig(
                            fileManager = fileManager,
                            launcherAppsWrapper = launcherAppsWrapper,
                            packageManagerWrapper = packageManagerWrapper,
                            iconKeyGenerator = iconKeyGenerator,
                        )
                    },
                )

                add(launcherAppsActivityInfo.toSyncEblanApplicationInfo())
            }
        }

        val oldDeleteEblanApplicationInfos = oldSyncEblanApplicationInfosByPackageName
            .differenceByIdentity(newSyncEblanApplicationInfosByPackageName) { currentSyncEblanApplicationInfo ->
                ComponentKey(
                    serialNumber = currentSyncEblanApplicationInfo.serialNumber,
                    componentName = currentSyncEblanApplicationInfo.componentName,
                )
            }
            .map { currentSyncEblanApplicationInfo ->
                currentSyncEblanApplicationInfo.toDeleteEblanApplicationInfo()
            }

        eblanApplicationInfoRepository.upsertSyncEblanApplicationInfos(newSyncEblanApplicationInfosByPackageName)

        eblanApplicationInfoRepository.deleteSyncEblanApplicationInfos(oldDeleteEblanApplicationInfos)

        updateApplicationInfoGridItems(
            eblanApplicationInfos = eblanApplicationInfoRepository.getEblanApplicationInfos(),
            applicationInfoGridItemRepository = applicationInfoGridItemRepository,
        )

        syncPackageShortcutConfigs(
            serialNumber = serialNumber,
            packageName = packageName,
            newEblanShortcutConfigs = newEblanShortcutConfigs,
        )
    }

    /** Reconciles widget-provider metadata and updates or removes related grid-item data. */
    private suspend fun syncPackageWidgetProviders(
        serialNumber: Long,
        packageName: String,
    ) {
        if (!packageManagerWrapper.hasSystemFeatureAppWidgets) return

        val appWidgetManagerAppWidgetProviderInfosByPackageName =
            appWidgetManagerWrapper.getInstalledProvidersForProfilesWithCacheIcons()
                .filter { currentAppWidgetManagerAppWidgetProviderInfo ->
                    currentAppWidgetManagerAppWidgetProviderInfo.serialNumber == serialNumber &&
                        currentAppWidgetManagerAppWidgetProviderInfo.packageName == packageName
                }

        val oldEblanAppWidgetProviderInfosByPackageName =
            eblanAppWidgetProviderInfoRepository.getEblanAppWidgetProviderInfos()
                .filter { currentEblanAppWidgetProviderInfo ->
                    currentEblanAppWidgetProviderInfo.serialNumber == serialNumber &&
                        currentEblanAppWidgetProviderInfo.packageName == packageName
                }

        val newEblanAppWidgetProviderInfosByPackageName =
            appWidgetManagerAppWidgetProviderInfosByPackageName.map { currentAppWidgetManagerAppWidgetProviderInfo ->
                currentCoroutineContext().ensureActive()

                currentAppWidgetManagerAppWidgetProviderInfo.toEblanAppWidgetProviderInfo(
                    fileManager = fileManager,
                    launcherAppsWrapper = launcherAppsWrapper,
                    packageManagerWrapper = packageManagerWrapper,
                    iconKeyGenerator = iconKeyGenerator,
                )
            }

        val deleteEblanAppWidgetProviderInfos =
            oldEblanAppWidgetProviderInfosByPackageName
                .differenceByIdentity(newEblanAppWidgetProviderInfosByPackageName) { currentEblanAppWidgetProviderInfo ->
                    ComponentKey(
                        serialNumber = currentEblanAppWidgetProviderInfo.serialNumber,
                        componentName = currentEblanAppWidgetProviderInfo.componentName,
                    )
                }

        eblanAppWidgetProviderInfoRepository.deleteEblanAppWidgetProviderInfos(deleteEblanAppWidgetProviderInfos)

        eblanAppWidgetProviderInfoRepository.upsertEblanAppWidgetProviderInfos(newEblanAppWidgetProviderInfosByPackageName)

        updateWidgetGridItems(
            eblanAppWidgetProviderInfos = eblanAppWidgetProviderInfoRepository.getEblanAppWidgetProviderInfos(),
            fileManager = fileManager,
            launcherAppsWrapper = launcherAppsWrapper,
            packageManagerWrapper = packageManagerWrapper,
            widgetGridItemRepository = widgetGridItemRepository,
            iconKeyGenerator = iconKeyGenerator,
        )
    }

    /** Reconciles shortcut-configuration activities and their grid-item data for this package. */
    private suspend fun syncPackageShortcutConfigs(
        serialNumber: Long,
        packageName: String,
        newEblanShortcutConfigs: List<EblanShortcutConfig>,
    ) {
        val oldEblanShortcutConfigsByPackageName =
            eblanShortcutConfigRepository.getEblanShortcutConfigsByPackageName(
                serialNumber = serialNumber,
                packageName = packageName,
            )

        val deleteEblanShortcutConfigs = oldEblanShortcutConfigsByPackageName
            .differenceByIdentity(newEblanShortcutConfigs) { currentEblanShortcutConfig ->
                ComponentKey(
                    serialNumber = currentEblanShortcutConfig.serialNumber,
                    componentName = currentEblanShortcutConfig.componentName,
                )
            }

        eblanShortcutConfigRepository.upsertEblanShortcutConfigs(newEblanShortcutConfigs)

        eblanShortcutConfigRepository.deleteEblanShortcutConfigs(deleteEblanShortcutConfigs)

        updateShortcutConfigGridItems(
            eblanShortcutConfigs = eblanShortcutConfigRepository.getEblanShortcutConfigs(),
            shortcutConfigGridItemRepository = shortcutConfigGridItemRepository,
            fileManager = fileManager,
            launcherAppsWrapper = launcherAppsWrapper,
            packageManagerWrapper = packageManagerWrapper,
            iconKeyGenerator = iconKeyGenerator,
        )
    }
}
