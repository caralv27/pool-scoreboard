package com.example.apptemplate.feature.auth.di

import com.example.apptemplate.feature.auth.presentation.AuthViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val authFeatureModule = module {
    viewModelOf(::AuthViewModel)
}
