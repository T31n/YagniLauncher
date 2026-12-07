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
package com.eblan.launcher.feature.home.util

import android.content.Context
import androidx.compose.ui.graphics.Color
import coil3.request.ImageRequest.Builder
import coil3.request.addLastModifiedToFileCacheKey
import coil3.size.Size
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.model.FolderPreviewTile
import com.eblan.launcher.feature.home.model.OverlayContent

internal fun createGridItemFolderPreviewOverlay(
    context: Context,
    previewFolderGridItems: List<GridItem>?,
    iconPackFilePaths: Map<String, String?>,
    hasShortcutHostPermission: Boolean,
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    folderCornerRadius: Int,
    folderBorderWidth: Int,
    folderBorderColor: Color,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    resolvedFolderBackgroundColor: Color,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    defaultFolderIconTint: Color,
): OverlayContent.FolderPreview {
    val tiles = previewFolderGridItems.orEmpty().mapNotNull { previewGridItem ->
        val currentGridItemTextColor = if (previewGridItem.override) {
            previewGridItem.gridItemSettings.textColor
        } else {
            gridItemTextColor
        }

        val currentGridItemCustomTextColor = if (previewGridItem.override) {
            previewGridItem.gridItemSettings.customTextColor
        } else {
            gridItemCustomTextColor
        }

        when (val data = previewGridItem.data) {
            is GridItemData.ApplicationInfo -> {
                val iconPath = getGridItemIconPath(
                    data = data,
                    iconPackFilePath = iconPackFilePaths[data.componentName],
                )

                FolderPreviewTile.Icon(
                    id = previewGridItem.id,
                    model = Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build(),
                )
            }

            is GridItemData.ShortcutConfig -> {
                val iconPath = getGridItemIconPath(data = data)

                FolderPreviewTile.Icon(
                    id = previewGridItem.id,
                    model = Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build(),
                )
            }

            is GridItemData.ShortcutInfo -> {
                val iconPath = getGridItemIconPath(data = data)

                FolderPreviewTile.Icon(
                    id = previewGridItem.id,
                    model = Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build(),
                    alpha = if (hasShortcutHostPermission && data.isEnabled) 1f else 0.3f,
                )
            }

            is GridItemData.Folder -> {
                val icon = data.icon

                if (icon != null) {
                    FolderPreviewTile.Icon(
                        id = previewGridItem.id,
                        model = Builder(context)
                            .data(icon)
                            .addLastModifiedToFileCacheKey(true)
                            .size(Size.ORIGINAL)
                            .build(),
                    )
                } else {
                    val tint = getTextColorFromBackgroundColor(
                        // Background Color
                        backgroundColor = folderBackgroundColor,
                        customBackgroundColor = customFolderBackgroundColor,
                        // Text Color
                        textColor = currentGridItemTextColor,
                        customTextColor = currentGridItemCustomTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        systemTextColor = systemTextColor,
                        // Default Color
                        defaultColor = defaultFolderIconTint,
                    )

                    FolderPreviewTile.DefaultFolder(
                        id = previewGridItem.id,
                        tint = tint,
                    )
                }
            }

            else -> null
        }
    }

    return OverlayContent.FolderPreview(
        cornerRadius = folderCornerRadius,
        borderWidth = folderBorderWidth,
        borderColor = folderBorderColor,
        backgroundColor = resolvedFolderBackgroundColor,
        tiles = tiles,
    )
}

internal fun createApplicationFolderPreviewOverlay(
    context: Context,
    previewFolderEblanApplicationInfoGridItems: List<FolderEblanApplicationInfoGridItem>?,
    iconPackFilePaths: Map<String, String?>,
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    folderCornerRadius: Int,
    folderBorderWidth: Int,
    folderBorderColor: Color,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    resolvedFolderBackgroundColor: Color,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    defaultFolderIconTint: Color,
): OverlayContent.FolderPreview {
    val folderIconTint = getTextColorFromBackgroundColor(
        // Background Color
        backgroundColor = folderBackgroundColor,
        customBackgroundColor = customFolderBackgroundColor,
        // Text Color
        textColor = gridItemTextColor,
        customTextColor = gridItemCustomTextColor,
        systemCustomTextColor = systemCustomTextColor,
        systemTextColor = systemTextColor,
        // Default Color
        defaultColor = defaultFolderIconTint,
    )

    val tiles = previewFolderEblanApplicationInfoGridItems.orEmpty().map { previewItem ->
        when (val data = previewItem.data) {
            is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> {
                val iconPath = getIconPath(
                    iconPackFilePath = iconPackFilePaths[data.componentName],
                    customIcon = data.customIcon,
                    icon = data.icon,
                )

                FolderPreviewTile.Icon(
                    id = previewItem.id,
                    model = Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build(),
                )
            }

            is FolderEblanApplicationInfoGridItemData.Folder -> {
                val icon = data.icon

                if (icon != null) {
                    FolderPreviewTile.Icon(
                        id = previewItem.id,
                        model = Builder(context)
                            .data(icon)
                            .addLastModifiedToFileCacheKey(true)
                            .size(Size.ORIGINAL)
                            .build(),
                    )
                } else {
                    FolderPreviewTile.DefaultFolder(
                        id = previewItem.id,
                        tint = folderIconTint,
                    )
                }
            }
        }
    }

    return OverlayContent.FolderPreview(
        cornerRadius = folderCornerRadius,
        borderWidth = folderBorderWidth,
        borderColor = folderBorderColor,
        backgroundColor = resolvedFolderBackgroundColor,
        tiles = tiles,
    )
}
