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
package com.eblan.launcher.feature.settings.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.component.EblanRadioButton
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import com.eblan.launcher.domain.model.userdata.ScreenOrientation
import com.eblan.launcher.feature.settings.home.model.HomeSettingsUiState
import com.eblan.launcher.ui.dialog.ColorPickerDialog
import com.eblan.launcher.ui.indicator.PageIndicator
import com.eblan.launcher.ui.modifier.pagerTransitionEffect
import com.eblan.launcher.ui.settings.GridItemSettings
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.ui.settings.SettingsCategoryText
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsSliderItem
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.ui.settings.getTitle
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import com.eblan.launcher.common.R as commonR

@Composable
internal fun HomeSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: HomeSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val homeSettingsUiState by viewModel.homeSettingsUiState.collectAsStateWithLifecycle()

    HomeSettingsScreen(
        modifier = modifier,
        homeSettingsUiState = homeSettingsUiState,
        onNavigateUp = onNavigateUp,
        onUpdateHomeSettings = viewModel::updateHomeSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSettingsScreen(
    modifier: Modifier = Modifier,
    homeSettingsUiState: HomeSettingsUiState,
    onNavigateUp: () -> Unit,
    onUpdateHomeSettings: (HomeSettings) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.home))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = EblanLauncherIcons.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (homeSettingsUiState is HomeSettingsUiState.Success) {
                Success(
                    homeSettings = homeSettingsUiState.homeSettings,
                    onUpdateHomeSettings = onUpdateHomeSettings,
                )
            }
        }
    }
}

