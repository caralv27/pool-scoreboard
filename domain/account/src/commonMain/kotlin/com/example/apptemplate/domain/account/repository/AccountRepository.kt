package com.example.apptemplate.domain.account.repository

import com.example.apptemplate.common.Result
import com.example.apptemplate.domain.account.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Individual-account lifecycle. Transport credentials never leave the data layer. */
interface AccountRepository {
    val state: StateFlow<AuthState>
    fun refresh(): Flow<Result<Unit>>
    fun login(email: String, password: String): Flow<Result<Unit>>
    fun register(name: String, email: String, password: String, confirmation: String): Flow<Result<Unit>>
    fun logout(): Flow<Result<Unit>>
    fun forgetDevice(): Flow<Result<Unit>>
    fun resendVerification(): Flow<Result<Unit>>
    fun forgotPassword(email: String): Flow<Result<Unit>>
    fun resetPassword(link: AccountLink.PasswordReset, password: String, confirmation: String): Flow<Result<Unit>>
    fun confirm(link: AccountLink.Confirmation): Flow<Result<Unit>>
    fun updateProfile(name: String): Flow<Result<Unit>>
    fun changePassword(current: String, password: String, confirmation: String): Flow<Result<Unit>>
    fun changeEmail(current: String, email: String): Flow<Result<Unit>>
    fun deleteAccount(current: String): Flow<Result<Unit>>
}

interface AccountLinkParser {
    fun parse(raw: String): AccountLink?
}
