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
package com.eblan.launcher.feature.settings.aiorganizer.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.feature.settings.aiorganizer.R
import com.eblan.launcher.common.R as commonR

@Composable
internal fun AiOrganizerTextFieldDialog(
    title: String,
    label: String,
    initialValue: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    singleLine: Boolean = true,
    isSecret: Boolean = false,
    isValueValid: (String) -> Boolean = { true },
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }

    var isSecretVisible by remember { mutableStateOf(false) }

    val trimmedValue = value.trim()

    val isError = !isValueValid(trimmedValue)

    val visualTransformation = if (isSecret && !isSecretVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    val trailingIcon: (@Composable () -> Unit)? = if (isSecret) {
        {
            IconButton(
                onClick = { isSecretVisible = !isSecretVisible },
            ) {
                Icon(
                    imageVector = if (isSecretVisible) {
                        EblanLauncherIcons.VisibilityOff
                    } else {
                        EblanLauncherIcons.Visibility
                    },
                    contentDescription = stringResource(R.string.toggle_api_key_visibility),
                )
            }
        }
    } else {
        null
    }

    val supportingText: (@Composable () -> Unit)? = if (isError && errorText != null) {
        {
            Text(text = errorText)
        }
    } else {
        null
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )

        OutlinedTextField(
            value = value,
            onValueChange = { currentValue ->
                value = currentValue
            },
            label = {
                Text(text = label)
            },
            placeholder = {
                Text(text = placeholder)
            },
            isError = isError,
            supportingText = supportingText,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            maxLines = if (singleLine) 1 else 6,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                enabled = !isError,
                onClick = {
                    onSave(trimmedValue)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.save))
            }
        }
    }
}
