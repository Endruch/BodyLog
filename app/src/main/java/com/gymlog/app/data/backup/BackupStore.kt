package com.gymlog.app.data.backup

interface BackupStore {
    suspend fun readAll(): BackupData

    suspend fun replaceAll(data: BackupData)

    suspend fun countSessions(): Int

    suspend fun hasWorkoutInProgress(): Boolean
}
