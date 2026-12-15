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
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.eblan.launcher.data.room.entity.EblanApplicationInfoTagCrossRefEntity

@Dao
interface EblanApplicationInfoTagCrossRefDao {

    @Query("SELECT * FROM EblanApplicationInfoTagCrossRefEntity")
    suspend fun getEblanApplicationInfoTagCrossRefEntities(): List<EblanApplicationInfoTagCrossRefEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEblanApplicationInfoTagCrossRefEntity(entity: EblanApplicationInfoTagCrossRefEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEblanApplicationInfoTagCrossRefEntities(entities: List<EblanApplicationInfoTagCrossRefEntity>)

    @Query(
        """
        DELETE FROM EblanApplicationInfoTagCrossRefEntity
        WHERE componentName = :componentName
          AND serialNumber = :serialNumber
          AND id = :tagId
    """,
    )
    suspend fun deleteEblanApplicationInfoTagCrossRefEntity(
        componentName: String,
        serialNumber: Long,
        tagId: Long,
    )
}
