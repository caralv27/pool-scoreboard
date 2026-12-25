package com.example.apptemplate.database.di

import com.powersync.DatabaseDriverFactory
import org.koin.dsl.module

fun iosDatabaseModule() = module {
    single { DatabaseDriverFactory() }
}
