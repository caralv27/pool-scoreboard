package com.example.apptemplate.domain.match

enum class PoolGame { EightBall, NineBall, TenBall, HouseRules }
enum class ScoringMode { Quick, Detailed }
enum class Side { First, Second }

sealed interface MatchFormat {
    val winsRequired: Int?

    data object OpenEnded : MatchFormat { override val winsRequired: Int? = null }

    data class RaceTo(val target: Int) : MatchFormat {
        init { require(target > 0) { "Race target must be positive" } }
        override val winsRequired: Int = target
    }

    data class BestOf(val racks: Int) : MatchFormat {
        init { require(racks > 0 && racks % 2 == 1) { "Best-of rack count must be positive and odd" } }
        override val winsRequired: Int = racks / 2 + 1
    }
}

data class MatchPlayer(val id: String, val displayName: String) {
    init {
        require(id.isNotBlank()) { "Player ID is required" }
        require(displayName.isNotBlank()) { "Player name is required" }
    }
}

/** A fixed lineup snapshot. Identity links and result approval are separate, later contracts. */
data class MatchDefinition(
    val id: String,
    val recorderDeviceId: String,
    val game: PoolGame,
    val format: MatchFormat,
    val scoringMode: ScoringMode,
    val firstPlayers: List<MatchPlayer>,
    val secondPlayers: List<MatchPlayer>,
) {
    init {
        require(id.isNotBlank() && recorderDeviceId.isNotBlank()) { "Match and recorder IDs are required" }
        require(firstPlayers.size in 1..2 && secondPlayers.size == firstPlayers.size) { "Expected singles or fixed 2v2" }
        val ids = (firstPlayers + secondPlayers).map { it.id }
        require(ids.distinct().size == ids.size) { "Each player can occupy only one slot" }
    }
}
