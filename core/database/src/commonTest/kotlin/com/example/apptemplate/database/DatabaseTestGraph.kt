package com.example.apptemplate.database

import com.example.apptemplate.database.di.databaseModule
import com.powersync.db.schema.Column
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table
import org.koin.core.module.Module
import org.koin.dsl.koinApplication

internal val persistenceTestSchema = Schema(listOf(
    Table.localOnly("local_probe", listOf(Column.text("label"), Column.integer("writer_pid"))),
))

internal expect fun databaseTestPlatformModule(): Module
internal expect fun deleteTestDatabase(fileName: String)

internal class DatabaseTestGraph {
    private val app = koinApplication { modules(databaseModule, databaseTestPlatformModule()) }
    val factory: LocalDatabaseFactory = app.koin.get()
    fun close() { app.close() }
}
