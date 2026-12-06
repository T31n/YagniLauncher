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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class AllMigrationsTest {
    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        EblanDatabase::class.java,
    )

    @Test
    @Throws(IOException::class)
    fun migrateFromEveryVersionToLatest() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        for (startVersion in 1 until EblanDatabase.DATABASE_VERSION) {
            val dbName = "migration-test-$startVersion"
            context.deleteDatabase(dbName)

            helper.createDatabase(dbName, startVersion).close()

            val database = EblanDatabase.create(
                context = context,
                name = dbName,
            )

            try {
                val sqliteDb = database.openHelper.writableDatabase
                assertEquals(
                    "Failed to migrate from version $startVersion to ${EblanDatabase.DATABASE_VERSION}",
                    EblanDatabase.DATABASE_VERSION,
                    sqliteDb.version,
                )
            } finally {
                database.close()
                context.deleteDatabase(dbName)
            }
        }
    }
}
