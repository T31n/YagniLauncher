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
package com.eblan.launcher.ui.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.component.EblanRadioButton
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.ui.page.PageIndicator
import com.eblan.launcher.ui.settings.getTitle
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import com.eblan.launcher.common.R as commonR

@Composable
fun SelectPageIndicatorDialog(
    // Content
    title: String,
    selectedPageIndicatorType: PageIndicatorType,
    // Modifiers
    modifier: Modifier = Modifier,
    // Callbacks
    onUpdatePageIndicatorType: (PageIndicatorType) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var pendingPageIndicatorType by remember { mutableStateOf(selectedPageIndicatorType) }
    var isPreviewAutoPlaying by remember { mutableStateOf(true) }

    val previewPagerState = rememberPagerState(pageCount = { INDICATOR_PREVIEW_PAGE_COUNT })

    LaunchedEffect(isPreviewAutoPlaying) {
        while (isPreviewAutoPlaying) {
            delay(INDICATOR_PREVIEW_INTERVAL_MILLIS.milliseconds)
            previewPagerState.animateScrollToPage(
                (previewPagerState.currentPage + 1) % INDICATOR_PREVIEW_PAGE_COUNT,
            )
        }
    }

    val previewHeight = minOf(
        INDICATOR_PREVIEW_PAGE_HEIGHT,
        LocalConfiguration.current.screenHeightDp.dp * PREVIEW_MAX_SCREEN_HEIGHT_FRACTION,
    )

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )

        HorizontalPager(
            state = previewPagerState,
            pageSpacing = INDICATOR_PREVIEW_PAGE_SPACING,
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPreviewAutoPlaying = false
                    }
                },
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = EblanShapes.middle,
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = EblanShapes.middle,
                    ),
            )
        }

        PageIndicator(
            gridHorizontalPagerState = previewPagerState,
            pageCount = INDICATOR_PREVIEW_PAGE_COUNT,
            infiniteScroll = false,
            color = MaterialTheme.colorScheme.primary,
            pageIndicatorType = pendingPageIndicatorType,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(PageIndicatorType.entries) { currentPageIndicatorType ->
                EblanRadioButton(
                    selected = currentPageIndicatorType == pendingPageIndicatorType,
                    text = currentPageIndicatorType.getTitle(),
                    onClick = {
                        pendingPageIndicatorType = currentPageIndicatorType
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdatePageIndicatorType(pendingPageIndicatorType)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private const val INDICATOR_PREVIEW_PAGE_COUNT = 4
private const val INDICATOR_PREVIEW_INTERVAL_MILLIS = 1200L
private val INDICATOR_PREVIEW_PAGE_HEIGHT = 120.dp
private val INDICATOR_PREVIEW_PAGE_SPACING = 16.dp
private const val PREVIEW_MAX_SCREEN_HEIGHT_FRACTION = 0.2f
