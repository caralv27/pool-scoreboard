package com.example.apptemplate.design

import com.example.apptemplate.design.resources.*
import com.example.apptemplate.design.icons.AppIcons
import org.jetbrains.compose.resources.stringResource

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventEditingChanged
import platform.UIKit.UIFont
import platform.UIKit.UIKeyboardTypeDefault
import platform.UIKit.UIKeyboardTypeEmailAddress
import platform.UIKit.UIReturnKeyType
import platform.UIKit.UITextField
import platform.UIKit.UITextContentTypeEmailAddress
import platform.UIKit.UITextContentTypeName
import platform.UIKit.UITextContentTypeNewPassword
import platform.UIKit.UITextContentTypeOrganizationName
import platform.UIKit.UITextContentTypePassword
import platform.UIKit.UITextContentTypeUsername
import platform.UIKit.UITextFieldDelegateProtocol
import platform.UIKit.UITextSpellCheckingType
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class TextFieldDelegate(
    private val onValueChange: (String) -> Unit,
    private val onImeAction: (() -> Unit)?
) : NSObject(), UITextFieldDelegateProtocol {
    @ObjCAction
    fun textFieldDidChange(textField: UITextField) {
        onValueChange(textField.text ?: "")
    }

    override fun textFieldShouldReturn(textField: UITextField): Boolean {
        onImeAction?.invoke()
        return true
    }
}

@OptIn(ExperimentalForeignApi::class)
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
    val borderColor = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.outline
    }
    val labelColor = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val textColor = MaterialTheme.colorScheme.onSurface
    val textColorArgb = textColor.toArgb()

    val currentOnChange = rememberUpdatedState(onValueChange)
    val currentOnImeAction = rememberUpdatedState(onImeAction)
    val delegate = remember {
        TextFieldDelegate({ currentOnChange.value(it) }, { currentOnImeAction.value?.invoke() })
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                UIKitView(
                    factory = {
                        UITextField().apply {
                            this.text = value
                            this.placeholder = label
                            this.enabled = enabled
                            this.secureTextEntry = isPassword && !isPasswordVisible
                            this.borderStyle = platform.UIKit.UITextBorderStyle.UITextBorderStyleNone
                            this.backgroundColor = null
                            this.opaque = false
                            this.layer.backgroundColor = null
                            this.font = UIFont.systemFontOfSize(16.0)
                            this.textColor = UIColor(
                                red = ((textColorArgb shr 16) and 0xFF) / 255.0,
                                green = ((textColorArgb shr 8) and 0xFF) / 255.0,
                                blue = (textColorArgb and 0xFF) / 255.0,
                                alpha = ((textColorArgb shr 24) and 0xFF) / 255.0
                            )
                            this.returnKeyType = when (imeAction) {
                                ImeAction.Done -> UIReturnKeyType.UIReturnKeyDone
                                ImeAction.Go -> UIReturnKeyType.UIReturnKeyGo
                                ImeAction.Search -> UIReturnKeyType.UIReturnKeySearch
                                ImeAction.Send -> UIReturnKeyType.UIReturnKeySend
                                else -> UIReturnKeyType.UIReturnKeyNext
                            }
                            this.keyboardType = when (autofillType) {
                                AutofillType.Email -> UIKeyboardTypeEmailAddress
                                else -> UIKeyboardTypeDefault
                            }
                            this.textContentType = when (autofillType) {
                                AutofillType.Email -> UITextContentTypeEmailAddress
                                AutofillType.Password -> UITextContentTypePassword
                                AutofillType.NewPassword -> UITextContentTypeNewPassword
                                AutofillType.Username -> UITextContentTypeUsername
                                AutofillType.Name -> UITextContentTypeName
                                AutofillType.Organization -> UITextContentTypeOrganizationName
                            }
                            this.autocorrectionType = platform.UIKit.UITextAutocorrectionType.UITextAutocorrectionTypeNo
                            this.autocapitalizationType = platform.UIKit.UITextAutocapitalizationType.UITextAutocapitalizationTypeNone
                            this.spellCheckingType = UITextSpellCheckingType.UITextSpellCheckingTypeNo
                            this.delegate = delegate

                            addTarget(
                                delegate,
                                action = NSSelectorFromString("textFieldDidChange:"),
                                forControlEvents = UIControlEventEditingChanged
                            )
                        }
                    },
                    update = { textField ->
                        textField.placeholder = label
                        if (textField.text != value) {
                            textField.text = value
                        }
                        textField.secureTextEntry = isPassword && !isPasswordVisible
                         textField.enabled = enabled
                         textField.delegate = delegate
                         textField.textColor = UIColor(
                             red = ((textColorArgb shr 16) and 0xFF) / 255.0,
                             green = ((textColorArgb shr 8) and 0xFF) / 255.0,
                             blue = (textColorArgb and 0xFF) / 255.0,
                             alpha = ((textColorArgb shr 24) and 0xFF) / 255.0,
                         )
                    },
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    background = MaterialTheme.colorScheme.surface,
                    interactive = true
                )
            }

            if (value.isNotEmpty() && enabled && !isPassword) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(AppIcons.Clear, contentDescription = stringResource(Res.string.clear))
                }
            }

            if (isPassword && onPasswordVisibilityChange != null) {
                IconButton(onClick = { onPasswordVisibilityChange(!isPasswordVisible) }, enabled = enabled) {
                    Icon(
                        if (isPasswordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                        contentDescription = stringResource(if (isPasswordVisible) Res.string.hide_password else Res.string.show_password),
                    )
                }
            }
        }

        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
    }
}
