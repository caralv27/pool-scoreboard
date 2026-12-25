package com.example.apptemplate.database

import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import com.powersync.db.getLong
import com.powersync.db.getString
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import kotlin.test.*

/** Run write/read in separate instrumentation invocations, with force-stop between them. */
class RestartPersistenceTest {
    @Test fun recordSurvivesSeparateProcesses() = runBlocking {
        val phase = InstrumentationRegistry.getArguments().getString("m0Phase")
        assumeTrue("Requires explicit m0Phase=write or read; see roadmap verification commands", phase in listOf("write", "read"))
        val fileName = "m0-restart-test.db"
        if (phase == "write") deleteTestDatabase(fileName)
        val graph = DatabaseTestGraph()
        val store = graph.factory.open(persistenceTestSchema, fileName)
        try {
            val db = store.database
            if (phase == "write") {
                db.execute("INSERT INTO local_probe(id, label, writer_pid) VALUES (?, ?, ?)",
                    listOf("restart-record", "persisted-rack-win", Process.myPid()))
            } else {
                val record = db.get("SELECT label, writer_pid FROM local_probe WHERE id = ?", listOf("restart-record")) {
                    it.getString("label") to it.getLong("writer_pid")
                }
                assertEquals("persisted-rack-win", record.first)
                assertNotEquals(Process.myPid().toLong(), record.second, "Reader must run in a new process")
            }
            assertNull(db.getNextCrudTransaction())
        } finally {
            store.close()
            graph.close()
        }
        if (phase == "read") deleteTestDatabase(fileName)
    }
}
