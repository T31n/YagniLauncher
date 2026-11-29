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
package com.eblan.launcher.domain.usecase.application

import com.eblan.launcher.domain.model.application.AppDrawerGridItem
import com.eblan.launcher.domain.model.application.AppDrawerGridItemData
import com.eblan.launcher.domain.model.application.DeleteEblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabelAndTag
import com.eblan.launcher.domain.model.application.SyncEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoWrapper
import com.eblan.launcher.domain.model.getEblanAction
import com.eblan.launcher.domain.model.getGridItemSettings
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserPageKey
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.launcherapps.FastLauncherAppsActivityInfo
import com.eblan.launcher.domain.model.launcherapps.FastLauncherAppsShortcutInfo
import com.eblan.launcher.domain.model.launcherapps.LauncherAppsActivityInfo
import com.eblan.launcher.domain.model.launcherapps.LauncherAppsShortcutInfo
import com.eblan.launcher.domain.model.launcherapps.ShortcutConfigActivityInfo
import com.eblan.launcher.domain.model.launcherapps.ShortcutQuery
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.ColorSchemeSettings
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import com.eblan.launcher.domain.model.userdata.ScreenOrientation
import com.eblan.launcher.domain.model.userdata.SearchBarType
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.domain.model.userdata.UserData
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FakeUserDataRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

class GetEblanApplicationInfosByLabelAndTagUseCaseTest {
    private val dispatcher = StandardTestDispatcher()

