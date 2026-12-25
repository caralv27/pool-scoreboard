package com.example.apptemplate.feature.home.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.apptemplate.design.FormLayout
import com.example.apptemplate.design.icons.AppIcons
import com.example.apptemplate.design.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    HomeContent(state, viewModel::refresh)
}

@Composable
fun HomeContent(state: HomeUiState, onRefresh: () -> Unit) {
    FormLayout(stringResource(Res.string.home)) {
        state.summary?.let { summary ->
            Text(stringResource(Res.string.home_welcome, summary.name), style = MaterialTheme.typography.titleLarge)
            Text(summary.email)
        }
        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.hasError) Text(stringResource(Res.string.home_load_error), color = MaterialTheme.colorScheme.error)
        Button(onRefresh, enabled = !state.isLoading) {
            Icon(AppIcons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(if (state.hasError) Res.string.retry else Res.string.refresh))
        }
    }
}
