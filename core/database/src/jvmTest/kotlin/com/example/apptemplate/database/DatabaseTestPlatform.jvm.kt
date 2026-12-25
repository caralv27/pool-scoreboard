package com.example.apptemplate.database

import com.powersync.DatabaseDriverFactory
import java.io.File
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual fun databaseTestPlatformModule(): Module = module {
    single { DatabaseDriverFactory() }
}

internal actual fun deleteTestDatabase(fileName: String) {
    val path = DatabaseDriverFactory().resolveDefaultDatabasePath(fileName)
    listOf(path, "$path-wal", "$path-shm").forEach { File(it).delete() }
}
