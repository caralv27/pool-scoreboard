package com.example.apptemplate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.apptemplate.design.FormLayout
import com.example.apptemplate.design.TemplateTheme
import com.example.apptemplate.design.icons.AppIcons
import com.example.apptemplate.design.resources.Res
import com.example.apptemplate.design.resources.clear_saved_session
import com.example.apptemplate.design.resources.clear_session_warning
import com.example.apptemplate.design.resources.connection_required
import com.example.apptemplate.design.resources.ok
import com.example.apptemplate.design.resources.retry
import com.example.apptemplate.design.resources.saved_session_unavailable
import com.example.apptemplate.design.resources.settings
import com.example.apptemplate.design.resources.starting
import com.example.apptemplate.design.resources.unsupported_link
import com.example.apptemplate.design.resources.unsupported_link_message
import com.example.apptemplate.design.resources.nav_matches
import com.example.apptemplate.design.resources.nav_account
import com.example.apptemplate.feature.match.presentation.MatchScreen
import com.example.apptemplate.feature.match.presentation.MatchViewModel
import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.domain.account.model.AuthState
import com.example.apptemplate.feature.account.presentation.ProfileScreen
import com.example.apptemplate.feature.auth.presentation.AccountLinkScreen
import com.example.apptemplate.feature.auth.presentation.AuthViewModel
import com.example.apptemplate.feature.auth.presentation.ForgotPasswordScreen
import com.example.apptemplate.feature.auth.presentation.LoginScreen
import com.example.apptemplate.feature.auth.presentation.RegisterScreen
import com.example.apptemplate.feature.auth.presentation.VerificationScreen
import com.example.apptemplate.feature.settings.presentation.SettingsScreen
import com.example.apptemplate.navigation.ForgotPassword
import com.example.apptemplate.navigation.Matches
import com.example.apptemplate.navigation.Account
import com.example.apptemplate.navigation.Login
import com.example.apptemplate.navigation.Register
import com.example.apptemplate.navigation.Settings
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App() {
    val appVm: AppViewModel = koinViewModel()
    val authVm: AuthViewModel = koinViewModel()
    val auth by appVm.account.collectAsState()
    val prefs by appVm.preferences.collectAsState()
    val pending by DeepLinkInbox.url.collectAsState()
    var accountLink by remember { mutableStateOf<AccountLink?>(null) }
    var invalidLink by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        pending?.let {
            authVm.clearFeedback()
            accountLink = appVm.parseLink(it)
            invalidLink = accountLink == null
            DeepLinkInbox.consume()
        }
    }
    LifecycleResumeEffect(Unit) {
        if (auth is AuthState.SignedIn || auth is AuthState.Unavailable) {
            appVm.refresh()
        }
        onPauseOrDispose { }
    }

    TemplateTheme(prefs.theme, prefs.language) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) {
                ScoreboardApp(auth, authVm, accountLink) { accountLink = null }
            }
        }
        if (invalidLink) AlertDialog(
            onDismissRequest = { invalidLink = false },
            title = { Text(stringResource(Res.string.unsupported_link)) },
            text = { Text(stringResource(Res.string.unsupported_link_message)) },
            confirmButton = {
                TextButton({
                    invalidLink = false
                }) { Text(stringResource(Res.string.ok)) }
            },
        )
    }
}

@Composable
private fun AccountAuthFlow(vm: AuthViewModel) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Login) {
        composable<Login> {
            LoginScreen(
                vm,
                { vm.clearFeedback(); nav.navigate(Register) },
                { vm.clearFeedback(); nav.navigate(ForgotPassword) })
        }
        composable<Register> { RegisterScreen(vm) { nav.popBackStack(Login, inclusive = false) } }
        composable<ForgotPassword> { ForgotPasswordScreen(vm) { nav.popBackStack() } }
    }
}

@Composable
private fun ScoreboardApp(auth: AuthState, authVm: AuthViewModel, accountLink: AccountLink?, onLinkFinished: () -> Unit) {
    val nav = rememberNavController()
    // Keep the match owner outside destination/auth lifecycles so a login or
    // tab switch cannot replace the current scorecard or its pending writes.
    val matchVm: MatchViewModel = koinViewModel()
    val entry by nav.currentBackStackEntryAsState()
    val labels = listOf(
        stringResource(Res.string.nav_matches),
        stringResource(Res.string.nav_account),
        stringResource(Res.string.settings)
    )
    val selected = when {
        entry?.destination?.hasRoute<Account>() == true -> 1
        entry?.destination?.hasRoute<Settings>() == true -> 2
        else -> 0
    }
    val icons = listOf(
        AppIcons.Home,
        AppIcons.Person,
        if (selected == 2) AppIcons.Filled.Settings else AppIcons.Outlined.Settings,
    )

    fun select(index: Int) {
        val route: Any = when (index) {
            1 -> Account; 2 -> Settings; else -> Matches
        }
        nav.navigate(route) {
            launchSingleTop = true
            restoreState = true
            popUpTo<Matches> { saveState = true }
        }
    }
    LaunchedEffect(accountLink) {
        if (accountLink != null) select(1)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        // App's outer safeDrawingPadding owns system insets on both platforms.
        // Inner components must not reserve the same safe area a second time.
        val innerInsets = WindowInsets(0, 0, 0, 0)
        Scaffold(contentWindowInsets = innerInsets, bottomBar = {
            if (!wide) NavigationBar(windowInsets = innerInsets) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selected == index, onClick = { select(index) },
                        icon = {
                            Icon(
                                imageVector = icons[index],
                                contentDescription = null
                            )
                        },
                        label = { Text(label) },
                    )
                }
            }
        }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (wide) NavigationRail(windowInsets = innerInsets) {
                    labels.forEachIndexed { index, label ->
                        NavigationRailItem(
                            selected = selected == index,
                            onClick = { select(index) },
                            icon = {
                                Icon(
                                    imageVector = icons[index],
                                    contentDescription = null
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
                NavHost(nav, startDestination = Matches, modifier = Modifier.weight(1f)) {
                    composable<Matches> { MatchScreen(matchVm) }
                    composable<Account> { AccountDestination(auth, authVm, accountLink, onLinkFinished) }
                    composable<Settings> { SettingsScreen(showAccountActions = auth is AuthState.SignedIn) }
                }
            }
        }
    }
}

@Composable
private fun AccountDestination(auth: AuthState, vm: AuthViewModel, link: AccountLink?, onLinkFinished: () -> Unit) {
    when {
        link != null -> key(link) { AccountLinkScreen(vm, link, onLinkFinished) }
        auth is AuthState.Loading -> FormLayout(stringResource(Res.string.starting)) { CircularProgressIndicator() }
        auth is AuthState.Unavailable -> FormLayout(stringResource(Res.string.connection_required)) {
            Text(stringResource(Res.string.saved_session_unavailable))
            Button({ vm.refresh() }) { Text(stringResource(Res.string.retry)) }
            Text(stringResource(Res.string.clear_session_warning))
            TextButton({ vm.forget() }) { Text(stringResource(Res.string.clear_saved_session)) }
        }
        auth is AuthState.SignedIn -> key(auth.user.id) {
            if (!auth.user.emailVerified) VerificationScreen(vm, auth.user.email)
            else ProfileScreen(auth.user)
        }
        else -> AccountAuthFlow(vm)
    }
}
