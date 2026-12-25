package com.example.apptemplate.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.common.RequestException
import com.example.apptemplate.common.Result
import com.example.apptemplate.design.UiText
import com.example.apptemplate.design.resources.*
import com.example.apptemplate.domain.account.usecase.LogoutUseCase
import com.example.apptemplate.domain.settings.usecase.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(val busy: Boolean = false, val message: UiText? = null, val error: UiText? = null)

class SettingsViewModel(
    observePreferences: ObservePreferencesUseCase,
    private val setTheme: SetThemeUseCase,
    private val setLanguage: SetLanguageUseCase,
    private val logoutAccount: LogoutUseCase,
) : ViewModel() {
    val preferences = observePreferences()
    private val mutableState = MutableStateFlow(SettingsUiState())
    val state = mutableState.asStateFlow()

    fun theme(value: String) = setTheme(value)
    fun language(value: String) = setLanguage(value)
    fun logout() {
        if (mutableState.value.busy) return
        mutableState.value = SettingsUiState(busy = true)
        viewModelScope.launch {
            logoutAccount().collect { result ->
                mutableState.value = when (result) {
                    Result.Loading -> SettingsUiState(busy = true)
                    is Result.Success -> SettingsUiState(message = UiText.Resource(Res.string.signed_out))
                    is Result.Error -> SettingsUiState(error = if (result.exception is RequestException) UiText.Dynamic(result.exception.message.orEmpty())
                        else UiText.Resource(Res.string.request_error))
                }
            }
        }
    }
}
