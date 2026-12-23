package com.gymlog.app.ui.workout

import com.gymlog.app.data.ExerciseDao
import com.gymlog.app.data.ExerciseSet
import com.gymlog.app.data.SetStatus
import com.gymlog.app.data.WorkoutSession
import com.gymlog.app.data.WorkoutSessionDao
import com.gymlog.app.data.displayName
import com.gymlog.app.watch.WatchContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun firstPendingIndex(sets: List<ExerciseSet>): Int =
    sets.indexOfFirst { it.status == SetStatus.PENDING }

fun nextPendingExerciseId(sets: List<ExerciseSet>, currentExerciseId: Long?): Long? {
    val order = sets.map { it.exerciseId }.distinct()
    val pending = sets.filter { it.status == SetStatus.PENDING }.map { it.exerciseId }.toSet()
    val start = order.indexOf(currentExerciseId)
    return (1..order.size)
        .map { order[(start + it).mod(order.size)] }
        .firstOrNull { it in pending }
}

fun completeSet(set: ExerciseSet, status: SetStatus): ExerciseSet =
    set.copy(status = status)

private fun formatWeight(kg: Double?): String {
    if (kg == null) return ""
    return if (kg == kg.toLong().toDouble()) kg.toLong().toString() else kg.toString()
}

fun watchContextFor(
    exerciseName: String,
    set: ExerciseSet,
    positionInExercise: Int,
    countInExercise: Int,
): WatchContext {
    val w = formatWeight(set.weightKg)
    val target = if (w.isEmpty()) "${set.repsCompleted ?: 0} reps" else "${w}kg x ${set.repsCompleted ?: 0}"
    return WatchContext(
        exerciseName = exerciseName,
        targetText = target,
        setLabel = "Set $positionInExercise of $countInExercise",
    )
}

data class ActiveWorkoutSnapshot(
    val session: WorkoutSession,
    val orderedSets: List<ExerciseSet>,
    val exerciseNames: Map<Long, String>,

    val selectedExerciseId: Long? = null,
) {
    val currentIndex: Int
        get() = orderedSets.indexOfFirst { it.exerciseId == selectedExerciseId && it.status == SetStatus.PENDING }
            .takeIf { it >= 0 } ?: firstPendingIndex(orderedSets)
    val currentSet: ExerciseSet? get() = orderedSets.getOrNull(currentIndex)

    fun watchContext(): WatchContext? {
        val idx = currentIndex
        if (idx < 0) return null
        val set = orderedSets[idx]
        val forExercise = orderedSets.filter { it.exerciseId == set.exerciseId }
        val position = forExercise.indexOfFirst { it.id == set.id } + 1
        return watchContextFor(exerciseNames[set.exerciseId] ?: "", set, position, forExercise.size)
    }
}

object ActiveWorkoutStore {
    private val _state = MutableStateFlow<ActiveWorkoutSnapshot?>(null)
    val state: StateFlow<ActiveWorkoutSnapshot?> = _state.asStateFlow()

    suspend fun load(dao: WorkoutSessionDao, exerciseDao: ExerciseDao, sessionId: Long) {
        val session = dao.getById(sessionId) ?: return
        val sets = dao.getSetsForSession(sessionId)
        val names = sets.map { it.exerciseId }.distinct()
            .mapNotNull { id -> exerciseDao.getById(id)?.let { id to it.displayName() } }
            .toMap()
        val selected = _state.value?.takeIf { it.session.id == sessionId }?.selectedExerciseId
        _state.value = ActiveWorkoutSnapshot(session, sets, names, selected)
    }

    fun selectNextExercise() {
        val snap = _state.value ?: return
        val next = nextPendingExerciseId(snap.orderedSets, snap.currentSet?.exerciseId) ?: return
        _state.value = snap.copy(selectedExerciseId = next)
    }

    suspend fun completeCurrentSet(dao: WorkoutSessionDao, status: SetStatus): ExerciseSet? {
        val snap = _state.value ?: return null
        val idx = snap.currentIndex
        if (idx < 0) return null
        val updated = completeSet(snap.orderedSets[idx], status)
        dao.updateSet(updated)
        _state.value = snap.copy(
            orderedSets = snap.orderedSets.toMutableList().apply { this[idx] = updated },
        )
        return updated
    }

    suspend fun applyWeightToSets(
        dao: WorkoutSessionDao,
        sets: List<ExerciseSet>,
        weightKg: Double?,
    ): List<ExerciseSet> = sets.map { s ->
        s.copy(weightKg = weightKg).also {
            dao.updateSet(it)
            applyExternalSetUpdate(it)
        }
    }

    fun applyExternalSetUpdate(updated: ExerciseSet) {
        val snap = _state.value ?: return
        val i = snap.orderedSets.indexOfFirst { it.id == updated.id }
        if (i < 0) return

        val completedHere = snap.orderedSets[i].status == SetStatus.PENDING && updated.status != SetStatus.PENDING
        _state.value = snap.copy(
            orderedSets = snap.orderedSets.toMutableList().apply { this[i] = updated },
            selectedExerciseId = if (completedHere) updated.exerciseId else snap.selectedExerciseId,
        )
    }

    fun clear() {
        _state.value = null
    }
}
