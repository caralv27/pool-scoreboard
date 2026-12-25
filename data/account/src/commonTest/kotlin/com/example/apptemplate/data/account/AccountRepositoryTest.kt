package com.example.apptemplate.data.account

import com.example.apptemplate.common.Result
import com.example.apptemplate.common.RequestException
import com.example.apptemplate.data.account.di.accountDataModule
import com.example.apptemplate.data.account.storage.TokenStorage
import com.example.apptemplate.domain.account.di.accountModule
import com.example.apptemplate.domain.account.model.*
import com.example.apptemplate.domain.account.usecase.*
import com.example.apptemplate.network.*
import com.example.apptemplate.network.di.networkModule
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.*

private class TestTokens(var token: String? = null) : TokenStorage {
    override suspend fun read() = token
    override suspend fun write(token: String) { this.token = token }
    override suspend fun clear() { token = null }
}

private class AccountGraph(val tokens: TestTokens = TestTokens(), handler: MockRequestHandler) {
    private val app = koinApplication {
        modules(accountModule, accountDataModule("https://api.example.com", "apptemplate"), networkModule("https://api.example.com"), module {
            single<TokenStorage> { tokens }
            single<HttpClientEngine> { MockEngine(handler) }
        })
    }
    val koin = app.koin
    fun close() { koin.get<HttpClient>().close(); app.close() }
}

class AccountRepositoryTest {
    @Test fun moduleGraphMapsTransportModelsAndSharesSessionStateWithAuthenticatedNetworking() = runTest {
        val graph = AccountGraph { request ->
            when (request.url.encodedPath) {
                "/api/auth/login" -> respond("""{"token":"saved","user":{"id":"42","name":"Test","email":"old@example.com","email_verified":true,"pending_email":"new@example.com","ignored":true}}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"))
                "/api/home" -> {
                    assertEquals("Bearer saved", request.headers[HttpHeaders.Authorization])
                    respond("{}", HttpStatusCode.Unauthorized)
                }
                else -> error("Unexpected request")
            }
        }
        try {
            assertEquals(listOf(Result.Loading, Result.Success(Unit)), graph.koin.get<LoginUseCase>()("old@example.com", "password").toList())
            val user = (graph.koin.get<ObserveAccountUseCase>()().value as AuthState.SignedIn).user
            assertEquals(User("42", "Test", "old@example.com", true, "new@example.com"), user)
            assertEquals("saved", graph.tokens.token)
            assertFailsWith<RequestException> { graph.koin.get<AuthenticatedApiClient>().request("/api/home") }
            assertEquals(AuthState.SignedOut, graph.koin.get<ObserveAccountUseCase>()().value)
            assertNull(graph.tokens.token)
        } finally { graph.close() }
    }

    @Test fun exposesTransportNeutralValidationFailureAndAllowsRetry() = runTest {
        var calls = 0
        val graph = AccountGraph {
            calls++
            if (calls == 1) respond("""{"message":"Invalid input","errors":{"email":["Invalid email"]}}""", HttpStatusCode.UnprocessableEntity)
            else respond("""{"message":"Created"}""", HttpStatusCode.Created)
        }
        try {
            val register = graph.koin.get<RegisterUseCase>()
            val results = register("Test", "invalid", "password", "password").toList()
            assertEquals(Result.Loading, results.first())
            val error = assertIs<RequestException>(assertIs<Result.Error>(results.last()).exception)
            assertEquals(422, error.status)
            assertEquals(listOf("Invalid email"), error.errors["email"])
            assertNull(graph.tokens.token)
            assertEquals(Result.Success(Unit), register("Test", "test@example.com", "password", "password").toList().last())
        } finally { graph.close() }
    }

    @Test fun failedPasswordResetDoesNotClearAnExistingDeviceSession() = runTest {
        val graph = AccountGraph(TestTokens("saved")) { respond("{}", HttpStatusCode.UnprocessableEntity) }
        try {
            val results = graph.koin.get<ResetPasswordUseCase>()(AccountLink.PasswordReset("test@example.com", "reset"), "new", "new").toList()
            assertIs<Result.Error>(results.last())
            assertEquals("saved", graph.tokens.token)
        } finally { graph.close() }
    }

    @Test fun cancellationIsNotReportedAsAFailureOrSuccessfulRegistration() = runTest {
        val graph = AccountGraph { throw CancellationException("Cancelled") }
        try {
            assertFailsWith<CancellationException> { graph.koin.get<RegisterUseCase>()("Test", "test@example.com", "new", "new").toList() }
            assertNull(graph.tokens.token)
        } finally { graph.close() }
    }

    @Test fun domainLinkUseCaseUsesTheConfiguredBackendAndCustomScheme() {
        val graph = AccountGraph { error("Must not request network") }
        try {
            val parse = graph.koin.get<ParseAccountLinkUseCase>()
            assertNull(parse("https://other.example.com/reset-password/abc?email=test@example.com"))
            assertEquals(AccountLink.PasswordReset("test@example.com", "abc"), parse("https://api.example.com/reset-password/abc?email=test@example.com"))
        } finally { graph.close() }
    }
}
