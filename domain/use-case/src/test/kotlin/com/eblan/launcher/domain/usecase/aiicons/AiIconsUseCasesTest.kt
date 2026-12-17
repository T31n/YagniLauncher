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

import com.eblan.launcher.domain.model.aiicons.ActiveIconSource
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsApplyResult
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationProgress
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.application.DeleteEblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.SyncEblanApplicationInfo
import com.eblan.launcher.domain.model.getEblanAction
import com.eblan.launcher.domain.model.getGridItemSettings
import com.eblan.launcher.domain.model.grid.ApplicationInfoGridItem
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.PartialApplicationInfoGridItem
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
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
import com.eblan.launcher.domain.platform.ImageSerializer
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FakeUserDataRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AiIconsUseCasesTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `generateAiIcons generates only home screen apps and saves metadata`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")
        createSourceIcon(iconsDir, "0_com.app.c/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://openrouter.ai/api/v1",
                    model = "google/gemini-2.5-flash-image-preview",
                    apiKey = "ai-icons-key",
                    apiFormat = AiImageApiFormat.ChatCompletions,
                ),
            ),
        )

        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
                eblanApplicationInfo("com.app.c/.Main", "Gamma"),
            ),
        )
        val applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(
            listOf(
                applicationInfoGridItem("com.app.a/.Main", "Alpha"),
                applicationInfoGridItem("com.app.b/.Main", "Beta"),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = applicationInfoGridItemRepository,
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val aiIconsGenerationProgresses = mutableListOf<AiIconsGenerationProgress>()
        val aiIconsGenerationResult = generateAiIconsUseCase(
            name = "Glass",
            stylePrompt = "frosted glass",
            aiIconsScope = AiIconsScope.HomeScreen,
            onProgress = { currentAiIconsGenerationProgress ->
                aiIconsGenerationProgresses += currentAiIconsGenerationProgress
            },
        )

        assertTrue(aiIconsGenerationResult is AiIconsGenerationResult.Completed)
        val completed = aiIconsGenerationResult as AiIconsGenerationResult.Completed
        assertEquals("Glass", completed.name)
        assertEquals(2, completed.generatedItems.size)
        assertEquals(0, completed.skippedCount)
        assertTrue(completed.failedItems.isEmpty())
        assertEquals(listOf("Alpha", "Beta"), aiIconsRepository.requestedLabels)
        assertEquals("https://openrouter.ai/api/v1", aiIconsRepository.lastBaseUrl)
        assertEquals("ai-icons-key", aiIconsRepository.lastApiKey)
        assertEquals("google/gemini-2.5-flash-image-preview", aiIconsRepository.lastModel)

        val savedAiIcons = aiIconsRepository.getAiIconsByName("Glass")
        assertEquals("frosted glass", savedAiIcons?.stylePrompt)
        assertTrue(File(savedAiIcons?.previewIcon.orEmpty()).isFile)
        assertEquals(2, aiIconsGenerationProgresses.last().completed)
        assertEquals(2, aiIconsGenerationProgresses.last().total)
    }

    @Test
    fun `generateAiIcons sample prefers home apps and skips room upsert when saveMetadata is false`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")
        createSourceIcon(iconsDir, "0_com.app.z/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://api.openai.com/v1",
                    model = "gpt-image-1",
                    apiKey = "custom-key",
                    apiFormat = AiImageApiFormat.OpenAiImageEdits,
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
                eblanApplicationInfo("com.app.z/.Main", "Zeta"),
            ),
        )
        val applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(
            listOf(applicationInfoGridItem("com.app.z/.Main", "Zeta")),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = applicationInfoGridItemRepository,
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val aiIconsGenerationResult = generateAiIconsUseCase(
            name = "Preview",
            stylePrompt = "clay 3d",
            aiIconsScope = AiIconsScope.Sample(count = 2),
            saveMetadata = false,
        )

        assertTrue(aiIconsGenerationResult is AiIconsGenerationResult.Completed)
        val completed = aiIconsGenerationResult as AiIconsGenerationResult.Completed
        assertEquals(
            listOf("Zeta", "Alpha"),
            completed.generatedItems.map { currentAiIconsGeneratedItem ->
                currentAiIconsGeneratedItem.label
            },
        )
        assertNull(aiIconsRepository.getAiIconsByName("Preview"))
        val publishedPreviewDir = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
            "Preview",
        )
        assertFalse(publishedPreviewDir.exists())
    }

    @Test
    fun `preview generation isolates reused and regenerated icons from saved set and discard leaves saved set intact`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
            ),
        )

        var generationVersion = 1
        val aiIconsRepository = FakeAiIconsRepository(
            networkHandler = { label ->
                AiIconNetworkResult.Success(byteArrayOf(generationVersion.toByte(), label.first().code.toByte()))
            },
        )

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        generateAiIconsUseCase(
            name = "SavedSet",
            stylePrompt = "original",
            aiIconsScope = AiIconsScope.AllApps,
        )

        val publishedDir = File(fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR), "SavedSet")
        val publishedAlphaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.a/.Main"))
        val publishedBetaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.b/.Main"))
        val originalAlphaBytes = publishedAlphaFile.readBytes()
        val originalBetaBytes = publishedBetaFile.readBytes()

        generationVersion = 2
        val sessionId = "session-discard"
        val previewDir = File(fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR), sessionId)

        val previewResult = generateAiIconsUseCase(
            name = "SavedSet",
            stylePrompt = "original",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = sessionId,
        ) as AiIconsGenerationResult.Completed

        assertEquals(2, previewResult.skippedCount)
        assertTrue(
            previewResult.generatedItems.all { currentItem ->
                File(currentItem.filePath).parentFile == previewDir
            },
        )

        val regeneratedResult = generateAiIconsUseCase(
            name = "SavedSet",
            stylePrompt = "original",
            aiIconsScope = AiIconsScope.Selected(setOf("com.app.a/.Main")),
            overwriteExisting = true,
            saveMetadata = false,
            previewSessionId = sessionId,
        ) as AiIconsGenerationResult.Completed

        val regeneratedAlphaFile = File(regeneratedResult.generatedItems.single().filePath)
        assertEquals(previewDir, regeneratedAlphaFile.parentFile)
        assertEquals(2.toByte(), regeneratedAlphaFile.readBytes()[0])
        assertEquals(originalAlphaBytes.toList(), publishedAlphaFile.readBytes().toList())

        val discardAiIconsPreviewUseCase = DiscardAiIconsPreviewUseCase(
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        File(previewDir, iconKeyGenerator.getHashedName("com.app.b/.Main")).delete()
        discardAiIconsPreviewUseCase(sessionId)

        assertFalse(previewDir.exists())
        assertTrue(publishedAlphaFile.isFile)
        assertTrue(publishedBetaFile.isFile)
        assertEquals(originalAlphaBytes.toList(), publishedAlphaFile.readBytes().toList())
        assertEquals(originalBetaBytes.toList(), publishedBetaFile.readBytes().toList())
        assertEquals("original", aiIconsRepository.getAiIconsByName("SavedSet")?.stylePrompt)
    }

    @Test
    fun `generateAiIcons does not reuse saved icons when style prompt changes`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        generateAiIconsUseCase(
            name = "StyledSet",
            stylePrompt = "flat monochrome",
            aiIconsScope = AiIconsScope.AllApps,
        )
        aiIconsRepository.requestedLabels.clear()

        val changedPromptPreview = generateAiIconsUseCase(
            name = "StyledSet",
            stylePrompt = "3d clay neon",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = "session-new-prompt",
        ) as AiIconsGenerationResult.Completed

        assertEquals(0, changedPromptPreview.skippedCount)
        assertEquals(listOf("Alpha", "Beta"), aiIconsRepository.requestedLabels)

        aiIconsRepository.requestedLabels.clear()
        val samePromptExtension = generateAiIconsUseCase(
            name = "StyledSet",
            stylePrompt = "flat monochrome",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = "session-same-prompt",
        ) as AiIconsGenerationResult.Completed

        assertEquals(2, samePromptExtension.skippedCount)
        assertTrue(aiIconsRepository.requestedLabels.isEmpty())
    }

    @Test
    fun `generateAiIcons falls back to profile copy with usable icon and prefers personal profile when both exist`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        // Only work profile (serial 10) has a cached icon for com.app.a/.Main
        createSourceIcon(iconsDir, "10_com.app.a/.Main")
        // Both personal (0) and work (10) have cached icons for com.app.b/.Main
        createSourceIcon(iconsDir, "0_com.app.b/.Main")
        createSourceIcon(iconsDir, "10_com.app.b/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha Personal", serialNumber = 0L),
                eblanApplicationInfo("com.app.a/.Main", "Alpha Work", serialNumber = 10L),
                eblanApplicationInfo("com.app.b/.Main", "Beta Work", serialNumber = 10L),
                eblanApplicationInfo("com.app.b/.Main", "Beta Personal", serialNumber = 0L),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val result = generateAiIconsUseCase(
            name = "Profiles",
            stylePrompt = "minimal",
            aiIconsScope = AiIconsScope.AllApps,
        ) as AiIconsGenerationResult.Completed

        assertEquals(
            listOf("Beta Personal", "Alpha Work"),
            result.generatedItems.map { currentItem -> currentItem.label },
        )
    }

    @Test
    fun `publishPreview writes staged icons to published directory updates metadata and cleans up staging`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository(
            networkHandler = { label ->
                AiIconNetworkResult.Success(byteArrayOf(7, label.first().code.toByte()))
            },
        )

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val sessionId = "session-publish"
        val previewDir = File(fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR), sessionId)
        val publishedDir = File(fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR), "Pastel")

        val previewResult = generateAiIconsUseCase(
            name = "Pastel",
            stylePrompt = "soft pastel",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = sessionId,
        ) as AiIconsGenerationResult.Completed

        assertFalse(publishedDir.exists())
        assertNull(aiIconsRepository.getAiIconsByName("Pastel"))

        val publishAiIconsPreviewUseCase = PublishAiIconsPreviewUseCase(
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val publishedItems = publishAiIconsPreviewUseCase(
            name = "Pastel",
            stylePrompt = "soft pastel",
            previewSessionId = sessionId,
            generatedItems = previewResult.generatedItems,
        )

        val publishedAlphaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.a/.Main"))
        val publishedBetaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.b/.Main"))

        assertNotNull(publishedItems)
        assertFalse(previewDir.exists())
        assertTrue(publishedAlphaFile.isFile)
        assertTrue(publishedBetaFile.isFile)
        assertEquals(
            mapOf(
                "com.app.a/.Main" to publishedAlphaFile.absolutePath,
                "com.app.b/.Main" to publishedBetaFile.absolutePath,
            ),
            publishedItems.orEmpty().associate { currentItem ->
                currentItem.componentName to currentItem.filePath
            },
        )

        val savedMetadata = aiIconsRepository.getAiIconsByName("Pastel")
        assertEquals("soft pastel", savedMetadata?.stylePrompt)
        assertEquals(publishedDir, File(savedMetadata?.previewIcon.orEmpty()).parentFile)
    }

    @Test
    fun `generateAiIcons skips existing icons on resume and overwrites when requested`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        generateAiIconsUseCase(name = "Retro", stylePrompt = "retro", aiIconsScope = AiIconsScope.AllApps)
        assertEquals(2, aiIconsRepository.requestedLabels.size)

        aiIconsRepository.requestedLabels.clear()
        val resumed = generateAiIconsUseCase(
            name = "Retro",
            stylePrompt = "retro",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
        ) as AiIconsGenerationResult.Completed
        assertEquals(2, resumed.skippedCount)
        assertEquals(2, resumed.generatedItems.size)
        assertTrue(aiIconsRepository.requestedLabels.isEmpty())

        val regenerated = generateAiIconsUseCase(
            name = "Retro",
            stylePrompt = "retro",
            aiIconsScope = AiIconsScope.Selected(setOf("com.app.b/.Main")),
            overwriteExisting = true,
        ) as AiIconsGenerationResult.Completed
        assertEquals(0, regenerated.skippedCount)
        assertEquals(listOf("Beta"), aiIconsRepository.requestedLabels)
    }

    @Test
    fun `generateAiIcons handles partial network and normalization failures cleanly`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")
        createSourceIcon(iconsDir, "0_com.app.c/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "img-model",
                    apiKey = "key",
                ),
            ),
        )
        val eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo("com.app.a/.Main", "Alpha"),
                eblanApplicationInfo("com.app.b/.Main", "Beta"),
                eblanApplicationInfo("com.app.c/.Main", "Gamma"),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository(
            networkHandler = { label ->
                when (label) {
                    "Alpha" -> AiIconNetworkResult.Success(byteArrayOf(1, 2, 3))
                    "Beta" -> AiIconNetworkResult.Failure("Rate limited")
                    else -> AiIconNetworkResult.Success(byteArrayOf(9, 9, 9))
                }
            },
        )
        val imageSerializer = FakeImageSerializer(
            transform = { currentByteArray ->
                if (currentByteArray.contentEquals(byteArrayOf(9, 9, 9))) null else currentByteArray
            },
        )

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = eblanApplicationInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = imageSerializer,
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val aiIconsGenerationResult = generateAiIconsUseCase(
            name = "Mixed",
            stylePrompt = "neon",
            aiIconsScope = AiIconsScope.AllApps,
        ) as AiIconsGenerationResult.Completed

        assertEquals(
            listOf("Alpha"),
            aiIconsGenerationResult.generatedItems.map { currentAiIconsGeneratedItem ->
                currentAiIconsGeneratedItem.label
            },
        )
        assertEquals(2, aiIconsGenerationResult.failedItems.size)
        assertEquals("Rate limited", aiIconsGenerationResult.failedItems[0].message)
        assertTrue(aiIconsGenerationResult.failedItems[1].message.contains("invalid", ignoreCase = true))
    }

    @Test
    fun `generateAiIcons rejects path traversal ai icons names`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")

        val aiIconsRepository = FakeAiIconsRepository()
        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = fakeUserDataRepository(
                iconsSettings = IconsSettings(
                    aiIconsSettings = AiIconsSettings(
                        baseUrl = "https://example.com/v1",
                        model = "img-model",
                        apiKey = "key",
                    ),
                ),
            ),
            eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
                listOf(eblanApplicationInfo("com.app.a/.Main", "Alpha")),
            ),
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = SimpleIconKeyGenerator(),
            ioDispatcher = Dispatchers.Unconfined,
        )

        try {
            generateAiIconsUseCase(
                name = "../escape",
                stylePrompt = "minimal",
                aiIconsScope = AiIconsScope.AllApps,
            )
            fail<Unit>("Expected IllegalArgumentException for path traversal name")
        } catch (_: IllegalArgumentException) {
            // Expected precondition failure
        }
        assertTrue(aiIconsRepository.requestedLabels.isEmpty())

        val validNameResult = generateAiIconsUseCase(
            name = "ValidSet",
            stylePrompt = "minimal",
            aiIconsScope = AiIconsScope.AllApps,
        )

        assertTrue(validNameResult is AiIconsGenerationResult.Completed)
    }

    @Test
    fun `generateAiIcons returns error before provider calls when output path is not a usable directory`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")

        val aiIconsRootDirectory = fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR)
        File(aiIconsRootDirectory, "Blocked").writeBytes(byteArrayOf(1, 2, 3))

        val aiIconsRepository = FakeAiIconsRepository()
        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = fakeUserDataRepository(
                iconsSettings = IconsSettings(
                    aiIconsSettings = AiIconsSettings(
                        baseUrl = "https://example.com/v1",
                        model = "img-model",
                        apiKey = "key",
                    ),
                ),
            ),
            eblanApplicationInfoRepository = FakeEblanApplicationInfoRepository(
                listOf(eblanApplicationInfo("com.app.a/.Main", "Alpha")),
            ),
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val aiIconsGenerationResult = generateAiIconsUseCase(
            name = "Blocked",
            stylePrompt = "minimal",
            aiIconsScope = AiIconsScope.AllApps,
        )

        assertTrue(aiIconsGenerationResult is AiIconsGenerationResult.Error)
        assertTrue(aiIconsRepository.requestedLabels.isEmpty())
    }

    @Test
    fun `deleteAiIcons removes room entry deletes directory and clears active setting`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val aiIconsRootDirectory = fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR)
        val aiIconsDirectory = File(aiIconsRootDirectory, "Neon").apply { mkdirs() }
        File(aiIconsDirectory, "icon1").writeBytes(byteArrayOf(1, 2, 3))

        val aiIconsRepository = FakeAiIconsRepository().apply {
            upsertAiIcons(
                AiIcons(
                    name = "Neon",
                    stylePrompt = "neon",
                    previewIcon = File(aiIconsDirectory, "icon1").absolutePath,
                    createdAt = 100L,
                ),
            )
        }
        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(aiIconsName = "Neon"),
        )

        val deleteAiIconsUseCase = DeleteAiIconsUseCase(
            aiIconsRepository = aiIconsRepository,
            userDataRepository = userDataRepository,
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val deleted = deleteAiIconsUseCase("Neon")

        assertTrue(deleted)
        assertNull(aiIconsRepository.getAiIconsByName("Neon"))
        assertFalse(aiIconsDirectory.exists())
        assertEquals("", userDataRepository.userDataFlow.first().iconsSettings.aiIconsName)
    }

    @Test
    fun `deleteAiIcons retains room entry when directory deletion fails and succeeds when directory is already missing`() = runTest {
        val failingFileManager = TempFileManager(tempDir, failDeleteDirectory = true)
        val aiIconsRootDirectory = failingFileManager.getFilesDirectory(FileManager.AI_ICONS_DIR)
        val existingDir = File(aiIconsRootDirectory, "Locked").apply { mkdirs() }
        File(existingDir, "icon1").writeBytes(byteArrayOf(1, 2, 3))

        val aiIconsRepository = FakeAiIconsRepository().apply {
            upsertAiIcons(
                AiIcons(
                    name = "Locked",
                    stylePrompt = "locked",
                    previewIcon = File(existingDir, "icon1").absolutePath,
                    createdAt = 100L,
                ),
            )
            upsertAiIcons(
                AiIcons(
                    name = "MissingDir",
                    stylePrompt = "missing",
                    previewIcon = "",
                    createdAt = 200L,
                ),
            )
        }
        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(aiIconsName = "Locked"),
        )

        val deleteAiIconsUseCase = DeleteAiIconsUseCase(
            aiIconsRepository = aiIconsRepository,
            userDataRepository = userDataRepository,
            fileManager = failingFileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val lockedDeleted = deleteAiIconsUseCase("Locked")
        assertFalse(lockedDeleted)
        assertTrue(existingDir.exists())
        assertEquals("Locked", aiIconsRepository.getAiIconsByName("Locked")?.name)
        assertEquals("Locked", userDataRepository.userDataFlow.first().iconsSettings.aiIconsName)

        val missingDirDeleted = deleteAiIconsUseCase("MissingDir")
        assertTrue(missingDirDeleted)
        assertNull(aiIconsRepository.getAiIconsByName("MissingDir"))
    }

    @Test
    fun `deleteAiIcons enforces valid path segment precondition`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val aiIconsRootDirectory = fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR)
        val existingDir = File(aiIconsRootDirectory, "Neon").apply { mkdirs() }
        val deleteAiIconsUseCase = DeleteAiIconsUseCase(
            aiIconsRepository = FakeAiIconsRepository(),
            userDataRepository = fakeUserDataRepository(),
            fileManager = fileManager,
            ioDispatcher = Dispatchers.Unconfined,
        )

        for (invalidName in listOf("", "   ", " Neon ", ".", "..", "../escape", "a/b", "a\\b")) {
            try {
                deleteAiIconsUseCase(invalidName)
                fail<Unit>("Expected IllegalArgumentException for invalid name: '$invalidName'")
            } catch (_: IllegalArgumentException) {
                // Expected precondition failure
            }
        }

        assertTrue(aiIconsRootDirectory.exists())
        assertTrue(existingDir.exists())
    }

    @Test
    fun `testAiIconsConnection trims credentials and enforces required field preconditions`() = runTest {
        val aiIconsRepository = FakeAiIconsRepository()
        val testUseCase = TestAiIconsConnectionUseCase(
            aiIconsRepository = aiIconsRepository,
            defaultDispatcher = Dispatchers.Unconfined,
        )

        try {
            testUseCase(aiIconsSettings = AiIconsSettings())
            fail<Unit>("Expected IllegalArgumentException for missing baseUrl and model")
        } catch (_: IllegalArgumentException) {
            // Expected precondition failure
        }

        val configuredResult = testUseCase(
            aiIconsSettings = AiIconsSettings(
                baseUrl = " https://generativelanguage.googleapis.com/v1beta ",
                model = " gemini-2.5-flash-image ",
                apiKey = " gemini-secret ",
                apiFormat = AiImageApiFormat.Gemini,
            ),
        )
        assertEquals(AiConnectionTestResult.Success, configuredResult)
        assertEquals("https://generativelanguage.googleapis.com/v1beta", aiIconsRepository.lastBaseUrl)
        assertEquals("gemini-secret", aiIconsRepository.lastApiKey)
        assertEquals("gemini-2.5-flash-image", aiIconsRepository.lastModel)
    }

    @Test
    fun `getIconPackFilePaths resolves Default IconPack and AiIcons sources`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()

        val iconPackDir = File(
            fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
            "com.pack.one",
        ).apply { mkdirs() }
        val packIconFile = File(iconPackDir, "com.app.a_.Main").apply { writeBytes(byteArrayOf(1)) }

        val aiIconsDir = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
            "Cyber",
        ).apply { mkdirs() }
        val aiIconFile = File(aiIconsDir, "com.app.a_.Main").apply { writeBytes(byteArrayOf(2)) }

        val components = listOf("com.app.a/.Main", "com.app.missing/.Main")

        assertTrue(
            getIconPackFilePaths(
                activeIconSource = ActiveIconSource.Default,
                componentNames = components,
                fileManager = fileManager,
                iconKeyGenerator = iconKeyGenerator,
            ).isEmpty(),
        )

        val packPaths = getIconPackFilePaths(
            activeIconSource = ActiveIconSource.IconPack("com.pack.one"),
            componentNames = components,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
        )
        assertEquals(packIconFile.absolutePath, packPaths["com.app.a/.Main"])
        assertNull(packPaths["com.app.missing/.Main"])

        val aiPaths = getIconPackFilePaths(
            activeIconSource = ActiveIconSource.AiIcons("Cyber"),
            componentNames = components,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
        )
        assertEquals(aiIconFile.absolutePath, aiPaths["com.app.a/.Main"])
        assertNull(aiPaths["com.app.missing/.Main"])
    }

    @Test
    fun `iconsSettings activeIconSource follows persisted iconSource while preserving selections`() {
        val baseSettings = IconsSettings(
            iconPackPackageName = "com.pack.one",
            aiIconsName = "Cyber",
        )

        assertEquals(
            ActiveIconSource.Default,
            baseSettings.copy(iconSource = IconSource.Default).activeIconSource,
        )
        assertEquals(
            ActiveIconSource.IconPack("com.pack.one"),
            baseSettings.copy(iconSource = IconSource.IconPack).activeIconSource,
        )
        assertEquals(
            ActiveIconSource.AiIcons("Cyber"),
            baseSettings.copy(iconSource = IconSource.AiIcons).activeIconSource,
        )
        assertEquals(
            ActiveIconSource.Default,
            IconsSettings(iconSource = IconSource.IconPack, iconPackPackageName = "").activeIconSource,
        )
        assertEquals(
            ActiveIconSource.Default,
            IconsSettings(iconSource = IconSource.AiIcons, aiIconsName = "").activeIconSource,
        )
    }

    @Test
    fun `publishPreview replaces existing set membership and removes excluded icons`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")
        createSourceIcon(iconsDir, "0_com.app.b/.Main")
        createSourceIcon(iconsDir, "0_com.app.c/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "image-model",
                ),
            ),
        )
        val appInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo(componentName = "com.app.a/.Main", label = "Alpha"),
                eblanApplicationInfo(componentName = "com.app.b/.Main", label = "Beta"),
                eblanApplicationInfo(componentName = "com.app.c/.Main", label = "Gamma"),
            ),
        )
        val gridRepo = FakeApplicationInfoGridItemRepository(emptyList())
        var generationVersion = 1
        val aiIconsRepository = FakeAiIconsRepository(
            networkHandler = { AiIconNetworkResult.Success(byteArrayOf(generationVersion.toByte(), 2, 3)) },
        )

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = appInfoRepository,
            applicationInfoGridItemRepository = gridRepo,
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Initial published set has Alpha, Beta, and Gamma.
        generateAiIconsUseCase(
            name = "Minimal",
            stylePrompt = "v1",
            aiIconsScope = AiIconsScope.AllApps,
        )

        val publishedDir = File(fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR), "Minimal")
        val publishedAlphaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.a/.Main"))
        val publishedBetaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.b/.Main"))
        val publishedGammaFile = File(publishedDir, iconKeyGenerator.getHashedName("com.app.c/.Main"))
        assertTrue(publishedAlphaFile.isFile)
        assertTrue(publishedBetaFile.isFile)
        assertTrue(publishedGammaFile.isFile)

        // Stage a partial preview missing Beta and Gamma (without explicit removal): both must be preserved.
        generationVersion = 2
        val partialSessionId = "session-partial"
        val partialPreviewResult = generateAiIconsUseCase(
            name = "Minimal",
            stylePrompt = "v2",
            aiIconsScope = AiIconsScope.Selected(setOf("com.app.a/.Main")),
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = partialSessionId,
        ) as AiIconsGenerationResult.Completed

        val publishAiIconsPreviewUseCase = PublishAiIconsPreviewUseCase(
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val partialPublished = publishAiIconsPreviewUseCase(
            name = "Minimal",
            stylePrompt = "v2",
            previewSessionId = partialSessionId,
            generatedItems = partialPreviewResult.generatedItems,
        )

        assertNotNull(partialPublished)
        assertEquals(publishedAlphaFile.absolutePath, partialPublished?.single()?.filePath)
        assertTrue(publishedAlphaFile.isFile)
        assertEquals(2.toByte(), publishedAlphaFile.readBytes()[0])
        assertTrue(publishedBetaFile.isFile)
        assertEquals(1.toByte(), publishedBetaFile.readBytes()[0])
        assertTrue(publishedGammaFile.isFile)
        assertEquals(1.toByte(), publishedGammaFile.readBytes()[0])

        // Stage a preview omitting Gamma and explicitly removing Beta:
        // only explicitly removed Beta is deleted; untouched Gamma must survive.
        generationVersion = 3
        val explicitRemovalSessionId = "session-explicit-remove"
        val explicitRemovalPreviewResult = generateAiIconsUseCase(
            name = "Minimal",
            stylePrompt = "v3",
            aiIconsScope = AiIconsScope.Selected(setOf("com.app.a/.Main", "com.app.b/.Main")),
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = explicitRemovalSessionId,
        ) as AiIconsGenerationResult.Completed

        val keptAfterRemoval = explicitRemovalPreviewResult.generatedItems.filter { currentItem ->
            currentItem.componentName == "com.app.a/.Main"
        }
        assertEquals(1, keptAfterRemoval.size)

        val removedPublished = publishAiIconsPreviewUseCase(
            name = "Minimal",
            stylePrompt = "v3",
            previewSessionId = explicitRemovalSessionId,
            generatedItems = keptAfterRemoval,
            removedComponentNames = setOf("com.app.b/.Main"),
        )

        assertNotNull(removedPublished)
        assertEquals(publishedAlphaFile.absolutePath, removedPublished?.single()?.filePath)
        assertTrue(publishedAlphaFile.isFile)
        assertEquals(3.toByte(), publishedAlphaFile.readBytes()[0])
        assertFalse(publishedBetaFile.exists())
        assertTrue(publishedGammaFile.isFile)
        assertEquals(1.toByte(), publishedGammaFile.readBytes()[0])
        assertEquals(
            setOf(publishedAlphaFile.name, publishedGammaFile.name),
            publishedDir.listFiles().orEmpty().map(File::getName).toSet(),
        )
        assertEquals(publishedAlphaFile.absolutePath, aiIconsRepository.getAiIconsByName("Minimal")?.previewIcon)

        // Repopulate Beta, then run a confirmed full replacement (replaceExisting = true):
        // both Beta and untouched Gamma must be deleted.
        File(publishedDir, publishedBetaFile.name).writeBytes(byteArrayOf(9, 9, 9))
        assertTrue(publishedBetaFile.isFile)

        generationVersion = 4
        val replaceSessionId = "session-replace"
        val replacePreviewResult = generateAiIconsUseCase(
            name = "Minimal",
            stylePrompt = "v4",
            aiIconsScope = AiIconsScope.Selected(setOf("com.app.a/.Main")),
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = replaceSessionId,
        ) as AiIconsGenerationResult.Completed

        val replacedPublished = publishAiIconsPreviewUseCase(
            name = "Minimal",
            stylePrompt = "v4",
            previewSessionId = replaceSessionId,
            generatedItems = replacePreviewResult.generatedItems,
            replaceExisting = true,
        )

        assertNotNull(replacedPublished)
        assertEquals(publishedAlphaFile.absolutePath, replacedPublished?.single()?.filePath)
        assertTrue(publishedAlphaFile.isFile)
        assertEquals(4.toByte(), publishedAlphaFile.readBytes()[0])
        assertFalse(publishedBetaFile.exists())
        assertFalse(publishedGammaFile.exists())
        assertEquals(setOf(publishedAlphaFile.name), publishedDir.listFiles().orEmpty().map(File::getName).toSet())
    }

    @Test
    fun `generateIcons excludes removed components and matches home screen items by profile serial`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        val personalMailBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x01)
        val workMailBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x02)
        createSourceIcon(iconsDir, "0_com.app.mail/.Main", personalMailBytes)
        createSourceIcon(iconsDir, "10_com.app.mail/.Main", workMailBytes)
        createSourceIcon(iconsDir, "0_com.app.excluded/.Main")

        val userDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "image-model",
                ),
            ),
        )
        val appInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(
                eblanApplicationInfo(
                    componentName = "com.app.mail/.Main",
                    label = "Personal Mail",
                    serialNumber = 0L,
                ),
                eblanApplicationInfo(
                    componentName = "com.app.mail/.Main",
                    label = "Work Mail",
                    serialNumber = 10L,
                ),
                eblanApplicationInfo(
                    componentName = "com.app.excluded/.Main",
                    label = "Excluded",
                    serialNumber = 0L,
                ),
            ),
        )
        val gridRepo = FakeApplicationInfoGridItemRepository(
            listOf(
                applicationInfoGridItem(
                    componentName = "com.app.mail/.Main",
                    label = "Work Mail",
                    serialNumber = 10L,
                ),
                applicationInfoGridItem(
                    componentName = "com.app.excluded/.Main",
                    label = "Excluded",
                    serialNumber = 0L,
                ),
            ),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = userDataRepository,
            eblanApplicationInfoRepository = appInfoRepository,
            applicationInfoGridItemRepository = gridRepo,
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val result = generateAiIconsUseCase(
            name = "WorkSet",
            stylePrompt = "clean",
            aiIconsScope = AiIconsScope.HomeScreen,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = "session-work",
            excludedComponentNames = setOf("com.app.excluded/.Main"),
        ) as AiIconsGenerationResult.Completed

        assertEquals(listOf("Work Mail"), aiIconsRepository.requestedLabels)
        assertEquals(1, aiIconsRepository.requestedSourceBytes.size)
        assertTrue(workMailBytes.contentEquals(aiIconsRepository.requestedSourceBytes.single()))
        assertEquals(listOf("com.app.mail/.Main"), result.generatedItems.map { item -> item.componentName })
    }

    @Test
    fun `deletePreviewItem reports deletion outcome for existing, missing, and undeletable entries`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val previewDir = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
            "session-delete-item",
        )
        previewDir.mkdirs()
        val alphaFile = File(previewDir, iconKeyGenerator.getHashedName("com.app.a/.Main"))
        val betaFile = File(previewDir, iconKeyGenerator.getHashedName("com.app.b/.Main"))
        val undeletableEntry = File(previewDir, iconKeyGenerator.getHashedName("com.app.c/.Main"))
        alphaFile.writeBytes(byteArrayOf(1, 2, 3))
        betaFile.writeBytes(byteArrayOf(4, 5, 6))
        undeletableEntry.mkdirs()
        File(undeletableEntry, "nested").writeBytes(byteArrayOf(7))

        val deleteAiIconsPreviewItemUseCase = DeleteAiIconsPreviewItemUseCase(
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val deletedExisting = deleteAiIconsPreviewItemUseCase(
            previewSessionId = "session-delete-item",
            componentName = "com.app.b/.Main",
        )
        val deletedMissing = deleteAiIconsPreviewItemUseCase(
            previewSessionId = "session-delete-item",
            componentName = "com.app.b/.Main",
        )
        val deletedUndeletable = deleteAiIconsPreviewItemUseCase(
            previewSessionId = "session-delete-item",
            componentName = "com.app.c/.Main",
        )

        assertTrue(deletedExisting)
        assertTrue(deletedMissing)
        assertFalse(deletedUndeletable)
        assertTrue(alphaFile.isFile)
        assertFalse(betaFile.exists())
        assertTrue(undeletableEntry.exists())
    }

    @Test
    fun `applyPreview returns published paths on settings write failure and succeeds on retry`() = runTest {
        val fileManager = TempFileManager(tempDir)
        val iconKeyGenerator = SimpleIconKeyGenerator()
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        createSourceIcon(iconsDir, "0_com.app.a/.Main")

        val baseUserDataRepository = fakeUserDataRepository(
            iconsSettings = IconsSettings(
                aiIconsSettings = AiIconsSettings(
                    baseUrl = "https://example.com/v1",
                    model = "image-model",
                ),
            ),
        )
        var failUpdateIconsSettings = true
        val flakyUserDataRepository = object : UserDataRepository by baseUserDataRepository {
            override suspend fun updateIconsSettings(iconsSettings: IconsSettings) {
                if (failUpdateIconsSettings) {
                    throw IllegalStateException("Disk full")
                }
                baseUserDataRepository.updateIconsSettings(iconsSettings)
            }
        }
        val appInfoRepository = FakeEblanApplicationInfoRepository(
            listOf(eblanApplicationInfo(componentName = "com.app.a/.Main", label = "Alpha")),
        )
        val aiIconsRepository = FakeAiIconsRepository()

        val generateAiIconsUseCase = GenerateAiIconsUseCase(
            userDataRepository = baseUserDataRepository,
            eblanApplicationInfoRepository = appInfoRepository,
            applicationInfoGridItemRepository = FakeApplicationInfoGridItemRepository(emptyList()),
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            imageSerializer = FakeImageSerializer(),
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val previewResult = generateAiIconsUseCase(
            name = "Retro",
            stylePrompt = "retro",
            aiIconsScope = AiIconsScope.AllApps,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = "session-apply",
        ) as AiIconsGenerationResult.Completed

        val publishAiIconsPreviewUseCase = PublishAiIconsPreviewUseCase(
            aiIconsRepository = aiIconsRepository,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val applyAiIconsPreviewUseCase = ApplyAiIconsPreviewUseCase(
            publishAiIconsPreviewUseCase = publishAiIconsPreviewUseCase,
            userDataRepository = flakyUserDataRepository,
        )

        val firstAttempt = applyAiIconsPreviewUseCase(
            name = "Retro",
            stylePrompt = "retro",
            previewSessionId = "session-apply",
            generatedItems = previewResult.generatedItems,
        ) as AiIconsApplyResult.Failed

        assertTrue(firstAttempt.isPublished)
        assertEquals("Disk full", firstAttempt.message)
        val publishedAlphaFile = File(
            File(fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR), "Retro"),
            iconKeyGenerator.getHashedName("com.app.a/.Main"),
        )
        assertEquals(publishedAlphaFile.absolutePath, firstAttempt.publishedItems?.single()?.filePath)
        assertTrue(publishedAlphaFile.isFile)

        failUpdateIconsSettings = false
        val retryAttempt = applyAiIconsPreviewUseCase(
            name = "Retro",
            stylePrompt = "retro",
            previewSessionId = "session-apply",
            generatedItems = firstAttempt.publishedItems.orEmpty(),
            alreadyPublished = firstAttempt.isPublished,
        )

        assertEquals(AiIconsApplyResult.Applied, retryAttempt)
        assertEquals(IconSource.AiIcons, baseUserDataRepository.userDataFlow.first().iconsSettings.iconSource)
        assertEquals("Retro", baseUserDataRepository.userDataFlow.first().iconsSettings.aiIconsName)
    }

    private fun fakeUserDataRepository(
        iconsSettings: IconsSettings = IconsSettings(),
        aiOrganizerSettings: AiOrganizerSettings = AiOrganizerSettings(),
    ): FakeUserDataRepository {
        val gridItemSettings = getGridItemSettings()
        return FakeUserDataRepository(
            UserData(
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
                ),
                iconsSettings = iconsSettings,
                experimentalSettings = ExperimentalSettings(
                    syncData = false,
                    firstLaunch = false,
                    lockMovement = false,
                    animations = false,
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
                aiOrganizerSettings = aiOrganizerSettings,
            ),
        )
    }

    private fun createSourceIcon(
        iconsDir: File,
        fileName: String,
        bytes: ByteArray = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47),
    ) {
        File(iconsDir, fileName.replace('/', '_')).writeBytes(bytes)
    }

    private fun eblanApplicationInfo(
        componentName: String,
        label: String,
        serialNumber: Long = 0L,
    ): EblanApplicationInfo = EblanApplicationInfo(
        componentName = componentName,
        serialNumber = serialNumber,
        packageName = componentName.substringBefore('/'),
        icon = null,
        label = label,
        customIcon = null,
        customLabel = null,
        isHidden = false,
        firstInstallTime = 0L,
        lastUpdateTime = 0L,
        flags = 0,
        folderIndex = 0,
        folderId = null,
    )

    private fun applicationInfoGridItem(
        componentName: String,
        label: String,
        serialNumber: Long = 0L,
    ): ApplicationInfoGridItem = ApplicationInfoGridItem(
        id = "$serialNumber:$componentName",
        page = 0,
        startColumn = 0,
        startRow = 0,
        columnSpan = 1,
        rowSpan = 1,
        associate = Associate.Grid,
        componentName = componentName,
        packageName = componentName.substringBefore('/'),
        icon = null,
        label = label,
        override = false,
        serialNumber = serialNumber,
        customIcon = null,
        customLabel = null,
        gridItemSettings = getGridItemSettings(),
        doubleTap = getEblanAction(),
        swipeUp = getEblanAction(),
        swipeDown = getEblanAction(),
        index = 0,
        folderId = null,
    )

    private class TempFileManager(
        private val rootDir: File,
        private val failDeleteDirectory: Boolean = false,
    ) : FileManager {
        override suspend fun getFilesDirectory(name: String): File = File(rootDir, name).apply { if (!exists()) mkdirs() }

        override suspend fun updateAndGetFilePath(
            directory: File,
            name: String,
            byteArray: ByteArray,
        ): String {
            if (!directory.exists()) directory.mkdirs()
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

    private class SimpleIconKeyGenerator : IconKeyGenerator {
        override suspend fun getActivityIconKey(serialNumber: Long, componentName: String): String = "${serialNumber}_${componentName.replace('/', '_')}"

        override suspend fun getShortcutIconKey(
            serialNumber: Long,
            packageName: String,
            id: String,
        ): String = "${serialNumber}_${packageName}_$id"

        override suspend fun getWidgetPreviewKey(serialNumber: Long, componentName: String): String = "${serialNumber}_${componentName.replace('/', '_')}"

        override suspend fun getHashedName(name: String): String = name.replace('/', '_')
    }

    private class FakeImageSerializer(
        private val transform: (ByteArray) -> ByteArray? = { it },
    ) : ImageSerializer {
        override suspend fun createNormalizedIconByteArray(
            byteArray: ByteArray,
            sizePx: Int,
        ): ByteArray? = transform(byteArray)
    }

    private class FakeAiIconsRepository(
        private val networkHandler: (appLabel: String) -> AiIconNetworkResult = {
            AiIconNetworkResult.Success(byteArrayOf(10, 20, 30))
        },
    ) : AiIconsRepository {
        private val items = LinkedHashMap<String, AiIcons>()
        private val flow = MutableStateFlow<List<AiIcons>>(emptyList())

        val requestedLabels = mutableListOf<String>()
        val requestedSourceBytes = mutableListOf<ByteArray>()
        var lastBaseUrl: String? = null
        var lastModel: String? = null
        var lastApiKey: String? = null

        override val aiIconsFlow: Flow<List<AiIcons>> = flow

        override suspend fun getAiIcons(): List<AiIcons> = items.values.toList()

        override suspend fun getAiIconsByName(name: String): AiIcons? = items[name]

        override suspend fun upsertAiIcons(aiIcons: AiIcons): Long {
            items[aiIcons.name] = aiIcons
            flow.value = items.values.toList()
            return 1L
        }

        override suspend fun deleteAiIcons(aiIcons: AiIcons) {
            items.remove(aiIcons.name)
            flow.value = items.values.toList()
        }

        override suspend fun deleteAiIconsByName(name: String) {
            items.remove(name)
            flow.value = items.values.toList()
        }

        override suspend fun generateIcon(
            baseUrl: String,
            model: String,
            apiKey: String,
            apiFormat: AiImageApiFormat,
            stylePrompt: String,
            appLabel: String,
            sourceIconBytes: ByteArray,
        ): AiIconNetworkResult {
            lastBaseUrl = baseUrl
            lastModel = model
            lastApiKey = apiKey
            requestedLabels += appLabel
            requestedSourceBytes += sourceIconBytes
            return networkHandler(appLabel)
        }

        override suspend fun testConnection(
            baseUrl: String,
            model: String,
            apiKey: String,
            apiFormat: AiImageApiFormat,
        ): AiConnectionTestResult {
            lastBaseUrl = baseUrl
            lastModel = model
            lastApiKey = apiKey
            return AiConnectionTestResult.Success
        }
    }

    private class FakeEblanApplicationInfoRepository(
        private val apps: List<EblanApplicationInfo>,
    ) : EblanApplicationInfoRepository {
        override val eblanApplicationInfosFlow: Flow<List<EblanApplicationInfo>> = flowOf(apps)
        override suspend fun getEblanApplicationInfos(): List<EblanApplicationInfo> = apps
        override suspend fun upsertEblanApplicationInfo(eblanApplicationInfo: EblanApplicationInfo) = Unit
        override suspend fun deleteEblanApplicationInfoByPackageName(serialNumber: Long, packageName: String) = Unit
        override suspend fun deleteEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit
        override suspend fun upsertSyncEblanApplicationInfos(syncEblanApplicationInfos: List<SyncEblanApplicationInfo>) = Unit
        override suspend fun deleteSyncEblanApplicationInfos(deleteEblanApplicationInfos: List<DeleteEblanApplicationInfo>) = Unit
        override suspend fun updateEblanApplicationInfo(eblanApplicationInfo: EblanApplicationInfo) = Unit
        override suspend fun getEblanApplicationInfoByComponentName(serialNumber: Long, componentName: String): EblanApplicationInfo? = null
        override suspend fun getEblanApplicationInfosByPackageName(serialNumber: Long, packageName: String): List<EblanApplicationInfo> = emptyList()
        override fun getEblanApplicationInfoTagsFlow(serialNumber: Long, componentName: String): Flow<List<EblanApplicationInfoTag>> = flowOf(emptyList())
        override suspend fun getEblanApplicationInfosByTagId(id: Long): List<EblanApplicationInfo> = emptyList()
        override suspend fun getEblanApplicationInfosWithoutTag(): List<EblanApplicationInfo> = emptyList()
        override suspend fun updateEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit
        override suspend fun upsertEblanApplicationInfos(eblanApplicationInfos: List<EblanApplicationInfo>) = Unit
    }

    private class FakeApplicationInfoGridItemRepository(
        private val items: List<ApplicationInfoGridItem>,
    ) : ApplicationInfoGridItemRepository {
        override suspend fun getApplicationInfoGridItems(): List<ApplicationInfoGridItem> = items
        override suspend fun updateApplicationInfoGridItem(applicationInfoGridItem: ApplicationInfoGridItem) = Unit
        override suspend fun deleteApplicationInfoGridItems(applicationInfoGridItems: List<ApplicationInfoGridItem>) = Unit
        override suspend fun deleteApplicationInfoGridItem(applicationInfoGridItem: ApplicationInfoGridItem) = Unit
        override suspend fun getApplicationInfoGridItemsByPackageName(serialNumber: Long, packageName: String): List<ApplicationInfoGridItem> = emptyList()
        override suspend fun deleteApplicationInfoGridItem(serialNumber: Long, packageName: String) = Unit
        override suspend fun updatePartialApplicationInfoGridItems(partialApplicationInfoGridItems: List<PartialApplicationInfoGridItem>) = Unit
        override suspend fun insertApplicationInfoGridItems(applicationInfoGridItems: List<ApplicationInfoGridItem>) = Unit
        override suspend fun insertApplicationInfoGridItem(applicationInfoGridItem: ApplicationInfoGridItem) = Unit
        override suspend fun upsertApplicationInfoGridItem(applicationInfoGridItem: ApplicationInfoGridItem) = Unit
        override suspend fun upsertApplicationInfoGridItems(applicationInfoGridItems: List<ApplicationInfoGridItem>) = Unit
        override suspend fun deleteApplicationInfoGridItemById(id: String) = Unit
    }
}
