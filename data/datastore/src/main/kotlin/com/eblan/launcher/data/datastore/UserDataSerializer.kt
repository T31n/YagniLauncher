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
package com.eblan.launcher.data.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.eblan.launcher.data.datastore.proto.UserDataProto
import com.eblan.launcher.data.datastore.proto.aiicons.AiIconsSettingsProto
import com.eblan.launcher.data.datastore.proto.aiicons.AiImageApiFormatProto
import com.eblan.launcher.data.datastore.proto.aiorganizer.AiOrganizerSettingsProto
import com.eblan.launcher.data.datastore.proto.appdrawer.AppDrawerSettingsProto
import com.eblan.launcher.data.datastore.proto.appdrawer.AppDrawerSortByProto
import com.eblan.launcher.data.datastore.proto.appdrawer.AppDrawerSortOrderProto
import com.eblan.launcher.data.datastore.proto.appdrawer.AppDrawerTypeProto
import com.eblan.launcher.data.datastore.proto.appdrawer.SearchBarPositionProto
import com.eblan.launcher.data.datastore.proto.experimental.ExperimentalSettingsProto
import com.eblan.launcher.data.datastore.proto.folder.FolderPreviewStyleProto
import com.eblan.launcher.data.datastore.proto.folder.FolderSettingsProto
import com.eblan.launcher.data.datastore.proto.general.ColorSchemeContrastPresetProto
import com.eblan.launcher.data.datastore.proto.general.ColorSchemePaletteStyleProto
import com.eblan.launcher.data.datastore.proto.general.ColorSourceProto
import com.eblan.launcher.data.datastore.proto.general.GeneralSettingsProto
import com.eblan.launcher.data.datastore.proto.general.IconShapeProto
import com.eblan.launcher.data.datastore.proto.general.ThemeProto
import com.eblan.launcher.data.datastore.proto.gesture.GestureSettingsProto
import com.eblan.launcher.data.datastore.proto.home.GridItemSettingsProto
import com.eblan.launcher.data.datastore.proto.home.HomeSettingsProto
import com.eblan.launcher.data.datastore.proto.home.HorizontalAlignmentProto
import com.eblan.launcher.data.datastore.proto.home.LayoutTypeProto
import com.eblan.launcher.data.datastore.proto.home.PageIndicatorTypeProto
import com.eblan.launcher.data.datastore.proto.home.PagerTransitionEffectProto
import com.eblan.launcher.data.datastore.proto.home.ScreenOrientationProto
import com.eblan.launcher.data.datastore.proto.home.TextColorProto
import com.eblan.launcher.data.datastore.proto.home.VerticalArrangementProto
import com.eblan.launcher.data.datastore.proto.icons.IconSourceProto
import com.eblan.launcher.data.datastore.proto.icons.IconsSettingsProto
import com.eblan.launcher.data.datastore.proto.model.BackgroundColorProto
import com.eblan.launcher.data.datastore.proto.search.SearchSettingsProto
import com.eblan.launcher.data.datastore.proto.search.WebSearchProviderTypeProto
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.google.protobuf.InvalidProtocolBufferException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

internal class UserDataSerializer @Inject constructor() : Serializer<UserDataProto> {
    private val defaultGeneralSettingsProto = GeneralSettingsProto.newBuilder().apply {
        themeProto = ThemeProto.ThemeWallpaper
        systemBarsThemeProto = ThemeProto.ThemeWallpaper
        colorSourceProto = ColorSourceProto.ColorSourceNone
        customSeedColor = DEFAULT_CUSTOM_SEED_COLOR
        colorSchemePaletteStyleProto = ColorSchemePaletteStyleProto.ColorSchemePaletteStyleTonalSpot
        colorSchemeContrastPresetProto = ColorSchemeContrastPresetProto.ColorSchemeContrastPresetStandard
        amoledBlack = false
    }.build()

