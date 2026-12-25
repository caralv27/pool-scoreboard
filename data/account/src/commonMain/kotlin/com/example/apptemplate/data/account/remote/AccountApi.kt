package com.example.apptemplate.data.account.remote

import com.example.apptemplate.data.account.model.UserDto
import com.example.apptemplate.data.account.model.SessionDto
import com.example.apptemplate.domain.account.model.AccountLink

import com.example.apptemplate.network.ApiClient
import com.example.apptemplate.network.ApiJson
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive

class AccountApi(private val api: ApiClient) {
    suspend fun login(email: String, password: String): SessionDto = ApiJson.decodeFromJsonElement(
        api.request("/api/auth/login", HttpMethod.Post, mapOf("email" to email, "password" to password, "device_name" to "App Template")),
    )

    suspend fun register(name: String, email: String, password: String, confirmation: String) {
        api.request("/api/auth/register", HttpMethod.Post, mapOf(
            "name" to name, "email" to email, "password" to password, "password_confirmation" to confirmation,
        ))
    }

    suspend fun user(token: String): UserDto = ApiJson.decodeFromJsonElement(api.request("/api/me", token = token).getValue("data"))

    suspend fun logout(token: String) { api.request("/api/auth/logout", HttpMethod.Post, token = token) }

    suspend fun resendVerification(token: String) {
        api.request("/api/auth/email/verification-notification", HttpMethod.Post, token = token)
    }

    suspend fun forgotPassword(email: String) {
        api.request("/api/auth/forgot-password", HttpMethod.Post, mapOf("email" to email))
    }

    suspend fun resetPassword(email: String, token: String, password: String, confirmation: String) {
        api.request("/api/auth/reset-password", HttpMethod.Post, mapOf(
            "email" to email, "token" to token, "password" to password, "password_confirmation" to confirmation,
        ))
    }

    suspend fun updateProfile(token: String, name: String): UserDto = ApiJson.decodeFromJsonElement(
        api.request("/api/me", HttpMethod.Patch, mapOf("name" to name), token).getValue("data"),
    )

    suspend fun changePassword(token: String, current: String, password: String, confirmation: String) {
        api.request("/api/me/password", HttpMethod.Put, mapOf(
            "current_password" to current, "password" to password, "password_confirmation" to confirmation,
        ), token)
    }

    suspend fun changeEmail(token: String, current: String, email: String) {
        api.request("/api/me/email", HttpMethod.Post, mapOf("current_password" to current, "email" to email), token)
    }

    suspend fun deleteAccount(token: String, current: String) {
        api.request("/api/me", HttpMethod.Delete, mapOf("current_password" to current), token)
    }

    suspend fun confirm(link: AccountLink.Confirmation): String = api.request(
        "/api/auth/confirm-email", HttpMethod.Post, mapOf("url" to api.origin + link.pathAndQuery),
    )
        .getValue("message").jsonPrimitive.content
}
