package com.example.apptemplate.data.account.repository

import com.example.apptemplate.common.resultFlow
import com.example.apptemplate.data.account.datasource.AccountRemoteDataSource
import com.example.apptemplate.data.account.session.SessionManager
import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.domain.account.repository.AccountRepository

class AccountRepositoryImpl(
    private val remote: AccountRemoteDataSource,
    private val session: SessionManager,
) : AccountRepository {
    override val state = session.state
    override fun refresh() = resultFlow { session.refresh() }
    override fun login(email: String, password: String) = resultFlow { session.login(email, password) }
    override fun register(name: String, email: String, password: String, confirmation: String) = resultFlow { remote.register(name, email, password, confirmation) }
    override fun logout() = resultFlow { session.logout() }
    override fun forgetDevice() = resultFlow { session.forgetDevice() }
    override fun resendVerification() = resultFlow { session.resendVerification() }
    override fun forgotPassword(email: String) = resultFlow { remote.forgotPassword(email) }
    override fun resetPassword(link: AccountLink.PasswordReset, password: String, confirmation: String) = resultFlow {
        remote.resetPassword(link.email, link.token, password, confirmation)
        session.forgetDevice()
    }
    override fun confirm(link: AccountLink.Confirmation) = resultFlow { session.confirm(link); Unit }
    override fun updateProfile(name: String) = resultFlow { session.updateProfile(name) }
    override fun changePassword(current: String, password: String, confirmation: String) = resultFlow { session.changePassword(current, password, confirmation) }
    override fun changeEmail(current: String, email: String) = resultFlow { session.changeEmail(current, email) }
    override fun deleteAccount(current: String) = resultFlow { session.deleteAccount(current) }
}
