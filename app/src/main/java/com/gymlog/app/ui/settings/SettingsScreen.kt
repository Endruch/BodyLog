package com.gymlog.app.ui.settings

import com.gymlog.app.ui.i18n.tr
import androidx.compose.foundation.layout.Row
import com.gymlog.app.data.backup.ZipBackups
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.backup.BackupService
import com.gymlog.app.data.backup.DataReplaced
import com.gymlog.app.data.backup.ImportPreview
import com.gymlog.app.service.RestTimerService
import com.gymlog.app.ui.workout.ActiveWorkoutStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val service = remember {
        BackupService(GymLogDatabase.getDatabase(context).backupDao(), onDataReplaced = {
            ActiveWorkoutStore.clear()
            DataReplaced.signal()

            val timer = RestTimerService.timerState.value
            if (timer.isRunning || timer.sessionId != null) RestTimerService.stop(context)
        })
    }
    val appVersion = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    var confirmDeleteExercises by remember { mutableStateOf(false) }

    var pickedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingImport by remember { mutableStateOf<ImportPreview?>(null) }
    var pendingArchive by remember { mutableStateOf<ZipBackups.ProgressArchive?>(null) }

    fun runBackupTask(work: suspend () -> String?) {
        busy = true
        scope.launch {
            val message = try {
                runToCompletion { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                backupErrorMessage(e)
            }
            busy = false
            message?.let { snackbar.showSnackbar(it) }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runBackupTask {
            val export = service.export(appVersion)
            openForOverwrite { mode -> context.contentResolver.openOutputStream(uri, mode) }
                ?.use { ZipBackups.exportProgress(context, export.json, it) }
                ?: throw IOException("could not open $uri")
            "${tr("Progress exported: ")}${workoutCount(export.workoutCount)}"
        }
    }

    val libraryExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runBackupTask {
            val n = openForOverwrite { mode -> context.contentResolver.openOutputStream(uri, mode) }
                ?.use { ZipBackups.exportLibrary(context, it) }
                ?: throw IOException("could not open $uri")
            "${tr("Exported ")}$n${tr(" exercises")}"
        }
    }

    val libraryImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runBackupTask {
            val bytes = context.contentResolver.openInputStream(uri)?.use { readBackupBytes(it) }
                ?: throw IOException("could not open $uri")
            val (added, updated) = ZipBackups.importLibrary(context, bytes)
            "${tr("Exercises: ")}$added${tr(" added, ")}$updated${tr(" updated")}"
        }
    }

    fun previewPicked(uri: Uri) = runBackupTask {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { readBackupBytes(it) }
                ?: throw IOException("could not open $uri")

            val archive = if (ZipBackups.isZip(bytes)) ZipBackups.readProgress(bytes) else null
            val preview = service.preview(archive?.backupJson ?: bytes.decodeToString())
            withContext(Dispatchers.Main) { pendingArchive = archive; pendingImport = preview }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) { pickedUri = null }
            throw e
        }
        null
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pickedUri = uri
        previewPicked(uri)
    }

    LaunchedEffect(Unit) {
        pickedUri?.let { if (pendingImport == null && !busy) previewPicked(it) }
    }

    fun launchPicker(launch: () -> Unit) {
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(tr("No file manager is available to pick a file.")) }
        }
    }

    BackHandler(enabled = busy) {}

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Settings")) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, enabled = !busy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppearanceSettings()
            HorizontalDivider()
            ProfileSettings()
            HorizontalDivider()
            Text(tr("Backup"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Exercise library"), style = MaterialTheme.typography.titleSmall)
            Text(
                tr("Exercises with descriptions and pictures. Download takes the library from GitHub Releases; importing adds new exercises and updates ") +
                    tr("ones with the same name; nothing is deleted."),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { launchPicker { libraryExportLauncher.launch("bodylog-exercises-${LocalDate.now()}.zip") } },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Export")) }
                OutlinedButton(
                    onClick = { launchPicker { libraryImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) } },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Import")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        runBackupTask {
                            val (added, updated) = try {
                                ZipBackups.importLibrary(context, com.gymlog.app.update.AppUpdater.downloadLibrary())
                            } catch (e: IOException) {
                                return@runBackupTask tr("Download failed. Check the internet and try again.")
                            }
                            "${tr("Exercises: ")}$added${tr(" added, ")}$updated${tr(" updated")}"
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Download")) }
                OutlinedButton(
                    onClick = { confirmDeleteExercises = true },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Delete")) }
            }
            if (confirmDeleteExercises) {
                AlertDialog(
                    onDismissRequest = { confirmDeleteExercises = false },
                    title = { Text(tr("Delete exercises?")) },
                    text = { Text(tr("Deletes all exercises with their pictures. Exercises used in workouts or history are kept.")) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDeleteExercises = false
                            runBackupTask {
                                val (deleted, kept) = ZipBackups.deleteUnused(context)
                                "${tr("Deleted: ")}$deleted${tr(", kept: ")}$kept"
                            }
                        }) { Text(tr("Delete")) }
                    },
                    dismissButton = { TextButton(onClick = { confirmDeleteExercises = false }) { Text(tr("Cancel")) } },
                )
            }
            Text(tr("Progress"), style = MaterialTheme.typography.titleSmall)
            Text(
                tr("Everything: workouts, history, plan, body weight, profile, progress photos and the ") +
                    tr("exercises they use. Importing replaces everything on this device."),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { launchPicker { exportLauncher.launch("bodylog-progress-${LocalDate.now()}.zip") } },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Export")) }
                OutlinedButton(

                    onClick = { launchPicker { importLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "application/octet-stream")) } },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Import")) }
            }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            var manualUpdate by remember { mutableStateOf<com.gymlog.app.update.AppUpdater.Release?>(null) }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val r = com.gymlog.app.update.AppUpdater.check(context)
                        if (r != null) manualUpdate = r else snackbar.showSnackbar(tr("You have the latest version."))
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Check for updates")) }
            manualUpdate?.let { r ->
                com.gymlog.app.update.UpdatePrompt(checkOnStart = false, manualRelease = r, onDismiss = { manualUpdate = null })
            }
            Text("BodyLog $appVersion", style = MaterialTheme.typography.bodySmall)
        }
    }

    pendingImport?.let { preview ->
        AlertDialog(
            onDismissRequest = { pendingImport = null; pickedUri = null },
            title = { Text(tr("Replace all data?")) },
            text = { Text(importConfirmText(preview)) },
            confirmButton = {
                TextButton(onClick = {
                    val archive = pendingArchive
                    pendingImport = null
                    pendingArchive = null
                    pickedUri = null
                    runBackupTask {
                        service.import(preview)
                        archive?.let { ZipBackups.applyProgressExtras(context, it) }
                        "${tr("Imported ")}${workoutCount(preview.fileWorkouts)}"
                    }
                }) { Text(tr("Replace")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null; pickedUri = null }) { Text(tr("Cancel")) }
            },
        )
    }
}
