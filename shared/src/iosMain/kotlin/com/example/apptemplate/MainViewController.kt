package com.example.apptemplate

import androidx.compose.ui.window.ComposeUIViewController
import com.example.apptemplate.database.di.iosDatabaseModule
import com.example.apptemplate.data.account.storage.*
import com.example.apptemplate.data.settings.storage.*
import com.example.apptemplate.di.appModule
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.core.context.startKoin
import org.koin.dsl.module

fun startIos() {
    startKoin {
        modules(appModule, iosDatabaseModule(), module {
            single<HttpClientEngine> { Darwin.create() }
            single<TokenStorage> { IosTokenStorage() }
            single<PreferenceStorage> { IosPreferenceStorage() }
        })
    }
}

fun MainViewController() = ComposeUIViewController { App() }
fun handleDeepLink(url: String) { DeepLinkInbox.receive(url) }
