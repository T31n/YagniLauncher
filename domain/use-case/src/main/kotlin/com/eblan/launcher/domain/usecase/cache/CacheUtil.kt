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

import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.FileReferenceRepository
import java.io.File

/** Cache directories whose files are tracked by a path column in the database. */
internal val referenceCheckedDirectoryNames = listOf(
    FileManager.ICONS_DIR,
    FileManager.THEMED_ICONS_DIR,
    FileManager.WIDGETS_DIR,
    FileManager.SHORTCUTS_DIR,
    FileManager.SHORTCUT_INTENT_ICONS_DIR,
    FileManager.CUSTOM_ICONS_DIR,
)

/** Legacy icon cache directories replaced by [FileManager.THEMED_ICONS_DIR]. */
private val legacyReferenceCheckedDirectoryNames = listOf(
    "tinted_icons",
    "shaped_icons",
    "tinted_shaped_icons",
)

/**
 * The result of scanning the cache.
 *
 * @property totalSize Total size in bytes of all files in the managed cache directories.
 * @property reclaimableSize Total size in bytes of unreferenced files that can be deleted.
 * @property unreferencedFiles The files that are not used anymore and can be deleted.
 * @property removableDirectories Legacy and abandoned cache directories that can be removed once empty.
 */
internal data class CacheSnapshot(
    val totalSize: Long,
    val reclaimableSize: Long,
    val unreferencedFiles: List<File>,
    val removableDirectories: List<File>,
)

/** Loads everything [scanCache] needs from the file system and the database. */
internal suspend fun getCacheSnapshot(
    fileManager: FileManager,
    fileReferenceRepository: FileReferenceRepository,
    eblanIconPackInfoRepository: EblanIconPackInfoRepository,
): CacheSnapshot {
    val referenceCheckedDirectories = referenceCheckedDirectoryNames.map { currentDirectoryName ->
        fileManager.getFilesDirectory(currentDirectoryName)
    }

    val filesRoot = referenceCheckedDirectories.firstOrNull()?.parentFile

    val legacyDirectories = legacyReferenceCheckedDirectoryNames.mapNotNull { legacyDirectoryName ->
        filesRoot?.let { currentRoot -> File(currentRoot, legacyDirectoryName) }
            ?.takeIf(File::isDirectory)
    }

    val storedIconPackPackageNames = eblanIconPackInfoRepository
        .getEblanIconPacks()
        .mapTo(hashSetOf()) { currentEblanIconPackInfo ->
            currentEblanIconPackInfo.packageName
        }

    val iconPacksRoot = filesRoot
        ?.let { currentRoot -> File(currentRoot, FileManager.ICON_PACKS_DIR) }
        ?.takeIf(File::isDirectory)

    val abandonedIconPackDirectories = iconPacksRoot
        ?.listFiles()
        ?.filter { currentEntry ->
            currentEntry.isDirectory && currentEntry.name !in storedIconPackPackageNames
        }
        .orEmpty()

    val abandonedIconPackSubdirectories = abandonedIconPackDirectories.flatMap { currentAbandonedDirectory ->
        currentAbandonedDirectory.walkBottomUp()
            .filter(File::isDirectory)
            .toList()
    }

    return scanCache(
        referenceCheckedDirectories = referenceCheckedDirectories + legacyDirectories,
        abandonedIconPackDirectories = abandonedIconPackDirectories,
        removableDirectories = legacyDirectories + abandonedIconPackSubdirectories,
        referencedPaths = fileReferenceRepository.getReferencedFilePaths(),
    )
}

/**
 * Splits the cached files into the ones that are still in use and the ones that can be deleted.
 *
 * @param referenceCheckedDirectories Flat directories whose files are tracked by the database.
 * @param abandonedIconPackDirectories Icon-pack directories with no stored pack row in the database.
 * @param removableDirectories Legacy and abandoned cache directories that can be removed once empty.
 * @param referencedPaths File paths that are referenced by the database.
 */
private fun scanCache(
    referenceCheckedDirectories: List<File>,
    abandonedIconPackDirectories: List<File>,
    removableDirectories: List<File>,
    referencedPaths: Collection<String>,
): CacheSnapshot {
    fun File.toCacheKey(): String = "${parentFile?.name.orEmpty()}/$name"

    val referencedKeys = referencedPaths.mapTo(hashSetOf()) { currentReferencedPath ->
        File(currentReferencedPath).toCacheKey()
    }

    var totalSize = 0L

    var reclaimableSize = 0L

    val unreferencedFiles = mutableListOf<File>()

    referenceCheckedDirectories.forEach { currentDirectory ->
        currentDirectory.listFiles()?.filter { currentFile -> currentFile.isFile }?.forEach { currentFile ->
            val fileSize = currentFile.length()
            totalSize += fileSize

            if (currentFile.toCacheKey() !in referencedKeys) {
                unreferencedFiles += currentFile
                reclaimableSize += fileSize
            }
        }
    }

    abandonedIconPackDirectories.forEach { currentAbandonedDirectory ->
        currentAbandonedDirectory.walkBottomUp()
            .filter(File::isFile)
            .forEach { currentFile ->
                val fileSize = currentFile.length()
                totalSize += fileSize
                reclaimableSize += fileSize
                unreferencedFiles += currentFile
            }
    }

    return CacheSnapshot(
        totalSize = totalSize,
        reclaimableSize = reclaimableSize,
        unreferencedFiles = unreferencedFiles,
        removableDirectories = removableDirectories,
    )
}
