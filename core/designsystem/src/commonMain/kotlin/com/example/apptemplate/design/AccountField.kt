package com.example.apptemplate.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@Composable
fun AccountField(value: String, onChange: (String) -> Unit, label: String, type: AutofillType = AutofillType.Name, enabled: Boolean = true, error: String? = null) {
    var visible by remember { mutableStateOf(false) }
    AutofillTextField(
        value, onChange, label, Modifier.fillMaxWidth(), type,
        enabled = enabled, isError = error != null, supportingText = error,
        isPasswordVisible = visible, onPasswordVisibilityChange = { visible = it },
    )
}