@Composable
private fun Success(
    modifier: Modifier = Modifier,
    homeSettings: HomeSettings,
    onUpdateHomeSettings: (HomeSettings) -> Unit,
) {
    var showGridDialog by remember { mutableStateOf(false) }
    var showDockGridDialog by remember { mutableStateOf(false) }
    var showDockCustomBackgroundColorDialog by remember { mutableStateOf(false) }
    var showDockCornerRadiusDialog by remember { mutableStateOf(false) }
    var showPagerTransitionEffectDialog by remember { mutableStateOf(false) }
    var showPageIndicatorDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsColumnItem(
            // Content
            title = stringResource(commonR.string.grid),
            subtitle = "${homeSettings.columns}x${homeSettings.rows}",
            // Layout
            shape = EblanShapes.first,
            // Actions
            onClick = {
                showGridDialog = true
            },
        )

        SettingsColumnItem(
            title = stringResource(R.string.pager_transition_effect),
            subtitle = homeSettings.pagerTransitionEffect.getTitle(),
            shape = EblanShapes.middle,
            onClick = {
                showPagerTransitionEffectDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.infinite_scrolling),
            subtitle = stringResource(R.string.seamless_loop_page_scroll),
            // State
            checked = homeSettings.infiniteScroll,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(infiniteScroll = !homeSettings.infiniteScroll),
                )
            },
            onCheckedChange = { currentInfiniteScroll ->
                onUpdateHomeSettings(
                    homeSettings.copy(infiniteScroll = currentInfiniteScroll),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.wallpaper_scrolling),
            subtitle = stringResource(R.string.scroll_wallpaper_across_pages),
            // State
            checked = homeSettings.wallpaperScroll,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(wallpaperScroll = !homeSettings.wallpaperScroll),
                )
            },
            onCheckedChange = { currentWallpaperScroll ->
                onUpdateHomeSettings(
                    homeSettings.copy(wallpaperScroll = currentWallpaperScroll),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.screen_orientation),
            options = ScreenOrientation.entries,
            selected = homeSettings.screenOrientation,
            label = { currentScreenOrientation ->
                currentScreenOrientation.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentScreenOrientation ->
                onUpdateHomeSettings(
                    homeSettings.copy(screenOrientation = currentScreenOrientation),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.add_new_apps),
            subtitle = stringResource(R.string.add_new_apps_to_home_screen),
            // State
            checked = homeSettings.addNewAppsToHomeScreen,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(addNewAppsToHomeScreen = !homeSettings.addNewAppsToHomeScreen),
                )
            },
            onCheckedChange = { currentAddNewAppsToHomeScreen ->
                onUpdateHomeSettings(
                    homeSettings.copy(addNewAppsToHomeScreen = currentAddNewAppsToHomeScreen),
                )
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.page_indicator),
            subtitle = homeSettings.pageIndicatorType.getTitle(),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showPageIndicatorDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.show_status_bar),
            subtitle = stringResource(R.string.show_the_status_bar_on_the_home_screen),
            // State
            checked = homeSettings.showStatusBar,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(showStatusBar = !homeSettings.showStatusBar),
                )
            },
            onCheckedChange = { currentShowStatusBar ->
                onUpdateHomeSettings(
                    homeSettings.copy(showStatusBar = currentShowStatusBar),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.show_navigation_bar),
            subtitle = stringResource(R.string.show_the_navigation_bar_on_the_home_screen),
            // State
            checked = homeSettings.showNavigationBar,
            // Appearance
            shape = EblanShapes.last,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(showNavigationBar = !homeSettings.showNavigationBar),
                )
            },
            onCheckedChange = { currentShowNavigationBar ->
                onUpdateHomeSettings(
                    homeSettings.copy(showNavigationBar = currentShowNavigationBar),
                )
            },
        )

        SettingsCategoryText(text = stringResource(R.string.dock))

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.enable_dock),
            subtitle = stringResource(R.string.show_or_hide_the_dock),
            // State
            checked = homeSettings.enableDock,
            // Appearance
            shape = EblanShapes.first,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(enableDock = !homeSettings.enableDock),
                )
            },
            onCheckedChange = { currentEnableDock ->
                onUpdateHomeSettings(
                    homeSettings.copy(enableDock = currentEnableDock),
                )
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.dock_grid),
            subtitle = "${homeSettings.dockColumns}x${homeSettings.dockRows}",
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showDockGridDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.dock_infinite_scroll),
            subtitle = stringResource(R.string.seamless_loop_page_scroll),
            // State
            checked = homeSettings.dockInfiniteScroll,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(dockInfiniteScroll = !homeSettings.dockInfiniteScroll),
                )
            },
            onCheckedChange = { currentDockInfiniteScroll ->
                onUpdateHomeSettings(
                    homeSettings.copy(dockInfiniteScroll = currentDockInfiniteScroll),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.dock_background_color),
            options = BackgroundColor.entries,
            selected = homeSettings.dockBackgroundColor,
            label = { currentDockBackgroundColor ->
                currentDockBackgroundColor.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentDockBackgroundColor ->
                if (currentDockBackgroundColor == BackgroundColor.Custom) {
                    showDockCustomBackgroundColorDialog = true
                } else {
                    onUpdateHomeSettings(
                        homeSettings.copy(dockBackgroundColor = currentDockBackgroundColor),
                    )
                }
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.dock_padding),
            value = homeSettings.dockPadding,
            valueRange = 0..48,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentDockPadding ->
                onUpdateHomeSettings(
                    homeSettings.copy(dockPadding = currentDockPadding),
                )
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.dock_corner_radius),
            subtitle = stringResource(R.string.set_the_radius_for_each_dock_corner),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showDockCornerRadiusDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.add_bottom_padding),
            subtitle = stringResource(R.string.add_the_bottom_padding_of_the_dock),
            // State
            checked = homeSettings.addDockBottomPadding,
            // Appearance
            shape = EblanShapes.last,
            // Callbacks
            onClick = {
                onUpdateHomeSettings(
                    homeSettings.copy(addDockBottomPadding = !homeSettings.addDockBottomPadding),
                )
            },
            onCheckedChange = { currentAddDockBottomPadding ->
                onUpdateHomeSettings(
                    homeSettings.copy(addDockBottomPadding = currentAddDockBottomPadding),
                )
            },
        )

        GridItemSettings(
            // Grid item
            gridItemSettings = homeSettings.gridItemSettings,
            // Content
            title = stringResource(com.eblan.launcher.ui.R.string.grid_item),
            // Actions
            onUpdateGridItemSettings = { currentGridItemSettings ->
                onUpdateHomeSettings(
                    homeSettings.copy(gridItemSettings = currentGridItemSettings),
                )
            },
        )

        GridItemSettings(
            // Grid item
            gridItemSettings = homeSettings.dockGridItemSettings,
            // Content
            title = stringResource(R.string.dock_grid_item),
            // Actions
            onUpdateGridItemSettings = { currentDockGridItemSettings ->
                onUpdateHomeSettings(
                    homeSettings.copy(dockGridItemSettings = currentDockGridItemSettings),
                )
            },
        )
    }

    if (showGridDialog) {
        EditGridDialog(
            // Grid Dimensions
            columns = homeSettings.columns,
            rows = homeSettings.rows,
            // Callbacks
            onDismissRequest = {
                showGridDialog = false
            },
            onUpdateGrid = { columns, rows ->
                onUpdateHomeSettings(
                    homeSettings.copy(
                        columns = columns,
                        rows = rows,
                    ),
                )
            },
        )
    }

    if (showDockGridDialog) {
        EditDockGridDialog(
            // Grid
            dockColumns = homeSettings.dockColumns,
            dockRows = homeSettings.dockRows,
            // Callbacks
            onDismissRequest = {
                showDockGridDialog = false
            },
            onUpdateDockGrid = { dockColumns, dockRows ->
                onUpdateHomeSettings(
                    homeSettings.copy(
                        dockColumns = dockColumns,
                        dockRows = dockRows,
                    ),
                )
            },
        )
    }

    if (showDockCustomBackgroundColorDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(R.string.dock_background_color),
            customColor = homeSettings.dockCustomBackgroundColor,
            showAlphaSlider = true,
            // Callbacks
            onDismissRequest = {
                showDockCustomBackgroundColorDialog = false
            },
            onSelectColor = { currentDockCustomBackgroundColor ->
                onUpdateHomeSettings(
                    homeSettings.copy(
                        dockBackgroundColor = BackgroundColor.Custom,
                        dockCustomBackgroundColor = currentDockCustomBackgroundColor,
                    ),
                )
            },
        )
    }

    if (showDockCornerRadiusDialog) {
        EditDockCornerRadiusDialog(
            // Corner Radii
            dockTopStartCornerRadius = homeSettings.dockTopStartCornerRadius,
            dockTopEndCornerRadius = homeSettings.dockTopEndCornerRadius,
            dockBottomStartCornerRadius = homeSettings.dockBottomStartCornerRadius,
            dockBottomEndCornerRadius = homeSettings.dockBottomEndCornerRadius,
            // Callbacks
            onDismissRequest = {
                showDockCornerRadiusDialog = false
            },
            onUpdateCornerRadius = { dockTopStartCornerRadius, dockTopEndCornerRadius, dockBottomStartCornerRadius, dockBottomEndCornerRadius ->
                onUpdateHomeSettings(
                    homeSettings.copy(
                        dockTopStartCornerRadius = dockTopStartCornerRadius,
                        dockTopEndCornerRadius = dockTopEndCornerRadius,
                        dockBottomStartCornerRadius = dockBottomStartCornerRadius,
                        dockBottomEndCornerRadius = dockBottomEndCornerRadius,
                    ),
                )
            },
        )
    }

    if (showPagerTransitionEffectDialog) {
        SelectPagerTransitionEffectDialog(
            selectedPagerTransitionEffect = homeSettings.pagerTransitionEffect,
            onUpdatePagerTransitionEffect = { currentPagerTransitionEffect ->
                onUpdateHomeSettings(
                    homeSettings.copy(pagerTransitionEffect = currentPagerTransitionEffect),
                )
            },
            onDismissRequest = {
                showPagerTransitionEffectDialog = false
            },
        )
    }

    if (showPageIndicatorDialog) {
        SelectPageIndicatorDialog(
            selectedPageIndicatorType = homeSettings.pageIndicatorType,
            onUpdatePageIndicatorType = { currentPageIndicatorType ->
                onUpdateHomeSettings(
                    homeSettings.copy(pageIndicatorType = currentPageIndicatorType),
                )
            },
            onDismissRequest = {
                showPageIndicatorDialog = false
            },
        )
    }
}

