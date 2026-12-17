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

internal class Migration22To23 : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `ApplicationInfoGridItemEntity` ADD COLUMN `backgroundColor` TEXT NOT NULL DEFAULT 'System'",
        )
        db.execSQL(
            "ALTER TABLE `WidgetGridItemEntity` ADD COLUMN `backgroundColor` TEXT NOT NULL DEFAULT 'System'",
        )
        db.execSQL(
            "ALTER TABLE `ShortcutInfoGridItemEntity` ADD COLUMN `backgroundColor` TEXT NOT NULL DEFAULT 'System'",
        )
        db.execSQL(
            "ALTER TABLE `FolderGridItemEntity` ADD COLUMN `backgroundColor` TEXT NOT NULL DEFAULT 'System'",
        )
        db.execSQL(
            "ALTER TABLE `ShortcutConfigGridItemEntity` ADD COLUMN `backgroundColor` TEXT NOT NULL DEFAULT 'System'",
        )
    }
}
