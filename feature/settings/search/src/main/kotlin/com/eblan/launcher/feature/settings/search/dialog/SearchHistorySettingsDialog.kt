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
import androidx.compose.material3.OutlinedButton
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
import com.eblan.launcher.feature.settings.search.R
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.common.R as commonR

private val MAX_SEARCH_HISTORY_ITEMS_RANGE = 2..10

@Composable
internal fun SearchHistorySettingsDialog(
    maxSearchHistoryItems: Int,
    modifier: Modifier = Modifier,
    onClearSearchHistory: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdateSearchHistorySettings: (maxSearchHistoryItems: Int) -> Unit,
) {
    var currentMaxSearchHistoryItems by remember(maxSearchHistoryItems) {
        mutableIntStateOf(
            maxSearchHistoryItems.coerceIn(
                MAX_SEARCH_HISTORY_ITEMS_RANGE.first,
                MAX_SEARCH_HISTORY_ITEMS_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.search_history),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.max_search_history_items),
            value = currentMaxSearchHistoryItems,
            valueRange = MAX_SEARCH_HISTORY_ITEMS_RANGE,
            onValueChange = { value ->
                currentMaxSearchHistoryItems = value
            },
        )

        OutlinedButton(
            onClick = onClearSearchHistory,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.clear_search_history))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateSearchHistorySettings(currentMaxSearchHistoryItems)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
