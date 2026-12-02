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
package com.eblan.launcher.data.repository.impl

import com.eblan.launcher.data.room.dao.RecentEblanApplicationInfoDao
import com.eblan.launcher.domain.model.search.RecentEblanApplicationInfo
import com.eblan.launcher.domain.repository.RecentEblanApplicationInfoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DefaultRecentEblanApplicationInfoRepository @Inject constructor(
    private val recentEblanApplicationInfoDao: RecentEblanApplicationInfoDao,
) : RecentEblanApplicationInfoRepository {
    override val recentEblanApplicationInfosFlow: Flow<List<RecentEblanApplicationInfo>> =
        recentEblanApplicationInfoDao.getRecentEblanApplicationInfoEntitiesFlow().map { entities ->
            entities.map { currentEntity ->
                RecentEblanApplicationInfo(
                    componentName = currentEntity.componentName,
                    serialNumber = currentEntity.serialNumber,
                    lastLaunchedTime = currentEntity.lastLaunchedTime,
                )
            }
        }

    override suspend fun recordAppLaunch(
        serialNumber: Long,
        componentName: String,
    ) {
        recentEblanApplicationInfoDao.recordAppLaunch(
            componentName = componentName,
            serialNumber = serialNumber,
            lastLaunchedTime = System.currentTimeMillis(),
        )
    }

    override suspend fun clearRecentEblanApplicationInfos() {
        recentEblanApplicationInfoDao.clearRecentEblanApplicationInfoEntities()
    }
}
