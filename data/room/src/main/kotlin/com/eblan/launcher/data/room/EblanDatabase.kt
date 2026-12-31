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
package com.eblan.launcher.data.room

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.eblan.launcher.data.room.dao.AiIconsDao
import com.eblan.launcher.data.room.dao.ApplicationInfoGridItemDao
import com.eblan.launcher.data.room.dao.EblanAppWidgetProviderInfoDao
import com.eblan.launcher.data.room.dao.EblanApplicationInfoDao
import com.eblan.launcher.data.room.dao.EblanApplicationInfoTagCrossRefDao
import com.eblan.launcher.data.room.dao.EblanApplicationInfoTagDao
import com.eblan.launcher.data.room.dao.EblanIconPackInfoDao
import com.eblan.launcher.data.room.dao.EblanShortcutConfigDao
import com.eblan.launcher.data.room.dao.EblanShortcutInfoDao
import com.eblan.launcher.data.room.dao.FileReferenceDao
import com.eblan.launcher.data.room.dao.FolderEblanApplicationInfoDao
import com.eblan.launcher.data.room.dao.FolderGridItemDao
import com.eblan.launcher.data.room.dao.RecentEblanApplicationInfoDao
import com.eblan.launcher.data.room.dao.SearchHistoryDao
import com.eblan.launcher.data.room.dao.ShortcutConfigGridItemDao
import com.eblan.launcher.data.room.dao.ShortcutInfoGridItemDao
import com.eblan.launcher.data.room.dao.WidgetGridItemDao
import com.eblan.launcher.data.room.entity.AiIconsEntity
import com.eblan.launcher.data.room.entity.ApplicationInfoGridItemEntity
import com.eblan.launcher.data.room.entity.EblanAppWidgetProviderInfoEntity
import com.eblan.launcher.data.room.entity.EblanApplicationInfoEntity
import com.eblan.launcher.data.room.entity.EblanApplicationInfoTagCrossRefEntity
import com.eblan.launcher.data.room.entity.EblanApplicationInfoTagEntity
import com.eblan.launcher.data.room.entity.EblanIconPackInfoEntity
import com.eblan.launcher.data.room.entity.EblanShortcutConfigEntity
import com.eblan.launcher.data.room.entity.EblanShortcutInfoEntity
import com.eblan.launcher.data.room.entity.FolderEblanApplicationInfoEntity
import com.eblan.launcher.data.room.entity.FolderGridItemEntity
import com.eblan.launcher.data.room.entity.RecentEblanApplicationInfoEntity
import com.eblan.launcher.data.room.entity.SearchHistoryEntity
import com.eblan.launcher.data.room.entity.ShortcutConfigGridItemEntity
import com.eblan.launcher.data.room.entity.ShortcutInfoGridItemEntity
import com.eblan.launcher.data.room.entity.WidgetGridItemEntity
import com.eblan.launcher.data.room.migration.AutoMigration5To6
import com.eblan.launcher.data.room.migration.AutoMigration8To9
import com.eblan.launcher.data.room.migration.AutoMigration9To10
import com.eblan.launcher.data.room.migration.Migration18To19
import com.eblan.launcher.data.room.migration.Migration19To20
import com.eblan.launcher.data.room.migration.Migration20To21
import com.eblan.launcher.data.room.migration.Migration21To22
import com.eblan.launcher.data.room.migration.Migration22To23
import com.eblan.launcher.data.room.migration.Migration23To24
import com.eblan.launcher.data.room.migration.Migration24To25
import com.eblan.launcher.data.room.migration.Migration27To28

@Database(
    entities = [
        EblanApplicationInfoEntity::class,
        EblanAppWidgetProviderInfoEntity::class,
        EblanShortcutInfoEntity::class,
        ApplicationInfoGridItemEntity::class,
        WidgetGridItemEntity::class,
        ShortcutInfoGridItemEntity::class,
        FolderGridItemEntity::class,
        EblanIconPackInfoEntity::class,
        EblanShortcutConfigEntity::class,
        ShortcutConfigGridItemEntity::class,
        EblanApplicationInfoTagCrossRefEntity::class,
        EblanApplicationInfoTagEntity::class,
        FolderEblanApplicationInfoEntity::class,
        SearchHistoryEntity::class,
        RecentEblanApplicationInfoEntity::class,
        AiIconsEntity::class,
    ],
    version = EblanDatabase.DATABASE_VERSION,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(
            from = 4,
            to = 5,
        ),
        AutoMigration(
            from = 5,
            to = 6,
            spec = AutoMigration5To6::class,
        ),
        AutoMigration(
            from = 6,
            to = 7,
        ),
        AutoMigration(
            from = 8,
            to = 9,
            spec = AutoMigration8To9::class,
        ),
        AutoMigration(
            from = 9,
            to = 10,
            spec = AutoMigration9To10::class,
        ),
        AutoMigration(
            from = 10,
            to = 11,
        ),
        AutoMigration(
            from = 25,
            to = 26,
        ),
        AutoMigration(
            from = 26,
            to = 27,
        ),
    ],
)
internal abstract class EblanDatabase : RoomDatabase() {
    abstract fun applicationInfoGridItemDao(): ApplicationInfoGridItemDao

    abstract fun widgetGridItemDao(): WidgetGridItemDao

    abstract fun shortcutInfoGridItemDao(): ShortcutInfoGridItemDao

    abstract fun eblanApplicationInfoDao(): EblanApplicationInfoDao

    abstract fun eblanAppWidgetProviderInfoDao(): EblanAppWidgetProviderInfoDao

    abstract fun eblanShortcutInfoDao(): EblanShortcutInfoDao

    abstract fun folderGridItemDao(): FolderGridItemDao

    abstract fun eblanIconPackInfoDao(): EblanIconPackInfoDao

    abstract fun eblanShortcutConfigDao(): EblanShortcutConfigDao

    abstract fun shortcutConfigGridItemDao(): ShortcutConfigGridItemDao

    abstract fun eblanApplicationInfoTagCrossRefDao(): EblanApplicationInfoTagCrossRefDao

    abstract fun eblanApplicationInfoTagDao(): EblanApplicationInfoTagDao

    abstract fun folderEblanApplicationInfoDao(): FolderEblanApplicationInfoDao

    abstract fun fileReferenceDao(): FileReferenceDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    abstract fun recentEblanApplicationInfoDao(): RecentEblanApplicationInfoDao

    abstract fun aiIconsDao(): AiIconsDao

    companion object {
        const val DATABASE_VERSION = 28

        const val DATABASE_NAME = "Eblan.db"

        private val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            Migration18To19(),
            Migration19To20(),
            Migration20To21(),
            Migration21To22(),
            Migration22To23(),
            Migration23To24(),
            Migration24To25(),
            Migration27To28(),
        )

        private val DESTRUCTIVE_MIGRATION_START_VERSIONS: IntArray = (1..17).toList().toIntArray()

        fun create(
            context: Context,
            name: String,
        ): EblanDatabase = Room.databaseBuilder(
            context,
            EblanDatabase::class.java,
            name,
        ).addMigrations(*ALL_MIGRATIONS)
            .fallbackToDestructiveMigrationFrom(
                dropAllTables = true,
                *DESTRUCTIVE_MIGRATION_START_VERSIONS,
            ).build()
    }
}
