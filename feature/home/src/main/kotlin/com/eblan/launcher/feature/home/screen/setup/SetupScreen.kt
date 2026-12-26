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
package com.eblan.launcher.feature.home.screen.setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.feature.home.R
import com.eblan.launcher.ui.dialog.SelectPageIndicatorDialog
import com.eblan.launcher.ui.dialog.SelectPagerTransitionEffectDialog
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsSliderItem
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.ui.settings.getTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SetupScreen(
    // State
    homeSettings: HomeSettings,
    modifier: Modifier = Modifier,
    // Actions
    onUpdateHomeSettings: (HomeSettings) -> Unit,
    onCompleteSetup: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { setupPageTitleResIds.size })
    val coroutineScope = rememberCoroutineScope()

    val isLastPage = pagerState.currentPage == setupPageTitleResIds.lastIndex

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(setupPageTitleResIds[pagerState.currentPage]))
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = EblanSpacing.extraLarge),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                ) {
                    Text(text = stringResource(R.string.setup_back))
                }

                Button(
                    onClick = {
                        if (isLastPage) {
                            onCompleteSetup()
                        } else {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (isLastPage) R.string.setup_finish else R.string.setup_next,
                        ),
                    )
                }
            }
        },
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            pageSpacing = EblanSpacing.large,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = EblanSpacing.large, vertical = EblanSpacing.large),
        ) { page ->
            when (page) {
                0 -> WelcomePage(
                    // State
                    isActive = pagerState.currentPage == page && !pagerState.isScrollInProgress,
                )

                1 -> GridAndDockPage(
                    // State
                    homeSettings = homeSettings,
                    // Actions
                    onUpdateHomeSettings = onUpdateHomeSettings,
                )

                2 -> PageFeelPage(
                    // State
                    homeSettings = homeSettings,
                    // Actions
                    onUpdateHomeSettings = onUpdateHomeSettings,
                )

                3 -> LookPage(
                    // State
                    homeSettings = homeSettings,
                    // Actions
                    onUpdateHomeSettings = onUpdateHomeSettings,
                )

                else -> DiscoverPage(
                    // State
                    isActive = pagerState.currentPage == page && !pagerState.isScrollInProgress,
                )
            }
        }
    }
}

