package com.example.apptemplate.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow

fun <T> resultFlow(action: suspend () -> T): Flow<Result<T>> = flow {
    emit(Result.Loading)
    emit(Result.Success(action()))
}.catch { error ->
    if (error is CancellationException) throw error
    emit(Result.Error(error))
}
