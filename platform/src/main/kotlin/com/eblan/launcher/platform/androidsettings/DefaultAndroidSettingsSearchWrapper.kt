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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.lang.reflect.Modifier
import java.util.Locale
import javax.inject.Inject

internal class DefaultAndroidSettingsSearchWrapper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : AndroidSettingsSearchWrapper {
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

        val allItems = getOrBuildSearchAndroidSettingItems()
        if (allItems.isEmpty()) {
            return@withContext emptyList()
        }

        val prefixMatches = mutableListOf<SearchAndroidSettingItem>()
        val containsMatches = mutableListOf<SearchAndroidSettingItem>()

        for ((searchAndroidSettingItem, normalizedTitle) in allItems) {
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

    private fun getOrBuildSearchAndroidSettingItems(): List<CachedSearchAndroidSettingItem> {
        cachedSearchAndroidSettingItems?.let { existingItems ->
            return existingItems
        }

        return synchronized(this) {
            cachedSearchAndroidSettingItems?.let { existingItems ->
                return@synchronized existingItems
            }

            val resolvedItems = buildSearchAndroidSettingItems()
            cachedSearchAndroidSettingItems = resolvedItems
            resolvedItems
        }
    }

    private fun buildSearchAndroidSettingItems(): List<CachedSearchAndroidSettingItem> = try {
        val packageManager = context.packageManager
        val itemsByAction = LinkedHashMap<String, SearchAndroidSettingItem>()
        val seenTitles = HashSet<String>()

        Settings::class.java.fields
            .asSequence()
            .filter { field ->
                Modifier.isStatic(field.modifiers) &&
                    field.type == String::class.java &&
                    field.name.startsWith("ACTION_") &&
                    field.name !in EXCLUDED_FIELD_NAMES &&
                    EXCLUDED_NAME_TOKENS.none { excludedToken ->
                        field.name.contains(excludedToken)
                    }
            }
            .forEach { field ->
                val action = (field.get(null) as? String)?.trim().orEmpty()
                if (action.isEmpty() || action in itemsByAction) return@forEach

                val intent = Intent(action)
                if (!isResolvableExportedActivity(packageManager = packageManager, intent = intent)) {
                    return@forEach
                }

                val title = formatSettingTitle(fieldName = field.name)
                if (title.isEmpty()) return@forEach

                val normalizedTitle = title.lowercase(Locale.ROOT)
                if (!seenTitles.add(normalizedTitle)) return@forEach

                itemsByAction[action] = SearchAndroidSettingItem(
                    title = title,
                    action = action,
                    requiresPackageUri = false,
                )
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
    } catch (cancellationException: CancellationException) {
        throw cancellationException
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
        private val EXCLUDED_FIELD_NAMES = setOf(
            "ACTION_APP_NOTIFICATION_SETTINGS",
            "ACTION_APP_LOCALE_SETTINGS",
            "ACTION_APP_OPEN_BY_DEFAULT_SETTINGS",
            "ACTION_APP_USAGE_SETTINGS",
        )

        private val EXCLUDED_NAME_TOKENS = listOf(
            "REQUEST",
            "PERMISSION",
            "DETAIL",
            "REMOTE",
            "CHANNEL",
            "BUBBLE",
            "PROCESS",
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
