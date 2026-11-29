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
package com.eblan.launcher.data.room.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    primaryKeys = ["componentName", "serialNumber"],
    foreignKeys = [
        ForeignKey(
            entity = FolderEblanApplicationInfoEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("folderId"),
    ],
)
data class EblanApplicationInfoEntity(
    val componentName: String,
    val serialNumber: Long,
    val packageName: String,
    val icon: String?,
    val label: String,
    val customIcon: String?,
    val customLabel: String?,
    @ColumnInfo(defaultValue = "0")
    val isHidden: Boolean,
    @ColumnInfo(defaultValue = "0")
    val firstInstallTime: Long,
    @ColumnInfo(defaultValue = "0")
    val lastUpdateTime: Long,
    @ColumnInfo(defaultValue = "0")
    val flags: Int,
    @ColumnInfo(defaultValue = "-1")
    val folderIndex: Int,
    @ColumnInfo(defaultValue = "NULL")
    val folderId: String?,
)
