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
package com.eblan.launcher.domain.model

import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.grid.HorizontalAlignment
import com.eblan.launcher.domain.model.grid.HorizontalArrangement
import com.eblan.launcher.domain.model.grid.LayoutType
import com.eblan.launcher.domain.model.grid.VerticalAlignment
import com.eblan.launcher.domain.model.grid.VerticalArrangement
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.TextColor

fun getGridItemSettings() = GridItemSettings(
    iconSize = 48,
    textColor = TextColor.System,
    textSize = 14,
    textBold = false,
    textItalic = false,
    textUnderline = false,
    textLetterSpacing = 0f,
    textLineHeight = 0,
    textShadow = false,
    singleLineLabel = true,
    horizontalAlignment = HorizontalAlignment.CenterHorizontally,
    verticalArrangement = VerticalArrangement.Center,
    customTextColor = 0,
    backgroundColor = BackgroundColor.System,
    customBackgroundColor = 0,
    padding = 0,
    cornerRadius = 0,
    layoutType = LayoutType.TopIconBottomLabel,
    horizontalArrangement = HorizontalArrangement.Center,
    verticalAlignment = VerticalAlignment.CenterVertically,
    iconPadding = 0,
    textPadding = 0,

)
