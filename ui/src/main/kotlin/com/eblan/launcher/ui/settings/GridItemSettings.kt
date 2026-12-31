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
package com.eblan.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.grid.HorizontalAlignment
import com.eblan.launcher.domain.model.grid.HorizontalArrangement
import com.eblan.launcher.domain.model.grid.LayoutType
import com.eblan.launcher.domain.model.grid.VerticalAlignment
import com.eblan.launcher.domain.model.grid.VerticalArrangement
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.ui.R
import com.eblan.launcher.ui.dialog.ColorPickerDialog
import kotlin.math.roundToInt
import com.eblan.launcher.common.R as commonR

@Composable
fun GridItemSettings(
    // Grid item
    gridItemSettings: GridItemSettings,
    // Content
    title: String,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onUpdateGridItemSettings: (GridItemSettings) -> Unit,
) {
    var showLayoutTypeDialog by remember { mutableStateOf(false) }
    var showTextColorPickerDialog by remember { mutableStateOf(false) }
    var showBackgroundColorDialog by remember { mutableStateOf(false) }
    val autoLineHeightLabel = stringResource(R.string.auto)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsCategoryText(text = title)

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.layout_type),
            subtitle = gridItemSettings.layoutType.getSubtitle(),
            // Layout
            shape = EblanShapes.first,
            // Actions
            onClick = { showLayoutTypeDialog = true },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.icon_size),
            value = gridItemSettings.iconSize,
            valueRange = 24..120,
            // Layout
            shape = EblanShapes.middle,
            step = 2,
            // Actions
            onValueChange = { currentIconSize ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(iconSize = currentIconSize),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.text_color),
            options = TextColor.entries,
            selected = gridItemSettings.textColor,
            label = { currentTextColor ->
                currentTextColor.getSubtitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentTextColor ->
                if (currentTextColor == TextColor.Custom) {
                    showTextColorPickerDialog = true
                } else {
                    onUpdateGridItemSettings(gridItemSettings.copy(textColor = currentTextColor))
                }
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.text_size),
            value = gridItemSettings.textSize,
            valueRange = 6..32,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentTextSize ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(textSize = currentTextSize),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.text_bold),
            subtitle = "",
            // State
            checked = gridItemSettings.textBold,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                onUpdateGridItemSettings(gridItemSettings.copy(textBold = !gridItemSettings.textBold))
            },
            onCheckedChange = { currentTextBold ->
                onUpdateGridItemSettings(gridItemSettings.copy(textBold = currentTextBold))
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.text_italic),
            subtitle = "",
            // State
            checked = gridItemSettings.textItalic,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                onUpdateGridItemSettings(gridItemSettings.copy(textItalic = !gridItemSettings.textItalic))
            },
            onCheckedChange = { currentTextItalic ->
                onUpdateGridItemSettings(gridItemSettings.copy(textItalic = currentTextItalic))
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.text_underline),
            subtitle = "",
            // State
            checked = gridItemSettings.textUnderline,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                onUpdateGridItemSettings(gridItemSettings.copy(textUnderline = !gridItemSettings.textUnderline))
            },
            onCheckedChange = { currentTextUnderline ->
                onUpdateGridItemSettings(gridItemSettings.copy(textUnderline = currentTextUnderline))
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.text_shadow),
            subtitle = "",
            // State
            checked = gridItemSettings.textShadow,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                onUpdateGridItemSettings(gridItemSettings.copy(textShadow = !gridItemSettings.textShadow))
            },
            onCheckedChange = { currentTextShadow ->
                onUpdateGridItemSettings(gridItemSettings.copy(textShadow = currentTextShadow))
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.letter_spacing),
            value = (gridItemSettings.textLetterSpacing * 100f).roundToInt(),
            valueRange = -10..30,
            // Layout
            shape = EblanShapes.middle,
            valueLabel = { currentLetterSpacingHundredths ->
                (currentLetterSpacingHundredths / 100f).toString()
            },
            // Actions
            onValueChange = { currentLetterSpacingHundredths ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(textLetterSpacing = currentLetterSpacingHundredths / 100f),
                )
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.line_height),
            value = gridItemSettings.textLineHeight,
            valueRange = 0..64,
            // Layout
            shape = EblanShapes.middle,
            valueLabel = { currentLineHeight ->
                if (currentLineHeight == 0) autoLineHeightLabel else currentLineHeight.toString()
            },
            // Actions
            onValueChange = { currentLineHeight ->
                onUpdateGridItemSettings(gridItemSettings.copy(textLineHeight = currentLineHeight))
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(commonR.string.background_color),
            options = BackgroundColor.entries,
            selected = gridItemSettings.backgroundColor,
            label = { currentBackgroundColor ->
                currentBackgroundColor.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentBackgroundColor ->
                if (currentBackgroundColor == BackgroundColor.Custom) {
                    showBackgroundColorDialog = true
                } else {
                    onUpdateGridItemSettings(
                        gridItemSettings.copy(backgroundColor = currentBackgroundColor),
                    )
                }
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.padding),
            value = gridItemSettings.padding,
            valueRange = 0..32,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentPadding ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(padding = currentPadding),
                )
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.corner_radius),
            value = gridItemSettings.cornerRadius,
            valueRange = 0..50,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentCornerRadius ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(cornerRadius = currentCornerRadius),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.single_line_label),
            subtitle = stringResource(R.string.limit_app_names_to_one_line),
            // State
            checked = gridItemSettings.singleLineLabel,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateGridItemSettings(
                    gridItemSettings.copy(singleLineLabel = !gridItemSettings.singleLineLabel),
                )
            },
            onCheckedChange = { currentSingleLineLabel ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(singleLineLabel = currentSingleLineLabel),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.horizontal_alignment),
            options = HorizontalAlignment.entries,
            selected = gridItemSettings.horizontalAlignment,
            label = { currentHorizontalAlignment ->
                currentHorizontalAlignment.getSubtitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentHorizontalAlignment ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(horizontalAlignment = currentHorizontalAlignment),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.vertical_arrangement),
            options = VerticalArrangement.entries,
            selected = gridItemSettings.verticalArrangement,
            label = { currentVerticalArrangement ->
                currentVerticalArrangement.getSubtitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentVerticalArrangement ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(verticalArrangement = currentVerticalArrangement),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.horizontal_arrangement),
            options = HorizontalArrangement.entries,
            selected = gridItemSettings.horizontalArrangement,
            label = { currentHorizontalArrangement ->
                currentHorizontalArrangement.getSubtitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentHorizontalArrangement ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(horizontalArrangement = currentHorizontalArrangement),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.vertical_alignment),
            options = VerticalAlignment.entries,
            selected = gridItemSettings.verticalAlignment,
            label = { currentVerticalAlignment ->
                currentVerticalAlignment.getSubtitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentVerticalAlignment ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(verticalAlignment = currentVerticalAlignment),
                )
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.icon_padding),
            value = gridItemSettings.iconPadding,
            valueRange = 0..32,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentIconPadding ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(iconPadding = currentIconPadding),
                )
            },
        )

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.text_padding),
            value = gridItemSettings.textPadding,
            valueRange = 0..32,
            // Layout
            shape = EblanShapes.last,
            // Actions
            onValueChange = { currentTextPadding ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(textPadding = currentTextPadding),
                )
            },
        )
    }

    if (showLayoutTypeDialog) {
        SelectLayoutTypeDialog(
            selectedLayoutType = gridItemSettings.layoutType,
            onUpdateLayoutType = { currentLayoutType ->
                onUpdateGridItemSettings(gridItemSettings.copy(layoutType = currentLayoutType))
            },
            onDismissRequest = { showLayoutTypeDialog = false },
        )
    }

    if (showTextColorPickerDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(R.string.text_color),
            customColor = gridItemSettings.customTextColor,
            showAlphaSlider = true,
            // Callbacks
            onDismissRequest = {
                showTextColorPickerDialog = false
            },
            onSelectColor = { currentCustomTextColor ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(
                        textColor = TextColor.Custom,
                        customTextColor = currentCustomTextColor,
                    ),
                )
            },
        )
    }

    if (showBackgroundColorDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(commonR.string.background_color),
            customColor = gridItemSettings.customBackgroundColor,
            showAlphaSlider = true,
            // Callbacks
            onDismissRequest = {
                showBackgroundColorDialog = false
            },
            onSelectColor = { currentCustomBackgroundColor ->
                onUpdateGridItemSettings(
                    gridItemSettings.copy(
                        backgroundColor = BackgroundColor.Custom,
                        customBackgroundColor = currentCustomBackgroundColor,
                    ),
                )
            },
        )
    }
}