@Composable
private fun SelectPagerTransitionEffectDialog(
    selectedPagerTransitionEffect: PagerTransitionEffect,
    modifier: Modifier = Modifier,
    onUpdatePagerTransitionEffect: (PagerTransitionEffect) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var pendingPagerTransitionEffect by remember { mutableStateOf(selectedPagerTransitionEffect) }
    var isPreviewAutoPlaying by remember { mutableStateOf(true) }

    val previewPagerState = rememberPagerState(
        initialPage = Int.MAX_VALUE / 2,
        pageCount = { Int.MAX_VALUE },
    )

    LaunchedEffect(isPreviewAutoPlaying) {
        while (isPreviewAutoPlaying) {
            delay(PREVIEW_AUTO_PLAY_INTERVAL_MILLIS.milliseconds)
            previewPagerState.animateScrollToPage(previewPagerState.currentPage + 1)
        }
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.pager_transition_effect),
            style = MaterialTheme.typography.titleLarge,
        )

        HorizontalPager(
            state = previewPagerState,
            pageSpacing = PREVIEW_PAGE_SPACING,
            modifier = Modifier
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT)
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPreviewAutoPlaying = false
                    }
                },
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pagerTransitionEffect(
                        pagerState = previewPagerState,
                        page = page,
                        effect = pendingPagerTransitionEffect,
                    )
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = EblanShapes.middle,
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = EblanShapes.middle,
                    ),
            )
        }

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(PagerTransitionEffect.entries) { currentPagerTransitionEffect ->
                EblanRadioButton(
                    selected = currentPagerTransitionEffect == pendingPagerTransitionEffect,
                    text = currentPagerTransitionEffect.getTitle(),
                    onClick = {
                        pendingPagerTransitionEffect = currentPagerTransitionEffect
                    },
                )
            }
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
                    onUpdatePagerTransitionEffect(pendingPagerTransitionEffect)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private const val PREVIEW_AUTO_PLAY_INTERVAL_MILLIS = 1500L
