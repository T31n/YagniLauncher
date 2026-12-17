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
package com.eblan.launcher.domain.usecase.aiicons

import com.eblan.launcher.domain.model.aiicons.AiIconsApplyResult
import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.userdata.IconSource
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Publishes staged preview icons (unless already published) and selects the published AI icon set
 * in user settings. If publishing succeeds but updating settings fails, returns [AiIconsApplyResult.Failed]
 * with `isPublished = true` and the published item paths so callers can safely retry selection.
 */
class ApplyAiIconsPreviewUseCase @Inject constructor(
    private val publishAiIconsPreviewUseCase: PublishAiIconsPreviewUseCase,
    private val userDataRepository: UserDataRepository,
) {
    suspend operator fun invoke(
        name: String,
        stylePrompt: String,
        previewSessionId: String,
        generatedItems: List<AiIconsGeneratedItem>,
        removedComponentNames: Set<String> = emptySet(),
        replaceExisting: Boolean = false,
        alreadyPublished: Boolean = false,
    ): AiIconsApplyResult {
        val fallbackFailureMessage = "Failed to save \"$name\". Please try again."
        var isPublished = alreadyPublished
        var publishedItems: List<AiIconsGeneratedItem>? = null

        return try {
            if (!isPublished) {
                val result = publishAiIconsPreviewUseCase(
                    name = name,
                    stylePrompt = stylePrompt,
                    previewSessionId = previewSessionId,
                    generatedItems = generatedItems,
                    removedComponentNames = removedComponentNames,
                    replaceExisting = replaceExisting,
                )
                if (result == null) {
                    return AiIconsApplyResult.Failed(
                        publishedItems = null,
                        isPublished = false,
                        message = fallbackFailureMessage,
                    )
                }
                publishedItems = result
                isPublished = true
            }

            val currentIconsSettings = userDataRepository.userDataFlow.first().iconsSettings
            userDataRepository.updateIconsSettings(
                currentIconsSettings.copy(
                    iconSource = IconSource.AiIcons,
                    aiIconsName = name,
                ),
            )
            AiIconsApplyResult.Applied
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            AiIconsApplyResult.Failed(
                publishedItems = publishedItems,
                isPublished = isPublished,
                message = exception.message
                    ?.takeIf(String::isNotBlank)
                    ?: fallbackFailureMessage,
            )
        }
    }
}
