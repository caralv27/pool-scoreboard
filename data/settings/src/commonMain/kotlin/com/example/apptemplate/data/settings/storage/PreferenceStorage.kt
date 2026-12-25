package com.example.apptemplate.data.settings.storage

interface PreferenceStorage {
    fun read(key: String): String?
    fun write(key: String, value: String)
}