private val PREVIEW_HEIGHT = 160.dp
private val PREVIEW_PAGE_SPACING = 16.dp

@Composable
private fun SelectPageIndicatorDialog(
    selectedPageIndicatorType: PageIndicatorType,
    modifier: Modifier = Modifier,
    onUpdatePageIndicatorType: (PageIndicatorType) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var pendingPageIndicatorType by remember { mutableStateOf(selectedPageIndicatorType) }
    var isPreviewAutoPlaying by remember { mutableStateOf(true) }

    val previewPagerState = rememberPagerState(
        initialPage = Int.MAX_VALUE / 2,
        pageCount = { Int.MAX_VALUE },
    )

    LaunchedEffect(isPreviewAutoPlaying) {
        while (isPreviewAutoPlaying) {
            delay(INDICATOR_PREVIEW_INTERVAL_MILLIS.milliseconds)
            previewPagerState.animateScrollToPage(previewPagerState.currentPage + 1)
        }
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.page_indicator),
            style = MaterialTheme.typography.titleLarge,
        )

        HorizontalPager(
            state = previewPagerState,
            pageSpacing = INDICATOR_PREVIEW_PAGE_SPACING,
            modifier = Modifier
                .fillMaxWidth()
                .height(INDICATOR_PREVIEW_PAGE_HEIGHT)
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPreviewAutoPlaying = false
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = EblanShapes.middle,
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = EblanShapes.middle,
                    ),
            )
        }

        PageIndicator(
            gridHorizontalPagerState = previewPagerState,
            pageCount = INDICATOR_PREVIEW_PAGE_COUNT,
            infiniteScroll = true,
            color = MaterialTheme.colorScheme.primary,
            pageIndicatorType = pendingPageIndicatorType,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(PageIndicatorType.entries) { currentPageIndicatorType ->
                EblanRadioButton(
                    selected = currentPageIndicatorType == pendingPageIndicatorType,
                    text = currentPageIndicatorType.getTitle(),
                    onClick = {
                        pendingPageIndicatorType = currentPageIndicatorType
                    },
                )
            }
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
                    onUpdatePageIndicatorType(pendingPageIndicatorType)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private const val INDICATOR_PREVIEW_PAGE_COUNT = 4
private const val INDICATOR_PREVIEW_INTERVAL_MILLIS = 1200L
private val INDICATOR_PREVIEW_PAGE_HEIGHT = 120.dp
private val INDICATOR_PREVIEW_PAGE_SPACING = 16.dp

@Composable
private fun PagerTransitionEffect.getTitle(): String = when (this) {
    PagerTransitionEffect.None -> stringResource(R.string.transition_effect_none)
    PagerTransitionEffect.Fade -> stringResource(R.string.transition_effect_fade)
    PagerTransitionEffect.ZoomOut -> stringResource(R.string.transition_effect_zoom_out)
    PagerTransitionEffect.Depth -> stringResource(R.string.transition_effect_depth)
    PagerTransitionEffect.Cube -> stringResource(R.string.transition_effect_cube)
    PagerTransitionEffect.Flip -> stringResource(R.string.transition_effect_flip)
    PagerTransitionEffect.Parallax -> stringResource(R.string.transition_effect_parallax)
    PagerTransitionEffect.Stack -> stringResource(R.string.transition_effect_stack)
    PagerTransitionEffect.CubeInside -> stringResource(R.string.transition_effect_cube_inside)
    PagerTransitionEffect.Accordion -> stringResource(R.string.transition_effect_accordion)
    PagerTransitionEffect.Windmill -> stringResource(R.string.transition_effect_windmill)
    PagerTransitionEffect.Jelly -> stringResource(R.string.transition_effect_jelly)
    PagerTransitionEffect.Hinge -> stringResource(R.string.transition_effect_hinge)
    PagerTransitionEffect.Pinwheel -> stringResource(R.string.transition_effect_pinwheel)
    PagerTransitionEffect.CardToss -> stringResource(R.string.transition_effect_card_toss)
    PagerTransitionEffect.Crt -> stringResource(R.string.transition_effect_crt)
    PagerTransitionEffect.Random -> stringResource(R.string.transition_effect_random)
}

@Composable
private fun ScreenOrientation.getTitle(): String = when (this) {
    ScreenOrientation.System -> stringResource(commonR.string.system)
    ScreenOrientation.Portrait -> stringResource(R.string.portrait)
    ScreenOrientation.Landscape -> stringResource(R.string.landscape)
}

@Composable
private fun PageIndicatorType.getTitle(): String = when (this) {
    PageIndicatorType.Dots -> stringResource(R.string.page_indicator_dots)
    PageIndicatorType.Line -> stringResource(R.string.page_indicator_line)
    PageIndicatorType.Worm -> stringResource(R.string.page_indicator_worm)
    PageIndicatorType.JumpingDot -> stringResource(R.string.page_indicator_jumping_dot)
    PageIndicatorType.Equalizer -> stringResource(R.string.page_indicator_equalizer)
    PageIndicatorType.Diamonds -> stringResource(R.string.page_indicator_diamonds)
    PageIndicatorType.Numbers -> stringResource(R.string.page_indicator_numbers)
    PageIndicatorType.PacMan -> stringResource(R.string.page_indicator_pac_man)
    PageIndicatorType.None -> stringResource(commonR.string.none)
}

@Composable
private fun EditDockCornerRadiusDialog(
    // Corner Radii
    dockTopStartCornerRadius: Int,
    dockTopEndCornerRadius: Int,
    dockBottomStartCornerRadius: Int,
    dockBottomEndCornerRadius: Int,
    // Modifiers
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateCornerRadius: (
        dockTopStartCornerRadius: Int,
        dockTopEndCornerRadius: Int,
        dockBottomStartCornerRadius: Int,
        dockBottomEndCornerRadius: Int,
    ) -> Unit,
) {
    var currentDockTopStartCornerRadius by remember(dockTopStartCornerRadius) {
        mutableIntStateOf(
            dockTopStartCornerRadius.coerceIn(CORNER_RADIUS_RANGE.first, CORNER_RADIUS_RANGE.last),
        )
    }
    var currentDockTopEndCornerRadius by remember(dockTopEndCornerRadius) {
        mutableIntStateOf(
            dockTopEndCornerRadius.coerceIn(CORNER_RADIUS_RANGE.first, CORNER_RADIUS_RANGE.last),
        )
    }
    var currentDockBottomStartCornerRadius by remember(dockBottomStartCornerRadius) {
        mutableIntStateOf(
            dockBottomStartCornerRadius.coerceIn(
                CORNER_RADIUS_RANGE.first,
                CORNER_RADIUS_RANGE.last,
            ),
        )
    }
    var currentDockBottomEndCornerRadius by remember(dockBottomEndCornerRadius) {
        mutableIntStateOf(
            dockBottomEndCornerRadius.coerceIn(CORNER_RADIUS_RANGE.first, CORNER_RADIUS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.dock_corner_radius),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            LabeledSlider(
                label = stringResource(R.string.top_start),
                value = currentDockTopStartCornerRadius,
                valueRange = CORNER_RADIUS_RANGE,
                onValueChange = { currentDockTopStartCornerRadius = it },
            )

            LabeledSlider(
                label = stringResource(R.string.top_end),
                value = currentDockTopEndCornerRadius,
                valueRange = CORNER_RADIUS_RANGE,
                onValueChange = { currentDockTopEndCornerRadius = it },
            )

            LabeledSlider(
                label = stringResource(R.string.bottom_start),
                value = currentDockBottomStartCornerRadius,
                valueRange = CORNER_RADIUS_RANGE,
                onValueChange = { currentDockBottomStartCornerRadius = it },
            )

            LabeledSlider(
                label = stringResource(R.string.bottom_end),
                value = currentDockBottomEndCornerRadius,
                valueRange = CORNER_RADIUS_RANGE,
                onValueChange = { currentDockBottomEndCornerRadius = it },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateCornerRadius(
                        currentDockTopStartCornerRadius,
                        currentDockTopEndCornerRadius,
                        currentDockBottomStartCornerRadius,
                        currentDockBottomEndCornerRadius,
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
private fun EditDockGridDialog(
    // Grid
    dockColumns: Int,
    dockRows: Int,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateDockGrid: (
        dockColumns: Int,
        dockRows: Int,
    ) -> Unit,
) {
    var currentDockColumns by remember(dockColumns) {
        mutableIntStateOf(dockColumns)
    }
    var currentDockRows by remember(dockRows) {
        mutableIntStateOf(dockRows)
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.dock_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            GridPreview(
                columns = currentDockColumns,
                rows = currentDockRows,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            LabeledSlider(
                label = stringResource(commonR.string.columns),
                value = currentDockColumns,
                valueRange = DOCK_COLUMNS_RANGE,
                onValueChange = { currentDockColumns = it },
            )

            LabeledSlider(
                label = stringResource(commonR.string.rows),
                value = currentDockRows,
                valueRange = DOCK_ROWS_RANGE,
                onValueChange = { currentDockRows = it },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateDockGrid(currentDockColumns, currentDockRows)

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun EditGridDialog(
    // Modifier
    modifier: Modifier = Modifier,
    // Grid Dimensions
    columns: Int,
    rows: Int,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateGrid: (
        columns: Int,
        rows: Int,
    ) -> Unit,
) {
    var currentColumns by remember(columns) {
        mutableIntStateOf(columns)
    }
    var currentRows by remember(rows) {
        mutableIntStateOf(rows)
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(commonR.string.grid),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            GridPreview(
                columns = currentColumns,
                rows = currentRows,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            LabeledSlider(
                label = stringResource(commonR.string.columns),
                value = currentColumns,
                valueRange = GRID_RANGE,
                onValueChange = { currentColumns = it },
            )

            LabeledSlider(
                label = stringResource(commonR.string.rows),
                value = currentRows,
                valueRange = GRID_RANGE,
                onValueChange = { currentRows = it },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateGrid(currentColumns, currentRows)

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun GridPreview(
    columns: Int,
    rows: Int,
    // Modifier
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .size(PREVIEW_HEIGHT)
            .padding(all = 4.dp),
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(weight = 1f),
            ) {
                repeat(columns) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(weight = 1f)
                            .padding(all = 2.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = EblanShapes.middle,
                            )
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = EblanShapes.middle,
                            ),
                    )
                }
            }
        }
    }
}

private val CORNER_RADIUS_RANGE = 0..50
private val DOCK_COLUMNS_RANGE = 1..12
private val DOCK_ROWS_RANGE = 1..4
private val GRID_RANGE = 1..12
