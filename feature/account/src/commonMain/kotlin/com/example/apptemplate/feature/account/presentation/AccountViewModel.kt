package com.example.apptemplate.feature.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.domain.account.usecase.*
import com.example.apptemplate.common.Result
import com.example.apptemplate.common.RequestException
import com.example.apptemplate.design.UiText
import com.example.apptemplate.design.resources.*
import org.jetbrains.compose.resources.StringResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AccountUiState(val busy: Boolean = false, val message: UiText? = null, val error: UiText? = null)

class AccountViewModel(
    private val updateProfile: UpdateProfileUseCase,
    private val changePassword: ChangePasswordUseCase,
    private val changeEmail: ChangeEmailUseCase,
    private val deleteAccount: DeleteAccountUseCase,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AccountUiState())
    val state = mutableState.asStateFlow()

    fun profile(name: String) = run(Res.string.profile_saved, updateProfile(name))
    fun password(current: String, password: String, confirmation: String) = run(Res.string.password_changed, changePassword(current, password, confirmation))
    fun email(current: String, email: String, done: () -> Unit) = run(Res.string.email_change_sent, changeEmail(current, email), done)
    fun delete(current: String) = run(Res.string.account_deleted, deleteAccount(current))

    private fun run(message: StringResource, operation: Flow<Result<Unit>>, onSuccess: () -> Unit = {}) {
        if (mutableState.value.busy) return
        mutableState.value = AccountUiState(busy = true)
        viewModelScope.launch {
            operation.collect { result ->
                when (result) {
                    Result.Loading -> mutableState.value = AccountUiState(busy = true)
                    is Result.Success -> {
                        mutableState.value = AccountUiState(message = UiText.Resource(message))
                        onSuccess()
                    }
                    is Result.Error -> {
                        val error = result.exception
                        mutableState.value = AccountUiState(error = if (error is RequestException) UiText.Dynamic(error.errors.values.flatten().joinToString("\n").ifBlank { error.message })
                            else UiText.Resource(Res.string.request_error))
                    }
                }
            }
        }
    }
}
