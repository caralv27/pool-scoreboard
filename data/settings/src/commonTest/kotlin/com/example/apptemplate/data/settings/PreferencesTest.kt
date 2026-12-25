package com.example.apptemplate.data.settings

import com.example.apptemplate.data.settings.storage.PreferenceStorage
import com.example.apptemplate.data.settings.repository.SettingsRepositoryImpl
import com.example.apptemplate.domain.settings.model.Preferences
import com.example.apptemplate.data.settings.di.settingsDataModule
import com.example.apptemplate.domain.settings.di.settingsModule
import com.example.apptemplate.domain.settings.usecase.*
import org.koin.dsl.koinApplication
import org.koin.dsl.module

import kotlin.test.*

class PreferencesTest {
    @Test fun moduleOwnedUseCasesSharePreferencesAndFallBackFromInvalidStoredValues() {
        val data = mutableMapOf("theme" to "invalid", "language" to "invalid")
        val app = koinApplication {
            modules(settingsModule, settingsDataModule, module {
                single<PreferenceStorage> { object : PreferenceStorage {
                    override fun read(key: String) = data[key]
                    override fun write(key: String, value: String) { data[key] = value }
                } }
            })
        }
        try {
            val state = app.koin.get<ObservePreferencesUseCase>()()
            assertEquals(Preferences(), state.value)
            app.koin.get<SetThemeUseCase>()("dark")
            app.koin.get<SetLanguageUseCase>()("es")
            assertEquals(Preferences("dark", "es"), state.value)
            assertEquals("es", data["language"])
        } finally { app.close() }
    }
    @Test fun restoresAndPersistsPreferences() {
        val data = mutableMapOf<String, String>()
        val storage = object : PreferenceStorage {
            override fun read(key: String) = data[key]
            override fun write(key: String, value: String) { data[key] = value }
        }
        val manager = SettingsRepositoryImpl(storage)
        manager.language("es")
        manager.theme("dark")
        assertEquals(Preferences("dark", "es"), SettingsRepositoryImpl(storage).state.value)
        assertFailsWith<IllegalArgumentException> { manager.theme("invalid") }
        assertFailsWith<IllegalArgumentException> { manager.language("invalid") }
    }
}
