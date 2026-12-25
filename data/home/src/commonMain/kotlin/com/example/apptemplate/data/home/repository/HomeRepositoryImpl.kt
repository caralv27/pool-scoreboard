package com.example.apptemplate.data.home.repository

import com.example.apptemplate.common.Result
import com.example.apptemplate.data.home.datasource.HomeRemoteDataSource
import com.example.apptemplate.data.home.mapper.toDomain
import com.example.apptemplate.domain.home.model.HomeSummary
import com.example.apptemplate.domain.home.repository.HomeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow

class HomeRepositoryImpl(private val remoteDataSource: HomeRemoteDataSource) : HomeRepository {
    override fun getSummary(): Flow<Result<HomeSummary>> = flow {
        emit(Result.Loading)
        emit(Result.Success(remoteDataSource.getSummary().toDomain()))
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(Result.Error(error))
    }
}
