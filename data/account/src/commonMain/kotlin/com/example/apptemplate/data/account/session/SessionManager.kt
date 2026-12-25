package com.example.apptemplate.data.account.session

import com.example.apptemplate.domain.account.model.*
import com.example.apptemplate.data.account.mapper.toDomain
import com.example.apptemplate.data.account.datasource.AccountRemoteDataSource
import com.example.apptemplate.data.account.storage.TokenStorage

import com.example.apptemplate.network.ApiException
import com.example.apptemplate.network.AuthenticatedSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SessionManager(private val repository: AccountRemoteDataSource, private val storage: TokenStorage) : AuthenticatedSession {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<AuthState>(AuthState.Loading)
    val state = mutableState.asStateFlow()

    suspend fun refresh() = mutex.withLock {
        try {
            val token = storage.read()
            mutableState.value = if (token == null) AuthState.SignedOut else AuthState.SignedIn(repository.user(token).toDomain())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (error is ApiException && error.status == 401) clear()
            else if (mutableState.value !is AuthState.SignedIn) mutableState.value = AuthState.Unavailable("Unable to verify your saved session. Check your connection and retry.")
            else throw error
        }
    }

    suspend fun login(email: String, password: String) = mutex.withLock {
        val session = repository.login(email, password)
        storage.write(session.token)
        mutableState.value = AuthState.SignedIn(session.user.toDomain())
    }

    suspend fun logout() = authenticated { token -> repository.logout(token); clear() }
    suspend fun forgetDevice() = mutex.withLock { clear() }
    suspend fun resendVerification() = authenticated { repository.resendVerification(it) }
    suspend fun updateProfile(name: String) = authenticated { mutableState.value = AuthState.SignedIn(repository.updateProfile(it, name).toDomain()) }
    suspend fun changeEmail(current: String, email: String) = authenticated {
        repository.changeEmail(it, current, email)
        mutableState.value = AuthState.SignedIn(repository.user(it).toDomain())
    }
    suspend fun changePassword(current: String, password: String, confirmation: String) = authenticated {
        repository.changePassword(it, current, password, confirmation)
        clear()
    }
    suspend fun deleteAccount(current: String) = authenticated { repository.deleteAccount(it, current); clear() }

    suspend fun confirm(link: AccountLink.Confirmation): String = mutex.withLock {
        val message = repository.confirm(link)
        if (link.changesEmail) clear()
        else storage.read()?.let {
            try { mutableState.value = AuthState.SignedIn(repository.user(it).toDomain()) }
            catch (error: ApiException) { if (error.status == 401) clear() else throw error }
        }
        message
    }

    private suspend fun authenticated(action: suspend (String) -> Unit) = withToken(action)

    override suspend fun <T> withToken(action: suspend (String) -> T): T = mutex.withLock {
        try {
            action(storage.read() ?: throw ApiException(401, "Sign in again to continue."))
        } catch (error: ApiException) {
            if (error.status == 401) clear()
            if (error.status == 403) {
                storage.read()?.let { mutableState.value = AuthState.SignedIn(repository.user(it).toDomain()) }
            }
            throw error
        }
    }

    private suspend fun clear() {
        storage.clear()
        mutableState.value = AuthState.SignedOut
    }
}
