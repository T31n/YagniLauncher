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
package com.eblan.launcher.feature.home.screen.editpage.griditem

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import coil3.compose.AsyncImage
import com.eblan.launcher.domain.model.folder.FolderPopup
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.util.getGridItemTextColor
import com.eblan.launcher.feature.home.util.getHorizontalAlignment
import com.eblan.launcher.feature.home.util.getHorizontalArrangement
import com.eblan.launcher.feature.home.util.getVerticalAlignment
import com.eblan.launcher.feature.home.util.getVerticalArrangement

@Composable
internal fun PageGridItem(
    // Item and Settings
    gridItem: GridItem,
    gridItemSettings: GridItemSettings,
    folderPopupGridItems: Map<String, FolderPopup>,
    hasShortcutHostPermission: Boolean,
    // Colors
    textColor: TextColor,
    systemCustomTextColor: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderCornerRadius: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    // Assets and Styling
    iconPackFilePaths: Map<String, String?>,
    modifier: Modifier = Modifier,
) {
    val currentGridItemSettings = if (gridItem.override) {
        gridItem.gridItemSettings
    } else {
        gridItemSettings
    }

    val currentTextColor = getGridItemTextColor(
        // Grid Item Text Colors
        gridItemTextColor = currentGridItemSettings.textColor,
        gridItemCustomTextColor = currentGridItemSettings.customTextColor,
        // System Text Colors
        systemTextColor = textColor,
        systemCustomTextColor = gridItemSettings.customTextColor,
        // Background Color
        backgroundColor = currentGridItemSettings.backgroundColor,
        customBackgroundColor = currentGridItemSettings.customBackgroundColor,
        defaultColor = Color.Unspecified,
    )

    val horizontalAlignment =
        getHorizontalAlignment(currentGridItemSettings.horizontalAlignment)
    val verticalArrangement =
        getVerticalArrangement(currentGridItemSettings.verticalArrangement)
    val horizontalArrangement =
        getHorizontalArrangement(currentGridItemSettings.horizontalArrangement)
    val verticalAlignment =
        getVerticalAlignment(currentGridItemSettings.verticalAlignment)

    val maxLines = if (currentGridItemSettings.singleLineLabel) 1 else Int.MAX_VALUE

    when (val data = gridItem.data) {
        is GridItemData.ApplicationInfo ->
            ApplicationInfoGridItem(
                // Data and Settings
                data = data,
                gridItemSettings = currentGridItemSettings,
                // Appearance
                textColor = currentTextColor,
                iconPackFilePaths = iconPackFilePaths,
                maxLines = maxLines,
                // Layout
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = verticalAlignment,
                modifier = modifier,
            )

        is GridItemData.Widget -> WidgetGridItem(
            modifier = modifier,
            preview = data.preview,
            icon = data.icon,
        )

        is GridItemData.ShortcutInfo ->
            ShortcutInfoGridItem(
                // Data and Settings
                data = data,
                gridItemSettings = currentGridItemSettings,
                hasShortcutHostPermission = hasShortcutHostPermission,
                // Appearance
                textColor = currentTextColor,
                maxLines = maxLines,
                // Layout
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = verticalAlignment,
                // Modifier
                modifier = modifier,
            )

        is GridItemData.Folder -> {
            val currentFolderPopup = folderPopupGridItems[gridItem.id]

            FolderGridItem(
                // Item Data
                data = data,
                // Settings and Configuration
                gridItemSettings = currentGridItemSettings,
                iconPackFilePaths = iconPackFilePaths,
                hasShortcutHostPermission = hasShortcutHostPermission,
                firstPageFolderGridItems = currentFolderPopup?.folderGridItemsByPage?.get(0),
                folderColumns = currentFolderPopup?.columns ?: 0,
                folderRows = currentFolderPopup?.rows ?: 0,
                maxLines = maxLines,
                // Appearance and Colors
                textColor = currentTextColor,
                folderBackgroundColor = folderBackgroundColor,
                customFolderBackgroundColor = customFolderBackgroundColor,
                folderBorderColor = folderBorderColor,
                customFolderBorderColor = customFolderBorderColor,
                folderBorderWidth = folderBorderWidth,
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewColumns = folderPreviewColumns,
                folderPreviewRows = folderPreviewRows,
                folderPreviewItemCount = folderPreviewItemCount,
                systemTextColor = textColor,
                systemCustomTextColor = systemCustomTextColor,
                folderCornerRadius = folderCornerRadius,
                // Layout and Arrangement
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = verticalAlignment,
                // Modifier
                modifier = modifier,
            )
        }

        is GridItemData.ShortcutConfig ->
            ShortcutConfigGridItem(
                // Data
                data = data,
                // Settings
                gridItemSettings = currentGridItemSettings,
                textColor = currentTextColor,
                maxLines = maxLines,
                // Layout
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = verticalAlignment,
                modifier = modifier,
            )
    }
}

@Composable
private fun WidgetGridItem(
    preview: String?,
    icon: String?,
    modifier: Modifier = Modifier,
) {
    AsyncImage(
        model = preview ?: icon,
        contentDescription = null,
        modifier = modifier.fillMaxSize(),
    )
}
