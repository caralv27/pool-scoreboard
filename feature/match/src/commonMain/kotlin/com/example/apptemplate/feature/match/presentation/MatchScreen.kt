package com.example.apptemplate.feature.match.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.apptemplate.design.FormLayout
import com.example.apptemplate.design.resources.*
import com.example.apptemplate.domain.match.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MatchScreen(vm: MatchViewModel = koinViewModel()) {
    val ui by vm.state.collectAsState()
    FormLayout(stringResource(Res.string.pool_scoreboard)) {
        Text(stringResource(Res.string.local_only_notice), style = MaterialTheme.typography.bodySmall)
        if (ui.loading || ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ui.error?.let { error ->
            Text(stringResource(when (error) {
                MatchError.Load -> Res.string.match_load_error
                MatchError.Save -> Res.string.match_save_error
                MatchError.Setup -> Res.string.match_setup_error
            }), color = MaterialTheme.colorScheme.error)
            if (error == MatchError.Load) Button(vm::reload, enabled = !ui.loading) { Text(stringResource(Res.string.retry)) }
        }
        val enabled = !ui.loading && !ui.busy && ui.error != MatchError.Load
        when {
            ui.creating -> {
                TextButton(vm::showHistory, enabled = !ui.busy) { Text(stringResource(Res.string.back_to_matches)) }
                SetupContent(enabled, vm::start)
            }
            ui.selected != null -> {
                TextButton(vm::showHistory, enabled = !ui.busy) { Text(stringResource(Res.string.back_to_matches)) }
                ScoreContent(requireNotNull(ui.selected), enabled, vm::record, vm::status)
            }
            else -> {
                ui.ongoing?.let { match ->
                    Text(stringResource(Res.string.current_match), style = MaterialTheme.typography.titleLarge)
                    MatchSummary(match) { vm.select(match.definition.id) }
                }
                Button(vm::showSetup, enabled = enabled && ui.ongoing == null, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(Res.string.new_match))
                }
                Text(stringResource(Res.string.match_history), style = MaterialTheme.typography.titleLarge)
                if (ui.matches.none { it.isClosed } && !ui.loading) Text(stringResource(Res.string.no_match_history))
                ui.matches.filter { it.isClosed }.forEach { match -> MatchSummary(match) { vm.select(match.definition.id) } }
            }
        }
    }
}

