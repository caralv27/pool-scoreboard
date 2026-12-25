package com.example.apptemplate.domain.account.model

sealed interface AccountLink {
    data class PasswordReset(val email: String, val token: String) : AccountLink
    data class Confirmation(val pathAndQuery: String, val changesEmail: Boolean) : AccountLink
}
