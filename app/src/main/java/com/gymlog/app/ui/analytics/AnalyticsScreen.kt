package com.gymlog.app.ui.analytics

import com.gymlog.app.ui.i18n.tr
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gymlog.app.data.BodyEntry
import com.gymlog.app.data.DoneSetRow
import com.gymlog.app.data.Exercise
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.UserPrefs
import com.gymlog.app.data.displayName
import com.gymlog.app.data.isCalisthenics
import com.gymlog.app.ui.exercises.ExerciseImage
import com.gymlog.app.data.imageKeyOrDefault
import com.gymlog.app.ui.settings.bmiCategory
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object BodyPhotos {
    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null), "photos").apply { mkdirs() }

    suspend fun import(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val name = "photo_${System.currentTimeMillis()}.jpg"
            context.contentResolver.openInputStream(uri)!!.use { input ->
                File(dir(context), name).outputStream().use { input.copyTo(it) }
            }
            name
        }.getOrNull()
    }

    fun load(context: Context, name: String, maxSide: Int): ImageBitmap? {
        val f = File(dir(context), name)
        if (!f.isFile) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxSide) s *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
    }
}

private val dayFmt get() = DateTimeFormatter.ofPattern("d MMM yyyy", com.gymlog.app.ui.i18n.appLocale())
private fun num(d: Double): String =
    if (d == d.toLong().toDouble()) d.toLong().toString() else String.format(Locale.US, "%.1f", d)

private data class Overview(
    val total: Int,
    val month: Int,
    val week: Int,
    val weekStreak: Int,
    val sets: Int,
    val reps: Int,
    val volumeKg: Double,
    val perWeek: List<Int>,
)

