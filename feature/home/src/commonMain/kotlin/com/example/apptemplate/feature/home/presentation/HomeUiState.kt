package com.example.apptemplate.feature.home.presentation

import com.example.apptemplate.domain.home.model.HomeSummary

data class HomeUiState(
    val summary: HomeSummary? = null,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)