@Composable
fun TextColor.getSubtitle(): String = when (this) {
    TextColor.System -> stringResource(commonR.string.system)
    TextColor.Light -> stringResource(commonR.string.light)
    TextColor.Dark -> stringResource(commonR.string.dark)
    TextColor.Custom -> stringResource(commonR.string.custom)
}

@Composable
private fun SelectLayoutTypeDialog(
    selectedLayoutType: LayoutType,
    modifier: Modifier = Modifier,
    onUpdateLayoutType: (LayoutType) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var pendingLayoutType by remember { mutableStateOf(selectedLayoutType) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.layout_type),
            style = MaterialTheme.typography.titleLarge,
        )

        LayoutTypePreview(
            layoutType = pendingLayoutType,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = EblanSpacing.small),
        )

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(LayoutType.entries) { currentLayoutType ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = currentLayoutType == pendingLayoutType,
                            onClick = { pendingLayoutType = currentLayoutType },
                            role = Role.RadioButton,
                        )
                        .padding(
                            horizontal = EblanSpacing.large,
                            vertical = EblanSpacing.small,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentLayoutType == pendingLayoutType,
                        onClick = null,
                    )

                    Text(
                        text = currentLayoutType.getSubtitle(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = EblanSpacing.large),
                    )
                }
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
                    onUpdateLayoutType(pendingLayoutType)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun LayoutTypePreview(
    layoutType: LayoutType,
    modifier: Modifier = Modifier,
) {
    val sampleLabel = stringResource(commonR.string.label)

    val iconContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp),
                ),
        )
    }

    val labelContent: @Composable () -> Unit = {
        Text(
            text = sampleLabel,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    Box(
        modifier = modifier
            .size(width = 160.dp, height = 120.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (layoutType) {
            LayoutType.TopIconBottomLabel -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                iconContent()
                labelContent()
            }

            LayoutType.TopLabelBottomIcon -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                labelContent()
                iconContent()
            }

            LayoutType.StartIconEndLabel -> Row(verticalAlignment = Alignment.CenterVertically) {
                iconContent()
                labelContent()
            }

            LayoutType.StartLabelEndIcon -> Row(verticalAlignment = Alignment.CenterVertically) {
                labelContent()
                iconContent()
            }

            LayoutType.IconOnly -> iconContent()

            LayoutType.LabelOnly -> labelContent()
        }
    }
}

