package me.rerere.rikkahub.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Conversation folder (assistant inner grouping).
 *
 * A folder belongs to a specific assistant (assistant_id), and conversations are associated with the folder via [ConversationEntity.folderId].
 * Room foreign keys are not used here. When deleting a folder, the Repository layer manually clears the folder_id of the belonging conversations,
 * to avoid accidentally deleting conversations due to cascade deletion, and to avoid the complexity of foreign key migrations.
 */
@Entity(
    tableName = "conversation_folder",
    indices = [Index(value = ["assistant_id"])]
)
data class FolderEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo("assistant_id")
    val assistantId: String,
    @ColumnInfo("name")
    val name: String,
    @ColumnInfo("sort_index", defaultValue = "0")
    val sortIndex: Int = 0,
    @ColumnInfo("create_at")
    val createAt: Long,
)
