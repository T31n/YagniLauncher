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

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() {
        val packageName = prepareTarget()

        rule.collect(
            packageName = packageName,
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()
            check(device.wait(Until.hasObject(By.res(HOME_PAGER_TAG)), DEFAULT_WAIT_TIMEOUT_MS)) {
                "Home pager ($HOME_PAGER_TAG) did not appear after startup"
            }
        }
    }

    @Test
    fun userJourneys() {
        val packageName = prepareTarget()

        rule.collect(
            packageName = packageName,
            includeInStartupProfile = false,
        ) {
            pressHome()
            startActivityAndWait()

            val homePager = checkNotNull(
                device.wait(Until.findObject(By.res(HOME_PAGER_TAG)), DEFAULT_WAIT_TIMEOUT_MS),
            ) {
                "Home pager ($HOME_PAGER_TAG) did not appear after startup"
            }

            // Stay clear of system edge-back gesture zones while paging home screens.
            homePager.setGestureMarginsPercentage(0.2f, 0f, 0.2f, 0f)
            homePager.fling(Direction.RIGHT)
            device.waitForIdle()
            homePager.fling(Direction.LEFT)
            device.waitForIdle()

            // Swipe up to open the app drawer and verify it actually mounted.
            val width = device.displayWidth
            val height = device.displayHeight
            device.swipe(
                width / 2,
                (height * 0.8f).toInt(),
                width / 2,
                (height * 0.2f).toInt(),
                20,
            )
            device.waitForIdle()
            check(device.wait(Until.hasObject(By.res(APP_DRAWER_TAG)), DEFAULT_WAIT_TIMEOUT_MS)) {
                "App drawer ($APP_DRAWER_TAG) did not open after swipe-up gesture"
            }

            val drawerList = checkNotNull(
                device.wait(
                    Until.findObject(By.res(APP_DRAWER_LIST_TAG)),
                    DEFAULT_WAIT_TIMEOUT_MS,
                ),
            ) {
                "App drawer list ($APP_DRAWER_LIST_TAG) did not appear"
            }
            drawerList.setGestureMarginsPercentage(0f, 0.2f, 0f, 0.2f)
            drawerList.fling(Direction.DOWN)
            device.waitForIdle()
            drawerList.scroll(Direction.UP, 0.8f)
            device.waitForIdle()
        }
    }
}
