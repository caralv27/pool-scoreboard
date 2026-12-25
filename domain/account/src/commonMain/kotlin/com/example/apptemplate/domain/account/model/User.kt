package com.example.apptemplate.domain.account.model

data class User(
    val id: String,
    val name: String,
    val email: String,
    val emailVerified: Boolean,
    val pendingEmail: String? = null,
)

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class Unavailable(val message: String) : AuthState
    data class SignedIn(val user: User) : AuthState
}
