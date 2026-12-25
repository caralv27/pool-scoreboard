package com.example.apptemplate

import android.content.Context
import com.example.apptemplate.data.account.storage.*
import com.example.apptemplate.data.settings.storage.*
import com.example.apptemplate.di.appModule
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

fun initAndroid(context: Context) {
    startKoin {
        androidContext(context)
        modules(appModule, module {
            single<HttpClientEngine> { OkHttp.create() }
            single<TokenStorage> { AndroidTokenStorage(context) }
            single<PreferenceStorage> { AndroidPreferenceStorage(context) }
        })
    }
}
