package com.example.apptemplate.database

import com.powersync.PowerSyncException
import com.powersync.db.getString
import com.powersync.db.schema.Column
import com.powersync.db.schema.RawTable
import com.powersync.db.schema.RawTableSchema
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.*

class LocalDatabaseTest {
    private suspend fun fixture(block: suspend (LocalDatabaseFactory, String) -> Unit) {
        val fileName = "m0-test-${Random.nextLong().toULong()}.db"
        val graph = DatabaseTestGraph()
        try {
            withContext(Dispatchers.Default) { withTimeout(15_000) { block(graph.factory, fileName) } }
        } finally {
            graph.close()
            deleteTestDatabase(fileName)
        }
    }

    @Test fun localWritesAreObservedAndNeverEnterTheUploadQueue() = runTest {
        fixture { factory, fileName ->
            val store = factory.open(persistenceTestSchema, fileName)
            try {
                val db = store.database
                coroutineScope {
                    val initiallyEmpty = CompletableDeferred<Unit>()
                    val changed = async {
                        db.watch("SELECT label FROM local_probe") { it.getString("label") }
                            .onEach { if (it.isEmpty()) initiallyEmpty.complete(Unit) }
                            .first { it == listOf("rack-win") }
                    }
                    initiallyEmpty.await()
                    db.execute("INSERT INTO local_probe(id, label) VALUES (?, ?)", listOf("event-1", "rack-win"))
                    assertEquals(listOf("rack-win"), changed.await())
                }
                assertNull(db.getNextCrudTransaction())
                assertFalse(db.currentStatus.connected)
            } finally { store.close() }
        }
    }

    @Test fun committedRecordsSurviveCloseAndReopenWithoutAuthentication() = runTest {
        fixture { factory, fileName ->
            val first = factory.open(persistenceTestSchema, fileName)
            try {
                first.database.execute("INSERT INTO local_probe(id, label) VALUES (?, ?)", listOf("stable-id", "rack-win"))
            } finally { first.close() }
            val reopened = factory.open(persistenceTestSchema, fileName)
            try {
                assertEquals("rack-win", reopened.database.get("SELECT label FROM local_probe WHERE id = ?", listOf("stable-id")) {
                    it.getString("label")
                })
                assertNull(reopened.database.getNextCrudTransaction())
            } finally { reopened.close() }
        }
    }

    private class Rollback : RuntimeException()

    @Test fun transactionFailuresRollBackAllWrites() = runTest {
        fixture { factory, fileName ->
            val store = factory.open(persistenceTestSchema, fileName)
            try {
                val error = assertFailsWith<PowerSyncException> {
                    store.database.writeTransaction<Unit> { tx ->
                        tx.execute("INSERT INTO local_probe(id, label) VALUES (?, ?)", listOf("parent", "match"))
                        tx.execute("INSERT INTO local_probe(id, label) VALUES (?, ?)", listOf("child", "rack"))
                        throw Rollback()
                    }
                }
                assertIs<Rollback>(error.cause)
                assertEquals(emptyList(), store.database.getAll("SELECT id FROM local_probe") { it.getString("id") })
                assertNull(store.database.getNextCrudTransaction())
            } finally { store.close() }
        }
    }

    @Test fun addingALocalColumnPreservesExistingRecords() = runTest {
        fixture { factory, fileName ->
            val store = factory.open(persistenceTestSchema, fileName)
            try {
                store.database.execute("INSERT INTO local_probe(id, label) VALUES (?, ?)", listOf("stable-id", "keep"))
                store.database.updateSchema(Schema(listOf(Table.localOnly("local_probe", listOf(
                    Column.text("label"), Column.integer("writer_pid"), Column.text("notes"),
                )))))
                assertEquals("keep", store.database.get("SELECT label FROM local_probe") { it.getString("label") })
            } finally { store.close() }
        }
    }

    @Test fun localFactoryRejectsSyncedSchemasAndUnsafeFileNames() = runTest {
        fixture { factory, fileName ->
            assertFailsWith<IllegalArgumentException> {
                factory.open(Schema(listOf(Table("synced", listOf(Column.text("label"))))), fileName)
            }
            assertFailsWith<IllegalArgumentException> {
                factory.open(Schema(listOf(RawTable("raw", RawTableSchema()))), fileName)
            }
            listOf("../other.db", "/other.db", "other.db/child", "").forEach {
                assertFailsWith<IllegalArgumentException> { factory.open(persistenceTestSchema, it) }
            }
        }
    }
}
