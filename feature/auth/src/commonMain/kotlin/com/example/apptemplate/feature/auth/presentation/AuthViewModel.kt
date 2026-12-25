package com.example.apptemplate.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.domain.account.usecase.*
import com.example.apptemplate.common.Result
import com.example.apptemplate.common.RequestException
import com.example.apptemplate.design.UiText
import com.example.apptemplate.design.resources.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(val busy: Boolean = false, val message: UiText? = null, val error: UiText? = null, val fields: Map<String, List<String>> = emptyMap())

class AuthViewModel(
    private val loginAccount: LoginUseCase,
    private val registerAccount: RegisterUseCase,
    private val forgotPassword: ForgotPasswordUseCase,
    private val resendVerification: ResendVerificationUseCase,
    private val refreshAccount: RefreshAccountUseCase,
    private val logoutAccount: LogoutUseCase,
    private val forgetDevice: ForgetDeviceUseCase,
    private val confirmEmail: ConfirmEmailUseCase,
    private val resetPassword: ResetPasswordUseCase,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AuthUiState())
    val state = mutableState.asStateFlow()

    fun clearFeedback() { if (!mutableState.value.busy) mutableState.value = AuthUiState() }
    fun login(email: String, password: String) = run(loginAccount(email, password))
    fun register(name: String, email: String, password: String, confirmation: String, done: () -> Unit) = run(registerAccount(name, email, password, confirmation)) {
        mutableState.value = AuthUiState(message = UiText.Resource(Res.string.account_created))
        done()
    }
    fun forgot(email: String) = run(forgotPassword(email)) {
        mutableState.value = AuthUiState(message = UiText.Resource(Res.string.reset_link_sent))
    }
    fun resend() = run(resendVerification()) {
        mutableState.value = AuthUiState(message = UiText.Resource(Res.string.verification_sent))
    }
    fun refresh() = run(refreshAccount())
    fun logout() = run(logoutAccount())
    fun forget() = run(forgetDevice())
    fun confirm(link: AccountLink.Confirmation, done: () -> Unit) = run(confirmEmail(link)) {
        mutableState.value = AuthUiState(message = UiText.Resource(if (link.changesEmail) Res.string.email_changed else Res.string.email_confirmed))
        done()
    }
    fun reset(link: AccountLink.PasswordReset, password: String, confirmation: String, done: () -> Unit) = run(resetPassword(link, password, confirmation)) {
        mutableState.value = AuthUiState(message = UiText.Resource(Res.string.password_reset_complete))
        done()
    }

    private fun run(operation: Flow<Result<Unit>>, onSuccess: () -> Unit = {}) {
        if (mutableState.value.busy) return
        mutableState.value = AuthUiState(busy = true)
        viewModelScope.launch {
            operation.collect { result ->
                when (result) {
                    Result.Loading -> mutableState.value = AuthUiState(busy = true)
                    is Result.Success -> {
                        mutableState.value = AuthUiState()
                        onSuccess()
                    }
                    is Result.Error -> {
                        val error = result.exception
                        mutableState.value = if (error is RequestException) AuthUiState(error = UiText.Dynamic(error.message), fields = error.errors)
                        else AuthUiState(error = UiText.Resource(Res.string.session_request_error))
                    }
                }
            }
        }
    }
}
