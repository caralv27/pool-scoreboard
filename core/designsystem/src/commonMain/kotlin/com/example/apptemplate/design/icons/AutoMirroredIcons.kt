package com.example.apptemplate.design.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal val AutoMirroredArrowBack: ImageVector by lazy {
    ImageVector.Builder("AutoMirroredArrowBack", 24.dp, 24.dp, 24f, 24f, autoMirror = true).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(7.83f, 13f)
            lineToRelative(5.6f, 5.6f)
            lineTo(12f, 20f)
            lineTo(4f, 12f)
            lineTo(12f, 4f)
            lineToRelative(1.43f, 1.4f)
            lineTo(7.83f, 11f)
            horizontalLineTo(20f)
            verticalLineToRelative(2f)
            horizontalLineTo(7.83f)
            close()
        }
    }.build()
}

internal val AutoMirroredLogout: ImageVector by lazy {
    ImageVector.Builder("AutoMirroredLogout", 24.dp, 24.dp, 24f, 24f, autoMirror = true).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5f, 21f)
            quadTo(4.18f, 21f, 3.59f, 20.41f)
            reflectiveQuadTo(3f, 19f)
            verticalLineTo(5f)
            quadTo(3f, 4.18f, 3.59f, 3.59f)
            reflectiveQuadTo(5f, 3f)
            horizontalLineTo(12f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            verticalLineTo(19f)
            horizontalLineTo(12f)
            verticalLineTo(21f)
            horizontalLineTo(5f)
            close()
            moveTo(16f, 17f)
            lineTo(14.63f, 15.55f)
            lineTo(17.17f, 13f)
            horizontalLineTo(9f)
            verticalLineTo(11f)
            horizontalLineTo(17.17f)
            lineTo(14.63f, 8.45f)
            lineTo(16f, 7f)
            lineTo(21f, 12f)
            lineTo(16f, 17f)
            close()
        }
    }.build()
}
