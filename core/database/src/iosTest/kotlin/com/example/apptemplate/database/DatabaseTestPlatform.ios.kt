package com.example.apptemplate.database

import com.example.apptemplate.database.di.iosDatabaseModule
import com.powersync.DatabaseDriverFactory
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import platform.Foundation.NSFileManager

internal actual fun databaseTestPlatformModule(): Module = iosDatabaseModule()

@OptIn(ExperimentalForeignApi::class)
internal actual fun deleteTestDatabase(fileName: String) {
    val path = DatabaseDriverFactory().resolveDefaultDatabasePath(fileName)
    listOf(path, "$path-wal", "$path-shm").forEach {
        NSFileManager.defaultManager.removeItemAtPath(it, error = null)
    }
}
