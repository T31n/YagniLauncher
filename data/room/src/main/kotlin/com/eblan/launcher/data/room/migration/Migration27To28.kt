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

internal class Migration27To28 : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val gridItemEntityTableNames = listOf(
            "ApplicationInfoGridItemEntity",
            "WidgetGridItemEntity",
            "ShortcutInfoGridItemEntity",
            "FolderGridItemEntity",
            "ShortcutConfigGridItemEntity",
        )

        gridItemEntityTableNames.forEach { gridItemEntityTableName ->
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textBold` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textItalic` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textUnderline` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textLetterSpacing` REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textLineHeight` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$gridItemEntityTableName` ADD COLUMN `textShadow` INTEGER NOT NULL DEFAULT 0")
        }
    }
}