    @Test
    fun `sorts apps by name ascending and descending honoring customLabel`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "c",
                serialNumber = 0L,
                label = "Charlie",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Zebra",
                customLabel = "Alpha",
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "beta",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Name,
                sortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = true,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = emptyList(),
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val ascending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Alpha", "beta", "Charlie"),
            ascending.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                appDrawerSortOrder = AppDrawerSortOrder.Descending,
            ),
        )

        val descending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Charlie", "beta", "Alpha"),
            descending.personalLabels(),
        )
    }

    @Test
    fun `sorts apps by installed time ascending and descending with alphabetical tie breaker`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "c",
                serialNumber = 0L,
                label = "Charlie",
                customLabel = null,
                firstInstallTime = 200L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "Bravo",
                customLabel = null,
                firstInstallTime = 100L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 100L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "d",
                serialNumber = 0L,
                label = "Delta",
                customLabel = null,
                firstInstallTime = 300L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Installed,
                sortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = true,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = emptyList(),
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val ascending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Alpha", "Bravo", "Charlie", "Delta"),
            ascending.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                appDrawerSortOrder = AppDrawerSortOrder.Descending,
            ),
        )

        val descending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Delta", "Charlie", "Alpha", "Bravo"),
            descending.personalLabels(),
        )
    }

    @Test
    fun `sorts apps by update time ascending and descending with alphabetical tie breaker`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "c",
                serialNumber = 0L,
                label = "Charlie",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 500L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "Bravo",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 500L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 900L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "d",
                serialNumber = 0L,
                label = "Delta",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 100L,
                isHidden = false,
                folderId = null,
            ),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Update,
                sortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = true,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = emptyList(),
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val ascending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Delta", "Bravo", "Charlie", "Alpha"),
            ascending.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                appDrawerSortOrder = AppDrawerSortOrder.Descending,
            ),
        )

        val descending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Alpha", "Bravo", "Charlie", "Delta"),
            descending.personalLabels(),
        )
    }

    @Test
    fun `places folders first by index when folderFirst is true`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "d",
                serialNumber = 0L,
                label = "Delta",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val folders = listOf(
            createFolder(id = "f2", label = "Media", index = 1, folderId = null),
            createFolder(id = "f1", label = "Work", index = 0, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = folders,
            userDataRepository = FakeUserDataRepository(
                createUserData(
                    appDrawerType = AppDrawerType.Vertical,
                    horizontalAppDrawerColumns = 5,
                    horizontalAppDrawerRows = 5,
                    fuzzySearch = false,
                    sortBy = AppDrawerSortBy.Name,
                    sortOrder = AppDrawerSortOrder.Ascending,
                    folderFirst = true,
                ),
            ),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val result = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Work", "Media", "Alpha", "Delta"),
            result.personalLabels(),
        )
    }

    @Test
    fun `interleaves folders and apps alphabetically when folderFirst is false and sortBy is Name`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "d",
                serialNumber = 0L,
                label = "Delta",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "z",
                serialNumber = 0L,
                label = "Zulu",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val folders = listOf(
            createFolder(id = "f2", label = "Media", index = 1, folderId = null),
            createFolder(id = "f1", label = "Bravo", index = 0, folderId = null),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Name,
                sortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = false,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = folders,
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val ascending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Alpha", "Bravo", "Delta", "Media", "Zulu"),
            ascending.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                appDrawerSortOrder = AppDrawerSortOrder.Descending,
            ),
        )

        val descending = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Zulu", "Media", "Delta", "Bravo", "Alpha"),
            descending.personalLabels(),
        )
    }

    @Test
    fun `places folders at the end when folderFirst is false and sortBy is Installed or Update`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 300L,
                lastUpdateTime = 100L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "Bravo",
                customLabel = null,
                firstInstallTime = 100L,
                lastUpdateTime = 300L,
                isHidden = false,
                folderId = null,
            ),
        )
        val folders = listOf(
            createFolder(id = "f2", label = "Second", index = 1, folderId = null),
            createFolder(id = "f1", label = "First", index = 0, folderId = null),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Installed,
                sortOrder = AppDrawerSortOrder.Descending,
                folderFirst = false,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = folders,
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val byInstalled = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Alpha", "Bravo", "First", "Second"),
            byInstalled.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                appDrawerSortBy = AppDrawerSortBy.Update,
                appDrawerSortOrder = AppDrawerSortOrder.Descending,
            ),
        )

        val byUpdate = useCase(flowOf(""), flowOf(null)).first()
        assertEquals(
            listOf("Bravo", "Alpha", "First", "Second"),
            byUpdate.personalLabels(),
        )
    }

    @Test
    fun `applies sorting and folderFirst to horizontal drawer paging`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Alpha",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "d",
                serialNumber = 0L,
                label = "Delta",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "z",
                serialNumber = 0L,
                label = "Zulu",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val folders = listOf(
            createFolder(id = "f1", label = "Bravo", index = 0, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = folders,
            userDataRepository = FakeUserDataRepository(
                createUserData(
                    appDrawerType = AppDrawerType.Horizontal,
                    horizontalAppDrawerColumns = 2,
                    horizontalAppDrawerRows = 1,
                    fuzzySearch = false,
                    sortBy = AppDrawerSortBy.Name,
                    sortOrder = AppDrawerSortOrder.Ascending,
                    folderFirst = false,
                ),
            ),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val result = useCase(flowOf(""), flowOf(null)).first()
        val page0 = result.eblanApplicationInfos[EblanUserPageKey(PERSONAL_USER, 0)].orEmpty().map { it.label() }
        val page1 = result.eblanApplicationInfos[EblanUserPageKey(PERSONAL_USER, 1)].orEmpty().map { it.label() }

        assertEquals(listOf("Alpha", "Bravo"), page0)
        assertEquals(listOf("Delta", "Zulu"), page1)
    }

    @Test
    fun `applies sort settings to work and private profile apps`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "w1",
                serialNumber = 1L,
                label = "WorkOld",
                customLabel = null,
                firstInstallTime = 100L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "w2",
                serialNumber = 1L,
                label = "WorkNew",
                customLabel = null,
                firstInstallTime = 200L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "p1",
                serialNumber = 2L,
                label = "PrivateOld",
                customLabel = null,
                firstInstallTime = 100L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "p2",
                serialNumber = 2L,
                label = "PrivateNew",
                customLabel = null,
                firstInstallTime = 200L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = emptyList(),
            userDataRepository = FakeUserDataRepository(
                createUserData(
                    appDrawerType = AppDrawerType.Vertical,
                    horizontalAppDrawerColumns = 5,
                    horizontalAppDrawerRows = 5,
                    fuzzySearch = false,
                    sortBy = AppDrawerSortBy.Installed,
                    sortOrder = AppDrawerSortOrder.Descending,
                    folderFirst = true,
                ),
            ),
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val result = useCase(flowOf(""), flowOf(null)).first()
        val workLabels = result.eblanApplicationInfos[EblanUserPageKey(WORK_USER, 0)].orEmpty().map { it.label() }
        val privateLabels = result.privateEblanApplicationInfos.map { it.label }

        assertEquals(listOf("WorkNew", "WorkOld"), workLabels)
        assertEquals(listOf("PrivateNew", "PrivateOld"), privateLabels)
    }

    @Test
    fun `keeps exact matches interleaved before fuzzy matches when folderFirst is false`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "Call",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "Calculator",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "c",
                serialNumber = 0L,
                label = "Akl",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val folders = listOf(
            createFolder(id = "f1", label = "Calendar Tools", index = 0, folderId = null),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = folders,
            userDataRepository = FakeUserDataRepository(
                createUserData(
                    appDrawerType = AppDrawerType.Vertical,
                    horizontalAppDrawerColumns = 5,
                    horizontalAppDrawerRows = 5,
                    fuzzySearch = true,
                    sortBy = AppDrawerSortBy.Name,
                    sortOrder = AppDrawerSortOrder.Ascending,
                    folderFirst = false,
                ),
            ),
            jaroWinklerSimilarityWrapper = object : JaroWinklerSimilarityWrapper {
                override suspend fun apply(left: CharSequence, right: CharSequence): Double = if (left.toString() == "cal" && right.toString() == "akl") 0.9 else 0.0
            },
        )

        val result = useCase(flowOf("cal"), flowOf(null)).first()
        assertEquals(
            listOf("Calculator", "Calendar Tools", "Call", "Akl"),
            result.personalLabels(),
        )
    }

    @Test
    fun `plain query matches labels with special characters while special-character query stays apostrophe sensitive`() = runTest(dispatcher) {
        val apps = listOf(
            createApp(
                componentName = "a",
                serialNumber = 0L,
                label = "c't Magazin",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "b",
                serialNumber = 0L,
                label = "ct Magazin",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
            createApp(
                componentName = "c",
                serialNumber = 0L,
                label = "Calculator",
                customLabel = null,
                firstInstallTime = 0L,
                lastUpdateTime = 0L,
                isHidden = false,
                folderId = null,
            ),
        )
        val userDataRepository = FakeUserDataRepository(
            createUserData(
                appDrawerType = AppDrawerType.Vertical,
                horizontalAppDrawerColumns = 5,
                horizontalAppDrawerRows = 5,
                fuzzySearch = false,
                sortBy = AppDrawerSortBy.Name,
                sortOrder = AppDrawerSortOrder.Ascending,
                folderFirst = true,
            ),
        )
        val useCase = createUseCase(
            apps = apps,
            folders = emptyList(),
            userDataRepository = userDataRepository,
            jaroWinklerSimilarityWrapper = ZERO_SIMILARITY,
        )

        val plainNonFuzzy = useCase(flowOf("ct"), flowOf(null)).first()
        assertEquals(
            listOf("c't Magazin", "ct Magazin"),
            plainNonFuzzy.personalLabels(),
        )

        val apostropheNonFuzzy = useCase(flowOf("c't"), flowOf(null)).first()
        assertEquals(
            listOf("c't Magazin"),
            apostropheNonFuzzy.personalLabels(),
        )

        userDataRepository.updateAppDrawerSettings(
            userDataRepository.userDataFlow.first().appDrawerSettings.copy(
                fuzzySearch = true,
            ),
        )

        val plainFuzzy = useCase(flowOf("ct"), flowOf(null)).first()
        assertEquals(
            listOf("c't Magazin", "ct Magazin"),
            plainFuzzy.personalLabels(),
        )

        val apostropheFuzzy = useCase(flowOf("c't"), flowOf(null)).first()
        assertEquals(
            listOf("c't Magazin"),
            apostropheFuzzy.personalLabels(),
        )
    }

    private fun createUseCase(
        apps: List<EblanApplicationInfo>,
        folders: List<FolderEblanApplicationInfo>,
        userDataRepository: FakeUserDataRepository,
        jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    ): GetEblanApplicationInfosByLabelAndTagUseCase = GetEblanApplicationInfosByLabelAndTagUseCase(
        eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(apps),
        launcherAppsWrapper = FakeLauncherAppsWrapper(),
        userDataRepository = userDataRepository,
        fileManager = FakeFileManager(),
        iconKeyGenerator = FakeIconKeyGenerator(),
        jaroWinklerSimilarityWrapper = jaroWinklerSimilarityWrapper,
        folderEblanApplicationInfoRepository = FakeFolderEblanApplicationInfoRepository(folders),
        defaultDispatcher = dispatcher,
    )

    private fun createApp(
        componentName: String,
        serialNumber: Long,
        label: String,
        customLabel: String?,
        firstInstallTime: Long,
        lastUpdateTime: Long,
        isHidden: Boolean,
        folderId: String?,
    ): EblanApplicationInfo = EblanApplicationInfo(
        componentName = componentName,
        serialNumber = serialNumber,
        packageName = "pkg.$componentName",
        icon = null,
        label = label,
        customIcon = null,
        customLabel = customLabel,
        isHidden = isHidden,
        firstInstallTime = firstInstallTime,
        lastUpdateTime = lastUpdateTime,
        flags = 0,
        folderIndex = -1,
        folderId = folderId,
    )

    private fun createFolder(
        id: String,
        label: String,
        index: Int,
        folderId: String?,
    ): FolderEblanApplicationInfo = FolderEblanApplicationInfo(
        id = id,
        icon = null,
        label = label,
        index = index,
        folderIndex = -1,
        folderId = folderId,
    )

    private fun createUserData(
        appDrawerType: AppDrawerType,
        horizontalAppDrawerColumns: Int,
        horizontalAppDrawerRows: Int,
        fuzzySearch: Boolean,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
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
                appDrawerType = appDrawerType,
                horizontalAppDrawerColumns = horizontalAppDrawerColumns,
                horizontalAppDrawerRows = horizontalAppDrawerRows,
                excludeTaggedApps = false,
                showKeyboard = false,
                fuzzySearch = fuzzySearch,
                blurBehind = false,
                searchBarType = SearchBarType.Top,
                appDrawerSortBy = sortBy,
                appDrawerSortOrder = sortOrder,
                folderFirst = folderFirst,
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
                iconPackPackageName = "",
                iconTint = false,
                iconShape = IconShape.None,
            ),
            experimentalSettings = ExperimentalSettings(
                syncData = false,
                firstLaunch = false,
                lockMovement = false,
                gridItemAnimation = false,
                cleanCache = false,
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
            ),
        )
    }

    private fun GetEblanApplicationInfosByLabelAndTag.personalLabels(): List<String> = eblanApplicationInfos[EblanUserPageKey(PERSONAL_USER, 0)]
        .orEmpty()
        .map { it.label() }

    private fun AppDrawerGridItem.label(): String = when (val currentData = data) {
        is AppDrawerGridItemData.ApplicationInfo ->
            currentData.eblanApplicationInfo.customLabel ?: currentData.eblanApplicationInfo.label

        is AppDrawerGridItemData.Folder ->
            currentData.folderEblanApplicationInfo.label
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

    private class FakeFolderEblanApplicationInfoRepository(
        folders: List<FolderEblanApplicationInfo>,
    ) : FolderEblanApplicationInfoRepository {
        private val flow = MutableStateFlow(folders)

        override val folderEblanApplicationInfosFlow: Flow<List<FolderEblanApplicationInfo>> = flow

        override val folderEblanApplicationInfoWrappersFlow: Flow<List<FolderEblanApplicationInfoWrapper>> =
            flowOf(emptyList())

        override suspend fun getFolderEblanApplicationInfos(): List<FolderEblanApplicationInfo> = flow.value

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
    }

    private class FakeIconKeyGenerator : IconKeyGenerator {
        override suspend fun getActivityIconKey(serialNumber: Long, componentName: String): String = "${serialNumber}_$componentName"

        override suspend fun getShortcutIconKey(
            serialNumber: Long,
            packageName: String,
            id: String,
        ): String = "${serialNumber}_${packageName}_$id"

        override suspend fun getWidgetPreviewKey(serialNumber: Long, componentName: String): String = "${serialNumber}_$componentName"

        override suspend fun getHashedName(name: String): String = name
    }

    companion object {
        private val ZERO_SIMILARITY = object : JaroWinklerSimilarityWrapper {
            override suspend fun apply(left: CharSequence, right: CharSequence): Double = 0.0
        }

        private val PERSONAL_USER = EblanUser(
            serialNumber = 0L,
            eblanUserType = EblanUserType.Personal,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )

        private val WORK_USER = EblanUser(
            serialNumber = 1L,
            eblanUserType = EblanUserType.Work,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )

        private val PRIVATE_USER = EblanUser(
            serialNumber = 2L,
            eblanUserType = EblanUserType.Private,
            isPrivateSpaceEntryPointHidden = false,
            isPrivateSpaceLocked = false,
            isQuietModeEnabled = false,
        )
    }
}
