package com.example.apptemplate.data.match

import com.example.apptemplate.domain.match.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class PlayerSnapshot(val id: String, val name: String)

@Serializable
internal data class DefinitionSnapshot(
    val version: Int = 1,
    val id: String,
    val recorder: String,
    val game: String,
    val format: String,
    val target: Int?,
    val mode: String,
    val first: List<PlayerSnapshot>,
    val second: List<PlayerSnapshot>,
) {
    fun definition(): MatchDefinition {
        require(version == 1) { "Unsupported match version" }
        return MatchDefinition(id, recorder, PoolGame.valueOf(game), when (format) {
            "open" -> MatchFormat.OpenEnded
            "race" -> MatchFormat.RaceTo(requireNotNull(target))
            "best" -> MatchFormat.BestOf(requireNotNull(target))
            else -> error("Unknown match format")
        }, ScoringMode.valueOf(mode), first.map { MatchPlayer(it.id, it.name) }, second.map { MatchPlayer(it.id, it.name) })
    }
}

internal fun MatchDefinition.encode(): String = Json.encodeToString(DefinitionSnapshot(
    id = id, recorder = recorderDeviceId, game = game.name,
    format = when (format) { MatchFormat.OpenEnded -> "open"; is MatchFormat.RaceTo -> "race"; is MatchFormat.BestOf -> "best" },
    target = when (val f = format) { MatchFormat.OpenEnded -> null; is MatchFormat.RaceTo -> f.target; is MatchFormat.BestOf -> f.racks },
    mode = scoringMode.name,
    first = firstPlayers.map { PlayerSnapshot(it.id, it.displayName) },
    second = secondPlayers.map { PlayerSnapshot(it.id, it.displayName) },
))

internal fun decodeDefinition(value: String): MatchDefinition = Json.decodeFromString<DefinitionSnapshot>(value).definition()

internal fun ScoringAction.encode(): String = when (this) {
    is ScoringAction.RackWon -> "rack:${side.name}"
    is ScoringAction.FoulRecorded -> "foul:${side.name}"
    ScoringAction.RackVoided -> "void"
    ScoringAction.UndoLast -> "undo"
}

internal fun decodeAction(value: String): ScoringAction = when {
    value == "undo" -> ScoringAction.UndoLast
    value == "void" -> ScoringAction.RackVoided
    value.startsWith("rack:") -> ScoringAction.RackWon(Side.valueOf(value.substringAfter(':')))
    value.startsWith("foul:") -> ScoringAction.FoulRecorded(Side.valueOf(value.substringAfter(':')))
    else -> error("Unknown scoring action")
}

@Serializable
internal data class EventSnapshot(val id: String, val sequence: Long, val action: String)

internal fun decodeSaved(definition: String, status: String, revision: String, createdAt: String, events: String): SavedMatch = SavedMatch(
    decodeDefinition(definition),
    Json.decodeFromString<List<EventSnapshot>>(events).map { ScoringEvent(it.id, it.sequence, decodeAction(it.action)) },
    MatchStatus.valueOf(status), revision.toLong(), createdAt,
).also { it.score }
