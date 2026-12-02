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
package com.eblan.launcher.data.room.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Migration25To26 : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `SearchHistoryEntity` (
                `normalizedQuery` TEXT NOT NULL,
                `query` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL,
                PRIMARY KEY(`normalizedQuery`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_SearchHistoryEntity_timestamp` ON `SearchHistoryEntity` (`timestamp`)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `RecentEblanApplicationInfoEntity` (
                `componentName` TEXT NOT NULL,
                `serialNumber` INTEGER NOT NULL,
                `lastLaunchedTime` INTEGER NOT NULL,
                PRIMARY KEY(`componentName`, `serialNumber`),
                FOREIGN KEY(`componentName`, `serialNumber`) REFERENCES `EblanApplicationInfoEntity`(`componentName`, `serialNumber`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_RecentEblanApplicationInfoEntity_componentName_serialNumber` ON `RecentEblanApplicationInfoEntity` (`componentName`, `serialNumber`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_RecentEblanApplicationInfoEntity_lastLaunchedTime` ON `RecentEblanApplicationInfoEntity` (`lastLaunchedTime`)",
        )
    }
}
