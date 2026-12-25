package com.example.apptemplate.data.home

import com.example.apptemplate.common.Result
import com.example.apptemplate.data.home.datasource.*
import com.example.apptemplate.data.home.model.HomeSummaryDto
import com.example.apptemplate.data.home.repository.HomeRepositoryImpl
import com.example.apptemplate.data.home.di.homeDataModule
import com.example.apptemplate.domain.home.di.homeModule
import com.example.apptemplate.domain.home.model.HomeSummary
import com.example.apptemplate.domain.home.usecase.GetHomeSummaryUseCase
import com.example.apptemplate.network.*
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.*

class HomeRepositoryTest {
    @Test fun loadsUnversionedHomeWithTheSessionTokenAndMapsTheDto() = runTest {
        val client = createHttpClient(MockEngine { request ->
            assertEquals("/api/home", request.url.encodedPath)
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("Bearer saved", request.headers[HttpHeaders.Authorization])
            respond("""{"data":{"name":"Test","email":"test@example.com","ignored":true}}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        })
        try {
            val session = object : AuthenticatedSession {
                override suspend fun <T> withToken(action: suspend (String) -> T) = action("saved")
            }
            val koin = koinApplication {
                modules(homeModule, homeDataModule, module {
                    single { AuthenticatedApiClient(ApiClient(client, "https://api.example.com"), session) }
                })
            }
            try {
                assertEquals(listOf(Result.Loading, Result.Success(HomeSummary("Test", "test@example.com"))),
                    koin.koin.get<GetHomeSummaryUseCase>()().toList())
            } finally { koin.close() }
        } finally { client.close() }
    }

    @Test fun emitsFailureAfterLoadingAndCanRetry() = runTest {
        val failure = IllegalStateException("Offline")
        var fail = true
        val repository = HomeRepositoryImpl(object : HomeRemoteDataSource {
            override suspend fun getSummary(): HomeSummaryDto {
                if (fail) throw failure
                return HomeSummaryDto("Test", "test@example.com")
            }
        })
        assertEquals(listOf(Result.Loading, Result.Error(failure)), repository.getSummary().toList())
        fail = false
        assertIs<Result.Success<HomeSummary>>(repository.getSummary().toList().last())
    }

    @Test fun doesNotConvertCancellationIntoAnError() = runTest {
        val repository = HomeRepositoryImpl(object : HomeRemoteDataSource {
            override suspend fun getSummary(): HomeSummaryDto = throw CancellationException("Cancelled")
        })
        assertFailsWith<CancellationException> { repository.getSummary().toList() }
    }
}
