package com.example.apptemplate.data.account

import com.example.apptemplate.data.account.session.SessionManager
import com.example.apptemplate.data.account.storage.TokenStorage
import com.example.apptemplate.data.account.remote.AccountApi
import com.example.apptemplate.data.account.datasource.*
import com.example.apptemplate.domain.account.model.*

import com.example.apptemplate.network.*
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

private class MemoryTokens(var token: String? = null) : TokenStorage {
    override suspend fun read() = token
    override suspend fun write(token: String) { this.token = token }
    override suspend fun clear() { token = null }
}

class SessionManagerTest {
    @Test fun authenticatedClientClearsARevokedHomeSession() = runTest {
        val storage = MemoryTokens("revoked")
        val client = createHttpClient(MockEngine { request ->
            assertEquals("/api/home", request.url.encodedPath)
            assertEquals("Bearer revoked", request.headers[HttpHeaders.Authorization])
            respond("{}", HttpStatusCode.Unauthorized)
        })
        try {
            val api = ApiClient(client, "https://api.example.com")
            val manager = SessionManager(AccountRemoteDataSourceImpl(AccountApi(api)), storage)
            assertEquals(401, assertFailsWith<ApiException> { AuthenticatedApiClient(api, manager).request("/api/home") }.status)
            assertNull(storage.token)
            assertEquals(AuthState.SignedOut, manager.state.value)
        } finally { client.close() }
    }
    private val user = """{"id":"1","name":"Test","email":"test@example.com","email_verified":true,"pending_email":null}"""
    private fun repository(handler: MockRequestHandler): AccountRemoteDataSource = AccountRemoteDataSourceImpl(AccountApi(
        ApiClient(createHttpClient(MockEngine(handler)), "https://api.example.com"),
    ))

    @Test fun startsSignedOutWithoutASavedToken() = runTest {
        val manager = SessionManager(repository { error("Should not request the network") }, MemoryTokens())
        manager.refresh()
        assertEquals(AuthState.SignedOut, manager.state.value)
    }

    @Test fun validatesASavedSessionBeforeEnteringTheApp() = runTest {
        val manager = SessionManager(repository { request ->
            assertEquals("Bearer saved", request.headers[HttpHeaders.Authorization])
            respond("""{"data":$user}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, MemoryTokens("saved"))
        manager.refresh()
        assertEquals("1", (manager.state.value as AuthState.SignedIn).user.id)
    }

    @Test fun unverifiedUsersRemainIdentifiableToTheNavigationGate() = runTest {
        val manager = SessionManager(repository {
            respond("""{"data":${user.replace(":true", ":false")}}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, MemoryTokens("saved"))
        manager.refresh()
        assertFalse((manager.state.value as AuthState.SignedIn).user.emailVerified)
    }

    @Test fun removesAnExpiredOrRevokedSession() = runTest {
        val storage = MemoryTokens("revoked")
        val manager = SessionManager(repository { respond("{}", HttpStatusCode.Unauthorized) }, storage)
        manager.refresh()
        assertNull(storage.token)
        assertEquals(AuthState.SignedOut, manager.state.value)
    }

    @Test fun doesNotTreatOfflineStartupAsAnAuthenticatedSession() = runTest {
        val storage = MemoryTokens("saved")
        val manager = SessionManager(repository { error("Offline") }, storage)
        manager.refresh()
        assertIs<AuthState.Unavailable>(manager.state.value)
        assertEquals("saved", storage.token)
    }

    @Test fun persistsTokenBeforePublishingSuccessfulLogin() = runTest {
        val storage = MemoryTokens()
        val manager = SessionManager(repository {
            respond("""{"token":"new-token","user":$user}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, storage)
        manager.login("test@example.com", "password")
        assertEquals("new-token", storage.token)
        assertIs<AuthState.SignedIn>(manager.state.value)
    }

    @Test fun doesNotPublishLoginWhenSecureStorageFails() = runTest {
        val storage = object : TokenStorage {
            override suspend fun read(): String? = null
            override suspend fun write(token: String) { error("Storage unavailable") }
            override suspend fun clear() {}
        }
        val manager = SessionManager(repository {
            respond("""{"token":"new-token","user":$user}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, storage)
        assertFailsWith<IllegalStateException> { manager.login("test@example.com", "password") }
        assertFalse(manager.state.value is AuthState.SignedIn)
    }

    @Test fun logoutRevokesBeforeClearingTheLocalToken() = runTest {
        val storage = MemoryTokens("saved")
        val manager = SessionManager(repository { request ->
            assertEquals("/api/auth/logout", request.url.encodedPath)
            assertEquals("saved", storage.token)
            respond("", HttpStatusCode.NoContent)
        }, storage)
        manager.logout()
        assertNull(storage.token)
        assertEquals(AuthState.SignedOut, manager.state.value)
    }

    @Test fun offlineLogoutDoesNotPretendTheServerTokenWasRevoked() = runTest {
        val storage = MemoryTokens("saved")
        val manager = SessionManager(repository { error("Offline") }, storage)
        assertFailsWith<IllegalStateException> { manager.logout() }
        assertEquals("saved", storage.token)
    }

    @Test fun emailConfirmationDoesNotSendTheDeviceTokenAndClearsTheOldSession() = runTest {
        val storage = MemoryTokens("saved")
        val manager = SessionManager(repository { request ->
            assertNull(request.headers[HttpHeaders.Authorization])
            assertEquals(HttpMethod.Post, request.method)
            respond("""{"message":"Updated"}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, storage)
        assertEquals("Updated", manager.confirm(AccountLink.Confirmation("/email/change/1/hash?signature=test", true)))
        assertNull(storage.token)
        assertEquals(AuthState.SignedOut, manager.state.value)
    }

    @Test fun preservesValidationErrorsForTheUi() = runTest {
        val repo = repository { respond("""{"message":"Invalid input","errors":{"email":["Invalid email"]}}""", HttpStatusCode.UnprocessableEntity) }
        val error = assertFailsWith<ApiException> { repo.login("wrong", "password") }
        assertEquals(listOf("Invalid email"), error.errors["email"])
        assertEquals(422, error.status)
    }

    @Test fun verificationClearsARevokedSavedSessionInsteadOfLeavingItSignedIn() = runTest {
        val storage = MemoryTokens("revoked")
        val manager = SessionManager(repository { request ->
            if (request.url.encodedPath == "/api/auth/confirm-email") {
                assertNull(request.headers[HttpHeaders.Authorization])
                respond("""{"message":"Verified"}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
            } else respond("{}", HttpStatusCode.Unauthorized)
        }, storage)
        assertEquals("Verified", manager.confirm(AccountLink.Confirmation("/email/verify/1/hash?signature=test", false)))
        assertNull(storage.token)
        assertEquals(AuthState.SignedOut, manager.state.value)
    }
}
