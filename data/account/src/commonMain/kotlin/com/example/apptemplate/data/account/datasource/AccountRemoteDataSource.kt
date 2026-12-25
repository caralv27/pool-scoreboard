package com.example.apptemplate.data.account.datasource

import com.example.apptemplate.data.account.model.SessionDto
import com.example.apptemplate.data.account.model.UserDto
import com.example.apptemplate.data.account.remote.AccountApi
import com.example.apptemplate.domain.account.model.AccountLink

interface AccountRemoteDataSource {
    suspend fun login(email: String, password: String): SessionDto
    suspend fun register(name: String, email: String, password: String, confirmation: String)
    suspend fun user(token: String): UserDto
    suspend fun logout(token: String)
    suspend fun resendVerification(token: String)
    suspend fun forgotPassword(email: String)
    suspend fun resetPassword(email: String, token: String, password: String, confirmation: String)
    suspend fun updateProfile(token: String, name: String): UserDto
    suspend fun changePassword(token: String, current: String, password: String, confirmation: String)
    suspend fun changeEmail(token: String, current: String, email: String)
    suspend fun deleteAccount(token: String, current: String)
    suspend fun confirm(link: AccountLink.Confirmation): String
}

class AccountRemoteDataSourceImpl(private val api: AccountApi) : AccountRemoteDataSource {
    override suspend fun login(email: String, password: String) = api.login(email, password)
    override suspend fun register(name: String, email: String, password: String, confirmation: String) = api.register(name, email, password, confirmation)
    override suspend fun user(token: String) = api.user(token)
    override suspend fun logout(token: String) = api.logout(token)
    override suspend fun resendVerification(token: String) = api.resendVerification(token)
    override suspend fun forgotPassword(email: String) = api.forgotPassword(email)
    override suspend fun resetPassword(email: String, token: String, password: String, confirmation: String) = api.resetPassword(email, token, password, confirmation)
    override suspend fun updateProfile(token: String, name: String) = api.updateProfile(token, name)
    override suspend fun changePassword(token: String, current: String, password: String, confirmation: String) = api.changePassword(token, current, password, confirmation)
    override suspend fun changeEmail(token: String, current: String, email: String) = api.changeEmail(token, current, email)
    override suspend fun deleteAccount(token: String, current: String) = api.deleteAccount(token, current)
    override suspend fun confirm(link: AccountLink.Confirmation) = api.confirm(link)
}
