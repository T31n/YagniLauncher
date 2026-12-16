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
package com.eblan.launcher.domain.usecase.cache

import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.FileReferenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class CacheUseCasesTest {

    @TempDir
    lateinit var tempDir: File

    @Test
    fun `reports and cleans abandoned icon pack directories while preserving stored icon packs and referenced files`() = runTest {
        val fileManager = TestFileManager(tempDir)
        val iconsDir = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        val referencedIcon = File(iconsDir, "referenced.png").apply { writeBytes(ByteArray(10)) }
        val unreferencedIcon = File(iconsDir, "unreferenced.png").apply { writeBytes(ByteArray(20)) }

        val iconPacksDir = fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR)
        val storedPackDir = File(iconPacksDir, "com.stored.pack").apply { mkdirs() }
        val storedPackIcon = File(storedPackDir, "icon1").apply { writeBytes(ByteArray(50)) }

        val abandonedPackDir = File(iconPacksDir, "com.abandoned.pack").apply { mkdirs() }
        val abandonedPackIcon = File(abandonedPackDir, "icon2").apply { writeBytes(ByteArray(30)) }

        val fileReferenceRepository = FakeFileReferenceRepository(listOf(referencedIcon.absolutePath))
        val eblanIconPackInfoRepository = FakeEblanIconPackInfoRepository(
            listOf(
                EblanIconPackInfo(
                    packageName = "com.stored.pack",
                    icon = null,
                    label = "Stored Pack",
                ),
            ),
        )

        val getCacheInfoUseCase = GetCacheInfoUseCase(
            fileManager = fileManager,
            fileReferenceRepository = fileReferenceRepository,
            eblanIconPackInfoRepository = eblanIconPackInfoRepository,
            ioDispatcher = Dispatchers.Unconfined,
        )
        val cleanUpCacheUseCase = CleanUpCacheUseCase(
            fileManager = fileManager,
            fileReferenceRepository = fileReferenceRepository,
            eblanIconPackInfoRepository = eblanIconPackInfoRepository,
            ioDispatcher = Dispatchers.Unconfined,
        )

        val cacheInfoBefore = getCacheInfoUseCase()
        assertEquals(60L, cacheInfoBefore.totalSize)
        assertEquals(50L, cacheInfoBefore.reclaimableSize)

        cleanUpCacheUseCase()

        assertTrue(referencedIcon.isFile)
        assertFalse(unreferencedIcon.exists())
        assertTrue(storedPackDir.isDirectory)
        assertTrue(storedPackIcon.isFile)
        assertFalse(abandonedPackIcon.exists())
        assertFalse(abandonedPackDir.exists())

        val cacheInfoAfter = getCacheInfoUseCase()
        assertEquals(10L, cacheInfoAfter.totalSize)
        assertEquals(0L, cacheInfoAfter.reclaimableSize)
    }

    private class TestFileManager(private val rootDirectory: File) : FileManager {
        override suspend fun getFilesDirectory(name: String): File = File(rootDirectory, name).apply { if (!exists()) mkdirs() }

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

        override suspend fun deleteDirectory(directory: File): Boolean = if (!directory.exists()) true else directory.deleteRecursively()
    }

    private class FakeFileReferenceRepository(
        private val paths: List<String>,
    ) : FileReferenceRepository {
        override suspend fun getReferencedFilePaths(): List<String> = paths
    }

    private class FakeEblanIconPackInfoRepository(
        initialEblanIconPacks: List<EblanIconPackInfo>,
    ) : EblanIconPackInfoRepository {
        private val eblanIconPacksStateFlow = MutableStateFlow(initialEblanIconPacks)

        override val eblanIconPacksFlow: Flow<List<EblanIconPackInfo>> = eblanIconPacksStateFlow

        override suspend fun getEblanIconPacks(): List<EblanIconPackInfo> = eblanIconPacksStateFlow.value

        override suspend fun getEblanIconPackByPackageName(packageName: String): EblanIconPackInfo? = eblanIconPacksStateFlow.value.firstOrNull { currentEblanIconPackInfo ->
            currentEblanIconPackInfo.packageName == packageName
        }

        override suspend fun upsertEblanIconPackInfo(eblanIconPackInfo: EblanIconPackInfo): Long = 1L

        override suspend fun deleteEblanIconPackInfo(eblanIconPackInfo: EblanIconPackInfo) {
            eblanIconPacksStateFlow.value = eblanIconPacksStateFlow.value
                .filterNot { currentEblanIconPackInfo ->
                    currentEblanIconPackInfo.packageName == eblanIconPackInfo.packageName
                }
        }
    }
}
