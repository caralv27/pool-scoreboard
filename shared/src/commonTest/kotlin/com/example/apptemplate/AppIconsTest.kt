package com.example.apptemplate

import androidx.compose.ui.unit.dp
import com.example.apptemplate.design.icons.AppIcons
import kotlin.test.*

class AppIconsTest {
    @Test fun catalogContainsCached24DpVectorsWithPaths() {
        val icons = listOf(
            AppIcons.Home, AppIcons.Person, AppIcons.Settings, AppIcons.Clear,
            AppIcons.Visibility, AppIcons.VisibilityOff,
            AppIcons.Outlined.Settings, AppIcons.Outlined.Refresh,
            AppIcons.AutoMirrored.Filled.ArrowBack, AppIcons.AutoMirrored.Filled.Logout,
        )
        icons.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertEquals(24f, icon.viewportWidth)
            assertEquals(24f, icon.viewportHeight)
            assertTrue(icon.root.size > 0, icon.name)
        }
        assertSame(AppIcons.Home, AppIcons.Filled.Home)
        assertSame(AppIcons.Person, AppIcons.Filled.Person)
        assertSame(AppIcons.Settings, AppIcons.Filled.Settings)
        assertSame(AppIcons.Clear, AppIcons.Filled.Clear)
        assertSame(AppIcons.Visibility, AppIcons.Filled.Visibility)
        assertSame(AppIcons.VisibilityOff, AppIcons.Filled.VisibilityOff)
        assertSame(AppIcons.Outlined.Settings, AppIcons.Outlined.Settings)
        assertSame(AppIcons.Outlined.Refresh, AppIcons.Outlined.Refresh)
        assertNotSame(AppIcons.Filled.Settings, AppIcons.Outlined.Settings)
    }

    @Test fun onlyDirectionalIconsMirrorForRightToLeftLayouts() {
        assertTrue(AppIcons.AutoMirrored.Filled.ArrowBack.autoMirror)
        assertTrue(AppIcons.AutoMirrored.Filled.Logout.autoMirror)
        assertFalse(AppIcons.Home.autoMirror)
        assertFalse(AppIcons.Person.autoMirror)
        assertFalse(AppIcons.Outlined.Refresh.autoMirror)
        assertSame(AppIcons.AutoMirrored.Filled.Logout, AppIcons.AutoMirrored.Filled.Logout)
    }
}