    private val defaultGridItemSettingsProto = GridItemSettingsProto.newBuilder().apply {
        iconSize = 50
        textColorProto = TextColorProto.TextColorSystem
        textSize = 10
        singleLineLabel = true
        horizontalAlignmentProto = HorizontalAlignmentProto.HorizontalAlignmentCenterHorizontally
        verticalArrangementProto = VerticalArrangementProto.VerticalArrangementTop
        customTextColor = DEFAULT_TRANSPARENT_COLOR
        backgroundColorProto = BackgroundColorProto.BackgroundColorSystem
        customBackgroundColor = DEFAULT_TRANSPARENT_COLOR
        padding = 0
        cornerRadius = 0
        layoutTypeProto = LayoutTypeProto.LayoutTypeTopIconBottomLabel
        iconPadding = 0
        textPadding = 0
        textBold = false
        textItalic = false
        textUnderline = false
        textLetterSpacing = 0f
        textLineHeight = 0
        textShadow = false
    }.build()

    private val defaultHomeSettingsProto = HomeSettingsProto.newBuilder().apply {
        columns = 5
        rows = 5
        pageCount = 2
        infiniteScroll = false
        dockColumns = 5
        dockRows = 1
        initialPage = 0
        wallpaperScroll = false
        gridItemSettingsProto = defaultGridItemSettingsProto
        screenOrientationProto = ScreenOrientationProto.ScreenOrientationSystem
        dockPageCount = 1
        dockInfiniteScroll = false
        addNewAppsToHomeScreen = true
        pageIndicatorTypeProto = PageIndicatorTypeProto.PageIndicatorTypeDots
        dockBackgroundColorProto = BackgroundColorProto.BackgroundColorSystem
        dockCustomBackgroundColor = DEFAULT_TRANSPARENT_COLOR
        dockPadding = 0
        dockTopStartCornerRadius = 0
        dockTopEndCornerRadius = 0
        dockBottomStartCornerRadius = 0
        dockBottomEndCornerRadius = 0
        addDockBottomPadding = true
        pagerTransitionEffectProto = PagerTransitionEffectProto.PagerTransitionEffectNone
        showStatusBar = true
        showNavigationBar = true
        dockGridItemSettingsProto = defaultGridItemSettingsProto
        enableDock = true
    }.build()

    private val defaultAppDrawerSettingsProto = AppDrawerSettingsProto.newBuilder().apply {
        appDrawerColumns = 5
        appDrawerRowsHeight = 100
        gridItemSettingsProto = defaultGridItemSettingsProto
        backgroundColorProto = BackgroundColorProto.BackgroundColorSystem
        customBackgroundColor = DEFAULT_TRANSPARENT_COLOR
        appDrawerTypeProto = AppDrawerTypeProto.Vertical
        horizontalAppDrawerColumns = 5
        horizontalAppDrawerRows = 5
        excludeTaggedApps = false
        showKeyboard = false
        fuzzySearch = false
        blurBehind = false
        searchBarPositionProto = SearchBarPositionProto.SearchBarPositionTop
        sortByProto = AppDrawerSortByProto.AppDrawerSortByName
        sortOrderProto = AppDrawerSortOrderProto.AppDrawerSortOrderAscending
        folderFirst = true
    }.build()

    private val defaultGestureSettingsProto = GestureSettingsProto.newBuilder().apply {
        doubleTapProto = EblanAction(
            eblanActionType = EblanActionType.None,
            serialNumber = 0L,
            componentName = "",
        ).toEblanActionProto()

        swipeUpProto = EblanAction(
            eblanActionType = EblanActionType.OpenAppDrawer,
            serialNumber = 0L,
            componentName = "",
        ).toEblanActionProto()

        swipeDownProto = EblanAction(
            eblanActionType = EblanActionType.None,
            serialNumber = 0L,
            componentName = "",
        ).toEblanActionProto()
    }.build()

    private val defaultExperimentalSettings = ExperimentalSettingsProto.newBuilder().apply {
        syncData = true
        firstLaunch = true
        lockMovement = false
        animations = true
        cleanCache = false
        showAiFeatures = false
    }.build()

