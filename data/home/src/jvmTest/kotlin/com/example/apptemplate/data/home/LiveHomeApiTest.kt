package com.example.apptemplate.data.home

import com.example.apptemplate.data.account.session.SessionManager
import com.example.apptemplate.data.account.storage.TokenStorage
import com.example.apptemplate.data.account.remote.AccountApi
import com.example.apptemplate.data.account.datasource.AccountRemoteDataSourceImpl
import com.example.apptemplate.data.account.link.AccountLinks
import com.example.apptemplate.domain.account.model.*
import com.example.apptemplate.common.Result
import com.example.apptemplate.data.home.di.homeDataModule
import com.example.apptemplate.domain.home.di.homeModule
import com.example.apptemplate.domain.home.usecase.GetHomeSummaryUseCase
import com.example.apptemplate.network.*
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.io.File
import java.util.UUID
import kotlin.test.*

/** Opt-in integration test using only the isolated Laravel fixture, never the user's database. */
class LiveHomeApiTest {
    @Test fun loadsAndRefreshesHomeThroughTheRealAuthenticatedModuleGraph() = runBlocking {
        val origin = System.getenv("LIVE_API_URL")
        val mailLog = System.getenv("LIVE_MAIL_LOG")
        assumeTrue("Set LIVE_API_URL and LIVE_MAIL_LOG for the isolated fixture.", origin != null && mailLog != null)
        val client = createHttpClient(OkHttp.create())
        val api = ApiClient(client, origin!!)
        val accounts = AccountRemoteDataSourceImpl(AccountApi(api))
        val storage = object : TokenStorage {
            var token: String? = null
            override suspend fun read() = token
            override suspend fun write(token: String) { this.token = token }
            override suspend fun clear() { token = null }
        }
        val session = SessionManager(accounts, storage)
        val koin = koinApplication {
            modules(homeModule, homeDataModule, module { single { AuthenticatedApiClient(api, session) } })
        }
        try {
            val email = "home-${UUID.randomUUID()}@example.com"
            val password = "Template-Password12!"
            accounts.register("Home Test", email, password, password)
            session.login(email, password)
            val user = (session.state.value as AuthState.SignedIn).user
            val getHome = koin.koin.get<GetHomeSummaryUseCase>()
            assertEquals(403, (getHome().toList().last() as Result.Error).exception.let { (it as ApiException).status })

            val verificationUrl = Regex("${Regex.escape(origin)}/email/verify/${user.id}/[^\\s<>\"\\)]+")
                .findAll(File(mailLog!!).readText()).last().value.replace("&amp;", "&")
            session.confirm(AccountLinks(origin).parse(verificationUrl) as AccountLink.Confirmation)
            val first = assertIs<Result.Success<*>>(getHome().toList().last()).data
            assertEquals(com.example.apptemplate.domain.home.model.HomeSummary("Home Test", email), first)

            session.updateProfile("Home Updated")
            val refreshed = assertIs<Result.Success<*>>(getHome().toList().last()).data
            assertEquals(com.example.apptemplate.domain.home.model.HomeSummary("Home Updated", email), refreshed)
            session.deleteAccount(password)
            val signedOut = assertIs<Result.Error>(getHome().toList().last())
            assertEquals(401, (signedOut.exception as ApiException).status)
        } finally {
            koin.close()
            client.close()
        }
    }
}
