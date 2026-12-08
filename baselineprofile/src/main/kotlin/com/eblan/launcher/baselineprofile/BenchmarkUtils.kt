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
package com.eblan.launcher.baselineprofile

import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice

internal const val HOME_PAGER_TAG = "home_pager"
internal const val APP_DRAWER_TAG = "app_drawer"
internal const val APP_DRAWER_LIST_TAG = "app_drawer_list"
internal const val DEFAULT_WAIT_TIMEOUT_MS = 5_000L

internal fun prepareTarget(): String {
    val packageName = InstrumentationRegistry.getArguments().getString("targetAppId")
        ?: "com.eblan.launcher"
    val uiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        uiDevice.executeShellCommand("pm grant $packageName android.permission.POST_NOTIFICATIONS")
    }
    uiDevice.executeShellCommand("pm grant $packageName android.permission.CALL_PHONE")
    val resolvedHome = uiDevice.executeShellCommand(
        "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME",
    ).lineSequence()
        .map { it.trim() }
        .lastOrNull { it.isNotEmpty() }
        .orEmpty()
    check(!resolvedHome.startsWith("$packageName/")) {
        "Set a different default launcher before running benchmarks or baseline profiles (current: $resolvedHome)"
    }
    return packageName
}
