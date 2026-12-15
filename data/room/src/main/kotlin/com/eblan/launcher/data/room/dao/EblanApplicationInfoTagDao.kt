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
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.eblan.launcher.data.room.entity.EblanApplicationInfoTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EblanApplicationInfoTagDao {
    @Query("SELECT * FROM EblanApplicationInfoTagEntity ORDER BY name")
    fun getEblanApplicationInfoTagEntitiesFlow(): Flow<List<EblanApplicationInfoTagEntity>>

    @Query("SELECT * FROM EblanApplicationInfoTagEntity ORDER BY name")
    suspend fun getEblanApplicationInfoTagEntities(): List<EblanApplicationInfoTagEntity>

    @Insert
    suspend fun insertEblanApplicationInfoTagEntity(entity: EblanApplicationInfoTagEntity): Long

    @Update
    suspend fun updateEblanApplicationInfoTagEntity(entity: EblanApplicationInfoTagEntity)

    @Delete
    suspend fun deleteEblanApplicationInfoTagEntity(entity: EblanApplicationInfoTagEntity)

    @Query("DELETE FROM EblanApplicationInfoTagEntity")
    suspend fun deleteAllEblanApplicationInfoTagEntities()

    @Update
    suspend fun updateEblanApplicationInfoTagEntities(entities: List<EblanApplicationInfoTagEntity>)
}
