package com.gymlog.app.ui.settings

import com.gymlog.app.ui.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymlog.app.data.ThemeMode
import com.gymlog.app.data.UserPrefs
import java.util.Locale

@Composable
fun AppearanceSettings() {
    val mode by UserPrefs.theme.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Theme"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to tr("System"),
                ThemeMode.LIGHT to tr("Light"),
                ThemeMode.DARK to tr("Dark"),
            ).forEach { (m, label) ->
                FilterChip(selected = mode == m, onClick = { UserPrefs.setTheme(m) }, label = { Text(label) })
            }
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        val lang by UserPrefs.language.collectAsState()
        Text(tr("Language"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en" to "English", "ru" to "Русский").forEach { (code, label) ->
                FilterChip(
                    selected = lang == code,
                    onClick = {
                        if (lang != code) {
                            UserPrefs.setLanguage(code)

                            var c: android.content.Context? = context
                            while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
                            (c as? android.app.Activity)?.recreate()
                        }
                    },
                    label = { Text(label) },
                )
            }
        }
    }
}

private fun fmt(d: Double?): String = when {
    d == null -> ""
    d == d.toLong().toDouble() -> d.toLong().toString()
    else -> String.format(Locale.US, "%.1f", d)
}

@Composable
fun ProfileSettings() {
    val profile by UserPrefs.profile.collectAsState()
    var weight by remember { mutableStateOf(fmt(profile.weightKg)) }
    var height by remember { mutableStateOf(fmt(profile.heightCm)) }
    var age by remember { mutableStateOf(profile.age?.toString() ?: "") }

    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Profile"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = weight,
                onValueChange = {
                    weight = it
                    UserPrefs.setProfile(UserPrefs.profile.value.copy(weightKg = num(it)))
                },
                label = { Text(tr("Weight, kg")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = height,
                onValueChange = {
                    height = it
                    UserPrefs.setProfile(UserPrefs.profile.value.copy(heightCm = num(it)))
                },
                label = { Text(tr("Height, cm")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = age,
                onValueChange = {
                    age = it
                    UserPrefs.setProfile(UserPrefs.profile.value.copy(age = it.toIntOrNull()?.takeIf { a -> a in 1..120 }))
                },
                label = { Text(tr("Age")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("M" to tr("Male"), "F" to tr("Female")).forEach { (code, label) ->
                FilterChip(
                    selected = profile.sex == code,
                    onClick = {
                        val newSex = if (profile.sex == code) null else code
                        UserPrefs.setProfile(UserPrefs.profile.value.copy(sex = newSex))
                    },
                    label = { Text(label) },
                )
            }
        }
        profile.bmi?.let {
            Text(
                "${tr("BMI:")} ${String.format(Locale.US, "%.1f", it)} · ${bmiCategory(it)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun bmiCategory(bmi: Double): String = when {
    bmi < 18.5 -> tr("underweight")
    bmi < 25 -> tr("normal")
    bmi < 30 -> tr("overweight")
    else -> tr("obese")
}
