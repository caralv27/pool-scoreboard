package com.example.apptemplate.domain.settings.repository

import com.example.apptemplate.domain.settings.model.Preferences
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val state: StateFlow<Preferences>
    fun theme(value: String)
    fun language(value: String)
}
