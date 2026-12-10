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
package com.eblan.launcher.domain.model.userdata

data class FolderSettings(
    val folderCellWidth: Int,
    val folderCellHeight: Int,
    val maxFolderColumns: Int,
    val maxFolderRows: Int,
    val folderCornerRadius: Int,
    val folderBackgroundColor: BackgroundColor,
    val customFolderBackgroundColor: Int,
    val folderBorderColor: BackgroundColor,
    val customFolderBorderColor: Int,
    val borderWidth: Int,
    val folderPreviewStyle: FolderPreviewStyle = FolderPreviewStyle.Grid,
    val folderPreviewColumns: Int = 2,
    val folderPreviewRows: Int = 2,
    val folderPreviewItemCount: Int = 3,
)
