package com.example.apptemplate.feature.home

import com.example.apptemplate.common.Result
import com.example.apptemplate.domain.home.model.HomeSummary
import com.example.apptemplate.domain.home.repository.HomeRepository
import com.example.apptemplate.feature.home.di.homeFeatureModule
import com.example.apptemplate.domain.home.di.homeModule
import com.example.apptemplate.feature.home.presentation.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @Test fun resolvesModuleOwnedUseCaseAndViewModelAndHandlesRefreshFailureAndRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val responses = Channel<Result<HomeSummary>>(Channel.UNLIMITED)
        var calls = 0
        val repository = object : HomeRepository {
            override fun getSummary(): Flow<Result<HomeSummary>> = flow {
                calls++
                emit(Result.Loading)
                emit(responses.receive())
            }
        }
        val koin = koinApplication {
            modules(homeModule, homeFeatureModule, module { single<HomeRepository> { repository } })
        }
        try {
            val viewModel = koin.koin.get<HomeViewModel>()
            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            viewModel.refresh()
            runCurrent()
            assertEquals(1, calls, "Concurrent refreshes must not duplicate requests")

            val summary = HomeSummary("Test", "test@example.com")
            responses.send(Result.Success(summary))
            runCurrent()
            assertEquals(summary, viewModel.uiState.value.summary)
            assertFalse(viewModel.uiState.value.isLoading)

            viewModel.refresh()
            runCurrent()
            assertEquals(summary, viewModel.uiState.value.summary)
            responses.send(Result.Error(IllegalStateException("Offline")))
            runCurrent()
            assertTrue(viewModel.uiState.value.hasError)
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(summary, viewModel.uiState.value.summary)

            viewModel.refresh()
            runCurrent()
            assertFalse(viewModel.uiState.value.hasError)
            responses.send(Result.Success(summary.copy(name = "Updated")))
            runCurrent()
            assertEquals("Updated", viewModel.uiState.value.summary?.name)
            assertFalse(viewModel.uiState.value.hasError)
            assertEquals(3, calls)
        } finally {
            koin.close()
            responses.close()
            Dispatchers.resetMain()
        }
    }
}
