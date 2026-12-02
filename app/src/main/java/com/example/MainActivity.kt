package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.CrashReporter
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.OhanaAiRepository
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.model.UiState
import com.example.data.network.PayPalBackendClient
import com.example.data.repository.OhanaMarketplaceRepository
import com.example.data.repository.OhanaMessagingAndAdminRepository
import com.example.security.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileAndAiScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.OhanaTalkTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object OhanaRoutes {
    const val DISCOVER = "discover"
    const val CHATS = "chats"
    const val COMMUNITY = "community"
    const val WALLET = "wallet"
    const val STUDIO = "studio"
    const val CHAT_ROOM = "chat_room/{conversationId}"
    fun chatRoom(id: String) = "chat_room/$id"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            OhanaTalkTheme {
                var lastCrash by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    lastCrash = withContext(Dispatchers.IO) {
                        CrashReporter.readLastCrash(applicationContext)
                    }
                }
                if (lastCrash != null) {
                    AlertDialog(
                        onDismissRequest = {
                            CrashReporter.clear(applicationContext)
                            lastCrash = null
                        },
                        title = { Text("Last crash report") },
                        text = {
                            Text(
                                text = lastCrash.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                lastCrash?.let { crash ->
                                    runCatching {
                                        val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Ohana Talk crash", crash))
                                    }
                                }
                            }) { Text("Copy") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                CrashReporter.clear(applicationContext)
                                lastCrash = null
                            }) { Text("Dismiss") }
                        }
                    )
                }
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    OhanaAppRoot()
                }
            }
        }
    }
}

@Composable
fun OhanaAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedOhanaApp(currentUserId = user.uid)
        }
    }
}

