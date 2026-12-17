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
package com.eblan.launcher.data.repository

import com.eblan.launcher.data.repository.impl.DefaultAiIconsRepository
import com.eblan.launcher.data.repository.impl.DefaultAiOrganizerRepository
import com.eblan.launcher.data.repository.impl.DefaultApplicationInfoGridItemRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanAppWidgetProviderInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanApplicationInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanApplicationInfoTagCrossRefRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanApplicationInfoTagRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanIconPackInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanShortcutConfigRepository
import com.eblan.launcher.data.repository.impl.DefaultEblanShortcutInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultFileReferenceRepository
import com.eblan.launcher.data.repository.impl.DefaultFolderEblanApplicationInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultFolderGridItemRepository
import com.eblan.launcher.data.repository.impl.DefaultFolderGridItemTransaction
import com.eblan.launcher.data.repository.impl.DefaultGridRepository
import com.eblan.launcher.data.repository.impl.DefaultRecentEblanApplicationInfoRepository
import com.eblan.launcher.data.repository.impl.DefaultSearchHistoryRepository
import com.eblan.launcher.data.repository.impl.DefaultShortcutConfigGridItemRepository
import com.eblan.launcher.data.repository.impl.DefaultShortcutInfoGridItemRepository
import com.eblan.launcher.data.repository.impl.DefaultUserDataRepository
import com.eblan.launcher.data.repository.impl.DefaultWebSuggestionRepository
import com.eblan.launcher.data.repository.impl.DefaultWidgetGridItemRepository
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.AiOrganizerRepository
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanAppWidgetProviderInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagCrossRefRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.EblanShortcutConfigRepository
import com.eblan.launcher.domain.repository.EblanShortcutInfoRepository
import com.eblan.launcher.domain.repository.FileReferenceRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.repository.RecentEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.SearchHistoryRepository
import com.eblan.launcher.domain.repository.ShortcutConfigGridItemRepository
import com.eblan.launcher.domain.repository.ShortcutInfoGridItemRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.repository.WebSuggestionRepository
import com.eblan.launcher.domain.repository.WidgetGridItemRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface RepositoryModule {
    @Binds
    @Singleton
    fun userDataRepository(impl: DefaultUserDataRepository): UserDataRepository

    @Binds
    @Singleton
    fun eblanApplicationInfoRepository(impl: DefaultEblanApplicationInfoRepository): EblanApplicationInfoRepository

    @Binds
    @Singleton
    fun eblanAppWidgetProviderInfoRepository(impl: DefaultEblanAppWidgetProviderInfoRepository): EblanAppWidgetProviderInfoRepository

    @Binds
    @Singleton
    fun eblanShortcutInfoRepository(impl: DefaultEblanShortcutInfoRepository): EblanShortcutInfoRepository

    @Binds
    @Singleton
    fun applicationInfoGridItemRepository(impl: DefaultApplicationInfoGridItemRepository): ApplicationInfoGridItemRepository

    @Binds
    @Singleton
    fun widgetGridItemRepository(impl: DefaultWidgetGridItemRepository): WidgetGridItemRepository

    @Binds
    @Singleton
    fun shortcutInfoGridItemRepository(impl: DefaultShortcutInfoGridItemRepository): ShortcutInfoGridItemRepository

    @Binds
    @Singleton
    fun folderGridItemRepository(impl: DefaultFolderGridItemRepository): FolderGridItemRepository

    @Binds
    @Singleton
    fun iconPackRepository(impl: DefaultEblanIconPackInfoRepository): EblanIconPackInfoRepository

    @Binds
    @Singleton
    fun eblanShortcutConfigRepository(impl: DefaultEblanShortcutConfigRepository): EblanShortcutConfigRepository

    @Binds
    @Singleton
    fun shortcutConfigGridItemRepository(impl: DefaultShortcutConfigGridItemRepository): ShortcutConfigGridItemRepository

    @Binds
    @Singleton
    fun gridRepository(impl: DefaultGridRepository): GridRepository

    @Binds
    @Singleton
    fun eblanApplicationInfoTagCrossRefRepository(impl: DefaultEblanApplicationInfoTagCrossRefRepository): EblanApplicationInfoTagCrossRefRepository

    @Binds
    @Singleton
    fun eblanApplicationInfoTagRepository(impl: DefaultEblanApplicationInfoTagRepository): EblanApplicationInfoTagRepository

    @Binds
    @Singleton
    fun folderEblanApplicationInfoRepository(impl: DefaultFolderEblanApplicationInfoRepository): FolderEblanApplicationInfoRepository

    @Binds
    @Singleton
    fun folderGridItemTransaction(impl: DefaultFolderGridItemTransaction): FolderGridItemTransaction

    @Binds
    @Singleton
    fun fileReferenceRepository(impl: DefaultFileReferenceRepository): FileReferenceRepository

    @Binds
    @Singleton
    fun webSuggestionRepository(impl: DefaultWebSuggestionRepository): WebSuggestionRepository

    @Binds
    @Singleton
    fun searchHistoryRepository(impl: DefaultSearchHistoryRepository): SearchHistoryRepository

    @Binds
    @Singleton
    fun recentEblanApplicationInfoRepository(
        impl: DefaultRecentEblanApplicationInfoRepository,
    ): RecentEblanApplicationInfoRepository

    @Binds
    @Singleton
    fun aiOrganizerRepository(impl: DefaultAiOrganizerRepository): AiOrganizerRepository

    @Binds
    @Singleton
    fun aiIconsRepository(impl: DefaultAiIconsRepository): AiIconsRepository
}
