package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOutSafely
import com.example.core.configureAppCheck
import com.example.data.CompanionId
import com.example.data.SayoriAiService
import com.example.data.SayoriRepository
import com.example.data.UiState
import com.example.notifications.SayoriNotificationHelper
import com.example.ui.SayoriViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CompanionsScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.RelaxScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.RinconAlbaTheme
import com.example.widget.SayoriWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private object AppRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val JOURNAL = "journal"
    const val RELAX = "relax"
    const val GOALS = "goals"
    const val COMPANIONS = "companions"
    const val STATS = "stats"
}

private val appTabs = listOf(
    NavTab(AppRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab(AppRoutes.CHAT, R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavTab(AppRoutes.JOURNAL, R.string.nav_journal, Icons.Rounded.Book, Icons.Outlined.Book),
    NavTab(AppRoutes.RELAX, R.string.nav_relax, Icons.Rounded.Spa, Icons.Outlined.Spa),
    NavTab(AppRoutes.GOALS, R.string.nav_goals, Icons.Rounded.Flag, Icons.Outlined.Flag)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure App Check with launch intent before setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        SayoriNotificationHelper.createChannel(this)
        enableEdgeToEdge()

        val openChatFromWidget = intent?.getBooleanExtra(SayoriWidgetProvider.EXTRA_OPEN_CHAT, false) == true

        setContent {
            RinconAlbaTheme(companionId = CompanionId.HANA) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(startOnChat = openChatFromWidget)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun AppRoot(startOnChat: Boolean) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        // Key composition by uid so account switches tear down old Firestore streams cleanly
        key(user.uid) {
            AuthenticatedApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "Solecito",
                startOnChat = startOnChat
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    userDisplayName: String,
    startOnChat: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: SayoriViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SayoriViewModel(
                    repository = SayoriRepository(db),
                    aiService = SayoriAiService(),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val selectedCompanionId by viewModel.selectedCompanionId.collectAsStateWithLifecycle()
    val bondsState by viewModel.bondsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val chatAiState by viewModel.chatAiState.collectAsStateWithLifecycle()
    val moodEntriesState by viewModel.moodEntriesState.collectAsStateWithLifecycle()
    val worryNotesState by viewModel.worryNotesState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val dailyQuote by viewModel.dailyQuote.collectAsStateWithLifecycle()
    val isGeneratingQuote by viewModel.isGeneratingQuote.collectAsStateWithLifecycle()
    val currentAffirmation by viewModel.currentAffirmation.collectAsStateWithLifecycle()
    val isGeneratingAffirmation by viewModel.isGeneratingAffirmation.collectAsStateWithLifecycle()
    val isReframingWorry by viewModel.isReframingWorry.collectAsStateWithLifecycle()
    val isClaimingGiftId by viewModel.isClaimingGiftId.collectAsStateWithLifecycle()
    val lastBondGainText by viewModel.lastBondGainText.collectAsStateWithLifecycle()
    val reflectingEntryId by viewModel.reflectingEntryId.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: AppRoutes.HOME
    val showTopLevelChrome = currentRoute != AppRoutes.COMPANIONS && currentRoute != AppRoutes.STATS

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openCompanions() {
        navController.navigate(AppRoutes.COMPANIONS) {
            launchSingleTop = true
        }
    }

    fun openStats() {
        navController.navigate(AppRoutes.STATS) {
            launchSingleTop = true
        }
    }

    // Apply the active companion's full Material 3 theme live across the authenticated app
    RinconAlbaTheme(companionId = selectedCompanionId) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail && showTopLevelChrome) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                appTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail && showTopLevelChrome) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                appTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag("rail_${tab.route}")
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = if (startOnChat) AppRoutes.CHAT else AppRoutes.HOME,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(AppRoutes.HOME) {
                                HomeScreen(
                                    displayName = userDisplayName,
                                    selectedCompanionId = selectedCompanionId,
                                    bondsState = bondsState,
                                    profileState = profileState,
                                    moodEntriesState = moodEntriesState,
                                    projectsState = projectsState,
                                    dailyQuote = dailyQuote,
                                    isGeneratingQuote = isGeneratingQuote,
                                    onRefreshQuote = { viewModel.refreshDailyMotivation(userDisplayName) },
                                    onQuickMoodCheckIn = viewModel::quickCheckInMood,
                                    onSelectCompanion = viewModel::selectCompanion,
                                    onNavigateToCompanions = ::openCompanions,
                                    onNavigateToChat = { navigateTo(AppRoutes.CHAT) },
                                    onNavigateToJournal = { navigateTo(AppRoutes.JOURNAL) },
                                    onNavigateToStats = ::openStats,
                                    onNavigateToRelax = { navigateTo(AppRoutes.RELAX) },
                                    onNavigateToGoals = { navigateTo(AppRoutes.GOALS) },
                                    onSignOut = { signOutSafely(credentialManager, scope) }
                                )
                            }
                            composable(AppRoutes.CHAT) {
                                ChatScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    bondsState = bondsState,
                                    chatState = chatState,
                                    aiState = chatAiState,
                                    lastBondGainText = lastBondGainText,
                                    onSendMessage = { text, bonusXp ->
                                        viewModel.sendChatMessage(rawText = text, bonusXp = bonusXp)
                                    },
                                    onReactMessage = viewModel::reactToChatMessage,
                                    onSaveMemory = viewModel::saveMessageAsMemory,
                                    onOpenCompanions = ::openCompanions,
                                    onClearError = viewModel::clearChatAiError,
                                    onClearHistory = viewModel::clearChatHistory
                                )
                            }
                            composable(AppRoutes.JOURNAL) {
                                JournalScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    moodEntriesState = moodEntriesState,
                                    reflectingEntryId = reflectingEntryId,
                                    onSaveEntry = viewModel::saveMoodEntry,
                                    onAskReflection = viewModel::requestCompanionReflectionForEntry,
                                    onDeleteEntry = viewModel::deleteMoodEntry,
                                    onOpenStats = ::openStats
                                )
                            }
                            composable(AppRoutes.RELAX) {
                                RelaxScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    currentAffirmation = currentAffirmation,
                                    isGeneratingAffirmation = isGeneratingAffirmation,
                                    worryNotesState = worryNotesState,
                                    isReframingWorry = isReframingWorry,
                                    onPickLocalAffirmation = viewModel::pickLocalAffirmation,
                                    onGenerateAffirmation = viewModel::generateFreshAffirmation,
                                    onSubmitWorry = viewModel::submitWorryToJar,
                                    onDeleteWorry = viewModel::deleteWorryNote,
                                    onGrantWellnessBonus = viewModel::grantWellnessBonus
                                )
                            }
                            composable(AppRoutes.GOALS) {
                                GoalsScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    profileState = profileState,
                                    projectsState = projectsState,
                                    remindersState = remindersState,
                                    onAddProject = viewModel::addProject,
                                    onStepProject = viewModel::stepProject,
                                    onToggleProjectPaused = viewModel::toggleProjectPaused,
                                    onDeleteProject = viewModel::deleteProject,
                                    onUpdateDailyMotivation = viewModel::updateDailyMotivationSettings,
                                    onAddReminder = viewModel::addReminder,
                                    onToggleReminder = viewModel::toggleReminder,
                                    onDeleteReminder = viewModel::deleteReminder,
                                    onShowMessage = viewModel::postMessage
                                )
                            }
                            composable(AppRoutes.COMPANIONS) {
                                val bondsMap = (bondsState as? UiState.Success)?.data.orEmpty()
                                val profile = (profileState as? UiState.Success)?.data
                                CompanionsScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    bonds = bondsMap,
                                    giftInventory = profile?.giftInventory.orEmpty(),
                                    chatGiftProgress = (profile?.chatGiftProgress ?: 0L).toInt(),
                                    isClaimingGiftId = isClaimingGiftId,
                                    onBack = { navController.popBackStack() },
                                    onSelectCompanion = viewModel::selectCompanion,
                                    onSendVirtualGift = viewModel::sendVirtualGift,
                                    onClaimGift = viewModel::claimGift,
                                    onOpenChat = {
                                        navController.popBackStack()
                                        navigateTo(AppRoutes.CHAT)
                                    }
                                )
                            }
                            composable(AppRoutes.STATS) {
                                StatsScreen(
                                    selectedCompanionId = selectedCompanionId,
                                    moodEntriesState = moodEntriesState,
                                    onBack = { navController.popBackStack() },
                                    onOpenJournal = {
                                        navController.popBackStack()
                                        navigateTo(AppRoutes.JOURNAL)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