    private val defaultFolderSettingsProto = FolderSettingsProto.newBuilder().apply {
        folderCellWidth = 64
        folderCellHeight = 96
        maxFolderColumns = 5
        maxFolderRows = 4
        folderCornerRadius = 5
        folderBackgroundColorProto = BackgroundColorProto.BackgroundColorSystem
        customFolderBackgroundColor = DEFAULT_TRANSPARENT_COLOR
        folderBorderColorProto = BackgroundColorProto.BackgroundColorSystem
        customFolderBorderColor = DEFAULT_TRANSPARENT_COLOR
        borderWidth = 0
        folderPreviewStyleProto = FolderPreviewStyleProto.FolderPreviewStyleGrid
        folderPreviewColumns = 2
        folderPreviewRows = 2
        folderPreviewItemCount = 3
    }.build()

    private val defaultSearchSettingsProto = SearchSettingsProto.newBuilder().apply {
        enableAppsAndShortcuts = true
        enableShortcuts = true
        maxAppResults = 10
        quickLaunchOnEnter = true
        enableWebSuggestions = false
        webSearchProviderTypeProto = WebSearchProviderTypeProto.WebSearchProviderTypeDuckDuckGo
        customWebSearchName = ""
        customWebSearchUrl = ""
        customWebSuggestionsUrl = ""
        maxWebSuggestionResults = 5
        webSuggestionTimeoutMillis = SearchSettings.DEFAULT_WEB_SUGGESTION_TIMEOUT_MILLIS
        enablePeople = false
        maxPeopleResults = 5
        enableFiles = false
        maxFileResults = 5
        enableAndroidSettings = true
        maxAndroidSettingsResults = 5
        enableRecentApps = true
        enableSearchHistory = true
        maxSearchHistoryItems = 5
    }.build()

    private val defaultAiOrganizerSettingsProto = AiOrganizerSettingsProto.newBuilder().apply {
        baseUrl = ""
        model = ""
        apiKey = ""
        customSystemPrompt = ""
    }.build()

    private val defaultAiIconsSettingsProto = AiIconsSettingsProto.newBuilder().apply {
        baseUrl = ""
        model = ""
        apiKey = ""
        apiFormatProto = AiImageApiFormatProto.AiImageApiFormatChatCompletions
    }.build()

    private val defaultIconsSettingsProto = IconsSettingsProto.newBuilder().apply {
        iconSourceProto = IconSourceProto.IconSourceDefault
        iconPackPackageName = ""
        aiIconsName = ""
        iconTint = false
        iconShapeProto = IconShapeProto.IconShapeNone
        aiIconsSettingsProto = defaultAiIconsSettingsProto
    }.build()

    override val defaultValue: UserDataProto = UserDataProto.newBuilder().apply {
        homeSettingsProto = defaultHomeSettingsProto
        appDrawerSettingsProto = defaultAppDrawerSettingsProto
        gestureSettingsProto = defaultGestureSettingsProto
        generalSettingsProto = defaultGeneralSettingsProto
        experimentalSettingsProto = defaultExperimentalSettings
        folderSettingsProto = defaultFolderSettingsProto
        searchSettingsProto = defaultSearchSettingsProto
        aiOrganizerSettingsProto = defaultAiOrganizerSettingsProto
        iconsSettingsProto = defaultIconsSettingsProto
    }.build()

    override suspend fun readFrom(input: InputStream): UserDataProto = try {
        defaultValue.toBuilder()
            .mergeFrom(UserDataProto.parseFrom(input))
            .build()
    } catch (exception: InvalidProtocolBufferException) {
        throw CorruptionException("Cannot read proto.", exception)
    }

    override suspend fun writeTo(t: UserDataProto, output: OutputStream) {
        t.writeTo(output)
    }

    private companion object {
        const val DEFAULT_CUSTOM_SEED_COLOR = 0xFF6750A4.toInt()
        const val DEFAULT_TRANSPARENT_COLOR = 0x00000000
    }
}