private fun overview(dates: List<LocalDate>, sets: List<DoneSetRow>, sessions: Int): Overview {
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val distinct = dates.toSet()
    val weeks = distinct.map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.toSet()

    var streak = 0
    var w = if (weekStart in weeks) weekStart else weekStart.minusWeeks(1)
    while (w in weeks) { streak++; w = w.minusWeeks(1) }
    val perWeek = (11 downTo 0).map { back ->
        val start = weekStart.minusWeeks(back.toLong())
        distinct.count { !it.isBefore(start) && it.isBefore(start.plusWeeks(1)) }
    }
    return Overview(
        total = sessions,
        month = distinct.count { it.year == today.year && it.month == today.month },
        week = distinct.count { !it.isBefore(weekStart) },
        weekStreak = streak,
        sets = sets.size,
        reps = sets.sumOf { it.repsCompleted ?: 0 },
        volumeKg = sets.sumOf { (it.weightKg ?: 0.0) * (it.repsCompleted ?: 0) },
        perWeek = perWeek,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(onExerciseClick: (Long) -> Unit) {
    val context = LocalContext.current
    val db = remember { GymLogDatabase.getDatabase(context) }
    val stats = db.statsDao()
    val bodyDao = db.bodyEntryDao()
    val scope = rememberCoroutineScope()

    val dates by stats.completedDates().collectAsState(initial = emptyList())
    val sessions by stats.completedCount().collectAsState(initial = 0)
    val sets by stats.doneSets().collectAsState(initial = emptyList())
    val exercises by db.exerciseDao().getAll().collectAsState(initial = emptyList())
    val body by bodyDao.getAll().collectAsState(initial = emptyList())
    val profile by UserPrefs.profile.collectAsState()

    val ov = remember(dates, sets, sessions) { overview(dates, sets, sessions) }
    val weights = body.filter { it.weightKg != null }
    val photos = body.filter { it.photoFile != null }
    val currentWeight = weights.lastOrNull()?.weightKg ?: profile.weightKg

    var showWeightDialog by remember { mutableStateOf(false) }
    var openPhoto by remember { mutableStateOf<BodyEntry?>(null) }
    var compare by remember { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            BodyPhotos.import(context, uri)?.let { name ->
                bodyDao.insert(BodyEntry(date = LocalDate.now(), photoFile = name, weightKg = null))
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(tr("Analytics")) }) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SectionCard(tr("Body")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile(tr("Weight"), currentWeight?.let { "${num(it)}${tr(" kg")}" } ?: "—", Modifier.weight(1f))
                        StatTile(tr("Height"), profile.heightCm?.let { "${num(it)}${tr(" cm")}" } ?: "—", Modifier.weight(1f))
                        val bmi = currentWeight?.let { w -> profile.heightCm?.takeIf { it > 0 }?.let { h -> w / ((h / 100) * (h / 100)) } }
                        StatTile(tr("BMI"), bmi?.let { String.format(Locale.US, "%.1f", it) } ?: "—", Modifier.weight(1f), bmi?.let { bmiCategory(it) })
                    }
                    val first = weights.firstOrNull()?.weightKg
                    if (first != null && currentWeight != null && weights.size > 1) {
                        val diff = currentWeight - first
                        Text(
                            "${tr("Since ")}${weights.first().date.format(dayFmt)}: ${if (diff > 0) "+" else ""}${num(diff)}${tr(" kg")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (weights.size >= 2) {
                        val producer = remember { CartesianChartModelProducer() }
                        LaunchedEffect(weights) {
                            producer.runTransaction { lineSeries { series(weights.map { it.weightKg!! }) } }
                        }
                        CartesianChartHost(
                            rememberCartesianChart(rememberLineCartesianLayer(), startAxis = VerticalAxis.rememberStart()),
                            producer,
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                        )
                    }
                    FilledTonalButton(onClick = { showWeightDialog = true }) {
                        Icon(Icons.Default.MonitorWeight, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Log weight"))
                    }
                    if (profile.age != null || profile.sex != null) {
                        Text(
                            listOfNotNull(
                                profile.age?.let { "$it ${tr("y.o.")}" },
                                when (profile.sex) { "M" -> tr("male"); "F" -> tr("female"); else -> null },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SectionCard(tr("Workouts")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile(tr("Total"), ov.total.toString(), Modifier.weight(1f))
                        StatTile(tr("This month"), ov.month.toString(), Modifier.weight(1f))
                        StatTile(tr("This week"), ov.week.toString(), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile(tr("Streak"), "${ov.weekStreak} ${tr("wk")}", Modifier.weight(1f))
                        StatTile(tr("Sets"), ov.sets.toString(), Modifier.weight(1f))
                        StatTile(tr("Reps"), ov.reps.toString(), Modifier.weight(1f))
                    }
                    if (ov.volumeKg > 0) {
                        Text(
                            "${tr("Total volume: ")}${num(ov.volumeKg)}${tr(" kg")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(tr("Workouts per week, last 12 weeks"), style = MaterialTheme.typography.labelMedium)
                    WeekBars(ov.perWeek)
                }
            }

            item {
                SectionCard(tr("Progress photos")) {
                    if (photos.isEmpty()) {
                        Text(
                            tr("Add a photo, say once a month, to see your changes."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(photos.reversed(), key = { it.id }) { p ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    PhotoThumb(p.photoFile!!, Modifier.size(110.dp, 146.dp).clickable { openPhoto = p })
                                    Text(p.date.format(dayFmt), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Add photo"))
                        }
                        if (photos.size >= 2) {
                            TextButton(onClick = { compare = true }) { Text(tr("Compare")) }
                        }
                    }
                }
            }

            if (exercises.isNotEmpty()) {
                item { Text(tr("Exercise progress"), style = MaterialTheme.typography.titleMedium) }
                items(exercises, key = { it.id }) { ex ->
                    ExerciseProgressRow(ex, sets.filter { it.exerciseId == ex.id }) { onExerciseClick(ex.id) }
                }
            }
        }
    }

    if (showWeightDialog) {
        var text by remember { mutableStateOf(currentWeight?.let { num(it) } ?: "") }
        val value = text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text(tr("Weight today")) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr("kg")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                TextButton(enabled = value != null, onClick = {
                    val v = value!!
                    scope.launch { bodyDao.insert(BodyEntry(date = LocalDate.now(), weightKg = v)) }
                    UserPrefs.setProfile(UserPrefs.profile.value.copy(weightKg = v))
                    showWeightDialog = false
                }) { Text(tr("Save")) }
            },
            dismissButton = { TextButton(onClick = { showWeightDialog = false }) { Text(tr("Cancel")) } },
        )
    }

    openPhoto?.let { p ->
        AlertDialog(
            onDismissRequest = { openPhoto = null },
            title = { Text(p.date.format(dayFmt)) },
            text = { PhotoThumb(p.photoFile!!, Modifier.fillMaxWidth().aspectRatio(0.75f), big = true) },
            confirmButton = { TextButton(onClick = { openPhoto = null }) { Text(tr("Close")) } },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        bodyDao.delete(p)
                        withContext(Dispatchers.IO) { File(BodyPhotos.dir(context), p.photoFile).delete() }
                    }
                    openPhoto = null
                }) { Text(tr("Delete")) }
            },
        )
    }

    if (compare && photos.size >= 2) {
        val a = photos.first()
        val b = photos.last()
        AlertDialog(
            onDismissRequest = { compare = false },
            title = { Text(tr("Before and after")) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(a, b).forEach { p ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                PhotoThumb(p.photoFile!!, Modifier.fillMaxWidth().aspectRatio(0.75f), big = true)
                                Text(p.date.format(dayFmt), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    val days = ChronoUnit.DAYS.between(a.date, b.date)
                    Text("${tr("Days between: ")}$days", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(onClick = { compare = false }) { Text(tr("Close")) } },
        )
    }
}

@Composable
private fun WeekBars(perWeek: List<Int>) {
    val max = (perWeek.maxOrNull() ?: 0).coerceAtLeast(1)
    val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val labelFmt = DateTimeFormatter.ofPattern("d.MM")
    Row(
        modifier = Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        perWeek.forEachIndexed { i, count ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (count > 0) Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((100f * count / max).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (count > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
                val start = weekStart.minusWeeks((perWeek.size - 1 - i).toLong())
                Text(
                    if ((perWeek.size - 1 - i) % 3 == 0) start.format(labelFmt) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.wrapContentWidth(unbounded = true),
                )
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PhotoThumb(name: String, modifier: Modifier, big: Boolean = false) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) { BodyPhotos.load(context, name, if (big) 1400 else 400) }
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
    }
}

@Composable
private fun ExerciseProgressRow(ex: Exercise, sets: List<DoneSetRow>, onClick: () -> Unit) {
    val sessions = sets.map { it.sessionId }.distinct().size
    val summary = when {
        sets.isEmpty() -> tr("No completed sets yet")
        ex.type == ExerciseType.CARDIO -> {
            val bestDist = sets.mapNotNull { it.distanceM }.maxOrNull()
            "${tr("Workouts: ")}$sessions" + (bestDist?.let { "${tr(" · best distance ")}${it}${tr(" m")}" } ?: "")
        }
        ex.isCalisthenics -> {
            val best = sets.mapNotNull { it.repsCompleted }.maxOrNull() ?: 0
            val lastDate = sets.maxOf { it.date }
            val last = sets.filter { it.date == lastDate }.mapNotNull { it.repsCompleted }.maxOrNull() ?: 0
            "${tr("Best: ")}$best${tr(" reps · last ")}$last${tr(" · workouts ")}$sessions"
        }
        else -> {
            val best = sets.mapNotNull { it.weightKg }.maxOrNull() ?: 0.0
            val lastDate = sets.maxOf { it.date }
            val last = sets.filter { it.date == lastDate }.mapNotNull { it.weightKg }.maxOrNull() ?: 0.0
            "${tr("Best: ")}${num(best)}${tr(" kg · last ")}${num(last)}${tr(" kg · workouts ")}$sessions"
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseImage(imageKey = ex.imageKeyOrDefault(), size = 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ex.displayName(), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
