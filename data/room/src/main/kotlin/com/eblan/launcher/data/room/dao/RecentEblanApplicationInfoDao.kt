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
package com.eblan.launcher.data.room.dao

import androidx.room.Dao
import androidx.room.Query
import com.eblan.launcher.data.room.entity.RecentEblanApplicationInfoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentEblanApplicationInfoDao {
    @Query("SELECT * FROM RecentEblanApplicationInfoEntity ORDER BY lastLaunchedTime DESC")
    fun getRecentEblanApplicationInfoEntitiesFlow(): Flow<List<RecentEblanApplicationInfoEntity>>

    @Query(
        """
        INSERT OR REPLACE INTO RecentEblanApplicationInfoEntity (componentName, serialNumber, lastLaunchedTime)
        SELECT componentName, serialNumber, :lastLaunchedTime
        FROM EblanApplicationInfoEntity
        WHERE componentName = :componentName AND serialNumber = :serialNumber
        """,
    )
    suspend fun recordAppLaunch(
        componentName: String,
        serialNumber: Long,
        lastLaunchedTime: Long,
    )

    @Query("DELETE FROM RecentEblanApplicationInfoEntity")
    suspend fun clearRecentEblanApplicationInfoEntities()
}
