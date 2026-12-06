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
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        val packageName = InstrumentationRegistry.getArguments().getString("targetAppId")
            ?: "com.eblan.launcher"
        val uiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            uiDevice.executeShellCommand("pm grant $packageName android.permission.POST_NOTIFICATIONS")
        }
        uiDevice.executeShellCommand("pm grant $packageName android.permission.CALL_PHONE")

        rule.collect(
            packageName = packageName,
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()

            val width = device.displayWidth
            val height = device.displayHeight

            // Swipe across home pages (staying clear of system edge back gesture zones)
            device.swipe(
                (width * 0.8f).toInt(),
                height / 2,
                (width * 0.2f).toInt(),
                height / 2,
                20,
            )
            device.waitForIdle()

            device.swipe(
                (width * 0.2f).toInt(),
                height / 2,
                (width * 0.8f).toInt(),
                height / 2,
                20,
            )
            device.waitForIdle()

            // Swipe up to open the app drawer
            device.swipe(
                width / 2,
                (height * 0.8f).toInt(),
                width / 2,
                (height * 0.2f).toInt(),
                20,
            )
            device.waitForIdle()

            // Scroll the app drawer down and back up
            device.swipe(
                width / 2,
                (height * 0.7f).toInt(),
                width / 2,
                (height * 0.3f).toInt(),
                20,
            )
            device.waitForIdle()

            device.swipe(
                width / 2,
                (height * 0.3f).toInt(),
                width / 2,
                (height * 0.7f).toInt(),
                20,
            )
            device.waitForIdle()
        }
    }
}
