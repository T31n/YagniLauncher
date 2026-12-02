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
package com.eblan.launcher.domain.usecase.search

import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import java.text.Normalizer

private val DIACRITICS_REGEX = "\\p{M}+".toRegex()
private val SPECIAL_CHARS_REGEX = "[^\\p{L}\\p{M}\\p{N}\\s]+".toRegex()
private val WHITESPACE_REGEX = "\\s+".toRegex()
private const val SCORE = 0.85

/**
 * Returns substring matches followed by sufficiently similar fuzzy matches when enabled.
 */
internal suspend fun <T> getItemsByLabel(
    items: List<T>,
    fuzzySearch: Boolean,
    query: String,
    jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    getLabel: (T) -> String,
    comparator: Comparator<T>,
): List<T> {
    val stripSpecialCharacters = !hasSpecialCharacters(query)

    if (!fuzzySearch) {
        val normalizedQuery = Normalizer.normalize(query, Normalizer.Form.NFC)

        return items
            .filter { currentItem ->
                val normalizedLabel = Normalizer.normalize(getLabel(currentItem), Normalizer.Form.NFC)
                val candidateLabel = if (stripSpecialCharacters) {
                    normalizedLabel.replace(SPECIAL_CHARS_REGEX, "")
                } else {
                    normalizedLabel
                }

                candidateLabel.contains(
                    other = normalizedQuery,
                    ignoreCase = true,
                )
            }
            .sortedWith(comparator)
    }

    val normalizedQuery = normalize(
        text = query,
        stripSpecialCharacters = stripSpecialCharacters,
    )
    if (normalizedQuery.isEmpty()) return emptyList()

    val exactMatches = mutableListOf<T>()
    val fuzzyMatches = mutableListOf<Pair<T, Double>>()

    for (currentItem in items) {
        val normalizedLabel = normalize(
            text = getLabel(currentItem),
            stripSpecialCharacters = stripSpecialCharacters,
        )
        if (normalizedLabel.contains(normalizedQuery)) {
            exactMatches += currentItem
        } else {
            val score = getFuzzyScore(
                normalizedQuery = normalizedQuery,
                normalizedLabel = normalizedLabel,
                jaroWinklerSimilarityWrapper = jaroWinklerSimilarityWrapper,
            )
            if (score >= SCORE) {
                fuzzyMatches += currentItem to score
            }
        }
    }

    return exactMatches.sortedWith(comparator) +
        fuzzyMatches
            .sortedByDescending { (_, score) -> score }
            .map { (item, _) -> item }
}

private suspend fun getFuzzyScore(
    normalizedQuery: String,
    normalizedLabel: String,
    jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
): Double {
    var bestScore = jaroWinklerSimilarityWrapper.apply(
        left = normalizedQuery,
        right = normalizedLabel,
    )

    if (normalizedQuery.any(Char::isWhitespace)) {
        return bestScore
    }

    val words = normalizedLabel.split(WHITESPACE_REGEX)
    if (words.size > 1) {
        for (word in words) {
            if (word.isEmpty()) continue

            val wordScore = jaroWinklerSimilarityWrapper.apply(
                left = normalizedQuery,
                right = word,
            )
            if (wordScore > bestScore) {
                bestScore = wordScore
            }
        }
    }

    return bestScore
}

private fun hasSpecialCharacters(text: String): Boolean = SPECIAL_CHARS_REGEX.containsMatchIn(text)

private fun normalize(
    text: String,
    stripSpecialCharacters: Boolean,
): String {
    val normalizedText = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS_REGEX, "")
        .lowercase()

    return if (stripSpecialCharacters) {
        normalizedText.replace(SPECIAL_CHARS_REGEX, "")
    } else {
        normalizedText
    }
}
