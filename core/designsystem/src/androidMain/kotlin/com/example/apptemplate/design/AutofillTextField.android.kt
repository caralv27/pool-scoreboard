package com.example.apptemplate.design

import com.example.apptemplate.design.resources.*
import com.example.apptemplate.design.icons.AppIcons
import org.jetbrains.compose.resources.stringResource

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

@Composable
actual fun AutofillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    autofillType: AutofillType,
    enabled: Boolean,
    isError: Boolean,
    supportingText: String?,
    isPasswordVisible: Boolean,
    onPasswordVisibilityChange: ((Boolean) -> Unit)?,
    imeAction: ImeAction,
    onImeAction: (() -> Unit)?
) {
    val isPassword = autofillType == AutofillType.Password || autofillType == AutofillType.NewPassword

    OutlinedTextField(
        singleLine = true,
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.semantics {
            contentType = when (autofillType) {
                AutofillType.Email -> ContentType.EmailAddress
                AutofillType.Password -> ContentType.Password
                AutofillType.NewPassword -> ContentType.NewPassword
                AutofillType.Username -> ContentType.Username
                AutofillType.Name -> ContentType.PersonFullName
                AutofillType.Organization -> ContentType.Username
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = when (autofillType) {
                AutofillType.Email -> KeyboardType.Email
                AutofillType.Password, AutofillType.NewPassword -> KeyboardType.Password
                else -> KeyboardType.Text
            },
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onAny = { onImeAction?.invoke() }
        ),
        enabled = enabled,
        isError = isError,
        supportingText = supportingText?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
        visualTransformation = if (isPassword && !isPasswordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = when {
            isPassword && onPasswordVisibilityChange != null -> {
                {
                    IconButton(onClick = { onPasswordVisibilityChange(!isPasswordVisible) }, enabled = enabled) {
                        Icon(
                            if (isPasswordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                            contentDescription = stringResource(if (isPasswordVisible) Res.string.hide_password else Res.string.show_password),
                        )
                    }
                }
            }
            value.isNotEmpty() && enabled -> {
                {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(AppIcons.Clear, contentDescription = stringResource(Res.string.clear))
                    }
                }
            }
            else -> null
        }
    )
}
