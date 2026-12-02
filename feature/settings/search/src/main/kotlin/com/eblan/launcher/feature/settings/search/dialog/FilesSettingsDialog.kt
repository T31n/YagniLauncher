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
package com.eblan.launcher.feature.settings.search.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.feature.settings.search.R
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.ui.settings.SettingsSwitch
import com.eblan.launcher.common.R as commonR

private val MAX_FILE_RESULTS_RANGE = 2..10

@Composable
internal fun FilesSettingsDialog(
    enableVisualMediaFiles: Boolean,
    enableAudioFiles: Boolean,
    hasVisualMediaPermission: Boolean,
    hasAudioPermission: Boolean,
    maxFileResults: Int,
    modifier: Modifier = Modifier,
    onRequestVisualMediaPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdateFilesSettings: (
        enableVisualMediaFiles: Boolean,
        enableAudioFiles: Boolean,
        maxFileResults: Int,
    ) -> Unit,
) {
    var currentEnableVisualMediaFiles by remember(enableVisualMediaFiles) {
        mutableStateOf(enableVisualMediaFiles)
    }
    var currentEnableAudioFiles by remember(enableAudioFiles) {
        mutableStateOf(enableAudioFiles)
    }
    var currentMaxFileResults by remember(maxFileResults) {
        mutableIntStateOf(
            maxFileResults.coerceIn(MAX_FILE_RESULTS_RANGE.first, MAX_FILE_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.files),
            style = MaterialTheme.typography.titleLarge,
        )

        SettingsSwitch(
            title = stringResource(R.string.visual_media_files),
            subtitle = if (hasVisualMediaPermission) {
                stringResource(R.string.visual_media_files_summary)
            } else {
                stringResource(R.string.permission_required)
            },
            checked = currentEnableVisualMediaFiles && hasVisualMediaPermission,
            onCheckedChange = { checked ->
                if (checked && !hasVisualMediaPermission) {
                    currentEnableVisualMediaFiles = true
                    onRequestVisualMediaPermission()
                } else {
                    currentEnableVisualMediaFiles = checked
                }
            },
        )

        SettingsSwitch(
            title = stringResource(R.string.audio_files),
            subtitle = if (hasAudioPermission) {
                stringResource(R.string.audio_files_summary)
            } else {
                stringResource(R.string.permission_required)
            },
            checked = currentEnableAudioFiles && hasAudioPermission,
            onCheckedChange = { checked ->
                if (checked && !hasAudioPermission) {
                    currentEnableAudioFiles = true
                    onRequestAudioPermission()
                } else {
                    currentEnableAudioFiles = checked
                }
            },
        )

        LabeledSlider(
            label = stringResource(R.string.max_file_results),
            value = currentMaxFileResults,
            valueRange = MAX_FILE_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxFileResults = value
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFilesSettings(
                        currentEnableVisualMediaFiles,
                        currentEnableAudioFiles,
                        currentMaxFileResults,
                    )
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
