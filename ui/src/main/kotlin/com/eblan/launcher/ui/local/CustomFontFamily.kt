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

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File

@Composable
fun rememberCustomFontFamily(customFontFilePath: String?): FontFamily? = remember(customFontFilePath) {
    customFontFilePath?.let { currentCustomFontFilePath ->
        runCatching { FontFamily(Font(File(currentCustomFontFilePath))) }.getOrNull()
    }
}

@Composable
fun rememberCustomTypography(customFontFamily: FontFamily?): Typography = remember(customFontFamily) {
    Typography().withFontFamily(customFontFamily)
}

private fun Typography.withFontFamily(customFontFamily: FontFamily?): Typography {
    if (customFontFamily == null) return this

    return Typography(
        displayLarge = displayLarge.copy(fontFamily = customFontFamily),
        displayMedium = displayMedium.copy(fontFamily = customFontFamily),
        displaySmall = displaySmall.copy(fontFamily = customFontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = customFontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = customFontFamily),
        headlineSmall = headlineSmall.copy(fontFamily = customFontFamily),
        titleLarge = titleLarge.copy(fontFamily = customFontFamily),
        titleMedium = titleMedium.copy(fontFamily = customFontFamily),
        titleSmall = titleSmall.copy(fontFamily = customFontFamily),
        bodyLarge = bodyLarge.copy(fontFamily = customFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = customFontFamily),
        bodySmall = bodySmall.copy(fontFamily = customFontFamily),
        labelLarge = labelLarge.copy(fontFamily = customFontFamily),
        labelMedium = labelMedium.copy(fontFamily = customFontFamily),
        labelSmall = labelSmall.copy(fontFamily = customFontFamily),
    )
}
