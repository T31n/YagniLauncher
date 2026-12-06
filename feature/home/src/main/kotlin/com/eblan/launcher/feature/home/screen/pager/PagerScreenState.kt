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
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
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
import com.eblan.launcher.feature.home.util.calculatePage
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.platform.launcherapps.AndroidLauncherAppsWrapper
import com.eblan.launcher.platform.launcherapps.PinItemRequestWrapper
import com.eblan.launcher.platform.statusbarmanager.AndroidStatusBarManagerWrapper
import com.eblan.launcher.platform.usermanager.AndroidUserManagerWrapper
import com.eblan.launcher.platform.wallpapermanager.AndroidWallpaperManagerWrapper
import com.eblan.launcher.platform.widgetmanager.AndroidAppWidgetManagerWrapper
import com.eblan.launcher.ui.local.LocalAppWidgetManager
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalPinItemRequest
import com.eblan.launcher.ui.local.LocalStatusBarManager
import com.eblan.launcher.ui.local.LocalUserManager
import com.eblan.launcher.ui.local.LocalWallpaperManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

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

    private var overlayCaptureJob: Job? = null

    private var onOverlayCaptureRollback: (() -> Unit)? = null

    var associate by mutableStateOf<Associate?>(null)
        private set

    val swipeUpY = Animatable(screenHeight.toFloat())

    val swipeDownY = Animatable(screenHeight.toFloat())

    val target = object : DragAndDropTarget {
        override fun onStarted(event: DragAndDropEvent) {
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
            drag = Drag.End

            val pinItemRequest = pinItemRequestWrapper.getPinItemRequest()

            if (pinItemRequest != null) {
                onResetPinGridItem()

                pinItemRequestWrapper.updatePinItemRequest(null)
            }
        }

        override fun onMoved(event: DragAndDropEvent) {
            val offset = with(event.toAndroidDragEvent()) {
                IntOffset(x = x.roundToInt(), y = y.roundToInt())
            }

            drag = Drag.Dragging

            dragIntOffset = offset
        }

        override fun onDrop(event: DragAndDropEvent): Boolean = true
    }

    private val idleSwipeY = Animatable(screenHeight.toFloat())

    val applicationScreenSwipeY by derivedStateOf {
        if (swipeUpY.value < screenHeight.toFloat() && gestureSettings.swipeUp.eblanActionType == EblanActionType.OpenAppDrawer) {
            swipeUpY
        } else if (swipeDownY.value < screenHeight.toFloat() && gestureSettings.swipeDown.eblanActionType == EblanActionType.OpenAppDrawer) {
            swipeDownY
        } else {
            idleSwipeY
        }
    }

    val isApplicationScreenVisible by derivedStateOf {
        applicationScreenSwipeY.value < screenHeight.toFloat()
    }

    val applicationScreenAlpha by derivedStateOf {
        ((screenHeight - applicationScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val pagerScreenAlpha by derivedStateOf {
        val threshold = screenHeight / 2

        ((applicationScreenSwipeY.value - threshold) / threshold).coerceIn(0f, 1f)
    }

    val widgetScreenSwipeY = Animatable(screenHeight.toFloat())

    val widgetScreenAlpha by derivedStateOf {
        ((screenHeight - widgetScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val shortcutConfigScreenSwipeY = Animatable(screenHeight.toFloat())

    val shortcutConfigScreenAlpha by derivedStateOf {
        ((screenHeight - shortcutConfigScreenSwipeY.value) / (screenHeight / 2)).coerceIn(0f, 1f)
    }

    val appWidgetScreenSwipeY = Animatable(screenHeight.toFloat())

    var isCloseGridItemMenu by mutableStateOf(false)
        private set

    var isCloseFolderGridItemMenu by mutableStateOf(false)
        private set

    var showApplicationScreen by mutableStateOf(false)
        private set

    var showSearchScreen by mutableStateOf(false)
        private set

    var showWidgetScreen by mutableStateOf(false)
        private set

    var showShortcutConfigScreen by mutableStateOf(false)
        private set

    var lastAppWidgetId by mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID)
        private set

    val isAvailableSystemNavigation by derivedStateOf {
        applicationScreenSwipeY.value == screenHeight.toFloat() &&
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
        if (pinGridItem == null) return

        val pinItemRequest = pinItemRequestWrapper.getPinItemRequest() ?: return

        if (isApplicationScreenVisible) {
            applicationScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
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
        drag = Drag.Start

        dragIntOffset = offset.round()

        accumulatedDragOffset = Offset.Zero
    }

    fun drag(dragAmount: Offset) {
        accumulatedDragOffset += dragAmount

        if (accumulatedDragOffset.getDistance() >= touchSlop) {
            drag = Drag.Dragging

            if (showGridItemMenu && !isDragging) {
                dragGridItem()
            }
        }

        dragIntOffset += dragAmount.round()

        overlayIntOffset = overlayIntOffset?.plus(dragAmount.round())
    }

    fun resetOverlay() {
        cancelOverlayCapture()

        overlayImageBitmap = null

        sharedElementKey = null

        overlayIntOffset = null

        overlayIntSize = null

        drag = Drag.None
    }

    private fun cancelOverlayCapture() {
        overlayCaptureJob?.cancel()

        overlayCaptureJob = null

        onOverlayCaptureRollback = null
    }

    private fun launchOverlayCapture(
        imageBitmap: suspend () -> ImageBitmap,
        onCaptureFailed: () -> Unit,
        onImageBitmapCaptured: (ImageBitmap) -> Unit,
    ) {
        onOverlayCaptureRollback = onCaptureFailed

        val captureJob = scope.launch(start = CoroutineStart.LAZY) {
            val currentJob = currentCoroutineContext()[Job]

            try {
                val capturedImageBitmap = imageBitmap()

                if (!currentCoroutineContext().isActive) {
                    return@launch
                }

                onOverlayCaptureRollback = null

                onImageBitmapCaptured(capturedImageBitmap)
            } catch (_: Exception) {
                if (currentCoroutineContext().isActive) {
                    resetOverlay()

                    onCaptureFailed()
                }
            } finally {
                if (overlayCaptureJob === currentJob) {
                    overlayCaptureJob = null

                    onOverlayCaptureRollback = null
                }
            }
        }

        overlayCaptureJob = captureJob

        captureJob.start()
    }

    fun dismissGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedGridItem = null

        showGridItemMenu = false

        isCloseGridItemMenu = false
    }

    fun dismissFolderGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedGridItem = null

        showFolderGridItemMenu = false

        isCloseFolderGridItemMenu = false
    }

    fun dismissFolderEblanApplicationMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedFolderEblanApplicationInfo = null

        showFolderEblanApplicationInfoMenu = false

        isCloseFolderEblanApplicationInfoMenu = false
    }

    fun dismissFolderEblanApplicationInfoGridItemMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedFolderEblanApplicationInfoGridItem = null

        showFolderEblanApplicationInfoGridItemMenu = false

        isCloseFolderEblanApplicationInfoGridItemMenu = false
    }

    fun dismissEblanApplicationInfoMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedEblanApplicationInfo = null

        showEblanApplicationInfoMenu = false

        isCloseEblanApplicationInfoMenu = false
    }

    fun dismissPrivateEblanApplicationInfoMenu() {
        menuIntOffset = null

        menuIntSize = null

        selectedEblanApplicationInfo = null

        showPrivateEblanApplicationInfoMenu = false

        isClosePrivateEblanApplicationInfoMenu = false
    }

    fun updateIsDragging(value: Boolean) {
        isDragging = value
    }

    fun updateDrag(value: Drag) {
        drag = value

        if (value == Drag.Cancel && overlayCaptureJob != null) {
            val rollback = onOverlayCaptureRollback

            cancelOverlayCapture()

            overlayImageBitmap = null

            sharedElementKey = null

            overlayIntOffset = null

            overlayIntSize = null

            rollback?.invoke()
        }
    }

    fun updateSharedElementKey(value: SharedElementKey?) {
        sharedElementKey = value
    }

    fun verticalDragStart() {
        showApplicationScreen =
            gestureSettings.swipeUp.eblanActionType == EblanActionType.OpenAppDrawer || gestureSettings.swipeDown.eblanActionType == EblanActionType.OpenAppDrawer
    }

    fun verticalDrag(dragAmount: Float) {
        scope.launch {
            swipeUpY.snapTo(swipeUpY.value + dragAmount)

            swipeDownY.snapTo(swipeDownY.value - dragAmount)
        }
    }

    fun verticalDragEnd() {
        val swipeThreshold = 100f
        val isSwipeUpActive = swipeUpY.value < screenHeight.toFloat()
        val isSwipeDownActive = swipeDownY.value < screenHeight.toFloat()

        suspend fun animateSwipeY(
            eblanAction: EblanAction,
            swipeY: Animatable<Float, AnimationVector1D>,
            isActiveSwipeOwner: Boolean,
        ) {
            val targetValue =
                if (eblanAction.eblanActionType == EblanActionType.OpenAppDrawer && swipeY.value < screenHeight - swipeThreshold) {
                    0f
                } else {
                    screenHeight.toFloat()
                }

            swipeY.animateTo(
                targetValue = targetValue,
                animationSpec = if (isActiveSwipeOwner) {
                    spring()
                } else {
                    tween(easing = FastOutSlowInEasing)
                },
            )
        }

        if (swipeUpY.value < screenHeight - swipeThreshold) {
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

        if (swipeDownY.value < screenHeight - swipeThreshold) {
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

        scope.launch {
            animateSwipeY(
                eblanAction = gestureSettings.swipeUp,
                swipeY = swipeUpY,
                isActiveSwipeOwner = isSwipeUpActive,
            )

            animateSwipeY(
                eblanAction = gestureSettings.swipeDown,
                swipeY = swipeDownY,
                isActiveSwipeOwner = isSwipeDownActive,
            )

            if (applicationScreenSwipeY.value == screenHeight.toFloat()) {
                showApplicationScreen = false
            }
        }
    }

    fun verticalDragCancel() {
        scope.launch {
            coroutineScope {
                launch { swipeUpY.animateTo(screenHeight.toFloat()) }

                launch { swipeDownY.animateTo(screenHeight.toFloat()) }
            }

            if (applicationScreenSwipeY.value == screenHeight.toFloat()) {
                showApplicationScreen = false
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
    }

    fun openApplicationScreen() {
        scope.launch {
            showApplicationScreen = true

            applicationScreenSwipeY.animateTo(
                targetValue = 0f,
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
            )

            showApplicationScreen = false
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
            showWidgetScreen = true

            widgetScreenSwipeY.animateTo(
                targetValue = 0f,
            )
        }
    }

    fun dismissWidgetScreen() {
        scope.launch {
            widgetScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
            )

            showWidgetScreen = false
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
            showShortcutConfigScreen = true

            shortcutConfigScreenSwipeY.animateTo(
                targetValue = 0f,
            )
        }
    }

    fun dismissShortcutConfigScreen() {
        scope.launch {
            shortcutConfigScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
            )

            showShortcutConfigScreen = false
        }
    }

    fun dismissAppWidgetScreen() {
        scope.launch {
            appWidgetScreenSwipeY.animateTo(
                targetValue = screenHeight.toFloat(),
            )

            eblanApplicationInfoGroup = null
        }
    }

    fun openAppWidgetScreen(value: EblanApplicationInfoGroup) {
        scope.launch {
            eblanApplicationInfoGroup = value

            appWidgetScreenSwipeY.animateTo(
                targetValue = 0f,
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

    fun handleOnDragEndApplicationScreen() {
        scope.launch {
            if (applicationScreenSwipeY.value > 200f) {
                applicationScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                )

                showApplicationScreen = false
            } else {
                applicationScreenSwipeY.animateTo(
                    targetValue = 0f,
                )
            }
        }
    }

    fun handleOnDragEndWidgetScreen() {
        scope.launch {
            if (widgetScreenSwipeY.value > 200f) {
                widgetScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                )

                showWidgetScreen = false
            } else {
                widgetScreenSwipeY.animateTo(
                    targetValue = 0f,
                )
            }
        }
    }

    fun handleOnDragEndShortcutConfigScreen() {
        scope.launch {
            if (shortcutConfigScreenSwipeY.value > 200f) {
                shortcutConfigScreenSwipeY.animateTo(
                    targetValue = screenHeight.toFloat(),
                )

                showShortcutConfigScreen = false
            } else {
                shortcutConfigScreenSwipeY.animateTo(
                    targetValue = 0f,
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
            center: Int = Int.MAX_VALUE / 2,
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
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        isCloseGridItemMenu = true

        onUpdateIsVisibleOverlay(true)
    }

    fun dragShortcutInfoFromApplicationMenu(
        // Drag information
        gridItem: GridItem,
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        isCloseEblanApplicationInfoMenu = true

        dismissApplicationScreen()

        onUpdateIsVisibleOverlay(true)
    }

    fun dragShortcutInfoFromFolderGridItemMenu(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap,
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
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        isCloseFolderGridItemMenu = true

        onResetFolderGridItemEntries()

        onUpdateIsVisibleOverlay(true)
    }

    fun dragShortcutInfoFromFolderApplicationGridItemMenu(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap,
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
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        isCloseFolderEblanApplicationInfoGridItemMenu = true

        onResetFolderEblanApplicationInfoEntries()

        dismissApplicationScreen()

        onUpdateIsVisibleOverlay(true)
    }

    fun dragAppWidget(
        // Widget details
        gridItem: GridItem,
        imageBitmap: ImageBitmap,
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
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        eblanApplicationInfoGroup = null

        onResetFolderGridItemEntries()

        onResetFolderEblanApplicationInfoEntries()

        closeSearchScreen()

        if (showApplicationScreen) {
            showApplicationScreen = false
        }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            swipeUpY.snapTo(screenHeight.toFloat())
            swipeDownY.snapTo(screenHeight.toFloat())
            appWidgetScreenSwipeY.snapTo(screenHeight.toFloat())
        }

        onUpdateIsVisibleOverlay(true)
    }

    fun longPressGridItem(
        // Grid item details
        gridItem: GridItem,
        imageBitmap: suspend () -> ImageBitmap,
        newSharedElementKey: SharedElementKey,
        // Grid item position and size
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onResetGrid: () -> Unit,
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        cancelOverlayCapture()

        onUpdateGridItemSource(GridItemSource.Existing)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = null

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        launchOverlayCapture(
            imageBitmap = imageBitmap,
            onCaptureFailed = onResetGrid,
        ) { capturedImageBitmap ->
            when (drag) {
                Drag.Cancel -> {
                    resetOverlay()

                    onResetGrid()
                }

                Drag.End -> {
                    val wasDragging = isDragging

                    resetOverlay()

                    isDragging = false

                    onResetGrid()

                    if (!wasDragging) {
                        menuIntOffset = intOffset

                        menuIntSize = intSize

                        selectedGridItem = gridItem

                        showGridItemMenu = true
                    }
                }

                else -> {
                    overlayImageBitmap = capturedImageBitmap

                    menuIntOffset = intOffset

                    menuIntSize = intSize

                    selectedGridItem = gridItem

                    showGridItemMenu = true

                    if (drag == Drag.Dragging) {
                        dragGridItem()
                    }

                    onUpdateIsVisibleOverlay(true)
                }
            }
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
        isDragging = true

        isCloseGridItemMenu = true
    }

    fun longPressFolderGridItem(
        // Item details
        gridItem: GridItem,
        imageBitmap: suspend () -> ImageBitmap,
        // Position and size
        intOffset: IntOffset,
        intSize: IntSize,
        // Shared element
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onResetGrid: () -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        cancelOverlayCapture()

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = true,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = null

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        launchOverlayCapture(
            imageBitmap = imageBitmap,
            onCaptureFailed = onResetGrid,
        ) { capturedImageBitmap ->
            when (drag) {
                Drag.Cancel -> {
                    resetOverlay()

                    onResetGrid()
                }

                Drag.End -> {
                    val wasDragging = isDragging

                    resetOverlay()

                    isDragging = false

                    onResetGrid()

                    if (!wasDragging) {
                        menuIntOffset = intOffset

                        menuIntSize = intSize

                        selectedGridItem = gridItem

                        showFolderGridItemMenu = true
                    }
                }

                else -> {
                    overlayImageBitmap = capturedImageBitmap

                    menuIntOffset = intOffset

                    menuIntSize = intSize

                    selectedGridItem = gridItem

                    showFolderGridItemMenu = true

                    if (drag == Drag.Dragging) {
                        dragFolderGridItem()
                    }

                    onUpdateIsVisibleOverlay(true)
                }
            }
        }
    }

    fun dragFolderGridItem() {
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
        sharedElementKey = newSharedElementKey

        onMoveFolderGridItemOutsideFolder(gridItem)
    }

    fun dragWidget(
        // Drag details
        gridItem: GridItem,
        newSharedElementKey: SharedElementKey,
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        dismissWidgetScreen()

        onUpdateIsVisibleOverlay(true)
    }

    fun dragShortcutConfig(
        // Drag item details
        gridItem: GridItem,
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    ) {
        onUpdateGridItemSource(GridItemSource.New)

        onUpdateMoveGridItemResult(
            MoveGridItemResult(
                isSuccess = false,
                movingGridItem = gridItem,
                conflictingGridItem = null,
            ),
        )

        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        isDragging = true

        dismissShortcutConfigScreen()

        onUpdateIsVisibleOverlay(true)
    }

    fun longPressEblanApplicationInfo(
        // Application Info
        eblanApplicationInfo: EblanApplicationInfo,
        // Layout Bounds
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        newSharedElementKey: SharedElementKey,
        // Callbacks
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ) {
        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        menuIntOffset = intOffset

        menuIntSize = intSize

        selectedEblanApplicationInfo = eblanApplicationInfo

        showEblanApplicationInfoMenu = true

        onUpdateIsVisibleOverlay(true)
    }

    fun dragEblanApplicationInfo(
        gridItem: GridItem,
        onUpdateGridItemSource: (GridItemSource) -> Unit,
        onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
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
        imageBitmap: ImageBitmap,
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ) {
        overlayImageBitmap = imageBitmap

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        menuIntOffset = intOffset

        menuIntSize = intSize

        selectedFolderEblanApplicationInfo = folderEblanApplicationInfo

        showFolderEblanApplicationInfoMenu = true

        onUpdateIsVisibleOverlay(true)
    }

    fun longPressFolderEblanApplicationInfoGridItem(
        // Item
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        // Visuals
        newSharedElementKey: SharedElementKey,
        imageBitmap: suspend () -> ImageBitmap,
        // Layout
        intOffset: IntOffset,
        intSize: IntSize,
        // Callbacks
        onResetGrid: () -> Unit,
        onUpdateMoveFolderEblanApplicationInfoGridItemResult: (MoveFolderEblanApplicationInfoGridItemResult) -> Unit,
        onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    ) {
        cancelOverlayCapture()

        onUpdateMoveFolderEblanApplicationInfoGridItemResult(
            MoveFolderEblanApplicationInfoGridItemResult(
                isSuccess = true,
                folderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem,
            ),
        )

        overlayImageBitmap = null

        overlayIntOffset = intOffset

        overlayIntSize = intSize

        sharedElementKey = newSharedElementKey

        launchOverlayCapture(
            imageBitmap = imageBitmap,
            onCaptureFailed = onResetGrid,
        ) { capturedImageBitmap ->
            when (drag) {
                Drag.Cancel -> {
                    resetOverlay()

                    onResetGrid()
                }

                Drag.End -> {
                    val wasDragging = isDragging

                    resetOverlay()

                    isDragging = false

                    onResetGrid()

                    if (!wasDragging) {
                        menuIntOffset = intOffset

                        menuIntSize = intSize

                        selectedFolderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem

                        showFolderEblanApplicationInfoGridItemMenu = true
                    }
                }

                else -> {
                    overlayImageBitmap = capturedImageBitmap

                    menuIntOffset = intOffset

                    menuIntSize = intSize

                    selectedFolderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem

                    showFolderEblanApplicationInfoGridItemMenu = true

                    if (drag == Drag.Dragging) {
                        dragFolderEblanApplicationInfoGridItem()
                    }

                    onUpdateIsVisibleOverlay(true)
                }
            }
        }
    }

    fun dragFolderEblanApplicationInfoGridItem() {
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
        isDragging = true

        dismissApplicationScreen()

        onMoveFolderEblanApplicationInfoGridItemOutsideFolder(
            folderId,
            isFolder,
            movingGridItem,
        )
    }
}

@Composable
internal fun rememberPagerScreenState(
    // Settings
    gestureSettings: GestureSettings,
    wallpaperScroll: Boolean,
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

    return remember(
        screenHeight,
        gestureSettings,
        wallpaperScroll,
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
        )
    }
}
