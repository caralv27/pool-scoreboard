package com.example.apptemplate.data.home.datasource

import com.example.apptemplate.data.home.model.HomeSummaryDto
import com.example.apptemplate.data.home.remote.HomeApi

interface HomeRemoteDataSource {
    suspend fun getSummary(): HomeSummaryDto
}

class HomeRemoteDataSourceImpl(private val api: HomeApi) : HomeRemoteDataSource {
    override suspend fun getSummary() = api.summary()
}
