package com.example.apptemplate.network

import com.example.apptemplate.common.RequestException

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.*

val ApiJson = Json { ignoreUnknownKeys = true }

fun createHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) {
    followRedirects = false
    install(ContentNegotiation) { json(ApiJson) }
    install(HttpTimeout) { requestTimeoutMillis = 20_000; connectTimeoutMillis = 15_000 }
}

class ApiException(status: Int, message: String, errors: Map<String, List<String>> = emptyMap()) : RequestException(status, message, errors)

class ApiClient(private val client: HttpClient, val origin: String) {
    suspend fun request(
        path: String,
        method: HttpMethod = HttpMethod.Get,
        data: Map<String, String>? = null,
        token: String? = null,
    ): JsonObject {
        require(path.startsWith("/") && !path.startsWith("//"))
        val response = client.request(origin + path) {
            this.method = method
            accept(ContentType.Application.Json)
            if (token != null) bearerAuth(token)
            if (data != null) { contentType(ContentType.Application.Json); setBody(data) }
        }
        val body = response.bodyAsText()
        val payload = runCatching { ApiJson.parseToJsonElement(body).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        if (response.status.value !in 200..299) {
            val fields = (payload["errors"] as? JsonObject)?.mapValues { (_, value) ->
                (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
            } ?: emptyMap()
            val message = (payload["message"] as? JsonPrimitive)?.contentOrNull
                ?: "The request could not be completed (${response.status.value})."
            throw ApiException(response.status.value, message, fields)
        }
        if (body.isNotBlank() && payload.isEmpty()) error("Invalid API response")
        return payload
    }
}
