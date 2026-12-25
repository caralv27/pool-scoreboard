package com.example.apptemplate.data.home.di

import com.example.apptemplate.data.home.datasource.HomeRemoteDataSource
import com.example.apptemplate.data.home.datasource.HomeRemoteDataSourceImpl
import com.example.apptemplate.data.home.remote.HomeApi
import com.example.apptemplate.data.home.repository.HomeRepositoryImpl
import com.example.apptemplate.domain.home.repository.HomeRepository
import org.koin.dsl.module

val homeDataModule = module {
    single { HomeApi(get()) }
    single<HomeRemoteDataSource> { HomeRemoteDataSourceImpl(get()) }
    single<HomeRepository> { HomeRepositoryImpl(get()) }
}
