package com.example.apptemplate.domain.home.usecase

import com.example.apptemplate.domain.home.repository.HomeRepository

class GetHomeSummaryUseCase(private val repository: HomeRepository) {
    operator fun invoke() = repository.getSummary()
}
