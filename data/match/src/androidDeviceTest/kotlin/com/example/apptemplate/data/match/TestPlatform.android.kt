package com.example.apptemplate.data.match

import androidx.test.platform.app.InstrumentationRegistry
import com.powersync.DatabaseDriverFactory
import java.io.File

internal actual fun testDriver() = DatabaseDriverFactory(InstrumentationRegistry.getInstrumentation().targetContext)
internal actual fun deleteFixture(fileName: String) {
    val path = testDriver().resolveDefaultDatabasePath(fileName)
    listOf(path, "$path-wal", "$path-shm").forEach { File(it).delete() }
}
