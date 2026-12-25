package com.example.apptemplate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.domain.account.usecase.*
import com.example.apptemplate.domain.settings.usecase.ObservePreferencesUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Application-level state and lifecycle integration; implementations remain in data modules. */
class AppViewModel(
    observeAccount: ObserveAccountUseCase,
    observePreferences: ObservePreferencesUseCase,
    private val refreshAccount: RefreshAccountUseCase,
    private val parseAccountLink: ParseAccountLinkUseCase,
) : ViewModel() {
    val account = observeAccount()
    val preferences = observePreferences()
    private var refreshJob: Job? = null

    init { refresh() }

    fun parseLink(raw: String) = parseAccountLink(raw)
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch { refreshAccount().collect { } }
    }
}
