package com.gymlog.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: ExerciseType,
    val cardioFixedDimension: CardioFixedDimension? = null,
    val fixedValue: Int? = null,
    val level: Int? = null,
    @ColumnInfo(defaultValue = "0")
    val distanceDisplayKm: Boolean = false,
    @ColumnInfo(defaultValue = "2.5")
    val weightIncrementKg: Double = 2.5,

    val category: String? = null,
    @ColumnInfo(defaultValue = "")
    val description: String = "",

    val imageKey: String? = null,
    @ColumnInfo(defaultValue = "")
    val nameEn: String = "",
    @ColumnInfo(defaultValue = "")
    val descriptionEn: String = ""
)

const val CATEGORY_CALISTHENICS = "CALISTHENICS"
const val CATEGORY_WARMUP = "WARMUP"
const val CATEGORY_STRETCH = "STRETCH"

fun Exercise.imageKeyOrDefault(): String = imageKey ?: id.toString()

val Exercise.isCalisthenics: Boolean get() = category != null

fun Exercise.localizedName(): String =
    if (com.gymlog.app.ui.i18n.isRussian()) name.ifBlank { nameEn } else nameEn.ifBlank { name }

fun Exercise.localizedDescription(): String =
    if (com.gymlog.app.ui.i18n.isRussian()) description.ifBlank { descriptionEn } else descriptionEn.ifBlank { description }

fun Exercise.withLocalizedText(newName: String, newDescription: String): Exercise =
    if (com.gymlog.app.ui.i18n.isRussian()) {
        copy(name = newName, description = newDescription)
    } else {
        copy(
            nameEn = if (nameEn.isBlank() && newName == name) "" else newName,
            descriptionEn = if (descriptionEn.isBlank() && newDescription == description) "" else newDescription,
            name = name.ifBlank { newName },
        )
    }

val Exercise.isTimed: Boolean get() = name.contains("(сек)") || nameEn.contains("(sec)")

fun Exercise.displayName(): String {
    val name = localizedName()
    if (cardioFixedDimension == null) return name

    val valuePart = when (cardioFixedDimension) {
        CardioFixedDimension.DISTANCE -> {
            if (distanceDisplayKm) "${fixedValue!! / 1000}k" else "${fixedValue}m"
        }
        CardioFixedDimension.TIME -> "${fixedValue!! / 60}min"
    }

    val levelPart = if (level != null) " - L$level" else ""

    return "$name - $valuePart$levelPart"
}
