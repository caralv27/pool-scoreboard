package com.example.apptemplate.data.account

import com.example.apptemplate.data.account.storage.TokenStorage
import com.example.apptemplate.data.account.di.accountDataModule
import com.example.apptemplate.domain.account.di.accountModule
import com.example.apptemplate.domain.account.model.*
import com.example.apptemplate.domain.account.repository.AccountRepository
import com.example.apptemplate.domain.account.usecase.*
import com.example.apptemplate.common.Result

import com.example.apptemplate.network.*
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.UUID
import kotlin.test.*

/** Opt-in contract test against an isolated Laravel database and local log mailer. */
class LiveApiTest {
    private suspend fun Flow<Result<Unit>>.complete() {
        val results = toList()
        assertEquals(Result.Loading, results.first())
        val last = results.last()
        if (last is Result.Error) throw last.exception
        assertEquals(Result.Success(Unit), last)
    }
    @Test fun exercisesTheRealMobileAccountContract() = runBlocking {
        val origin = System.getenv("LIVE_API_URL")
        val mailLog = System.getenv("LIVE_MAIL_LOG")
        assumeTrue("Set LIVE_API_URL and LIVE_MAIL_LOG for the isolated fixture.", origin != null && mailLog != null)
        val client = createHttpClient(OkHttp.create())
        try {
            val suffix = UUID.randomUUID().toString().replace("-", "")
            val email = "contract-$suffix@example.com"
            val newEmail = "changed-$suffix@example.com"
            val password = "Template-Password12!"
            val changedPassword = "Changed-Password12!"
            val resetPassword = "Recovered-Password12!"
            val storage = object : TokenStorage {
                var token: String? = null
                override suspend fun read() = token
                override suspend fun write(token: String) { this.token = token }
                override suspend fun clear() { token = null }
            }
            fun graph() = koinApplication {
                modules(accountModule, accountDataModule(origin!!, "apptemplate"), module {
                    single { ApiClient(client, origin) }
                    single<TokenStorage> { storage }
                })
            }
            val firstApp = graph()
            val secondApp = graph()
            try {
                val session = firstApp.koin.get<AccountRepository>()
                val parseLink = firstApp.koin.get<ParseAccountLinkUseCase>()

                fun emailed(path: String): String = Regex("${Regex.escape(origin)}/$path[^\\s<>\"\\)]+")
                    .findAll(File(mailLog!!).readText()).map { it.value.replace("&amp;", "&") }
                    .first { url ->
                        val parsed = Url(url)
                        if (path.startsWith("reset-password")) parsed.parameters["email"] == email
                        else parsed.parameters["signature"]?.length == 64
                    }

                firstApp.koin.get<RegisterUseCase>()("Contract Test", email, password, password).complete()
                firstApp.koin.get<LoginUseCase>()(email, password).complete()
                val unverified = (session.state.value as AuthState.SignedIn).user
                assertFalse(unverified.emailVerified)
                assertEquals(403, assertFailsWith<ApiException> { firstApp.koin.get<UpdateProfileUseCase>()("Blocked").complete() }.status)

                val verification = parseLink(emailed("email/verify/${unverified.id}/")) as AccountLink.Confirmation
                firstApp.koin.get<ConfirmEmailUseCase>()(verification).complete()
                assertTrue((session.state.value as AuthState.SignedIn).user.emailVerified)
                firstApp.koin.get<UpdateProfileUseCase>()("Contract Updated").complete()
                assertEquals("Contract Updated", (session.state.value as AuthState.SignedIn).user.name)

                val restarted = secondApp.koin.get<AccountRepository>()
                secondApp.koin.get<RefreshAccountUseCase>()().complete()
                assertIs<AuthState.SignedIn>(restarted.state.value)
                secondApp.koin.get<ChangePasswordUseCase>()(password, changedPassword, changedPassword).complete()
                assertEquals(AuthState.SignedOut, restarted.state.value)
                secondApp.koin.get<LoginUseCase>()(email, changedPassword).complete()
                secondApp.koin.get<LogoutUseCase>()().complete()
                assertNull(storage.token)

                secondApp.koin.get<ForgotPasswordUseCase>()(email).complete()
                val reset = parseLink(emailed("reset-password/")) as AccountLink.PasswordReset
                secondApp.koin.get<ResetPasswordUseCase>()(reset, resetPassword, resetPassword).complete()
                secondApp.koin.get<LoginUseCase>()(email, resetPassword).complete()
                secondApp.koin.get<ChangeEmailUseCase>()(resetPassword, newEmail).complete()
                assertEquals(email, (restarted.state.value as AuthState.SignedIn).user.email)
                val change = parseLink(emailed("email/change/${unverified.id}/")) as AccountLink.Confirmation
                secondApp.koin.get<ConfirmEmailUseCase>()(change).complete()
                assertEquals(AuthState.SignedOut, restarted.state.value)
                secondApp.koin.get<LoginUseCase>()(newEmail, resetPassword).complete()
                assertEquals(newEmail, (restarted.state.value as AuthState.SignedIn).user.email)
                secondApp.koin.get<DeleteAccountUseCase>()(resetPassword).complete()
                assertEquals(AuthState.SignedOut, restarted.state.value)
                assertEquals(422, assertFailsWith<ApiException> { secondApp.koin.get<LoginUseCase>()(newEmail, resetPassword).complete() }.status)
            } finally { firstApp.close(); secondApp.close() }
        } finally { client.close() }
    }
}
