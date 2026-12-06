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
package com.eblan.launcher.feature.home.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.feature.home.R
import com.eblan.launcher.feature.home.model.Drag
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlin.time.Duration.Companion.milliseconds

@Composable
@OptIn(FlowPreview::class)
internal fun ScreenEffect(
    // State and Visibility
    isVisibleOverlay: Boolean,
    textFieldState: TextFieldState,
    screenHeight: Int,
    // Gestures
    drag: Drag,
    swipeYProvider: () -> Float,
    // Callbacks
    onDismiss: () -> Unit,
    onGetLabel: (String) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val isScreenDismissed by remember(screenHeight, swipeYProvider) {
        derivedStateOf { swipeYProvider() == screenHeight.toFloat() }
    }
    val isScreenVisible by remember(screenHeight, swipeYProvider) {
        derivedStateOf { swipeYProvider() < screenHeight.toFloat() }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString().trim() }
            .distinctUntilChanged()
            .debounce(500L.milliseconds)
            .onEach(onGetLabel)
            .collect()
    }

    LaunchedEffect(isScreenDismissed) {
        if (isScreenDismissed) {
            keyboardController?.hide()
        }
    }

    LaunchedEffect(isVisibleOverlay, drag) {
        if (isVisibleOverlay && (drag == Drag.Cancel || drag == Drag.End)) {
            onUpdateIsVisibleOverlay(false)
        }
    }

    BackHandler(enabled = isScreenVisible) {
        onDismiss()
    }

    HomeHandler(enabled = isScreenVisible) {
        onDismiss()
    }
}

@Composable
internal fun EblanUserType.getEblanUserTypeTitle() = when (this) {
    EblanUserType.Personal -> stringResource(R.string.personal)
    EblanUserType.Clone -> stringResource(R.string.clone)
    EblanUserType.Work -> stringResource(R.string.work)
    EblanUserType.Private -> stringResource(R.string.private_space)
}