@Composable
private fun WelcomePage(
    // State
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val iconScale = remember { Animatable(initialValue = 0.6f) }
    val iconAlpha = remember { Animatable(initialValue = 0f) }
    val flapTransition = rememberInfiniteTransition(label = "setupIconFlap")
    val flapProgress by flapTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "setupIconFlapProgress",
    )

    LaunchedEffect(key1 = isActive) {
        if (isActive) {
            launch {
                iconAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 800),
                )
            }

            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.setup_launcher_icon),
            contentDescription = null,
            modifier = Modifier
                .size(180.dp)
                .graphicsLayer {
                    scaleX = iconScale.value * (1f + 0.04f * flapProgress)
                    scaleY = iconScale.value * (1f - 0.08f * flapProgress)
                    translationY = -10.dp.toPx() * flapProgress
                    rotationZ = (flapProgress - 0.5f) * 8f
                    alpha = iconAlpha.value
                },
        )

        SetupRevealItem(delayMillis = 400L, isActive = isActive) {
            Text(
                modifier = Modifier.padding(top = EblanSpacing.extraLarge),
                text = stringResource(R.string.setup_welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        }

        SetupRevealItem(delayMillis = 550L, isActive = isActive) {
            Text(
                modifier = Modifier.padding(top = EblanSpacing.small),
                text = stringResource(R.string.setup_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun GridAndDockPage(
    // State
    homeSettings: HomeSettings,
    // Actions
    onUpdateHomeSettings: (HomeSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
    ) {
        SettingsSliderItem(
            title = stringResource(R.string.setup_columns),
            value = homeSettings.columns,
            valueRange = 1..12,
            shape = EblanShapes.first,
            onValueChange = { columns ->
                onUpdateHomeSettings(homeSettings.copy(columns = columns))
            },
        )

        SettingsSliderItem(
            title = stringResource(R.string.setup_rows),
            value = homeSettings.rows,
            valueRange = 1..12,
            shape = EblanShapes.middle,
            onValueChange = { rows ->
                onUpdateHomeSettings(homeSettings.copy(rows = rows))
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.setup_enable_dock),
            subtitle = stringResource(R.string.setup_enable_dock_description),
            checked = homeSettings.enableDock,
            shape = if (homeSettings.enableDock) EblanShapes.middle else EblanShapes.last,
            onClick = {
                onUpdateHomeSettings(homeSettings.copy(enableDock = !homeSettings.enableDock))
            },
            onCheckedChange = { enableDock ->
                onUpdateHomeSettings(homeSettings.copy(enableDock = enableDock))
            },
        )

        if (homeSettings.enableDock) {
            SettingsSliderItem(
                title = stringResource(R.string.setup_dock_columns),
                value = homeSettings.dockColumns,
                valueRange = 1..12,
                shape = EblanShapes.middle,
                onValueChange = { dockColumns ->
                    onUpdateHomeSettings(homeSettings.copy(dockColumns = dockColumns))
                },
            )

            SettingsSliderItem(
                title = stringResource(R.string.setup_dock_rows),
                value = homeSettings.dockRows,
                valueRange = 1..4,
                shape = EblanShapes.last,
                onValueChange = { dockRows ->
                    onUpdateHomeSettings(homeSettings.copy(dockRows = dockRows))
                },
            )
        }
    }
}

@Composable
private fun PageFeelPage(
    // State
    homeSettings: HomeSettings,
    // Actions
    onUpdateHomeSettings: (HomeSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPagerTransitionEffectDialog by remember { mutableStateOf(false) }
    var showPageIndicatorDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
    ) {
        SettingsSwitchItem(
            title = stringResource(R.string.setup_infinite_scroll),
            subtitle = stringResource(R.string.setup_infinite_scroll_description),
            checked = homeSettings.infiniteScroll,
            shape = EblanShapes.first,
            onClick = {
                onUpdateHomeSettings(homeSettings.copy(infiniteScroll = !homeSettings.infiniteScroll))
            },
            onCheckedChange = { infiniteScroll ->
                onUpdateHomeSettings(homeSettings.copy(infiniteScroll = infiniteScroll))
            },
        )

        SettingsColumnItem(
            title = stringResource(R.string.setup_transition),
            subtitle = homeSettings.pagerTransitionEffect.getTitle(),
            shape = EblanShapes.middle,
            onClick = {
                showPagerTransitionEffectDialog = true
            },
        )

        SettingsColumnItem(
            title = stringResource(R.string.setup_page_indicator),
            subtitle = homeSettings.pageIndicatorType.getTitle(),
            shape = EblanShapes.last,
            onClick = {
                showPageIndicatorDialog = true
            },
        )
    }

    if (showPagerTransitionEffectDialog) {
        SelectPagerTransitionEffectDialog(
            title = stringResource(R.string.setup_transition),
            selectedPagerTransitionEffect = homeSettings.pagerTransitionEffect,
            onUpdatePagerTransitionEffect = { pagerTransitionEffect ->
                onUpdateHomeSettings(homeSettings.copy(pagerTransitionEffect = pagerTransitionEffect))
            },
            onDismissRequest = {
                showPagerTransitionEffectDialog = false
            },
        )
    }

    if (showPageIndicatorDialog) {
        SelectPageIndicatorDialog(
            title = stringResource(R.string.setup_page_indicator),
            selectedPageIndicatorType = homeSettings.pageIndicatorType,
            onUpdatePageIndicatorType = { pageIndicatorType ->
                onUpdateHomeSettings(homeSettings.copy(pageIndicatorType = pageIndicatorType))
            },
            onDismissRequest = {
                showPageIndicatorDialog = false
            },
        )
    }
}

@Composable
private fun LookPage(
    // State
    homeSettings: HomeSettings,
    // Actions
    onUpdateHomeSettings: (HomeSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
    ) {
        SettingsSwitchItem(
            title = stringResource(R.string.setup_wallpaper_scroll),
            subtitle = stringResource(R.string.setup_wallpaper_scroll_description),
            checked = homeSettings.wallpaperScroll,
            shape = EblanShapes.first,
            onClick = {
                onUpdateHomeSettings(homeSettings.copy(wallpaperScroll = !homeSettings.wallpaperScroll))
            },
            onCheckedChange = { wallpaperScroll ->
                onUpdateHomeSettings(homeSettings.copy(wallpaperScroll = wallpaperScroll))
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.setup_status_bar),
            subtitle = stringResource(R.string.setup_status_bar_description),
            checked = homeSettings.showStatusBar,
            shape = EblanShapes.middle,
            onClick = {
                onUpdateHomeSettings(homeSettings.copy(showStatusBar = !homeSettings.showStatusBar))
            },
            onCheckedChange = { showStatusBar ->
                onUpdateHomeSettings(homeSettings.copy(showStatusBar = showStatusBar))
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.setup_navigation_bar),
            subtitle = stringResource(R.string.setup_navigation_bar_description),
            checked = homeSettings.showNavigationBar,
            shape = EblanShapes.last,
            onClick = {
                onUpdateHomeSettings(homeSettings.copy(showNavigationBar = !homeSettings.showNavigationBar))
            },
            onCheckedChange = { showNavigationBar ->
                onUpdateHomeSettings(homeSettings.copy(showNavigationBar = showNavigationBar))
            },
        )
    }
}

@Composable
private fun DiscoverPage(
    // State
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
    ) {
        SetupRevealItem(delayMillis = 0L, isActive = isActive, slideFromStart = true) {
            DiscoverItemCard(
                icon = EblanLauncherIcons.AutoAwesome,
                title = stringResource(R.string.setup_discover_ai_organizer_title),
                description = stringResource(R.string.setup_discover_ai_organizer_description),
                shape = EblanShapes.first,
            )
        }

        SetupRevealItem(delayMillis = 150L, isActive = isActive) {
            DiscoverItemCard(
                icon = EblanLauncherIcons.Visibility,
                title = stringResource(R.string.setup_discover_ai_icons_title),
                description = stringResource(R.string.setup_discover_ai_icons_description),
                shape = EblanShapes.middle,
            )
        }

        SetupRevealItem(delayMillis = 300L, isActive = isActive, slideFromStart = true) {
            DiscoverItemCard(
                icon = EblanLauncherIcons.Search,
                title = stringResource(R.string.setup_discover_search_title),
                description = stringResource(R.string.setup_discover_search_description),
                shape = EblanShapes.middle,
            )
        }

        SetupRevealItem(delayMillis = 450L, isActive = isActive) {
            DiscoverItemCard(
                icon = EblanLauncherIcons.Pages,
                title = stringResource(R.string.setup_discover_layout_types_title),
                description = stringResource(R.string.setup_discover_layout_types_description),
                shape = EblanShapes.middle,
            )
        }

        SetupRevealItem(delayMillis = 600L, isActive = isActive, slideFromStart = true) {
            DiscoverItemCard(
                icon = EblanLauncherIcons.Resize,
                title = stringResource(R.string.setup_discover_resize_title),
                description = stringResource(R.string.setup_discover_resize_description),
                shape = EblanShapes.last,
            )
        }
    }
}

@Composable
private fun DiscoverItemCard(
    // State
    icon: ImageVector,
    title: String,
    description: String,
    // Layout
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(EblanSpacing.large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier
                    .padding(start = EblanSpacing.large)
                    .size(32.dp),
                imageVector = icon,
                contentDescription = null,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = EblanSpacing.large,
                        top = EblanSpacing.large,
                        end = EblanSpacing.large,
                        bottom = EblanSpacing.large,
                    ),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private val setupPageTitleResIds = listOf(
    R.string.setup_welcome_top_bar_title,
    R.string.setup_grid_title,
    R.string.setup_page_feel_title,
    R.string.setup_look_title,
    R.string.setup_discover_title,
)

private val setupRevealSlideDistance = 32.dp

@Composable
private fun SetupRevealItem(
    // State
    delayMillis: Long,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    // Layout
    slideFromStart: Boolean = false,
    content: @Composable () -> Unit,
) {
    val revealProgress = remember { Animatable(initialValue = 0f) }
    val slideDistancePx = with(LocalDensity.current) { setupRevealSlideDistance.toPx() }

    LaunchedEffect(key1 = isActive) {
        if (isActive) {
            delay(delayMillis)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450),
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = revealProgress.value
            val remainingSlideDistancePx = (1f - revealProgress.value) * slideDistancePx
            if (slideFromStart) {
                translationX = -remainingSlideDistancePx
            } else {
                translationY = remainingSlideDistancePx
            }
        },
    ) {
        content()
    }
}
