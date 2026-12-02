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

private val MAX_APP_RESULTS_RANGE = 2..20

@Composable
internal fun AppsAndShortcutsSettingsDialog(
    enableShortcuts: Boolean,
    maxAppResults: Int,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateAppsAndShortcutsSettings: (
        enableShortcuts: Boolean,
        maxAppResults: Int,
    ) -> Unit,
) {
    var currentEnableShortcuts by remember(enableShortcuts) {
        mutableStateOf(enableShortcuts)
    }
    var currentMaxAppResults by remember(maxAppResults) {
        mutableIntStateOf(
            maxAppResults.coerceIn(MAX_APP_RESULTS_RANGE.first, MAX_APP_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.apps_and_shortcuts),
            style = MaterialTheme.typography.titleLarge,
        )

        SettingsSwitch(
            title = stringResource(R.string.app_shortcuts),
            subtitle = stringResource(R.string.include_matching_app_shortcuts_in_search_results),
            checked = currentEnableShortcuts,
            onCheckedChange = { checked ->
                currentEnableShortcuts = checked
            },
        )

        LabeledSlider(
            label = stringResource(R.string.max_app_results),
            value = currentMaxAppResults,
            valueRange = MAX_APP_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxAppResults = value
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
                    onUpdateAppsAndShortcutsSettings(currentEnableShortcuts, currentMaxAppResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
