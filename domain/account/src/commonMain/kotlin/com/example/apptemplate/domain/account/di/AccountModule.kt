package com.example.apptemplate.domain.account.di

import com.example.apptemplate.domain.account.usecase.*
import org.koin.dsl.module

val accountModule = module {
    factory { ObserveAccountUseCase(get()) }
    factory { RefreshAccountUseCase(get()) }
    factory { LoginUseCase(get()) }
    factory { RegisterUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { ForgetDeviceUseCase(get()) }
    factory { ResendVerificationUseCase(get()) }
    factory { ForgotPasswordUseCase(get()) }
    factory { ResetPasswordUseCase(get()) }
    factory { ConfirmEmailUseCase(get()) }
    factory { UpdateProfileUseCase(get()) }
    factory { ChangePasswordUseCase(get()) }
    factory { ChangeEmailUseCase(get()) }
    factory { DeleteAccountUseCase(get()) }
    factory { ParseAccountLinkUseCase(get()) }
}
