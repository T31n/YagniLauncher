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
package com.eblan.launcher.domain.usecase.folder

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.platform.ContentResolverWrapper
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.usecase.util.getCustomIcon
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Replaces a folder's saved icon using an image referenced by a content URI. */
class UpdateFolderEblanApplicationInfoCustomIconUseCase @Inject constructor(
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val contentResolverWrapper: ContentResolverWrapper,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Saves the image at [uri] and persists the folder with the new icon path.
     *
     * If the URI cannot be read, no repository update is made.
     *
     * @param folderEblanApplicationInfo The folder whose icon should be replaced.
     * @param uri The URI of the replacement image.
     */
    suspend operator fun invoke(
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        uri: String,
    ) = updateCustomIcon(folderEblanApplicationInfo = folderEblanApplicationInfo) {
        getCustomIcon(
            contentResolverWrapper = contentResolverWrapper,
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            uri = uri,
        )
    }

    /**
     * Saves [byteArray] and persists the folder with the new icon path.
     *
     * If writing fails, no repository update is made.
     *
     * @param folderEblanApplicationInfo The folder whose icon should be replaced.
     * @param byteArray The encoded bytes of the replacement image.
     */
    suspend operator fun invoke(
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        byteArray: ByteArray,
    ) = updateCustomIcon(folderEblanApplicationInfo = folderEblanApplicationInfo) {
        getCustomIcon(
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
            byteArray = byteArray,
        )
    }

    private suspend fun updateCustomIcon(
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        resolveIcon: suspend () -> String?,
    ) = withContext(ioDispatcher) {
        val icon = resolveIcon() ?: return@withContext

        folderEblanApplicationInfoRepository.upsertFolderEblanApplicationInfo(
            folderEblanApplicationInfo.copy(
                icon = icon,
            ),
        )
    }
}
