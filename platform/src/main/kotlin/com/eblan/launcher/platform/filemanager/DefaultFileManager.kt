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
package com.eblan.launcher.platform.filemanager

import android.content.Context
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.platform.FileManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import javax.inject.Inject

internal class DefaultFileManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : FileManager {
    override suspend fun getFilesDirectory(name: String): File = withContext(ioDispatcher) {
        File(context.filesDir, name).apply {
            if (!exists()) mkdirs()
        }
    }

    override suspend fun updateAndGetFilePath(
        directory: File,
        name: String,
        byteArray: ByteArray,
    ): String? = withContext(ioDispatcher) {
        val file = File(directory, name)
        val targetDirectory = file.parentFile ?: directory
        if (!targetDirectory.exists() && !targetDirectory.mkdirs()) {
            return@withContext null
        }

        if (!targetDirectory.isDirectory || file.isDirectory) {
            return@withContext null
        }

        val oldFile = readFileBytes(file)

        if (oldFile.contentEquals(byteArray)) {
            file.absolutePath
        } else {
            var tempPath: Path? = null
            var moved = false

            try {
                tempPath = Files.createTempFile(targetDirectory.toPath(), ".tmp-", ".tmp")
                Files.write(tempPath, byteArray)

                try {
                    Files.move(
                        tempPath,
                        file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        tempPath,
                        file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }

                moved = true
                file.absolutePath
            } catch (_: IOException) {
                null
            } finally {
                if (!moved && tempPath != null) {
                    try {
                        Files.deleteIfExists(tempPath)
                    } catch (_: IOException) {
                        // Best-effort cleanup of the temporary file.
                    }
                }
            }
        }
    }

    override suspend fun deleteDirectory(directory: File): Boolean = withContext(ioDispatcher) {
        if (!directory.exists()) {
            true
        } else {
            directory.deleteRecursively()
        }
    }

    private fun readFileBytes(file: File): ByteArray? = if (file.exists()) {
        try {
            FileInputStream(file).use { fis ->
                fis.readBytes()
            }
        } catch (_: IOException) {
            null
        }
    } else {
        null
    }
}
