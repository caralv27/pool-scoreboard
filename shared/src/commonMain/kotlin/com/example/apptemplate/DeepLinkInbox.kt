package com.example.apptemplate

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeepLinkInbox {
    private val pending = MutableStateFlow<String?>(null)
    val url = pending.asStateFlow()
    fun receive(url: String) { pending.value = url }
    fun consume() { pending.value = null }
}
