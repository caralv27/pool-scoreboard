package com.example.apptemplate.data.account.storage

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class AndroidTokenStorage(context: Context) : TokenStorage {
    private val prefs = EncryptedSharedPreferences.create(
        context, "auth_session",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
    override suspend fun read(): String? = prefs.getString("token", null)
    override suspend fun write(token: String) { check(prefs.edit().putString("token", token).commit()) }
    override suspend fun clear() { check(prefs.edit().clear().commit()) }
}

