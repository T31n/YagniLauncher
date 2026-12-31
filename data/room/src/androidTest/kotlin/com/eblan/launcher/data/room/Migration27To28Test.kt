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

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eblan.launcher.data.room.migration.Migration27To28
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class Migration27To28Test {
    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        EblanDatabase::class.java,
    )

    private val testDatabase = "migration-test-27-to-28"

    private val gridItemTableNames = listOf(
        "ApplicationInfoGridItemEntity",
        "WidgetGridItemEntity",
        "ShortcutInfoGridItemEntity",
        "FolderGridItemEntity",
        "ShortcutConfigGridItemEntity",
    )

    @Test
    @Throws(IOException::class)
    fun migrate27To28() {
        helper.createDatabase(testDatabase, 27).use { db ->
            insertApplicationInfoGridItem(db)
            insertWidgetGridItem(db)
            insertShortcutInfoGridItem(db)
            insertFolderGridItem(db)
            insertShortcutConfigGridItem(db)
        }

        helper.runMigrationsAndValidate(
            testDatabase,
            28,
            true,
            Migration27To28(),
        ).use { db ->
            gridItemTableNames.forEach { tableName ->
                assertGridItemPreservedWithTextStyleDefaults(db, tableName)
            }
        }
    }

    private fun insertApplicationInfoGridItem(db: SupportSQLiteDatabase) {
        insertRow(
            db = db,
            tableName = "ApplicationInfoGridItemEntity",
            values = commonGridItemValues() + mapOf(
                "componentName" to "com.example.app/.MainActivity",
                "packageName" to "com.example.app",
                "label" to "Example",
                "index" to 5,
            ) + actionValues(),
        )
    }

    private fun insertWidgetGridItem(db: SupportSQLiteDatabase) {
        insertRow(
            db = db,
            tableName = "WidgetGridItemEntity",
            values = commonGridItemValues() + mapOf(
                "appWidgetId" to 9,
                "packageName" to "com.example.widget",
                "componentName" to "com.example.widget/.Provider",
                "minWidth" to 100,
                "minHeight" to 100,
                "resizeMode" to 1,
                "minResizeWidth" to 50,
                "minResizeHeight" to 50,
                "maxResizeWidth" to 200,
                "maxResizeHeight" to 200,
                "targetCellHeight" to 2,
                "targetCellWidth" to 2,
            ),
        )
    }

    private fun insertShortcutInfoGridItem(db: SupportSQLiteDatabase) {
        insertRow(
            db = db,
            tableName = "ShortcutInfoGridItemEntity",
            values = commonGridItemValues() + mapOf(
                "shortcutId" to "shortcut-id",
                "packageName" to "com.example.app",
                "shortLabel" to "Short",
                "longLabel" to "Long",
                "isEnabled" to 1,
                "index" to 5,
            ) + actionValues(),
        )
    }

    private fun insertFolderGridItem(db: SupportSQLiteDatabase) {
        insertRow(
            db = db,
            tableName = "FolderGridItemEntity",
            values = (commonGridItemValues() - "serialNumber") + mapOf(
                "label" to "Folder",
                "index" to 5,
            ) + actionValues(),
        )
    }

    private fun insertShortcutConfigGridItem(db: SupportSQLiteDatabase) {
        insertRow(
            db = db,
            tableName = "ShortcutConfigGridItemEntity",
            values = commonGridItemValues() + mapOf(
                "componentName" to "com.example.config/.Activity",
                "packageName" to "com.example.config",
                "index" to 5,
            ) + actionValues(),
        )
    }

    private fun insertRow(
        db: SupportSQLiteDatabase,
        tableName: String,
        values: Map<String, Any>,
    ) {
        val columnNames = values.keys.joinToString { columnName -> "`$columnName`" }
        val placeholders = values.keys.joinToString { "?" }

        db.execSQL(
            "INSERT INTO `$tableName` ($columnNames) VALUES ($placeholders)",
            values.values.toTypedArray(),
        )
    }

    private fun commonGridItemValues(): Map<String, Any> = mapOf(
        "id" to "grid-item-id",
        "associate" to "ASSOCIATE_TEST",
        "page" to 1,
        "startColumn" to 2,
        "startRow" to 3,
        "columnSpan" to 1,
        "rowSpan" to 1,
        "override" to 0,
        "serialNumber" to 7,
        "iconSize" to 40,
        "textColor" to "#FFFFFF",
        "textSize" to 18,
        "singleLineLabel" to 1,
        "horizontalAlignment" to "CENTER",
        "verticalArrangement" to "BOTTOM",
        "customTextColor" to 0,
        "backgroundColor" to "#000000",
        "customBackgroundColor" to 0,
        "padding" to 4,
        "cornerRadius" to 8,
        "layoutType" to "COLUMN",
        "horizontalArrangement" to "CENTER",
        "verticalAlignment" to "CENTER",
        "iconPadding" to 2,
        "textPadding" to 3,
    )

    private fun actionValues(): Map<String, Any> = listOf("doubleTap", "swipeUp", "swipeDown")
        .flatMap { actionPrefix ->
            listOf(
                "${actionPrefix}_eblanActionType" to "NONE",
                "${actionPrefix}_serialNumber" to 0,
                "${actionPrefix}_componentName" to "",
            )
        }
        .toMap()

    private fun assertGridItemPreservedWithTextStyleDefaults(
        db: SupportSQLiteDatabase,
        tableName: String,
    ) {
        db.query("SELECT * FROM `$tableName`").use { cursor ->
            assertTrue("Missing seeded row in $tableName", cursor.moveToFirst())

            assertEquals(18, cursor.getInt(cursor.getColumnIndexOrThrow("textSize")))
            assertEquals("#FFFFFF", cursor.getString(cursor.getColumnIndexOrThrow("textColor")))

            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("textBold")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("textItalic")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("textUnderline")))
            assertEquals(
                0.0,
                cursor.getDouble(cursor.getColumnIndexOrThrow("textLetterSpacing")),
                0.0,
            )
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("textLineHeight")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("textShadow")))
        }
    }
}
