package com.example.apptemplate.design

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction

enum class AutofillType {
    Email,
    Password,
    NewPassword,
    Username,
    Name,
    Organization
}

@Composable
expect fun AutofillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    autofillType: AutofillType,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    isPasswordVisible: Boolean = false,
    onPasswordVisibilityChange: ((Boolean) -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null
)
