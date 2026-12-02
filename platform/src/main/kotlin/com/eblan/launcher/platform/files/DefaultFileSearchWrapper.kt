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
import android.os.CancellationSignal
import android.os.Environment
import android.os.OperationCanceledException
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.SearchFileItem
import com.eblan.launcher.domain.model.search.SearchFileType
import com.eblan.launcher.domain.platform.FileSearchWrapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject

internal class DefaultFileSearchWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : FileSearchWrapper {
    private val contentResolver = context.contentResolver

    override suspend fun getSearchFileItems(
        query: String,
        maxFileResults: Int,
    ): List<SearchFileItem> = withContext(ioDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() || maxFileResults <= 0 || !hasAllFilesAccessPermission()) {
            return@withContext emptyList()
        }

        val escapedQuery = escapeLikePattern(trimmedQuery)
        val filesUri = MediaStore.Files.getContentUri("external")
        val cancellationSignal = CancellationSignal()
        val cancellationJob = Job(coroutineContext[Job])
        val completionHandle = cancellationJob.invokeOnCompletion { cause ->
            if (cause != null) {
                cancellationSignal.cancel()
            }
        }

        try {
            val results = mutableListOf<SearchFileItem>()
            val selectionArgs = arrayOf("%$escapedQuery%")

            if (isActive) {
                contentResolver.query(
                    filesUri,
                    FILE_PROJECTION,
                    FILE_SELECTION,
                    selectionArgs,
                    FILE_SORT_ORDER,
                    cancellationSignal,
                )?.use { cursor ->
                    val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val displayNameIndex =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val mimeTypeIndex =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                    val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val dateModifiedIndex =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mediaTypeIndex =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)

                    @Suppress("DEPRECATION")
                    val dataIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                    while (isActive && results.size < maxFileResults && cursor.moveToNext()) {
                        val id = cursor.getLong(idIndex)
                        val displayName = cursor.getString(displayNameIndex)?.trim().orEmpty()
                        if (displayName.isEmpty() || displayName.startsWith(".")) continue

                        val dataPath = if (dataIndex >= 0) {
                            cursor.getString(dataIndex)?.trim().orEmpty()
                        } else {
                            ""
                        }
                        if (dataPath.contains("/.")) continue
                        if (dataPath.isNotEmpty() && File(dataPath).isDirectory) continue

                        val rawMimeType = cursor.getString(mimeTypeIndex)?.trim().orEmpty()
                        val sizeBytes = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                        val mediaType = cursor.getInt(mediaTypeIndex)
                        if (mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_NONE &&
                            rawMimeType.isEmpty() &&
                            sizeBytes == 0L
                        ) {
                            continue
                        }

                        val resolvedMimeType = resolveMimeType(
                            rawMimeType = rawMimeType,
                            displayName = displayName,
                            mediaType = mediaType,
                        )
                        val searchFileType = resolveSearchFileType(
                            mediaType = mediaType,
                            mimeType = resolvedMimeType,
                        )
                        val contentUri = buildContentUri(
                            filesUri = filesUri,
                            id = id,
                            mediaType = mediaType,
                        )
                        val dateModifiedSeconds =
                            cursor.getLong(dateModifiedIndex).coerceAtLeast(0L)

                        results += SearchFileItem(
                            id = id,
                            contentUri = contentUri.toString(),
                            displayName = displayName,
                            mimeType = resolvedMimeType,
                            sizeBytes = sizeBytes,
                            dateModifiedSeconds = dateModifiedSeconds,
                            searchFileType = searchFileType,
                        )
                    }
                }
            }

            results
        } catch (_: OperationCanceledException) {
            emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: SQLiteException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        } finally {
            completionHandle.dispose()
            cancellationJob.complete()
        }
    }

    private fun hasAllFilesAccessPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun resolveMimeType(
        rawMimeType: String,
        displayName: String,
        mediaType: Int,
    ): String {
        if (rawMimeType.isNotEmpty()) {
            return rawMimeType
        }

        val extension = displayName
            .substringAfterLast('.', missingDelimiterValue = "")
            .lowercase(Locale.ROOT)
        if (extension.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.let { inferredMimeType ->
                return inferredMimeType
            }
        }

        return when (mediaType) {
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> "image/*"
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> "video/*"
            MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> "audio/*"
            else -> "*/*"
        }
    }

    private fun resolveSearchFileType(
        mediaType: Int,
        mimeType: String,
    ): SearchFileType = when {
        mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE ||
            mimeType.startsWith("image/") -> SearchFileType.Image

        mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO ||
            mimeType.startsWith("video/") -> SearchFileType.Video

        mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO ||
            mimeType.startsWith("audio/") -> SearchFileType.Audio

        else -> SearchFileType.Document
    }

    private fun buildContentUri(
        filesUri: Uri,
        id: Long,
        mediaType: Int,
    ): Uri {
        val baseUri = when (mediaType) {
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> filesUri
        }
        return ContentUris.withAppendedId(baseUri, id)
    }

    private fun escapeLikePattern(query: String): String = query
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    companion object {
        @Suppress("DEPRECATION")
        private val FILE_PROJECTION = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.DATA,
        )

        private const val FILE_SELECTION =
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND ${MediaStore.Files.FileColumns.DISPLAY_NAME} NOT LIKE '.%'"

        private const val FILE_SORT_ORDER =
            "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
    }
}
