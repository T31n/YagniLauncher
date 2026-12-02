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

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.widget.Toast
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Card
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.search.SearchShortcutItem
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.R
import com.eblan.launcher.feature.home.component.HomeHandler
import com.eblan.launcher.feature.home.component.getEblanUserTypeTitle
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SearchScreenSharedBoundsKey
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.PrivateSpaceEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.getSearchBarColors
import com.eblan.launcher.feature.home.util.getApplicationScreenTextColor
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.ui.local.LocalLauncherApps
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlin.math.roundToInt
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
    universalSearchResult: UniversalSearchResult,
    appDrawerSettings: AppDrawerSettings,
    searchSettings: SearchSettings,
    // Gesture and State
    isVisibleOverlay: Boolean,
    drag: Drag,
    // Callbacks
    onCloseSearchScreen: () -> Unit,
    onDismissAll: () -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val launcherApps = LocalLauncherApps.current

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

    val sectionHeaderColor = getApplicationScreenTextColor(
        backgroundColor = appDrawerSettings.backgroundColor,
        customBackgroundColor = appDrawerSettings.customBackgroundColor,
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        defaultColor = MaterialTheme.colorScheme.primary,
    )

    val cornerRadius = if (sharedBoundsEnabled) {
        transition.animateDp(
            label = "searchScreenCornerRadius",
        ) { targetState ->
            when (targetState) {
                EnterExitState.Visible -> 0.dp
                EnterExitState.PreEnter, EnterExitState.PostExit -> SearchBarDefaults.InputFieldHeight / 2
            }
        }.value
    } else {
        0.dp
    }

    val containerColor = if (sharedBoundsEnabled) {
        transition.animateColor(
            label = "searchScreenContainerColor",
        ) { targetState ->
            when (targetState) {
                EnterExitState.Visible -> screenBackgroundColor
                EnterExitState.PreEnter, EnterExitState.PostExit -> searchBarContainerColor
            }
        }.value
    } else {
        screenBackgroundColor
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
                if (currentQuery.isBlank()) 0L else 50L
            }
            .onEach(onUpdateSearchQuery)
            .collect()
    }

    DisposableEffect(Unit) {
        onDispose {
            onUpdateSearchQuery("")
        }
    }

    BackHandler {
        if (transition.targetState == EnterExitState.Visible) {
            focusManager.clearFocus()
            keyboardController?.hide()
            onCloseSearchScreen()
        }
    }

    HomeHandler {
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
                                    if (transition.targetState == EnterExitState.Visible) {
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
                            val currentQuery = textFieldState.text.toString().trim()
                            if (searchSettings.quickLaunchOnEnter &&
                                currentQuery.isNotEmpty() &&
                                universalSearchResult.query == currentQuery
                            ) {
                                val topEblanApplicationInfo =
                                    universalSearchResult.getEblanApplicationInfosByLabel.eblanApplicationInfos.values
                                        .firstOrNull()
                                        ?.firstOrNull()
                                if (topEblanApplicationInfo != null) {
                                    focusManager.clearFocus()
                                    launcherApps.startMainActivity(
                                        serialNumber = topEblanApplicationInfo.serialNumber,
                                        componentName = topEblanApplicationInfo.componentName,
                                        sourceBounds = Rect(),
                                    )
                                    onDismissAll()
                                } else {
                                    val topEblanShortcutInfo = universalSearchResult.searchShortcutItems
                                        .firstOrNull()
                                        ?.eblanShortcutInfo
                                    if (topEblanShortcutInfo != null) {
                                        focusManager.clearFocus()
                                        launcherApps.startShortcut(
                                            serialNumber = topEblanShortcutInfo.serialNumber,
                                            packageName = topEblanShortcutInfo.packageName,
                                            id = topEblanShortcutInfo.shortcutId,
                                            sourceBounds = Rect(),
                                        )
                                        onDismissAll()
                                    } else {
                                        val topSearchWebSuggestionItem = universalSearchResult.searchWebSuggestionItems
                                            .firstOrNull()
                                        if (topSearchWebSuggestionItem != null &&
                                            openWebSearchUrl(
                                                context = context,
                                                searchUrl = topSearchWebSuggestionItem.searchUrl,
                                            )
                                        ) {
                                            focusManager.clearFocus()
                                            onDismissAll()
                                        }
                                    }
                                }
                            }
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
                universalSearchResult.getEblanApplicationInfosByLabel.eblanApplicationInfos.forEach { (eblanUser, eblanApplicationInfos) ->
                    item(
                        key = "header_profile_${eblanUser.serialNumber}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "header",
                    ) {
                        SearchSectionHeader(
                            title = eblanUser.eblanUserType.getEblanUserTypeTitle(),
                            color = sectionHeaderColor,
                        )
                    }

                    items(
                        items = eblanApplicationInfos,
                        key = { currentEblanApplicationInfo ->
                            "${currentEblanApplicationInfo.serialNumber}_${currentEblanApplicationInfo.componentName}"
                        },
                        contentType = { "app" },
                    ) { currentEblanApplicationInfo ->
                        val isPrivateSpaceApp = eblanUser.eblanUserType == EblanUserType.Private

                        if (isPrivateSpaceApp) {
                            PrivateSpaceEblanApplicationInfoItem(
                                // Application Info
                                eblanApplicationInfo = currentEblanApplicationInfo,
                                // Settings and Styling
                                gridItemSettings = appDrawerSettings.gridItemSettings,
                                appDrawerRowsHeight = appDrawerSettings.appDrawerRowsHeight,
                                iconPackFilePath = universalSearchResult.getEblanApplicationInfosByLabel.iconPackFilePaths[currentEblanApplicationInfo.componentName],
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
                                iconPackFilePath = universalSearchResult.getEblanApplicationInfosByLabel.iconPackFilePaths[currentEblanApplicationInfo.componentName],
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

                if (universalSearchResult.searchShortcutItems.isNotEmpty()) {
                    item(
                        key = "header_shortcuts",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "header",
                    ) {
                        SearchSectionHeader(
                            title = stringResource(R.string.shortcuts),
                            color = sectionHeaderColor,
                        )
                    }

                    itemsIndexed(
                        items = universalSearchResult.searchShortcutItems,
                        key = { _, currentSearchShortcutItem ->
                            val eblanShortcutInfo = currentSearchShortcutItem.eblanShortcutInfo
                            "shortcut/${eblanShortcutInfo.serialNumber}/${eblanShortcutInfo.packageName}/${eblanShortcutInfo.shortcutId}"
                        },
                        span = { _, _ -> GridItemSpan(maxLineSpan) },
                        contentType = { _, _ -> "shortcut" },
                    ) { index, currentSearchShortcutItem ->
                        val shape = when {
                            universalSearchResult.searchShortcutItems.size == 1 -> EblanShapes.single
                            index == 0 -> EblanShapes.first
                            index == universalSearchResult.searchShortcutItems.lastIndex -> EblanShapes.last
                            else -> EblanShapes.middle
                        }

                        SearchShortcutRowItem(
                            searchShortcutItem = currentSearchShortcutItem,
                            shape = shape,
                            modifier = Modifier.padding(
                                start = EblanSpacing.medium,
                                end = EblanSpacing.medium,
                                bottom = 2.dp,
                            ),
                            onClick = { sourceBounds ->
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                launcherApps.startShortcut(
                                    serialNumber = currentSearchShortcutItem.eblanShortcutInfo.serialNumber,
                                    packageName = currentSearchShortcutItem.eblanShortcutInfo.packageName,
                                    id = currentSearchShortcutItem.eblanShortcutInfo.shortcutId,
                                    sourceBounds = sourceBounds,
                                )
                                onDismissAll()
                            },
                        )
                    }
                }

                if (universalSearchResult.searchWebSuggestionItems.isNotEmpty()) {
                    item(
                        key = "header_web_suggestions",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "header",
                    ) {
                        SearchSectionHeader(
                            title = stringResource(R.string.web_suggestions),
                            color = sectionHeaderColor,
                        )
                    }

                    itemsIndexed(
                        items = universalSearchResult.searchWebSuggestionItems,
                        key = { index, currentSearchWebSuggestionItem ->
                            "web_suggestion_${index}_${currentSearchWebSuggestionItem.suggestion}"
                        },
                        span = { _, _ -> GridItemSpan(maxLineSpan) },
                        contentType = { _, _ -> "web_suggestion" },
                    ) { index, currentSearchWebSuggestionItem ->
                        val shape = when {
                            universalSearchResult.searchWebSuggestionItems.size == 1 -> EblanShapes.single
                            index == 0 -> EblanShapes.first
                            index == universalSearchResult.searchWebSuggestionItems.lastIndex -> EblanShapes.last
                            else -> EblanShapes.middle
                        }

                        SearchWebSuggestionRowItem(
                            searchWebSuggestionItem = currentSearchWebSuggestionItem,
                            shape = shape,
                            modifier = Modifier.padding(
                                start = EblanSpacing.medium,
                                end = EblanSpacing.medium,
                                bottom = 2.dp,
                            ),
                            onClick = {
                                if (openWebSearchUrl(
                                        context = context,
                                        searchUrl = currentSearchWebSuggestionItem.searchUrl,
                                    )
                                ) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onDismissAll()
                                }
                            },
                            onInsertSuggestion = {
                                textFieldState.setTextAndPlaceCursorAtEnd(
                                    currentSearchWebSuggestionItem.suggestion,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        color = color,
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = EblanSpacing.large,
                top = EblanSpacing.large,
                end = EblanSpacing.large,
                bottom = EblanSpacing.small,
            ),
    )
}

@Composable
private fun SearchShortcutRowItem(
    searchShortcutItem: SearchShortcutItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: (Rect) -> Unit,
) {
    var sourceBounds by remember { mutableStateOf(Rect()) }
    val eblanShortcutInfo = searchShortcutItem.eblanShortcutInfo
    val icon = eblanShortcutInfo.icon ?: searchShortcutItem.eblanApplicationInfoIcon
    val label = eblanShortcutInfo.shortLabel.ifBlank { eblanShortcutInfo.longLabel }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { layoutCoordinates ->
                val boundsInRoot = layoutCoordinates.boundsInRoot()
                sourceBounds = Rect(
                    boundsInRoot.left.roundToInt(),
                    boundsInRoot.top.roundToInt(),
                    boundsInRoot.right.roundToInt(),
                    boundsInRoot.bottom.roundToInt(),
                )
            },
        shape = shape,
        onClick = { onClick(sourceBounds) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = EblanSpacing.large,
                    vertical = EblanSpacing.medium,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                AsyncImage(
                    model = icon,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            } else {
                Icon(
                    imageVector = EblanLauncherIcons.Shortcut,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            }

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = searchShortcutItem.eblanApplicationInfoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SearchWebSuggestionRowItem(
    searchWebSuggestionItem: SearchWebSuggestionItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onInsertSuggestion: () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = EblanSpacing.large,
                    top = EblanSpacing.small,
                    end = EblanSpacing.small,
                    bottom = EblanSpacing.small,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = EblanLauncherIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Text(
                text = searchWebSuggestionItem.suggestion,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            IconButton(onClick = onInsertSuggestion) {
                Icon(
                    imageVector = EblanLauncherIcons.NorthWest,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun openWebSearchUrl(
    context: Context,
    searchUrl: String,
): Boolean = try {
    context.startActivity(
        Intent(
            Intent.ACTION_VIEW,
            searchUrl.toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (_: ActivityNotFoundException) {
    Toast.makeText(
        context,
        R.string.no_browser_found,
        Toast.LENGTH_SHORT,
    ).show()
    false
}
