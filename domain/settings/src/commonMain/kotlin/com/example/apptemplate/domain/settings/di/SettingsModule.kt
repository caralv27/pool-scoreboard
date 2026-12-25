package com.example.apptemplate.domain.settings.di

import com.example.apptemplate.domain.settings.usecase.*
import org.koin.dsl.module

val settingsModule = module {
    factory { ObservePreferencesUseCase(get()) }
    factory { SetThemeUseCase(get()) }
    factory { SetLanguageUseCase(get()) }
}
