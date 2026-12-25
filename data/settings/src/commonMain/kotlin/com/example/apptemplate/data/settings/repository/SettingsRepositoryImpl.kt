package com.example.apptemplate.data.settings.repository

import com.example.apptemplate.domain.settings.model.Preferences
import com.example.apptemplate.domain.settings.repository.SettingsRepository
import com.example.apptemplate.data.settings.storage.PreferenceStorage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepositoryImpl(private val storage: PreferenceStorage) : SettingsRepository {
    private val mutableState = MutableStateFlow(Preferences(
        storage.read("theme")?.takeIf { it in setOf("system", "light", "dark") } ?: "system",
        storage.read("language")?.takeIf { it in setOf("en", "es") } ?: "en",
    ))
    override val state = mutableState.asStateFlow()

    override fun theme(value: String) {
        require(value in setOf("system", "light", "dark"))
        storage.write("theme", value)
        mutableState.value = mutableState.value.copy(theme = value)
    }

    override fun language(value: String) {
        require(value in setOf("en", "es"))
        storage.write("language", value)
        mutableState.value = mutableState.value.copy(language = value)
    }
}
