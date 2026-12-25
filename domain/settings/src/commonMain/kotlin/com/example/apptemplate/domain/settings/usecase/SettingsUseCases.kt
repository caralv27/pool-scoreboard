package com.example.apptemplate.domain.settings.usecase

import com.example.apptemplate.domain.settings.repository.SettingsRepository

class ObservePreferencesUseCase(private val repository: SettingsRepository) {
    operator fun invoke() = repository.state
}
class SetThemeUseCase(private val repository: SettingsRepository) {
    operator fun invoke(value: String) = repository.theme(value)
}
class SetLanguageUseCase(private val repository: SettingsRepository) {
    operator fun invoke(value: String) = repository.language(value)
}
