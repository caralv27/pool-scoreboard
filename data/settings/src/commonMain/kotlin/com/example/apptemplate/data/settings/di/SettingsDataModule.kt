package com.example.apptemplate.data.settings.di

import com.example.apptemplate.data.settings.repository.SettingsRepositoryImpl
import com.example.apptemplate.domain.settings.repository.SettingsRepository
import org.koin.dsl.module

val settingsDataModule = module {
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
}
