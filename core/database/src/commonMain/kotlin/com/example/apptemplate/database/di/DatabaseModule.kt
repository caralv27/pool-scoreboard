package com.example.apptemplate.database.di

import com.example.apptemplate.database.LocalDatabaseFactory
import org.koin.dsl.module

val databaseModule = module {
    single { LocalDatabaseFactory(get()) }
}
