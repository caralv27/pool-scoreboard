package com.example.apptemplate.network

import io.ktor.http.HttpMethod

/** Session ownership remains in auth; data modules only receive an authenticated client. */
interface AuthenticatedSession {
    suspend fun <T> withToken(action: suspend (String) -> T): T
}

class AuthenticatedApiClient(private val api: ApiClient, private val session: AuthenticatedSession) {
    suspend fun request(path: String, method: HttpMethod = HttpMethod.Get, data: Map<String, String>? = null) =
        session.withToken { token -> api.request(path, method, data, token) }
}
