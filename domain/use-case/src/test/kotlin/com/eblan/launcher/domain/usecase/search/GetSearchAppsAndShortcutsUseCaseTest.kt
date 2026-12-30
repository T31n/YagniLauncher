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
package com.eblan.launcher.domain.usecase.search

import com.eblan.launcher.domain.model.application.DeleteEblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.SyncEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoWrapper
import com.eblan.launcher.domain.model.getEblanAction
import com.eblan.launcher.domain.model.getGridItemSettings
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.launcherapps.FastLauncherAppsActivityInfo
import com.eblan.launcher.domain.model.launcherapps.FastLauncherAppsShortcutInfo
import com.eblan.launcher.domain.model.launcherapps.LauncherAppsActivityInfo
import com.eblan.launcher.domain.model.launcherapps.LauncherAppsShortcutInfo
import com.eblan.launcher.domain.model.launcherapps.ShortcutConfigActivityInfo
import com.eblan.launcher.domain.model.launcherapps.ShortcutQuery
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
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
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanShortcutInfoRepository
import com.eblan.launcher.domain.repository.FakeUserDataRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.usecase.application.GetEblanShortcutInfosUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

class GetSearchAppsAndShortcutsUseCaseTest {
    private val dispatcher = StandardTestDispatcher()

    @Test
    fun `returns empty results when query is blank`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "a", serialNumber = 0L, label = "Alpha", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "b", serialNumber = 1L, label = "Beta", customLabel = null, isHidden = false, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = false)),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        assertEquals(
            emptyMap<EblanUser, List<EblanApplicationInfo>>(),
            useCase(flowOf("")).first().getEblanApplicationInfosByLabel.eblanApplicationInfos,
        )
        assertEquals(
            emptyMap<EblanUser, List<EblanApplicationInfo>>(),
            useCase(flowOf("   ")).first().getEblanApplicationInfosByLabel.eblanApplicationInfos,
        )
    }

    @Test
    fun `consolidates matching apps across active profiles including apps in folders while omitting hidden and quiet profiles`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "p1", serialNumber = 0L, label = "Calendar", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "p2", serialNumber = 0L, label = "Calculator", customLabel = null, isHidden = false, folderId = "folder-1"),
            createApp(componentName = "p3", serialNumber = 0L, label = "Call Hidden", customLabel = null, isHidden = true, folderId = null),
            createApp(componentName = "w1", serialNumber = 1L, label = "Work Calendar", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "priv1", serialNumber = 2L, label = "Private Calendar", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "wPaused", serialNumber = 3L, label = "Paused Calendar", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "privLocked", serialNumber = 4L, label = "Locked Calendar", customLabel = null, isHidden = false, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = false)),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val result = useCase(flowOf("cal")).first().getEblanApplicationInfosByLabel

        assertEquals(
            listOf(PERSONAL_USER, WORK_USER, PRIVATE_USER),
            result.eblanApplicationInfos.keys.toList(),
        )
        assertEquals(
            mapOf(
                PERSONAL_USER to listOf("Calculator", "Calendar"),
                WORK_USER to listOf("Work Calendar"),
                PRIVATE_USER to listOf("Private Calendar"),
            ),
            result.eblanApplicationInfos.mapValues { (_, profileApps) ->
                profileApps.map { it.label }
            },
        )
    }

    @Test
    fun `keeps exact matches before fuzzy matches`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "a", serialNumber = 0L, label = "Call", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "b", serialNumber = 0L, label = "Calculator", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "c", serialNumber = 0L, label = "Akl", customLabel = null, isHidden = false, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = true)),
            jaroWinklerSimilarityWrapper = object : JaroWinklerSimilarityWrapper {
                override suspend fun apply(left: CharSequence, right: CharSequence): Double = if (left.toString() == "cal" && right.toString() == "akl") 0.9 else 0.0
            },
        )

        val result = useCase(flowOf("cal")).first().getEblanApplicationInfosByLabel

        assertEquals(
            listOf("Calculator", "Call", "Akl"),
            result.eblanApplicationInfos.values.flatten().map { it.label },
        )
    }

    @Test
    fun `plain query matches labels with special characters while special-character query stays apostrophe sensitive`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "a", serialNumber = 0L, label = "c't Magazin", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "b", serialNumber = 0L, label = "ct Magazin", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "c", serialNumber = 0L, label = "Calculator", customLabel = null, isHidden = false, folderId = null),
        )
        val userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = false))
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val plainNonFuzzy = useCase(flowOf("ct")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("c't Magazin", "ct Magazin"),
            plainNonFuzzy.eblanApplicationInfos.values.flatten().map { it.label },
        )

        val apostropheNonFuzzy = useCase(flowOf("c't")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("c't Magazin"),
            apostropheNonFuzzy.eblanApplicationInfos.values.flatten().map { it.label },
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                fuzzySearch = true,
            ),
        )

        val plainFuzzy = useCase(flowOf("ct")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("c't Magazin", "ct Magazin"),
            plainFuzzy.eblanApplicationInfos.values.flatten().map { it.label },
        )

        val apostropheFuzzy = useCase(flowOf("c't")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("c't Magazin"),
            apostropheFuzzy.eblanApplicationInfos.values.flatten().map { it.label },
        )
    }

    @Test
    fun `non-fuzzy search matches canonically equivalent Unicode forms while preserving accents`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "nfc", serialNumber = 0L, label = "Caf\u00E9", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "nfd", serialNumber = 0L, label = "Cafe\u0301", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "plain", serialNumber = 0L, label = "Cafe", customLabel = null, isHidden = false, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = false)),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val nfdQueryResult = useCase(flowOf("cafe\u0301")).first().getEblanApplicationInfosByLabel
        assertEquals(
            setOf("nfc", "nfd"),
            nfdQueryResult.eblanApplicationInfos.values.flatten().map { it.componentName }.toSet(),
        )

        val nfcQueryResult = useCase(flowOf("caf\u00E9")).first().getEblanApplicationInfosByLabel
        assertEquals(
            setOf("nfc", "nfd"),
            nfcQueryResult.eblanApplicationInfos.values.flatten().map { it.componentName }.toSet(),
        )

        val unaccentedQueryResult = useCase(flowOf("cafe")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("plain"),
            unaccentedQueryResult.eblanApplicationInfos.values.flatten().map { it.componentName },
        )
    }

    @Test
    fun `fuzzy search returns no matches for diacritic-only query while preserving accented queries`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(componentName = "a", serialNumber = 0L, label = "Caf\u00E9", customLabel = null, isHidden = false, folderId = null),
            createApp(componentName = "b", serialNumber = 0L, label = "Calculator", customLabel = null, isHidden = false, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            userDataRepository = FakeUserDataRepository(createUserData(fuzzySearch = true)),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val diacriticOnlyResult = useCase(flowOf("\u0301")).first().getEblanApplicationInfosByLabel
        assertEquals(
            emptyMap<EblanUser, List<EblanApplicationInfo>>(),
            diacriticOnlyResult.eblanApplicationInfos,
        )

        val accentedResult = useCase(flowOf("caf\u00E9")).first().getEblanApplicationInfosByLabel
        assertEquals(
            listOf("a"),
            accentedResult.eblanApplicationInfos.values.flatten().map { it.componentName },
        )
    }

    private fun createUseCase(
        apps: List<EblanApplicationInfo>,
        userDataRepository: FakeUserDataRepository,
        jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    ): GetSearchAppsAndShortcutsUseCase = GetSearchAppsAndShortcutsUseCase(
        eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(apps),
        folderEblanApplicationInfoRepository = FakeFolderEblanApplicationInfoRepository(),
        getEblanShortcutInfosUseCase = GetEblanShortcutInfosUseCase(
            eblanShortcutInfoRepository = FakeEblanShortcutInfoRepository(),
            defaultDispatcher = dispatcher,
        ),
        launcherAppsWrapper = FakeLauncherAppsWrapper(),
        userDataRepository = userDataRepository,
        fileManager = FakeFileManager(),
        iconKeyGenerator = FakeIconKeyGenerator(),
        jaroWinklerSimilarityWrapper = jaroWinklerSimilarityWrapper,
        defaultDispatcher = dispatcher,
    )

    private fun createApp(
        componentName: String,
        serialNumber: Long,
        label: String,
        customLabel: String? = null,
        isHidden: Boolean = false,
        folderId: String? = null,
    ): EblanApplicationInfo = EblanApplicationInfo(
        componentName = componentName,
        serialNumber = serialNumber,
        packageName = "pkg.$componentName",
        icon = null,
        label = label,
        customIcon = null,
        customLabel = customLabel,
        isHidden = isHidden,
        firstInstallTime = 0L,
        lastUpdateTime = 0L,
        flags = 0,
        folderIndex = -1,
        folderId = folderId,
    )

    private fun createUserData(
        fuzzySearch: Boolean,
    ): UserData {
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
                fuzzySearch = fuzzySearch,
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
            aiOrganizerSettings = AiOrganizerSettings(
                baseUrl = "",
                model = "",
                apiKey = "",
                customSystemPrompt = "",
            ),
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
        )
    }

    private class FakeEblanApplicationInfoRepository(
        apps: List<EblanApplicationInfo>,
    ) : EblanApplicationInfoRepository {
        private val flow = MutableStateFlow(apps)

        override val eblanApplicationInfosFlow: Flow<List<EblanApplicationInfo>> = flow

        override suspend fun getEblanApplicationInfos(): List<EblanApplicationInfo> = flow.value

        override suspend fun upsertEblanApplicationInfo(eblanApplicationInfo: EblanApplicationInfo) = Unit

        override suspend fun deleteEblanApplicationInfoByPackageName(
            serialNumber: Long,
            packageName: String,
        ) = Unit

        override suspend fun deleteEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit

        override suspend fun upsertSyncEblanApplicationInfos(syncEblanApplicationInfos: List<SyncEblanApplicationInfo>) = Unit

        override suspend fun deleteSyncEblanApplicationInfos(deleteEblanApplicationInfos: List<DeleteEblanApplicationInfo>) = Unit

        override suspend fun updateEblanApplicationInfo(eblanApplicationInfo: EblanApplicationInfo) = Unit

        override suspend fun getEblanApplicationInfoByComponentName(
            serialNumber: Long,
            componentName: String,
        ): EblanApplicationInfo? = null

        override suspend fun getEblanApplicationInfosByPackageName(
            serialNumber: Long,
            packageName: String,
        ): List<EblanApplicationInfo> = emptyList()

        override fun getEblanApplicationInfoTagsFlow(
            serialNumber: Long,
            componentName: String,
        ): Flow<List<EblanApplicationInfoTag>> = flowOf(emptyList())

        override suspend fun getEblanApplicationInfosByTagId(id: Long): List<EblanApplicationInfo> = emptyList()

        override suspend fun getEblanApplicationInfosWithoutTag(): List<EblanApplicationInfo> = flow.value

        override suspend fun updateEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit

        override suspend fun upsertEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit
    }

    private class FakeFolderEblanApplicationInfoRepository : FolderEblanApplicationInfoRepository {
        override val folderEblanApplicationInfosFlow: Flow<List<FolderEblanApplicationInfo>> = flowOf(emptyList())

        override val folderEblanApplicationInfoWrappersFlow: Flow<List<FolderEblanApplicationInfoWrapper>> = flowOf(emptyList())

        override suspend fun getFolderEblanApplicationInfos(): List<FolderEblanApplicationInfo> = emptyList()

        override suspend fun upsertFolderEblanApplicationInfo(folderEblanApplicationInfo: FolderEblanApplicationInfo) = Unit

        override suspend fun getFolderEblanApplicationInfoById(id: String): FolderEblanApplicationInfo? = null

        override suspend fun insertFolderEblanApplicationInfo(folderEblanApplicationInfo: FolderEblanApplicationInfo) = Unit

        override suspend fun updateFolderEblanApplicationInfo(folderEblanApplicationInfo: FolderEblanApplicationInfo) = Unit

        override suspend fun updateFolderEblanApplicationInfos(folderEblanApplicationInfos: List<FolderEblanApplicationInfo>) = Unit

        override suspend fun upsertFolderEblanApplicationInfos(folderEblanApplicationInfos: List<FolderEblanApplicationInfo>) = Unit

        override suspend fun deleteFolderEblanApplicationInfos(folderEblanApplicationInfos: List<FolderEblanApplicationInfo>) = Unit

        override suspend fun getFolderEblanApplicationInfoWrappers(): List<FolderEblanApplicationInfoWrapper> = emptyList()

        override suspend fun deleteFolderEblanApplicationInfoById(id: String) = Unit
    }

    private class FakeEblanShortcutInfoRepository : EblanShortcutInfoRepository {
        override val eblanShortcutInfosFlow: Flow<List<EblanShortcutInfo>> = flowOf(emptyList())

        override suspend fun getEblanShortcutInfos(): List<EblanShortcutInfo> = emptyList()

        override suspend fun upsertEblanShortcutInfos(eblanShortcutInfos: List<EblanShortcutInfo>) = Unit

        override suspend fun deleteEblanShortcutInfos(eblanShortcutInfos: List<EblanShortcutInfo>) = Unit

        override suspend fun getEblanShortcutInfosByPackageName(
            serialNumber: Long,
            packageName: String,
        ): List<EblanShortcutInfo> = emptyList()

        override suspend fun deleteEblanShortcutInfos(
            serialNumber: Long,
            packageName: String,
        ) = Unit
    }

    private class FakeLauncherAppsWrapper : LauncherAppsWrapper {
        override val hasShortcutHostPermission: Boolean = false

        override val profileStateFlow: Flow<Int> = flowOf(0)

        override suspend fun getActivityListWithCacheIcons(
            iconTint: Boolean,
            colorSource: ColorSource,
            customSeedColor: Int,
            iconShape: IconShape,
            theme: Theme,
            colorSchemeSettings: ColorSchemeSettings,
        ): List<LauncherAppsActivityInfo> = emptyList()

        override suspend fun getFastActivityList(): List<FastLauncherAppsActivityInfo> = emptyList()

        override suspend fun getActivityListWithCacheIcons(
            serialNumber: Long,
            packageName: String,
            iconTint: Boolean,
            colorSource: ColorSource,
            customSeedColor: Int,
            iconShape: IconShape,
            theme: Theme,
            colorSchemeSettings: ColorSchemeSettings,
        ): List<LauncherAppsActivityInfo> = emptyList()

        override suspend fun getFastActivityList(
            serialNumber: Long,
            packageName: String,
        ): List<FastLauncherAppsActivityInfo> = emptyList()

        override suspend fun getShortcutsWithCacheIcons(shortcutQuery: ShortcutQuery?): List<LauncherAppsShortcutInfo>? = null

        override suspend fun getFastShortcuts(shortcutQuery: ShortcutQuery?): List<FastLauncherAppsShortcutInfo>? = null

        override suspend fun getShortcutsByPackageNameWithCacheIcons(
            serialNumber: Long,
            packageName: String,
        ): List<LauncherAppsShortcutInfo>? = null

        override suspend fun getShortcutConfigActivityListWithCacheIcons(
            serialNumber: Long,
            packageName: String,
        ): List<ShortcutConfigActivityInfo> = emptyList()

        override suspend fun getUser(serialNumber: Long): EblanUser = when (serialNumber) {
            1L -> WORK_USER
            2L -> PRIVATE_USER
            3L -> PAUSED_WORK_USER
            4L -> LOCKED_PRIVATE_USER
            else -> PERSONAL_USER
        }

        override fun pinShortcuts(
            packageName: String,
            shortcutIds: List<String>,
            serialNumber: Long,
        ) = Unit
    }

    private class FakeFileManager : FileManager {
        override suspend fun getFilesDirectory(name: String): File = File(name)

        override suspend fun updateAndGetFilePath(
            directory: File,
            name: String,
            byteArray: ByteArray,
        ): String? = null

        override suspend fun deleteDirectory(directory: File): Boolean = true
    }

    private class FakeIconKeyGenerator : IconKeyGenerator {
        override suspend fun getActivityIconKey(serialNumber: Long, componentName: String): String = "${serialNumber}_$componentName"

        override suspend fun getShortcutIconKey(
            serialNumber: Long,
            packageName: String,
            id: String,
        ): String = "${serialNumber}_${packageName}_$id"

        override suspend fun getWidgetPreviewKey(
            serialNumber: Long,
            componentName: String,
        ): String = "${serialNumber}_$componentName"

        override suspend fun getHashedName(name: String): String = name
    }

    private companion object {
        val ZERO_SIMILARITY = object : JaroWinklerSimilarityWrapper {
            override suspend fun apply(left: CharSequence, right: CharSequence): Double = 0.0
        }

        val PERSONAL_USER = EblanUser(
            serialNumber = 0L,
            eblanUserType = EblanUserType.Personal,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )

        val WORK_USER = EblanUser(
            serialNumber = 1L,
            eblanUserType = EblanUserType.Work,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )

        val PRIVATE_USER = EblanUser(
            serialNumber = 2L,
            eblanUserType = EblanUserType.Private,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )

        val PAUSED_WORK_USER = EblanUser(
            serialNumber = 3L,
            eblanUserType = EblanUserType.Work,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = true,
        )

        val LOCKED_PRIVATE_USER = EblanUser(
            serialNumber = 4L,
            eblanUserType = EblanUserType.Private,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = true,
            isQuietModeEnabled = true,
        )
    }
}
