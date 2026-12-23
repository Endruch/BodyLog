package com.gymlog.app.ui.workout

import com.gymlog.app.ui.i18n.tr
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gymlog.app.data.CardioFixedDimension
import com.gymlog.app.data.ExerciseSet
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.isCalisthenics
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.SessionStatus
import com.gymlog.app.data.SetStatus
import com.gymlog.app.data.WorkoutSession
import com.gymlog.app.data.displayName
import com.gymlog.app.data.suggestWeight
import com.gymlog.app.service.RestTimerService
import com.gymlog.app.watch.PebbleBridge
import com.gymlog.app.watch.WatchProtocol
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    workoutId: Long? = null,
    resumeSessionId: Long? = null,
    onFinish: () -> Unit,
    onDelete: () -> Unit = onFinish
) {
    val context = LocalContext.current
    val db = remember { GymLogDatabase.getDatabase(context) }
    val sessionDao = db.workoutSessionDao()
    val workoutDao = db.workoutDao()
    val exerciseDao = db.exerciseDao()
    val scope = rememberCoroutineScope()

    var sessionId by remember { mutableStateOf<Long?>(null) }
    val workoutState = remember { ActiveWorkoutState() }
    var isLoading by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }

    val timerState by RestTimerService.timerState.collectAsState()
    val showRestTimer = timerState.isRunning || (timerState.sessionId != null && timerState.remainingSeconds == 0)

    val activeStore by ActiveWorkoutStore.state.collectAsState()

    fun pushWatchContext() {
        val timer = RestTimerService.timerState.value
        val duration = if (timer.isRunning) timer.remainingSeconds else 0
        PebbleBridge.pushContext(context, ActiveWorkoutStore.state.value?.watchContext(), duration, timer.isRunning)
    }

    var selectedSetInfo by remember { mutableStateOf<SelectedSetInfo?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {  }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(workoutId, resumeSessionId) {
        if (resumeSessionId != null) {
            sessionId = resumeSessionId
            val sets = sessionDao.getSetsForSession(resumeSessionId)
            val exerciseIds = sets.map { it.exerciseId }.distinct()
            for (eid in exerciseIds) {
                val exercise = exerciseDao.getById(eid) ?: continue
                val exerciseSets = sets.filter { it.exerciseId == eid }
                workoutState.addExercise(exercise, exerciseSets)
            }
            isLoading = false
        } else if (workoutId != null) {
            val existingSession = sessionDao.getInProgressSession()
            if (existingSession != null) {
                sessionId = existingSession.id
                val existingSets = sessionDao.getSetsForSession(existingSession.id)
                val exerciseIds = existingSets.map { it.exerciseId }.distinct()
                for (eid in exerciseIds) {
                    val exercise = exerciseDao.getById(eid) ?: continue
                    val exerciseSets = existingSets.filter { it.exerciseId == eid }
                    workoutState.addExercise(exercise, exerciseSets)
                }
                isLoading = false
                return@LaunchedEffect
            }

            val workout = workoutDao.getById(workoutId) ?: return@LaunchedEffect
            val workoutExercises = workoutDao.getExercisesForWorkout(workoutId)

            val newSessionId = sessionDao.insert(
                WorkoutSession(
                    workoutId = workoutId,
                    date = LocalDate.now(),
                    status = SessionStatus.IN_PROGRESS,
                    startedAt = Instant.now()
                )
            )
            sessionId = newSessionId

            for (te in workoutExercises) {
                val exercise = exerciseDao.getById(te.exerciseId) ?: continue
                val lastSet = sessionDao.getLastCompletedSet(te.exerciseId)

                val suggestedWeight: Double? = if (exercise.isCalisthenics) {
                    0.0
                } else if (exercise.type == ExerciseType.WEIGHT) {
                    val lastSession = sessionDao.getLastSessionForExercise(te.exerciseId)
                    if (lastSession != null) {
                        val prevSets = sessionDao.getSetsForExercise(lastSession.id, te.exerciseId)
                        suggestWeight(prevSets, lastSession.date, incrementKg = exercise.weightIncrementKg) ?: te.targetWeightKg
                    } else {
                        te.targetWeightKg
                    }
                } else null

                val sets = mutableListOf<ExerciseSet>()
                for (setNum in 1..te.targetSets) {
                    val set = if (exercise.type == ExerciseType.WEIGHT) {
                        ExerciseSet(
                            sessionId = newSessionId,
                            exerciseId = exercise.id,
                            setNumber = setNum,
                            weightKg = suggestedWeight,
                            repsCompleted = te.targetReps,
                            status = SetStatus.PENDING
                        )
                    } else if (exercise.cardioFixedDimension != null) {
                        when (exercise.cardioFixedDimension) {
                            CardioFixedDimension.DISTANCE -> ExerciseSet(
                                sessionId = newSessionId,
                                exerciseId = exercise.id,
                                setNumber = setNum,
                                durationSec = lastSet?.durationSec,
                                status = SetStatus.PENDING
                            )
                            CardioFixedDimension.TIME -> ExerciseSet(
                                sessionId = newSessionId,
                                exerciseId = exercise.id,
                                setNumber = setNum,
                                distanceM = lastSet?.distanceM,
                                status = SetStatus.PENDING
                            )
                        }
                    } else {
                        ExerciseSet(
                            sessionId = newSessionId,
                            exerciseId = exercise.id,
                            setNumber = setNum,
                            distanceM = lastSet?.distanceM ?: te.targetDistanceM,
                            durationSec = lastSet?.durationSec ?: te.targetDurationSec,
                            status = SetStatus.PENDING
                        )
                    }
                    val insertedId = sessionDao.insertSet(set)
                    sets.add(set.copy(id = insertedId))
                }
                workoutState.addExercise(exercise, sets)
            }
            isLoading = false
        }
    }

    LaunchedEffect(isLoading, sessionId) {
        if (!isLoading) sessionId?.let {
            ActiveWorkoutStore.load(sessionDao, exerciseDao, it)
            val running = timerState.isRunning
            val duration = if (running) timerState.remainingSeconds else 0
            PebbleBridge.pushContext(context, ActiveWorkoutStore.state.value?.watchContext(), duration, running)
        }
    }
    LaunchedEffect(activeStore) {
        activeStore?.let { workoutState.syncFrom(it.orderedSets) }
    }
    LaunchedEffect(timerState.isRunning, timerState.endTimeMs) {
        if (sessionId == null) return@LaunchedEffect
        pushWatchContext()
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text(tr("Finish workout?")) },
            text = { Text(tr("Mark this workout as complete.")) },
            confirmButton = {
                TextButton(onClick = {
                    showFinishDialog = false
                    RestTimerService.stop(context)
                    ActiveWorkoutStore.clear()
                    scope.launch {
                        sessionId?.let { sid ->
                            val session = sessionDao.getById(sid)
                            if (session != null) {
                                sessionDao.update(
                                    session.copy(
                                        status = SessionStatus.COMPLETED,
                                        completedAt = Instant.now()
                                    )
                                )
                            }
                        }
                        onFinish()
                    }
                }) { Text(tr("Finish")) }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text(tr("Cancel")) }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(tr("Delete workout?")) },
            text = { Text(tr("This will permanently delete this workout and all its sets.")) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    RestTimerService.stop(context)
                    ActiveWorkoutStore.clear()
                    scope.launch {
                        sessionId?.let { sessionDao.deleteById(it) }
                        onDelete()
                    }
                }) { Text(tr("Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(tr("Cancel")) }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(tr("Active Workout")) },
                    actions = {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = tr("Delete workout"))
                        }
                    }
                )
            },
            bottomBar = {
                Column {
                    if (showRestTimer) {
                        RestTimerBottomBar(
                            remainingSeconds = timerState.remainingSeconds,
                            totalSeconds = timerState.totalSeconds,
                            onExtend = {
                                RestTimerService.extend(context, 90)
                            },
                            onDismiss = {
                                RestTimerService.stop(context)
                            }
                        )
                    }
                    Surface(tonalElevation = 3.dp) {
                        Button(
                            onClick = { showFinishDialog = true },

                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(16.dp),
                            enabled = sessionId != null
                        ) {
                            Text(tr("Finish Workout"))
                        }
                    }
                }
            }
        ) { padding ->
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = workoutState.exercises,
                    key = { it.id }
                ) { exercise ->
                    val sets = workoutState.getExerciseSets(exercise.id)
                        ?: return@items
                    CompactExerciseCard(
                        exercise = exercise,
                        sets = sets,
                        onSetTapped = { setIndex, set ->
                            selectedSetInfo = SelectedSetInfo(
                                exerciseId = exercise.id,
                                setIndex = setIndex,
                                set = set,
                                exerciseName = exercise.displayName(),
                                targetReps = set.repsCompleted
                            )
                        },
                        onWeightChangedForAll = { newWeight ->
                            val currentSets = workoutState.getExerciseSets(exercise.id) ?: return@CompactExerciseCard
                            scope.launch {
                                ActiveWorkoutStore.applyWeightToSets(sessionDao, currentSets, newWeight)
                                    .forEachIndexed { index, updated -> workoutState.updateSet(exercise.id, index, updated) }
                                pushWatchContext()
                            }
                        },
                        onSetUpdated = { setIndex, updatedSet ->
                            workoutState.updateSet(exercise.id, setIndex, updatedSet)
                            scope.launch { sessionDao.updateSet(updatedSet) }
                            ActiveWorkoutStore.applyExternalSetUpdate(updatedSet)
                            if (updatedSet.status != SetStatus.PENDING) {
                                sessionId?.let { RestTimerService.start(context, 90, it) }
                            } else {
                                pushWatchContext()
                            }
                        },
                        onAddSet = {
                            scope.launch {
                                val currentSets = workoutState.getExerciseSetsCopy(exercise.id)
                                val lastSet = currentSets.lastOrNull()
                                val newSet = if (exercise.cardioFixedDimension != null) {
                                    when (exercise.cardioFixedDimension) {
                                        CardioFixedDimension.DISTANCE -> ExerciseSet(
                                            sessionId = sessionId!!,
                                            exerciseId = exercise.id,
                                            setNumber = currentSets.size + 1,
                                            durationSec = lastSet?.durationSec,
                                            status = SetStatus.PENDING
                                        )
                                        CardioFixedDimension.TIME -> ExerciseSet(
                                            sessionId = sessionId!!,
                                            exerciseId = exercise.id,
                                            setNumber = currentSets.size + 1,
                                            distanceM = lastSet?.distanceM,
                                            status = SetStatus.PENDING
                                        )
                                    }
                                } else {
                                    ExerciseSet(
                                        sessionId = sessionId!!,
                                        exerciseId = exercise.id,
                                        setNumber = currentSets.size + 1,
                                        weightKg = lastSet?.weightKg,
                                        repsCompleted = lastSet?.repsCompleted,
                                        distanceM = lastSet?.distanceM,
                                        durationSec = lastSet?.durationSec,
                                        status = SetStatus.PENDING
                                    )
                                }
                                val insertedId = sessionDao.insertSet(newSet)
                                workoutState.addSet(exercise.id, newSet.copy(id = insertedId))
                                sessionId?.let { ActiveWorkoutStore.load(sessionDao, exerciseDao, it) }
                            }
                        }
                    )
                }
            }
        }

        selectedSetInfo?.let { info ->
            SetCompletionModal(
                info = info,
                onComplete = { status, reps ->
                    val updatedSet = info.set.copy(
                        status = status,
                        repsCompleted = reps
                    )
                    workoutState.updateSet(info.exerciseId, info.setIndex, updatedSet)
                    scope.launch { sessionDao.updateSet(updatedSet) }
                    ActiveWorkoutStore.applyExternalSetUpdate(updatedSet)

                    sessionId?.let { RestTimerService.start(context, 90, it) }

                    selectedSetInfo = null
                },
                onDismiss = { selectedSetInfo = null }
            )
        }
    }
}
