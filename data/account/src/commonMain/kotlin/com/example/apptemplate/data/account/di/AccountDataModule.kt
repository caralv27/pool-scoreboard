package com.example.apptemplate.data.account.di

import com.example.apptemplate.data.account.remote.AccountApi
import com.example.apptemplate.data.account.datasource.*
import com.example.apptemplate.data.account.repository.AccountRepositoryImpl
import com.example.apptemplate.data.account.session.SessionManager
import com.example.apptemplate.data.account.link.AccountLinks
import com.example.apptemplate.domain.account.repository.*
import com.example.apptemplate.network.AuthenticatedSession
import org.koin.dsl.module

fun accountDataModule(origin: String, scheme: String) = module {
    single { AccountApi(get()) }
    single<AccountRemoteDataSource> { AccountRemoteDataSourceImpl(get()) }
    single { SessionManager(get(), get()) }
    single<AccountRepository> { AccountRepositoryImpl(get(), get()) }
    single<AuthenticatedSession> { get<SessionManager>() }
    single<AccountLinkParser> { AccountLinks(origin, scheme) }
}
