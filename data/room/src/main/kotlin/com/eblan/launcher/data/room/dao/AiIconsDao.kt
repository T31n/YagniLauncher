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
import androidx.room.Query
import androidx.room.Upsert
import com.eblan.launcher.data.room.entity.AiIconsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiIconsDao {
    @Query("SELECT * FROM AiIconsEntity ORDER BY createdAt DESC")
    fun getAiIconsEntitiesFlow(): Flow<List<AiIconsEntity>>

    @Query("SELECT * FROM AiIconsEntity ORDER BY createdAt DESC")
    suspend fun getAiIconsEntities(): List<AiIconsEntity>

    @Query("SELECT * FROM AiIconsEntity WHERE name = :name")
    suspend fun getAiIconsEntityByName(name: String): AiIconsEntity?

    @Upsert
    suspend fun upsertAiIconsEntity(entity: AiIconsEntity): Long

    @Delete
    suspend fun deleteAiIconsEntity(entity: AiIconsEntity)

    @Query("DELETE FROM AiIconsEntity WHERE name = :name")
    suspend fun deleteAiIconsEntityByName(name: String)
}
