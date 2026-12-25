package com.example.apptemplate.data.account.storage

interface TokenStorage {
    suspend fun read(): String?
    suspend fun write(token: String)
    suspend fun clear()
}
