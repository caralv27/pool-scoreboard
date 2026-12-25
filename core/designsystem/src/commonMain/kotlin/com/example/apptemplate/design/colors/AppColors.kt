package com.example.apptemplate.design.colors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalExtendedColors = staticCompositionLocalOf {
    LightExtendedColors
}

val LocalCategoryColors = staticCompositionLocalOf {
    LightCategoryColors
}

object AppColors {
    val success: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current.success

    val warning: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current.warning

    val danger: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current.danger

    val info: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current.info
}

object AppCategoryColors {
    val coral: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.coral

    val onCoral: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onCoral

    val teal: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.teal

    val onTeal: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onTeal

    val lavender: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.lavender

    val onLavender: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onLavender

    val mint: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.mint

    val onMint: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onMint

    val peach: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.peach

    val onPeach: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onPeach

    val sky: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.sky

    val onSky: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onSky

    val rose: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.rose

    val onRose: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onRose

    val amber: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.amber

    val onAmber: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onAmber

    val slate: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.slate

    val onSlate: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onSlate

    val violet: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.violet

    val onViolet: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalCategoryColors.current.onViolet

    val all: List<Pair<Color, Color>>
        @Composable
        @ReadOnlyComposable
        get() = listOf(
            coral to onCoral,
            teal to onTeal,
            lavender to onLavender,
            mint to onMint,
            peach to onPeach,
            sky to onSky,
            rose to onRose,
            amber to onAmber,
            slate to onSlate,
            violet to onViolet,
        )
}
