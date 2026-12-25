package com.example.apptemplate.data.match

import com.powersync.DatabaseDriverFactory
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager

internal actual fun testDriver() = DatabaseDriverFactory()
@OptIn(ExperimentalForeignApi::class)
internal actual fun deleteFixture(fileName: String) {
    val path = testDriver().resolveDefaultDatabasePath(fileName)
    listOf(path, "$path-wal", "$path-shm").forEach { NSFileManager.defaultManager.removeItemAtPath(it, error = null) }
}
