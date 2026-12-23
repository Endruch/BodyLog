package com.gymlog.app.data.backup

import android.content.Context
import com.gymlog.app.data.BodyEntry
import com.gymlog.app.data.CardioFixedDimension
import com.gymlog.app.data.Exercise
import com.gymlog.app.data.ExerciseImages
import com.gymlog.app.data.ExerciseType
import com.gymlog.app.data.GymLogDatabase
import com.gymlog.app.data.ScheduledWorkout
import com.gymlog.app.data.ThemeMode
import com.gymlog.app.data.UserPrefs
import com.gymlog.app.data.UserProfile
import com.gymlog.app.data.imageKeyOrDefault
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipBackups {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    data class LibraryItem(
        val name: String,
        val type: ExerciseType = ExerciseType.WEIGHT,
        val category: String? = null,
        val description: String = "",
        val weightIncrementKg: Double = 2.5,
        val cardioFixedDimension: CardioFixedDimension? = null,
        val fixedValue: Int? = null,
        val image: String? = null,
        val nameEn: String = "",
        val descriptionEn: String = "",
    )

    @Serializable
    data class Library(val formatVersion: Int = 1, val exercises: List<LibraryItem>)

    @Serializable
    data class PlanItem(val date: String, val workoutId: Long)

    @Serializable
    data class BodyItem(val date: String, val weightKg: Double? = null, val photoFile: String? = null, val note: String = "")

    @Serializable
    data class Extras(
        val plan: List<PlanItem> = emptyList(),
        val body: List<BodyItem> = emptyList(),
        val theme: String? = null,
        val weightKg: Double? = null,
        val heightCm: Double? = null,
        val age: Int? = null,
        val sex: String? = null,
    )

    class ProgressArchive(val backupJson: String, val extras: Extras, val files: Map<String, ByteArray>)

    fun isZip(bytes: ByteArray) = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break

                if (!e.isDirectory && !e.name.contains("..")) out[e.name] = z.readBytes()
            }
        }
        return out
    }

    private fun ZipOutputStream.put(name: String, data: ByteArray) {
        putNextEntry(ZipEntry(name)); write(data); closeEntry()
    }

    private fun imageFile(context: Context, key: String): File? = ExerciseImages.fileFor(context, key)

    suspend fun exportLibrary(context: Context, out: OutputStream): Int {
        val exercises = GymLogDatabase.getDatabase(context).exerciseDao().getAll().first()
        ZipOutputStream(out).use { zip ->
            val items = exercises.mapIndexed { i, e ->
                val img = imageFile(context, e.imageKeyOrDefault())?.let { f ->
                    val name = "images/$i.${f.extension}"
                    zip.put(name, f.readBytes()); name
                }
                LibraryItem(e.name, e.type, e.category, e.description, e.weightIncrementKg, e.cardioFixedDimension, e.fixedValue, img, e.nameEn, e.descriptionEn)
            }
            zip.put("library.json", json.encodeToString(Library.serializer(), Library(exercises = items)).toByteArray())
        }
        return exercises.size
    }

    suspend fun deleteUnused(context: Context): Pair<Int, Int> {
        val dao = GymLogDatabase.getDatabase(context).exerciseDao()
        val unused = dao.getUnused()
        val total = dao.getAll().first().size
        for (e in unused) {
            dao.delete(e)
            ExerciseImages.delete(context, e.imageKeyOrDefault())
        }
        ExerciseImages.notifyChanged()
        return unused.size to (total - unused.size)
    }

    suspend fun importLibrary(context: Context, bytes: ByteArray): Pair<Int, Int> {
        if (!isZip(bytes)) throw BackupException.NotABackup()
        val files = unzip(bytes)
        val lib = files["library.json"]?.let { json.decodeFromString(Library.serializer(), it.decodeToString()) }
            ?: throw BackupException.NotABackup()
        val dao = GymLogDatabase.getDatabase(context).exerciseDao()
        val all = dao.getAll().first()
        val byName = all.associateBy { it.name.trim().lowercase() }
        val byNameEn = all.filter { it.nameEn.isNotBlank() }.associateBy { it.nameEn.trim().lowercase() }
        var added = 0; var updated = 0
        for (item in lib.exercises) {
            val existing = byName[item.name.trim().lowercase()]
                ?: item.nameEn.takeIf { it.isNotBlank() }?.let { byNameEn[it.trim().lowercase()] }
            val id = if (existing != null) {
                dao.update(existing.copy(
                    description = item.description.ifBlank { existing.description },
                    category = item.category ?: existing.category,
                    nameEn = item.nameEn.ifBlank { existing.nameEn },
                    descriptionEn = item.descriptionEn.ifBlank { existing.descriptionEn },
                ))
                updated++; existing.id
            } else {
                added++
                dao.insert(Exercise(
                    name = item.name, type = item.type, category = item.category, description = item.description,
                    weightIncrementKg = item.weightIncrementKg, cardioFixedDimension = item.cardioFixedDimension,
                    fixedValue = item.fixedValue, nameEn = item.nameEn, descriptionEn = item.descriptionEn,
                ))
            }
            val img = item.image?.let { files[it] } ?: continue
            val key = existing?.imageKeyOrDefault() ?: id.toString()
            ExerciseImages.delete(context, key)
            File(ExerciseImages.dir(context), "$key.${item.image.substringAfterLast('.', "webp")}").writeBytes(img)
        }
        ExerciseImages.notifyChanged()
        return added to updated
    }

    suspend fun exportProgress(context: Context, backupJson: String, out: OutputStream) {
        val db = GymLogDatabase.getDatabase(context)
        val profile = UserPrefs.profile.value
        val extras = Extras(
            plan = db.scheduledWorkoutDao().all().map { PlanItem(it.date.toString(), it.workoutId) },
            body = db.bodyEntryDao().getAll().first().map { BodyItem(it.date.toString(), it.weightKg, it.photoFile, it.note) },
            theme = UserPrefs.theme.value.name,
            weightKg = profile.weightKg, heightCm = profile.heightCm, age = profile.age, sex = profile.sex,
        )
        ZipOutputStream(out).use { zip ->
            zip.put("gymlog.json", backupJson.toByteArray())
            zip.put("extras.json", json.encodeToString(Extras.serializer(), extras).toByteArray())
            for (sub in listOf("photos", "images")) {
                File(context.getExternalFilesDir(null), sub).listFiles()?.filter { it.isFile }?.forEach {
                    zip.put("$sub/${it.name}", it.readBytes())
                }
            }
        }
    }

    fun readProgress(bytes: ByteArray): ProgressArchive {
        val files = unzip(bytes)
        val backup = files["gymlog.json"]?.decodeToString() ?: throw BackupException.NotABackup()
        val extras = files["extras.json"]?.let { json.decodeFromString(Extras.serializer(), it.decodeToString()) } ?: Extras()
        return ProgressArchive(backup, extras, files.filterKeys { it.startsWith("photos/") || it.startsWith("images/") })
    }

    suspend fun applyProgressExtras(context: Context, archive: ProgressArchive) {
        val db = GymLogDatabase.getDatabase(context)
        val x = archive.extras
        db.scheduledWorkoutDao().deleteAll()
        x.plan.forEach { db.scheduledWorkoutDao().insert(ScheduledWorkout(date = LocalDate.parse(it.date), workoutId = it.workoutId)) }
        db.bodyEntryDao().deleteAll()
        x.body.forEach { db.bodyEntryDao().insert(BodyEntry(date = LocalDate.parse(it.date), weightKg = it.weightKg, photoFile = it.photoFile, note = it.note)) }
        x.theme?.let { t -> runCatching { ThemeMode.valueOf(t) }.getOrNull()?.let { UserPrefs.setTheme(it) } }
        if (x.weightKg != null || x.heightCm != null || x.age != null || x.sex != null) {
            UserPrefs.setProfile(UserProfile(weightKg = x.weightKg, heightCm = x.heightCm, age = x.age, sex = x.sex))
        }
        val base = context.getExternalFilesDir(null)
        if (archive.files.keys.any { it.startsWith("images/") }) {
            File(base, "images").listFiles()?.forEach { it.delete() }
        }
        archive.files.forEach { (name, data) ->
            val f = File(base, name); f.parentFile?.mkdirs(); f.writeBytes(data)
        }
        ExerciseImages.notifyChanged()
    }
}
