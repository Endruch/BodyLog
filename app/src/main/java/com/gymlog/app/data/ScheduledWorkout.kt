package com.gymlog.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(
    tableName = "scheduled_workouts",
    foreignKeys = [
        ForeignKey(
            entity = Workout::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workoutId"), Index("date")]
)
data class ScheduledWorkout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val workoutId: Long,
)

data class ScheduledWithName(val id: Long, val date: LocalDate, val workoutId: Long, val name: String)

@Dao
interface ScheduledWorkoutDao {
    @Query("SELECT DISTINCT date FROM scheduled_workouts WHERE date BETWEEN :start AND :end")
    fun datesInRange(start: LocalDate, end: LocalDate): Flow<List<LocalDate>>

    @Query("""
        SELECT s.id, s.date, s.workoutId, w.name FROM scheduled_workouts s
        INNER JOIN workouts w ON w.id = s.workoutId
        WHERE s.date = :date ORDER BY s.id
    """)
    suspend fun forDate(date: LocalDate): List<ScheduledWithName>

    @Query("""
        SELECT s.id, s.date, s.workoutId, w.name FROM scheduled_workouts s
        INNER JOIN workouts w ON w.id = s.workoutId
        WHERE s.date >= :from ORDER BY s.date, s.id
    """)
    suspend fun upcoming(from: LocalDate): List<ScheduledWithName>

    @Query("SELECT COUNT(*) FROM scheduled_workouts WHERE date = :date AND workoutId = :workoutId")
    suspend fun count(date: LocalDate, workoutId: Long): Int

    @Insert
    suspend fun insert(item: ScheduledWorkout): Long

    @Query("DELETE FROM scheduled_workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM scheduled_workouts ORDER BY date")
    suspend fun all(): List<ScheduledWorkout>

    @Query("DELETE FROM scheduled_workouts")
    suspend fun deleteAll()

    @Query("DELETE FROM scheduled_workouts WHERE date >= :from")
    suspend fun deleteFrom(from: LocalDate): Int
}
