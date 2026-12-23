package com.gymlog.app.ui.workout

import com.gymlog.app.ui.i18n.tr
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gymlog.app.data.imageKeyOrDefault
import com.gymlog.app.data.isTimed
import com.gymlog.app.data.localizedDescription
import com.gymlog.app.ui.exercises.ExerciseImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymlog.app.data.CardioFixedDimension
import com.gymlog.app.data.Exercise
import com.gymlog.app.data.ExerciseSet
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.SetStatus
import com.gymlog.app.data.displayName
import com.gymlog.app.ui.common.formatMMSS
import com.gymlog.app.ui.common.parseMMSS
import com.gymlog.app.data.isCalisthenics

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactExerciseCard(
    exercise: Exercise,
    sets: List<ExerciseSet>,
    onSetTapped: (Int, ExerciseSet) -> Unit,
    onWeightChangedForAll: (Double) -> Unit,
    onSetUpdated: (Int, ExerciseSet) -> Unit,
    onAddSet: () -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }
    val picture: @Composable () -> Unit = {
        Box(modifier = Modifier.clickable { showInfo = true }) {
            ExerciseImage(imageKey = exercise.imageKeyOrDefault(), size = 52.dp)
            Icon(
                Icons.Default.Info,
                contentDescription = tr("How to do it"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        if (exercise.type == ExerciseType.WEIGHT) {
            WeightExerciseContent(
                exercise = exercise,
                sets = sets,
                picture = picture,
                onSetTapped = onSetTapped,
                onWeightChangedForAll = onWeightChangedForAll,
                onAddSet = onAddSet
            )
        } else {
            Row(modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
                picture()
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    if (exercise.cardioFixedDimension != null) {
                        NewCardioExerciseContent(
                            exercise = exercise,
                            sets = sets,
                            fixedDimension = exercise.cardioFixedDimension,
                            onSetUpdated = onSetUpdated,
                            onAddSet = onAddSet
                        )
                    } else {
                        LegacyCardioExerciseContent(
                            exercise = exercise,
                            sets = sets,
                            onSetUpdated = onSetUpdated,
                            onAddSet = onAddSet
                        )
                    }
                }
            }
        }
    }
    if (showInfo) {
        ExerciseInfoDialog(exercise = exercise, onDismiss = { showInfo = false })
    }
}

private fun formatKg(kg: Double): String =
    if (kg == kg.toLong().toDouble()) kg.toLong().toString() else kg.toString()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightExerciseContent(
    exercise: Exercise,
    sets: List<ExerciseSet>,
    picture: @Composable () -> Unit,
    onSetTapped: (Int, ExerciseSet) -> Unit,
    onWeightChangedForAll: (Double) -> Unit,
    onAddSet: () -> Unit
) {
    val currentWeight = sets.firstOrNull()?.weightKg ?: 0.0
    val targetReps = sets.firstOrNull()?.repsCompleted ?: 0
    val timed = exercise.isTimed
    val summary = buildString {
        append("${sets.size} x $targetReps")
        if (timed) append(tr(" s"))
        if (!exercise.isCalisthenics) append(" · ${formatKg(currentWeight)}${tr(" kg")}")
    }

    Column(modifier = Modifier.padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            picture()
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    exercise.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!exercise.isCalisthenics) {
                IconButton(
                    onClick = {
                        onWeightChangedForAll((currentWeight - exercise.weightIncrementKg).coerceAtLeast(0.0))
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = tr("Decrease weight"), modifier = Modifier.size(20.dp))
                }
                Text(
                    formatKg(currentWeight),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { onWeightChangedForAll(currentWeight + exercise.weightIncrementKg) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = tr("Increase weight"), modifier = Modifier.size(20.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            sets.forEachIndexed { index, set ->
                SetCircleIndicator(
                    setNumber = index + 1,
                    status = set.status,
                    repsCompleted = set.repsCompleted,
                    onClick = { onSetTapped(index, set) }
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable(onClick = onAddSet),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = tr("Add set"), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun NewCardioExerciseContent(
    exercise: Exercise,
    sets: List<ExerciseSet>,
    fixedDimension: CardioFixedDimension,
    onSetUpdated: (Int, ExerciseSet) -> Unit,
    onAddSet: () -> Unit
) {
    Text(
        exercise.displayName(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(8.dp))

    sets.forEachIndexed { index, set ->
        NewCardioSetRow(
            set = set,
            setIndex = index + 1,
            fixedDimension = fixedDimension,
            onUpdate = { updated -> onSetUpdated(index, updated) }
        )
        if (index < sets.size - 1) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
    }

    TextButton(onClick = onAddSet) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(tr("Add Set"))
    }
}

@Composable
private fun LegacyCardioExerciseContent(
    exercise: Exercise,
    sets: List<ExerciseSet>,
    onSetUpdated: (Int, ExerciseSet) -> Unit,
    onAddSet: () -> Unit
) {
    Text(
        exercise.displayName(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(8.dp))

    sets.forEachIndexed { index, set ->
        LegacyCardioSetRow(
            set = set,
            setIndex = index + 1,
            onUpdate = { updated -> onSetUpdated(index, updated) }
        )
        if (index < sets.size - 1) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
    }

    TextButton(onClick = onAddSet) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(tr("Add Set"))
    }
}

@Composable
private fun NewCardioSetRow(
    set: ExerciseSet,
    setIndex: Int,
    fixedDimension: CardioFixedDimension,
    onUpdate: (ExerciseSet) -> Unit
) {
    var timeText by remember { mutableStateOf(formatMMSS(set.durationSec)) }
    var distanceText by remember { mutableStateOf(set.distanceM?.toString() ?: "") }

    LaunchedEffect(set.durationSec) {
        val newFormatted = formatMMSS(set.durationSec)
        if (newFormatted != timeText) timeText = newFormatted
    }
    LaunchedEffect(set.distanceM) {
        val newText = set.distanceM?.toString() ?: ""
        if (newText != distanceText) distanceText = newText
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "$setIndex",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(24.dp)
        )
        when (fixedDimension) {
            CardioFixedDimension.DISTANCE -> {
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { newValue ->
                        timeText = newValue
                        val parsed = parseMMSS(newValue)
                        if (parsed != null) {
                            onUpdate(set.copy(durationSec = parsed))
                        }
                    },
                    label = { Text("MM:SS") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            CardioFixedDimension.TIME -> {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { newValue ->
                        distanceText = newValue
                        val parsed = newValue.toIntOrNull()
                        if (parsed != null || newValue.isEmpty()) {
                            onUpdate(set.copy(distanceM = parsed))
                        }
                    },
                    label = { Text("m") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        CardioStatusButtons(
            status = set.status,
            onStatusChange = { status -> onUpdate(set.copy(status = status)) }
        )
    }
}

@Composable
private fun LegacyCardioSetRow(
    set: ExerciseSet,
    setIndex: Int,
    onUpdate: (ExerciseSet) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "${tr("Set ")}$setIndex",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(40.dp)
        )
        OutlinedTextField(
            value = set.distanceM?.toString() ?: "",
            onValueChange = { onUpdate(set.copy(distanceM = it.toIntOrNull())) },
            label = { Text("m") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        OutlinedTextField(
            value = set.durationSec?.toString() ?: "",
            onValueChange = { onUpdate(set.copy(durationSec = it.toIntOrNull())) },
            label = { Text("sec") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        CardioStatusButtons(
            status = set.status,
            onStatusChange = { status -> onUpdate(set.copy(status = status)) }
        )
    }
}

@Composable
private fun CardioStatusButtons(status: SetStatus, onStatusChange: (SetStatus) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        CardioStatusChip(
            selected = status == SetStatus.EASY,
            onClick = { onStatusChange(SetStatus.EASY) },
            icon = Icons.Default.ThumbUp,
            label = tr("Easy"),
            selectedColor = MaterialTheme.colorScheme.primary,
            selectedContentColor = MaterialTheme.colorScheme.onPrimary
        )
        CardioStatusChip(
            selected = status == SetStatus.HARD,
            onClick = { onStatusChange(SetStatus.HARD) },
            icon = Icons.Default.Whatshot,
            label = tr("Hard"),
            selectedColor = MaterialTheme.colorScheme.tertiary,
            selectedContentColor = MaterialTheme.colorScheme.onTertiary
        )
        CardioStatusChip(
            selected = status == SetStatus.FAILED,
            onClick = { onStatusChange(SetStatus.FAILED) },
            icon = Icons.Default.Close,
            label = tr("Fail"),
            selectedColor = MaterialTheme.colorScheme.error,
            selectedContentColor = MaterialTheme.colorScheme.onError
        )
    }
}

@Composable
private fun CardioStatusChip(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    selectedColor: Color,
    selectedContentColor: Color
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) selectedColor else Color.Transparent,
        contentColor = if (selected) selectedContentColor
            else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(14.dp))
            if (selected) {
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun ExerciseInfoDialog(exercise: Exercise, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.displayName()) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ExerciseImage(imageKey = exercise.imageKeyOrDefault(), size = 260.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    exercise.localizedDescription().ifBlank { tr("No description yet.") },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it")) } }
    )
}
