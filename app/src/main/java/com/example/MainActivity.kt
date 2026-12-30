package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutFromGoogle
import com.example.core.configureAppCheck
import com.example.data.VoicePersona
import com.example.ui.JarvisViewModel
import com.example.ui.components.GlassHudCard
import com.example.ui.components.HudBackdrop
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.LogScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.ProtocolsScreen
import com.example.ui.screens.TranslateScreen
import com.example.ui.screens.VoicesScreen
import com.example.ui.theme.AmberTactical
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HudBorderAmber
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.MistSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightText
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_CORE = "core"
const val ROUTE_VOICES = "voices"
const val ROUTE_PROTOCOLS = "protocols"
const val ROUTE_LOG = "log"
const val ROUTE_TRANSLATE = "translate"
const val ROUTE_PREMIUM = "premium"

private data class JarvisNavItem(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val DrawerNavItems = listOf(
    JarvisNavItem(ROUTE_LOG, R.string.nav_log, Icons.Rounded.History, Icons.Outlined.History, "drawer_chat_history"),
    JarvisNavItem(ROUTE_CORE, R.string.nav_core, Icons.Rounded.RadioButtonChecked, Icons.Outlined.RadioButtonChecked, "drawer_core"),
    JarvisNavItem(ROUTE_TRANSLATE, R.string.nav_translate, Icons.Rounded.Translate, Icons.Rounded.Translate, "drawer_translate"),
    JarvisNavItem(ROUTE_VOICES, R.string.nav_voices, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "drawer_voices"),
    JarvisNavItem(ROUTE_PROTOCOLS, R.string.nav_protocols, Icons.Rounded.Bolt, Icons.Outlined.Bolt, "drawer_protocols"),
    JarvisNavItem(ROUTE_PREMIUM, R.string.nav_premium, Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium, "drawer_premium")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            JarvisTheme {
                JarvisApp()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JarvisApp(viewModel: JarvisViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_CORE
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val persona = remember(settings.personaId) { VoicePersona.fromId(settings.personaId) }
    val snackbarHostState = remember { SnackbarHostState() }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(400L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                viewModel.loadCloudProfileIfSignedIn()
            },
            onUnauthenticated = {}
        )
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    fun navigateTo(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Back from secondary screens returns cleanly to Core
    BackHandler(enabled = currentRoute != ROUTE_CORE && drawerState.isClosed) {
        navigateTo(ROUTE_CORE)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = DeepSlate.copy(alpha = 0.98f),
                drawerContentColor = StarlightText,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Brand header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(persona.accentColor)
                        )
                        Text(
                            text = "JARVIS AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = StarlightText
                        )
                    }

                    // Google Account Card (Sign In / Log Out)
                    GlassHudCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = HudBorderSubtle
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (currentUser?.photoUrl != null) {
                                    AsyncImage(
                                        model = currentUser?.photoUrl,
                                        contentDescription = "Account avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = "Account",
                                        tint = persona.accentColor,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName?.ifBlank { "Google User" }
                                            ?: stringResource(R.string.auth_guest_label),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StarlightText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentUser?.email ?: stringResource(R.string.auth_guest_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (currentUser == null) {
                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isSigningIn = false
                                                currentUser = Firebase.auth.currentUser
                                                viewModel.loadCloudProfileIfSignedIn()
                                            },
                                            onAuthError = { msg ->
                                                isSigningIn = false
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            },
                                            onAuthCancelled = { isSigningIn = false }
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = persona.accentColor,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = ObsidianVoid,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Login,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.auth_sign_in_google))
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        signOutFromGoogle(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onComplete = {
                                                currentUser = null
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Signed out cleanly.")
                                                }
                                            }
                                        )
                                    },
                                    border = BorderStroke(1.dp, HudBorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("log_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = MistSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.auth_sign_out),
                                        color = StarlightText
                                    )
                                }
                            }
                        }
                    }

                    // Premium Upgrade Card (₹200 / month)
                    GlassHudCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_premium_card")
                            .clickable { navigateTo(ROUTE_PREMIUM) },
                        borderColor = HudBorderAmber,
                        backgroundColor = AmberTactical.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Premium",
                                tint = AmberTactical,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Buy Premium",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StarlightText
                                )
                                Text(
                                    text = "₹200 / month • Pro voices & sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberTactical
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = HudBorderSubtle)

                    // Quick Voice Switcher right inside the 3-line Menu
                    Text(
                        text = "VOICES (AARAV STYLE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyan,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoicePersona.entries.forEach { p ->
                            val selected = p.id == persona.id
                            Surface(
                                shape = CircleShape,
                                color = if (selected) p.accentColor.copy(alpha = 0.22f) else GlassElevated,
                                border = BorderStroke(1.dp, if (selected) p.accentColor else HudBorderSubtle),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("drawer_voice_${p.id}")
                                    .clickable {
                                        viewModel.selectPersona(p, previewSpeak = true)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = p.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) p.accentColor else StarlightText
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = HudBorderSubtle)

                    // Main Navigation Routes
                    DrawerNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        val label = stringResource(item.labelRes)
                        NavigationDrawerItem(
                            label = { Text(label, style = MaterialTheme.typography.titleMedium) },
                            selected = selected,
                            onClick = { navigateTo(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = label
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = if (item.route == ROUTE_PREMIUM) AmberTactical.copy(alpha = 0.2f) else persona.accentColor.copy(alpha = 0.18f),
                                selectedIconColor = if (item.route == ROUTE_PREMIUM) AmberTactical else persona.accentColor,
                                selectedTextColor = StarlightText,
                                unselectedIconColor = MistSecondary,
                                unselectedTextColor = MistSecondary
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }
        }
    ) {
        HudBackdrop {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Minimal Sleek Top Bar with 3-Line Menu Button on Top-Left
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("menu_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.cd_open_menu),
                                    tint = StarlightText,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = when (currentRoute) {
                                    ROUTE_VOICES -> "VOICES"
                                    ROUTE_PROTOCOLS -> "PROTOCOLS"
                                    ROUTE_LOG -> "CHAT HISTORY"
                                    ROUTE_TRANSLATE -> "LIVE TRANSLATE"
                                    ROUTE_PREMIUM -> "JARVIS PRO"
                                    else -> persona.codeName
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = StarlightText
                            )
                        }

                        if (currentRoute == ROUTE_CORE) {
                            var showChatMenu by remember { mutableStateOf(false) }
                            val recentLogs by viewModel.logs.collectAsStateWithLifecycle()

                            Box {
                                IconButton(
                                    onClick = { showChatMenu = true },
                                    modifier = Modifier.testTag("chat_options_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Chat history and new chat",
                                        tint = StarlightText,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showChatMenu,
                                    onDismissRequest = { showChatMenu = false },
                                    containerColor = DeepSlate
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Chat History", color = StarlightText) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = ArcCyan
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            navigateTo(ROUTE_LOG)
                                        },
                                        modifier = Modifier.testTag("menu_chat_history")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New Chat", color = StarlightText) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.AddComment,
                                                contentDescription = null,
                                                tint = persona.accentColor
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            viewModel.resetSession()
                                        },
                                        modifier = Modifier.testTag("menu_new_chat")
                                    )
                                    val previewChats = recentLogs.filterNot { it.isNote }.take(3)
                                    if (previewChats.isNotEmpty()) {
                                        HorizontalDivider(color = HudBorderSubtle)
                                        previewChats.forEach { entry ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = entry.userPrompt,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MistSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                onClick = {
                                                    showChatMenu = false
                                                    viewModel.loadChatEntry(entry)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            IconButton(
                                onClick = { navigateTo(ROUTE_CORE) },
                                modifier = Modifier.testTag("close_subscreen_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Back to Core",
                                    tint = StarlightText,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CORE,
                        enterTransition = { fadeIn(tween(180)) },
                        exitTransition = { fadeOut(tween(160)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_CORE) {
                            CoreScreen(
                                viewModel = viewModel,
                                onOpenVoices = { navigateTo(ROUTE_VOICES) },
                                onOpenTranslate = { navigateTo(ROUTE_TRANSLATE) }
                            )
                        }
                        composable(ROUTE_TRANSLATE) {
                            TranslateScreen(viewModel = viewModel)
                        }
                        composable(ROUTE_VOICES) {
                            VoicesScreen(viewModel = viewModel)
                        }
                        composable(ROUTE_PROTOCOLS) {
                            ProtocolsScreen(
                                viewModel = viewModel,
                                onRunAndShowCore = { navigateTo(ROUTE_CORE) }
                            )
                        }
                        composable(ROUTE_LOG) {
                            LogScreen(
                                viewModel = viewModel,
                                onOpenCore = { navigateTo(ROUTE_CORE) }
                            )
                        }
                        composable(ROUTE_PREMIUM) {
                            PremiumScreen(
                                viewModel = viewModel,
                                onClose = { navigateTo(ROUTE_CORE) }
                            )
                        }
                    }
                }
            }
        }
    }
}
