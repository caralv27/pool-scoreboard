package com.example.apptemplate.data.match

import com.example.apptemplate.database.LocalDatabase
import com.example.apptemplate.domain.match.*
import com.powersync.db.getString
import com.powersync.db.schema.Column
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

val guestMatchSchema = Schema(listOf(
    Table.localOnly("guest_matches", listOf(Column.text("definition"), Column.text("status"), Column.integer("revision"), Column.text("created_at"))),
    Table.localOnly("guest_events", listOf(Column.text("match_id"), Column.integer("sequence"), Column.text("action"))),
    Table.localOnly("guest_device", listOf(Column.text("label"))),
))

@OptIn(ExperimentalUuidApi::class)
class LocalMatchRepository(private val store: LocalDatabase) : MatchRepository {
    private val db get() = store.database

    // A single SQL snapshot prevents observing a new revision paired with an old event list.
    private val snapshotSelect = """
        SELECT m.definition, m.status, m.revision, m.created_at,
          COALESCE((SELECT json_group_array(json_object('id', e.id, 'sequence', e.sequence, 'action', e.action))
            FROM (SELECT * FROM guest_events WHERE match_id = m.id ORDER BY sequence) e), '[]') AS events
        FROM guest_matches m
    """.trimIndent()
    private val snapshotSql = "$snapshotSelect ORDER BY m.created_at DESC, m.id DESC"

    override fun observeMatches(): Flow<List<SavedMatch>> = db.watch(snapshotSql) { row ->
        decodeSaved(row.getString("definition"), row.getString("status"), row.getString("revision"), row.getString("created_at"), row.getString("events"))
    }

    override suspend fun create(definition: MatchDefinition): SavedMatch {
        require(definition.scoringMode == ScoringMode.Quick && definition.firstPlayers.size == 1) { "M1 supports quick singles" }
        val created = Clock.System.now().toString()
        return db.writeTransaction { tx ->
            require(tx.getAll("SELECT id FROM guest_matches WHERE status IN ('Active', 'Paused')") { it.getString("id") }.isEmpty()) { "Resume or close the current match first" }
            val recorder = tx.getAll("SELECT id FROM guest_device") { it.getString("id") }.singleOrNull() ?: Uuid.random().toString().also {
                tx.execute("INSERT INTO guest_device(id, label) VALUES (?, ?)", listOf(it, "guest-recorder"))
            }
            val savedDefinition = definition.copy(recorderDeviceId = recorder)
            tx.execute("INSERT INTO guest_matches(id, definition, status, revision, created_at) VALUES (?, ?, ?, ?, ?)",
                listOf(definition.id, savedDefinition.encode(), MatchStatus.Active.name, 0, created))
            SavedMatch(savedDefinition, emptyList(), MatchStatus.Active, 0, created)
        }
    }

    override suspend fun record(id: String, expectedRevision: Long, action: ScoringAction): SavedMatch = mutate(id, expectedRevision) { match ->
        require(match.status == MatchStatus.Active) { "Resume the match before scoring" }
        val event = ScoringEvent(Uuid.random().toString(), match.events.size.toLong() + 1, action)
        match.copy(events = match.events + event).also { it.score }
    }

    override suspend fun setStatus(id: String, expectedRevision: Long, status: MatchStatus): SavedMatch = mutate(id, expectedRevision) { match ->
        require(!match.isClosed) { "Closed matches cannot be changed" }
        require(status != match.status) { "Match already has this status" }
        if (status == MatchStatus.Finished) {
            require(match.definition.format == MatchFormat.OpenEnded || match.score.targetWinner(match.definition.format) != null) { "Reach the target before finishing, or abandon the match" }
        }
        match.copy(status = status)
    }

    private suspend fun mutate(id: String, revision: Long, change: (SavedMatch) -> SavedMatch): SavedMatch = db.writeTransaction { tx ->
        val current = tx.get("$snapshotSelect WHERE m.id = ?", listOf(id)) { row ->
            decodeSaved(row.getString("definition"), row.getString("status"), row.getString("revision"), row.getString("created_at"), row.getString("events"))
        }
        require(current.revision == revision) { "Match changed; review the latest score and try again" }
        val next = change(current).copy(revision = revision + 1)
        next.events.drop(current.events.size).forEach { event ->
            tx.execute("INSERT INTO guest_events(id, match_id, sequence, action) VALUES (?, ?, ?, ?)", listOf(event.id, id, event.sequence, event.action.encode()))
        }
        tx.execute("UPDATE guest_matches SET status = ?, revision = ? WHERE id = ?", listOf(next.status.name, next.revision, id))
        next
    }
}
