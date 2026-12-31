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
package com.eblan.launcher.feature.home.screen.application.search

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.provider.ContactsContract
import android.text.format.DateUtils
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabel
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.search.RecentSearchApplicationItem
import com.eblan.launcher.domain.model.search.SearchAndroidSettingItem
import com.eblan.launcher.domain.model.search.SearchContactItem
import com.eblan.launcher.domain.model.search.SearchFileItem
import com.eblan.launcher.domain.model.search.SearchFileType
import com.eblan.launcher.domain.model.search.SearchHistoryItem
import com.eblan.launcher.domain.model.search.SearchShortcutItem
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.model.search.SearchZeroState
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.R
import com.eblan.launcher.feature.home.component.HomeHandler
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.getEblanUserTypeTitle
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SearchScreenSharedBoundsKey
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.FolderEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.PrivateSpaceEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.getSearchBarColors
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.getApplicationScreenTextColor
import com.eblan.launcher.platform.launcherapps.AndroidLauncherAppsWrapper
import com.eblan.launcher.ui.local.LocalLauncherApps
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlin.time.Duration.Companion.seconds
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
    searchZeroState: SearchZeroState,
    appDrawerSettings: AppDrawerSettings,
    searchSettings: SearchSettings,
    // Folder Settings
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    folderIconPackFilePaths: Map<String, String?>,
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    isVisibleFolderEblanApplicationInfos: Boolean,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    // Gesture and State
    isVisibleOverlay: Boolean,
    drag: Drag,
    // Callbacks
    onCloseSearchScreen: () -> Unit,
    onDismissAll: () -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSaveSearchHistory: (String) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressFolderApplicationInfo: (
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
    onTapFolderApplicationInfo: (folderEntry: FolderEntry) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val launcherApps = LocalLauncherApps.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current

    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val lazyGridState = rememberLazyGridState()

    val transition = animatedVisibilityScope.transition
    val isInProgress = transition.isRunning || transition.currentState != EnterExitState.Visible

    val sectionHeaderColor = getApplicationScreenTextColor(
        backgroundColor = appDrawerSettings.backgroundColor,
        customBackgroundColor = appDrawerSettings.customBackgroundColor,
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        defaultColor = MaterialTheme.colorScheme.primary,
    )

    val searchBarShape = RoundedCornerShape(SearchBarDefaults.InputFieldHeight / 2)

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
        snapshotFlow {
            textFieldState.text.toString()
                .trim()
                .replace("\\", "")
                .replace("%", "")
                .replace("_", "")
        }
            .distinctUntilChanged()
            .debounce { currentQuery ->
                if (currentQuery.isEmpty()) 0L else 50L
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
                clipInOverlayDuringTransition = OverlayClip(searchBarShape),
            )
        }
    } else {
        Modifier
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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
                    )
                    .then(sharedBoundsModifier),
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
                            launchTopSearchResult(
                                context = context,
                                launcherApps = launcherApps,
                                focusManager = focusManager,
                                query = textFieldState.text.toString(),
                                quickLaunchOnEnter = searchSettings.quickLaunchOnEnter,
                                universalSearchResult = universalSearchResult,
                                keyboardController = keyboardController,
                                onSaveSearchHistory = onSaveSearchHistory,
                                onRecordAppLaunch = onRecordAppLaunch,
                            )
                        },
                        placeholder = {
                            Text(text = stringResource(commonR.string.search))
                        },
                    )
                },
            )

            val isQueryBlank = textFieldState.text.isBlank()

            val isSearchEmptyStateVisible = if (isQueryBlank) {
                searchZeroState.isLoaded &&
                    searchZeroState.recentEblanApplicationItems.isEmpty() &&
                    searchZeroState.searchHistoryItems.isEmpty()
            } else {
                universalSearchResult.query == textFieldState.text.toString().trim() &&
                    isUniversalSearchResultEmpty(universalSearchResult = universalSearchResult)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(appDrawerSettings.appDrawerColumns),
                state = lazyGridState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime),
                contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding()),
                userScrollEnabled = !isVisibleOverlay && !isInProgress,
            ) {
                if (isQueryBlank) {
                    searchRecentApplicationInfoItems(
                        recentEblanApplicationItems = searchZeroState.recentEblanApplicationItems,
                        iconPackFilePaths = searchZeroState.iconPackFilePaths,
                        appDrawerSettings = appDrawerSettings,
                        sectionHeaderColor = sectionHeaderColor,
                        sharedTransitionScope = sharedTransitionScope,
                        drag = drag,
                        leftPadding = leftPadding,
                        topPadding = topPadding,
                        animations = animations,
                        isVisibleOverlay = isVisibleOverlay,
                        isScrollInProgress = lazyGridState.isScrollInProgress,
                        isInProgress = isInProgress,
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        onClearFocus = focusManager::clearFocus,
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                        onDragApplicationInfo = onDragApplicationInfo,
                        onLongPressApplicationInfo = onLongPressApplicationInfo,
                        onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                    )

                    searchHistoryItems(
                        searchHistoryItems = searchZeroState.searchHistoryItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickSearchHistoryItem = { currentSearchHistoryItem ->
                            textFieldState.setTextAndPlaceCursorAtEnd(
                                currentSearchHistoryItem.query,
                            )
                        },
                        onDeleteSearchHistoryItem = { currentSearchHistoryItem ->
                            onDeleteSearchHistory(currentSearchHistoryItem.normalizedQuery)
                        },
                    )
                } else {
                    searchApplicationInfoItems(
                        getEblanApplicationInfosByLabel = universalSearchResult.getEblanApplicationInfosByLabel,
                        appDrawerSettings = appDrawerSettings,
                        sectionHeaderColor = sectionHeaderColor,
                        sharedTransitionScope = sharedTransitionScope,
                        drag = drag,
                        leftPadding = leftPadding,
                        topPadding = topPadding,
                        animations = animations,
                        isVisibleOverlay = isVisibleOverlay,
                        isScrollInProgress = lazyGridState.isScrollInProgress,
                        isInProgress = isInProgress,
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        onClearFocus = {
                            onSaveSearchHistory(universalSearchResult.query)
                            focusManager.clearFocus()
                        },
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                        onDragApplicationInfo = onDragApplicationInfo,
                        onLongPressApplicationInfo = onLongPressApplicationInfo,
                        onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                    )

                    searchFolderItems(
                        folderEblanApplicationInfos = universalSearchResult.folderEblanApplicationInfos,
                        folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                        folderIconPackFilePaths = folderIconPackFilePaths,
                        appDrawerSettings = appDrawerSettings,
                        sectionHeaderColor = sectionHeaderColor,
                        sharedTransitionScope = sharedTransitionScope,
                        drag = drag,
                        animations = animations,
                        isVisibleOverlay = isVisibleOverlay,
                        isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                        folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                        isScrollInProgress = lazyGridState.isScrollInProgress,
                        isInProgress = isInProgress,
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        folderCornerRadius = folderCornerRadius,
                        folderBackgroundColor = folderBackgroundColor,
                        customFolderBackgroundColor = customFolderBackgroundColor,
                        folderBorderColor = folderBorderColor,
                        customFolderBorderColor = customFolderBorderColor,
                        folderBorderWidth = folderBorderWidth,
                        folderPreviewStyle = folderPreviewStyle,
                        folderPreviewColumns = folderPreviewColumns,
                        folderPreviewRows = folderPreviewRows,
                        folderPreviewItemCount = folderPreviewItemCount,
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                        onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                        onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
                        onTapFolderApplicationInfo = { folderEntry ->
                            onSaveSearchHistory(universalSearchResult.query)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onTapFolderApplicationInfo(folderEntry)
                        },
                    )

                    searchShortcutItems(
                        searchShortcutItems = universalSearchResult.searchShortcutItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickShortcut = { currentSearchShortcutItem, sourceBounds ->
                            onSaveSearchHistory(universalSearchResult.query)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            launcherApps.startShortcut(
                                serialNumber = currentSearchShortcutItem.eblanShortcutInfo.serialNumber,
                                packageName = currentSearchShortcutItem.eblanShortcutInfo.packageName,
                                id = currentSearchShortcutItem.eblanShortcutInfo.shortcutId,
                                sourceBounds = sourceBounds,
                            )
                        },
                    )

                    searchContactItems(
                        searchContactItems = universalSearchResult.searchContactItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickContact = { currentSearchContactItem ->
                            if (openContact(
                                    context = context,
                                    contactId = currentSearchContactItem.contactId,
                                    lookupKey = currentSearchContactItem.lookupKey,
                                )
                            ) {
                                onSaveSearchHistory(universalSearchResult.query)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        onCallContact = { phoneNumber ->
                            if (dialPhoneNumber(
                                    context = context,
                                    phoneNumber = phoneNumber,
                                )
                            ) {
                                onSaveSearchHistory(universalSearchResult.query)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        onMessageContact = { phoneNumber ->
                            if (sendSmsToPhoneNumber(
                                    context = context,
                                    phoneNumber = phoneNumber,
                                )
                            ) {
                                onSaveSearchHistory(universalSearchResult.query)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                    )

                    searchFileItems(
                        searchFileItems = universalSearchResult.searchFileItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickFile = { currentSearchFileItem ->
                            if (openFile(
                                    context = context,
                                    contentUri = currentSearchFileItem.contentUri,
                                    mimeType = currentSearchFileItem.mimeType,
                                )
                            ) {
                                onSaveSearchHistory(universalSearchResult.query)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                    )

                    searchAndroidSettingItems(
                        searchAndroidSettingItems = universalSearchResult.searchAndroidSettingItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickAndroidSetting = { currentSearchAndroidSettingItem ->
                            if (openAndroidSetting(
                                    context = context,
                                    action = currentSearchAndroidSettingItem.action,
                                    requiresPackageUri = currentSearchAndroidSettingItem.requiresPackageUri,
                                )
                            ) {
                                onSaveSearchHistory(universalSearchResult.query)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                    )

                    searchWebSuggestionItems(
                        searchWebSuggestionItems = universalSearchResult.searchWebSuggestionItems,
                        sectionHeaderColor = sectionHeaderColor,
                        onClickWebSuggestion = { currentSearchWebSuggestionItem ->
                            if (openWebSearchUrl(
                                    context = context,
                                    searchUrl = currentSearchWebSuggestionItem.searchUrl,
                                )
                            ) {
                                onSaveSearchHistory(currentSearchWebSuggestionItem.suggestion)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        onInsertWebSuggestion = { currentSearchWebSuggestionItem ->
                            textFieldState.setTextAndPlaceCursorAtEnd(
                                currentSearchWebSuggestionItem.suggestion,
                            )
                        },
                    )
                }

                if (isSearchEmptyStateVisible) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SearchEmptyState(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private fun isUniversalSearchResultEmpty(universalSearchResult: UniversalSearchResult): Boolean = universalSearchResult.getEblanApplicationInfosByLabel.eblanApplicationInfos.isEmpty() &&
    universalSearchResult.folderEblanApplicationInfos.isEmpty() &&
    universalSearchResult.searchShortcutItems.isEmpty() &&
    universalSearchResult.searchContactItems.isEmpty() &&
    universalSearchResult.searchFileItems.isEmpty() &&
    universalSearchResult.searchAndroidSettingItems.isEmpty() &&
    universalSearchResult.searchWebSuggestionItems.isEmpty()

@Composable
private fun SearchEmptyState(modifier: Modifier = Modifier) {
    val searchEmptyStateMessages = stringArrayResource(R.array.search_empty_state_messages)
    val randomSearchEmptyStateMessage = remember { searchEmptyStateMessages.random() }

    Text(
        text = randomSearchEmptyStateMessage,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(
            horizontal = EblanSpacing.extraLarge,
            vertical = EblanSpacing.extraLarge,
        ),
    )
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
    val coordinatesHolder = remember { LayoutCoordinatesHolder() }
    val eblanShortcutInfo = searchShortcutItem.eblanShortcutInfo
    val icon = eblanShortcutInfo.icon ?: searchShortcutItem.eblanApplicationInfoIcon
    val label = eblanShortcutInfo.shortLabel.ifBlank { eblanShortcutInfo.longLabel }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .captureLayoutCoordinates(coordinatesHolder),
        shape = shape,
        onClick = { onClick(coordinatesHolder.boundsInRootOrEmpty()) },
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
private fun SearchContactRowItem(
    searchContactItem: SearchContactItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCall: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val initial = searchContactItem.displayName
        .firstOrNull { currentChar -> currentChar.isLetterOrDigit() }
        ?.uppercaseChar()
    val phoneNumber = searchContactItem.phoneNumber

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
                    top = EblanSpacing.medium,
                    end = if (phoneNumber != null) {
                        EblanSpacing.small
                    } else {
                        EblanSpacing.large
                    },
                    bottom = EblanSpacing.medium,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (initial != null) {
                        Text(
                            text = initial.toString(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    } else {
                        Icon(
                            imageVector = EblanLauncherIcons.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    if (searchContactItem.photoUri != null) {
                        AsyncImage(
                            model = searchContactItem.photoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = searchContactItem.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (phoneNumber != null) {
                    Text(
                        text = phoneNumber,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (phoneNumber != null) {
                IconButton(
                    onClick = { onCall(phoneNumber) },
                ) {
                    Icon(
                        imageVector = EblanLauncherIcons.Call,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = { onMessage(phoneNumber) },
                ) {
                    Icon(
                        imageVector = EblanLauncherIcons.Message,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFileRowItem(
    searchFileItem: SearchFileItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val metadata = remember(
        key1 = searchFileItem.sizeBytes,
        key2 = searchFileItem.dateModifiedSeconds,
    ) {
        buildList {
            if (searchFileItem.sizeBytes > 0L) {
                add(Formatter.formatShortFileSize(context, searchFileItem.sizeBytes))
            }
            if (searchFileItem.dateModifiedSeconds > 0L) {
                add(
                    DateUtils.formatDateTime(
                        context,
                        searchFileItem.dateModifiedSeconds.seconds.inWholeMilliseconds,
                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
                    ),
                )
            }
        }.joinToString(separator = " · ")
    }

    val iconVector = when (searchFileItem.searchFileType) {
        SearchFileType.Image -> EblanLauncherIcons.Image
        SearchFileType.Video -> EblanLauncherIcons.VideoFile
        SearchFileType.Audio -> EblanLauncherIcons.AudioFile
        SearchFileType.Document -> EblanLauncherIcons.Description
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        onClick = onClick,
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
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )

                    if (searchFileItem.searchFileType == SearchFileType.Image) {
                        AsyncImage(
                            model = searchFileItem.contentUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = searchFileItem.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (metadata.isNotEmpty()) {
                    Text(
                        text = metadata,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchAndroidSettingRowItem(
    searchAndroidSettingItem: SearchAndroidSettingItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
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
                    horizontal = EblanSpacing.large,
                    vertical = EblanSpacing.medium,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = EblanLauncherIcons.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Text(
                text = searchAndroidSettingItem.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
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

@Composable
private fun SearchHistoryRowItem(
    searchHistoryItem: SearchHistoryItem,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDelete: () -> Unit,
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
                imageVector = EblanLauncherIcons.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.width(EblanSpacing.large))

            Text(
                text = searchHistoryItem.query,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = EblanLauncherIcons.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun LazyGridScope.searchRecentApplicationInfoItems(
    recentEblanApplicationItems: List<RecentSearchApplicationItem>,
    iconPackFilePaths: Map<String, String?>,
    appDrawerSettings: AppDrawerSettings,
    sectionHeaderColor: Color,
    sharedTransitionScope: SharedTransitionScope,
    drag: Drag,
    leftPadding: Int,
    topPadding: Int,
    animations: Boolean,
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    onClearFocus: () -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
) {
    if (recentEblanApplicationItems.isEmpty()) return

    item(
        key = "header_recent_apps",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(R.string.recent_apps),
            color = sectionHeaderColor,
        )
    }

    items(
        items = recentEblanApplicationItems,
        key = { currentRecentItem ->
            "recent_${currentRecentItem.eblanApplicationInfo.serialNumber}_${currentRecentItem.eblanApplicationInfo.componentName}"
        },
        contentType = { "recent_app" },
    ) { currentRecentItem ->
        val currentEblanApplicationInfo = currentRecentItem.eblanApplicationInfo
        val isPrivateSpaceApp = currentRecentItem.eblanUser.eblanUserType == EblanUserType.Private

        if (isPrivateSpaceApp) {
            PrivateSpaceEblanApplicationInfoItem(
                // Application Info
                eblanApplicationInfo = currentEblanApplicationInfo,
                // Settings and Styling
                gridItemSettings = appDrawerSettings.gridItemSettings,
                appDrawerRowsHeight = appDrawerSettings.appDrawerRowsHeight,
                iconPackFilePath = iconPackFilePaths[currentEblanApplicationInfo.componentName],
                isVisibleOverlay = isVisibleOverlay,
                backgroundColor = appDrawerSettings.backgroundColor,
                customBackgroundColor = appDrawerSettings.customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                leftPadding = leftPadding,
                topPadding = topPadding,
                // Actions
                onDismiss = onClearFocus,
                onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
            )
        } else {
            EblanApplicationInfoItem(
                // Application Data and Settings
                eblanApplicationInfo = currentEblanApplicationInfo,
                gridItemSettings = appDrawerSettings.gridItemSettings,
                iconPackFilePath = iconPackFilePaths[currentEblanApplicationInfo.componentName],
                // Layout and UI State
                sharedTransitionScope = sharedTransitionScope,
                parent = SharedElementKey.Parent.Search,
                drag = drag,
                leftPadding = leftPadding,
                topPadding = topPadding,
                animations = animations,
                isVisibleOverlay = isVisibleOverlay,
                isScrollInProgress = isScrollInProgress,
                isSwiping = isInProgress,
                backgroundColor = appDrawerSettings.backgroundColor,
                customBackgroundColor = appDrawerSettings.customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                modifier = Modifier.height(appDrawerSettings.appDrawerRowsHeight.dp),
                // Callbacks
                onDismiss = onClearFocus,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onDragApplicationInfo = onDragApplicationInfo,
                onLongPressApplicationInfo = onLongPressApplicationInfo,
            )
        }
    }
}

private fun LazyGridScope.searchHistoryItems(
    searchHistoryItems: List<SearchHistoryItem>,
    sectionHeaderColor: Color,
    onClickSearchHistoryItem: (SearchHistoryItem) -> Unit,
    onDeleteSearchHistoryItem: (SearchHistoryItem) -> Unit,
) {
    if (searchHistoryItems.isEmpty()) return

    item(
        key = "header_recent_searches",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(R.string.recent_searches),
            color = sectionHeaderColor,
        )
    }

    itemsIndexed(
        items = searchHistoryItems,
        key = { _, currentSearchHistoryItem ->
            "history_${currentSearchHistoryItem.normalizedQuery}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "history" },
    ) { index, currentSearchHistoryItem ->
        SearchHistoryRowItem(
            searchHistoryItem = currentSearchHistoryItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchHistoryItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { onClickSearchHistoryItem(currentSearchHistoryItem) },
            onDelete = { onDeleteSearchHistoryItem(currentSearchHistoryItem) },
        )
    }
}

private fun LazyGridScope.searchApplicationInfoItems(
    getEblanApplicationInfosByLabel: GetEblanApplicationInfosByLabel,
    appDrawerSettings: AppDrawerSettings,
    sectionHeaderColor: Color,
    sharedTransitionScope: SharedTransitionScope,
    drag: Drag,
    leftPadding: Int,
    topPadding: Int,
    animations: Boolean,
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    onClearFocus: () -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
) {
    if (getEblanApplicationInfosByLabel.eblanApplicationInfos.isEmpty()) return

    getEblanApplicationInfosByLabel.eblanApplicationInfos.forEach { (eblanUser, eblanApplicationInfos) ->
        if (eblanApplicationInfos.isEmpty()) return@forEach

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
                    iconPackFilePath = getEblanApplicationInfosByLabel.iconPackFilePaths[currentEblanApplicationInfo.componentName],
                    isVisibleOverlay = isVisibleOverlay,
                    backgroundColor = appDrawerSettings.backgroundColor,
                    customBackgroundColor = appDrawerSettings.customBackgroundColor,
                    systemTextColor = systemTextColor,
                    systemCustomTextColor = systemCustomTextColor,
                    leftPadding = leftPadding,
                    topPadding = topPadding,
                    // Actions
                    onDismiss = onClearFocus,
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
                    isScrollInProgress = isScrollInProgress,
                    isSwiping = isInProgress,
                    backgroundColor = appDrawerSettings.backgroundColor,
                    customBackgroundColor = appDrawerSettings.customBackgroundColor,
                    systemTextColor = systemTextColor,
                    systemCustomTextColor = systemCustomTextColor,
                    modifier = Modifier.height(appDrawerSettings.appDrawerRowsHeight.dp),
                    // Callbacks
                    onDismiss = onClearFocus,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onDragApplicationInfo = onDragApplicationInfo,
                    onLongPressApplicationInfo = onLongPressApplicationInfo,
                )
            }
        }
    }
}

private fun LazyGridScope.searchFolderItems(
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    folderIconPackFilePaths: Map<String, String?>,
    appDrawerSettings: AppDrawerSettings,
    sectionHeaderColor: Color,
    sharedTransitionScope: SharedTransitionScope,
    drag: Drag,
    animations: Boolean,
    isVisibleOverlay: Boolean,
    isVisibleFolderEblanApplicationInfos: Boolean,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onLongPressFolderApplicationInfo: (
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onTapFolderApplicationInfo: (folderEntry: FolderEntry) -> Unit,
) {
    if (folderEblanApplicationInfos.isEmpty()) return

    item(
        key = "header_folders",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(commonR.string.folders),
            color = sectionHeaderColor,
        )
    }

    items(
        items = folderEblanApplicationInfos,
        key = { currentFolderEblanApplicationInfo ->
            "folder_${currentFolderEblanApplicationInfo.id}"
        },
        contentType = { "folder" },
    ) { currentFolderEblanApplicationInfo ->
        val currentFolderPopup =
            folderEblanApplicationInfoPopups[currentFolderEblanApplicationInfo.id]

        FolderEblanApplicationInfoItem(
            // Core Data
            folderEblanApplicationInfo = currentFolderEblanApplicationInfo,
            gridItemSettings = appDrawerSettings.gridItemSettings,
            firstPageFolderEblanApplicationInfoGridItems = currentFolderPopup?.folderEblanApplicationInfoGridItemsByPage?.get(0),
            folderColumns = currentFolderPopup?.columns ?: 0,
            folderRows = currentFolderPopup?.rows ?: 0,
            iconPackFilePaths = folderIconPackFilePaths,
            // Animation and Transition
            sharedTransitionScope = sharedTransitionScope,
            parent = SharedElementKey.Parent.Search,
            animations = animations,
            // Visibility and State
            isVisibleOverlay = isVisibleOverlay,
            isVisibleFolder = isVisibleFolderEblanApplicationInfos &&
                folderEblanApplicationInfoEntries.any { currentFolderEntry ->
                    currentFolderEntry.id == currentFolderEblanApplicationInfo.id
                },
            isScrollInProgress = isScrollInProgress,
            isSwiping = isInProgress,
            // Styling and Appearance
            backgroundColor = appDrawerSettings.backgroundColor,
            customBackgroundColor = appDrawerSettings.customBackgroundColor,
            systemTextColor = systemTextColor,
            systemCustomTextColor = systemCustomTextColor,
            folderCornerRadius = folderCornerRadius,
            folderBackgroundColor = folderBackgroundColor,
            customFolderBackgroundColor = customFolderBackgroundColor,
            folderBorderColor = folderBorderColor,
            customFolderBorderColor = customFolderBorderColor,
            folderBorderWidth = folderBorderWidth,
            folderPreviewStyle = folderPreviewStyle,
            folderPreviewColumns = folderPreviewColumns,
            folderPreviewRows = folderPreviewRows,
            folderPreviewItemCount = folderPreviewItemCount,
            // Interaction
            drag = drag,
            modifier = Modifier.height(appDrawerSettings.appDrawerRowsHeight.dp),
            // Callbacks
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
            onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
            onTapFolderApplicationInfo = onTapFolderApplicationInfo,
        )
    }
}

private fun LazyGridScope.searchShortcutItems(
    searchShortcutItems: List<SearchShortcutItem>,
    sectionHeaderColor: Color,
    onClickShortcut: (SearchShortcutItem, Rect) -> Unit,
) {
    if (searchShortcutItems.isEmpty()) return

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
        items = searchShortcutItems,
        key = { _, currentSearchShortcutItem ->
            val eblanShortcutInfo = currentSearchShortcutItem.eblanShortcutInfo
            "shortcut/${eblanShortcutInfo.serialNumber}/${eblanShortcutInfo.packageName}/${eblanShortcutInfo.shortcutId}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "shortcut" },
    ) { index, currentSearchShortcutItem ->
        SearchShortcutRowItem(
            searchShortcutItem = currentSearchShortcutItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchShortcutItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { sourceBounds ->
                onClickShortcut(currentSearchShortcutItem, sourceBounds)
            },
        )
    }
}

private fun LazyGridScope.searchContactItems(
    searchContactItems: List<SearchContactItem>,
    sectionHeaderColor: Color,
    onClickContact: (SearchContactItem) -> Unit,
    onCallContact: (String) -> Unit,
    onMessageContact: (String) -> Unit,
) {
    if (searchContactItems.isEmpty()) return

    item(
        key = "header_people",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(R.string.people),
            color = sectionHeaderColor,
        )
    }

    itemsIndexed(
        items = searchContactItems,
        key = { _, currentSearchContactItem ->
            "contact/${currentSearchContactItem.contactId}/${currentSearchContactItem.lookupKey}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "contact" },
    ) { index, currentSearchContactItem ->
        SearchContactRowItem(
            searchContactItem = currentSearchContactItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchContactItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { onClickContact(currentSearchContactItem) },
            onCall = onCallContact,
            onMessage = onMessageContact,
        )
    }
}

private fun LazyGridScope.searchFileItems(
    searchFileItems: List<SearchFileItem>,
    sectionHeaderColor: Color,
    onClickFile: (SearchFileItem) -> Unit,
) {
    if (searchFileItems.isEmpty()) return

    item(
        key = "header_files",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(R.string.files),
            color = sectionHeaderColor,
        )
    }

    itemsIndexed(
        items = searchFileItems,
        key = { _, currentSearchFileItem ->
            "file/${currentSearchFileItem.searchFileType.name}/${currentSearchFileItem.id}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "file" },
    ) { index, currentSearchFileItem ->
        SearchFileRowItem(
            searchFileItem = currentSearchFileItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchFileItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { onClickFile(currentSearchFileItem) },
        )
    }
}

private fun LazyGridScope.searchAndroidSettingItems(
    searchAndroidSettingItems: List<SearchAndroidSettingItem>,
    sectionHeaderColor: Color,
    onClickAndroidSetting: (SearchAndroidSettingItem) -> Unit,
) {
    if (searchAndroidSettingItems.isEmpty()) return

    item(
        key = "header_android_settings",
        span = { GridItemSpan(maxLineSpan) },
        contentType = "header",
    ) {
        SearchSectionHeader(
            title = stringResource(R.string.android_settings),
            color = sectionHeaderColor,
        )
    }

    itemsIndexed(
        items = searchAndroidSettingItems,
        key = { _, currentSearchAndroidSettingItem ->
            "android_setting/${currentSearchAndroidSettingItem.action}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "android_setting" },
    ) { index, currentSearchAndroidSettingItem ->
        SearchAndroidSettingRowItem(
            searchAndroidSettingItem = currentSearchAndroidSettingItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchAndroidSettingItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { onClickAndroidSetting(currentSearchAndroidSettingItem) },
        )
    }
}

private fun LazyGridScope.searchWebSuggestionItems(
    searchWebSuggestionItems: List<SearchWebSuggestionItem>,
    sectionHeaderColor: Color,
    onClickWebSuggestion: (SearchWebSuggestionItem) -> Unit,
    onInsertWebSuggestion: (SearchWebSuggestionItem) -> Unit,
) {
    if (searchWebSuggestionItems.isEmpty()) return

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
        items = searchWebSuggestionItems,
        key = { index, currentSearchWebSuggestionItem ->
            "web_suggestion_${index}_${currentSearchWebSuggestionItem.suggestion}"
        },
        span = { _, _ -> GridItemSpan(maxLineSpan) },
        contentType = { _, _ -> "web_suggestion" },
    ) { index, currentSearchWebSuggestionItem ->
        SearchWebSuggestionRowItem(
            searchWebSuggestionItem = currentSearchWebSuggestionItem,
            shape = getSearchSectionItemShape(
                index = index,
                itemCount = searchWebSuggestionItems.size,
            ),
            modifier = Modifier.padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = 2.dp,
            ),
            onClick = { onClickWebSuggestion(currentSearchWebSuggestionItem) },
            onInsertSuggestion = { onInsertWebSuggestion(currentSearchWebSuggestionItem) },
        )
    }
}

private fun getSearchSectionItemShape(
    index: Int,
    itemCount: Int,
): Shape = when {
    itemCount == 1 -> EblanShapes.single
    index == 0 -> EblanShapes.first
    index == itemCount - 1 -> EblanShapes.last
    else -> EblanShapes.middle
}

private fun launchTopSearchResult(
    context: Context,
    launcherApps: AndroidLauncherAppsWrapper,
    focusManager: FocusManager,
    query: String,
    quickLaunchOnEnter: Boolean,
    universalSearchResult: UniversalSearchResult,
    keyboardController: SoftwareKeyboardController?,
    onSaveSearchHistory: (String) -> Unit,
    onRecordAppLaunch: (serialNumber: Long, componentName: String) -> Unit,
) {
    keyboardController?.hide()

    val trimmedQuery = query.trim()
    if (!quickLaunchOnEnter || trimmedQuery.isEmpty() || universalSearchResult.query != trimmedQuery) {
        return
    }

    val topEblanApplicationInfo =
        universalSearchResult.getEblanApplicationInfosByLabel.eblanApplicationInfos.values
            .firstOrNull()
            ?.firstOrNull()

    if (topEblanApplicationInfo != null) {
        onSaveSearchHistory(trimmedQuery)
        focusManager.clearFocus()

        if (launcherApps.startMainActivity(
                serialNumber = topEblanApplicationInfo.serialNumber,
                componentName = topEblanApplicationInfo.componentName,
                sourceBounds = Rect(),
            )
        ) {
            onRecordAppLaunch(
                topEblanApplicationInfo.serialNumber,
                topEblanApplicationInfo.componentName,
            )
        }

        return
    }

    val topEblanShortcutInfo = universalSearchResult.searchShortcutItems
        .firstOrNull()
        ?.eblanShortcutInfo

    if (topEblanShortcutInfo != null) {
        onSaveSearchHistory(trimmedQuery)
        focusManager.clearFocus()
        launcherApps.startShortcut(
            serialNumber = topEblanShortcutInfo.serialNumber,
            packageName = topEblanShortcutInfo.packageName,
            id = topEblanShortcutInfo.shortcutId,
            sourceBounds = Rect(),
        )
        return
    }

    val topSearchContactItem = universalSearchResult.searchContactItems.firstOrNull()
    if (topSearchContactItem != null) {
        if (openContact(
                context = context,
                contactId = topSearchContactItem.contactId,
                lookupKey = topSearchContactItem.lookupKey,
            )
        ) {
            onSaveSearchHistory(trimmedQuery)
            focusManager.clearFocus()
        }
        return
    }

    val topSearchFileItem = universalSearchResult.searchFileItems.firstOrNull()
    if (topSearchFileItem != null) {
        if (openFile(
                context = context,
                contentUri = topSearchFileItem.contentUri,
                mimeType = topSearchFileItem.mimeType,
            )
        ) {
            onSaveSearchHistory(trimmedQuery)
            focusManager.clearFocus()
        }
        return
    }

    val topSearchAndroidSettingItem =
        universalSearchResult.searchAndroidSettingItems.firstOrNull()
    if (topSearchAndroidSettingItem != null) {
        if (openAndroidSetting(
                context = context,
                action = topSearchAndroidSettingItem.action,
                requiresPackageUri = topSearchAndroidSettingItem.requiresPackageUri,
            )
        ) {
            onSaveSearchHistory(trimmedQuery)
            focusManager.clearFocus()
        }
        return
    }

    val topSearchWebSuggestionItem =
        universalSearchResult.searchWebSuggestionItems.firstOrNull()
    if (topSearchWebSuggestionItem != null &&
        openWebSearchUrl(
            context = context,
            searchUrl = topSearchWebSuggestionItem.searchUrl,
        )
    ) {
        onSaveSearchHistory(topSearchWebSuggestionItem.suggestion)
        focusManager.clearFocus()
    }
}

private fun openContact(
    context: Context,
    contactId: Long,
    lookupKey: String,
): Boolean = startActivitySafely(
    context = context,
    intent = Intent(
        Intent.ACTION_VIEW,
        ContactsContract.Contacts.getLookupUri(contactId, lookupKey),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    errorMessageResId = R.string.no_app_found,
)

private fun dialPhoneNumber(
    context: Context,
    phoneNumber: String,
): Boolean = startActivitySafely(
    context = context,
    intent = Intent(
        Intent.ACTION_DIAL,
        Uri.fromParts("tel", phoneNumber, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    errorMessageResId = R.string.no_app_found,
)

private fun sendSmsToPhoneNumber(
    context: Context,
    phoneNumber: String,
): Boolean = startActivitySafely(
    context = context,
    intent = Intent(
        Intent.ACTION_SENDTO,
        Uri.fromParts("smsto", phoneNumber, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    errorMessageResId = R.string.no_app_found,
)

private fun openFile(
    context: Context,
    contentUri: String,
    mimeType: String,
): Boolean = startActivitySafely(
    context = context,
    intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(contentUri.toUri(), mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    errorMessageResId = R.string.no_app_found,
)

private fun openAndroidSetting(
    context: Context,
    action: String,
    requiresPackageUri: Boolean,
): Boolean {
    val intent = if (requiresPackageUri) {
        Intent(
            action,
            Uri.fromParts("package", context.packageName, null),
        )
    } else {
        Intent(action)
    }

    return startActivitySafely(
        context = context,
        intent = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        errorMessageResId = R.string.no_app_found,
    )
}

private fun openWebSearchUrl(
    context: Context,
    searchUrl: String,
): Boolean = startActivitySafely(
    context = context,
    intent = Intent(
        Intent.ACTION_VIEW,
        searchUrl.toUri(),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    errorMessageResId = R.string.no_browser_found,
)

private fun startActivitySafely(
    context: Context,
    intent: Intent,
    errorMessageResId: Int,
): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    Toast.makeText(
        context,
        errorMessageResId,
        Toast.LENGTH_SHORT,
    ).show()
    false
} catch (_: SecurityException) {
    false
}
