package com.example.apptemplate.database

import androidx.test.platform.app.InstrumentationRegistry
import com.example.apptemplate.database.di.androidDatabaseModule
import com.powersync.DatabaseDriverFactory
import java.io.File
import org.koin.core.module.Module

internal actual fun databaseTestPlatformModule(): Module =
    androidDatabaseModule(InstrumentationRegistry.getInstrumentation().targetContext)

internal actual fun deleteTestDatabase(fileName: String) {
    val factory = DatabaseDriverFactory(InstrumentationRegistry.getInstrumentation().targetContext)
    val path = factory.resolveDefaultDatabasePath(fileName)
    listOf(path, "$path-wal", "$path-shm").forEach { File(it).delete() }
}