@Composable
private fun HorizontalAlignment.getSubtitle(): String = when (this) {
    HorizontalAlignment.Start -> stringResource(R.string.start)
    HorizontalAlignment.CenterHorizontally -> stringResource(R.string.center_horizontally)
    HorizontalAlignment.End -> stringResource(R.string.end)
}

@Composable
private fun VerticalArrangement.getSubtitle(): String = when (this) {
    VerticalArrangement.Top -> stringResource(R.string.top)
    VerticalArrangement.Center -> stringResource(R.string.center)
    VerticalArrangement.Bottom -> stringResource(R.string.bottom)
}

@Composable
private fun HorizontalArrangement.getSubtitle(): String = when (this) {
    HorizontalArrangement.Start -> stringResource(R.string.start)
    HorizontalArrangement.Center -> stringResource(R.string.center)
    HorizontalArrangement.End -> stringResource(R.string.end)
}

@Composable
private fun VerticalAlignment.getSubtitle(): String = when (this) {
    VerticalAlignment.Top -> stringResource(R.string.top)
    VerticalAlignment.CenterVertically -> stringResource(R.string.center_vertically)
    VerticalAlignment.Bottom -> stringResource(R.string.bottom)
}

@Composable
private fun LayoutType.getSubtitle(): String = when (this) {
    LayoutType.TopIconBottomLabel -> stringResource(R.string.top_icon_bottom_label)
    LayoutType.TopLabelBottomIcon -> stringResource(R.string.top_label_bottom_icon)
    LayoutType.StartIconEndLabel -> stringResource(R.string.start_icon_end_label)
    LayoutType.StartLabelEndIcon -> stringResource(R.string.start_label_end_icon)
    LayoutType.IconOnly -> stringResource(R.string.icon_only)
    LayoutType.LabelOnly -> stringResource(R.string.label_only)
}
