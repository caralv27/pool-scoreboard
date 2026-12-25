package com.example.apptemplate.database.di

import android.content.Context
import com.powersync.DatabaseDriverFactory
import org.koin.dsl.module

fun androidDatabaseModule(context: Context) = module {
    single { DatabaseDriverFactory(context.applicationContext) }
}
