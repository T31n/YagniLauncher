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
package com.eblan.launcher.platform.androidsettings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.SearchAndroidSettingItem
import com.eblan.launcher.domain.platform.AndroidSettingsSearchWrapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.reflect.Modifier
import java.util.Locale
import javax.inject.Inject

internal class DefaultAndroidSettingsSearchWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : AndroidSettingsSearchWrapper {
    private val cacheMutex = Mutex()

    @Volatile
    private var cachedSearchAndroidSettingItems: List<CachedSearchAndroidSettingItem>? = null

    override suspend fun getSearchAndroidSettingItems(
        query: String,
        maxAndroidSettingsResults: Int,
    ): List<SearchAndroidSettingItem> = withContext(ioDispatcher) {
        val normalizedQuery = normalizeForSearch(query)
        if (normalizedQuery.isEmpty() || maxAndroidSettingsResults <= 0) {
            return@withContext emptyList()
        }

        if (!isActive) {
            return@withContext emptyList()
        }

        val allItems = getOrBuildSearchAndroidSettingItems()
        if (!isActive || allItems.isEmpty()) {
            return@withContext emptyList()
        }

        val prefixMatches = mutableListOf<SearchAndroidSettingItem>()
        val containsMatches = mutableListOf<SearchAndroidSettingItem>()

        for ((searchAndroidSettingItem, normalizedTitle) in allItems) {
            if (!isActive) {
                return@withContext emptyList()
            }

            when {
                normalizedTitle.startsWith(prefix = normalizedQuery) -> {
                    prefixMatches += searchAndroidSettingItem
                }

                normalizedTitle.contains(other = normalizedQuery) -> {
                    containsMatches += searchAndroidSettingItem
                }
            }
        }

        (prefixMatches + containsMatches).take(maxAndroidSettingsResults)
    }

    private suspend fun getOrBuildSearchAndroidSettingItems(): List<CachedSearchAndroidSettingItem> {
        cachedSearchAndroidSettingItems?.let { cachedSearchAndroidSettingItems ->
            return cachedSearchAndroidSettingItems
        }

        return cacheMutex.withLock {
            if (!currentCoroutineContext().isActive) {
                return@withLock emptyList()
            }

            cachedSearchAndroidSettingItems?.let { cachedSearchAndroidSettingItems ->
                return@withLock cachedSearchAndroidSettingItems
            }

            val resolvedItems = buildSearchAndroidSettingItems()
                ?: return@withLock emptyList()

            if (!currentCoroutineContext().isActive) {
                return@withLock emptyList()
            }

            cachedSearchAndroidSettingItems = resolvedItems
            resolvedItems
        }
    }

    private suspend fun buildSearchAndroidSettingItems(): List<CachedSearchAndroidSettingItem>? = try {
        val packageManager = context.packageManager
        val itemsByAction = LinkedHashMap<String, SearchAndroidSettingItem>()
        val seenTitles = HashSet<String>()

        for (field in Settings::class.java.fields) {
            if (!currentCoroutineContext().isActive) {
                return null
            }

            if (!Modifier.isStatic(field.modifiers) ||
                field.type != String::class.java ||
                field.name !in ALLOWED_FIELD_NAMES
            ) {
                continue
            }

            val action = (field.get(null) as? String)?.trim().orEmpty()
            if (action.isEmpty() || action in itemsByAction) continue

            val intent = Intent(action)
            if (!isResolvableExportedActivity(packageManager = packageManager, intent = intent)) {
                continue
            }

            val title = formatSettingTitle(fieldName = field.name)
            if (title.isEmpty()) continue

            val normalizedTitle = title.lowercase(Locale.ROOT)
            if (!seenTitles.add(normalizedTitle)) continue

            itemsByAction[action] = SearchAndroidSettingItem(
                title = title,
                action = action,
                requiresPackageUri = false,
            )
        }

        if (!currentCoroutineContext().isActive) {
            return null
        }

        itemsByAction.values
            .sortedBy { currentItem ->
                currentItem.title.lowercase(Locale.ROOT)
            }
            .map { currentItem ->
                CachedSearchAndroidSettingItem(
                    searchAndroidSettingItem = currentItem,
                    normalizedTitle = normalizeForSearch(currentItem.title),
                )
            }
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        emptyList()
    } catch (_: IllegalAccessException) {
        emptyList()
    } catch (_: IllegalStateException) {
        emptyList()
    }

    private fun isResolvableExportedActivity(
        packageManager: PackageManager,
        intent: Intent,
    ): Boolean {
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.exported == true
    }

    private fun formatSettingTitle(fieldName: String): String {
        val withoutActionPrefix = fieldName.removePrefix("ACTION_")
        val stripped = withoutActionPrefix
            .removeSuffix("_SETTINGS")
            .ifEmpty { withoutActionPrefix }

        return stripped
            .split("_")
            .filter { token -> token.isNotEmpty() }
            .joinToString(separator = " ") { token ->
                TOKEN_OVERRIDES[token] ?: token.lowercase(Locale.ROOT)
                    .replaceFirstChar { firstChar -> firstChar.titlecase(Locale.ROOT) }
            }
    }

