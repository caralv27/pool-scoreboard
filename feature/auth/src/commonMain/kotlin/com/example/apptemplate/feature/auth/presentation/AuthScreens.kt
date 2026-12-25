package com.example.apptemplate.feature.auth.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.design.*
import com.example.apptemplate.design.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoginScreen(vm: AuthViewModel, register: () -> Unit, forgot: () -> Unit) {
    val ui by vm.state.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    FormLayout(stringResource(Res.string.welcome_back)) {
        Text(stringResource(Res.string.sign_in_continue))
        AccountField(email, { email = it }, stringResource(Res.string.email), AutofillType.Email, !ui.busy, ui.fields["email"]?.firstOrNull())
        AccountField(password, { password = it }, stringResource(Res.string.password), AutofillType.Password, !ui.busy, ui.fields["password"]?.firstOrNull())
        Feedback(ui.message, ui.error, ui.busy)
        Button({ vm.login(email, password) }, Modifier.fillMaxWidth(), enabled = !ui.busy && email.isNotBlank() && password.isNotBlank()) {
            Text(stringResource(Res.string.sign_in))
        }
        TextButton(forgot, enabled = !ui.busy) { Text(stringResource(Res.string.forgot_password)) }
        TextButton(register, enabled = !ui.busy) { Text(stringResource(Res.string.create_an_account)) }
    }
}

@Composable
fun RegisterScreen(vm: AuthViewModel, back: () -> Unit) {
    val ui by vm.state.collectAsState()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    FormLayout(stringResource(Res.string.create_account)) {
        AccountField(name, { name = it }, stringResource(Res.string.name), enabled = !ui.busy, error = ui.fields["name"]?.firstOrNull())
        AccountField(email, { email = it }, stringResource(Res.string.email), AutofillType.Email, !ui.busy, ui.fields["email"]?.firstOrNull())
        PasswordFields(password, { password = it }, confirmation, { confirmation = it }, !ui.busy, ui.fields["password"]?.firstOrNull())
        Feedback(ui.message, ui.error, ui.busy)
        Button({ vm.register(name, email, password, confirmation, back) }, Modifier.fillMaxWidth(), enabled = !ui.busy) { Text(stringResource(Res.string.register)) }
        TextButton(back, enabled = !ui.busy) { Text(stringResource(Res.string.back_to_sign_in)) }
    }
}

@Composable
fun PasswordFields(password: String, setPassword: (String) -> Unit, confirmation: String, setConfirmation: (String) -> Unit, enabled: Boolean, error: String? = null) {
    AccountField(password, setPassword, stringResource(Res.string.new_password), AutofillType.NewPassword, enabled, error)
    AccountField(confirmation, setConfirmation, stringResource(Res.string.confirm_password), AutofillType.NewPassword, enabled)
    Text(stringResource(Res.string.password_rules))
}

@Composable
fun ForgotPasswordScreen(vm: AuthViewModel, back: () -> Unit) {
    val ui by vm.state.collectAsState()
    var email by remember { mutableStateOf("") }
    FormLayout(stringResource(Res.string.reset_password)) {
        Text(stringResource(Res.string.reset_instructions))
        AccountField(email, { email = it }, stringResource(Res.string.email), AutofillType.Email, !ui.busy, ui.fields["email"]?.firstOrNull())
        Feedback(ui.message, ui.error, ui.busy)
        Button({ vm.forgot(email) }, enabled = !ui.busy && email.isNotBlank()) { Text(stringResource(Res.string.send_reset_link)) }
        TextButton(back, enabled = !ui.busy) { Text(stringResource(Res.string.back_to_sign_in)) }
    }
}

@Composable
fun VerificationScreen(vm: AuthViewModel, email: String) {
    val ui by vm.state.collectAsState()
    FormLayout(stringResource(Res.string.verify_email)) {
        Text(email)
        Text(stringResource(Res.string.verification_instructions))
        Feedback(ui.message, ui.error, ui.busy)
        Button({ vm.refresh() }, enabled = !ui.busy) { Text(stringResource(Res.string.already_verified)) }
        TextButton({ vm.resend() }, enabled = !ui.busy) { Text(stringResource(Res.string.resend_verification)) }
        TextButton({ vm.logout() }, enabled = !ui.busy) { Text(stringResource(Res.string.sign_out)) }
    }
}

@Composable
fun AccountLinkScreen(vm: AuthViewModel, link: AccountLink, close: () -> Unit) {
    val ui by vm.state.collectAsState()
    var completed by remember(link) { mutableStateOf(false) }
    var password by remember(link) { mutableStateOf("") }
    var confirmation by remember(link) { mutableStateOf("") }
    FormLayout(stringResource(Res.string.account_confirmation)) {
        when {
            completed -> Text(stringResource(Res.string.confirmation_complete))
            link is AccountLink.PasswordReset -> {
                Text(link.email)
                PasswordFields(password, { password = it }, confirmation, { confirmation = it }, !ui.busy, ui.fields["password"]?.firstOrNull())
                Button({ vm.reset(link, password, confirmation) { password = ""; confirmation = ""; completed = true } }, enabled = !ui.busy) {
                    Text(stringResource(Res.string.reset_password))
                }
            }
            link is AccountLink.Confirmation -> {
                Text(stringResource(if (link.changesEmail) Res.string.confirm_new_email_warning else Res.string.confirm_email_instructions))
                Button({ vm.confirm(link) { completed = true } }, enabled = !ui.busy) { Text(stringResource(Res.string.confirm_email)) }
            }
        }
        Feedback(ui.message, ui.error, ui.busy)
        TextButton(close, enabled = !ui.busy) { Text(stringResource(Res.string.return_to_app)) }
    }
}
