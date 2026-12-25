package com.example.apptemplate.design.icons

import androidx.compose.ui.graphics.vector.ImageVector

/** Generic counterpart of DobifyIcons: callers depend on this facade, not an icon library. */
object AppIcons {
    val Home: ImageVector get() = FilledHome
    val Person: ImageVector get() = FilledPerson
    val Settings: ImageVector get() = FilledSettings
    val Clear: ImageVector get() = FilledClear
    val Visibility: ImageVector get() = FilledVisibility
    val VisibilityOff: ImageVector get() = FilledVisibilityOff

    object Filled {
        val Home: ImageVector get() = FilledHome
        val Person: ImageVector get() = FilledPerson
        val Settings: ImageVector get() = FilledSettings
        val Clear: ImageVector get() = FilledClear
        val Visibility: ImageVector get() = FilledVisibility
        val VisibilityOff: ImageVector get() = FilledVisibilityOff
    }

    object Outlined {
        val Settings: ImageVector get() = OutlinedSettings
        val Refresh: ImageVector get() = OutlinedRefresh
    }

    object AutoMirrored {
        object Filled {
            val ArrowBack: ImageVector get() = AutoMirroredArrowBack
            val Logout: ImageVector get() = AutoMirroredLogout
        }
    }
}
