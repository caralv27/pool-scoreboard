package com.example.apptemplate.domain.home.di

import com.example.apptemplate.domain.home.usecase.GetHomeSummaryUseCase
import org.koin.dsl.module

val homeModule = module {
    factory { GetHomeSummaryUseCase(get()) }
}
