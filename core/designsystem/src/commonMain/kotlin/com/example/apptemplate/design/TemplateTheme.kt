package com.example.apptemplate.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.apptemplate.design.colors.*

@Composable
fun TemplateTheme(theme: String, language: String, content: @Composable () -> Unit) {
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    ProvideAppLocale(language) {
        CompositionLocalProvider(
            LocalExtendedColors provides if (dark) DarkExtendedColors else LightExtendedColors,
            LocalCategoryColors provides if (dark) DarkCategoryColors else LightCategoryColors,
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), content = content)
        }
    }
}
