package com.gymlog.app.data

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class DoneSetRow(
    val date: LocalDate,
    val sessionId: Long,
    val exerciseId: Long,
    val weightKg: Double?,
    val repsCompleted: Int?,
    val distanceM: Int?,
    val durationSec: Int?,
)

data class RepsProgressEntry(val maxReps: Int, val date: LocalDate)

@Dao
interface StatsDao {
    @Query("SELECT DISTINCT date FROM workout_sessions WHERE status = 'COMPLETED' ORDER BY date ASC")
    fun completedDates(): Flow<List<LocalDate>>

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE status = 'COMPLETED'")
    fun completedCount(): Flow<Int>

    @Query("""
        SELECT ws.date, es.sessionId, es.exerciseId, es.weightKg, es.repsCompleted, es.distanceM, es.durationSec
        FROM exercise_sets es INNER JOIN workout_sessions ws ON es.sessionId = ws.id
        WHERE ws.status = 'COMPLETED' AND es.status IN ('EASY', 'HARD', 'PARTIAL')
        ORDER BY ws.date ASC
    """)
    fun doneSets(): Flow<List<DoneSetRow>>

    @Query("""
        SELECT MAX(es.repsCompleted) as maxReps, ws.date
        FROM exercise_sets es INNER JOIN workout_sessions ws ON es.sessionId = ws.id
        WHERE es.exerciseId = :exerciseId AND es.status IN ('EASY', 'HARD', 'PARTIAL') AND es.repsCompleted IS NOT NULL
        GROUP BY ws.date ORDER BY ws.date ASC
    """)
    suspend fun repsProgress(exerciseId: Long): List<RepsProgressEntry>
}
