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

import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil3.ImageLoader
import coil3.asImage
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.size.Size
import coil3.size.pxOrElse
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.iconpackinfo.IconPackComponent
import com.eblan.launcher.domain.model.userdata.ColorSchemeSettings
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.platform.iconpackmanager.AndroidIconPackManager
import com.eblan.launcher.ui.local.LocalIconPackManager
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import com.eblan.launcher.common.R as commonR

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun IconPackInfoFilesDialog(
    // Icon Information
    iconPackPackageName: String?,
    iconPackInfoLabel: String?,
    iconTint: Boolean,
    colorSource: ColorSource,
    customSeedColor: Int,
    iconShape: IconShape,
    theme: Theme,
    colorSchemeSettings: ColorSchemeSettings,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateIcon: (ByteArray) -> Unit,
) {
    if (iconPackPackageName == null || iconPackInfoLabel == null) return

    val platformContext = LocalPlatformContext.current

    val iconPackManager = LocalIconPackManager.current

    val iconSizePx = with(LocalDensity.current) { 48.dp.roundToPx() }

    val scope = rememberCoroutineScope()

    val searchBarState = rememberSearchBarState()

    val textFieldState = rememberTextFieldState()

    var query by remember { mutableStateOf("") }

    val imageLoader = remember(platformContext, iconPackManager) {
        ImageLoader.Builder(platformContext)
            .components {
                add(IconPackDrawableKeyer())
                add(IconPackDrawableFetcher.Factory(iconPackManager))
            }
            .build()
    }

    DisposableEffect(imageLoader) {
        onDispose {
            imageLoader.shutdown()
        }
    }

    val iconPackComponents by produceIconPackComponentsState(
        packageName = iconPackPackageName,
    )

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString().trim() }
            .distinctUntilChanged()
            .debounce(500L.milliseconds)
            .collect { text ->
                query = text
            }
    }

    val filteredIconPackComponents = remember(
        key1 = iconPackComponents,
        key2 = query,
    ) {
        iconPackComponents?.let { currentIconPackComponents ->
            if (query.isEmpty()) {
                currentIconPackComponents
            } else {
                currentIconPackComponents.filter { currentIconPackComponent ->
                    currentIconPackComponent.componentName.contains(
                        other = query,
                        ignoreCase = true,
                    ) || currentIconPackComponent.drawableName.contains(
                        other = query,
                        ignoreCase = true,
                    )
                }
            }
        } ?: emptyList()
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = iconPackInfoLabel,
            style = MaterialTheme.typography.titleLarge,
        )

        SearchBar(
            state = searchBarState,
            modifier = Modifier.fillMaxWidth(),
            inputField = {
                SearchBarDefaults.InputField(
                    textFieldState = textFieldState,
                    searchBarState = searchBarState,
                    leadingIcon = {
                        Icon(
                            imageVector = EblanLauncherIcons.Search,
                            contentDescription = null,
                        )
                    },
                    onSearch = {
                        scope.launch { searchBarState.animateToCollapsed() }
                    },
                    placeholder = {
                        Text(text = stringResource(commonR.string.search_applications))
                    },
                )
            },
        )

        LazyVerticalGrid(
            modifier = Modifier.weight(
                weight = 1f,
                fill = false,
            ),
            columns = GridCells.Fixed(5),
        ) {
            items(
                items = filteredIconPackComponents,
                key = { currentIconPackComponent -> currentIconPackComponent.drawableName },
            ) { currentIconPackComponent ->
                AsyncImage(
                    model = ImageRequest.Builder(platformContext)
                        .data(
                            IconPackDrawableRequest(
                                packageName = iconPackPackageName,
                                drawableName = currentIconPackComponent.drawableName,
                                iconTint = iconTint,
                                colorSource = colorSource,
                                customSeedColor = customSeedColor,
                                iconShape = iconShape,
                                theme = theme,
                                colorSchemeSettings = colorSchemeSettings,
                            ),
                        )
                        .size(
                            Size(
                                width = iconSizePx,
                                height = iconSizePx,
                            ),
                        )
                        .build(),
                    contentDescription = null,
                    imageLoader = imageLoader,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable {
                            scope.launch {
                                val icon = iconPackManager.loadIconByteArray(
                                    packageName = iconPackPackageName,
                                    drawableName = currentIconPackComponent.drawableName,
                                    iconTint = iconTint,
                                    colorSource = colorSource,
                                    customSeedColor = customSeedColor,
                                    iconShape = iconShape,
                                    theme = theme,
                                    colorSchemeSettings = colorSchemeSettings,
                                )

                                if (icon != null) {
                                    onUpdateIcon(icon)
                                    onDismissRequest()
                                }
                            }
                        }
                        .padding(EblanSpacing.extraSmall),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }
        }
    }
}

