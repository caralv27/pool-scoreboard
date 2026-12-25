package com.example.apptemplate.design

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FormLayout(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                content()
            },
        )
    }
}

@Composable
fun Feedback(message: UiText?, error: UiText?, busy: Boolean) {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(it.resolve(), color = MaterialTheme.colorScheme.primary) }
    error?.let { Text(it.resolve(), color = MaterialTheme.colorScheme.error) }
}
