package com.example.apptemplate.data.match.di

import com.example.apptemplate.database.LocalDatabaseFactory
import com.example.apptemplate.data.match.LocalMatchRepository
import com.example.apptemplate.data.match.guestMatchSchema
import com.example.apptemplate.domain.match.MatchRepository
import org.koin.dsl.module

val matchDataModule = module {
    // Process-owned guest store. Never connected, cleared on logout, or shared with account storage.
    single<MatchRepository> { LocalMatchRepository(get<LocalDatabaseFactory>().open(guestMatchSchema, "guest-matches.db")) }
}