    private fun normalizeForSearch(text: String): String = text
        .lowercase(Locale.ROOT)
        .filter { currentChar -> currentChar.isLetterOrDigit() }

    private data class CachedSearchAndroidSettingItem(
        val searchAndroidSettingItem: SearchAndroidSettingItem,
        val normalizedTitle: String,
    )

    companion object {
        private val ALLOWED_FIELD_NAMES = setOf(
            "ACTION_ACCESSIBILITY_SETTINGS",
            "ACTION_ADD_ACCOUNT",
            "ACTION_ADVANCED_MEMORY_PROTECTION_SETTINGS",
            "ACTION_AIRPLANE_MODE_SETTINGS",
            "ACTION_ALL_APPS_NOTIFICATION_SETTINGS",
            "ACTION_APN_SETTINGS",
            "ACTION_APPLICATION_DEVELOPMENT_SETTINGS",
            "ACTION_APPLICATION_SETTINGS",
            "ACTION_APP_SEARCH_SETTINGS",
            "ACTION_AUTO_ROTATE_SETTINGS",
            "ACTION_BATTERY_SAVER_SETTINGS",
            "ACTION_BLUETOOTH_SETTINGS",
            "ACTION_CAPTIONING_SETTINGS",
            "ACTION_CAST_SETTINGS",
            "ACTION_DATA_ROAMING_SETTINGS",
            "ACTION_DATA_USAGE_SETTINGS",
            "ACTION_DATE_SETTINGS",
            "ACTION_DEVICE_INFO_SETTINGS",
            "ACTION_DISPLAY_SETTINGS",
            "ACTION_DREAM_SETTINGS",
            "ACTION_FIRST_DAY_OF_WEEK_SETTINGS",
            "ACTION_HARD_KEYBOARD_SETTINGS",
            "ACTION_HOME_SETTINGS",
            "ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
            "ACTION_INPUT_METHOD_SETTINGS",
            "ACTION_INPUT_METHOD_SUBTYPE_SETTINGS",
            "ACTION_INTERNAL_STORAGE_SETTINGS",
            "ACTION_LOCALE_SETTINGS",
            "ACTION_LOCATION_SOURCE_SETTINGS",
            "ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS",
            "ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION",
            "ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS",
            "ACTION_MANAGE_APPLICATIONS_SETTINGS",
            "ACTION_MANAGE_DEFAULT_APPS_SETTINGS",
            "ACTION_MANAGE_OVERLAY_PERMISSION",
            "ACTION_MANAGE_UNKNOWN_APP_SOURCES",
            "ACTION_MANAGE_WRITE_SETTINGS",
            "ACTION_MEASUREMENT_SYSTEM_SETTINGS",
            "ACTION_MEMORY_CARD_SETTINGS",
            "ACTION_NETWORK_OPERATOR_SETTINGS",
            "ACTION_NFC_PAYMENT_SETTINGS",
            "ACTION_NFC_SETTINGS",
            "ACTION_NIGHT_DISPLAY_SETTINGS",
            "ACTION_NOTIFICATION_ASSISTANT_SETTINGS",
            "ACTION_NOTIFICATION_LISTENER_SETTINGS",
            "ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS",
            "ACTION_PRINT_SETTINGS",
            "ACTION_PRIVACY_SETTINGS",
            "ACTION_QUICK_ACCESS_WALLET_SETTINGS",
            "ACTION_QUICK_LAUNCH_SETTINGS",
            "ACTION_REGIONAL_PREFERENCES_SETTINGS",
            "ACTION_REGION_SETTINGS",
            "ACTION_SEARCH_SETTINGS",
            "ACTION_SECURITY_SETTINGS",
            "ACTION_SETTINGS",
            "ACTION_SHOW_REGULATORY_INFO",
            "ACTION_SOUND_SETTINGS",
            "ACTION_SUPERVISION_SETTINGS",
            "ACTION_SYNC_SETTINGS",
            "ACTION_SYSTEM_UPDATE_SETTINGS",
            "ACTION_TEMPERATURE_UNIT_SETTINGS",
            "ACTION_USAGE_ACCESS_SETTINGS",
            "ACTION_USER_DICTIONARY_SETTINGS",
            "ACTION_VOICE_INPUT_SETTINGS",
            "ACTION_VPN_SETTINGS",
            "ACTION_VR_LISTENER_SETTINGS",
            "ACTION_WEBVIEW_SETTINGS",
            "ACTION_WIFI_IP_SETTINGS",
            "ACTION_WIFI_SETTINGS",
            "ACTION_WIRELESS_SETTINGS",
            "ACTION_ZEN_MODE_PRIORITY_SETTINGS",
        )

        private val TOKEN_OVERRIDES = mapOf(
            "WIFI" to "Wi-Fi",
            "VPN" to "VPN",
            "NFC" to "NFC",
            "USB" to "USB",
            "APN" to "APN",
            "VR" to "VR",
            "TTS" to "TTS",
            "IME" to "IME",
            "DNS" to "DNS",
            "IP" to "IP",
            "SIM" to "SIM",
            "UWB" to "UWB",
            "HDR" to "HDR",
        )
    }
}
