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
import com.eblan.launcher.domain.model.application.SyncEblanApplicationInfo
import com.eblan.launcher.domain.model.grid.ApplicationInfoGridItem
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.shortcutconfig.EblanShortcutConfig
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.model.userdata.UserData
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
import com.eblan.launcher.domain.repository.EblanShortcutInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemRepository
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.repository.ShortcutConfigGridItemRepository
import com.eblan.launcher.domain.repository.ShortcutInfoGridItemRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.repository.WidgetGridItemRepository
import com.eblan.launcher.domain.usecase.cache.CleanUpCacheUseCase
import com.eblan.launcher.domain.usecase.folder.CleanupFolderEblanApplicationInfosUseCase
import com.eblan.launcher.domain.usecase.folder.CleanupFolderGridItemsUseCase
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import com.eblan.launcher.domain.usecase.util.emptyEblanAction
import com.eblan.launcher.domain.usecase.util.isTopLevel
import com.eblan.launcher.domain.usecase.util.toGridItems
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import kotlin.uuid.Uuid

/** Reconciles persisted application, widget, shortcut, and icon-pack data with installed packages. */
class SyncDataUseCase @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val fileManager: FileManager,
    private val eblanAppWidgetProviderInfoRepository: EblanAppWidgetProviderInfoRepository,
    private val appWidgetManagerWrapper: AppWidgetManagerWrapper,
    private val packageManagerWrapper: PackageManagerWrapper,
    private val eblanShortcutInfoRepository: EblanShortcutInfoRepository,
    private val applicationInfoGridItemRepository: ApplicationInfoGridItemRepository,
    private val widgetGridItemRepository: WidgetGridItemRepository,
    private val shortcutInfoGridItemRepository: ShortcutInfoGridItemRepository,
    private val eblanShortcutConfigRepository: EblanShortcutConfigRepository,
    private val shortcutConfigGridItemRepository: ShortcutConfigGridItemRepository,
    private val iconKeyGenerator: IconKeyGenerator,
    private val folderGridItemRepository: FolderGridItemRepository,
    private val gridRepository: GridRepository,
    private val updateIconPacksUseCase: UpdateIconPacksUseCase,
    private val eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val cleanupFolderGridItemsUseCase: CleanupFolderGridItemsUseCase,
    private val cleanupFolderEblanApplicationInfosUseCase: CleanupFolderEblanApplicationInfosUseCase,
    private val cleanUpCacheUseCase: CleanUpCacheUseCase,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /** Refreshes launcher data and icon-pack caches using the current user settings. */
    suspend operator fun invoke() {
        withContext(ioDispatcher) {
            val userData = userDataRepository.userDataFlow.first()

            syncApplicationsAndShortcutConfigs(userData = userData)

            syncWidgetProviders()

            syncLauncherShortcuts()

            syncIconPacks(iconsSettings = userData.iconsSettings)

            cleanupFolderGridItemsUseCase()

            if (userData.experimentalSettings.cleanCache) {
                cleanUpCacheUseCase()
            }
        }
    }

    /** Reconciles stored icon-pack entries with installed packages and refreshes active caches. */
    private suspend fun syncIconPacks(iconsSettings: IconsSettings) {
        val personalEblanApplicationInfosByPackageName =
            eblanApplicationInfoRepository.getEblanApplicationInfos()
                .filter { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.serialNumber == PERSONAL_USER_SERIAL_NUMBER
                }
                .associateBy { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.packageName
                }

        eblanIconPackInfoRepository.getEblanIconPacks().forEach { currentEblanIconPackInfo ->
            currentCoroutineContext().ensureActive()

            val eblanApplicationInfo =
                personalEblanApplicationInfosByPackageName[currentEblanIconPackInfo.packageName]

            if (eblanApplicationInfo == null) {
                eblanIconPackInfoRepository.deleteEblanIconPackInfo(currentEblanIconPackInfo)

                val iconPackDirectory = File(
                    fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
                    currentEblanIconPackInfo.packageName,
                )
                fileManager.deleteDirectory(iconPackDirectory)
            } else if (currentEblanIconPackInfo.packageName != iconsSettings.iconPackPackageName) {
                val iconFile = File(
                    fileManager.getFilesDirectory(FileManager.ICONS_DIR),
                    iconKeyGenerator.getActivityIconKey(
                        serialNumber = PERSONAL_USER_SERIAL_NUMBER,
                        componentName = eblanApplicationInfo.componentName,
                    ),
                )

                val icon = packageManagerWrapper.getApplicationIconCache(
                    packageName = eblanApplicationInfo.packageName,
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
            }
        }

        val activeIconPackPackageName = iconsSettings.iconPackPackageName

        if (activeIconPackPackageName.isNotEmpty() &&
            activeIconPackPackageName !in personalEblanApplicationInfosByPackageName
        ) {
            userDataRepository.updateIconsSettings(
                iconsSettings.copy(iconPackPackageName = ""),
            )
        } else {
            updateIconPacksUseCase(
                iconPackPackageName = activeIconPackPackageName,
                onProgress = {},
            )
        }
    }

    /** Synchronizes installed applications and their related shortcut-configuration records. */
    private suspend fun syncApplicationsAndShortcutConfigs(userData: UserData) {
        val generalSettings = userData.generalSettings
        val iconsSettings = userData.iconsSettings
        val newEblanShortcutConfigs = mutableSetOf<EblanShortcutConfig>()
        val newApplicationInfoGridItems = mutableListOf<ApplicationInfoGridItem>()

        val oldSyncEblanApplicationInfos =
            eblanApplicationInfoRepository.getEblanApplicationInfos().map { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.toSyncEblanApplicationInfo()
            }

        val newSyncEblanApplicationInfos = buildList {
            launcherAppsWrapper.getActivityListWithCacheIcons(
                iconTint = iconsSettings.iconTint,
                colorSource = generalSettings.colorSource,
                customSeedColor = generalSettings.customSeedColor,
                iconShape = iconsSettings.iconShape,
                theme = generalSettings.theme,
                colorSchemeSettings = generalSettings.colorSchemeSettings,
            )
                .forEach { launcherAppsActivityInfo ->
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

        addNewApplicationsToHomeScreen(
            userData = userData,
            newSyncEblanApplicationInfos = newSyncEblanApplicationInfos,
            oldSyncEblanApplicationInfos = oldSyncEblanApplicationInfos,
            applicationInfoGridItems = newApplicationInfoGridItems,
        )

        val oldDeleteEblanApplicationInfos = oldSyncEblanApplicationInfos
            .differenceByIdentity(newSyncEblanApplicationInfos) { currentSyncEblanApplicationInfo ->
                ComponentKey(
                    serialNumber = currentSyncEblanApplicationInfo.serialNumber,
                    componentName = currentSyncEblanApplicationInfo.componentName,
                )
            }
            .map { currentSyncEblanApplicationInfo ->
                currentSyncEblanApplicationInfo.toDeleteEblanApplicationInfo()
            }

        eblanApplicationInfoRepository.deleteSyncEblanApplicationInfos(oldDeleteEblanApplicationInfos)

        eblanApplicationInfoRepository.upsertSyncEblanApplicationInfos(newSyncEblanApplicationInfos)

        cleanupFolderEblanApplicationInfosUseCase()

        syncShortcutConfigs(newEblanShortcutConfigs)

        val updatedEblanApplicationInfos = eblanApplicationInfoRepository.getEblanApplicationInfos()

        updateApplicationInfoGridItems(
            eblanApplicationInfos = updatedEblanApplicationInfos,
            applicationInfoGridItemRepository = applicationInfoGridItemRepository,
        )

        seedInitialHomeAndDockItems(
            eblanApplicationInfos = updatedEblanApplicationInfos,
            experimentalSettings = userData.experimentalSettings,
            homeSettings = userData.homeSettings,
        )

        applicationInfoGridItemRepository.insertApplicationInfoGridItems(newApplicationInfoGridItems)
    }

    /** Adds newly installed non-system applications to the home screen when configured to do so. */
    private suspend fun addNewApplicationsToHomeScreen(
        userData: UserData,
        newSyncEblanApplicationInfos: List<SyncEblanApplicationInfo>,
        oldSyncEblanApplicationInfos: List<SyncEblanApplicationInfo>,
        applicationInfoGridItems: MutableList<ApplicationInfoGridItem>,
    ) {
        if (!userData.homeSettings.addNewAppsToHomeScreen ||
            userData.experimentalSettings.firstLaunch ||
            oldSyncEblanApplicationInfos.isEmpty()
        ) {
            return
        }

        val gridItems = gridRepository.getGridItems().toGridItems()
            .filter { currentGridItem ->
                currentGridItem.isTopLevel() && currentGridItem.associate == Associate.Grid
            }
            .toMutableList()

        val oldNonSystemSyncEblanApplicationInfos =
            oldSyncEblanApplicationInfos.filterNot { currentSyncEblanApplicationInfo ->
                currentCoroutineContext().ensureActive()

                packageManagerWrapper.isSystem(currentSyncEblanApplicationInfo.flags)
            }

        val newNonSystemSyncEblanApplicationInfos =
            newSyncEblanApplicationInfos.filterNot { currentSyncEblanApplicationInfo ->
                currentCoroutineContext().ensureActive()

                packageManagerWrapper.isSystem(currentSyncEblanApplicationInfo.flags)
            }

        val newAddNewEblanApplicationInfos = newNonSystemSyncEblanApplicationInfos
            .differenceByIdentity(oldNonSystemSyncEblanApplicationInfos) { currentSyncEblanApplicationInfo ->
                ComponentKey(
                    serialNumber = currentSyncEblanApplicationInfo.serialNumber,
                    componentName = currentSyncEblanApplicationInfo.componentName,
                )
            }
            .map { currentSyncEblanApplicationInfo ->
                currentSyncEblanApplicationInfo.asAddNewEblanApplicationInfo()
            }

        newAddNewEblanApplicationInfos.forEach { currentAddNewEblanApplicationInfo ->
            currentCoroutineContext().ensureActive()

            addNewApplicationToHomeScreen(
                gridItems = gridItems,
                serialNumber = currentAddNewEblanApplicationInfo.serialNumber,
                componentName = currentAddNewEblanApplicationInfo.componentName,
                packageName = currentAddNewEblanApplicationInfo.packageName,
                icon = currentAddNewEblanApplicationInfo.icon,
                label = currentAddNewEblanApplicationInfo.label,
                homeSettings = userData.homeSettings,
                folderSettings = userData.folderSettings,
                applicationInfoGridItems = applicationInfoGridItems,
                folderGridItemRepository = folderGridItemRepository,
            )
        }
    }

    /** Synchronizes installed widget providers and updates their persisted grid-item metadata. */
    private suspend fun syncWidgetProviders() {
        if (!packageManagerWrapper.hasSystemFeatureAppWidgets) return

        val appWidgetManagerAppWidgetProviderInfos =
            appWidgetManagerWrapper.getInstalledProvidersForProfilesWithCacheIcons()

        val oldEblanAppWidgetProviderInfos =
            eblanAppWidgetProviderInfoRepository.getEblanAppWidgetProviderInfos()

        val newEblanAppWidgetProviderInfos =
            appWidgetManagerAppWidgetProviderInfos.map { currentAppWidgetManagerAppWidgetProviderInfo ->
                currentAppWidgetManagerAppWidgetProviderInfo.toEblanAppWidgetProviderInfo(
                    fileManager = fileManager,
                    launcherAppsWrapper = launcherAppsWrapper,
                    packageManagerWrapper = packageManagerWrapper,
                    iconKeyGenerator = iconKeyGenerator,
                )
            }

        val deleteEblanAppWidgetProviderInfos =
            oldEblanAppWidgetProviderInfos
                .differenceByIdentity(newEblanAppWidgetProviderInfos) { currentEblanAppWidgetProviderInfo ->
                    ComponentKey(
                        serialNumber = currentEblanAppWidgetProviderInfo.serialNumber,
                        componentName = currentEblanAppWidgetProviderInfo.componentName,
                    )
                }

        eblanAppWidgetProviderInfoRepository.deleteEblanAppWidgetProviderInfos(deleteEblanAppWidgetProviderInfos)

        eblanAppWidgetProviderInfoRepository.upsertEblanAppWidgetProviderInfos(newEblanAppWidgetProviderInfos)

        updateWidgetGridItems(
            eblanAppWidgetProviderInfos = eblanAppWidgetProviderInfoRepository.getEblanAppWidgetProviderInfos(),
            fileManager = fileManager,
            launcherAppsWrapper = launcherAppsWrapper,
            packageManagerWrapper = packageManagerWrapper,
            widgetGridItemRepository = widgetGridItemRepository,
            iconKeyGenerator = iconKeyGenerator,
        )
    }

    /** Synchronizes launcher shortcuts when shortcut-host permission is available. */
    private suspend fun syncLauncherShortcuts() {
        if (!launcherAppsWrapper.hasShortcutHostPermission) return

        val launcherAppsShortcutInfos =
            launcherAppsWrapper.getShortcutsWithCacheIcons(null) ?: return

        val oldEblanShortcutInfos = eblanShortcutInfoRepository.getEblanShortcutInfos()

        val newEblanShortcutInfos = launcherAppsShortcutInfos.map { currentLauncherAppsShortcutInfo ->
            currentLauncherAppsShortcutInfo.toEblanShortcutInfo()
        }

        val deleteEblanShortcutInfos = oldEblanShortcutInfos
            .differenceByIdentity(newEblanShortcutInfos) { currentEblanShortcutInfo ->
                ShortcutKey(
                    serialNumber = currentEblanShortcutInfo.serialNumber,
                    packageName = currentEblanShortcutInfo.packageName,
                    shortcutId = currentEblanShortcutInfo.shortcutId,
                )
            }

        eblanShortcutInfoRepository.deleteEblanShortcutInfos(deleteEblanShortcutInfos)

        eblanShortcutInfoRepository.upsertEblanShortcutInfos(newEblanShortcutInfos)

        updateShortcutInfoGridItems(
            eblanShortcutInfos = eblanShortcutInfoRepository.getEblanShortcutInfos(),
            shortcutInfoGridItemRepository = shortcutInfoGridItemRepository,
            fileManager = fileManager,
            launcherAppsWrapper = launcherAppsWrapper,
            packageManagerWrapper = packageManagerWrapper,
            iconKeyGenerator = iconKeyGenerator,
        )
    }

    /** Reconciles shortcut-configuration records and the grid items that reference them. */
    private suspend fun syncShortcutConfigs(
        newEblanShortcutConfigs: Set<EblanShortcutConfig>,
    ) {
        val oldEblanShortcutConfigs = eblanShortcutConfigRepository.getEblanShortcutConfigs()

        if (oldEblanShortcutConfigs.toSet() == newEblanShortcutConfigs) return

        val deleteEblanShortcutConfigs = oldEblanShortcutConfigs
            .differenceByIdentity(newEblanShortcutConfigs) { currentEblanShortcutConfig ->
                ComponentKey(
                    serialNumber = currentEblanShortcutConfig.serialNumber,
                    componentName = currentEblanShortcutConfig.componentName,
                )
            }

        eblanShortcutConfigRepository.deleteEblanShortcutConfigs(deleteEblanShortcutConfigs)

        eblanShortcutConfigRepository.upsertEblanShortcutConfigs(newEblanShortcutConfigs.toList())

        updateShortcutConfigGridItems(
            eblanShortcutConfigs = eblanShortcutConfigRepository.getEblanShortcutConfigs(),
            shortcutConfigGridItemRepository = shortcutConfigGridItemRepository,
            fileManager = fileManager,
            launcherAppsWrapper = launcherAppsWrapper,
            packageManagerWrapper = packageManagerWrapper,
            iconKeyGenerator = iconKeyGenerator,
        )
    }

    /** Seeds the home grid and dock with system applications during the first launch only. */
    private suspend fun seedInitialHomeAndDockItems(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        experimentalSettings: ExperimentalSettings,
        homeSettings: HomeSettings,
    ) {
        if (!experimentalSettings.firstLaunch) return

        val gridItems = gridRepository.getGridItems().toGridItems()
            .filter { currentGridItem ->
                currentGridItem.isTopLevel() && currentGridItem.associate == Associate.Grid
            }

        if (gridItems.isNotEmpty()) {
            userDataRepository.updateExperimentalSettings(
                experimentalSettings.copy(firstLaunch = false),
            )

            return
        }

        val systemEblanApplicationInfos = eblanApplicationInfos.filter { currentEblanApplicationInfo ->
            currentCoroutineContext().ensureActive()

            packageManagerWrapper.isSystem(currentEblanApplicationInfo.flags)
        }

        val initialApplicationInfoGridItems = buildList {
            systemEblanApplicationInfos.take(homeSettings.columns)
                .forEachIndexed { index, eblanApplicationInfo ->
                    add(
                        buildInitialApplicationInfoGridItem(
                            index = index,
                            eblanApplicationInfo = eblanApplicationInfo,
                            columns = homeSettings.columns,
                            associate = Associate.Grid,
                            homeSettings = homeSettings,
                        ),
                    )
                }

            systemEblanApplicationInfos.drop(homeSettings.columns)
                .take(homeSettings.dockColumns)
                .forEachIndexed { index, eblanApplicationInfo ->
                    add(
                        buildInitialApplicationInfoGridItem(
                            index = index,
                            eblanApplicationInfo = eblanApplicationInfo,
                            columns = homeSettings.dockColumns,
                            associate = Associate.Dock,
                            homeSettings = homeSettings,
                        ),
                    )
                }
        }

        applicationInfoGridItemRepository.insertApplicationInfoGridItems(initialApplicationInfoGridItems)

        userDataRepository.updateExperimentalSettings(
            experimentalSettings.copy(
                firstLaunch = false,
            ),
        )
    }

    /** Creates a default grid record for one application at the specified grid position. */
    private fun buildInitialApplicationInfoGridItem(
        index: Int,
        eblanApplicationInfo: EblanApplicationInfo,
        columns: Int,
        associate: Associate,
        homeSettings: HomeSettings,
    ): ApplicationInfoGridItem {
        val emptyEblanAction = emptyEblanAction()

        return ApplicationInfoGridItem(
            id = Uuid.random().toHexString(),
            page = 0,
            startColumn = index % columns,
            startRow = index / columns,
            columnSpan = 1,
            rowSpan = 1,
            associate = associate,
            componentName = eblanApplicationInfo.componentName,
            packageName = eblanApplicationInfo.packageName,
            icon = eblanApplicationInfo.icon,
            label = eblanApplicationInfo.label,
            override = false,
            serialNumber = eblanApplicationInfo.serialNumber,
            customIcon = null,
            customLabel = null,
            gridItemSettings = when (associate) {
                Associate.Dock -> homeSettings.dockGridItemSettings
                Associate.Grid -> homeSettings.gridItemSettings
            },
            doubleTap = emptyEblanAction,
            swipeUp = emptyEblanAction,
            swipeDown = emptyEblanAction,
            index = -1,
            folderId = null,
        )
    }
}
