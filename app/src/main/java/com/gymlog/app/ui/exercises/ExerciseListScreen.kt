package com.gymlog.app.ui.exercises

import com.gymlog.app.ui.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import com.gymlog.app.data.CATEGORY_CALISTHENICS
import com.gymlog.app.data.CATEGORY_STRETCH
import com.gymlog.app.data.CATEGORY_WARMUP
import com.gymlog.app.data.ExerciseImages
import com.gymlog.app.data.imageKeyOrDefault
import com.gymlog.app.data.localizedDescription
import com.gymlog.app.data.localizedName
import com.gymlog.app.data.withLocalizedText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.gymlog.app.data.isCalisthenics
import com.gymlog.app.data.CardioFixedDimension
import com.gymlog.app.data.Exercise
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.displayName
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseListScreen(onExerciseClick: (Long) -> Unit) {
    val context = LocalContext.current
    val db = remember { GymLogDatabase.getDatabase(context) }
    val exerciseDao = db.exerciseDao()
    val exercises by exerciseDao.getAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<Exercise?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(tr("Exercises")) })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = tr("Add exercise"))
            }
        }
    ) { padding ->
        val weightExercises = exercises.filter { it.type == ExerciseType.WEIGHT && !it.isCalisthenics }
        val calisthenicsExercises = exercises.filter { it.category == CATEGORY_CALISTHENICS }
        val warmupExercises = exercises.filter { it.category == CATEGORY_WARMUP }
        val stretchExercises = exercises.filter { it.category == CATEGORY_STRETCH }
        val cardioExercises = exercises.filter { it.type == ExerciseType.CARDIO }

        if (exercises.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(tr("No exercises yet. Tap + to add one."))
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp)
            ) {
                listOf(
                    tr("Warm-up") to warmupExercises,
                    tr("Calisthenics") to calisthenicsExercises,
                    tr("Weight") to weightExercises,
                    tr("Stretching") to stretchExercises,
                ).forEach { (title, list) ->
                    if (list.isNotEmpty()) {
                        item(key = "header_$title") {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        items(list, key = { it.id }) { exercise ->
                            ExerciseRow(
                                exercise = exercise,
                                onClick = { onExerciseClick(exercise.id) },
                                onEdit = { editingExercise = exercise },
                                onDelete = { scope.launch { exerciseDao.delete(exercise) } }
                            )
                        }
                    }
                }
                if (cardioExercises.isNotEmpty()) {
                    item {
                        Text(
                            tr("Cardio"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    items(cardioExercises, key = { it.id }) { exercise ->
                        ExerciseRow(
                            exercise = exercise,
                            onClick = { onExerciseClick(exercise.id) },
                            onEdit = { editingExercise = exercise },
                            onDelete = { scope.launch { exerciseDao.delete(exercise) } }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog || editingExercise != null) {
        ExerciseDialog(
            existing = editingExercise,
            onDismiss = {
                showAddDialog = false
                editingExercise = null
            },
            onConfirm = { exercise ->
                scope.launch {
                    if (exercise.id != 0L) exerciseDao.update(exercise)
                    else exerciseDao.insert(exercise)
                }
                showAddDialog = false
                editingExercise = null
            }
        )
    }
}

@Composable
private fun ExerciseRow(
    exercise: Exercise,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExerciseImage(imageKey = exercise.imageKeyOrDefault(), size = 104.dp)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                exercise.displayName(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (exercise.localizedDescription().isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    exercise.localizedDescription(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(modifier = Modifier.align(Alignment.Top)) {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = tr("Menu"))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(tr("Edit")) },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text(tr("Delete")) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun ExerciseDialog(
    existing: Exercise? = null,
    onDismiss: () -> Unit,
    onConfirm: (Exercise) -> Unit
) {
    val isEdit = existing != null

    val initialFixedValueText = remember(existing) {
        val ex = existing ?: return@remember ""
        val v = ex.fixedValue ?: return@remember ""
        when (ex.cardioFixedDimension) {
            CardioFixedDimension.DISTANCE -> if (ex.distanceDisplayKm) (v / 1000).toString() else v.toString()
            CardioFixedDimension.TIME -> (v / 60).toString()
            null -> ""
        }
    }

    var name by remember { mutableStateOf(existing?.localizedName() ?: "") }
    var selectedType by remember { mutableStateOf(existing?.type ?: ExerciseType.WEIGHT) }
    var calisthenics by remember { mutableStateOf(existing?.isCalisthenics ?: false) }
    var descriptionText by remember { mutableStateOf(existing?.localizedDescription() ?: "") }
    var imageKey by remember { mutableStateOf(existing?.imageKeyOrDefault()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val key = imageKey ?: "img_${System.currentTimeMillis()}"
            scope.launch {
                if (ExerciseImages.importFromUri(context, key, uri)) imageKey = key
            }
        }
    }
    var fixedDimension by remember {
        mutableStateOf(existing?.cardioFixedDimension ?: CardioFixedDimension.DISTANCE)
    }
    var fixedValueText by remember { mutableStateOf(initialFixedValueText) }
    var distanceDisplayKm by remember { mutableStateOf(existing?.distanceDisplayKm ?: true) }
    var levelText by remember { mutableStateOf(existing?.level?.toString() ?: "") }
    var incrementText by remember { mutableStateOf(existing?.weightIncrementKg?.toString() ?: "2.5") }

    fun parsedIncrement(): Double? = incrementText.toDoubleOrNull()?.takeIf { it > 0 }

    fun buildExercise(): Exercise {
        val id = existing?.id ?: 0L
        if (selectedType == ExerciseType.WEIGHT) {
            return Exercise(
                id = id,
                name = existing?.name ?: "", nameEn = existing?.nameEn ?: "", descriptionEn = existing?.descriptionEn ?: "",
                type = ExerciseType.WEIGHT,
                weightIncrementKg = parsedIncrement() ?: 2.5,
                category = if (!calisthenics) null
                    else existing?.category?.takeIf { it != CATEGORY_CALISTHENICS } ?: CATEGORY_CALISTHENICS,
                description = existing?.description ?: "",
                imageKey = imageKey
            ).withLocalizedText(name.trim(), descriptionText.trim())
        }
        val rawValue = fixedValueText.toIntOrNull()
        val fixedValue = when {
            rawValue == null -> null
            fixedDimension == CardioFixedDimension.DISTANCE && distanceDisplayKm -> rawValue * 1000
            fixedDimension == CardioFixedDimension.TIME -> rawValue * 60
            else -> rawValue
        }
        return Exercise(
            id = id,
            name = existing?.name ?: "", nameEn = existing?.nameEn ?: "", descriptionEn = existing?.descriptionEn ?: "",
            type = ExerciseType.CARDIO,
            cardioFixedDimension = fixedDimension,
            fixedValue = fixedValue,
            level = levelText.toIntOrNull(),
            distanceDisplayKm = distanceDisplayKm,
            description = existing?.description ?: "",
            imageKey = imageKey
        ).withLocalizedText(name.trim(), descriptionText.trim())
    }

    val previewExercise = buildExercise()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) tr("Edit Exercise") else tr("Add Exercise")) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedType == ExerciseType.WEIGHT && !calisthenics,
                        onClick = { selectedType = ExerciseType.WEIGHT; calisthenics = false },
                        label = { Text(tr("Weight")) },
                        enabled = !isEdit || existing?.type == ExerciseType.WEIGHT
                    )
                    FilterChip(
                        selected = selectedType == ExerciseType.WEIGHT && calisthenics,
                        onClick = { selectedType = ExerciseType.WEIGHT; calisthenics = true },
                        label = { Text(tr("Calisthenics")) },
                        enabled = !isEdit || existing?.type == ExerciseType.WEIGHT
                    )
                    FilterChip(
                        selected = selectedType == ExerciseType.CARDIO,
                        onClick = { selectedType = ExerciseType.CARDIO; calisthenics = false },
                        label = { Text(tr("Cardio")) },
                        enabled = !isEdit
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExerciseImage(
                        imageKey = imageKey,
                        size = 64.dp,
                        modifier = Modifier.clickable {
                            pickImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(tr("Exercise name")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text(tr("Short description")) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == ExerciseType.WEIGHT && !calisthenics) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = incrementText,
                        onValueChange = { incrementText = it },
                        label = { Text(tr("Increment (kg)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = parsedIncrement() == null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (selectedType == ExerciseType.CARDIO) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        tr("Fixed dimension"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = fixedDimension == CardioFixedDimension.DISTANCE,
                            onClick = { fixedDimension = CardioFixedDimension.DISTANCE },
                            label = { Text(tr("Distance")) }
                        )
                        FilterChip(
                            selected = fixedDimension == CardioFixedDimension.TIME,
                            onClick = { fixedDimension = CardioFixedDimension.TIME },
                            label = { Text(tr("Time")) }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (fixedDimension == CardioFixedDimension.DISTANCE) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = fixedValueText,
                                onValueChange = { fixedValueText = it },
                                label = { Text(if (distanceDisplayKm) tr("Distance (km)") else tr("Distance (m)")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = distanceDisplayKm,
                                onClick = { distanceDisplayKm = true },
                                label = { Text("km") }
                            )
                            FilterChip(
                                selected = !distanceDisplayKm,
                                onClick = { distanceDisplayKm = false },
                                label = { Text("m") }
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = fixedValueText,
                            onValueChange = { fixedValueText = it },
                            label = { Text(tr("Duration (minutes)")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = levelText,
                        onValueChange = { levelText = it },
                        label = { Text(tr("Level (optional)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (name.isNotBlank() && fixedValueText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            previewExercise.displayName(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            val isValid = name.isNotBlank() && when (selectedType) {
                ExerciseType.WEIGHT -> calisthenics || parsedIncrement() != null
                ExerciseType.CARDIO -> fixedValueText.toIntOrNull() != null
            }
            TextButton(
                onClick = { onConfirm(buildExercise()) },
                enabled = isValid
            ) { Text(if (isEdit) tr("Save") else tr("Add")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
        }
    )
}
