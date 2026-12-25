package com.example.apptemplate.design

import androidx.compose.runtime.Composable

/** Platform resource environment override, as documented by Compose Multiplatform. */
@Composable
expect fun ProvideAppLocale(language: String, content: @Composable () -> Unit)
