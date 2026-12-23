package com.gymlog.app.ui.settings

import com.gymlog.app.ui.i18n.tr
import com.gymlog.app.data.backup.BackupException
import com.gymlog.app.data.backup.ImportPreview
import java.time.LocalDate

fun backupFileName(date: LocalDate): String = "gymlog-backup-$date.json"

fun workoutCount(n: Int): String =
    if (com.gymlog.app.ui.i18n.isRussian()) "$n " + com.gymlog.app.ui.i18n.ruPlural(n, "тренировка", "тренировки", "тренировок")
    else if (n == 1) "1 workout" else "$n workouts"

fun backupErrorMessage(e: Throwable): String = when (e) {
    is BackupException.NotABackup -> tr("That file isn't a BodyLog backup.")
    is BackupException.NewerVersion -> tr("This backup was made by a newer BodyLog. Update BodyLog, then try again.")
    is BackupException.Corrupt -> tr("This backup is damaged and can't be imported.")
    is BackupException.WorkoutInProgress -> tr("Finish or discard your current workout first.")
    else -> tr("Couldn't read or write the file.")
}

fun importConfirmText(p: ImportPreview): String =
    "${tr("This device's ")}${workoutCount(p.deviceWorkouts)}${tr(" will be replaced by the file's ")}" +
        "${workoutCount(p.fileWorkouts)}. This can't be undone."
