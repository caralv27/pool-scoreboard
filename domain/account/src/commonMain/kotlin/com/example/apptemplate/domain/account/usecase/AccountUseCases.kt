package com.example.apptemplate.domain.account.usecase

import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.domain.account.repository.AccountLinkParser
import com.example.apptemplate.domain.account.repository.AccountRepository

class ObserveAccountUseCase(private val repository: AccountRepository) {
    operator fun invoke() = repository.state
}
class RefreshAccountUseCase(private val repository: AccountRepository) {
    operator fun invoke() = repository.refresh()
}
class LoginUseCase(private val repository: AccountRepository) {
    operator fun invoke(email: String, password: String) = repository.login(email, password)
}
class RegisterUseCase(private val repository: AccountRepository) {
    operator fun invoke(name: String, email: String, password: String, confirmation: String) =
        repository.register(name, email, password, confirmation)
}
class LogoutUseCase(private val repository: AccountRepository) {
    operator fun invoke() = repository.logout()
}
class ForgetDeviceUseCase(private val repository: AccountRepository) {
    operator fun invoke() = repository.forgetDevice()
}
class ResendVerificationUseCase(private val repository: AccountRepository) {
    operator fun invoke() = repository.resendVerification()
}
class ForgotPasswordUseCase(private val repository: AccountRepository) {
    operator fun invoke(email: String) = repository.forgotPassword(email)
}
class ResetPasswordUseCase(private val repository: AccountRepository) {
    operator fun invoke(link: AccountLink.PasswordReset, password: String, confirmation: String) =
        repository.resetPassword(link, password, confirmation)
}
class ConfirmEmailUseCase(private val repository: AccountRepository) {
    operator fun invoke(link: AccountLink.Confirmation) = repository.confirm(link)
}
class UpdateProfileUseCase(private val repository: AccountRepository) {
    operator fun invoke(name: String) = repository.updateProfile(name)
}
class ChangePasswordUseCase(private val repository: AccountRepository) {
    operator fun invoke(current: String, password: String, confirmation: String) =
        repository.changePassword(current, password, confirmation)
}
class ChangeEmailUseCase(private val repository: AccountRepository) {
    operator fun invoke(current: String, email: String) = repository.changeEmail(current, email)
}
class DeleteAccountUseCase(private val repository: AccountRepository) {
    operator fun invoke(current: String) = repository.deleteAccount(current)
}
class ParseAccountLinkUseCase(private val parser: AccountLinkParser) {
    operator fun invoke(raw: String) = parser.parse(raw)
}
