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
package com.eblan.launcher.domain.usecase.util

import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.IconPackManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

/** Caches icon-pack drawables for each component name when the pack defines a matching entry. */
internal suspend fun cacheIconPackFilesForComponents(
    iconPackPackageName: String,
    componentNames: List<String>,
    generalSettings: GeneralSettings,
    fileManager: FileManager,
    iconPackManager: IconPackManager,
    iconKeyGenerator: IconKeyGenerator,
    onProgress: (Float) -> Unit = {},
) {
    if (iconPackPackageName.isEmpty() || componentNames.isEmpty()) return

    val iconPackInfoDirectory = File(
        fileManager.getFilesDirectory(FileManager.ICON_PACKS_DIR),
        iconPackPackageName,
    ).apply { if (!exists()) mkdirs() }

    val drawableNameByComponentName = buildMap {
        iconPackManager.getIconPackComponents(iconPackPackageName).forEach { currentIconPackComponent ->
            val normalizedComponentName = currentIconPackComponent.componentName
                .removePrefix("ComponentInfo{")
                .removeSuffix("}")
            putIfAbsent(normalizedComponentName, currentIconPackComponent.drawableName)
        }
    }

    val total = componentNames.size

    componentNames.forEachIndexed { index, componentName ->
        currentCoroutineContext().ensureActive()

        val drawableName = drawableNameByComponentName[componentName]

        if (drawableName != null) {
            val file = File(
                iconPackInfoDirectory,
                iconKeyGenerator.getHashedName(componentName),
            )

            iconPackManager.createIconPackPath(
                packageName = iconPackPackageName,
                drawableName = drawableName,
                file = file,
                iconTint = generalSettings.iconTint,
                colorSource = generalSettings.colorSource,
                customSeedColor = generalSettings.customSeedColor,
                iconShape = generalSettings.iconShape,
                theme = generalSettings.theme,
                colorSchemeSettings = generalSettings.colorSchemeSettings,
            )
        }

        onProgress((index + 1).toFloat() / total)
    }
}

/**
 * Resolves cached icon-pack file paths for the requested components.
 *
 * @return A map from component name to an existing cached file path, or `null` when absent.
 */
internal suspend fun getIconPackFilePaths(
    iconPackPackageName: String,
    componentNames: List<String>,
    fileManager: FileManager,
    iconKeyGenerator: IconKeyGenerator,
): Map<String, String?> {
    if (iconPackPackageName.isEmpty()) {
        return emptyMap()
    }

    val iconPacksDirectory = fileManager.getFilesDirectory(
        FileManager.ICON_PACKS_DIR,
    )

    val iconPackDirectory = File(
        iconPacksDirectory,
        iconPackPackageName,
    )

    return componentNames.associateWith { currentComponentName ->
        val iconPackInfoFile = File(
            iconPackDirectory,
            iconKeyGenerator.getHashedName(currentComponentName),
        )

        iconPackInfoFile
            .takeIf(File::exists)
            ?.absolutePath
    }.toMap()
}
