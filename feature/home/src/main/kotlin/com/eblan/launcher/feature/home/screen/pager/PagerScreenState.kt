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
package com.eblan.launcher.feature.home.screen.pager

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps.PinItemRequest
import android.os.Build
import android.os.IBinder
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoGroup
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveFolderEblanApplicationInfoGridItemResult
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.launcherapps.PinItemRequestType
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.GridItemSource
import com.eblan.launcher.feature.home.model.PageDirection
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.platform.launcherapps.AndroidLauncherAppsWrapper
import com.eblan.launcher.platform.launcherapps.PinItemRequestWrapper
import com.eblan.launcher.platform.statusbarmanager.AndroidStatusBarManagerWrapper
import com.eblan.launcher.platform.usermanager.AndroidUserManagerWrapper
import com.eblan.launcher.platform.wallpapermanager.AndroidWallpaperManagerWrapper
import com.eblan.launcher.platform.widgetmanager.AndroidAppWidgetManagerWrapper
import com.eblan.launcher.ui.indicator.calculatePage
import com.eblan.launcher.ui.local.LocalAppWidgetManager
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalPinItemRequest
import com.eblan.launcher.ui.local.LocalStatusBarManager
import com.eblan.launcher.ui.local.LocalUserManager
import com.eblan.launcher.ui.local.LocalWallpaperManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
internal fun rememberPagerScreenState(
    // Settings
    gestureSettings: GestureSettings,
    wallpaperScroll: Boolean,
    lockMovement: Boolean,
    pageCount: Int,
    infiniteScroll: Boolean,
    initialPage: Int,
    dockInfiniteScroll: Boolean,
    dockInitialPage: Int,
    dockPageCount: Int,
    // Dimensions
    screenHeight: Int,
    // Callbacks
    onGetPinGridItem: (PinItemRequestType) -> Unit,
    onResetPinGridItem: () -> Unit,
): PagerScreenState {
    val scope = rememberCoroutineScope()

    val context = LocalContext.current

    val androidAppWidgetManagerWrapper = LocalAppWidgetManager.current

    val androidLauncherAppsWrapper = LocalLauncherApps.current

    val androidWallpaperManagerWrapper = LocalWallpaperManager.current

    val density = LocalDensity.current

    val androidUserManagerWrapper = LocalUserManager.current

    val pinItemRequestWrapper = LocalPinItemRequest.current

    val androidStatusBarManagerWrapper = LocalStatusBarManager.current

    val onRecordAppLaunch = LocalRecordAppLaunch.current

    val panelAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    return remember(
        screenHeight,
        gestureSettings,
        wallpaperScroll,
        lockMovement,
        pageCount,
        infiniteScroll,
        initialPage,
        dockInfiniteScroll,
        dockInitialPage,
        dockPageCount,
    ) {
        PagerScreenState(
            density = density,
            screenHeight = screenHeight,
            androidAppWidgetManagerWrapper = androidAppWidgetManagerWrapper,
            androidLauncherAppsWrapper = androidLauncherAppsWrapper,
            androidStatusBarManagerWrapper = androidStatusBarManagerWrapper,
            scope = scope,
            context = context,
            androidUserManagerWrapper = androidUserManagerWrapper,
            pinItemRequestWrapper = pinItemRequestWrapper,
            gestureSettings = gestureSettings,
            wallpaperScroll = wallpaperScroll,
            lockMovement = lockMovement,
            pageCount = pageCount,
            infiniteScroll = infiniteScroll,
            initialPage = initialPage,
            dockInfiniteScroll = dockInfiniteScroll,
            dockInitialPage = dockInitialPage,
            dockPageCount = dockPageCount,
            androidWallpaperManagerWrapper = androidWallpaperManagerWrapper,
            onGetPinGridItem = onGetPinGridItem,
            onResetPinGridItem = onResetPinGridItem,
            onRecordAppLaunch = onRecordAppLaunch,
            panelAnimationSpec = panelAnimationSpec,
        )
    }
}

/**
 * The [PagerScreen] is so huge that we have to do this
 * 2k LOC is unacceptable and this is only what we've got
 */
