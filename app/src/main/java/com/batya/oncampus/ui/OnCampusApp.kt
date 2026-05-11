package com.batya.oncampus.ui

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.batya.oncampus.data.local.db.AppDatabase
import com.batya.oncampus.data.repository.LocationRepository
import com.batya.oncampus.data.repository.PreferenceRepository
import com.batya.oncampus.data.repository.SignalRepository
import com.batya.oncampus.ui.screens.AdminAccessScreen
import com.batya.oncampus.ui.screens.AdminCampusesScreen
import com.batya.oncampus.ui.screens.AdminIdsScreen
import com.batya.oncampus.ui.screens.CampusScreen
import com.batya.oncampus.ui.screens.HomeScreen
import com.batya.oncampus.ui.screens.IdLoginScreen
import com.batya.oncampus.ui.screens.MapScreen
import com.batya.oncampus.ui.screens.OnboardingScreen
import com.batya.oncampus.ui.screens.PostSignalScreen
import com.batya.oncampus.ui.screens.SettingsScreen
import com.batya.oncampus.ui.screens.SignalDetailScreen
import com.batya.oncampus.ui.screens.SplashScreen
import com.batya.oncampus.viewmodel.SignalViewModel
import com.batya.oncampus.viewmodel.SignalViewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun OnCampusApp() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val application = context.applicationContext as Application

    // --- Dependency wiring (single instance per Activity) ---
    val database = remember { AppDatabase.getDatabase(context) }
    val preferenceRepository = remember { PreferenceRepository(context) }
    val signalRepository = remember {
        SignalRepository(FirebaseFirestore.getInstance(), database.signalDao())
    }
    val locationRepository = remember { LocationRepository(context) }
    val auth = remember { FirebaseAuth.getInstance() }
    val authRepository = remember {
        com.batya.oncampus.data.repository.AuthRepository(auth, FirebaseFirestore.getInstance())
    }
    val campusRepository = remember {
        com.batya.oncampus.data.repository.CampusRepository(FirebaseFirestore.getInstance())
    }
    // Places SDK requires a real API key. If missing, PlacesRepository = null,
    // and the admin "Add Campus" form falls back to manual name + no auto-pin.
    val placesRepository = remember {
        try {
            val keyField = com.batya.oncampus.BuildConfig::class.java
                .getDeclaredField("MAPS_API_KEY")
            val key = keyField.get(null) as? String ?: ""
            if (key.isBlank() || key == "YOUR_API_KEY_HERE") null
            else com.batya.oncampus.data.repository.PlacesRepository(context, key)
        } catch (_: Throwable) { null }
    }
    val factory = remember {
        SignalViewModelFactory(
            application = application,
            repository = signalRepository,
            locationRepository = locationRepository,
            preferenceRepository = preferenceRepository,
            auth = auth
        )
    }
    val viewModel: SignalViewModel = viewModel(factory = factory)

    val authFactory = remember {
        com.batya.oncampus.viewmodel.AuthViewModelFactory(authRepository, preferenceRepository)
    }
    val authViewModel: com.batya.oncampus.viewmodel.AuthViewModel =
        viewModel(factory = authFactory)

    val adminFactory = remember {
        com.batya.oncampus.viewmodel.AdminViewModelFactory(campusRepository, placesRepository)
    }
    val adminViewModel: com.batya.oncampus.viewmodel.AdminViewModel =
        viewModel(factory = adminFactory)

    // Campus is sourced from DataStore. The ViewModel also observes this internally;
    // we read it here only to pass into screens that need the current value.
    val campusId by viewModel.campusId.collectAsState()

    // --- Bottom-bar visibility ---
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in setOf(Route.HOME, Route.MAP, Route.SETTINGS)

    val tabs = listOf(
        BottomTab(Route.HOME, "Home", Icons.Default.Home),
        BottomTab(Route.MAP, "Map", Icons.Default.LocationOn),
        BottomTab(Route.SETTINGS, "Settings", Icons.Default.Settings)
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            selected = navBackStackEntry?.destination?.hierarchy
                                ?.any { it.route == tab.route } == true,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showBottomBar) {
                FloatingActionButton(onClick = { navController.navigate(Route.POST) }) {
                    Icon(Icons.Default.Add, contentDescription = "Post Signal")
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.SPLASH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Route.SPLASH) {
                SplashScreen(navController = navController, prefs = preferenceRepository)
            }
            composable(Route.ONBOARDING) {
                OnboardingScreen(navController = navController, prefs = preferenceRepository)
            }
            composable(Route.LOGIN) {
                IdLoginScreen(
                    navController = navController,
                    authViewModel = authViewModel,
                    campusId = campusId
                )
            }
            composable(Route.CAMPUS) {
                CampusScreen(
                    navController = navController,
                    prefs = preferenceRepository,
                    adminViewModel = adminViewModel
                )
            }
            composable(Route.ADMIN_ACCESS) {
                AdminAccessScreen(navController = navController)
            }
            composable(Route.ADMIN_CAMPUSES) {
                AdminCampusesScreen(
                    navController = navController,
                    adminViewModel = adminViewModel
                )
            }
            composable(Route.ADMIN_IDS) {
                AdminIdsScreen(
                    navController = navController,
                    adminViewModel = adminViewModel
                )
            }
            composable(Route.HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    campusId = campusId,
                    onNavigateToPost = { navController.navigate(Route.POST) },
                    onNavigateToSettings = { navController.navigate(Route.SETTINGS) },
                    onNavigateToDetail = { id -> navController.navigate("${Route.DETAIL}/$id") }
                )
            }
            composable(Route.POST) {
                PostSignalScreen(
                    viewModel = viewModel,
                    campusId = campusId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Route.SETTINGS) {
                val coroutineScope = rememberCoroutineScope()
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateToCampusSelection = { navController.navigate(Route.CAMPUS) },
                    onNavigateToAdmin = { navController.navigate(Route.ADMIN_ACCESS) },
                    onSignOut = {
                        coroutineScope.launch {
                            preferenceRepository.clearStudentId()
                            navController.navigate(Route.LOGIN) {
                                popUpTo(Route.HOME) { inclusive = true }
                            }
                        }
                    }
                )
            }
            composable("${Route.DETAIL}/{id}") { backStack ->
                val id = backStack.arguments?.getString("id")
                SignalDetailScreen(
                    signalId = id,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Route.MAP) {
                MapScreen(
                    viewModel = viewModel,
                    onSignalClick = { id -> navController.navigate("${Route.DETAIL}/$id") }
                )
            }
        }
    }
}

/** All navigation route names in one place. Prevents typos. */
object Route {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val CAMPUS = "campus"
    const val HOME = "home"
    const val POST = "post"
    const val SETTINGS = "settings"
    const val MAP = "map"
    const val DETAIL = "detail"
    const val ADMIN_ACCESS = "admin_access"
    const val ADMIN_CAMPUSES = "admin_campuses"
    const val ADMIN_IDS = "admin_ids"
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)
