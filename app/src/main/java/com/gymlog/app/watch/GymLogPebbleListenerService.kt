package com.gymlog.app.watch

import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.SetStatus
import com.gymlog.app.data.WorkoutSessionDao
import com.gymlog.app.service.RestTimerService
import com.gymlog.app.ui.workout.ActiveWorkoutStore
import io.rebble.pebblekit2.client.BasePebbleListenerService
import io.rebble.pebblekit2.common.model.PebbleDictionaryItem
import io.rebble.pebblekit2.common.model.ReceiveResult
import io.rebble.pebblekit2.common.model.WatchIdentifier
import kotlinx.coroutines.launch
import java.util.UUID

class GymLogPebbleListenerService : BasePebbleListenerService() {
    override suspend fun onMessageReceived(
        watchappUUID: UUID,
        data: Map<UInt, PebbleDictionaryItem>,
        watch: WatchIdentifier,
    ): ReceiveResult {
        if (watchappUUID != WatchProtocol.WATCHAPP_UUID) return ReceiveResult.Ack
        val command = parseWatchCommand(data) ?: return ReceiveResult.Ack

        if (command == WatchCommand.EXTEND_REST) {
            try {
                RestTimerService.extend(applicationContext, WatchProtocol.REST_SECONDS)
            } catch (_: Exception) {
            }
            return ReceiveResult.Ack
        }

        val dao = ensureStoreLoaded()

        if (command == WatchCommand.NEXT_EXERCISE) {
            ActiveWorkoutStore.selectNextExercise()
            pushCurrentState()
            return ReceiveResult.Ack
        }

        val status = if (command == WatchCommand.EASY) SetStatus.EASY else SetStatus.HARD
        val completed = ActiveWorkoutStore.completeCurrentSet(dao, status) ?: return ReceiveResult.Ack

        try {
            RestTimerService.start(applicationContext, WatchProtocol.REST_SECONDS, completed.sessionId)
        } catch (_: Exception) {
        }
        PebbleBridge.pushContext(
            applicationContext,
            ActiveWorkoutStore.state.value?.watchContext(),
            WatchProtocol.REST_SECONDS,
            running = true,
        )
        return ReceiveResult.Ack
    }

    override fun onAppOpened(watchappUUID: UUID, watch: WatchIdentifier) {
        if (watchappUUID != WatchProtocol.WATCHAPP_UUID) return
        coroutineScope.launch {
            ensureStoreLoaded()
            pushCurrentState()
        }
    }

    private suspend fun ensureStoreLoaded(): WorkoutSessionDao {
        val db = GymLogDatabase.getDatabase(applicationContext)
        val dao = db.workoutSessionDao()
        if (ActiveWorkoutStore.state.value == null) {
            dao.getInProgressSession()?.let { ActiveWorkoutStore.load(dao, db.exerciseDao(), it.id) }
        }
        return dao
    }

    private fun pushCurrentState() {
        val timer = RestTimerService.timerState.value
        PebbleBridge.pushContext(
            applicationContext,
            ActiveWorkoutStore.state.value?.watchContext(),
            if (timer.isRunning) timer.remainingSeconds else 0,
            running = timer.isRunning,
        )
    }
}