@Composable
private fun produceIconPackComponentsState(
    packageName: String,
): State<List<IconPackComponent>?> {
    val iconPackManager = LocalIconPackManager.current

    return produceState(
        initialValue = null,
        iconPackManager,
        packageName,
    ) {
        value = iconPackManager.getIconPackComponents(packageName = packageName)
            .distinctBy { currentIconPackComponent ->
                currentIconPackComponent.drawableName
            }
    }
}

private data class IconPackDrawableRequest(
    val packageName: String,
    val drawableName: String,
    val iconTint: Boolean,
    val colorSource: ColorSource,
    val customSeedColor: Int,
    val iconShape: IconShape,
    val theme: Theme,
    val colorSchemeSettings: ColorSchemeSettings,
)

private class IconPackDrawableKeyer : Keyer<IconPackDrawableRequest> {
    override fun key(
        data: IconPackDrawableRequest,
        options: Options,
    ): String = buildString {
        append(data.packageName)
        append(':')
        append(data.drawableName)
        append(':')
        append(data.iconTint)
        append(':')
        append(data.colorSource)
        append(':')
        append(data.customSeedColor)
        append(':')
        append(data.iconShape)
        append(':')
        append(data.theme)
        append(':')
        append(data.colorSchemeSettings)
        append(':')
        append(options.size)
    }
}

private class IconPackDrawableFetcher(
    private val data: IconPackDrawableRequest,
    private val options: Options,
    private val iconPackManager: AndroidIconPackManager,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val drawable = iconPackManager.loadDrawableFromIconPack(
            packageName = data.packageName,
            drawableName = data.drawableName,
            iconTint = data.iconTint,
            colorSource = data.colorSource,
            customSeedColor = data.customSeedColor,
            iconShape = data.iconShape,
            theme = data.theme,
            colorSchemeSettings = data.colorSchemeSettings,
        ) ?: return null

        val targetWidth = options.size.width.pxOrElse { DEFAULT_ICON_SIZE_PX }
        val targetHeight = options.size.height.pxOrElse { DEFAULT_ICON_SIZE_PX }

        val intrinsicWidth = drawable.intrinsicWidth
        val intrinsicHeight = drawable.intrinsicHeight

        val (width, height) = if (intrinsicWidth > 0 && intrinsicHeight > 0) {
            val scale = minOf(
                targetWidth.toFloat() / intrinsicWidth,
                targetHeight.toFloat() / intrinsicHeight,
                1f,
            )

            (intrinsicWidth * scale).roundToInt().coerceAtLeast(1) to
                (intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
        } else {
            targetWidth to targetHeight
        }

        val image = if (drawable is BitmapDrawable &&
            drawable.bitmap.width <= targetWidth &&
            drawable.bitmap.height <= targetHeight
        ) {
            drawable.asImage()
        } else {
            drawable.toBitmap(
                width = width,
                height = height,
            ).asImage()
        }

        return ImageFetchResult(
            image = image,
            isSampled = false,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(
        private val iconPackManager: AndroidIconPackManager,
    ) : Fetcher.Factory<IconPackDrawableRequest> {
        override fun create(
            data: IconPackDrawableRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = IconPackDrawableFetcher(
            data = data,
            options = options,
            iconPackManager = iconPackManager,
        )
    }

    private companion object {
        const val DEFAULT_ICON_SIZE_PX = 192
    }
}
