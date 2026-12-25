package com.example.apptemplate.design

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

sealed interface UiText {
    data class Resource(val value: StringResource) : UiText
    data class Dynamic(val value: String) : UiText
}

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Resource -> stringResource(value)
    is UiText.Dynamic -> value
}
