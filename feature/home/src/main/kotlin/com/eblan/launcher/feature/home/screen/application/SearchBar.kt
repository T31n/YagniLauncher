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
package com.eblan.launcher.feature.home.screen.application

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarColors
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.model.SearchScreenSharedBoundsKey
import com.eblan.launcher.feature.home.util.getApplicationScreenTextColor
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.common.R as commonR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ApplicationSearchBar(
    // Layout and Transition
    sharedTransitionScope: SharedTransitionScope,
    // State
    sharedBoundsEnabled: Boolean,
    isVisibleOverlay: Boolean,
    isVisibleSearchScreen: Boolean,
    enableAiOrganizer: Boolean,
    // Appearance
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onTapSearchBar: () -> Unit,
    onTapAiOrganizer: () -> Unit,
) {
    val containerColor = getBackgroundColor(
        backgroundColor = backgroundColor,
        customBackgroundColor = customBackgroundColor,
        defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    val contentColor = getApplicationScreenTextColor(
        // Background Colors
        backgroundColor = backgroundColor,
        customBackgroundColor = customBackgroundColor,
        // Text Colors
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        // Defaults
        defaultColor = MaterialTheme.colorScheme.onSurface,
    )

    val searchBarShape = RoundedCornerShape(SearchBarDefaults.InputFieldHeight / 2)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = EblanSpacing.medium,
                end = EblanSpacing.medium,
                bottom = EblanSpacing.small,
            )
            .height(SearchBarDefaults.InputFieldHeight),
    ) {
        AnimatedVisibility(
            visible = !isVisibleSearchScreen,
            enter = if (sharedBoundsEnabled) fadeIn() else EnterTransition.None,
            exit = if (sharedBoundsEnabled) fadeOut() else ExitTransition.None,
        ) {
            val sharedBoundsModifier = if (sharedBoundsEnabled) {
                with(sharedTransitionScope) {
                    Modifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(
                            key = SearchScreenSharedBoundsKey,
                        ),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                        clipInOverlayDuringTransition = OverlayClip(searchBarShape),
                    )
                }
            } else {
                Modifier
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = sharedBoundsModifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = {
                        if (!isVisibleOverlay) {
                            onTapSearchBar()
                        }
                    },
                    shape = searchBarShape,
                    color = containerColor,
                    contentColor = contentColor,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = EblanSpacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
                    ) {
                        Icon(
                            imageVector = EblanLauncherIcons.Search,
                            contentDescription = null,
                            tint = contentColor,
                        )
                    }
                }

                if (enableAiOrganizer) {
                    Surface(
                        modifier = Modifier.size(SearchBarDefaults.InputFieldHeight),
                        onClick = {
                            if (!isVisibleOverlay) {
                                onTapAiOrganizer()
                            }
                        },
                        shape = CircleShape,
                        color = containerColor,
                        contentColor = contentColor,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = EblanLauncherIcons.AutoAwesome,
                                contentDescription = stringResource(commonR.string.ai_organizer),
                                tint = contentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun getSearchBarColors(
    // Background Colors
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    // Text Colors
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
): SearchBarColors {
    val containerColor = getBackgroundColor(
        backgroundColor = backgroundColor,
        customBackgroundColor = customBackgroundColor,
        defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    val contentColor = getApplicationScreenTextColor(
        // Background Colors
        backgroundColor = backgroundColor,
        customBackgroundColor = customBackgroundColor,
        // Text Colors
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        // Defaults
        defaultColor = MaterialTheme.colorScheme.onSurface,
    )

    val searchBarColors = SearchBarDefaults.colors(
        containerColor = containerColor,
        dividerColor = contentColor.copy(alpha = 0.3f),
        inputFieldColors = TextFieldDefaults.colors(
            focusedTextColor = contentColor,
            unfocusedTextColor = contentColor,
            focusedPlaceholderColor = contentColor.copy(alpha = 0.6f),
            unfocusedPlaceholderColor = contentColor.copy(alpha = 0.6f),
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedLeadingIconColor = contentColor,
            unfocusedLeadingIconColor = contentColor,
            focusedTrailingIconColor = contentColor,
            unfocusedTrailingIconColor = contentColor,
            cursorColor = contentColor,
        ),
    )

    return searchBarColors
}

@Composable
internal fun ApplicationFloatingActionButton(
    canPauseWorkProfile: Boolean,
    isQuietModeEnabled: Boolean,
    modifier: Modifier = Modifier,
    onPauseWorkProfile: () -> Unit,
) {
    if (!canPauseWorkProfile || isQuietModeEnabled) {
        return
    }

    FloatingActionButton(
        modifier = modifier,
        onClick = onPauseWorkProfile,
    ) {
        Icon(
            imageVector = EblanLauncherIcons.WorkOff,
            contentDescription = null,
        )
    }
}
