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
import com.eblan.launcher.data.room.migration.Migration13To14
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class Migration13To14Test {
    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        EblanDatabase::class.java,
    )

    private val testDatabase = "migration-test"

    @Test
    @Throws(IOException::class)
    fun migrate13To14() {
        helper.createDatabase(testDatabase, 13).use { db ->
            db.execSQL(
                """
                INSERT INTO EblanApplicationInfoTagEntity (id, name)
                VALUES (1, 'Work')
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            testDatabase,
            14,
            true,
            Migration13To14(),
        ).use { db ->
            // 1. Verify existing data still exists
            db.query("SELECT * FROM EblanApplicationInfoTagEntity").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(cursor.getColumnIndexOrThrow("id")))
                assertEquals("Work", cursor.getString(cursor.getColumnIndexOrThrow("name")))
            }

            // 2. Verify duplicates are now allowed
            db.execSQL(
                """
                INSERT INTO EblanApplicationInfoTagEntity (name)
                VALUES ('Work')
                """.trimIndent(),
            )

            db.query(
                "SELECT COUNT(*) FROM EblanApplicationInfoTagEntity WHERE name = 'Work'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
        }
    }
}
