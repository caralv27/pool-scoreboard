package com.example.apptemplate.feature.match.di

import com.example.apptemplate.feature.match.presentation.MatchViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val matchFeatureModule = module { viewModelOf(::MatchViewModel) }
