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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.component.EblanRadioButton
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.domain.model.userdata.PagerTransitionEffect
import com.eblan.launcher.ui.page.pagerTransitionEffect
import com.eblan.launcher.ui.settings.getTitle
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import com.eblan.launcher.common.R as commonR

@Composable
fun SelectPagerTransitionEffectDialog(
    // Content
    title: String,
    selectedPagerTransitionEffect: PagerTransitionEffect,
    // Modifiers
    modifier: Modifier = Modifier,
    // Callbacks
    onUpdatePagerTransitionEffect: (PagerTransitionEffect) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var pendingPagerTransitionEffect by remember { mutableStateOf(selectedPagerTransitionEffect) }
    var isPreviewAutoPlaying by remember { mutableStateOf(true) }

    val previewPagerState = rememberPagerState(pageCount = { PREVIEW_PAGE_COUNT })

    LaunchedEffect(isPreviewAutoPlaying) {
        while (isPreviewAutoPlaying) {
            delay(PREVIEW_AUTO_PLAY_INTERVAL_MILLIS.milliseconds)
            previewPagerState.animateScrollToPage((previewPagerState.currentPage + 1) % PREVIEW_PAGE_COUNT)
        }
    }

    val previewHeight = minOf(
        PREVIEW_HEIGHT,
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
            pageSpacing = PREVIEW_PAGE_SPACING,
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
                    .pagerTransitionEffect(
                        pagerState = previewPagerState,
                        page = page,
                        effect = pendingPagerTransitionEffect,
                    )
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

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(PagerTransitionEffect.entries) { currentPagerTransitionEffect ->
                EblanRadioButton(
                    selected = currentPagerTransitionEffect == pendingPagerTransitionEffect,
                    text = currentPagerTransitionEffect.getTitle(),
                    onClick = {
                        pendingPagerTransitionEffect = currentPagerTransitionEffect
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
                    onUpdatePagerTransitionEffect(pendingPagerTransitionEffect)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private const val PREVIEW_PAGE_COUNT = 2
private const val PREVIEW_AUTO_PLAY_INTERVAL_MILLIS = 1500L
private val PREVIEW_HEIGHT = 160.dp
private const val PREVIEW_MAX_SCREEN_HEIGHT_FRACTION = 0.2f
private val PREVIEW_PAGE_SPACING = 16.dp
