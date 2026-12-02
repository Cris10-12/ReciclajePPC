package com.udistrital.reciclajeppc.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.udistrital.reciclajeppc.AppContainer
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.util.forRole
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.model.ConnectionStatus
import com.udistrital.reciclajeppc.domain.repository.DuplicateDocumentException
import com.udistrital.reciclajeppc.ui.components.BottomNavBar
import com.udistrital.reciclajeppc.ui.components.bottomNavItemsFor
import com.udistrital.reciclajeppc.ui.screens.auth.LoginScreen
import com.udistrital.reciclajeppc.ui.screens.auth.RegisterScreen
import com.udistrital.reciclajeppc.ui.screens.connections.ConnectionsScreen
import com.udistrital.reciclajeppc.ui.screens.connections.ConnectionsTab
import com.udistrital.reciclajeppc.ui.screens.connections.ConnectionsViewModel
import com.udistrital.reciclajeppc.ui.screens.connections.UserConnectionsScreen
import com.udistrital.reciclajeppc.ui.screens.connections.UserConnectionsViewModel
import com.udistrital.reciclajeppc.ui.screens.favorites.FavoritesScreen
import com.udistrital.reciclajeppc.ui.screens.favorites.FavoritesViewModel
import com.udistrital.reciclajeppc.ui.screens.gallery.GalleryScreen
import com.udistrital.reciclajeppc.ui.screens.gallery.GalleryViewModel
import com.udistrital.reciclajeppc.ui.screens.generator.CreateRequestScreen
import com.udistrital.reciclajeppc.ui.screens.generator.CreateRequestViewModel
import com.udistrital.reciclajeppc.ui.screens.generator.GeneratorHomeScreen
import com.udistrital.reciclajeppc.ui.screens.generator.GeneratorHomeViewModel
import com.udistrital.reciclajeppc.ui.screens.generator.MyRequestsScreen
import com.udistrital.reciclajeppc.ui.screens.generator.MyRequestsViewModel
import com.udistrital.reciclajeppc.ui.screens.menu.MainMenuScreen
import com.udistrital.reciclajeppc.ui.screens.messages.ChatScreen
import com.udistrital.reciclajeppc.ui.screens.messages.ChatViewModel
import com.udistrital.reciclajeppc.ui.screens.messages.MessagesScreen
import com.udistrital.reciclajeppc.ui.screens.messages.MessagesViewModel
import com.udistrital.reciclajeppc.ui.screens.people.PeopleScreen
import com.udistrital.reciclajeppc.ui.screens.people.PeopleViewModel
import com.udistrital.reciclajeppc.ui.screens.profile.EditProfileScreen
import com.udistrital.reciclajeppc.ui.screens.profile.EditProfileViewModel
import com.udistrital.reciclajeppc.ui.screens.profile.ProfileScreen
import com.udistrital.reciclajeppc.ui.screens.profile.ProfileViewModel
import com.udistrital.reciclajeppc.ui.screens.profile.PublicProfileScreen
import com.udistrital.reciclajeppc.ui.screens.profile.PublicProfileViewModel
import com.udistrital.reciclajeppc.ui.screens.recommendations.RecommendScreen
import com.udistrital.reciclajeppc.ui.screens.recommendations.RecommendViewModel
import com.udistrital.reciclajeppc.ui.screens.recycler.AgendaScreen
import com.udistrital.reciclajeppc.ui.screens.recycler.AgendaViewModel
import com.udistrital.reciclajeppc.ui.screens.recycler.ExploreScreen
import com.udistrital.reciclajeppc.ui.screens.recycler.ExploreViewModel
import com.udistrital.reciclajeppc.ui.screens.recycler.RecyclerHomeScreen
import com.udistrital.reciclajeppc.ui.screens.recycler.RecyclerHomeViewModel
import com.udistrital.reciclajeppc.ui.screens.shared.HistoryScreen
import com.udistrital.reciclajeppc.ui.screens.shared.HistoryViewModel
import com.udistrital.reciclajeppc.ui.screens.shared.RequestDetailScreen
import com.udistrital.reciclajeppc.ui.screens.shared.RequestDetailViewModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun AppNavGraph(container: AppContainer) {
    val sessionManager = container.sessionManager
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var lastRole by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(com.udistrital.reciclajeppc.domain.model.UserRole.GENERATOR) }
    var restoring by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(sessionManager) {
        if (sessionManager.currentUser.value == null) sessionManager.restore()
        if (sessionManager.currentUser.value != null) sessionManager.setRole(lastRole)
        restoring = false
    }
    if (restoring) {
        androidx.compose.material3.CircularProgressIndicator()
        return
    }
    val startRoute = androidx.compose.runtime.saveable.rememberSaveable {
        if (sessionManager.currentUser.value == null) Routes.LOGIN else Routes.MAIN_MENU
    }
    val role by sessionManager.activeRole.collectAsState()
    val user by sessionManager.currentUser.collectAsState()
    androidx.compose.runtime.LaunchedEffect(user?.id, currentRoute) {
        if (user == null && currentRoute != null && currentRoute !in setOf(Routes.LOGIN, Routes.REGISTER)) {
            navController.navigate(Routes.LOGIN) { popUpTo(navController.graph.id) { inclusive = true } }
        }
    }
    val scope = rememberCoroutineScope()
    val myConversations by remember(user?.id) {
        user?.let { container.messageRepository.observeConversations(it.id) }
            ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val allRequests by remember(user?.id) {
        if (user == null) flowOf(emptyList()) else container.requestRepository.observeRequests()
    }
        .collectAsState(initial = emptyList())
    val unreadMessages = user?.id?.let { myId ->
        myConversations.forRole(allRequests, myId, role).sumOf { it.unreadFor(myId) }
    } ?: 0

    val myConnections by remember(user?.id) {
        user?.let { container.socialRepository.observeConnections(it.id) }
            ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val pendingRequests = myConnections.count {
        it.status == ConnectionStatus.PENDING && it.receiverId == user?.id
    }


    val openUser: (String) -> Unit = { id ->
        if (id == user?.id) {
            navController.openOwnProfile(Routes.homeFor(role))
        } else {
            navController.navigate(Routes.publicProfile(id))
        }
    }

    val openMessages: () -> Unit = {
        navController.navigate(Routes.MESSAGES) { launchSingleTop = true }
    }

    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(user?.id) {
        if (user != null) com.udistrital.reciclajeppc.data.firebase.readFailures.collect {
            snackbar.showSnackbar(AppTexts.READ_FAILED)
        }
    }
    var previousStatuses by remember(user?.id) { mutableStateOf(emptyMap<String, RequestStatus>()) }
    androidx.compose.runtime.LaunchedEffect(allRequests, user?.id) {
        val uid = user?.id ?: return@LaunchedEffect
        val personal = allRequests.filter { it.generatorId == uid || it.recyclerId == uid }
        val changed = personal.filter { previousStatuses[it.id]?.let { old -> old != it.status } == true }
        previousStatuses = personal.associate { it.id to it.status }
        changed.lastOrNull()?.let { request ->
            snackbar.showSnackbar("${request.material.label} · ${request.status.label}")
        }
    }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        bottomBar = {
            if (currentRoute in Routes.tabRoutes) {
                BottomNavBar(
                    items = bottomNavItemsFor(role),
                    currentRoute = currentRoute,
                    onItemClick = { route ->
                        navController.navigateToTab(route, Routes.homeFor(role))
                    },
                    badgeCounts = mapOf(Routes.PEOPLE to pendingRequests)
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(padding)
        ) {

            composable(Routes.LOGIN) {
                var feedback by remember { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }
                val authScope = rememberCoroutineScope()
                LoginScreen(feedback = feedback, busy = busy,
                    onReset = { email ->
                        if (!busy) {
                            busy = true
                            authScope.launch {
                                feedback = if (container.authRepository.resetPassword(email).isSuccess)
                                    AppTexts.RESET_SENT else AppTexts.RESET_FAILED
                                busy = false
                            }
                        }
                    },
                    onLogin = { email, password ->
                        if (!busy) {
                            busy = true
                            authScope.launch {
                                sessionManager.login(email, password).onSuccess {
                                    navController.navigate(Routes.MAIN_MENU) {
                                        popUpTo(Routes.LOGIN) { inclusive = true }
                                    }
                                }.onFailure { feedback = AppTexts.LOGIN_FAILED }
                                busy = false
                            }
                        }
                    },
                    onGoToRegister = { navController.navigate(Routes.REGISTER) }
                )
            }
            composable(Routes.REGISTER) {
                var registering by remember { mutableStateOf(false) }
                val registerScope = rememberCoroutineScope()
                var registerError by remember { mutableStateOf<String?>(null) }

                RegisterScreen(
                    submitError = registerError,
                    busy = registering,
                    onRegister = { name, email, documentType, documentNumber,
                                   phone, neighborhood, password ->
                        if (registering) return@RegisterScreen
                        registering = true
                        registerError = null
                        registerScope.launch {
                            sessionManager.register(
                                name, email, documentType, documentNumber,
                                phone, neighborhood, password
                            ).onSuccess {
                                navController.navigate(Routes.MAIN_MENU) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            }.onFailure { error ->
                                registering = false
                                registerError = if (error is DuplicateDocumentException) {
                                    AppTexts.ERR_DOC_DUPLICATE
                                } else {
                                    AppTexts.ERR_REGISTER_GENERIC
                                }
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.MAIN_MENU) {
                MainMenuScreen(
                    userName = user?.name?.substringBefore(" ").orEmpty(),
                    onSelectRole = { selected ->
                        lastRole = selected
                        sessionManager.setRole(selected)
                        navController.navigate(Routes.homeFor(selected)) {
                            popUpTo(Routes.MAIN_MENU) { inclusive = true }
                        }
                    },
                    onLogout = {
                        scope.launch {
                            lastRole = com.udistrital.reciclajeppc.domain.model.UserRole.GENERATOR
                            sessionManager.logout()
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        }
                    }
                )
            }


            composable(Routes.GENERATOR_HOME) {
                val viewModel: GeneratorHomeViewModel =
                    viewModel(factory = GeneratorHomeViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                GeneratorHomeScreen(
                    state = state,
                    onUserClick = openUser,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onCreateRequest = { navController.navigate(Routes.CREATE_REQUEST) },
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) },
                    onSeeAll = {
                        navController.navigateToTab(Routes.MY_REQUESTS, Routes.GENERATOR_HOME)
                    }
                )
            }
            composable(Routes.CREATE_REQUEST + "?edit={edit}",
                arguments = listOf(navArgument("edit") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { entry ->
                val editId = entry.arguments?.getString("edit")
                val viewModel: CreateRequestViewModel =
                    viewModel(factory = CreateRequestViewModel.factory(container, editId))
                val state by viewModel.uiState.collectAsState()

                CreateRequestScreen(
                    state = state,
                    editing = editId != null,
                    onUpdate = viewModel::update,
                    onSubmit = viewModel::submit,
                    onPublished = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.MY_REQUESTS) {
                val viewModel: MyRequestsViewModel =
                    viewModel(factory = MyRequestsViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                MyRequestsScreen(
                    state = state,
                    onUserClick = openUser,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onFilterChange = viewModel::onFilterChange,
                    onCreateRequest = { navController.navigate(Routes.CREATE_REQUEST) },
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) },
                    onHistory = { navController.navigate(Routes.HISTORY) }
                )
            }

            //Reciclador
            composable(Routes.RECYCLER_HOME) {
                val viewModel: RecyclerHomeViewModel =
                    viewModel(factory = RecyclerHomeViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                RecyclerHomeScreen(
                    state = state,
                    onUserClick = openUser,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onExplore = {
                        navController.navigateToTab(Routes.EXPLORE, Routes.RECYCLER_HOME)
                    },
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) },
                    onSeeAgenda = {
                        navController.navigateToTab(Routes.AGENDA, Routes.RECYCLER_HOME)
                    }
                )
            }
            composable(Routes.EXPLORE) {
                val viewModel: ExploreViewModel =
                    viewModel(factory = ExploreViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                ExploreScreen(
                    state = state,
                    onUserClick = openUser,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onMaterialToggle = viewModel::onMaterialToggle,
                    onClearFilter = viewModel::onClearFilter,
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) }
                )
            }
            composable(Routes.AGENDA) {
                val viewModel: AgendaViewModel =
                    viewModel(factory = AgendaViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                AgendaScreen(
                    state = state,
                    onUserClick = openUser,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onExplore = {
                        navController.navigateToTab(Routes.EXPLORE, Routes.RECYCLER_HOME)
                    },
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) },
                    onHistory = { navController.navigate(Routes.HISTORY) }
                )
            }

            //Compartidas
            composable(Routes.HISTORY) {
                val viewModel: HistoryViewModel =
                    viewModel(factory = HistoryViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                HistoryScreen(
                    state = state,
                    onUserClick = openUser,
                    onFilterChange = viewModel::onFilterChange,
                    onRequestClick = { id -> navController.navigate(Routes.requestDetail(id)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.REQUEST_DETAIL,
                arguments = listOf(navArgument("requestId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("requestId").orEmpty()
                val viewModel: RequestDetailViewModel = viewModel(
                    key = "request-detail-$id",
                    factory = RequestDetailViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()

                RequestDetailScreen(
                    state = state,
                    onAccept = { viewModel.changeStatus(RequestStatus.ACCEPTED) },
                    onStart = { viewModel.changeStatus(RequestStatus.ON_THE_WAY) },
                    onComplete = { viewModel.changeStatus(RequestStatus.COMPLETED) },
                    onEdit = { navController.navigate(Routes.CREATE_REQUEST + "?edit=" + id) },
                    onCancel = { viewModel.changeStatus(RequestStatus.CANCELLED, it) },
                    onUserClick = openUser,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenChat = {
                        viewModel.openChat { conversationId ->
                            navController.navigate(Routes.chat(conversationId))
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.MESSAGES) {
                val viewModel: MessagesViewModel =
                    viewModel(factory = MessagesViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                MessagesScreen(
                    state = state,
                    onConversationClick = { id -> navController.navigate(Routes.chat(id)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.CHAT,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("conversationId").orEmpty()
                val viewModel: ChatViewModel = viewModel(
                    key = "chat-$id",
                    factory = ChatViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()

                ChatScreen(
                    state = state,
                    onDraftChange = viewModel::onDraftChange,
                    onSend = viewModel::send,
                    onRead = viewModel::markRead,
                    onUserClick = openUser,
                    onRequestClick = { requestId ->
                        navController.navigate(Routes.requestDetail(requestId))
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.PEOPLE) {
                val viewModel: PeopleViewModel =
                    viewModel(factory = PeopleViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                PeopleScreen(
                    state = state,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onQueryChange = viewModel::onQueryChange,
                    onRoleFilterChange = viewModel::onRoleFilterChange,
                    onUserClick = openUser,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onConnections = { navController.navigate(Routes.connections()) },
                    onFavorites = { navController.navigate(Routes.FAVORITES) },
                    onRequests = {
                        navController.navigate(Routes.connections(Routes.TAB_RECEIVED))
                    }
                )
            }
            composable(Routes.PROFILE) {
                val viewModel: ProfileViewModel =
                    viewModel(factory = ProfileViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                ProfileScreen(
                    state = state,
                    unreadMessages = unreadMessages,
                    onMessages = openMessages,
                    onEdit = { navController.navigate(Routes.EDIT_PROFILE) },
                    onGallery = {
                        state.user?.let { navController.navigate(Routes.gallery(it.id)) }
                    },
                    onConnections = { navController.navigate(Routes.connections()) },
                    onFavorites = { navController.navigate(Routes.FAVORITES) },
                    onHistory = { navController.navigate(Routes.HISTORY) },
                    onChangeRole = {
                        navController.navigate(Routes.MAIN_MENU) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                    onLogout = {
                        scope.launch {
                            lastRole = com.udistrital.reciclajeppc.domain.model.UserRole.GENERATOR
                            sessionManager.logout()
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable(Routes.EDIT_PROFILE) {
                val viewModel: EditProfileViewModel =
                    viewModel(factory = EditProfileViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                EditProfileScreen(
                    state = state,
                    onNameChange = viewModel::onNameChange,
                    onPhoneChange = viewModel::onPhoneChange,
                    onNeighborhoodChange = viewModel::onNeighborhoodChange,
                    onBioChange = viewModel::onBioChange,
                    onAvatarChange = viewModel::onAvatarChange,
                    onSave = viewModel::save,
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.GALLERY,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("userId").orEmpty()
                val viewModel: GalleryViewModel = viewModel(
                    key = "gallery-$id",
                    factory = GalleryViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()

                GalleryScreen(
                    state = state,
                    onAddPhotos = viewModel::addPhotos,
                    onDeletePhoto = viewModel::deletePhoto,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.PUBLIC_PROFILE,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("userId").orEmpty()
                val viewModel: PublicProfileViewModel = viewModel(
                    key = "public-profile-$id",
                    factory = PublicProfileViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()
                androidx.compose.runtime.LaunchedEffect(viewModel) {
                    viewModel.events.collect { snackbar.showSnackbar(it) }
                }
                val inTrail =
                    navController.previousBackStackEntry?.destination?.route in profileTrailRoutes

                PublicProfileScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onConnect = viewModel::sendRequest,
                    onAccept = viewModel::acceptRequest,
                    onReject = viewModel::rejectRequest,
                    onRemoveConnection = viewModel::removeConnection,
                    onRecommend = { navController.navigate(Routes.recommend(id)) },
                    onMessage = {
                        viewModel.openChat { conversationId ->
                            navController.navigate(Routes.chat(conversationId))
                        }
                    },
                    onGallery = { navController.navigate(Routes.gallery(id)) },
                    onConnectionsClick = { navController.navigate(Routes.userConnections(id)) },
                    onUserClick = openUser,
                    onCloseTrail = if (inTrail) ({ navController.closeProfileTrail() }) else null
                )
            }

            composable(
                route = Routes.RECOMMEND,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("userId").orEmpty()
                val viewModel: RecommendViewModel = viewModel(
                    key = "recommend-$id",
                    factory = RecommendViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()

                RecommendScreen(
                    state = state,
                    onCommentChange = viewModel::onCommentChange,
                    onSubmit = viewModel::submit,
                    onRemove = viewModel::remove,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.CONNECTIONS,
                arguments = listOf(
                    navArgument(Routes.ARG_TAB) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val initialTab =
                    if (entry.arguments?.getString(Routes.ARG_TAB) == Routes.TAB_RECEIVED) {
                        ConnectionsTab.RECEIVED
                    } else {
                        ConnectionsTab.CONNECTED
                    }
                val viewModel: ConnectionsViewModel = viewModel(
                    factory = ConnectionsViewModel.factory(container, initialTab)
                )
                val state by viewModel.uiState.collectAsState()

                ConnectionsScreen(
                    state = state,
                    onTabChange = viewModel::onTabChange,
                    onAccept = viewModel::accept,
                    onReject = viewModel::reject,
                    onCancelSent = viewModel::cancelSent,
                    onRemove = viewModel::remove,
                    onUserClick = openUser,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.FAVORITES) {
                val viewModel: FavoritesViewModel =
                    viewModel(factory = FavoritesViewModel.factory(container))
                val state by viewModel.uiState.collectAsState()

                FavoritesScreen(
                    state = state,
                    onUserClick = openUser,
                    onRemoveFavorite = viewModel::removeFavorite,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.USER_CONNECTIONS,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("userId").orEmpty()
                val viewModel: UserConnectionsViewModel = viewModel(
                    key = "user-connections-$id",
                    factory = UserConnectionsViewModel.factory(container, id)
                )
                val state by viewModel.uiState.collectAsState()
                val inTrail =
                    navController.previousBackStackEntry?.destination?.route in profileTrailRoutes

                UserConnectionsScreen(
                    state = state,
                    onUserClick = openUser,
                    onBack = { navController.popBackStack() },
                    onCloseTrail = if (inTrail) ({ navController.closeProfileTrail() }) else null
                )
            }
        }
    }
}

/**cambia de pestaña sin acumular pantallas ni perder el estado*/
private fun NavHostController.navigateToTab(route: String, homeRoute: String) {
    navigate(route) {
        popUpTo(homeRoute) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**pantallas que forman una cadena de perfiles y listas de conexiones*/
private val profileTrailRoutes = setOf(Routes.PUBLIC_PROFILE, Routes.USER_CONNECTIONS)

/**abre la pestaña Perfil desde cualquier pantalla, descartando lo recorrido*/
private fun NavHostController.openOwnProfile(homeRoute: String) {
    navigate(Routes.PROFILE) {
        popUpTo(homeRoute) { saveState = false }
        launchSingleTop = true
    }
}

/**sale de la cadena de perfiles y vuelve a la pantalla donde empezó*/
private fun NavHostController.closeProfileTrail() {
    var guard = 0
    while (currentDestination?.route in profileTrailRoutes && guard < 50) {
        if (!popBackStack()) break
        guard++
    }
}