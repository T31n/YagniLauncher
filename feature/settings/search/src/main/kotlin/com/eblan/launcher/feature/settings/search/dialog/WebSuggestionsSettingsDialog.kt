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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.feature.settings.search.R
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.common.R as commonR

private val MAX_WEB_SUGGESTION_RESULTS_RANGE = 2..10
private val WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE = 500..5000
private const val WEB_SUGGESTION_TIMEOUT_STEP = 250

@Composable
internal fun WebSuggestionsSettingsDialog(
    webSearchProviderType: WebSearchProviderType,
    customWebSearchName: String,
    customWebSearchUrl: String,
    customWebSuggestionsUrl: String,
    maxWebSuggestionResults: Int,
    webSuggestionTimeoutMillis: Int,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateWebSuggestionsSettings: (
        webSearchProviderType: WebSearchProviderType,
        customWebSearchName: String,
        customWebSearchUrl: String,
        customWebSuggestionsUrl: String,
        maxWebSuggestionResults: Int,
        webSuggestionTimeoutMillis: Int,
    ) -> Unit,
) {
    var currentWebSearchProviderType by remember(webSearchProviderType) {
        mutableStateOf(webSearchProviderType)
    }
    var currentCustomWebSearchName by remember(customWebSearchName) {
        mutableStateOf(customWebSearchName)
    }
    var currentCustomWebSearchUrl by remember(customWebSearchUrl) {
        mutableStateOf(customWebSearchUrl)
    }
    var currentCustomWebSuggestionsUrl by remember(customWebSuggestionsUrl) {
        mutableStateOf(customWebSuggestionsUrl)
    }
    var currentMaxWebSuggestionResults by remember(maxWebSuggestionResults) {
        mutableIntStateOf(
            maxWebSuggestionResults.coerceIn(
                MAX_WEB_SUGGESTION_RESULTS_RANGE.first,
                MAX_WEB_SUGGESTION_RESULTS_RANGE.last,
            ),
        )
    }
    var currentWebSuggestionTimeoutMillis by remember(webSuggestionTimeoutMillis) {
        mutableIntStateOf(
            webSuggestionTimeoutMillis.coerceIn(
                WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE.first,
                WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE.last,
            ),
        )
    }
    var isProviderDropdownExpanded by remember { mutableStateOf(false) }

    val trimmedCustomWebSearchUrl = currentCustomWebSearchUrl.trim()
    val trimmedCustomWebSuggestionsUrl = currentCustomWebSuggestionsUrl.trim()
    val isCustomWebSearchUrlError =
        currentWebSearchProviderType == WebSearchProviderType.Custom &&
            trimmedCustomWebSearchUrl.isNotEmpty() &&
            !trimmedCustomWebSearchUrl.startsWith("https://")
    val isCustomWebSuggestionsUrlError =
        currentWebSearchProviderType == WebSearchProviderType.Custom &&
            trimmedCustomWebSuggestionsUrl.isNotEmpty() &&
            !trimmedCustomWebSuggestionsUrl.startsWith("https://")

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.web_suggestions),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isProviderDropdownExpanded = true }
                    .padding(vertical = EblanSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.web_search_provider),
                    style = MaterialTheme.typography.titleMedium,
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentWebSearchProviderType.getTitle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        Icon(
                            imageVector = EblanLauncherIcons.ArrowDropDown,
                            contentDescription = null,
                        )
                    }

                    DropdownMenu(
                        expanded = isProviderDropdownExpanded,
                        onDismissRequest = { isProviderDropdownExpanded = false },
                    ) {
                        WebSearchProviderType.entries.forEach { currentOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(text = currentOption.getTitle())
                                },
                                onClick = {
                                    isProviderDropdownExpanded = false
                                    currentWebSearchProviderType = currentOption
                                },
                                trailingIcon = if (currentOption == currentWebSearchProviderType) {
                                    {
                                        Icon(
                                            imageVector = EblanLauncherIcons.Done,
                                            contentDescription = null,
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }

            if (currentWebSearchProviderType == WebSearchProviderType.Custom) {
                OutlinedTextField(
                    value = currentCustomWebSearchName,
                    onValueChange = { updatedCustomWebSearchName ->
                        currentCustomWebSearchName = updatedCustomWebSearchName
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_search_name))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = currentCustomWebSearchUrl,
                    onValueChange = { updatedCustomWebSearchUrl ->
                        currentCustomWebSearchUrl = updatedCustomWebSearchUrl
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_search_url))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.custom_web_search_url_placeholder))
                    },
                    isError = isCustomWebSearchUrlError,
                    supportingText = if (isCustomWebSearchUrlError) {
                        {
                            Text(text = stringResource(R.string.custom_web_url_https_error))
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = currentCustomWebSuggestionsUrl,
                    onValueChange = { updatedCustomWebSuggestionsUrl ->
                        currentCustomWebSuggestionsUrl = updatedCustomWebSuggestionsUrl
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_suggestions_url))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.custom_web_suggestions_url_placeholder))
                    },
                    isError = isCustomWebSuggestionsUrlError,
                    supportingText = if (isCustomWebSuggestionsUrlError) {
                        {
                            Text(text = stringResource(R.string.custom_web_url_https_error))
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LabeledSlider(
                label = stringResource(R.string.max_web_suggestion_results),
                value = currentMaxWebSuggestionResults,
                valueRange = MAX_WEB_SUGGESTION_RESULTS_RANGE,
                onValueChange = { updatedMaxWebSuggestionResults ->
                    currentMaxWebSuggestionResults = updatedMaxWebSuggestionResults
                },
            )

            LabeledSlider(
                label = stringResource(R.string.web_suggestion_timeout),
                value = currentWebSuggestionTimeoutMillis,
                valueRange = WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE,
                step = WEB_SUGGESTION_TIMEOUT_STEP,
                valueLabel = { timeoutMillis ->
                    "$timeoutMillis ms"
                },
                onValueChange = { updatedWebSuggestionTimeoutMillis ->
                    currentWebSuggestionTimeoutMillis = updatedWebSuggestionTimeoutMillis
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                enabled = !isCustomWebSearchUrlError && !isCustomWebSuggestionsUrlError,
                onClick = {
                    onUpdateWebSuggestionsSettings(
                        currentWebSearchProviderType,
                        currentCustomWebSearchName.trim(),
                        trimmedCustomWebSearchUrl,
                        trimmedCustomWebSuggestionsUrl,
                        currentMaxWebSuggestionResults,
                        currentWebSuggestionTimeoutMillis,
                    )
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
internal fun WebSearchProviderType.getTitle(): String = when (this) {
    WebSearchProviderType.Google -> stringResource(R.string.web_search_provider_google)
    WebSearchProviderType.DuckDuckGo -> stringResource(R.string.web_search_provider_duckduckgo)
    WebSearchProviderType.Startpage -> stringResource(R.string.web_search_provider_startpage)
    WebSearchProviderType.StartpageEu -> stringResource(R.string.web_search_provider_startpage_eu)
    WebSearchProviderType.Kagi -> stringResource(R.string.web_search_provider_kagi)
    WebSearchProviderType.Custom -> stringResource(R.string.web_search_provider_custom)
}