internal class PagerScreenState(
    density: Density,
    private val screenHeight: Int,
    private val androidAppWidgetManagerWrapper: AndroidAppWidgetManagerWrapper,
    private val androidLauncherAppsWrapper: AndroidLauncherAppsWrapper,
    private val androidStatusBarManagerWrapper: AndroidStatusBarManagerWrapper,
    private val scope: CoroutineScope,
    private val context: Context,
    private val androidUserManagerWrapper: AndroidUserManagerWrapper,
    private val pinItemRequestWrapper: PinItemRequestWrapper,
    private val gestureSettings: GestureSettings,
    private val wallpaperScroll: Boolean,
    private val lockMovement: Boolean,
    private val pageCount: Int,
    private val infiniteScroll: Boolean,
    private val initialPage: Int,
    private val dockInfiniteScroll: Boolean,
    private val dockInitialPage: Int,
    private val dockPageCount: Int,
    private val androidWallpaperManagerWrapper: AndroidWallpaperManagerWrapper,
    private val onGetPinGridItem: (PinItemRequestType) -> Unit,
    private val onResetPinGridItem: () -> Unit,
    private val onRecordAppLaunch: (serialNumber: Long, componentName: String) -> Unit,
    private val panelAnimationSpec: AnimationSpec<Float>,
) {
    var eblanApplicationInfoGroup by mutableStateOf<EblanApplicationInfoGroup?>(null)
        private set

    var showGridItemMenu by mutableStateOf(false)
        private set

    var showSettingsMenu by mutableStateOf(false)
        private set

    var showFolderGridItemMenu by mutableStateOf(false)
        private set

    var isDragging by mutableStateOf(false)
        private set

    var settingsMenuIntOffset by mutableStateOf<IntOffset?>(null)
        private set

    var menuIntOffset by mutableStateOf<IntOffset?>(null)
        private set

    var menuIntSize by mutableStateOf<IntSize?>(null)
        private set

    var widgetGridItem by mutableStateOf<GridItem?>(null)
        private set

    var gridPageDirection by mutableStateOf<PageDirection?>(null)
        private set

    var dockPageDirection by mutableStateOf<PageDirection?>(null)
        private set

    var dragIntOffset by mutableStateOf(IntOffset.Zero)
        private set

    var overlayIntOffset by mutableStateOf<IntOffset?>(null)
        private set

    var overlayIntSize by mutableStateOf<IntSize?>(null)
        private set

    var overlayImageBitmap by mutableStateOf<ImageBitmap?>(null)
        private set

    var drag by mutableStateOf(Drag.None)
        private set

    var sharedElementKey by mutableStateOf<SharedElementKey?>(null)
        private set

    var associate by mutableStateOf<Associate?>(null)
        private set

    val target = object : DragAndDropTarget {
        override fun onStarted(event: DragAndDropEvent) {
            if (lockMovement) return

            val offset = with(event.toAndroidDragEvent()) {
                IntOffset(x = x.roundToInt(), y = y.roundToInt())
            }

            drag = Drag.Start

            dragIntOffset = offset

            scope.launch {
                handlePinItemRequest(pinItemRequestWrapper.getPinItemRequest())
            }
        }

        override fun onEnded(event: DragAndDropEvent) {
            if (lockMovement) return

            updateDrag(Drag.End)

            val pinItemRequest = pinItemRequestWrapper.getPinItemRequest()

            if (pinItemRequest != null) {
                onResetPinGridItem()

                pinItemRequestWrapper.updatePinItemRequest(null)
            }
        }

        override fun onMoved(event: DragAndDropEvent) {
            if (lockMovement) return

            val offset = with(event.toAndroidDragEvent()) {
                IntOffset(x = x.roundToInt(), y = y.roundToInt())
            }

            drag = Drag.Dragging

            dragIntOffset = offset
        }

        override fun onDrop(event: DragAndDropEvent): Boolean = !lockMovement
    }

    val applicationScreenSwipeY = Animatable(screenHeight.toFloat()).apply {
        updateBounds(lowerBound = null, upperBound = screenHeight.toFloat())
    }

    val isApplicationScreenVisible by derivedStateOf {
        applicationScreenSwipeY.value < screenHeight.toFloat()
    }

    val showApplicationScreen by derivedStateOf {
        applicationScreenSwipeY.value < screenHeight.toFloat() ||
            applicationScreenSwipeY.targetValue < screenHeight.toFloat()
    }

    val applicationScreenAlpha by derivedStateOf {
        ((screenHeight - applicationScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val pagerScreenAlpha by derivedStateOf {
        val threshold = screenHeight / 2

        ((applicationScreenSwipeY.value - threshold) / threshold).coerceIn(0f, 1f)
    }

    val widgetScreenSwipeY = Animatable(screenHeight.toFloat()).apply {
        updateBounds(lowerBound = null, upperBound = screenHeight.toFloat())
    }

    val showWidgetScreen by derivedStateOf {
        widgetScreenSwipeY.value < screenHeight.toFloat() ||
            widgetScreenSwipeY.targetValue < screenHeight.toFloat()
    }

    val widgetScreenAlpha by derivedStateOf {
        ((screenHeight - widgetScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val shortcutConfigScreenSwipeY = Animatable(screenHeight.toFloat()).apply {
        updateBounds(lowerBound = null, upperBound = screenHeight.toFloat())
    }

    val showShortcutConfigScreen by derivedStateOf {
        shortcutConfigScreenSwipeY.value < screenHeight.toFloat() ||
            shortcutConfigScreenSwipeY.targetValue < screenHeight.toFloat()
    }

    val shortcutConfigScreenAlpha by derivedStateOf {
        ((screenHeight - shortcutConfigScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val appWidgetScreenSwipeY = Animatable(screenHeight.toFloat()).apply {
        updateBounds(lowerBound = null, upperBound = screenHeight.toFloat())
    }

    var isCloseGridItemMenu by mutableStateOf(false)
        private set

    var isCloseFolderGridItemMenu by mutableStateOf(false)
        private set

    var showSearchScreen by mutableStateOf(false)
        private set

    var lastAppWidgetId by mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID)
        private set

    val isAvailableSystemNavigation by derivedStateOf {
        applicationScreenSwipeY.value == screenHeight.toFloat() &&
            applicationScreenSwipeY.targetValue == screenHeight.toFloat() &&
            !showSearchScreen &&
            !showWidgetScreen &&
            !showShortcutConfigScreen &&
            !showGridItemMenu &&
            !showSettingsMenu &&
            !showFolderGridItemMenu &&
            eblanApplicationInfoGroup == null
    }

    var showFolderEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    var isCloseFolderEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    var showFolderEblanApplicationInfoGridItemMenu by mutableStateOf(false)
        private set

    var isCloseFolderEblanApplicationInfoGridItemMenu by mutableStateOf(false)
        private set

    var showEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    var showPrivateEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    var selectedEblanApplicationInfo by mutableStateOf<EblanApplicationInfo?>(null)
        private set

    var selectedFolderEblanApplicationInfo by mutableStateOf<FolderEblanApplicationInfo?>(null)
        private set

    var isCloseEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    var selectedGridItem by mutableStateOf<GridItem?>(null)
        private set

    var selectedFolderEblanApplicationInfoGridItem by mutableStateOf<FolderEblanApplicationInfoGridItem?>(
        null,
    )
        private set

    var isClosePrivateEblanApplicationInfoMenu by mutableStateOf(false)
        private set

    private var verticalSwipeDelta = 0f

    private val touchSlop = with(density) {
        50.dp.toPx()
    }

    private var accumulatedDragOffset by mutableStateOf(Offset.Zero)

    suspend fun handlePinGridItemEffect(
        // Item
        pinGridItem: GridItem?,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        if (lockMovement || pinGridItem == null) return

        val pinItemRequest = pinItemRequestWrapper.getPinItemRequest() ?: return

        if (isApplicationScreenVisible) {
            applicationScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
                animationSpec = panelAnimationSpec,
            )
        }

        onUpdateGridItemSource(
            GridItemSource.Pin(pinItemRequest),
        )

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = pinGridItem,
                conflictingGridItem = null,
            ),
        )

        onUpdateIsVisibleOverlay(true)

        isDragging = true
    }

    fun handleDoubleTap() {
        handleEblanAction(
            // Context and Action
            context = context,
            eblanAction = gestureSettings.doubleTap,
            // System Wrappers
            launcherApps = androidLauncherAppsWrapper,
            statusBarManagerWrapper = androidStatusBarManagerWrapper,
            // Callbacks
            onOpenAppDrawer = ::openApplicationScreen,
            onRecordAppLaunch = onRecordAppLaunch,
        )
    }

    fun dragStart(offset: Offset) {
        if (lockMovement) return

        drag = Drag.Start

        dragIntOffset = offset.round()

        accumulatedDragOffset = Offset.Zero
    }

    fun drag(dragAmount: Offset) {
        if (lockMovement) return

        accumulatedDragOffset += dragAmount

        if (accumulatedDragOffset.getDistance() >= touchSlop) {
            drag = Drag.Dragging

            if (showGridItemMenu && !isDragging && overlayImageBitmap != null) {
                dragGridItem()
            }
        }

        dragIntOffset += dragAmount.round()

        overlayIntOffset = overlayIntOffset?.plus(dragAmount.round())
    }

    fun resetOverlay() {
        overlayImageBitmap = null

        sharedElementKey = null

        overlayIntOffset = null

        overlayIntSize = null

        accumulatedDragOffset = Offset.Zero

        drag = Drag.None
    }

    fun dismissGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedGridItem = null

        showGridItemMenu = false

        isCloseGridItemMenu = false

        resetIdleDrag()
    }

    fun dismissFolderGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedGridItem = null

        showFolderGridItemMenu = false

        isCloseFolderGridItemMenu = false

        resetIdleDrag()
    }

    fun dismissFolderEblanApplicationMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedFolderEblanApplicationInfo = null

        showFolderEblanApplicationInfoMenu = false

        isCloseFolderEblanApplicationInfoMenu = false

        resetIdleDrag()
    }

    fun dismissFolderEblanApplicationInfoGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedFolderEblanApplicationInfoGridItem = null

        showFolderEblanApplicationInfoGridItemMenu = false

        isCloseFolderEblanApplicationInfoGridItemMenu = false

        resetIdleDrag()
    }

    fun dismissEblanApplicationInfoMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedEblanApplicationInfo = null

        showEblanApplicationInfoMenu = false

        isCloseEblanApplicationInfoMenu = false

        resetIdleDrag()
    }

    fun dismissPrivateEblanApplicationInfoMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedEblanApplicationInfo = null

        showPrivateEblanApplicationInfoMenu = false

        isClosePrivateEblanApplicationInfoMenu = false

        resetIdleDrag()
    }

    fun updateIsDragging(value: Boolean) {
        isDragging = value
    }

    fun updateDrag(value: Drag) {
        drag = value

        if (value == Drag.End || value == Drag.Cancel || value == Drag.None) {
            accumulatedDragOffset = Offset.Zero
        }
    }

    fun updateSharedElementKey(value: SharedElementKey?) {
        sharedElementKey = value
    }

    fun verticalDragStart() {
        verticalSwipeDelta = 0f
    }

    fun verticalDrag(dragAmount: Float) {
        verticalSwipeDelta += dragAmount

        val targetSwipeY = when {
            verticalSwipeDelta < 0f && gestureSettings.swipeUp.eblanActionType == EblanActionType.OpenAppDrawer -> {
                (screenHeight.toFloat() + verticalSwipeDelta).coerceIn(0f, screenHeight.toFloat())
            }

            verticalSwipeDelta > 0f && gestureSettings.swipeDown.eblanActionType == EblanActionType.OpenAppDrawer -> {
                (screenHeight.toFloat() - verticalSwipeDelta).coerceIn(0f, screenHeight.toFloat())
            }

            else -> {
                screenHeight.toFloat()
            }
        }

        if (targetSwipeY != applicationScreenSwipeY.value || applicationScreenSwipeY.isRunning) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                applicationScreenSwipeY.snapTo(targetSwipeY)
            }
        }
    }

    fun verticalDragEnd() {
        val swipeThreshold = 100f
        val delta = verticalSwipeDelta

        verticalSwipeDelta = 0f

        if (delta < -swipeThreshold) {
            handleEblanAction(
                // Context and Action
                context = context,
                eblanAction = gestureSettings.swipeUp,
                // System Wrappers
                launcherApps = androidLauncherAppsWrapper,
                statusBarManagerWrapper = androidStatusBarManagerWrapper,
                // Callbacks
                onOpenAppDrawer = {},
                onRecordAppLaunch = onRecordAppLaunch,
            )
        }

        if (delta > swipeThreshold) {
            handleEblanAction(
                // Context and Action
                context = context,
                eblanAction = gestureSettings.swipeDown,
                // System Wrappers
                launcherApps = androidLauncherAppsWrapper,
                statusBarManagerWrapper = androidStatusBarManagerWrapper,
                // Callbacks
                onOpenAppDrawer = {},
                onRecordAppLaunch = onRecordAppLaunch,
            )
        }

        val shouldOpenAppDrawer =
            (delta < -swipeThreshold && gestureSettings.swipeUp.eblanActionType == EblanActionType.OpenAppDrawer) ||
                (delta > swipeThreshold && gestureSettings.swipeDown.eblanActionType == EblanActionType.OpenAppDrawer)

        if (shouldOpenAppDrawer || showApplicationScreen) {
            scope.launch {
                applicationScreenSwipeY.animateTo(
                    targetValue = if (shouldOpenAppDrawer) 0f else screenHeight.toFloat(),
                    animationSpec = panelAnimationSpec,
                )
            }
        }
    }

    fun verticalDragCancel() {
        verticalSwipeDelta = 0f

        if (showApplicationScreen) {
            scope.launch {
                applicationScreenSwipeY.animateTo(screenHeight.toFloat(), panelAnimationSpec)
            }
        }
    }

    fun showSettingsMenu(offset: Offset) {
        settingsMenuIntOffset = offset.round()

        showSettingsMenu = true
    }

    fun dismissSettingsMenu() {
        settingsMenuIntOffset = null

        showSettingsMenu = false

        resetIdleDrag()
    }

    fun openApplicationScreen() {
        scope.launch {
            applicationScreenSwipeY.animateTo(
                targetValue = 0f,
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun openSearchScreen() {
        showSearchScreen = true
    }

    fun closeSearchScreen() {
        showSearchScreen = false
    }

    fun dismissApplicationScreen() {
        closeSearchScreen()

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            applicationScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun verticalDragApplicationScreen(dragAmount: Float) {
        scope.launch {
            applicationScreenSwipeY.snapTo(
                (applicationScreenSwipeY.value + dragAmount).coerceIn(
                    0f,
                    screenHeight.toFloat(),
                ),
            )
        }
    }

    fun openWidgetScreen() {
        scope.launch {
            widgetScreenSwipeY.animateTo(
                targetValue = 0f,
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun dismissWidgetScreen() {
        scope.launch {
            widgetScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun verticalDragWidgetScreen(dragAmount: Float) {
        scope.launch {
            widgetScreenSwipeY.snapTo(
                (widgetScreenSwipeY.value + dragAmount).coerceIn(
                    0f,
                    screenHeight.toFloat(),
                ),
            )
        }
    }

    fun verticalDragShortcutConfigScreen(dragAmount: Float) {
        scope.launch {
            shortcutConfigScreenSwipeY.snapTo(
                (shortcutConfigScreenSwipeY.value + dragAmount).coerceIn(
                    0f,
                    screenHeight.toFloat(),
                ),
            )
        }
    }

    fun openShortcutConfigScreen() {
        scope.launch {
            shortcutConfigScreenSwipeY.animateTo(
                targetValue = 0f,
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun dismissShortcutConfigScreen() {
        scope.launch {
            shortcutConfigScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun dismissAppWidgetScreen() {
        scope.launch {
            appWidgetScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
                animationSpec = panelAnimationSpec,
            )

            eblanApplicationInfoGroup = null
        }
    }

    fun openAppWidgetScreen(value: EblanApplicationInfoGroup) {
        scope.launch {
            eblanApplicationInfoGroup = value

            appWidgetScreenSwipeY.animateTo(
                targetValue = 0f,
                animationSpec = panelAnimationSpec,
            )
        }
    }

    fun verticalDragAppWidgetScreen(dragAmount: Float) {
        scope.launch {
            appWidgetScreenSwipeY.snapTo(
                (appWidgetScreenSwipeY.value + dragAmount).coerceIn(
                    0f,
                    screenHeight.toFloat(),
                ),
            )
        }
    }

    suspend fun handlePinItemRequest(pinItemRequest: PinItemRequest?) {
        if (pinItemRequest == null) {
            return
        }

        when (pinItemRequest.requestType) {
            PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                pinItemRequest.handleAppWidgetRequestType()
            }

            PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
                pinItemRequest.handleRequestTypeShortcut()
            }
        }
    }

    fun handleOnDragEndApplicationScreen() {
        scope.launch {
            if (applicationScreenSwipeY.value > 200f) {
                applicationScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                    animationSpec = panelAnimationSpec,
                )
            } else {
                applicationScreenSwipeY.animateTo(
                    targetValue = 0f,
                    animationSpec = panelAnimationSpec,
                )
            }
        }
    }

    fun handleOnDragEndWidgetScreen() {
        scope.launch {
            if (widgetScreenSwipeY.value > 200f) {
                widgetScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                    animationSpec = panelAnimationSpec,
                )
            } else {
                widgetScreenSwipeY.animateTo(
                    targetValue = 0f,
                    animationSpec = panelAnimationSpec,
                )
            }
        }
    }

    fun handleOnDragEndShortcutConfigScreen() {
        scope.launch {
            if (shortcutConfigScreenSwipeY.value > 200f) {
                shortcutConfigScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                    animationSpec = panelAnimationSpec,
                )
            } else {
                shortcutConfigScreenSwipeY.animateTo(
                    targetValue = 0f,
                    animationSpec = panelAnimationSpec,
                )
            }
        }
    }

    fun handleOnDragEndAppWidgetScreen() {
        scope.launch {
            if (appWidgetScreenSwipeY.value > 200f) {
                dismissAppWidgetScreen()
            } else {
                appWidgetScreenSwipeY.animateTo(
                    targetValue = 0f,
                    animationSpec = panelAnimationSpec,
                )
            }
        }
    }

    suspend fun handleWallpaperScrollEffect(
        horizontalPagerState: PagerState,
        windowToken: IBinder,
    ) {
        if (!wallpaperScroll || pageCount <= 1) return

        var reverseXOffset: Float

        snapshotFlow { horizontalPagerState.currentPageOffsetFraction }.onStart {
            androidWallpaperManagerWrapper.setWallpaperOffsetSteps(
                xStep = 1f / (pageCount - 1),
                yStep = 1f,
            )
        }.collect { offsetFraction ->
            val page = calculatePage(
                index = horizontalPagerState.currentPage,
                infiniteScroll = infiniteScroll,
                pageCount = pageCount,
            )

            val scrollProgress = page + offsetFraction

            if (scrollProgress < 0f) {
                reverseXOffset = offsetFraction.absoluteValue

                androidWallpaperManagerWrapper.setWallpaperOffsets(
                    windowToken = windowToken,
                    xOffset = reverseXOffset,
                    yOffset = 0f,
                )
            } else if (scrollProgress > pageCount - 1) {
                reverseXOffset = 1f - offsetFraction

                androidWallpaperManagerWrapper.setWallpaperOffsets(
                    windowToken = windowToken,
                    xOffset = reverseXOffset,
                    yOffset = 0f,
                )
            } else {
                val xOffset = scrollProgress / (pageCount - 1)

                androidWallpaperManagerWrapper.setWallpaperOffsets(
                    windowToken = windowToken,
                    xOffset = xOffset,
                    yOffset = 0f,
                )
            }

            if (offsetFraction == 0f) {
                reverseXOffset = offsetFraction
            }
        }
    }

    fun handleSystemNavigation(
        dockGridHorizontalPagerState: PagerState,
        gridHorizontalPagerState: PagerState,
        windowToken: IBinder,
    ) {
        fun getInfiniteScrollInitialPage(
            currentPage: Int,
            initialPage: Int,
            pageCount: Int,
            center: Int,
        ): Int {
            var diff = initialPage - Math.floorMod(currentPage - center, pageCount)

            val halfCount = pageCount / 2

            if (diff > halfCount) {
                diff -= pageCount
            } else if (diff < -halfCount) {
                diff += pageCount
            }

            return currentPage + diff
        }

        scope.launch {
            gridHorizontalPagerState.animateScrollToPage(
                if (infiniteScroll) {
                    getInfiniteScrollInitialPage(
                        currentPage = gridHorizontalPagerState.currentPage,
                        initialPage = initialPage,
                        pageCount = pageCount,
                        center = Int.MAX_VALUE / 2,
                    )
                } else {
                    initialPage
                },
            )
        }

        scope.launch {
            dockGridHorizontalPagerState.animateScrollToPage(
                if (dockInfiniteScroll) {
                    getInfiniteScrollInitialPage(
                        currentPage = dockGridHorizontalPagerState.currentPage,
                        initialPage = dockInitialPage,
                        pageCount = dockPageCount,
                        center = Int.MAX_VALUE / 2,
                    )
                } else {
                    dockInitialPage
                },
            )
        }

        if (wallpaperScroll && pageCount > 1) {
            val page = calculatePage(
                index = gridHorizontalPagerState.currentPage,
                infiniteScroll = infiniteScroll,
                pageCount = pageCount,
            )

            androidWallpaperManagerWrapper.setWallpaperOffsetSteps(
                xStep = 1f / (pageCount - 1),
                yStep = 1f,
            )

            androidWallpaperManagerWrapper.setWallpaperOffsets(
                windowToken = windowToken,
                xOffset = page.toFloat() / (pageCount - 1),
                yOffset = 0f,
            )
        }
    }

    fun handleEblanActionIntent(intent: Intent) {
        if (intent.action != EblanAction.ACTION || !isAvailableSystemNavigation) return

        val eblanAction = intent.getStringExtra(EblanAction.NAME)?.let { currentEblanActionJson ->
            Json.decodeFromString<EblanAction>(currentEblanActionJson)
        } ?: return

        handleEblanAction(
            // Context and Action
            context = context,
            eblanAction = eblanAction,
            // System Wrappers
            launcherApps = androidLauncherAppsWrapper,
            statusBarManagerWrapper = androidStatusBarManagerWrapper,
            // Callbacks
            onOpenAppDrawer = ::openApplicationScreen,
            onRecordAppLaunch = onRecordAppLaunch,
        )
    }

    fun updateAssociate(value: Associate) {
        associate = value
    }

    fun updateLastAppWidgetId(value: Int) {
        lastAppWidgetId = value
    }

    fun updateWidgetGridItem(value: GridItem) {
        widgetGridItem = value
    }

    fun updateGridPageDirection(value: PageDirection?) {
        gridPageDirection = value
    }

    fun updateDockPageDirection(value: PageDirection?) {
        dockPageDirection = value
    }

    fun dragShortcutInfoFromGridItemMenu(
        // Drag source information
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            isCloseGridItemMenu = true

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragShortcutInfoFromApplicationMenu(
        // Drag information
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            isCloseEblanApplicationInfoMenu = true

            dismissApplicationScreen()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragShortcutInfoFromFolderGridItemMenu(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        // Shared element key
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
        onResetFolderGridItemEntries: () -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            isCloseFolderGridItemMenu = true

            onResetFolderGridItemEntries()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragShortcutInfoFromFolderApplicationGridItemMenu(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        // Shared element key
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
        onResetFolderEblanApplicationInfoEntries: () -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            isCloseFolderEblanApplicationInfoGridItemMenu = true

            onResetFolderEblanApplicationInfoEntries()

            dismissApplicationScreen()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragAppWidget(
        // Widget details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        // Drag position and size
        intOffset: IntOffset,
        intSize: IntSize,
        // Shared element
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
        onResetFolderGridItemEntries: () -> Unit,
        onResetFolderEblanApplicationInfoEntries: () -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            eblanApplicationInfoGroup = null

            onResetFolderGridItemEntries()

            onResetFolderEblanApplicationInfoEntries()

            closeSearchScreen()

            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                applicationScreenSwipeY.snapTo(screenHeight.toFloat())
                appWidgetScreenSwipeY.snapTo(screenHeight.toFloat())
            }

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun longPressGridItem(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        newSharedElementKey: SharedElementKey,
        // Grid item position and size
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        fun showMenu() {
            menuIntOffset = intOffset

            menuIntSize = intSize

            selectedGridItem = gridItem

            showGridItemMenu = true
        }

        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = ::showMenu,
        ) {
            onUpdateGridItemSource(GridItemSource.Existing)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            showMenu()

            if (drag == Drag.Dragging) {
                dragGridItem()
            }

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun showFolderWhenDragging(
        // Folder and item being dragged
        folderEntry: FolderEntry,
        movingGridItem: GridItem,
        // Callbacks
        onShowFolderWhenDragging: (
            folderEntry: FolderEntry,
            movingGridItem: GridItem,
        ) -> Unit,
    ) {
        if (lockMovement) return

        sharedElementKey = SharedElementKey(
            id = movingGridItem.id,
            parent = SharedElementKey.Parent.Folder,
        )

        onShowFolderWhenDragging(
            folderEntry,
            movingGridItem,
        )
    }

    fun dragGridItem() {
        if (lockMovement) return

        isDragging = true

        isCloseGridItemMenu = true
    }

    fun longPressFolderGridItem(
        // Item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        // Position and size
        intOffset: IntOffset,
        intSize: IntSize,
        // Shared element
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        fun showMenu() {
            menuIntOffset = intOffset

            menuIntSize = intSize

            selectedGridItem = gridItem

            showFolderGridItemMenu = true
        }

        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = ::showMenu,
        ) {
            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = true,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            showMenu()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragFolderGridItem() {
        if (lockMovement) return

        isDragging = true

        isCloseFolderGridItemMenu = true
    }

    fun moveFolderGridItemOutsideFolder(
        // Item to move
        gridItem: GridItem,
        // New location
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onMoveFolderGridItemOutsideFolder: (GridItem) -> Unit,
    ) {
        if (lockMovement) return

        sharedElementKey = newSharedElementKey

        onMoveFolderGridItemOutsideFolder(gridItem)
    }

    fun dragWidget(
        // Drag details
        gridItem: GridItem,
        newSharedElementKey: SharedElementKey,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            dismissWidgetScreen()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragShortcutConfig(
        // Drag item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = null,
        ) {
            onUpdateGridItemSource(GridItemSource.New)

            onUpdateMoveGridItemResult(
                MoveGridItemResult(
                    isSuccess = false,
                    movingGridItem = gridItem,
                    conflictingGridItem = null,
                ),
            )

            isDragging = true

            dismissShortcutConfigScreen()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun longPressEblanApplicationInfo(
        // Application Info
        eblanApplicationInfo: EblanApplicationInfo,
        // Layout Bounds
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ): Boolean {
        fun showMenu() {
            menuIntOffset = intOffset

            menuIntSize = intSize

            selectedEblanApplicationInfo = eblanApplicationInfo

            showEblanApplicationInfoMenu = true
        }

        return showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = ::showMenu,
        ) {
            showMenu()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragEblanApplicationInfo(
        gridItem: GridItem,
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        if (lockMovement) return

        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        isDragging = true

        isCloseEblanApplicationInfoMenu = true

        dismissApplicationScreen()
    }

    fun longPressPrivateSpaceEblanApplicationInfoItem(
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) {
        menuIntOffset = intOffset

        menuIntSize = intSize

        selectedEblanApplicationInfo = eblanApplicationInfo

        showPrivateEblanApplicationInfoMenu = true
    }

    fun dragFolderEblanApplicationInfo(
        // Data
        folderId: String,
        gridItem: GridItem,
        // Callbacks
        onDragFolderEblanApplicationInfoToGrid: (
            folderId: String,
            movingGridItem: GridItem,
        ) -> Unit,
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        if (lockMovement) return

        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        isDragging = true

        isCloseFolderEblanApplicationInfoMenu = true

        dismissApplicationScreen()

        onDragFolderEblanApplicationInfoToGrid(
            folderId,
            gridItem,
        )
    }

    fun longPressFolderEblanApplicationInfo(
        // Target Data
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        newSharedElementKey: SharedElementKey,
        // Visual Data
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ): Boolean {
        fun showMenu() {
            menuIntOffset = intOffset

            menuIntSize = intSize

            selectedFolderEblanApplicationInfo = folderEblanApplicationInfo

            showFolderEblanApplicationInfoMenu = true
        }

        return showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = ::showMenu,
        ) {
            showMenu()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun longPressFolderEblanApplicationInfoGridItem(
        // Item
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        // Visuals
        newSharedElementKey: SharedElementKey,
        imageBitmap: ImageBitmap?,
        // Layout
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateMoveFolderEblanApplicationInfoGridItemResult: (MoveFolderEblanApplicationInfoGridItemResult) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ) {
        fun showMenu() {
            menuIntOffset = intOffset

            menuIntSize = intSize

            selectedFolderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem

            showFolderEblanApplicationInfoGridItemMenu = true
        }

        showOverlay(
            imageBitmap = imageBitmap,
            intOffset = intOffset,
            intSize = intSize,
            newSharedElementKey = newSharedElementKey,
            onWithoutOverlay = ::showMenu,
        ) {
            onUpdateMoveFolderEblanApplicationInfoGridItemResult(
                MoveFolderEblanApplicationInfoGridItemResult(
                    isSuccess = true,
                    folderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem,
                ),
            )

            showMenu()

            onUpdateIsVisibleOverlay(true)
        }
    }

    fun dragFolderEblanApplicationInfoGridItem() {
        if (lockMovement) return

        isDragging = true

        isCloseFolderEblanApplicationInfoGridItemMenu = true
    }

    fun moveFolderEblanApplicationInfoGridItemOutsideFolder(
        // Grid Items
        folderId: String,
        isFolder: Boolean,
        movingGridItem: GridItem,
        // Actions
        onMoveFolderEblanApplicationInfoGridItemOutsideFolder: (
            folderId: String,
            isFolder: Boolean,
            movingGridItem: GridItem,
        ) -> Unit,
    ) {
        if (lockMovement) return

        isDragging = true

        dismissApplicationScreen()

        onMoveFolderEblanApplicationInfoGridItemOutsideFolder(
            folderId,
            isFolder,
            movingGridItem,
        )
    }

    private fun resetIdleDrag() {
        if (overlayImageBitmap == null && (drag == Drag.End || drag == Drag.Cancel)) {
            updateDrag(Drag.None)
        }
    }

    private fun showOverlay(
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        onWithoutOverlay: (() -> Unit)?,
        onShowOverlay: () -> Unit,
    ): Boolean = when {
        lockMovement -> {
            onWithoutOverlay?.invoke()
            resetIdleDrag()
            false
        }

        drag == Drag.Cancel -> {
            resetIdleDrag()
            false
        }

        drag == Drag.End || imageBitmap == null -> {
            onWithoutOverlay?.invoke()
            resetIdleDrag()
            false
        }

        else -> {
            overlayImageBitmap = imageBitmap

            overlayIntOffset = if (drag == Drag.Start || drag == Drag.Dragging) {
                intOffset + accumulatedDragOffset.round()
            } else {
                intOffset
            }

            overlayIntSize = intSize

            sharedElementKey = newSharedElementKey

            onShowOverlay()
            true
        }
    }

    private suspend fun PinItemRequest.handleRequestTypeShortcut() {
        val shortcutInfo = shortcutInfo ?: return

        val serialNumber =
            androidUserManagerWrapper.getSerialNumberForUser(shortcutInfo.userHandle)

        val icon = androidLauncherAppsWrapper.getShortcutBadgedIconByteArray(
            shortcutInfo = shortcutInfo,
            density = 0,
        )

        onGetPinGridItem(
            PinItemRequestType.ShortcutInfo(
                serialNumber = serialNumber,
                shortcutId = shortcutInfo.id,
                packageName = shortcutInfo.`package`,
                shortLabel = shortcutInfo.shortLabel.toString(),
                longLabel = shortcutInfo.longLabel.toString(),
                isEnabled = shortcutInfo.isEnabled,
                disabledMessage = shortcutInfo.disabledMessage?.toString(),
                icon = icon,
            ),
        )
    }

    private suspend fun PinItemRequest.handleAppWidgetRequestType() {
        val appWidgetProviderInfo = getAppWidgetProviderInfo(context) ?: return

        val componentName = appWidgetProviderInfo.provider.flattenToString()

        val serialNumber = androidUserManagerWrapper.getSerialNumberForUser(
            appWidgetProviderInfo.profile,
        )

        val preview = androidAppWidgetManagerWrapper.loadPreviewImageByteArray(
            appWidgetProviderInfo = appWidgetProviderInfo,
            density = 0,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            onGetPinGridItem(
                PinItemRequestType.Widget(
                    appWidgetId = 0,
                    componentName = componentName,
                    packageName = appWidgetProviderInfo.provider.packageName,
                    serialNumber = serialNumber,
                    configure = appWidgetProviderInfo.configure?.flattenToString(),
                    minWidth = appWidgetProviderInfo.minWidth,
                    minHeight = appWidgetProviderInfo.minHeight,
                    resizeMode = appWidgetProviderInfo.resizeMode,
                    minResizeWidth = appWidgetProviderInfo.minResizeWidth,
                    minResizeHeight = appWidgetProviderInfo.minResizeHeight,
                    maxResizeWidth = appWidgetProviderInfo.maxResizeWidth,
                    maxResizeHeight = appWidgetProviderInfo.maxResizeHeight,
                    targetCellHeight = appWidgetProviderInfo.targetCellHeight,
                    targetCellWidth = appWidgetProviderInfo.targetCellWidth,
                    preview = preview,
                ),
            )
        } else {
            onGetPinGridItem(
                PinItemRequestType.Widget(
                    appWidgetId = 0,
                    componentName = componentName,
                    packageName = appWidgetProviderInfo.provider.packageName,
                    serialNumber = serialNumber,
                    configure = appWidgetProviderInfo.configure?.flattenToString(),
                    minWidth = appWidgetProviderInfo.minWidth,
                    minHeight = appWidgetProviderInfo.minHeight,
                    resizeMode = appWidgetProviderInfo.resizeMode,
                    minResizeWidth = appWidgetProviderInfo.minResizeWidth,
                    minResizeHeight = appWidgetProviderInfo.minResizeHeight,
                    maxResizeWidth = 0,
                    maxResizeHeight = 0,
                    targetCellHeight = 0,
                    targetCellWidth = 0,
                    preview = preview,
                ),
            )
        }
    }
}
