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
package com.eblan.launcher.domain.model.userdata

import com.eblan.launcher.domain.model.aiicons.ActiveIconSource

data class IconsSettings(
    val iconSource: IconSource = IconSource.Default,
    val iconPackPackageName: String = "",
    val aiIconsName: String = "",
    val iconTint: Boolean = false,
    val iconShape: IconShape = IconShape.None,
    val aiIconsSettings: AiIconsSettings = AiIconsSettings(),
) {
    val activeIconSource: ActiveIconSource
        get() = when (iconSource) {
            IconSource.Default -> ActiveIconSource.Default

            IconSource.IconPack -> if (iconPackPackageName.isNotEmpty()) {
                ActiveIconSource.IconPack(iconPackPackageName)
            } else {
                ActiveIconSource.Default
            }

            IconSource.AiIcons -> if (aiIconsName.isNotEmpty()) {
                ActiveIconSource.AiIcons(aiIconsName)
            } else {
                ActiveIconSource.Default
            }
        }
}
