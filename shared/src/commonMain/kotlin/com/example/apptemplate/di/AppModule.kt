package com.example.apptemplate.di

import com.example.apptemplate.TemplateConfig
import com.example.apptemplate.data.match.di.matchDataModule
import com.example.apptemplate.feature.match.di.matchFeatureModule
import com.example.apptemplate.database.di.databaseModule
import com.example.apptemplate.data.account.di.accountDataModule
import com.example.apptemplate.domain.account.di.accountModule
import com.example.apptemplate.data.settings.di.settingsDataModule
import com.example.apptemplate.domain.settings.di.settingsModule
import com.example.apptemplate.feature.account.di.accountFeatureModule
import com.example.apptemplate.AppViewModel
import org.koin.core.module.dsl.viewModelOf
import com.example.apptemplate.network.di.networkModule
import com.example.apptemplate.feature.auth.di.authFeatureModule
import com.example.apptemplate.feature.settings.di.settingsFeatureModule
import com.example.apptemplate.domain.home.di.homeModule
import com.example.apptemplate.data.home.di.homeDataModule
import com.example.apptemplate.feature.home.di.homeFeatureModule
import org.koin.dsl.module

val appModule = module {
    includes(
        databaseModule,
        matchDataModule,
        matchFeatureModule,
        networkModule(TemplateConfig.apiBaseUrl),
        accountModule,
        accountDataModule(TemplateConfig.apiBaseUrl, TemplateConfig.appUrlScheme),
        settingsModule,
        settingsDataModule,
        accountFeatureModule,
        authFeatureModule,
        settingsFeatureModule,
        homeModule,
        homeDataModule,
        homeFeatureModule,
    )
    viewModelOf(::AppViewModel)
}
