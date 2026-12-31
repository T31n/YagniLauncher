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
package com.eblan.launcher.ui.local

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import com.eblan.launcher.platform.accessibilitymanager.AndroidAccessibilityManagerWrapper
import com.eblan.launcher.platform.colorscheme.MaterialColorSchemeResolver
import com.eblan.launcher.platform.customfont.AndroidCustomFontWrapper
import com.eblan.launcher.platform.iconpackmanager.AndroidIconPackManager
import com.eblan.launcher.platform.imageserializer.AndroidImageSerializer
import com.eblan.launcher.platform.launcherapps.AndroidLauncherAppsWrapper
import com.eblan.launcher.platform.launcherapps.PinItemRequestWrapper
import com.eblan.launcher.platform.locale.LocaleWrapper
import com.eblan.launcher.platform.packagemanager.AndroidPackageManagerWrapper
import com.eblan.launcher.platform.rolemanager.AndroidRoleManagerWrapper
import com.eblan.launcher.platform.settings.AndroidSettingsWrapper
import com.eblan.launcher.platform.statusbarmanager.AndroidStatusBarManagerWrapper
import com.eblan.launcher.platform.usermanager.AndroidUserManagerWrapper
import com.eblan.launcher.platform.wallpapermanager.AndroidWallpaperManagerWrapper
import com.eblan.launcher.platform.widgetmanager.AndroidAppWidgetHostWrapper
import com.eblan.launcher.platform.widgetmanager.AndroidAppWidgetManagerWrapper

val LocalAppWidgetHost = staticCompositionLocalOf<AndroidAppWidgetHostWrapper> {
    error("No AppWidgetHost provided")
}

val LocalAppWidgetManager = staticCompositionLocalOf<AndroidAppWidgetManagerWrapper> {
    error("No AppWidgetManager provided")
}

val LocalLauncherApps = staticCompositionLocalOf<AndroidLauncherAppsWrapper> {
    error("No LauncherAppsWrapper provided")
}

val LocalPinItemRequest = staticCompositionLocalOf<PinItemRequestWrapper> {
    error("No PinItemRequest provided")
}

val LocalWallpaperManager = staticCompositionLocalOf<AndroidWallpaperManagerWrapper> {
    error("No AndroidWallpaperManagerWrapper provided")
}

val LocalPackageManager = staticCompositionLocalOf<AndroidPackageManagerWrapper> {
    error("No AndroidPackageManager provided")
}

val LocalRoleManager = staticCompositionLocalOf<AndroidRoleManagerWrapper> {
    error("No AndroidRoleManagerWrapper provided")
}

val LocalImageSerializer = staticCompositionLocalOf<AndroidImageSerializer> {
    error("No ImageSerializer provided")
}

val LocalMaterialColorSchemeResolver = staticCompositionLocalOf<MaterialColorSchemeResolver> {
    error("No MaterialColorSchemeResolver provided")
}

val LocalUserManager = staticCompositionLocalOf<AndroidUserManagerWrapper> {
    error("No UserManagerWrapper provided")
}

val LocalSettings = staticCompositionLocalOf<AndroidSettingsWrapper> {
    error("No AndroidSettingsWrapper provided")
}

val LocalIconPackManager = staticCompositionLocalOf<AndroidIconPackManager> {
    error("No AndroidIconPackManager provided")
}

val LocalAccessibilityManager = staticCompositionLocalOf<AndroidAccessibilityManagerWrapper> {
    error("No AndroidAccessibilityManagerWrapper provided")
}

val LocalStatusBarManager = staticCompositionLocalOf<AndroidStatusBarManagerWrapper> {
    error("No AndroidStatusBarManagerWrapper provided")
}

val LocalLocaleWrapper = staticCompositionLocalOf<LocaleWrapper> {
    error("No LocaleWrapper provided")
}

val LocalAndroidCustomFontWrapper = staticCompositionLocalOf<AndroidCustomFontWrapper> {
    error("No AndroidCustomFontWrapper provided")
}

val LocalCustomFontFamily = staticCompositionLocalOf<FontFamily?> {
    null
}
