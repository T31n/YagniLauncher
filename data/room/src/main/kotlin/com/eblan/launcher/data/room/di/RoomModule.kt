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
package com.eblan.launcher.data.room.di

import android.content.Context
import com.eblan.launcher.data.room.EblanDatabase
import com.eblan.launcher.data.room.dao.ApplicationInfoGridItemDao
import com.eblan.launcher.data.room.dao.EblanApplicationInfoDao
import com.eblan.launcher.data.room.dao.FolderEblanApplicationInfoDao
import com.eblan.launcher.data.room.dao.FolderGridItemDao
import com.eblan.launcher.data.room.dao.ShortcutConfigGridItemDao
import com.eblan.launcher.data.room.dao.ShortcutInfoGridItemDao
import com.eblan.launcher.data.room.dao.WidgetGridItemDao
import com.eblan.launcher.data.room.transaction.DefaultGridTransaction
import com.eblan.launcher.data.room.transaction.GridTransaction
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object RoomModule {
    @Singleton
    @Provides
    fun eblanLauncherDatabase(
        @ApplicationContext context: Context,
    ): EblanDatabase = EblanDatabase.create(
        context = context,
        name = EblanDatabase.DATABASE_NAME,
    )

    @Singleton
    @Provides
    fun gridTransaction(
        eblanDatabase: EblanDatabase,
        applicationInfoGridItemDao: ApplicationInfoGridItemDao,
        widgetGridItemDao: WidgetGridItemDao,
        shortcutInfoGridItemDao: ShortcutInfoGridItemDao,
        shortcutConfigGridItemDao: ShortcutConfigGridItemDao,
        folderGridItemDao: FolderGridItemDao,
        eblanApplicationInfoDao: EblanApplicationInfoDao,
        folderEblanApplicationInfoDao: FolderEblanApplicationInfoDao,
    ): GridTransaction = DefaultGridTransaction(
        eblanDatabase = eblanDatabase,
        applicationInfoGridItemDao = applicationInfoGridItemDao,
        widgetGridItemDao = widgetGridItemDao,
        shortcutInfoGridItemDao = shortcutInfoGridItemDao,
        shortcutConfigGridItemDao = shortcutConfigGridItemDao,
        folderGridItemDao = folderGridItemDao,
        eblanApplicationInfoDao = eblanApplicationInfoDao,
        folderEblanApplicationInfoDao = folderEblanApplicationInfoDao,
    )
}
