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
import androidx.compose.material3.FilledTonalButton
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
import com.eblan.launcher.feature.settings.search.R
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.common.R as commonR

private val MAX_PEOPLE_RESULTS_RANGE = 2..10

@Composable
internal fun PeopleSettingsDialog(
    hasContactsPermission: Boolean,
    maxPeopleResults: Int,
    modifier: Modifier = Modifier,
    onRequestContactsPermission: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdatePeopleSettings: (maxPeopleResults: Int) -> Unit,
) {
    var currentMaxPeopleResults by remember(maxPeopleResults) {
        mutableIntStateOf(
            maxPeopleResults.coerceIn(MAX_PEOPLE_RESULTS_RANGE.first, MAX_PEOPLE_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.people),
            style = MaterialTheme.typography.titleLarge,
        )

        if (hasContactsPermission) {
            Text(
                text = stringResource(R.string.contacts_permission_granted),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                text = stringResource(R.string.contacts_permission_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )

            FilledTonalButton(
                onClick = onRequestContactsPermission,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.grant_permission))
            }
        }

        LabeledSlider(
            label = stringResource(R.string.max_people_results),
            value = currentMaxPeopleResults,
            valueRange = MAX_PEOPLE_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxPeopleResults = value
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
                    onUpdatePeopleSettings(currentMaxPeopleResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
