package com.gymlog.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserProfile(
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val age: Int? = null,

    val sex: String? = null,
) {
    val bmi: Double?
        get() {
            val w = weightKg ?: return null
            val h = heightCm?.takeIf { it > 0 } ?: return null
            return w / ((h / 100) * (h / 100))
        }
}

object UserPrefs {
    private const val FILE = "user_prefs"
    private var prefs: SharedPreferences? = null
    private val _theme = MutableStateFlow(ThemeMode.SYSTEM)
    private val _profile = MutableStateFlow(UserProfile())
    private val _language = MutableStateFlow("en")
    val language: StateFlow<String> = _language

    val theme: StateFlow<ThemeMode> = _theme
    val profile: StateFlow<UserProfile> = _profile

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        _language.value = p.getString("language", null) ?: "en"
        _theme.value = runCatching { ThemeMode.valueOf(p.getString("theme", null)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
        _profile.value = UserProfile(
            weightKg = p.getString("weightKg", null)?.toDoubleOrNull(),
            heightCm = p.getString("heightCm", null)?.toDoubleOrNull(),
            age = p.getString("age", null)?.toIntOrNull(),
            sex = p.getString("sex", null),
        )
    }

    fun setLanguage(code: String) {
        _language.value = code
        prefs?.edit()?.putString("language", code)?.commit()
    }

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs?.edit()?.putString("theme", mode.name)?.apply()
    }

    fun setProfile(profile: UserProfile) {
        _profile.value = profile
        prefs?.edit()
            ?.putString("weightKg", profile.weightKg?.toString())
            ?.putString("heightCm", profile.heightCm?.toString())
            ?.putString("age", profile.age?.toString())
            ?.putString("sex", profile.sex)
            ?.apply()
    }
}
