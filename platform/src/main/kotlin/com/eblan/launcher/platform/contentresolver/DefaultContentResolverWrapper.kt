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
package com.eblan.launcher.platform.contentresolver

import android.content.Context
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.platform.ContentResolverWrapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class DefaultContentResolverWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : ContentResolverWrapper {
    private val contentResolver = context.contentResolver

    override suspend fun openInputStream(uri: String): ByteArray? = withContext(ioDispatcher) {
        contentResolver.openInputStream(uri.toUri())?.use { currentInputStream ->
            currentInputStream.readBytes()
        }
    }

    override suspend fun openBoundedInputStream(uri: String, maximumByteCount: Int): ByteArray? = withContext(ioDispatcher) {
        contentResolver.openInputStream(uri.toUri())?.use { currentInputStream ->
            val readBuffer = ByteArray(maximumByteCount + 1)
            var totalReadByteCount = 0

            while (totalReadByteCount < readBuffer.size) {
                val currentReadByteCount = currentInputStream.read(
                    readBuffer,
                    totalReadByteCount,
                    readBuffer.size - totalReadByteCount,
                )

                if (currentReadByteCount == -1) break

                totalReadByteCount += currentReadByteCount
            }

            if (totalReadByteCount == 0 || totalReadByteCount > maximumByteCount) {
                null
            } else {
                readBuffer.copyOf(totalReadByteCount)
            }
        }
    }

    override suspend fun getDisplayName(uri: String): String? = withContext(ioDispatcher) {
        contentResolver.query(uri.toUri(), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { currentCursor ->
            if (currentCursor.moveToFirst()) {
                currentCursor.getString(0)
            } else {
                null
            }
        }
    }
}
