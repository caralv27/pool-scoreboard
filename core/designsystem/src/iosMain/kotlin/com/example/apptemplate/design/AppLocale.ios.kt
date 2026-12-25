package com.example.apptemplate.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSUserDefaults

private val LocalAppLocale = staticCompositionLocalOf { "en" }

@Composable
actual fun ProvideAppLocale(language: String, content: @Composable () -> Unit) {
    NSUserDefaults.standardUserDefaults.setObject(listOf(language), forKey = "AppleLanguages")
    CompositionLocalProvider(LocalAppLocale provides language, content = content)
}
