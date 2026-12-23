package com.gymlog.app.data.backup

import java.time.Instant

data class BackupExport(val json: String, val workoutCount: Int)

data class ImportPreview(val data: BackupData, val fileWorkouts: Int, val deviceWorkouts: Int)

class BackupService(
    private val store: BackupStore,
    private val onDataReplaced: () -> Unit,
    private val now: () -> Instant = Instant::now,
) {
    suspend fun export(appVersion: String): BackupExport {
        val data = store.readAll()
        return BackupExport(BackupCodec.encode(data, now(), appVersion), data.sessions.size)
    }

    suspend fun preview(text: String): ImportPreview {
        if (store.hasWorkoutInProgress()) throw BackupException.WorkoutInProgress()
        val data = BackupCodec.decode(text)
        return ImportPreview(data, fileWorkouts = data.sessions.size, deviceWorkouts = store.countSessions())
    }

    suspend fun import(preview: ImportPreview) {
        if (store.hasWorkoutInProgress()) throw BackupException.WorkoutInProgress()
        store.replaceAll(preview.data)
        onDataReplaced()
    }
}
