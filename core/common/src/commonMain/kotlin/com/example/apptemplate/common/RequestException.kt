package com.example.apptemplate.common

/** Transport-neutral request failure, including server validation feedback. */
open class RequestException(
    val status: Int,
    override val message: String,
    val errors: Map<String, List<String>> = emptyMap(),
) : Exception(message)