@Composable
private fun SetupContent(enabled: Boolean, onStart: (String, String, PoolGame, String, String) -> Unit) {
    var first by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    var gameName by rememberSaveable { mutableStateOf(PoolGame.EightBall.name) }
    var format by rememberSaveable { mutableStateOf("race") }
    var target by rememberSaveable { mutableStateOf("5") }
    Text(stringResource(Res.string.new_match), style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(first, { first = it.take(80) }, label = { Text(stringResource(Res.string.first_player)) }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(second, { second = it.take(80) }, label = { Text(stringResource(Res.string.second_player)) }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
    Text(stringResource(Res.string.pool_game), style = MaterialTheme.typography.titleMedium)
    PoolGame.entries.forEach { game ->
        FilterChip(gameName == game.name, { gameName = game.name }, label = { Text(gameLabel(game)) }, enabled = enabled)
    }
    Text(stringResource(Res.string.match_format), style = MaterialTheme.typography.titleMedium)
    listOf("open" to Res.string.open_ended, "race" to Res.string.race_to, "best" to Res.string.best_of).forEach { (value, label) ->
        FilterChip(format == value, { format = value }, label = { Text(stringResource(label)) }, enabled = enabled)
    }
    if (format != "open") OutlinedTextField(target, { target = it.take(2) },
        label = { Text(stringResource(Res.string.target_racks)) }, singleLine = true, enabled = enabled,
        supportingText = { Text(stringResource(Res.string.target_hint)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
    Button({ onStart(first, second, PoolGame.valueOf(gameName), format, target) }, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(Res.string.start_match)) }
}

@Composable
private fun MatchSummary(match: SavedMatch, onOpen: () -> Unit) {
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${match.definition.firstPlayers.single().displayName} — ${match.definition.secondPlayers.single().displayName}", style = MaterialTheme.typography.titleMedium)
            Text("${match.score.firstRacks} : ${match.score.secondRacks}", style = MaterialTheme.typography.headlineMedium)
            Text("${statusLabel(match.status)} · ${gameLabel(match.definition.game)} · ${match.createdAt.take(10)}")
            Text(stringResource(if (match.isClosed) Res.string.view_result else Res.string.open_scoreboard))
        }
    }
}

@Composable
private fun ScoreContent(match: SavedMatch, enabled: Boolean, onAction: (ScoringAction) -> Unit, onStatus: (MatchStatus) -> Unit) {
    var confirm by remember(match.definition.id) { mutableStateOf<MatchStatus?>(null) }
    val score = match.score
    val winner = score.targetWinner(match.definition.format)
    Text("${gameLabel(match.definition.game)} · ${formatLabel(match.definition.format)}", style = MaterialTheme.typography.titleMedium)
    Text(statusLabel(match.status))
    val canScore = enabled && match.status == MatchStatus.Active && winner == null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Side.First, Side.Second).forEach { side ->
            val first = side == Side.First
            OutlinedCard(Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text((if (first) match.definition.firstPlayers else match.definition.secondPlayers).single().displayName, style = MaterialTheme.typography.titleLarge)
                    Text((if (first) score.firstRacks else score.secondRacks).toString(), style = MaterialTheme.typography.displayLarge)
                    Text(stringResource(Res.string.foul_count, if (first) score.firstFouls else score.secondFouls))
                    if (!match.isClosed) {
                        Button({ onAction(ScoringAction.RackWon(side)) }, enabled = canScore, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(Res.string.rack_won)) }
                        OutlinedButton({ onAction(ScoringAction.FoulRecorded(side)) }, enabled = canScore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.record_foul)) }
                    }
                }
            }
        }
    }
    if (winner != null && !match.isClosed) Text(stringResource(Res.string.target_reached))
    if (score.voidedRacks > 0) Text(stringResource(Res.string.void_count, score.voidedRacks))
    if (!match.isClosed) {
        OutlinedButton({ onAction(ScoringAction.UndoLast) }, enabled = enabled && match.status == MatchStatus.Active && match.canUndo, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.undo_last)) }
        OutlinedButton({ onAction(ScoringAction.RackVoided) }, enabled = canScore, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.void_rack)) }
        OutlinedButton({ onStatus(if (match.status == MatchStatus.Paused) MatchStatus.Active else MatchStatus.Paused) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (match.status == MatchStatus.Paused) Res.string.resume_match else Res.string.pause_match))
        }
        Button({ confirm = MatchStatus.Finished }, enabled = enabled && (match.definition.format == MatchFormat.OpenEnded || winner != null), modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.finish_match)) }
        TextButton({ confirm = MatchStatus.Abandoned }, enabled = enabled) { Text(stringResource(Res.string.abandon_match)) }
    } else if (match.status == MatchStatus.Finished) {
        Text(if (score.firstRacks == score.secondRacks) stringResource(Res.string.result_tied)
            else stringResource(Res.string.result_winner, (if (score.firstRacks > score.secondRacks) match.definition.firstPlayers else match.definition.secondPlayers).single().displayName))
    }
    Text(stringResource(Res.string.scoring_log), style = MaterialTheme.typography.titleMedium)
    match.events.forEach { event ->
        Text("${event.sequence}. ${actionLabel(event.action, match)}", style = MaterialTheme.typography.bodySmall)
    }
    confirm?.let { status ->
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(stringResource(if (status == MatchStatus.Finished) Res.string.finish_match else Res.string.abandon_match)) },
            text = { Text(stringResource(Res.string.close_match_warning)) },
            confirmButton = { TextButton({ confirm = null; onStatus(status) }, enabled = enabled) { Text(stringResource(Res.string.confirm_match)) } },
            dismissButton = { TextButton({ confirm = null }) { Text(stringResource(Res.string.cancel_match_action)) } })
    }
}

@Composable
private fun gameLabel(game: PoolGame): String = stringResource(when (game) {
    PoolGame.EightBall -> Res.string.eight_ball
    PoolGame.NineBall -> Res.string.nine_ball
    PoolGame.TenBall -> Res.string.ten_ball
    PoolGame.HouseRules -> Res.string.house_rules
})

@Composable
private fun statusLabel(status: MatchStatus): String = stringResource(when (status) {
    MatchStatus.Active -> Res.string.match_active
    MatchStatus.Paused -> Res.string.match_paused
    MatchStatus.Finished -> Res.string.match_finished
    MatchStatus.Abandoned -> Res.string.match_abandoned
})

@Composable
private fun formatLabel(format: MatchFormat): String = when (format) {
    MatchFormat.OpenEnded -> stringResource(Res.string.open_ended)
    is MatchFormat.RaceTo -> "${stringResource(Res.string.race_to)} ${format.target}"
    is MatchFormat.BestOf -> "${stringResource(Res.string.best_of)} ${format.racks}"
}

@Composable
private fun actionLabel(action: ScoringAction, match: SavedMatch): String {
    val side = when (action) { is ScoringAction.RackWon -> action.side; is ScoringAction.FoulRecorded -> action.side; else -> null }
    val name = if (side == Side.First) match.definition.firstPlayers.single().displayName else match.definition.secondPlayers.single().displayName
    return when (action) {
        is ScoringAction.RackWon -> "$name: ${stringResource(Res.string.rack_won)}"
        is ScoringAction.FoulRecorded -> "$name: ${stringResource(Res.string.record_foul)}"
        ScoringAction.UndoLast -> stringResource(Res.string.undo_last)
        ScoringAction.RackVoided -> stringResource(Res.string.void_rack)
    }
}
