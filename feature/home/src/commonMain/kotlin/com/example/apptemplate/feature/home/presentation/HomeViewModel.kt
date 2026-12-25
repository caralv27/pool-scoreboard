package com.example.apptemplate.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.common.Result
import com.example.apptemplate.domain.home.usecase.GetHomeSummaryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val getHomeSummary: GetHomeSummaryUseCase
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState())
    val uiState = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            getHomeSummary().collect { result ->
                mutableState.value = when (result) {
                    Result.Loading -> mutableState.value.copy(isLoading = true, hasError = false)
                    is Result.Success -> HomeUiState(summary = result.data)
                    is Result.Error -> mutableState.value.copy(isLoading = false, hasError = true)
                }
            }
        }
    }
}
