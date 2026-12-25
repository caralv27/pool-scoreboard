package com.example.apptemplate.feature.settings.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.apptemplate.design.*
import com.example.apptemplate.design.resources.*
import com.example.apptemplate.design.icons.AppIcons
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(vm: SettingsViewModel = koinViewModel(), showAccountActions: Boolean = true) {
    val ui by vm.state.collectAsState()
    val preferences by vm.preferences.collectAsState()
    FormLayout(stringResource(Res.string.settings)) {
        Text(stringResource(Res.string.appearance), style = MaterialTheme.typography.titleMedium)
        listOf("system" to Res.string.system, "light" to Res.string.light, "dark" to Res.string.dark).forEach { (value, label) ->
            Row { RadioButton(preferences.theme == value, { vm.theme(value) }); Text(stringResource(label)) }
        }
        HorizontalDivider()
        Text(stringResource(Res.string.language), style = MaterialTheme.typography.titleMedium)
        listOf("en" to "English", "es" to "Español").forEach { (value, label) ->
            Row { RadioButton(preferences.language == value, { vm.language(value) }); Text(label) }
        }
        Feedback(ui.message, ui.error, ui.busy)
        if (showAccountActions) OutlinedButton({ vm.logout() }, enabled = !ui.busy) {
            Icon(AppIcons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(Res.string.sign_out))
        }
    }
}