@Composable
fun AuthenticatedOhanaApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    marketplaceRepo = OhanaMarketplaceRepository(db),
                    messagingRepo = OhanaMessagingAndAdminRepository(db),
                    aiRepo = OhanaAiRepository(),
                    paypalClient = PayPalBackendClient(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val myProfileState by viewModel.myPublicProfile.collectAsStateWithLifecycle()
    val myPrivate by viewModel.myPrivateAccount.collectAsStateWithLifecycle()
    val creatorsState by viewModel.creatorsState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val communityPostsState by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val myReports by viewModel.myReports.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminReports.collectAsStateWithLifecycle()
    val adminPrivateAccounts by viewModel.adminPrivateAccounts.collectAsStateWithLifecycle()
    val adminTransactions by viewModel.adminTransactions.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val selectedCreatorReviews by viewModel.selectedCreatorReviews.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeComments by viewModel.activeComments.collectAsStateWithLifecycle()
    val aiCoachState by viewModel.aiCoachState.collectAsStateWithLifecycle()
    val aiPricingState by viewModel.aiPricingState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val externalUrl by viewModel.externalUrlToOpen.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(externalUrl) {
        externalUrl?.let { url ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
            } finally {
                viewModel.clearExternalUrl()
            }
        }
    }

    when (val profileState = myProfileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            OnboardingScreen(
                isBusy = isBusy,
                statusMessage = profileState.message,
                onCompleteRegistration = viewModel::completeOnboarding
            )
        }
        is UiState.Success -> {
            val profile = profileState.data
            if (profile == null) {
                OnboardingScreen(
                    isBusy = isBusy,
                    statusMessage = statusBanner,
                    onCompleteRegistration = viewModel::completeOnboarding
                )
            } else {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: OhanaRoutes.DISCOVER
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(statusBanner) {
                    statusBanner?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusBanner()
                    }
                }

                val pendingRequestCount = (conversationsState as? UiState.Success)?.data
                    ?.count { it.status == "PENDING_CREATOR" && it.creatorId == currentUserId } ?: 0

                val isChatRoom = currentRoute.startsWith("chat_room/")
                val useRail = LocalConfiguration.current.screenWidthDp >= 600

                val navItems = listOf(
                    Triple(OhanaRoutes.DISCOVER, "Discover", Icons.Filled.Explore),
                    Triple(OhanaRoutes.CHATS, "Chats", Icons.Filled.ChatBubble),
                    Triple(OhanaRoutes.COMMUNITY, "Ohana", Icons.Filled.Groups),
                    Triple(OhanaRoutes.WALLET, "Wallet", Icons.Filled.AccountBalanceWallet),
                    Triple(OhanaRoutes.STUDIO, "Studio", Icons.Filled.Person)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && !isChatRoom) {
                        NavigationRail {
                            navItems.forEach { (route, label, icon) ->
                                NavigationRailItem(
                                    selected = currentRoute == route,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(OhanaRoutes.DISCOVER) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        if (route == OhanaRoutes.CHATS && pendingRequestCount > 0) {
                                            BadgedBox(badge = { Badge { Text("$pendingRequestCount") } }) {
                                                Icon(icon, contentDescription = label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = label)
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail && !isChatRoom) {
                                NavigationBar {
                                    navItems.forEach { (route, label, icon) ->
                                        NavigationBarItem(
                                            selected = currentRoute == route,
                                            onClick = {
                                                navController.navigate(route) {
                                                    popUpTo(OhanaRoutes.DISCOVER) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                if (route == OhanaRoutes.CHATS && pendingRequestCount > 0) {
                                                    BadgedBox(badge = { Badge { Text("$pendingRequestCount") } }) {
                                                        Icon(icon, contentDescription = label)
                                                    }
                                                } else {
                                                    Icon(icon, contentDescription = label)
                                                }
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_$route")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = OhanaRoutes.DISCOVER,
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable(OhanaRoutes.DISCOVER) {
                                DiscoverScreen(
                                    creatorsState = creatorsState,
                                    myPrivate = myPrivate,
                                    currentUserId = currentUserId,
                                    filters = filters,
                                    platformConfig = platformConfig,
                                    selectedCreatorReviews = selectedCreatorReviews,
                                    onUpdateFilters = viewModel::updateFilters,
                                    onSelectCreatorForReviews = viewModel::selectCreatorForReviews,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onSendPaidRequest = { creator, tier, topic, intro ->
                                        viewModel.sendPaidChatRequest(creator, tier, topic, intro) {
                                            navController.navigate(OhanaRoutes.CHATS)
                                        }
                                    },
                                    onSubmitReport = { targetUid, type, reason ->
                                        viewModel.submitReport(targetUid, "", type, reason)
                                    }
                                )
                            }
                            composable(OhanaRoutes.CHATS) {
                                ChatsScreen(
                                    conversationsState = conversationsState,
                                    currentUserId = currentUserId,
                                    onOpenConversation = { conv ->
                                        viewModel.selectConversation(conv.id)
                                        navController.navigate(OhanaRoutes.chatRoom(conv.id))
                                    },
                                    onRespondToRequest = viewModel::respondToRequest,
                                    onReportUser = { uid, type, reason ->
                                        viewModel.submitReport(uid, "", type, reason)
                                    }
                                )
                            }
                            composable(OhanaRoutes.CHAT_ROOM) { backStack ->
                                val convId = backStack.arguments?.getString("conversationId").orEmpty()
                                LaunchedEffect(convId) { viewModel.selectConversation(convId) }
                                val conv = (conversationsState as? UiState.Success)?.data?.firstOrNull { it.id == convId }
                                if (conv != null) {
                                    ChatRoomScreen(
                                        conversation = conv,
                                        messages = activeMessages,
                                        currentUserId = currentUserId,
                                        onBack = {
                                            viewModel.selectConversation(null)
                                            navController.popBackStack()
                                        },
                                        onSendMessage = { type, body, mediaUrl, mediaDur, callDur ->
                                            viewModel.sendChatMessage(conv, type, body, mediaUrl, mediaDur, callDur)
                                        },
                                        onTypingChanged = { typing -> viewModel.setTyping(conv, typing) },
                                        onMarkRead = { msgId -> viewModel.markMessageRead(conv.id, msgId) },
                                        onTranslateMessage = { msg, lang -> viewModel.translateMessage(conv.id, msg, lang) },
                                        onAiDraftReply = viewModel::draftAiReply,
                                        onSubmitReview = viewModel::submitReview
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                            composable(OhanaRoutes.COMMUNITY) {
                                CommunityScreen(
                                    postsState = communityPostsState,
                                    comments = activeComments,
                                    currentUserId = currentUserId,
                                    onSelectPostForComments = viewModel::selectPostForComments,
                                    onCreatePost = viewModel::createCommunityPost,
                                    onToggleLike = viewModel::togglePostLike,
                                    onAddComment = viewModel::addComment,
                                    onAiPublishPromo = viewModel::generateAiPromoAndPublish,
                                    onReportPost = { authorUid, postId, type, reason ->
                                        viewModel.submitReport(authorUid, postId, type, reason)
                                    }
                                )
                            }
                            composable(OhanaRoutes.WALLET) {
                                WalletScreen(
                                    myPublic = profile,
                                    myPrivate = myPrivate,
                                    platformConfig = platformConfig,
                                    transactions = transactions,
                                    paypalConfigured = viewModel.paypalClient.isConfigured,
                                    onSavePayPalEmail = viewModel::savePayPalEmail,
                                    onLaunchPayPalOnboarding = viewModel::launchPayPalOnboarding,
                                    onRequestPayout = viewModel::requestWalletPayout,
                                    onUpdateCurrency = { cur ->
                                        viewModel.updatePrivateSettings(mapOf("preferredCurrency" to cur), "Currency updated to $cur.")
                                    },
                                    onUpdateCreatorPricing = viewModel::updateProfileAndPricing,
                                    onUpdateExemptUsers = { exemptList ->
                                        viewModel.updatePrivateSettings(mapOf("exemptUserIds" to exemptList), "Friends & Family exempt list saved.")
                                    }
                                )
                            }
                            composable(OhanaRoutes.STUDIO) {
                                ProfileAndAiScreen(
                                    myPublic = profile,
                                    myPrivate = myPrivate,
                                    isAdmin = isAdmin,
                                    allCreators = (creatorsState as? UiState.Success)?.data.orEmpty(),
                                    adminPrivateAccounts = adminPrivateAccounts,
                                    adminReports = adminReports,
                                    adminTransactions = adminTransactions,
                                    myReports = myReports,
                                    platformConfig = platformConfig,
                                    aiCoachState = aiCoachState,
                                    aiPricingState = aiPricingState,
                                    onAskAiCoach = viewModel::askAiBusinessCoach,
                                    onGenerateAiBio = viewModel::generateAiBio,
                                    onGenerateAiPricing = viewModel::generateAiPricing,
                                    onUpdateProfile = viewModel::updateProfileAndPricing,
                                    onUpdatePrivateSettings = viewModel::updatePrivateSettings,
                                    onSubmitSupportOrReport = viewModel::submitReport,
                                    onAdminFlags = viewModel::adminToggleFlags,
                                    onAdminResolveReport = viewModel::adminResolveReport,
                                    onAdminSaveConfig = viewModel::adminSaveConfig,
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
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
