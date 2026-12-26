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
package com.eblan.launcher.feature.home.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.eblan.launcher.domain.grid.getPageIndicatorHeight
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.util.getTextColorFromBackgroundColor
import com.eblan.launcher.ui.indicator.PageIndicator

@Composable
internal fun FolderTitle(
    // Content
    label: String,
    pageCount: Int,
    progress: Float,
    // State
    folderGridHorizontalPagerState: PagerState,
    // Appearance
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    textColor: TextColor,
    customTextColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Layout
    modifier: Modifier = Modifier,
) {
    val color = getTextColorFromBackgroundColor(
        // Background Color
        backgroundColor = folderBackgroundColor,
        customBackgroundColor = customFolderBackgroundColor,
        // Text Color
        textColor = textColor,
        customTextColor = customTextColor,
        systemCustomTextColor = systemCustomTextColor,
        systemTextColor = systemTextColor,
        // Default Color
        defaultColor = MaterialTheme.colorScheme.onSurface,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(getPageIndicatorHeight(PageIndicatorType.Dots).dp)
            .padding(horizontal = 10.dp)
            .alpha(if (progress > 0.5) 1f else 0f),
    ) {
        if (pageCount > 1) {
            Row(
                modifier = Modifier.matchParentSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    color = color,
                    style = MaterialTheme.typography.titleSmall,
                )

                PageIndicator(
                    // Pager State and Pagination
                    gridHorizontalPagerState = folderGridHorizontalPagerState,
                    pageCount = pageCount,
                    infiniteScroll = false,
                    // Appearance and Layout
                    color = color,
                    pageIndicatorType = PageIndicatorType.Dots,
                )
            }
        } else {
            Text(
                modifier = Modifier.align(Alignment.Center),
                text = label,
                color = color,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}
