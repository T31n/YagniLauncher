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
package com.eblan.launcher.feature.settings.folder.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.feature.settings.folder.R
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.common.R as commonR

private val FOLDER_PREVIEW_GRID_RANGE = 1..5

@Composable
internal fun EditFolderPreviewGridDialog(
    // Grid Dimensions
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onDismissRequest: () -> Unit,
    onUpdateFolderPreviewGrid: (
        folderPreviewColumns: Int,
        folderPreviewRows: Int,
    ) -> Unit,
) {
    var currentFolderPreviewColumns by remember(folderPreviewColumns) {
        mutableIntStateOf(
            folderPreviewColumns.coerceIn(
                FOLDER_PREVIEW_GRID_RANGE.first,
                FOLDER_PREVIEW_GRID_RANGE.last,
            ),
        )
    }
    var currentFolderPreviewRows by remember(folderPreviewRows) {
        mutableIntStateOf(
            folderPreviewRows.coerceIn(
                FOLDER_PREVIEW_GRID_RANGE.first,
                FOLDER_PREVIEW_GRID_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.folder_preview_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.preview_columns),
            value = currentFolderPreviewColumns,
            valueRange = FOLDER_PREVIEW_GRID_RANGE,
            onValueChange = { currentFolderPreviewColumns = it },
        )

        LabeledSlider(
            label = stringResource(R.string.preview_rows),
            value = currentFolderPreviewRows,
            valueRange = FOLDER_PREVIEW_GRID_RANGE,
            onValueChange = { currentFolderPreviewRows = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFolderPreviewGrid(
                        currentFolderPreviewColumns,
                        currentFolderPreviewRows,
                    )

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
