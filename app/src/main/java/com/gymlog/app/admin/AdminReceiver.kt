package com.gymlog.app.admin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gymlog.app.data.CATEGORY_CALISTHENICS
import com.gymlog.app.data.CATEGORY_STRETCH
import com.gymlog.app.data.CATEGORY_WARMUP
import com.gymlog.app.data.Exercise
import com.gymlog.app.data.ExerciseImages
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.imageKeyOrDefault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import com.gymlog.app.data.ExerciseSet
import com.gymlog.app.data.ScheduledWorkout
import com.gymlog.app.data.Workout
import com.gymlog.app.data.WorkoutExercise
import com.gymlog.app.data.SessionStatus
import com.gymlog.app.data.SetStatus
import com.gymlog.app.data.WorkoutSession
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

class AdminReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            val result = runCatching { handle(app, intent) }
                .getOrElse { "{\"ok\":false,\"error\":${JsonPrimitive(it.toString())}}" }
            File(app.getExternalFilesDir(null), "admin_result.json").writeText(result)
            pending.resultCode = 0
            pending.resultData = result
            pending.finish()
        }
    }

    private suspend fun handle(context: Context, intent: Intent): String {
        listOf("images", "photos", "restore", "export").forEach { java.io.File(context.getExternalFilesDir(null), it).mkdirs() }
        val dao = GymLogDatabase.getDatabase(context).exerciseDao()
        fun category(): String? = when (intent.getStringExtra("cat")?.lowercase()) {
            null, "", "calisthenics" -> CATEGORY_CALISTHENICS
            "warmup" -> CATEGORY_WARMUP
            "stretch" -> CATEGORY_STRETCH
            else -> null
        }
        return when (val cmd = intent.getStringExtra("cmd")) {
            "add" -> {
                val name = intent.getStringExtra("name")?.trim().orEmpty()
                require(name.isNotEmpty()) { "name is required" }
                val id = dao.insert(
                    Exercise(
                        name = name,
                        type = if (intent.getStringExtra("cat") == "cardio") ExerciseType.CARDIO else ExerciseType.WEIGHT,
                        category = category(),
                        description = intent.getStringExtra("desc")?.trim().orEmpty(),
                        nameEn = intent.getStringExtra("name_en")?.trim().orEmpty(),
                        descriptionEn = intent.getStringExtra("desc_en")?.trim().orEmpty(),
                        imageKey = intent.getStringExtra("image"),
                        weightIncrementKg = intent.getStringExtra("increment")?.toDoubleOrNull() ?: 2.5
                    )
                )
                ExerciseImages.notifyChanged()
                ok("added", id)
            }
            "update" -> {
                val id = intent.getLongExtra("id", -1)
                val ex = requireNotNull(dao.getById(id)) { "no exercise with id $id" }
                dao.update(
                    ex.copy(
                        name = intent.getStringExtra("name")?.trim() ?: ex.name,
                        description = intent.getStringExtra("desc")?.trim() ?: ex.description,
                        nameEn = intent.getStringExtra("name_en")?.trim() ?: ex.nameEn,
                        descriptionEn = intent.getStringExtra("desc_en")?.trim() ?: ex.descriptionEn,
                        category = if (intent.hasExtra("cat")) category() else ex.category,
                        imageKey = intent.getStringExtra("image") ?: ex.imageKey
                    )
                )
                ExerciseImages.notifyChanged()
                ok("updated", id)
            }
            "delete" -> {
                val id = intent.getLongExtra("id", -1)
                val ex = requireNotNull(dao.getById(id)) { "no exercise with id $id" }
                dao.delete(ex)
                ExerciseImages.notifyChanged()
                ok("deleted", id)
            }
            "list" -> {
                val all = dao.getAll().first()
                buildJsonObject {
                    put("ok", true)
                    put("images_dir", ExerciseImages.dir(context).path)
                    put("exercises", JsonArray(all.map { ex ->
                        buildJsonObject {
                            put("id", ex.id)
                            put("name", ex.name)
                            put("type", ex.type.name)
                            put("category", ex.category)
                            put("desc", ex.description)
                            put("name_en", ex.nameEn)
                            put("desc_en", ex.descriptionEn)
                            put("image", ex.imageKeyOrDefault())
                            put("has_image", ExerciseImages.fileFor(context, ex.imageKeyOrDefault()) != null)
                        }
                    }))
                }.toString()
            }
            "add_session" -> addSession(context, intent.getStringExtra("json") ?: error("json is required"))
            "delete_session" -> {
                val id = intent.getLongExtra("id", -1)
                val db = GymLogDatabase.getDatabase(context)
                requireNotNull(db.workoutSessionDao().getById(id)) { "no session with id $id" }
                db.workoutSessionDao().deleteById(id)
                ok("session_deleted", id)
            }
            "list_sessions" -> {
                val db = GymLogDatabase.getDatabase(context)
                val rows = db.query(
                    "SELECT id, date, status, workoutId FROM workout_sessions ORDER BY date DESC, id DESC LIMIT 100",
                    null
                )
                val list = mutableListOf<kotlinx.serialization.json.JsonObject>()
                rows.use { c ->
                    while (c.moveToNext()) {
                        val sid = c.getLong(0)
                        val sets = db.workoutSessionDao().getSetsForSession(sid)
                        list += buildJsonObject {
                            put("id", sid)
                            put("date", c.getString(1))
                            put("status", c.getString(2))
                            put("sets", sets.size)
                            put("exercises", sets.map { it.exerciseId }.distinct().size)
                        }
                    }
                }
                buildJsonObject { put("ok", true); put("sessions", JsonArray(list)) }.toString()
            }
            "add_workout" -> addWorkout(context, intent.getStringExtra("json") ?: error("json is required"))
            "schedule" -> schedule(context, intent.getStringExtra("json") ?: error("json is required"))
            "unschedule_from" -> {
                val from = LocalDate.parse(intent.getStringExtra("date") ?: error("date is required"))
                val n = GymLogDatabase.getDatabase(context).scheduledWorkoutDao().deleteFrom(from)
                buildJsonObject { put("ok", true); put("removed", n) }.toString()
            }
            "list_workouts" -> {
                val db = GymLogDatabase.getDatabase(context)
                val workouts = db.workoutDao().getAll().first()
                val planned = db.scheduledWorkoutDao().upcoming(LocalDate.now().minusDays(1))
                buildJsonObject {
                    put("ok", true)
                    put("workouts", JsonArray(workouts.map { w ->
                        buildJsonObject {
                            put("id", w.id); put("name", w.name)
                            put("exercises", db.workoutDao().getExercisesForWorkout(w.id).size)
                        }
                    }))
                    put("planned", JsonArray(planned.map { p ->
                        buildJsonObject { put("id", p.id); put("date", p.date.toString()); put("workout", p.name) }
                    }))
                }.toString()
            }
            "report" -> report(context, intent.getStringExtra("from"))
            "restore_db" -> restoreDb(context)
            "import_library" -> {
                val f = java.io.File(context.getExternalFilesDir(null), "restore/library.zip")
                val (added, updated) = com.gymlog.app.data.backup.ZipBackups.importLibrary(context, f.readBytes())
                buildJsonObject { put("ok", true); put("added", added); put("updated", updated) }.toString()
            }
            "export_db" -> exportDb(context)
            "refresh" -> {
                ExerciseImages.notifyChanged()
                ok("refreshed", null)
            }
            else -> error("unknown cmd: $cmd")
        }
    }

    private suspend fun addSession(context: Context, text: String): String {
        val db = GymLogDatabase.getDatabase(context)
        val root = Json.parseToJsonElement(text).jsonObject
        val date = LocalDate.parse(root["date"]!!.jsonPrimitive.content)
        val time = root["time"]?.jsonPrimitive?.contentOrNull?.let { LocalTime.parse(it) } ?: LocalTime.of(18, 0)
        val zone = ZoneId.systemDefault()
        val started = date.atTime(time).atZone(zone).toInstant()
        val workoutRef = root["workout"]?.jsonPrimitive
        val workoutId = workoutRef?.longOrNull ?: workoutRef?.contentOrNull?.let { name ->
            db.workoutDao().getAll().first().firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
        }
        val allExercises = db.exerciseDao().getAll().first()
        val items = root["exercises"]!!.jsonArray.map { it.jsonObject }

        val resolved = items.map { item ->
            val ex = item["id"]?.jsonPrimitive?.longOrNull?.let { id -> allExercises.firstOrNull { it.id == id } }
                ?: item["name"]?.jsonPrimitive?.contentOrNull?.let { n ->
                    allExercises.firstOrNull { it.name.trim().equals(n.trim(), ignoreCase = true) }
                }
                ?: error("unknown exercise: $item")
            ex to item["sets"]!!.jsonArray.map { it.jsonObject }
        }
        val totalSec = resolved.sumOf { (_, sets) -> sets.sumOf { it["sec"]?.jsonPrimitive?.intOrNull ?: 90 } }
        val sessionId = db.workoutSessionDao().insert(
            WorkoutSession(
                workoutId = workoutId,
                date = date,
                status = SessionStatus.COMPLETED,
                startedAt = started,
                completedAt = started.plusSeconds((root["minutes"]?.jsonPrimitive?.longOrNull?.times(60)) ?: totalSec.toLong())
            )
        )
        val sets = resolved.flatMap { (ex, sets) ->
            sets.mapIndexed { i, s ->
                ExerciseSet(
                    sessionId = sessionId,
                    exerciseId = ex.id,
                    setNumber = i + 1,
                    weightKg = s["kg"]?.jsonPrimitive?.doubleOrNull ?: if (ex.type == ExerciseType.WEIGHT) 0.0 else null,
                    repsCompleted = s["reps"]?.jsonPrimitive?.intOrNull,
                    distanceM = s["m"]?.jsonPrimitive?.intOrNull,
                    durationSec = s["sec"]?.jsonPrimitive?.intOrNull,
                    status = s["status"]?.jsonPrimitive?.contentOrNull?.let { SetStatus.valueOf(it.uppercase()) }
                        ?: SetStatus.EASY
                )
            }
        }
        db.workoutSessionDao().insertSets(sets)
        return buildJsonObject {
            put("ok", true); put("action", "session_added"); put("id", sessionId); put("sets", sets.size)
        }.toString()
    }

    private suspend fun findExercise(db: GymLogDatabase, item: kotlinx.serialization.json.JsonObject): Exercise {
        val all = db.exerciseDao().getAll().first()
        return item["id"]?.jsonPrimitive?.longOrNull?.let { id -> all.firstOrNull { it.id == id } }
            ?: item["name"]?.jsonPrimitive?.contentOrNull?.let { n ->
                all.firstOrNull { it.name.trim().equals(n.trim(), ignoreCase = true) }
            }
            ?: error("unknown exercise: $item")
    }

    private suspend fun addWorkout(context: Context, text: String): String {
        val db = GymLogDatabase.getDatabase(context)
        val root = Json.parseToJsonElement(text).jsonObject
        val name = root["name"]!!.jsonPrimitive.content.trim()
        val items = root["exercises"]!!.jsonArray.map { it.jsonObject }
        val resolved = items.map { findExercise(db, it) to it }
        val dao = db.workoutDao()
        val existing = dao.getAll().first().firstOrNull { it.name == name }
        val workoutId = existing?.id ?: dao.insert(Workout(name = name))
        val entries = resolved.mapIndexed { i, (ex, it) ->
            WorkoutExercise(
                workoutId = workoutId,
                exerciseId = ex.id,
                targetSets = it["sets"]?.jsonPrimitive?.intOrNull ?: 3,
                targetReps = it["reps"]?.jsonPrimitive?.intOrNull,
                targetWeightKg = it["kg"]?.jsonPrimitive?.doubleOrNull
                    ?: if (ex.type == ExerciseType.WEIGHT) 0.0 else null,
                targetDistanceM = it["m"]?.jsonPrimitive?.intOrNull,
                targetDurationSec = it["sec"]?.jsonPrimitive?.intOrNull,
                sortOrder = i
            )
        }
        dao.replaceExercises(workoutId, entries)
        return buildJsonObject {
            put("ok", true); put("action", if (existing != null) "workout_replaced" else "workout_added")
            put("id", workoutId); put("exercises", entries.size)
        }.toString()
    }

    private suspend fun schedule(context: Context, text: String): String {
        val db = GymLogDatabase.getDatabase(context)
        val root = Json.parseToJsonElement(text).jsonObject
        val ref = root["workout"]!!.jsonPrimitive
        val workouts = db.workoutDao().getAll().first()
        val workout = ref.longOrNull?.let { id -> workouts.firstOrNull { it.id == id } }
            ?: workouts.firstOrNull { it.name.equals(ref.content.trim(), ignoreCase = true) }
            ?: error("unknown workout: ${ref.content}")
        val dates = root["dates"]?.jsonArray?.map { LocalDate.parse(it.jsonPrimitive.content) } ?: run {
            val weekday = java.time.DayOfWeek.of(root["weekday"]!!.jsonPrimitive.intOrNull!!)
            val from = root["from"]?.jsonPrimitive?.contentOrNull?.let { LocalDate.parse(it) } ?: LocalDate.now()
            val first = from.with(java.time.temporal.TemporalAdjusters.nextOrSame(weekday))
            (0 until (root["weeks"]?.jsonPrimitive?.intOrNull ?: 8)).map { first.plusWeeks(it.toLong()) }
        }
        val dao = db.scheduledWorkoutDao()
        var added = 0
        for (d in dates) {
            if (dao.count(d, workout.id) == 0) { dao.insert(ScheduledWorkout(date = d, workoutId = workout.id)); added++ }
        }
        return buildJsonObject {
            put("ok", true); put("action", "scheduled"); put("workout", workout.name); put("added", added)
            put("first", dates.minOrNull()?.toString()); put("last", dates.maxOrNull()?.toString())
        }.toString()
    }

    private suspend fun report(context: Context, fromText: String?): String {
        val db = GymLogDatabase.getDatabase(context)
        val from = fromText?.let { LocalDate.parse(it) } ?: LocalDate.now().minusDays(14)
        val exercises = db.exerciseDao().getAll().first().associateBy { it.id }
        val ids = mutableListOf<Long>()
        db.query("SELECT id FROM workout_sessions WHERE date >= ? ORDER BY date, id", arrayOf(from.toString())).use { c ->
            while (c.moveToNext()) ids += c.getLong(0)
        }
        val sessions = ids.mapNotNull { db.workoutSessionDao().getById(it) }.map { s ->
            val sets = db.workoutSessionDao().getSetsForSession(s.id)
            buildJsonObject {
                put("id", s.id)
                put("date", s.date.toString())
                put("status", s.status.name)
                put("workout", s.workoutId?.let { db.workoutDao().getById(it)?.name })
                s.completedAt?.let { end -> put("minutes", java.time.Duration.between(s.startedAt, end).toMinutes()) }
                put("exercises", JsonArray(sets.groupBy { it.exerciseId }.map { (exId, list) ->
                    buildJsonObject {
                        put("name", exercises[exId]?.name ?: "#$exId")
                        put("sets", JsonArray(list.map { st ->
                            buildJsonObject {
                                st.repsCompleted?.let { put("reps", it) }
                                st.weightKg?.takeIf { it > 0 }?.let { put("kg", it) }
                                st.durationSec?.let { put("sec", it) }
                                st.distanceM?.let { put("m", it) }
                                put("status", st.status.name)
                            }
                        }))
                    }
                }))
            }
        }
        val body = db.bodyEntryDao().getAll().first().filter { !it.date.isBefore(from) && it.weightKg != null }
        return buildJsonObject {
            put("ok", true)
            put("from", from.toString())
            put("sessions", JsonArray(sessions))
            put("body_weight", JsonArray(body.map { buildJsonObject { put("date", it.date.toString()); put("kg", it.weightKg) } }))
        }.toString()
    }

    private fun exportDb(context: Context): String {
        val db = GymLogDatabase.getDatabase(context)
        db.query("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
        val out = java.io.File(context.getExternalFilesDir(null), "export").apply { mkdirs() }
        context.getDatabasePath("gymlog_database").copyTo(java.io.File(out, "gymlog_database"), overwrite = true)
        val prefs = java.io.File(context.applicationInfo.dataDir, "shared_prefs/user_prefs.xml")
        if (prefs.isFile) prefs.copyTo(java.io.File(out, "user_prefs.xml"), overwrite = true)
        return buildJsonObject { put("ok", true); put("action", "exported"); put("dir", out.path) }.toString()
    }

    private fun restoreDb(context: Context): String {
        val src = java.io.File(context.getExternalFilesDir(null), "restore")
        val db = java.io.File(src, "gymlog_database")
        require(db.isFile) { "push gymlog_database to ${src.path} first" }
        GymLogDatabase.getDatabase(context).close()
        val dest = context.getDatabasePath("gymlog_database")
        dest.parentFile?.mkdirs()
        listOf("", "-wal", "-shm", "-journal").forEach { java.io.File(dest.path + it).delete() }
        db.copyTo(dest, overwrite = true)
        val prefs = java.io.File(src, "user_prefs.xml")
        if (prefs.isFile) {
            val dir = java.io.File(context.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
            prefs.copyTo(java.io.File(dir, "user_prefs.xml"), overwrite = true)
        }
        src.deleteRecursively()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 500)
        return buildJsonObject { put("ok", true); put("action", "restored"); put("bytes", dest.length()) }.toString()
    }

    private fun ok(action: String, id: Long?) = buildJsonObject {
        put("ok", true)
        put("action", action)
        if (id != null) put("id", id)
    }.toString()
}
