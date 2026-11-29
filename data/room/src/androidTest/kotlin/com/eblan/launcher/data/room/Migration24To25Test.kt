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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eblan.launcher.data.room.migration.Migration24To25
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class Migration24To25Test {
    private val testDatabase = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        EblanDatabase::class.java,
    )

    @Test
    @Throws(IOException::class)
    fun migrate24To25() {
        helper.createDatabase(testDatabase, 24).use { db ->
            db.execSQL(
                """
                INSERT INTO EblanApplicationInfoEntity (
                    componentName,
                    serialNumber,
                    packageName,
                    icon,
                    label,
                    customIcon,
                    customLabel,
                    isHidden,
                    lastUpdateTime,
                    flags,
                    folderIndex,
                    folderId
                ) VALUES (
                    'com.example.app/.MainActivity',
                    0,
                    'com.example.app',
                    'icon_path',
                    'Example',
                    NULL,
                    NULL,
                    0,
                    987654321,
                    1,
                    -1,
                    NULL
                )
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            testDatabase,
            25,
            true,
            Migration24To25(),
        ).use { db ->
            db.query("SELECT * FROM EblanApplicationInfoEntity WHERE componentName = 'com.example.app/.MainActivity'")
                .use { cursor ->
                    assertTrue(cursor.moveToFirst())

                    assertEquals(
                        "com.example.app/.MainActivity",
                        cursor.getString(cursor.getColumnIndexOrThrow("componentName")),
                    )
                    assertEquals(
                        0L,
                        cursor.getLong(cursor.getColumnIndexOrThrow("serialNumber")),
                    )
                    assertEquals(
                        "com.example.app",
                        cursor.getString(cursor.getColumnIndexOrThrow("packageName")),
                    )
                    assertEquals(
                        "icon_path",
                        cursor.getString(cursor.getColumnIndexOrThrow("icon")),
                    )
                    assertEquals(
                        "Example",
                        cursor.getString(cursor.getColumnIndexOrThrow("label")),
                    )
                    assertNull(
                        cursor.getString(cursor.getColumnIndexOrThrow("customIcon")),
                    )
                    assertNull(
                        cursor.getString(cursor.getColumnIndexOrThrow("customLabel")),
                    )
                    assertEquals(
                        0,
                        cursor.getInt(cursor.getColumnIndexOrThrow("isHidden")),
                    )
                    assertEquals(
                        0L,
                        cursor.getLong(cursor.getColumnIndexOrThrow("firstInstallTime")),
                    )
                    assertEquals(
                        987654321L,
                        cursor.getLong(cursor.getColumnIndexOrThrow("lastUpdateTime")),
                    )
                    assertEquals(
                        1,
                        cursor.getInt(cursor.getColumnIndexOrThrow("flags")),
                    )
                    assertEquals(
                        -1,
                        cursor.getInt(cursor.getColumnIndexOrThrow("folderIndex")),
                    )
                    assertNull(
                        cursor.getString(cursor.getColumnIndexOrThrow("folderId")),
                    )
                }
        }
    }
}
