package com.example.apptemplate.domain.home.repository

import com.example.apptemplate.common.Result
import com.example.apptemplate.domain.home.model.HomeSummary
import kotlinx.coroutines.flow.Flow

interface HomeRepository {
    fun getSummary(): Flow<Result<HomeSummary>>
}
