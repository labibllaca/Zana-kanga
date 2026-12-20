package com.labix.ui.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User display and interaction preferences. Stored in the shared app prefs. */
object DsPrefs {
    private const val PREFS_NAME = "navirom_prefs"
    private const val KEY_DENSITY = "ds_density"
    private const val KEY_INPUT = "ds_input_mode"
    private const val KEY_HIGH_CONTRAST = "ds_high_contrast"

    private var prefs: SharedPreferences? = null

    private val _density = MutableStateFlow(DsDensity.COMPACT)
    val density: StateFlow<DsDensity> = _density.asStateFlow()

    private val _inputMode = MutableStateFlow(DsInputMode.COARSE)
    val inputMode: StateFlow<DsInputMode> = _inputMode.asStateFlow()

    private val _highContrast = MutableStateFlow(false)
    val highContrast: StateFlow<Boolean> = _highContrast.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        _density.value = DsDensity.entries.firstOrNull { it.name == p.getString(KEY_DENSITY, null) }
            ?: DsDensity.COMPACT
        _inputMode.value = DsInputMode.entries.firstOrNull { it.name == p.getString(KEY_INPUT, null) }
            ?: DsInputMode.COARSE
        _highContrast.value = p.getBoolean(KEY_HIGH_CONTRAST, false)
    }

    fun setDensity(value: DsDensity) {
        _density.value = value
        prefs?.edit()?.putString(KEY_DENSITY, value.name)?.apply()
    }

    fun setInputMode(value: DsInputMode) {
        _inputMode.value = value
        prefs?.edit()?.putString(KEY_INPUT, value.name)?.apply()
    }

    fun setHighContrast(value: Boolean) {
        _highContrast.value = value
        prefs?.edit()?.putBoolean(KEY_HIGH_CONTRAST, value)?.apply()
    }
}
