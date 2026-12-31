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
package com.eblan.launcher.feature.home.gridlabel

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.ui.local.LocalCustomFontFamily

// textLineHeight of 0 means "use the font's default line height".
@Composable
fun GridItemSettings.toGridLabelTextStyle(): TextStyle = TextStyle(
    fontFamily = LocalCustomFontFamily.current,
    fontSize = textSize.sp,
    fontWeight = if (textBold) FontWeight.Bold else null,
    fontStyle = if (textItalic) FontStyle.Italic else null,
    textDecoration = if (textUnderline) TextDecoration.Underline else null,
    letterSpacing = textLetterSpacing.em,
    lineHeight = if (textLineHeight > 0) textLineHeight.sp else TextUnit.Unspecified,
    shadow = if (textShadow) {
        Shadow(
            color = Color.Black.copy(alpha = 0.5f),
            offset = Offset(2f, 2f),
            blurRadius = 4f,
        )
    } else {
        null
    },
)
