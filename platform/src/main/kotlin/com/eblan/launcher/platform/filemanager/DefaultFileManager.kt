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
import java.io.FileOutputStream
import java.io.IOException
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
        if (!directory.exists() && !directory.mkdirs()) {
            return@withContext null
        }

        val file = File(directory, name)
        val oldFile = readFileBytes(file)

        if (oldFile.contentEquals(byteArray)) {
            file.absolutePath
        } else {
            val tempFile = File(directory, "$name.tmp")

            try {
                FileOutputStream(tempFile).use { fos ->
                    fos.write(byteArray)
                    fos.flush()
                }

                if (tempFile.renameTo(file)) {
                    file.absolutePath
                } else if (file.exists() && file.delete() && tempFile.renameTo(file)) {
                    file.absolutePath
                } else {
                    tempFile.delete()
                    null
                }
            } catch (_: IOException) {
                tempFile.delete()
                null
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
