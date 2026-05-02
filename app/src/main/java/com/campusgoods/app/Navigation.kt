package com.campusgoods.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.campusgoods.app.data.repository.AuthRepository
import com.campusgoods.app.ui.auth.AuthScreen
import com.campusgoods.app.ui.detail.DetailScreen
import com.campusgoods.app.ui.home.HomeScreen
import com.campusgoods.app.ui.messages.ChatScreen
import com.campusgoods.app.ui.messages.ConversationListScreen
import com.campusgoods.app.ui.profile.MyBoughtItemsScreen
import com.campusgoods.app.ui.profile.MyPublishedItemsScreen
import com.campusgoods.app.ui.profile.ProfileScreen
import com.campusgoods.app.ui.publish.PublishScreen
import com.campusgoods.app.ui.search.SearchScreen

sealed class Screen(val route: String) {
    object Auth : Screen("auth")
    object Home : Screen("home")
    object Search : Screen("search")
    object Publish : Screen("publish")
    object Messages : Screen("messages")
    object Profile : Screen("profile")
    object Detail : Screen("detail/{itemId}") {
        fun createRoute(itemId: String) = "detail/$itemId"
    }
    object EditItem : Screen("edit/{itemId}") {
        fun createRoute(itemId: String) = "edit/$itemId"
    }
    object Chat : Screen("chat/{conversationId}") {
        fun createRoute(convId: String) = "chat/$convId"
    }
    object MyItems : Screen("my_items")
    object BoughtItems : Screen("bought_items")
}

data class BottomNavItem(val screen: Screen, val label: String, val icon: ImageVector)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, "首页", Icons.Default.Home),
    BottomNavItem(Screen.Search, "搜索", Icons.Default.Search),
    BottomNavItem(Screen.Publish, "发布", Icons.Default.Add),
    BottomNavItem(Screen.Messages, "消息", Icons.Default.Email),
    BottomNavItem(Screen.Profile, "我的", Icons.Default.Person)
)

val bottomNavRoutes = bottomNavItems.map { it.screen.route }.toSet()

@Composable
fun CampusGoodsApp() {
    val navController = rememberNavController()
    val authRepo = remember { AuthRepository() }
    val startDestination = if (authRepo.isLoggedIn()) Screen.Home.route else Screen.Auth.route

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomNavRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.screen.route,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(Screen.Home.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding)
        ) {
            composable(Screen.Auth.route) {
                AuthScreen(onAuthSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Auth.route) { inclusive = true }
                    }
                })
            }
            composable(Screen.Home.route) {
                HomeScreen(onItemClick = { item ->
                    navController.navigate(Screen.Detail.createRoute(item.id))
                })
            }
            composable(Screen.Search.route) {
                SearchScreen(onItemClick = { item ->
                    navController.navigate(Screen.Detail.createRoute(item.id))
                })
            }
            composable(Screen.Publish.route) {
                PublishScreen(
                    onBack = { navController.popBackStack() },
                    onSuccess = { navController.popBackStack() }
                )
            }
            composable(Screen.Messages.route) {
                ConversationListScreen(onConversationClick = { convId ->
                    navController.navigate(Screen.Chat.createRoute(convId))
                })
            }
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onItemClick = { item -> navController.navigate(Screen.Detail.createRoute(item.id)) },
                    onPublishClick = { navController.navigate(Screen.Publish.route) },
                    onMyItemsClick = { navController.navigate(Screen.MyItems.route) },
                    onBoughtItemsClick = { navController.navigate(Screen.BoughtItems.route) },
                    onSignedOut = {
                        navController.navigate(Screen.Auth.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                Screen.Detail.route,
                arguments = listOf(navArgument("itemId") { type = NavType.StringType })
            ) { backStack ->
                val itemId = backStack.arguments?.getString("itemId") ?: return@composable
                DetailScreen(
                    itemId = itemId,
                    onBack = { navController.popBackStack() },
                    onNavigateToChat = { convId -> navController.navigate(Screen.Chat.createRoute(convId)) },
                    onEditItem = { id -> navController.navigate(Screen.EditItem.createRoute(id)) }
                )
            }
            composable(
                Screen.EditItem.route,
                arguments = listOf(navArgument("itemId") { type = NavType.StringType })
            ) { backStack ->
                val itemId = backStack.arguments?.getString("itemId") ?: return@composable
                PublishScreen(
                    editItemId = itemId,
                    onBack = { navController.popBackStack() },
                    onSuccess = { navController.popBackStack() }
                )
            }
            composable(Screen.Chat.route,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { backStack ->
                val convId = backStack.arguments?.getString("conversationId") ?: return@composable
                ChatScreen(
                    conversationId = convId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.MyItems.route) {
                MyPublishedItemsScreen(
                    onItemClick = { item -> navController.navigate(Screen.Detail.createRoute(item.id)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.BoughtItems.route) {
                MyBoughtItemsScreen(
                    onItemClick = { item -> navController.navigate(Screen.Detail.createRoute(item.id)) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
