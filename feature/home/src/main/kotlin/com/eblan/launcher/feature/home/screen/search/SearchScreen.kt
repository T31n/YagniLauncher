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
package com.eblan.launcher.feature.home.screen.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabel
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.HomeHandler
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SearchScreenSharedBoundsKey
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.PrivateSpaceEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.getSearchBarColors
import com.eblan.launcher.feature.home.util.getBackgroundColor
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import com.eblan.launcher.common.R as commonR

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
internal fun SearchScreen(
    // Layout and Transition
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    // Visual and Animation
    animations: Boolean,
    sharedBoundsEnabled: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Application Data
    getEblanApplicationInfosByLabel: GetEblanApplicationInfosByLabel,
    appDrawerSettings: AppDrawerSettings,
    // Gesture and State
    isVisibleOverlay: Boolean,
    drag: Drag,
    // Callbacks
    onCloseSearchScreen: () -> Unit,
    onDismissAll: () -> Unit,
    onGetEblanApplicationInfosByLabel: (String) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val lazyGridState = rememberLazyGridState()

    val transition = animatedVisibilityScope.transition
    val isInProgress = transition.isRunning || transition.currentState != EnterExitState.Visible

    val searchBarContainerColor = getBackgroundColor(
        backgroundColor = appDrawerSettings.backgroundColor,
        customBackgroundColor = appDrawerSettings.customBackgroundColor,
        defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    val screenBackgroundColor = getBackgroundColor(
        backgroundColor = appDrawerSettings.backgroundColor,
        customBackgroundColor = appDrawerSettings.customBackgroundColor,
        defaultColor = MaterialTheme.colorScheme.surface,
    )

    val cornerRadius by transition.animateDp(
        label = "searchScreenCornerRadius",
    ) { targetState ->
        when (targetState) {
            EnterExitState.Visible -> 0.dp
            EnterExitState.PreEnter, EnterExitState.PostExit -> SearchBarDefaults.InputFieldHeight / 2
        }
    }

    val containerColor by transition.animateColor(
        label = "searchScreenContainerColor",
    ) { targetState ->
        when (targetState) {
            EnterExitState.Visible -> screenBackgroundColor
            EnterExitState.PreEnter, EnterExitState.PostExit -> searchBarContainerColor
        }
    }

    val searchBarColors = getSearchBarColors(
        // Background Colors
        backgroundColor = appDrawerSettings.backgroundColor,
        customBackgroundColor = appDrawerSettings.customBackgroundColor,
        // Text Colors
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
    )

    val leftPadding = with(density) {
        paddingValues.calculateLeftPadding(layoutDirection).roundToPx()
    }

    val topPadding = with(density) {
        paddingValues.calculateTopPadding().roundToPx()
    }

    LaunchedEffect(
        key1 = transition.currentState,
        key2 = transition.targetState,
    ) {
        if (transition.currentState == EnterExitState.Visible &&
            transition.targetState == EnterExitState.Visible
        ) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .debounce { currentQuery ->
                if (currentQuery.isBlank()) 0L else 300L
            }
            .onEach(onGetEblanApplicationInfosByLabel)
            .collect()
    }

    DisposableEffect(Unit) {
        onDispose {
            onGetEblanApplicationInfosByLabel("")
        }
    }

    BackHandler(enabled = !isInProgress) {
        focusManager.clearFocus()
        keyboardController?.hide()
        onCloseSearchScreen()
    }

    HomeHandler(enabled = !isInProgress) {
        focusManager.clearFocus()
        keyboardController?.hide()
        onDismissAll()
    }

    val sharedBoundsModifier = if (sharedBoundsEnabled) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(
                    key = SearchScreenSharedBoundsKey,
                ),
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(),
                exit = fadeOut(),
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            )
        }
    } else {
        Modifier
    }

    val skipToLookaheadSizeModifier = if (sharedBoundsEnabled) {
        with(sharedTransitionScope) {
            Modifier.skipToLookaheadSize(
                enabled = { transition.isRunning },
            )
        }
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(sharedBoundsModifier)
            .fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
    ) {
        Column(
            modifier = skipToLookaheadSizeModifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                ),
        ) {
            SearchBar(
                state = searchBarState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = EblanSpacing.medium,
                        top = EblanSpacing.small,
                        end = EblanSpacing.medium,
                        bottom = EblanSpacing.small,
                    ),
                colors = searchBarColors,
                inputField = {
                    SearchBarDefaults.InputField(
                        modifier = Modifier.focusRequester(focusRequester),
                        textFieldState = textFieldState,
                        searchBarState = searchBarState,
                        colors = searchBarColors.inputFieldColors,
                        leadingIcon = {
                            IconButton(
                                onClick = {
                                    if (!isInProgress) {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onCloseSearchScreen()
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = EblanLauncherIcons.ArrowBack,
                                    contentDescription = null,
                                )
                            }
                        },
                        trailingIcon = if (textFieldState.text.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = textFieldState::clearText,
                                ) {
                                    Icon(
                                        imageVector = EblanLauncherIcons.Close,
                                        contentDescription = null,
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        onSearch = {
                            keyboardController?.hide()
                        },
                        placeholder = {
                            Text(text = stringResource(commonR.string.search_applications))
                        },
                    )
                },
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(appDrawerSettings.appDrawerColumns),
                state = lazyGridState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime),
                contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding()),
                userScrollEnabled = !isVisibleOverlay && !isInProgress,
            ) {
                items(
                    items = getEblanApplicationInfosByLabel.eblanApplicationInfos,
                    key = { currentEblanApplicationInfo ->
                        "${currentEblanApplicationInfo.serialNumber}_${currentEblanApplicationInfo.componentName}"
                    },
                ) { currentEblanApplicationInfo ->
                    val isPrivateSpaceApp =
                        getEblanApplicationInfosByLabel.privateSerialNumber != null &&
                            currentEblanApplicationInfo.serialNumber ==
                            getEblanApplicationInfosByLabel.privateSerialNumber

                    if (isPrivateSpaceApp) {
                        PrivateSpaceEblanApplicationInfoItem(
                            // Application Info
                            eblanApplicationInfo = currentEblanApplicationInfo,
                            // Settings and Styling
                            gridItemSettings = appDrawerSettings.gridItemSettings,
                            appDrawerRowsHeight = appDrawerSettings.appDrawerRowsHeight,
                            iconPackFilePath = getEblanApplicationInfosByLabel.iconPackFilePaths[currentEblanApplicationInfo.componentName],
                            isVisibleOverlay = isVisibleOverlay,
                            backgroundColor = appDrawerSettings.backgroundColor,
                            customBackgroundColor = appDrawerSettings.customBackgroundColor,
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                            leftPadding = leftPadding,
                            topPadding = topPadding,
                            // Actions
                            onDismiss = onDismissAll,
                            onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                        )
                    } else {
                        EblanApplicationInfoItem(
                            // Application Data and Settings
                            eblanApplicationInfo = currentEblanApplicationInfo,
                            gridItemSettings = appDrawerSettings.gridItemSettings,
                            iconPackFilePath = getEblanApplicationInfosByLabel.iconPackFilePaths[currentEblanApplicationInfo.componentName],
                            // Layout and UI State
                            sharedTransitionScope = sharedTransitionScope,
                            parent = SharedElementKey.Parent.Search,
                            drag = drag,
                            leftPadding = leftPadding,
                            topPadding = topPadding,
                            animations = animations,
                            isVisibleOverlay = isVisibleOverlay,
                            isScrollInProgress = lazyGridState.isScrollInProgress,
                            isSwiping = isInProgress,
                            backgroundColor = appDrawerSettings.backgroundColor,
                            customBackgroundColor = appDrawerSettings.customBackgroundColor,
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                            modifier = Modifier.height(appDrawerSettings.appDrawerRowsHeight.dp),
                            // Callbacks
                            onDismiss = onDismissAll,
                            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                            onDragApplicationInfo = onDragApplicationInfo,
                            onLongPressApplicationInfo = onLongPressApplicationInfo,
                        )
                    }
                }
            }
        }
    }
}
