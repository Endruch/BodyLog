package com.gymlog.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(tableName = "body_entries")
data class BodyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val weightKg: Double? = null,

    val photoFile: String? = null,
    @ColumnInfo(defaultValue = "")
    val note: String = "",
)

@Dao
interface BodyEntryDao {
    @Query("SELECT * FROM body_entries ORDER BY date ASC, id ASC")
    fun getAll(): Flow<List<BodyEntry>>

    @Insert
    suspend fun insert(entry: BodyEntry): Long

    @Delete
    suspend fun delete(entry: BodyEntry)

    @Query("DELETE FROM body_entries")
    suspend fun deleteAll()
}
