package com.example.apptemplate.feature.account.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.apptemplate.domain.account.model.User
import com.example.apptemplate.design.*
import com.example.apptemplate.design.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ProfileScreen(user: User, vm: AccountViewModel = koinViewModel()) {
    val ui by vm.state.collectAsState()
    var name by remember(user.name) { mutableStateOf(user.name) }
    var current by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    FormLayout(stringResource(Res.string.profile)) {
        Feedback(ui.message, ui.error, ui.busy)
        AccountField(name, { name = it }, stringResource(Res.string.name), enabled = !ui.busy)
        Text(user.email)
        Button({ vm.profile(name) }, enabled = !ui.busy) { Text(stringResource(Res.string.save_profile)) }
        HorizontalDivider()
        Text(stringResource(Res.string.account_security), style = MaterialTheme.typography.titleLarge)
        AccountField(current, { current = it }, stringResource(Res.string.current_password), AutofillType.Password, !ui.busy)
        Text(stringResource(Res.string.current_password_instructions))
        HorizontalDivider()
        Text(stringResource(Res.string.change_email), style = MaterialTheme.typography.titleMedium)
        user.pendingEmail?.let { Text(stringResource(Res.string.pending_email, it)) }
        AccountField(email, { email = it }, stringResource(Res.string.new_email), AutofillType.Email, !ui.busy)
        Button({ vm.email(current, email) { current = ""; email = "" } }, enabled = !ui.busy && current.isNotEmpty() && email.isNotBlank()) {
            Text(stringResource(Res.string.send_confirmation))
        }
        HorizontalDivider()
        Text(stringResource(Res.string.change_password), style = MaterialTheme.typography.titleMedium)
        AccountField(password, { password = it }, stringResource(Res.string.new_password), AutofillType.NewPassword, !ui.busy)
        AccountField(confirmation, { confirmation = it }, stringResource(Res.string.confirm_password), AutofillType.NewPassword, !ui.busy)
        Text(stringResource(Res.string.password_change_warning))
        Button({ vm.password(current, password, confirmation) }, enabled = !ui.busy && current.isNotEmpty()) { Text(stringResource(Res.string.change_password)) }
        HorizontalDivider()
        Text(stringResource(Res.string.delete_account), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.delete_account_warning))
        OutlinedButton({ deleting = true }, enabled = !ui.busy && current.isNotEmpty()) { Text(stringResource(Res.string.delete_my_account)) }
    }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(Res.string.delete_account_title)) },
        text = { Text(stringResource(Res.string.delete_account_confirmation)) },
        confirmButton = { TextButton({ deleting = false; vm.delete(current) }) { Text(stringResource(Res.string.delete_account)) } },
        dismissButton = { TextButton({ deleting = false }) { Text(stringResource(Res.string.cancel)) } },
    )
}

