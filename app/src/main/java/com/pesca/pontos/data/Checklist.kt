package com.pesca.pontos.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Um check-list com nome próprio (ex.: "Pescaria no rio"). */
@Entity(tableName = "checklists")
data class Checklist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Um item de um check-list. [position] define a ordem. */
@Entity(
    tableName = "checklist_items",
    foreignKeys = [
        ForeignKey(entity = Checklist::class, parentColumns = ["id"], childColumns = ["checklistId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("checklistId")],
)
data class ChecklistItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val checklistId: Long,
    val text: String,
    val done: Boolean = false,
    val position: Int = 0,
)

/** Check-list com a contagem para a tela de lista. */
data class ChecklistSummary(
    val id: Long,
    val name: String,
    val updatedAt: Long,
    val total: Int,
    val done: Int,
)

@Dao
interface ChecklistDao {
    @Query(
        "SELECT c.id, c.name, c.updatedAt, COUNT(i.id) AS total, COALESCE(SUM(i.done), 0) AS done " +
            "FROM checklists c LEFT JOIN checklist_items i ON i.checklistId = c.id GROUP BY c.id ORDER BY c.updatedAt DESC"
    )
    fun observeSummaries(): Flow<List<ChecklistSummary>>

    @Query("SELECT * FROM checklists WHERE id = :id")
    fun observe(id: Long): Flow<Checklist?>

    @Query("SELECT * FROM checklists WHERE id = :id")
    suspend fun get(id: Long): Checklist?

    @Query("SELECT * FROM checklist_items WHERE checklistId = :id ORDER BY position, id")
    fun observeItems(id: Long): Flow<List<ChecklistItem>>

    @Query("SELECT * FROM checklist_items WHERE checklistId = :id ORDER BY position, id")
    suspend fun items(id: Long): List<ChecklistItem>

    @Query("SELECT * FROM checklists")
    suspend fun listAll(): List<Checklist>

    @Query("SELECT * FROM checklist_items")
    suspend fun listAllItems(): List<ChecklistItem>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM checklist_items WHERE checklistId = :id")
    suspend fun nextPosition(id: Long): Int

    @Insert suspend fun insert(c: Checklist): Long
    @Insert suspend fun insertItem(i: ChecklistItem): Long
    @Insert suspend fun insertAll(c: List<Checklist>)
    @Insert suspend fun insertItems(i: List<ChecklistItem>)
    @Update suspend fun update(c: Checklist)
    @Update suspend fun updateItem(i: ChecklistItem)
    @Update suspend fun updateItems(i: List<ChecklistItem>)

    @Query("DELETE FROM checklists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("UPDATE checklist_items SET done = 0 WHERE checklistId = :id")
    suspend fun uncheckAll(id: Long)

    @Query("UPDATE checklists SET updatedAt = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long = System.currentTimeMillis())

    @Query("DELETE FROM checklists")
    suspend fun deleteAll()

    @Query("DELETE FROM checklist_items")
    suspend fun deleteAllItems()
}
