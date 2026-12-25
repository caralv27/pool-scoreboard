package com.example.apptemplate.database

import com.powersync.DatabaseDriverFactory
import com.powersync.PowerSyncDatabase
import com.powersync.db.schema.Schema
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Opens local-only stores without credentials, a sync connection, or a global coroutine scope. */
class LocalDatabaseFactory(private val driverFactory: DatabaseDriverFactory) {
    fun open(schema: Schema, fileName: String): LocalDatabase {
        require(fileName.matches(Regex("[A-Za-z0-9_-]+\\.db"))) { "Expected a database file name, not a path" }
        require(schema.rawTables.isEmpty() && schema.tables.all { it.options.localOnly }) { "Expected local-only tables" }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        return try {
            LocalDatabase(PowerSyncDatabase(driverFactory, schema, dbFilename = fileName, scope = scope), scope)
        } catch (error: Throwable) {
            scope.cancel()
            throw error
        }
    }
}

/** The owning repository must close this handle before reopening the same file. */
class LocalDatabase internal constructor(
    val database: PowerSyncDatabase,
    private val scope: CoroutineScope,
) {
    suspend fun close() {
        try {
            database.close()
        } finally {
            scope.cancel()
        }
    }
}
