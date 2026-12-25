package com.example.apptemplate.data.account.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    @SerialName("email_verified") val emailVerified: Boolean,
    @SerialName("pending_email") val pendingEmail: String? = null,
)

@Serializable
data class SessionDto(val token: String, val user: UserDto)
