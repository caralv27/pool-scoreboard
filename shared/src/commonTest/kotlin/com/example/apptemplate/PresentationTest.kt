package com.example.apptemplate

import com.example.apptemplate.common.RequestException
import com.example.apptemplate.common.Result
import com.example.apptemplate.data.settings.storage.PreferenceStorage
import com.example.apptemplate.di.appModule
import com.example.apptemplate.domain.account.model.*
import com.example.apptemplate.domain.account.repository.AccountRepository
import com.example.apptemplate.feature.auth.presentation.AuthViewModel
import com.example.apptemplate.feature.account.presentation.AccountViewModel
import com.example.apptemplate.feature.settings.presentation.SettingsViewModel
import com.example.apptemplate.design.UiText
import com.example.apptemplate.design.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.*

private class FakeAccountRepository : AccountRepository {
    override val state = MutableStateFlow<AuthState>(AuthState.SignedOut)
    var response: Flow<Result<Unit>> = flowOf(Result.Loading, Result.Success(Unit))
    var calls = 0
    var arguments = emptyList<String>()
    private fun action(vararg values: String) = flow {
        calls++
        arguments = values.toList()
        emitAll(response)
    }
    override fun refresh() = action()
    override fun login(email: String, password: String) = action(email, password)
    override fun register(name: String, email: String, password: String, confirmation: String) = action(name, email, password, confirmation)
    override fun logout() = action()
    override fun forgetDevice() = action()
    override fun resendVerification() = action()
    override fun forgotPassword(email: String) = action(email)
    override fun resetPassword(link: AccountLink.PasswordReset, password: String, confirmation: String) = action(link.email, link.token, password, confirmation)
    override fun confirm(link: AccountLink.Confirmation) = action(link.pathAndQuery)
    override fun updateProfile(name: String) = action(name)
    override fun changePassword(current: String, password: String, confirmation: String) = action(current, password, confirmation)
    override fun changeEmail(current: String, email: String) = action(current, email)
    override fun deleteAccount(current: String) = action(current)
}

@OptIn(ExperimentalCoroutinesApi::class)
class PresentationTest {
    private val preferences = mutableMapOf<String, String>()
    private fun graph(repository: AccountRepository) = koinApplication {
        modules(appModule, module {
            single<AccountRepository> { repository }
            single<PreferenceStorage> { object : PreferenceStorage {
                override fun read(key: String) = preferences[key]
                override fun write(key: String, value: String) { preferences[key] = value }
            } }
        })
    }

    @Test fun authResolvesFromTheRootAndPreservesBusyValidationAndSuccessCallbacks() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = FakeAccountRepository()
        val replies = Channel<Result<Unit>>(Channel.UNLIMITED)
        repository.response = flow { emit(Result.Loading); emit(replies.receive()) }
        val app = graph(repository)
        try {
            val vm = app.koin.get<AuthViewModel>()
            vm.login("bad", "password")
            assertTrue(vm.state.value.busy)
            vm.login("ignored", "ignored")
            runCurrent()
            assertEquals(1, repository.calls)
            assertEquals(listOf("bad", "password"), repository.arguments)
            replies.send(Result.Error(RequestException(422, "Invalid input", mapOf("email" to listOf("Invalid email")))))
            runCurrent()
            assertFalse(vm.state.value.busy)
            assertEquals(listOf("Invalid email"), vm.state.value.fields["email"])
            assertEquals(UiText.Dynamic("Invalid input"), vm.state.value.error)

            var completed = false
            vm.register("Test", "test@example.com", "password", "password") { completed = true }
            runCurrent()
            assertFalse(completed)
            replies.send(Result.Success(Unit))
            runCurrent()
            assertTrue(completed)
            assertFalse(vm.state.value.busy)
            assertEquals(UiText.Resource(Res.string.account_created), vm.state.value.message)
        } finally { app.close(); replies.close(); Dispatchers.resetMain() }
    }

    @Test fun accountFeedbackAndFormClearingOccurOnlyAfterASuccessfulUseCase() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = FakeAccountRepository()
        val app = graph(repository)
        try {
            val vm = app.koin.get<AccountViewModel>()
            var completed = false
            repository.response = flowOf(Result.Loading, Result.Error(RequestException(422, "Invalid", mapOf("email" to listOf("Unavailable")))))
            vm.email("current", "new@example.com") { completed = true }
            runCurrent()
            assertFalse(completed)
            assertFalse(vm.state.value.busy)
            assertEquals(UiText.Dynamic("Unavailable"), vm.state.value.error)

            repository.response = flowOf(Result.Loading, Result.Success(Unit))
            vm.email("current", "new@example.com") { completed = true }
            runCurrent()
            assertTrue(completed)
            assertEquals(UiText.Resource(Res.string.email_change_sent), vm.state.value.message)
            assertEquals(listOf("current", "new@example.com"), repository.arguments)
        } finally { app.close(); Dispatchers.resetMain() }
    }

    @Test fun settingsAndShellObserveTheSamePersistedPreferencesAndAccountState() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = FakeAccountRepository()
        val app = graph(repository)
        try {
            val shell = app.koin.get<AppViewModel>()
            val settings = app.koin.get<SettingsViewModel>()
            runCurrent()
            settings.theme("dark")
            settings.language("es")
            assertEquals(settings.preferences.value, shell.preferences.value)
            assertEquals("es", preferences["language"])
            assertEquals("dark", preferences["theme"])
            repository.state.value = AuthState.SignedIn(User("1", "Test", "test@example.com", true))
            assertIs<AuthState.SignedIn>(shell.account.value)

            repository.response = flowOf(Result.Loading, Result.Error(IllegalStateException("Offline")))
            settings.logout()
            runCurrent()
            assertFalse(settings.state.value.busy)
            assertEquals(UiText.Resource(Res.string.request_error), settings.state.value.error)
            assertIs<AuthState.SignedIn>(shell.account.value)
        } finally { app.close(); Dispatchers.resetMain() }
    }
}
