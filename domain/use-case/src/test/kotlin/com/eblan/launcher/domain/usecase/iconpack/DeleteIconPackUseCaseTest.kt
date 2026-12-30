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

import com.eblan.launcher.domain.model.getEblanAction
import com.eblan.launcher.domain.model.getGridItemSettings
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.ColorSchemeContrastPreset
import com.eblan.launcher.domain.model.userdata.ColorSchemePaletteStyle
import com.eblan.launcher.domain.model.userdata.ColorSchemeSettings
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.IconSource
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import com.eblan.launcher.domain.model.userdata.ScreenOrientation
import com.eblan.launcher.domain.model.userdata.SearchBarPosition
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.domain.model.userdata.UserData
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.FakeUserDataRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DeleteIconPackUseCaseTest {

    @TempDir
    lateinit var tempDir: File

    @Test
    fun `deletes entity, clears active iconPackPackageName, and removes cached directory`() = runTest {
        val eblanIconPackInfo = EblanIconPackInfo(
            packageName = "com.example.iconpack",
            icon = null,
            label = "Example Pack",
        )
        val otherEblanIconPackInfo = EblanIconPackInfo(
            packageName = "com.example.otherpack",
            icon = null,
            label = "Other Pack",
        )

        val eblanIconPackInfoRepository = FakeEblanIconPackInfoRepository(
            mutableListOf(eblanIconPackInfo, otherEblanIconPackInfo),
        )
        val userDataRepository = FakeUserDataRepository(
            defaultUserData(
                iconsSettings = IconsSettings(
                    iconPackPackageName = eblanIconPackInfo.packageName,
                    iconSource = IconSource.Default,
                    aiIconsName = "",
                    iconTint = false,
                    iconShape = IconShape.None,
                    aiIconsSettings = AiIconsSettings(
                        baseUrl = "",
                        model = "",
                        apiKey = "",
                        apiFormat = AiImageApiFormat.ChatCompletions,
                    ),
                ),
            ),
        )
        val fileManager = TestFileManager(tempDir, failDeleteDirectory = false)

        val iconPackDirectory = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            eblanIconPackInfo.packageName,
        ).apply { mkdirs() }
        File(iconPackDirectory, "icon_1").writeBytes(byteArrayOf(1, 2, 3))

        val otherIconPackDirectory = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            otherEblanIconPackInfo.packageName,
        ).apply { mkdirs() }
        File(otherIconPackDirectory, "icon_2").writeBytes(byteArrayOf(4, 5, 6))

        val deleteIconPackUseCase = DeleteIconPackUseCase(
            eblanIconPackInfoRepository = eblanIconPackInfoRepository,
            userDataRepository = userDataRepository,
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val deleted = deleteIconPackUseCase(eblanIconPackInfo)

        assertTrue(deleted)
        assertEquals(listOf(otherEblanIconPackInfo), eblanIconPackInfoRepository.getEblanIconPacks())
        assertEquals("", userDataRepository.userDataFlow.first().iconsSettings.iconPackPackageName)
        assertFalse(iconPackDirectory.exists())
        assertTrue(otherIconPackDirectory.exists())
    }

    @Test
    fun `preserves unrelated active iconPackPackageName when deleting inactive icon pack`() = runTest {
        val inactiveEblanIconPackInfo = EblanIconPackInfo(
            packageName = "com.example.inactive",
            icon = null,
            label = "Inactive Pack",
        )

        val eblanIconPackInfoRepository = FakeEblanIconPackInfoRepository(
            mutableListOf(inactiveEblanIconPackInfo),
        )
        val userDataRepository = FakeUserDataRepository(
            defaultUserData(
                iconsSettings = IconsSettings(
                    iconPackPackageName = "com.example.active",
                    iconSource = IconSource.Default,
                    aiIconsName = "",
                    iconTint = false,
                    iconShape = IconShape.None,
                    aiIconsSettings = AiIconsSettings(
                        baseUrl = "",
                        model = "",
                        apiKey = "",
                        apiFormat = AiImageApiFormat.ChatCompletions,
                    ),
                ),
            ),
        )
        val fileManager = TestFileManager(tempDir, failDeleteDirectory = false)
        val inactiveIconPackDirectory = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            inactiveEblanIconPackInfo.packageName,
        ).apply { mkdirs() }

        val deleteIconPackUseCase = DeleteIconPackUseCase(
            eblanIconPackInfoRepository = eblanIconPackInfoRepository,
            userDataRepository = userDataRepository,
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val deleted = deleteIconPackUseCase(inactiveEblanIconPackInfo)

        assertTrue(deleted)
        assertEquals(
            "com.example.active",
            userDataRepository.userDataFlow.first().iconsSettings.iconPackPackageName,
        )
        assertFalse(inactiveIconPackDirectory.exists())
    }

    @Test
    fun `retains room entry when directory deletion fails and succeeds when directory is already missing`() = runTest {
        val lockedIconPackInfo = EblanIconPackInfo(
            packageName = "com.example.locked",
            icon = null,
            label = "Locked Pack",
        )
        val missingDirIconPackInfo = EblanIconPackInfo(
            packageName = "com.example.missing",
            icon = null,
            label = "Missing Dir Pack",
        )

        val eblanIconPackInfoRepository = FakeEblanIconPackInfoRepository(
            mutableListOf(lockedIconPackInfo, missingDirIconPackInfo),
        )
        val userDataRepository = FakeUserDataRepository(
            defaultUserData(
                iconsSettings = IconsSettings(
                    iconPackPackageName = lockedIconPackInfo.packageName,
                    iconSource = IconSource.Default,
                    aiIconsName = "",
                    iconTint = false,
                    iconShape = IconShape.None,
                    aiIconsSettings = AiIconsSettings(
                        baseUrl = "",
                        model = "",
                        apiKey = "",
                        apiFormat = AiImageApiFormat.ChatCompletions,
                    ),
                ),
            ),
        )
        val fileManager = TestFileManager(tempDir, failDeleteDirectory = true)
        val lockedDirectory = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            lockedIconPackInfo.packageName,
        ).apply { mkdirs() }
        File(lockedDirectory, "icon_1").writeBytes(byteArrayOf(1, 2, 3))

        val deleteIconPackUseCase = DeleteIconPackUseCase(
            eblanIconPackInfoRepository = eblanIconPackInfoRepository,
            userDataRepository = userDataRepository,
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val lockedDeleted = deleteIconPackUseCase(lockedIconPackInfo)
        assertFalse(lockedDeleted)
        assertTrue(lockedDirectory.exists())
        assertEquals(
            listOf(lockedIconPackInfo, missingDirIconPackInfo),
            eblanIconPackInfoRepository.getEblanIconPacks(),
        )
        assertEquals(
            lockedIconPackInfo.packageName,
            userDataRepository.userDataFlow.first().iconsSettings.iconPackPackageName,
        )

        val missingDirDeleted = deleteIconPackUseCase(missingDirIconPackInfo)
        assertTrue(missingDirDeleted)
        assertEquals(
            listOf(lockedIconPackInfo),
            eblanIconPackInfoRepository.getEblanIconPacks(),
        )
    }

    @Test
    fun `enforces valid path segment precondition on packageName`() = runTest {
        val fileManager = TestFileManager(tempDir, failDeleteDirectory = false)
        val iconPacksRootDirectory = fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR)
        val existingDirectory = File(iconPacksRootDirectory, "com.example.pack").apply { mkdirs() }
        val deleteIconPackUseCase = DeleteIconPackUseCase(
            eblanIconPackInfoRepository = FakeEblanIconPackInfoRepository(mutableListOf()),
            userDataRepository = FakeUserDataRepository(
                defaultUserData(
                    iconsSettings = IconsSettings(
                        iconSource = IconSource.Default,
                        iconPackPackageName = "",
                        aiIconsName = "",
                        iconTint = false,
                        iconShape = IconShape.None,
                        aiIconsSettings = AiIconsSettings(
                            baseUrl = "",
                            model = "",
                            apiKey = "",
                            apiFormat = AiImageApiFormat.ChatCompletions,
                        ),
                    ),
                ),
            ),
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        for (invalidPackageName in listOf("", "   ", " com.example.pack ", ".", "..", "../escape", "a/b")) {
            try {
                deleteIconPackUseCase(
                    EblanIconPackInfo(
                        packageName = invalidPackageName,
                        icon = null,
                        label = "Invalid",
                    ),
                )
                fail<Unit>("Expected IllegalArgumentException for invalid packageName: '$invalidPackageName'")
            } catch (_: IllegalArgumentException) {
                // Expected precondition failure
            }
        }

        assertTrue(iconPacksRootDirectory.exists())
        assertTrue(existingDirectory.exists())
    }

    private fun defaultUserData(iconsSettings: IconsSettings): UserData {
        val gridItemSettings = getGridItemSettings()
        return UserData(
            homeSettings = HomeSettings(
                columns = 5,
                rows = 5,
                pageCount = 1,
                infiniteScroll = false,
                dockColumns = 5,
                dockRows = 1,
                initialPage = 0,
                wallpaperScroll = false,
                gridItemSettings = gridItemSettings,
                screenOrientation = ScreenOrientation.System,
                dockPageCount = 1,
                dockInfiniteScroll = false,
                dockInitialPage = 0,
                addNewAppsToHomeScreen = false,
                pageIndicatorType = PageIndicatorType.Dots,
                dockBackgroundColor = BackgroundColor.System,
                dockCustomBackgroundColor = 0,
                dockPadding = 0,
                dockTopStartCornerRadius = 0,
                dockTopEndCornerRadius = 0,
                dockBottomStartCornerRadius = 0,
                dockBottomEndCornerRadius = 0,
                addDockBottomPadding = false,
                pagerTransitionEffect = PagerTransitionEffect.None,
                showStatusBar = true,
                showNavigationBar = true,
                enableDock = true,
                dockGridItemSettings = gridItemSettings,
            ),
            appDrawerSettings = AppDrawerSettings(
                appDrawerColumns = 5,
                appDrawerRowsHeight = 100,
                gridItemSettings = gridItemSettings,
                backgroundColor = BackgroundColor.System,
                customBackgroundColor = 0,
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                excludeTaggedApps = false,
                showKeyboard = false,
                fuzzySearch = false,
                blurBehind = false,
                searchBarPosition = SearchBarPosition.Top,
                appDrawerSortBy = AppDrawerSortBy.Name,
                appDrawerSortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = true,
            ),
            gestureSettings = GestureSettings(
                doubleTap = getEblanAction(),
                swipeUp = getEblanAction(),
                swipeDown = getEblanAction(),
            ),
            generalSettings = GeneralSettings(
                theme = Theme.System,
                systemBarsTheme = Theme.System,
                colorSource = ColorSource.None,
                customSeedColor = 0,
                colorSchemeSettings = ColorSchemeSettings(
                    paletteStyle = ColorSchemePaletteStyle.TonalSpot,
                    contrastPreset = ColorSchemeContrastPreset.Standard,
                    amoledBlack = false,
                ),
            ),
            aiOrganizerSettings = AiOrganizerSettings(
                baseUrl = "",
                model = "",
                apiKey = "",
                customSystemPrompt = "",
            ),
            iconsSettings = iconsSettings,
            experimentalSettings = ExperimentalSettings(
                syncData = false,
                firstLaunch = false,
                lockMovement = false,
                animations = false,
                cleanCache = false,
                showAiFeatures = false,
            ),
            folderSettings = FolderSettings(
                folderCellWidth = 64,
                folderCellHeight = 96,
                maxFolderColumns = 5,
                maxFolderRows = 4,
                folderCornerRadius = 5,
                folderBackgroundColor = BackgroundColor.System,
                customFolderBackgroundColor = 0,
                folderBorderColor = BackgroundColor.System,
                customFolderBorderColor = 0,
                borderWidth = 0,
                folderPreviewStyle = FolderPreviewStyle.Grid,
                folderPreviewColumns = 2,
                folderPreviewRows = 2,
                folderPreviewItemCount = 3,
            ),
            searchSettings = SearchSettings(
                enableAppsAndShortcuts = true,
                enableShortcuts = true,
                maxAppResults = 10,
                quickLaunchOnEnter = true,
                enableWebSuggestions = false,
                webSearchProviderType = WebSearchProviderType.DuckDuckGo,
                customWebSearchName = "",
                customWebSearchUrl = "",
                customWebSuggestionsUrl = "",
                maxWebSuggestionResults = 5,
                webSuggestionTimeoutMillis = 1500,
                enablePeople = false,
                maxPeopleResults = 5,
                enableFiles = false,
                maxFileResults = 5,
                enableAndroidSettings = true,
                maxAndroidSettingsResults = 5,
                enableRecentApps = true,
                enableSearchHistory = true,
                maxSearchHistoryItems = 5,
            ),
        )
    }

    private class FakeEblanIconPackInfoRepository(
        initialEblanIconPackInfos: MutableList<EblanIconPackInfo>,
    ) : EblanIconPackInfoRepository {
        private val eblanIconPackInfosStateFlow = MutableStateFlow(initialEblanIconPackInfos.toList())

        override val eblanIconPacksFlow: Flow<List<EblanIconPackInfo>> = eblanIconPackInfosStateFlow

        override suspend fun getEblanIconPacks(): List<EblanIconPackInfo> = eblanIconPackInfosStateFlow.value

        override suspend fun getEblanIconPackByPackageName(packageName: String): EblanIconPackInfo? = eblanIconPackInfosStateFlow.value.firstOrNull { currentEblanIconPackInfo ->
            currentEblanIconPackInfo.packageName == packageName
        }

        override suspend fun upsertEblanIconPackInfo(eblanIconPackInfo: EblanIconPackInfo): Long {
            eblanIconPackInfosStateFlow.value = eblanIconPackInfosStateFlow.value
                .filterNot { currentEblanIconPackInfo ->
                    currentEblanIconPackInfo.packageName == eblanIconPackInfo.packageName
                } + eblanIconPackInfo
            return 1L
        }

        override suspend fun deleteEblanIconPackInfo(eblanIconPackInfo: EblanIconPackInfo) {
            eblanIconPackInfosStateFlow.value = eblanIconPackInfosStateFlow.value
                .filterNot { currentEblanIconPackInfo ->
                    currentEblanIconPackInfo.packageName == eblanIconPackInfo.packageName
                }
        }
    }

    private class TestFileManager(
        private val rootDirectory: File,
        private val failDeleteDirectory: Boolean = false,
    ) : FileManager {
        override suspend fun getFilesDirectory(name: String): File = File(rootDirectory, name).apply { if (!exists()) mkdirs() }

        override suspend fun updateAndGetFilePath(
            directory: File,
            name: String,
            byteArray: ByteArray,
        ): String {
            val file = File(directory, name)
            file.writeBytes(byteArray)
            return file.absolutePath
        }

        override suspend fun deleteDirectory(directory: File): Boolean = when {
            !directory.exists() -> true
            failDeleteDirectory -> false
            else -> directory.deleteRecursively()
        }
    }
}
