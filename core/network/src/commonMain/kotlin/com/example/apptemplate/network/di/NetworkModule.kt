package com.example.apptemplate.network.di

import com.example.apptemplate.network.*
import org.koin.dsl.module

fun networkModule(origin: String) = module {
    single { createHttpClient(get()) }
    single { ApiClient(get(), origin) }
    single { AuthenticatedApiClient(get(), get()) }
}
