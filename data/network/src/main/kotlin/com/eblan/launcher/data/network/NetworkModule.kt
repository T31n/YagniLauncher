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
package com.eblan.launcher.data.network

import android.content.Context
import com.eblan.launcher.data.network.aiicons.AiIconsDataSource
import com.eblan.launcher.data.network.aiicons.client.AiIconsHttpClient
import com.eblan.launcher.data.network.aiicons.AiIconsNetworkMessages
import com.eblan.launcher.data.network.aiicons.AndroidAiIconsNetworkMessages
import com.eblan.launcher.data.network.aiicons.DefaultAiIconsDataSource
import com.eblan.launcher.data.network.aiicons.isDecodableAndroidIconImage
import com.eblan.launcher.data.network.aiorganizer.AiOrganizerDataSource
import com.eblan.launcher.data.network.aiorganizer.AiOrganizerNetworkMessages
import com.eblan.launcher.data.network.aiorganizer.AndroidAiOrganizerNetworkMessages
import com.eblan.launcher.data.network.aiorganizer.DefaultAiOrganizerDataSource
import com.eblan.launcher.data.network.websuggestion.DefaultWebSuggestionDataSource
import com.eblan.launcher.data.network.websuggestion.WebSuggestionDataSource
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = OkHttpClient()

    @Provides
    @Singleton
    fun webSuggestionDataSource(
        okHttpClient: OkHttpClient,
        @Dispatcher(EblanDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ): WebSuggestionDataSource = DefaultWebSuggestionDataSource(
        okHttpClient = okHttpClient,
        ioDispatcher = ioDispatcher,
    )

    @Provides
    @Singleton
    fun aiOrganizerNetworkMessages(
        @ApplicationContext context: Context,
    ): AiOrganizerNetworkMessages = AndroidAiOrganizerNetworkMessages(context = context)

    @Provides
    @Singleton
    fun aiOrganizerDataSource(
        @ApplicationContext context: Context,
        aiOrganizerNetworkMessages: AiOrganizerNetworkMessages,
        okHttpClient: OkHttpClient,
        @Dispatcher(EblanDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ): AiOrganizerDataSource = DefaultAiOrganizerDataSource(
        context = context,
        messages = aiOrganizerNetworkMessages,
        okHttpClient = okHttpClient,
        ioDispatcher = ioDispatcher,
    )

    @Provides
    @Singleton
    fun aiIconsNetworkMessages(
        @ApplicationContext context: Context,
    ): AiIconsNetworkMessages = AndroidAiIconsNetworkMessages(context = context)

    @Provides
    @Singleton
    fun aiIconsDataSource(
        @ApplicationContext context: Context,
        aiIconsNetworkMessages: AiIconsNetworkMessages,
        okHttpClient: OkHttpClient,
        @Dispatcher(EblanDispatchers.IO) ioDispatcher: CoroutineDispatcher,
    ): AiIconsDataSource = DefaultAiIconsDataSource(
        promptTemplate = context.getString(R.string.ai_icons_prompt_instruction),
        messages = aiIconsNetworkMessages,
        okHttpClient = okHttpClient,
        ioDispatcher = ioDispatcher,
        imageValidator = ::isDecodableAndroidIconImage,
        generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
        downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
        testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
    )
}
