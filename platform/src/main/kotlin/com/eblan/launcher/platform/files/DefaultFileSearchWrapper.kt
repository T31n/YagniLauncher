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
package com.eblan.launcher.platform.files

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.SearchFileItem
import com.eblan.launcher.domain.model.search.SearchFileType
import com.eblan.launcher.domain.platform.FileSearchWrapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class DefaultFileSearchWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : FileSearchWrapper {
    private val contentResolver = context.contentResolver

    override suspend fun getSearchFileItems(
        query: String,
        enableVisualMediaFiles: Boolean,
        enableAudioFiles: Boolean,
        maxFileResults: Int,
    ): List<SearchFileItem> = withContext(ioDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() ||
            maxFileResults <= 0 ||
            (!enableVisualMediaFiles && !enableAudioFiles)
        ) {
            return@withContext emptyList()
        }

        val escapedQuery = escapeLikePattern(trimmedQuery)
        val searchFileItems = mutableListOf<SearchFileItem>()

        if (enableVisualMediaFiles && hasReadImagesPermission()) {
            searchFileItems += queryMediaCollection(
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                escapedQuery = escapedQuery,
                maxResults = maxFileResults,
                defaultMimeType = "image/*",
                searchFileType = SearchFileType.Image,
            )
        }

        if (enableVisualMediaFiles && hasReadVideosPermission()) {
            searchFileItems += queryMediaCollection(
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                escapedQuery = escapedQuery,
                maxResults = maxFileResults,
                defaultMimeType = "video/*",
                searchFileType = SearchFileType.Video,
            )
        }

        if (enableAudioFiles && hasReadAudioPermission()) {
            searchFileItems += queryMediaCollection(
                collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                escapedQuery = escapedQuery,
                maxResults = maxFileResults,
                defaultMimeType = "audio/*",
                searchFileType = SearchFileType.Audio,
            )
        }

        searchFileItems
            .sortedByDescending { currentSearchFileItem -> currentSearchFileItem.dateModifiedSeconds }
            .take(maxFileResults)
    }

    private fun queryMediaCollection(
        collectionUri: Uri,
        escapedQuery: String,
        maxResults: Int,
        defaultMimeType: String,
        searchFileType: SearchFileType,
    ): List<SearchFileItem> = try {
        val items = mutableListOf<SearchFileItem>()
        val selectionArgs = arrayOf("%$escapedQuery%")

        contentResolver.query(
            collectionUri,
            MEDIA_PROJECTION,
            MEDIA_SELECTION,
            selectionArgs,
            MEDIA_SORT_ORDER,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val displayNameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeTypeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateModifiedIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

            while (cursor.moveToNext() && items.size < maxResults) {
                val id = cursor.getLong(idIndex)
                val displayName = cursor.getString(displayNameIndex)?.trim().orEmpty()
                if (displayName.isEmpty() || displayName.startsWith(".")) continue

                val mimeType = cursor.getString(mimeTypeIndex)
                    ?.trim()
                    ?.takeIf { currentMimeType -> currentMimeType.isNotEmpty() }
                    ?: defaultMimeType
                val sizeBytes = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                val dateModifiedSeconds = cursor.getLong(dateModifiedIndex).coerceAtLeast(0L)

                items += SearchFileItem(
                    id = id,
                    contentUri = ContentUris.withAppendedId(collectionUri, id).toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    dateModifiedSeconds = dateModifiedSeconds,
                    searchFileType = searchFileType,
                )
            }
        }

        items
    } catch (cancellationException: CancellationException) {
        throw cancellationException
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: SQLiteException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        emptyList()
    } catch (_: IllegalStateException) {
        emptyList()
    }

    private fun hasReadImagesPermission(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            isPermissionGranted(Manifest.permission.READ_MEDIA_IMAGES) ||
                isPermissionGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            isPermissionGranted(Manifest.permission.READ_MEDIA_IMAGES)
        }

        else -> {
            isPermissionGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasReadVideosPermission(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            isPermissionGranted(Manifest.permission.READ_MEDIA_VIDEO) ||
                isPermissionGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            isPermissionGranted(Manifest.permission.READ_MEDIA_VIDEO)
        }

        else -> {
            isPermissionGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasReadAudioPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        isPermissionGranted(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
        isPermissionGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun isPermissionGranted(permission: String): Boolean = ContextCompat.checkSelfPermission(
        context,
        permission,
    ) == PackageManager.PERMISSION_GRANTED

    private fun escapeLikePattern(query: String): String = query
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    companion object {
        private val MEDIA_PROJECTION = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
        )

        private const val MEDIA_SELECTION =
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND ${MediaStore.MediaColumns.DISPLAY_NAME} NOT LIKE '.%'"

        private const val MEDIA_SORT_ORDER =
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
    }
}
