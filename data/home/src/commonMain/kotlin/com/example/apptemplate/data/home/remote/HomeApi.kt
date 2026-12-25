package com.example.apptemplate.data.home.remote

import com.example.apptemplate.data.home.model.HomeSummaryDto
import com.example.apptemplate.network.ApiJson
import com.example.apptemplate.network.AuthenticatedApiClient
import kotlinx.serialization.json.decodeFromJsonElement

class HomeApi(private val client: AuthenticatedApiClient) {
    suspend fun summary(): HomeSummaryDto = ApiJson.decodeFromJsonElement(
        client.request("/api/home").getValue("data"),
    )
}
