package com.example.apptemplate.design

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
actual fun ProvideAppLocale(language: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = remember(language) { Locale.forLanguageTag(language) }
    Locale.setDefault(locale)
    val localized = remember(configuration, locale) { Configuration(configuration).apply { setLocale(locale) } }
    val localizedContext = remember(context, localized) { context.createConfigurationContext(localized) }
    CompositionLocalProvider(LocalConfiguration provides localized, LocalContext provides localizedContext, content = content)
}
