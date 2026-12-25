package com.example.apptemplate.feature.account.di

import com.example.apptemplate.feature.account.presentation.AccountViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val accountFeatureModule = module {
    viewModelOf(::AccountViewModel)
}
